package com.t4kash.api;

import com.jayway.jsonpath.JsonPath;
import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.FcmService;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.identity.service.DiditClient;
import com.t4kash.api.identity.service.VerificationEmailService;
import com.t4kash.api.maintenance.MaintenanceJobs;
import com.t4kash.api.marketplace.service.ObjectStorage;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cuentas, verificacion de identidad, bloqueos, reembolsos y limpieza contra el esquema real. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AccountSecurityPostgresqlIntegrationTest {
    private static final String ADMIN_EMAIL = "admin.seguridad@gmail.com";
    private static final String PASSWORD = "Clave12345";
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Container
    static final PostgreSQLContainer<?> POSTGRESQL =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("t4kash")
                    .withUsername("t4kash")
                    .withPassword("t4kash");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRESQL::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRESQL::getUsername);
        registry.add("spring.datasource.password", POSTGRESQL::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("app.rate-limit.auth-requests-per-minute", () -> "1000");
        registry.add("app.rate-limit.email-requests-per-window", () -> "1000");
        registry.add("app.scheduling.enabled", () -> "false");
        registry.add("app.auth.admin-emails", () -> ADMIN_EMAIL);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MaintenanceJobs maintenanceJobs;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private FcmService fcmService;

    @MockitoBean
    private VerificationEmailService emailService;

    @MockitoBean
    private DiditClient diditClient;

    @MockitoBean
    private ObjectStorage objectStorage;

    // --- Verificacion de identidad ---------------------------------------

    @Test
    void askingAgainForAnActiveIdentitySessionReturnsTheSameOne() throws Exception {
        Session user = client();
        createsANewDiditSessionEachTime();

        String first = startIdentity(user).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String second = startIdentity(user).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat((String) JsonPath.read(second, "$.idSesionProveedor"))
                .isEqualTo(JsonPath.read(first, "$.idSesionProveedor"));
        assertThat((String) JsonPath.read(second, "$.urlVerificacion"))
                .isEqualTo(JsonPath.read(first, "$.urlVerificacion"));
    }

    @Test
    void anOldIdentitySessionIsClosedBeforeOpeningAnotherOne() throws Exception {
        Session user = client();
        createsANewDiditSessionEachTime();
        startIdentity(user).andExpect(status().isOk());
        jdbcTemplate.update(
                "UPDATE verificaciones_identidad SET fecha_inicio = fecha_inicio - interval '3 days' WHERE id_usuario = ?",
                user.userId()
        );

        startIdentity(user).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("PENDIENTE"));

        assertThat(jdbcTemplate.queryForList(
                "SELECT estado_verificacion FROM verificaciones_identidad WHERE id_usuario = ? ORDER BY fecha_inicio",
                String.class,
                user.userId()
        )).containsExactly("CANCELADA", "PENDIENTE");
    }

    @Test
    void twoSimultaneousIdentityRequestsShareASingleSession() throws Exception {
        createsANewDiditSessionEachTime();
        for (int round = 0; round < 5; round++) {
            Session user = client();
            List<String> sessions = simultaneously(() -> identitySession(user), () -> identitySession(user));

            assertThat(sessions.getFirst()).isEqualTo(sessions.getLast());
            assertThat(count("verificaciones_identidad WHERE id_usuario = " + user.userId())).isEqualTo(1);
        }
    }

    // --- Reembolsos -------------------------------------------------------

    @Test
    void administratorsListAndConfirmPendingRefunds() throws Exception {
        Session admin = session(ADMIN_EMAIL, "");
        Session client = client();
        Session student = student();
        Integer jobId = job(client, student, "CANCELADO", "CANCELADO");
        Integer refundId = refund(jobId, client);

        send(get("/api/admin/refunds"), client, "").andExpect(status().isForbidden());
        send(get("/api/admin/refunds?estado=PENDIENTE&page=0&size=20"), admin, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idReembolso").value(refundId))
                .andExpect(jsonPath("$[0].idTrabajo").value(jobId))
                .andExpect(jsonPath("$[0].idPago").isNumber())
                .andExpect(jsonPath("$[0].cliente.idUsuario").value(client.userId()))
                .andExpect(jsonPath("$[0].monto").value(110.0))
                .andExpect(jsonPath("$[0].moneda").value("NIO"))
                .andExpect(jsonPath("$[0].motivo").value("Cobro repetido"))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].referenciaProveedor").value("token-" + refundId(jobId)))
                .andExpect(jsonPath("$[0].fechaSolicitud").isNotEmpty());
        send(get("/api/admin/refunds?estado=OTRO"), admin, "").andExpect(status().isBadRequest());

        send(post("/api/admin/refunds/{id}/confirm", refundId), client, "{\"referencia\":\"PG-1\"}")
                .andExpect(status().isForbidden());
        send(post("/api/admin/refunds/{id}/confirm", refundId), admin, "{\"referencia\":\" \"}")
                .andExpect(status().isBadRequest());
        List<Integer> statuses = simultaneously(
                () -> confirmRefund(admin, refundId),
                () -> confirmRefund(admin, refundId)
        );
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        send(get("/api/admin/refunds?estado=CONFIRMADO"), admin, "")
                .andExpect(jsonPath("$[?(@.idReembolso == %d)].referenciaProveedor", refundId).value("PG-1"));
        assertThat(count("transacciones_pago WHERE tipo_movimiento = 'REEMBOLSO_CONFIRMADO' AND id_usuario = "
                + client.userId())).isEqualTo(1);
        send(get("/api/notifications"), client, "")
                .andExpect(jsonPath("$[0].tipo").value("PAGO"))
                .andExpect(jsonPath("$[0].idReferencia").value(jobId));
        send(post("/api/admin/refunds/{id}/confirm", 999999), admin, "{\"referencia\":\"PG-1\"}")
                .andExpect(status().isNotFound());
    }

    // --- Bloquear y reportar ---------------------------------------------

    @Test
    void blockingHidesPostsAndCommentsAndStopsNewAgreementsInBothDirections() throws Exception {
        Session client = client();
        Session student = student();
        Session third = client();
        Integer taskId = task(client);
        Integer quickTaskId = quickTask(client);
        Integer pendingTask = task(client);
        Integer pendingApplication = apply(student, pendingTask);
        Integer clientPost = publish(client);
        Integer studentPost = publish(student);
        Integer thirdPost = publish(third);
        Integer studentComment = comment(student, thirdPost, null).andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString().transform(json -> JsonPath.read(json, "$.idComentario"));

        send(post("/api/users/{id}/block", student.userId()), client, "{\"motivo\":\"No quiero contacto\"}")
                .andExpect(status().isNoContent());
        send(post("/api/users/{id}/block", student.userId()), client, "").andExpect(status().isNoContent());
        send(get("/api/blocks"), client, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].idUsuario").value(Matchers.contains(student.userId())));
        send(get("/api/blocks"), student, "").andExpect(jsonPath("$").isEmpty());

        send(get("/api/network/posts/{id}", studentPost), client, "").andExpect(status().isNotFound());
        send(get("/api/network/posts/{id}", clientPost), student, "").andExpect(status().isNotFound());
        send(get("/api/network/posts/{id}/comments", thirdPost), client, "").andExpect(jsonPath("$").isEmpty());
        comment(client, thirdPost, studentComment).andExpect(status().isNotFound());

        send(post("/api/tasks/{id}/applications", taskId), student, "{\"mensaje\":\"Me interesa\"}")
                .andExpect(status().isConflict());
        send(post("/api/quick-tasks/{id}/claim", quickTaskId), student, "").andExpect(status().isConflict());
        send(post("/api/applications/{id}/accept", pendingApplication), client, "{\"metodoPago\":\"PAGADITO\"}")
                .andExpect(status().isConflict());

        send(delete("/api/users/{id}/block", student.userId()), client, "").andExpect(status().isNoContent());
        send(delete("/api/users/{id}/block", student.userId()), client, "").andExpect(status().isNoContent());
        send(get("/api/network/posts/{id}", studentPost), client, "").andExpect(status().isOk());
        apply(student, taskId);

        // Da lo mismo quien bloqueo: tambien corta si lo hizo el estudiante.
        send(post("/api/users/{id}/block", client.userId()), student, "").andExpect(status().isNoContent());
        send(post("/api/quick-tasks/{id}/claim", quickTaskId), student, "").andExpect(status().isConflict());
        send(post("/api/users/{id}/block", student.userId()), student, "").andExpect(status().isBadRequest());
        send(post("/api/users/{id}/block", 999999), student, "").andExpect(status().isNotFound());
    }

    @Test
    void aJobInProgressAndItsChatKeepWorkingAfterABlock() throws Exception {
        Session client = client();
        Session student = student();
        Integer jobId = accept(client, apply(student, task(client)));
        Integer conversationId = jdbcTemplate.queryForObject(
                "SELECT id_conversacion FROM conversaciones WHERE id_trabajo = ?", Integer.class, jobId
        );

        send(post("/api/users/{id}/block", student.userId()), client, "").andExpect(status().isNoContent());

        send(post("/api/conversations/{id}/messages", conversationId), student, "{\"contenido\":\"Sigo\"}")
                .andExpect(status().is2xxSuccessful());
        send(get("/api/conversations/{id}/messages", conversationId), client, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].contenido").value("Sigo"));
        send(post("/api/jobs/{id}/cancel", jobId), client, "").andExpect(status().isOk());
    }

    @Test
    void peopleCanBeReportedOnceWithoutRevealingTheirEmail() throws Exception {
        Session reporter = client();
        Session reported = client();
        String body = "{\"categoria\":\"POSIBLE_ESTAFA\",\"descripcion\":\"Pide pagos por fuera\"}";

        send(post("/api/users/{id}/reports", reported.userId()), reporter, body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idUsuarioReportado").value(reported.userId()))
                .andExpect(jsonPath("$.tipoReporte").value("USUARIO"))
                .andExpect(jsonPath("$.categoriaReporte").value("POSIBLE_ESTAFA"))
                .andExpect(jsonPath("$.estadoReporte").value("PENDIENTE"))
                .andExpect(jsonPath("$.idTarea").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.correoReportado").value(Matchers.nullValue()));
        send(post("/api/users/{id}/reports", reported.userId()), reporter, body).andExpect(status().isConflict());
        send(get("/api/reports/me"), reporter, "")
                .andExpect(jsonPath("$[0].correoReportado").value(Matchers.nullValue()));
        send(post("/api/users/{id}/reports", reporter.userId()), reporter, body).andExpect(status().isForbidden());
        send(post("/api/users/{id}/reports", 999999), reporter, body).andExpect(status().isNotFound());
        send(post("/api/users/{id}/reports", reported.userId()), reporter, "{\"categoria\":\"NADA\"}")
                .andExpect(status().isBadRequest());
    }

    // --- Eliminar la cuenta ----------------------------------------------

    @Test
    void deletingTheAccountAnonymizesItAndFreesTheEmail() throws Exception {
        String correo = "ana.eliminada@uni.edu.ni";
        Session user = session(correo, ",\"idUniversidad\":3,\"idCarrera\":33,\"carnetUniversitario\":\"2024-0001\"");
        Session other = client();
        jdbcTemplate.update(
                "UPDATE usuarios SET telefono = '8888-8888', direccion = 'Mi casa', fcm_token = 'token-ana' WHERE id_usuario = ?",
                user.userId()
        );
        jdbcTemplate.update(
                "UPDATE verificaciones_identidad SET huella_documento = ? WHERE id_usuario = ?",
                "a".repeat(64), user.userId()
        );
        Integer ownTask = quickTask(user);
        Integer application = apply(user, task(other));
        Integer post = publish(user);
        Integer verification = jdbcTemplate.queryForObject(
                """
                INSERT INTO verificaciones_usuario (id_usuario, correo_institucional, estado_verificacion,
                                                    tipo_verificacion, observacion)
                VALUES (?, ?, 'PENDIENTE_REVISION', 'PERFIL_ESTUDIANTE_MANUAL', 'Ana Flujo') RETURNING id_verificacion
                """,
                Integer.class, user.userId(), correo
        );
        jdbcTemplate.update(
                """
                INSERT INTO archivos_adjuntos (id_verificacion, id_usuario_sube, nombre_original, tipo_mime,
                                               tamano_bytes, bucket_storage, ruta_storage)
                VALUES (?, ?, 'carnet-ana.pdf', 'application/pdf', 10, 'pruebas', 'ruta/carnet-ana.pdf')
                """,
                verification, user.userId()
        );
        when(objectStorage.delete("ruta/carnet-ana.pdf")).thenReturn(true);

        send(post("/api/account/delete"), user, "{\"password\":\"OtraClave1\"}").andExpect(status().isBadRequest());
        assertThat(userState(user)).isEqualTo("ACTIVO");
        send(post("/api/account/delete"), user, "{\"password\":\"%s\"}".formatted(PASSWORD))
                .andExpect(status().isNoContent());

        send(get("/api/auth/me"), user, "").andExpect(status().isUnauthorized());
        assertThat(count("sesiones_usuario WHERE estado_sesion = 'ACTIVA' AND id_usuario = " + user.userId())).isZero();
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM usuarios WHERE id_usuario = ?", user.userId());
        assertThat(row).containsEntry("nombre", "Cuenta").containsEntry("apellido", "eliminada")
                .containsEntry("estado_usuario", "ELIMINADO")
                .containsEntry("telefono", null).containsEntry("direccion", null)
                .containsEntry("fcm_token", null).containsEntry("id_universidad", null);
        for (String table : List.of(
                "usuarios", "usuarios_estudiantes", "verificaciones_usuario", "verificaciones_identidad",
                "historial_nombres_usuario", "intentos_login", "tokens_recuperacion_password"
        )) {
            assertThat(jdbcTemplate.queryForList(
                    "SELECT CAST(t AS text) FROM %s t WHERE id_usuario = ?".formatted(table), String.class, user.userId()
            )).as(table).noneMatch(text -> text.toLowerCase().contains("ana") || text.contains("2024-0001")
                    || text.contains("a".repeat(64)));
        }
        verify(objectStorage).delete("ruta/carnet-ana.pdf");
        assertThat(count("archivos_adjuntos WHERE id_verificacion = " + verification)).isZero();
        assertThat(jdbcTemplate.queryForMap(
                "SELECT estado_tarea, direccion_referencia, latitud FROM tareas WHERE id_tarea = ?", ownTask
        )).containsEntry("estado_tarea", "CANCELADA").containsEntry("direccion_referencia", null)
                .containsEntry("latitud", null);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado_postulacion FROM postulaciones WHERE id_postulacion = ?", String.class, application
        )).isEqualTo("RETIRADA");
        send(get("/api/network/posts/{id}", post), other, "").andExpect(status().isNotFound());

        register(correo, ",\"idUniversidad\":3,\"idCarrera\":33").andExpect(status().isCreated());
    }

    @Test
    void theAccountStaysWhileThereIsWorkOrMoneyPending() throws Exception {
        Session client = client();
        Session student = student();
        Integer jobId = accept(client, apply(student, task(client)));
        for (Session participant : List.of(client, student)) {
            deleteAccount(participant).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(Matchers.containsString("trabajos sin terminar")));
        }
        send(post("/api/jobs/{id}/cancel", jobId), client, "").andExpect(status().isOk());

        Integer refundId = refund(jobId, client);
        deleteAccount(client).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("reembolso")));
        jdbcTemplate.update(
                "UPDATE reembolsos_pago SET estado_reembolso = 'CONFIRMADO' WHERE id_reembolso = ?", refundId
        );
        deleteAccount(client).andExpect(status().isNoContent());

        Session earner = student();
        job(client(), earner, "FINALIZADO", "PAGO_LIBERADO");
        deleteAccount(earner).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("saldo disponible")));

        Session disputing = client();
        Integer disputedJob = job(disputing, student(), "FINALIZADO", "EN_DISPUTA");
        jdbcTemplate.update(
                """
                INSERT INTO disputas_pago (id_pago, id_usuario_abre, motivo, descripcion, solucion_solicitada,
                                           monto_disputado)
                SELECT id_pago, id_cliente, 'Motivo', 'Detalle', 'REEMBOLSO', 110 FROM pagos WHERE id_trabajo = ?
                """,
                disputedJob
        );
        deleteAccount(disputing).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("disputa")));
    }

    @Test
    void deletingTheAccountAndGettingANewJobAtTheSameTimeLeavesASingleResult() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session client = client();
            Session student = student();
            Integer application = apply(student, task(client));

            List<Integer> statuses = simultaneously(
                    () -> deleteAccount(student).andReturn().getResponse().getStatus(),
                    () -> send(post("/api/applications/{id}/accept", application), client, "{\"metodoPago\":\"PAGADITO\"}")
                            .andReturn().getResponse().getStatus()
            );

            assertThat(statuses).isIn(List.of(204, 409), List.of(409, 200));
            assertThat(count("trabajos_asignados WHERE id_estudiante = " + student.userId()))
                    .isEqualTo(statuses.getFirst() == 204 ? 0 : 1);
        }
    }

    @Test
    void wrongPasswordsWhenDeletingTheAccountAreAlsoLimited() throws Exception {
        Session user = client();
        for (int attempt = 0; attempt < 5; attempt++) {
            send(post("/api/account/delete"), user, "{\"password\":\"Incorrecta1\"}").andExpect(status().isBadRequest());
        }
        deleteAccount(user).andExpect(status().isTooManyRequests());
    }

    @Test
    void aPersonalFileThatStorageCouldNotDeleteIsRetriedLater() throws Exception {
        Session user = client();
        Integer taskId = task(user);
        Integer file = jdbcTemplate.queryForObject(
                """
                INSERT INTO archivos_adjuntos (id_tarea, id_usuario_sube, nombre_original, tipo_mime,
                                               tamano_bytes, bucket_storage, ruta_storage)
                VALUES (?, ?, 'mi-casa.png', 'image/png', 10, 'pruebas', 'ruta/mi-casa.png') RETURNING id_archivo
                """,
                Integer.class, taskId, user.userId()
        );
        when(objectStorage.delete("ruta/mi-casa.png")).thenReturn(false);

        deleteAccount(user).andExpect(status().isNoContent());
        assertThat(jdbcTemplate.queryForMap(
                "SELECT estado_archivo, nombre_original FROM archivos_adjuntos WHERE id_archivo = ?", file
        )).containsEntry("estado_archivo", "POR_BORRAR").containsEntry("nombre_original", "eliminado");

        when(objectStorage.delete("ruta/mi-casa.png")).thenReturn(true);
        assertThat(maintenanceJobs.deletePendingPersonalFiles()).isEqualTo(1);
        assertThat(count("archivos_adjuntos WHERE id_archivo = " + file)).isZero();
    }

    // --- Push --------------------------------------------------------------

    @Test
    void pushCarriesTypeAndReferenceAndForgetsADeadToken() throws Exception {
        Session client = client();
        registerDevice(client, "telefono-vencido").andExpect(status().is2xxSuccessful());
        when(fcmService.isEnabled()).thenReturn(true);
        when(fcmService.send(any(), any(), any(), any())).thenReturn(false);
        Integer taskId = task(client);

        apply(student(), taskId);

        verify(fcmService, timeout(5000)).send(
                "telefono-vencido",
                "Nueva postulación",
                "Recibiste una postulación para Tarea de prueba.",
                Map.of("tipo", "POSTULACION", "idReferencia", taskId.toString())
        );
        for (int attempt = 0; attempt < 50 && deviceOf(client) != null; attempt++) {
            Thread.sleep(100);
        }
        assertThat(deviceOf(client)).isNull();
    }

    @Test
    void aFailingPushNeverBreaksTheOperation() throws Exception {
        Session client = client();
        registerDevice(client, "telefono-con-error").andExpect(status().is2xxSuccessful());
        when(fcmService.isEnabled()).thenReturn(true);
        when(fcmService.send(any(), any(), any(), any())).thenThrow(new IllegalStateException("Firebase caido"));

        apply(student(), task(client));

        verify(fcmService, timeout(5000)).send(eq("telefono-con-error"), any(), any(), any());
        assertThat(deviceOf(client)).isEqualTo("telefono-con-error");
    }

    @Test
    void anOperationThatIsUndoneSendsNoPush() throws Exception {
        Session client = client();
        registerDevice(client, "telefono-sin-aviso").andExpect(status().is2xxSuccessful());
        when(fcmService.isEnabled()).thenReturn(true);

        transactionTemplate.executeWithoutResult(status -> {
            notificationService.create(client.userId(), "Título", "Mensaje", TipoNotificacion.CUENTA, null);
            status.setRollbackOnly();
        });

        verify(fcmService, after(700).never()).send(eq("telefono-sin-aviso"), any(), any(), any());
    }

    @Test
    void theSamePhoneRegisteredByTwoAccountsAtOnceStaysWithOne() throws Exception {
        for (int round = 0; round < 5; round++) {
            String token = "telefono-compartido-" + round;
            Session first = client();
            Session second = client();

            List<Integer> statuses = simultaneously(
                    () -> registerDevice(first, token).andReturn().getResponse().getStatus(),
                    () -> registerDevice(second, token).andReturn().getResponse().getStatus()
            );

            assertThat(statuses).allMatch(status -> status < 300);
            assertThat(count("usuarios WHERE fcm_token = '" + token + "'")).isEqualTo(1);
        }
    }

    // --- Limpieza -----------------------------------------------------------

    @Test
    void maintenanceDeletesOnlyOldAccessRecords() throws Exception {
        Session user = client();
        jdbcTemplate.update(
                """
                INSERT INTO intentos_login (correo, exitoso, fecha_intento)
                SELECT 'viejo@limpieza.com', false, now() - interval '40 days' FROM generate_series(1, 2500)
                """
        );
        jdbcTemplate.update(
                "INSERT INTO intentos_login (correo, exitoso) VALUES ('nuevo@limpieza.com', false)"
        );
        jdbcTemplate.update(
                """
                INSERT INTO sesiones_usuario (id_usuario, token_hash, fecha_expiracion)
                VALUES (?, 'limpieza-vieja', now() - interval '40 days'), (?, 'limpieza-nueva', now() - interval '1 day')
                """,
                user.userId(), user.userId()
        );
        jdbcTemplate.update(
                """
                INSERT INTO tokens_recuperacion_password (id_usuario, token_hash, fecha_expiracion)
                VALUES (?, 'limpieza-token', now() - interval '40 days')
                """,
                user.userId()
        );
        for (String[] row : new String[][] {
                {"INICIO_SESION_2FA", "VERIFICADO"}, {"CORREO_INSTITUCIONAL", "PENDIENTE"},
                {"CORREO_INSTITUCIONAL", "VERIFICADO"}, {"PERFIL_ESTUDIANTE_MANUAL", "RECHAZADO"}
        }) {
            jdbcTemplate.update(
                    """
                    INSERT INTO verificaciones_usuario (id_usuario, correo_institucional, tipo_verificacion,
                                                        estado_verificacion, fecha_expiracion)
                    VALUES (?, 'limpieza@codigos.com', ?, ?, now() - interval '40 days')
                    """,
                    user.userId(), row[0], row[1]
            );
        }

        assertThat(maintenanceJobs.deleteExpiredAccessRecords()).isEqualTo(2504);

        assertThat(count("intentos_login WHERE correo = 'viejo@limpieza.com'")).isZero();
        assertThat(count("intentos_login WHERE correo = 'nuevo@limpieza.com'")).isEqualTo(1);
        assertThat(names("SELECT token_hash FROM sesiones_usuario WHERE token_hash LIKE 'limpieza%'"))
                .containsExactly("limpieza-nueva");
        assertThat(count("tokens_recuperacion_password WHERE token_hash = 'limpieza-token'")).isZero();
        assertThat(names(
                """
                SELECT tipo_verificacion || ' ' || estado_verificacion FROM verificaciones_usuario
                WHERE correo_institucional = 'limpieza@codigos.com' ORDER BY 1
                """
        )).containsExactly("CORREO_INSTITUCIONAL VERIFICADO", "PERFIL_ESTUDIANTE_MANUAL RECHAZADO");
        assertThat(maintenanceJobs.deleteExpiredAccessRecords()).isZero();
    }

    // --- Esquema ----------------------------------------------------------

    @Test
    void loginLockQueriesUseAnIndex() {
        for (String condition : List.of(
                "exitoso ORDER BY fecha_intento DESC LIMIT 1",
                "NOT exitoso AND ip_origen = '1.1.1.1' AND fecha_intento > now()"
        )) {
            String plan = jdbcTemplate.execute((java.sql.Connection connection) -> {
                try (var statement = connection.createStatement()) {
                    statement.execute("SET enable_seqscan = off");
                    StringBuilder text = new StringBuilder();
                    try (var rows = statement.executeQuery(
                            "EXPLAIN SELECT id_intento FROM intentos_login WHERE UPPER(correo) = UPPER('a@b.c') AND "
                                    + condition
                    )) {
                        while (rows.next()) {
                            text.append(rows.getString(1)).append('\n');
                        }
                    }
                    statement.execute("RESET enable_seqscan");
                    return text.toString();
                }
            });
            assertThat(plan).contains("Index Cond", "upper((correo)::text) = 'A@B.C'::text");
        }
    }

    @Test
    void visibleCatalogsHaveTheirAccents() {
        assertThat(names("SELECT nombre_categoria FROM categorias_tarea WHERE id_categoria IN (1, 3, 5) ORDER BY id_categoria"))
                .containsExactly("Tutoría", "Diseño", "Redacción y traducción");
        assertThat(names("SELECT nombre_carrera FROM carreras WHERE id_carrera IN (6, 15, 54) ORDER BY id_carrera"))
                .containsExactly(
                        "Diseño y Comunicación Visual",
                        "Ingeniería en Sistemas de Información",
                        "Administración y Políticas Públicas"
                );
        assertThat(names("SELECT nombre_universidad FROM universidades WHERE id_universidad = 4"))
                .containsExactly("Universidad Nacional Autónoma de Nicaragua, León");
        assertThat(names("SELECT nombre_habilidad FROM habilidades WHERE id_habilidad = 22"))
                .containsExactly("Traducción inglés-español");
        assertThat(names("SELECT nombre_beneficio FROM catalogo_beneficios_puntos WHERE id_beneficio IN (2, 3) ORDER BY 1"))
                .containsExactly("Destacar perfil por 7 días", "Destacar publicación por 24 horas");
        // Terminaciones que en espanol siempre llevan tilde o ene.
        assertThat(names("""
                SELECT texto FROM (
                    SELECT nombre_categoria || ' ' || descripcion AS texto FROM categorias_tarea
                    UNION ALL SELECT nombre_habilidad || ' ' || descripcion FROM habilidades
                    UNION ALL SELECT nombre_carrera FROM carreras
                    UNION ALL SELECT nombre_universidad FROM universidades
                    UNION ALL SELECT nombre_beneficio || ' ' || descripcion FROM catalogo_beneficios_puntos
                ) catalogo
                WHERE texto ~* '(cion|sion|logia|nomia|ieria|grafia|diseno|campana|basic[oa]|academic[oa]|tecnic[oa]|grafic[oa]|analisis)s?\\M'
                """)).isEmpty();
    }

    // --- Ayudas -----------------------------------------------------------

    private record Session(Integer userId, String token) { }

    private void createsANewDiditSessionEachTime() {
        when(diditClient.createSession(any())).thenAnswer(call -> {
            UUID id = UUID.randomUUID();
            return new DiditClient.CreatedSession(
                    id, UUID.randomUUID(), 1, "https://verify.didit.me/session/" + id, "Not Started"
            );
        });
    }

    private ResultActions startIdentity(Session user) throws Exception {
        jdbcTemplate.update(
                "DELETE FROM verificaciones_identidad WHERE estado_verificacion = 'APROBADA' AND id_usuario = ?",
                user.userId()
        );
        return send(post("/api/identity-verifications/me/session"), user, "");
    }

    private String identitySession(Session user) throws Exception {
        return JsonPath.read(
                startIdentity(user).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(),
                "$.idSesionProveedor"
        );
    }

    private Integer confirmRefund(Session admin, Integer refundId) throws Exception {
        return send(post("/api/admin/refunds/{id}/confirm", refundId), admin, "{\"referencia\":\"PG-1\"}")
                .andReturn().getResponse().getStatus();
    }

    private ResultActions deleteAccount(Session user) throws Exception {
        return send(post("/api/account/delete"), user, "{\"password\":\"%s\"}".formatted(PASSWORD));
    }

    private ResultActions registerDevice(Session user, String token) throws Exception {
        return send(put("/api/auth/me/fcm-token"), user, "{\"token\":\"%s\"}".formatted(token));
    }

    private String deviceOf(Session user) {
        return jdbcTemplate.queryForObject(
                "SELECT fcm_token FROM usuarios WHERE id_usuario = ?", String.class, user.userId()
        );
    }

    private String userState(Session user) {
        return jdbcTemplate.queryForObject(
                "SELECT estado_usuario FROM usuarios WHERE id_usuario = ?", String.class, user.userId()
        );
    }

    private List<String> names(String query) {
        return jdbcTemplate.queryForList(query, String.class);
    }

    private Integer refundId(Integer jobId) {
        return jdbcTemplate.queryForObject(
                "SELECT id_reembolso FROM reembolsos_pago JOIN pagos USING (id_pago) WHERE id_trabajo = ?",
                Integer.class, jobId
        );
    }

    private Integer refund(Integer jobId, Session client) {
        Integer refundId = jdbcTemplate.queryForObject(
                """
                INSERT INTO reembolsos_pago (id_pago, id_usuario_solicita, monto_reembolso, motivo, clave_idempotencia)
                SELECT id_pago, ?, 110, 'Cobro repetido', ? FROM pagos WHERE id_trabajo = ? RETURNING id_reembolso
                """,
                Integer.class, client.userId(), "REFUND:PRUEBA:" + UUID.randomUUID(), jobId
        );
        jdbcTemplate.update(
                "UPDATE reembolsos_pago SET referencia_proveedor = 'token-' || id_reembolso WHERE id_reembolso = ?",
                refundId
        );
        return refundId;
    }

    private Integer job(Session client, Session student, String jobState, String paymentState) {
        Integer taskId = jdbcTemplate.queryForObject(
                """
                INSERT INTO tareas (titulo, descripcion, presupuesto, estado_tarea, id_categoria, id_cliente,
                                    tipo_oportunidad)
                VALUES ('Trabajo', 'Prueba', 100, 'ASIGNADA', 1, ?, 'TAREA') RETURNING id_tarea
                """,
                Integer.class, client.userId()
        );
        Integer jobId = jdbcTemplate.queryForObject(
                """
                INSERT INTO trabajos_asignados (id_tarea, id_estudiante, estado_trabajo)
                VALUES (?, ?, ?) RETURNING id_trabajo
                """,
                Integer.class, taskId, student.userId(), jobState
        );
        jdbcTemplate.update(
                """
                INSERT INTO pagos (id_trabajo, id_cliente, id_estudiante, monto_estudiante, monto_total_cliente,
                                   estado_pago)
                VALUES (?, ?, ?, 100, 100, ?)
                """,
                jobId, client.userId(), student.userId(), paymentState
        );
        return jobId;
    }

    @SafeVarargs
    private <T> List<T> simultaneously(Callable<T>... calls) throws Exception {
        CyclicBarrier start = new CyclicBarrier(calls.length);
        List<Callable<T>> synchronizedCalls = new ArrayList<>();
        for (Callable<T> call : calls) {
            synchronizedCalls.add(() -> {
                start.await(20, TimeUnit.SECONDS);
                return call.call();
            });
        }
        List<T> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(calls.length)) {
            for (Future<T> result : executor.invokeAll(synchronizedCalls)) {
                results.add(result.get());
            }
        }
        return results;
    }

    private long count(String fromClause) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + fromClause, Long.class);
    }

    private Integer publish(Session author) throws Exception {
        return created(send(post("/api/network/posts"), author, """
                {"contenido":"Hola","tipoPublicacion":"TEXTO","visibilidad":"PUBLICA"}
                """), "$.idPublicacion");
    }

    private ResultActions comment(Session author, Integer postId, Integer parentId) throws Exception {
        return send(post("/api/network/posts/{id}/comments", postId), author,
                "{\"contenido\":\"Comentario\",\"idComentarioPadre\":%s}".formatted(parentId));
    }

    private Integer task(Session client) throws Exception {
        return created(send(post("/api/tasks"), client, """
                {"titulo":"Tarea de prueba","descripcion":"Prueba","presupuesto":100,"idCategoria":1,
                 "tipoOportunidad":"TAREA","modalidad":"REMOTA"}
                """), "$.idTarea");
    }

    private Integer quickTask(Session client) throws Exception {
        return created(send(post("/api/tasks"), client, """
                {"titulo":"Tarea rápida","descripcion":"Prueba de reclamo","presupuesto":100,
                 "idCategoria":1,"tipoOportunidad":"RAPIDA","modalidad":"PRESENCIAL",
                 "direccionReferencia":"Casa azul","latitud":12.136412,"longitud":-86.251437}
                """), "$.idTarea");
    }

    private Integer apply(Session student, Integer taskId) throws Exception {
        return created(
                send(post("/api/tasks/{id}/applications", taskId), student, "{\"mensaje\":\"Me interesa\"}"),
                "$.idPostulacion"
        );
    }

    private Integer accept(Session client, Integer applicationId) throws Exception {
        return created(
                send(post("/api/applications/{id}/accept", applicationId), client, "{\"metodoPago\":\"PAGADITO\"}"),
                "$.idTrabajo"
        );
    }

    private Integer created(ResultActions result, String path) throws Exception {
        return JsonPath.read(
                result.andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString(), path
        );
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Session session, String body)
            throws Exception {
        return mockMvc.perform(request
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private Session client() throws Exception {
        return session("cliente.cuenta%d@gmail.com".formatted(SEQUENCE.incrementAndGet()), "");
    }

    private Session student() throws Exception {
        return session(
                "estudiante.cuenta%d@uni.edu.ni".formatted(SEQUENCE.incrementAndGet()),
                ",\"idUniversidad\":3,\"idCarrera\":33"
        );
    }

    private ResultActions register(String correo, String extraFields) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre":"Ana","apellido":"Prueba","correo":"%s","password":"%s"%s}
                        """.formatted(correo, PASSWORD, extraFields)));
    }

    /** Registra la cuenta por la API y le aprueba la identidad, que Didit resolveria afuera. */
    private Session session(String correo, String extraFields) throws Exception {
        register(correo, extraFields).andExpect(status().isCreated());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendCode(eq(correo), code.capture(), anyInt());
        String response = mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo":"%s","codigo":"%s"}
                                """.formatted(correo, code.getValue())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Integer userId = JsonPath.read(response, "$.usuario.idUsuario");
        jdbcTemplate.update(
                """
                INSERT INTO verificaciones_identidad (
                    id_usuario, id_sesion_proveedor, estado_verificacion, fecha_decision
                ) VALUES (?, ?, 'APROBADA', CURRENT_TIMESTAMP)
                """,
                userId, UUID.randomUUID()
        );
        return new Session(userId, JsonPath.read(response, "$.token"));
    }
}
