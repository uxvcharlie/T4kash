package com.t4kash.api;

import com.jayway.jsonpath.JsonPath;
import com.t4kash.api.identity.service.StudentVerificationService;
import com.t4kash.api.identity.service.VerificationEmailService;
import jakarta.persistence.EntityManagerFactory;
import org.hamcrest.Matchers;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tareas, postulaciones, trabajos y notificaciones contra el esquema real. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class MarketplaceFlowPostgresqlIntegrationTest {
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
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> "true");
        registry.add("app.rate-limit.auth-requests-per-minute", () -> "1000");
        registry.add("app.rate-limit.email-requests-per-window", () -> "1000");
        registry.add("app.scheduling.enabled", () -> "false");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private StudentVerificationService verificationService;

    @MockitoBean
    private VerificationEmailService emailService;

    @Test
    void ownTasksComeInEveryStateAndThePublicListOnlyShowsPublishedOnes() throws Exception {
        Session client = client();
        Integer published = task(client, "100");
        Integer cancelled = task(client, "100");
        send(delete("/api/tasks/{id}", cancelled), client, "").andExpect(status().isOk());
        Integer foreign = task(client(), "100");

        send(get("/api/tasks/mine"), client, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].idTarea").value(Matchers.contains(cancelled, published)))
                .andExpect(jsonPath("$[*].estadoTarea").value(Matchers.contains("CANCELADA", "PUBLICADA")))
                .andExpect(jsonPath("$[0].cliente.idUsuario").value(client.userId()));
        send(get("/api/tasks/mine?page=1&size=1"), client, "")
                .andExpect(jsonPath("$[*].idTarea").value(Matchers.contains(published)));

        mockMvc.perform(get("/api/tasks").queryParam("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].estadoTarea").value(Matchers.everyItem(Matchers.is("PUBLICADA"))))
                .andExpect(jsonPath("$[*].idTarea").value(Matchers.hasItems(published, foreign)));
        mockMvc.perform(get("/api/tasks/{id}", cancelled))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoTarea").value("CANCELADA"));
    }

    @Test
    void budgetCanOnlyGoUpWhileThereArePendingApplications() throws Exception {
        Session client = client();
        Session student = student();
        Integer taskId = task(client, "100");
        Integer applicationId = apply(student, taskId);

        send(put("/api/tasks/{id}", taskId), client, taskBody("99.99")).andExpect(status().isConflict());
        send(put("/api/tasks/{id}", taskId), client, taskBody("100.00")).andExpect(status().isOk());
        send(put("/api/tasks/{id}", taskId), client, taskBody("150")).andExpect(status().isOk());

        send(post("/api/applications/{id}/reject", applicationId), client, "").andExpect(status().isOk());
        send(put("/api/tasks/{id}", taskId), client, taskBody("80")).andExpect(status().isOk());
    }

    @Test
    void onlyTheApplicantCanWithdrawAPendingApplication() throws Exception {
        Session client = client();
        Session student = student();
        Integer taskId = task(client, "100");
        Integer applicationId = apply(student, taskId);

        send(post("/api/applications/{id}/withdraw", applicationId), student(), "")
                .andExpect(status().isForbidden());
        send(post("/api/applications/{id}/withdraw", applicationId), student, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idPostulacion").value(applicationId))
                .andExpect(jsonPath("$.estadoPostulacion").value("RETIRADA"))
                .andExpect(jsonPath("$.estudiante.idUsuario").value(student.userId()));
        send(post("/api/applications/{id}/withdraw", applicationId), student, "")
                .andExpect(status().isConflict());
        send(post("/api/applications/{id}/accept", applicationId), client, "{\"metodoPago\":\"PAGADITO\"}")
                .andExpect(status().isConflict());

        // Retirarse no lo saca de la tarea: puede volver a postularse con otro intento.
        apply(student, taskId);
    }

    @Test
    void withdrawingAndAcceptingAtTheSameTimeLeavesASingleResult() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session client = client();
            Session student = student();
            Integer applicationId = apply(student, task(client, "100"));

            List<Integer> statuses = simultaneously(
                    () -> send(post("/api/applications/{id}/withdraw", applicationId), student, "")
                            .andReturn().getResponse().getStatus(),
                    () -> send(
                            post("/api/applications/{id}/accept", applicationId),
                            client,
                            "{\"metodoPago\":\"PAGADITO\"}"
                    ).andReturn().getResponse().getStatus()
            );

            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT estado_postulacion FROM postulaciones WHERE id_postulacion = ?",
                    String.class,
                    applicationId
            )).isEqualTo(statuses.getFirst() == 200 ? "RETIRADA" : "ACEPTADA");
        }
    }

    @Test
    void twoSimultaneousClaimsCreateASingleJob() throws Exception {
        Session client = client();
        for (int round = 0; round < 5; round++) {
            Session first = student();
            Session second = student();
            Integer taskId = quickTask(client);

            List<Integer> statuses = simultaneously(
                    () -> send(post("/api/quick-tasks/{id}/claim", taskId), first, "")
                            .andReturn().getResponse().getStatus(),
                    () -> send(post("/api/quick-tasks/{id}/claim", taskId), second, "")
                            .andReturn().getResponse().getStatus()
            );

            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            assertThat(count("trabajos_asignados WHERE id_tarea = " + taskId)).isEqualTo(1);
            assertThat(count("postulaciones WHERE id_tarea = " + taskId)).isEqualTo(1);
            assertThat(count(
                    "pagos p JOIN trabajos_asignados t USING (id_trabajo) WHERE t.id_tarea = " + taskId
            )).isEqualTo(1);
        }
    }

    @Test
    void jobsIncludeTheClientAndTheTitleWithTheSameQueriesForAnyNumberOfRows() throws Exception {
        Session client = client();
        insertJob(client, 1);
        send(get("/api/jobs"), client, "").andExpect(status().isOk());

        long queriesForOne = queriesOf(() -> send(get("/api/jobs"), client, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idCliente").value(client.userId()))
                .andExpect(jsonPath("$[0].tituloTarea").value("Trabajo 1"))
                .andExpect(jsonPath("$[0].cliente.idUsuario").value(client.userId()))
                .andExpect(jsonPath("$[0].estudiante.idUsuario").exists())
                .andExpect(jsonPath("$[0].pago.estadoPago").value("PENDIENTE_PAGO")));
        for (int number = 2; number <= 6; number++) {
            insertJob(client, number);
        }
        long queriesForSix = queriesOf(() -> send(get("/api/jobs"), client, "")
                .andExpect(jsonPath("$[*].tituloTarea").value(Matchers.contains(
                        "Trabajo 6", "Trabajo 5", "Trabajo 4", "Trabajo 3", "Trabajo 2", "Trabajo 1"
                )))
                .andExpect(jsonPath("$[*].pago.estadoPago").value(Matchers.hasSize(6))));

        assertThat(queriesForSix).isEqualTo(queriesForOne);
        send(get("/api/jobs?page=1&size=4"), client, "")
                .andExpect(jsonPath("$[*].tituloTarea").value(Matchers.contains("Trabajo 2", "Trabajo 1")));
    }

    @Test
    void applicationListsArePaginated() throws Exception {
        Session client = client();
        Session student = student();
        Integer taskId = task(client, "100");
        Integer first = apply(student, taskId);
        Integer second = apply(student(), taskId);
        Integer elsewhere = apply(student, task(client, "100"));

        send(get("/api/tasks/{id}/applications", taskId), client, "")
                .andExpect(jsonPath("$[*].idPostulacion").value(Matchers.contains(second, first)));
        send(get("/api/tasks/{id}/applications?page=1&size=1", taskId), client, "")
                .andExpect(jsonPath("$[*].idPostulacion").value(Matchers.contains(first)));
        send(get("/api/applications/me"), student, "")
                .andExpect(jsonPath("$[*].idPostulacion").value(Matchers.contains(elsewhere, first)));
        send(get("/api/applications/me?page=0&size=1"), student, "")
                .andExpect(jsonPath("$[*].idPostulacion").value(Matchers.contains(elsewhere)));
    }

    @Test
    void pendingVerificationsLoadTheirFilesInASingleQuery() throws Exception {
        insertPendingVerification();
        long queriesForOne = queriesOf(() -> verificationService.listPending(0, 50));
        insertPendingVerification();
        insertPendingVerification();

        assertThat(queriesOf(() -> verificationService.listPending(0, 50))).isEqualTo(queriesForOne);
        assertThat(verificationService.listPending(0, 50))
                .hasSize(3)
                .allSatisfy(item -> assertThat(item.archivos()).singleElement()
                        .satisfies(file -> assertThat(file.nombreOriginal())
                                .isEqualTo("carnet-" + item.idUsuario() + ".pdf")));
        assertThat(verificationService.listPending(1, 2)).hasSize(1);
    }

    @Test
    void notificationsSayWhatTheyAreAbout() throws Exception {
        Session client = client();
        Session student = student();
        Integer taskId = task(client, "100");
        Integer applicationId = apply(student, taskId);
        assertNotification(client, "POSTULACION", taskId);

        Integer jobId = JsonPath.read(
                send(
                        post("/api/applications/{id}/accept", applicationId),
                        client,
                        "{\"metodoPago\":\"PAGADITO\"}"
                )
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.idCliente").value(client.userId()))
                        .andExpect(jsonPath("$.tituloTarea").value("Tarea de prueba"))
                        .andExpect(jsonPath("$.cliente.idUsuario").value(client.userId()))
                        .andReturn().getResponse().getContentAsString(),
                "$.idTrabajo"
        );
        assertNotification(student, "TRABAJO", jobId);

        Integer conversationId = jdbcTemplate.queryForObject(
                "SELECT id_conversacion FROM conversaciones WHERE id_trabajo = ?", Integer.class, jobId
        );
        send(post("/api/conversations/{id}/messages", conversationId), student, "{\"contenido\":\"Hola\"}")
                .andExpect(status().is2xxSuccessful());
        assertNotification(client, "CHAT", conversationId);

        Integer rejected = apply(student, task(client, "100"));
        Integer rejectedTask = jdbcTemplate.queryForObject(
                "SELECT id_tarea FROM postulaciones WHERE id_postulacion = ?", Integer.class, rejected
        );
        send(post("/api/applications/{id}/reject", rejected), client, "").andExpect(status().isOk());
        assertNotification(student, "POSTULACION", rejectedTask);

        // Las notificaciones anteriores a la columna no llevan a ninguna pantalla.
        jdbcTemplate.update(
                "INSERT INTO notificaciones (id_usuario, titulo, mensaje) VALUES (?, 'Vieja', 'Sin tipo')",
                student.userId()
        );
        send(get("/api/notifications"), student, "")
                .andExpect(jsonPath("$[?(@.titulo == 'Vieja')].tipo")
                        .value(Matchers.contains(Matchers.nullValue())));
    }

    @Test
    void whoWasNotChosenFindsOut() throws Exception {
        Session client = client();
        Session chosen = student();
        Session other = student();
        Session withdrawn = student();
        Integer taskId = task(client, "100");
        Integer applicationId = apply(chosen, taskId);
        apply(other, taskId);
        send(post("/api/applications/{id}/withdraw", apply(withdrawn, taskId)), withdrawn, "")
                .andExpect(status().isOk());

        send(post("/api/applications/{id}/accept", applicationId), client, "{\"metodoPago\":\"PAGADITO\"}")
                .andExpect(status().isOk());

        assertNotification(other, "POSTULACION", taskId);
        // Ni al elegido ni a quien ya se habia retirado.
        for (Session person : List.of(chosen, withdrawn)) {
            assertThat(count("notificaciones WHERE tipo = 'POSTULACION' AND id_usuario = " + person.userId())).isZero();
        }
    }

    @Test
    void processAndDatabaseSessionsUseNicaraguaTime() throws Exception {
        assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("America/Managua"));
        assertThat(jdbcTemplate.queryForObject("SELECT LOCALTIMESTAMP", LocalDateTime.class))
                .isCloseTo(LocalDateTime.now(), within(1, ChronoUnit.MINUTES));

        // La app manda la hora local sin zona: un cierre dentro de una hora sigue siendo futuro.
        // LocalDateTime.toString() omite los segundos cuando son 00 y el API los manda siempre.
        DateTimeFormatter withSeconds = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
        String inOneHour = LocalDateTime.now(ZoneId.of("America/Managua")).plusHours(1)
                .format(withSeconds);
        String tomorrow = LocalDateTime.now(ZoneId.of("America/Managua")).plusDays(1)
                .format(withSeconds);
        send(post("/api/tasks"), client(), """
                {"titulo":"Con plazo","descripcion":"Vence en una hora","presupuesto":100,
                 "idCategoria":1,"tipoOportunidad":"TAREA","modalidad":"REMOTA",
                 "fechaLimitePostulacion":"%s","fechaLimite":"%s"}
                """.formatted(inOneHour, tomorrow))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fechaLimitePostulacion").value(inOneHour));
    }

    private record Session(Integer userId, String token) { }

    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private long queriesOf(Action action) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    @SafeVarargs
    private List<Integer> simultaneously(Callable<Integer>... calls) throws Exception {
        CyclicBarrier start = new CyclicBarrier(calls.length);
        List<Callable<Integer>> synchronizedCalls = new ArrayList<>();
        for (Callable<Integer> call : calls) {
            synchronizedCalls.add(() -> {
                start.await(20, TimeUnit.SECONDS);
                return call.call();
            });
        }
        List<Integer> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(calls.length)) {
            for (Future<Integer> result : executor.invokeAll(synchronizedCalls)) {
                results.add(result.get());
            }
        }
        return results;
    }

    private void assertNotification(Session session, String type, Integer reference) throws Exception {
        send(get("/api/notifications"), session, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value(type))
                .andExpect(jsonPath("$[0].idReferencia").value(reference));
    }

    private long count(String fromClause) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + fromClause, Long.class);
    }

    private Integer task(Session client, String budget) throws Exception {
        return JsonPath.read(
                send(post("/api/tasks"), client, taskBody(budget))
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString(),
                "$.idTarea"
        );
    }

    private Integer quickTask(Session client) throws Exception {
        return JsonPath.read(
                send(post("/api/tasks"), client, """
                        {"titulo":"Tarea rápida","descripcion":"Prueba de reclamo","presupuesto":100,
                         "idCategoria":1,"tipoOportunidad":"RAPIDA","modalidad":"PRESENCIAL",
                         "latitud":12.136412,"longitud":-86.251437}
                        """)
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString(),
                "$.idTarea"
        );
    }

    private static String taskBody(String budget) {
        return """
                {"titulo":"Tarea de prueba","descripcion":"Prueba del marketplace",
                 "presupuesto":%s,"idCategoria":1,"tipoOportunidad":"TAREA","modalidad":"REMOTA"}
                """.formatted(budget);
    }

    private Integer apply(Session student, Integer taskId) throws Exception {
        return JsonPath.read(
                send(post("/api/tasks/{id}/applications", taskId), student, "{\"mensaje\":\"Me interesa\"}")
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString(),
                "$.idPostulacion"
        );
    }

    /** Cada trabajo tiene otro estudiante, para que las identidades tambien crezcan con la lista. */
    private void insertJob(Session client, int number) {
        Integer studentId = insertStudent();
        Integer taskId = jdbcTemplate.queryForObject(
                """
                INSERT INTO tareas (titulo, descripcion, presupuesto, estado_tarea, id_categoria, id_cliente,
                                    tipo_oportunidad)
                VALUES (?, 'Prueba', 100, 'ASIGNADA', 1, ?, 'TAREA') RETURNING id_tarea
                """,
                Integer.class,
                "Trabajo " + number,
                client.userId()
        );
        Integer jobId = jdbcTemplate.queryForObject(
                """
                INSERT INTO trabajos_asignados (id_tarea, id_estudiante, estado_trabajo)
                VALUES (?, ?, 'PENDIENTE_PAGO') RETURNING id_trabajo
                """,
                Integer.class,
                taskId,
                studentId
        );
        jdbcTemplate.update(
                """
                INSERT INTO pagos (id_trabajo, id_cliente, id_estudiante, monto_estudiante, monto_total_cliente)
                VALUES (?, ?, ?, 100, 100)
                """,
                jobId,
                client.userId(),
                studentId
        );
    }

    private Integer insertStudent() {
        String username = "alumno" + SEQUENCE.incrementAndGet();
        Integer userId = jdbcTemplate.queryForObject(
                """
                INSERT INTO usuarios (nombre_usuario, nombre, apellido, correo, password_hash, estado_usuario)
                VALUES (?, 'Alumno', 'Prueba', ?, 'hash', 'ACTIVO') RETURNING id_usuario
                """,
                Integer.class,
                username,
                username + "@example.com"
        );
        jdbcTemplate.update("INSERT INTO usuarios_estudiantes (id_usuario, id_carrera) VALUES (?, 1)", userId);
        return userId;
    }

    private void insertPendingVerification() {
        Integer userId = insertStudent();
        Integer verificationId = jdbcTemplate.queryForObject(
                """
                INSERT INTO verificaciones_usuario (id_usuario, correo_institucional, estado_verificacion,
                                                    tipo_verificacion)
                VALUES (?, 'alumno@example.com', 'PENDIENTE_REVISION', 'PERFIL_ESTUDIANTE_MANUAL')
                RETURNING id_verificacion
                """,
                Integer.class,
                userId
        );
        jdbcTemplate.update(
                """
                INSERT INTO archivos_adjuntos (id_verificacion, id_usuario_sube, nombre_original, tipo_mime,
                                               tamano_bytes, bucket_storage, ruta_storage)
                VALUES (?, ?, ?, 'application/pdf', 10, 'pruebas', ?)
                """,
                verificationId,
                userId,
                "carnet-" + userId + ".pdf",
                "ruta/" + userId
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
        return verifiedSession("cliente.flujo%d@gmail.com".formatted(SEQUENCE.incrementAndGet()), "");
    }

    private Session student() throws Exception {
        return verifiedSession(
                "estudiante.flujo%d@uni.edu.ni".formatted(SEQUENCE.incrementAndGet()),
                ",\"idUniversidad\":3,\"idCarrera\":33"
        );
    }

    /** Registra la cuenta por la API y le aprueba la identidad, que Didit resolveria afuera. */
    private Session verifiedSession(String correo, String extraFields) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Prueba","apellido":"Flujo","correo":"%s","password":"Clave12345"%s}
                                """.formatted(correo, extraFields)))
                .andExpect(status().isCreated());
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
                userId,
                UUID.randomUUID()
        );
        return new Session(userId, JsonPath.read(response, "$.token"));
    }
}
