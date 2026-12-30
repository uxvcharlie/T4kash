package com.t4kash.api;

import com.jayway.jsonpath.JsonPath;
import com.t4kash.api.finance.repository.MetodoCobroRepository;
import com.t4kash.api.finance.repository.PagoRepository;
import com.t4kash.api.finance.repository.RetiroRepository;
import com.t4kash.api.finance.service.AccountNumberCipher;
import com.t4kash.api.finance.service.AccountNumberKeyRotation;
import com.t4kash.api.finance.service.StudentBalance;
import com.t4kash.api.finance.service.StudentBalanceService;
import com.t4kash.api.identity.service.VerificationEmailService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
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
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Retiros manuales contra el esquema real: bloqueos, restricciones y transacciones incluidas. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith(OutputCaptureExtension.class)
class WithdrawalPostgresqlIntegrationTest {
    private static final String ADMIN_EMAIL = "admin.retiros@gmail.com";
    private static final String OTHER_ADMIN_EMAIL = "admin.retiros.dos@gmail.com";
    private static final String THIRD_ADMIN_EMAIL = "admin.retiros.tres@gmail.com";
    private static final String PASSWORD = "Clave12345";
    private static final String ACCOUNT_NUMBER = "36012345678";
    private static final String ENCRYPTION_KEY = "clave-vigente-de-prueba-0123456789-abcd";
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static Session admin;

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
        registry.add("app.payouts.encryption-key", () -> ENCRYPTION_KEY);
        registry.add("app.auth.admin-emails", () -> String.join(",", ADMIN_EMAIL, OTHER_ADMIN_EMAIL, THIRD_ADMIN_EMAIL));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private PagoRepository paymentRepository;

    @Autowired
    private RetiroRepository withdrawalRepository;

    @Autowired
    private MetodoCobroRepository accountRepository;

    @MockitoBean
    private VerificationEmailService emailService;

    // --- Saldo --------------------------------------------------------------

    @Test
    void theWalletOnlyCountsMoneyOfTheCurrentEnvironment() throws Exception {
        Session student = student();
        released(student, "300.00");
        payment(student, "PRODUCCION", "PAGO_LIBERADO", "1000.00");
        payment(student, "PRODUCCION", "FONDOS_RETENIDOS", "1000.00");
        payment(student, "SANDBOX", "EN_DISPUTA", "20.00");
        payment(student, "EXTERNO", "PAGO_EXTERNO_CONFIRMADO", "40.00");

        wallet(student)
                .andExpect(jsonPath("$.balanceDisponible").value(300.00))
                .andExpect(jsonPath("$.fondosRetenidos").value(20.00))
                .andExpect(jsonPath("$.totalGanado").value(340.00))
                .andExpect(jsonPath("$.enRetiro").value(0.00))
                .andExpect(jsonPath("$.totalRetirado").value(0.00))
                .andExpect(jsonPath("$.montoMinimoRetiro").value(100.00))
                .andExpect(jsonPath("$.saldoDePrueba").value(true))
                .andExpect(jsonPath("$.moneda").value("NIO"));
    }

    /** El mismo historial visto despues de pasar Pagadito a produccion. */
    @Test
    void testMoneyDisappearsWhenGoingToProduction() throws Exception {
        Session student = studentWithAccount("300.00");
        requested(student, "100.00");
        StudentBalanceService production =
                new StudentBalanceService(paymentRepository, withdrawalRepository, "produccion");

        StudentBalance balance = production.balanceOf(student.userId());
        assertThat(production.isTestMoney()).isFalse();
        assertThat(balance.available()).isEqualByComparingTo("0");
        assertThat(balance.inWithdrawal()).isEqualByComparingTo("0");
        assertThat(balance.coversWithdrawals()).isTrue();

        payment(student, "PRODUCCION", "PAGO_LIBERADO", "80.00");
        assertThat(production.balanceOf(student.userId()).available()).isEqualByComparingTo("80");
        available(student, 200.00);
    }

    @Test
    void aWithdrawalGoesFromRequestedToPaid() throws Exception {
        Session student = studentWithAccount("350.00");

        Integer id = requested(student, "250.00");
        send(get("/api/wallet/withdrawals"), student, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].idRetiro").value(id))
                .andExpect(jsonPath("$[0].monto").value(250.00))
                .andExpect(jsonPath("$[0].moneda").value("NIO"))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].esPrueba").value(true))
                .andExpect(jsonPath("$[0].nombreBanco").value("BAC"))
                .andExpect(jsonPath("$[0].ultimosCuatro").value("5678"))
                .andExpect(jsonPath("$[0].referencia").value(Matchers.nullValue()))
                .andExpect(jsonPath("$[0].motivoRechazo").value(Matchers.nullValue()))
                .andExpect(jsonPath("$[0].fechaSolicitud").isNotEmpty())
                .andExpect(jsonPath("$[0].fechaActualizacion").isNotEmpty())
                .andExpect(jsonPath("$[0].fechaPago").value(Matchers.nullValue()));
        wallet(student)
                .andExpect(jsonPath("$.balanceDisponible").value(100.00))
                .andExpect(jsonPath("$.enRetiro").value(250.00));

        // Nada salta EN_PROCESO.
        pay(id).andExpect(status().isConflict());
        take(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PROCESO"))
                .andExpect(jsonPath("$.persona.idUsuario").value(student.userId()))
                .andExpect(jsonPath("$.titular").value("Ana Prueba"))
                .andExpect(jsonPath("$.tipoCuenta").value("AHORRO"))
                .andExpect(jsonPath("$.numeroCuenta").value(ACCOUNT_NUMBER))
                .andExpect(jsonPath("$.atendidoPor.idUsuario").value(admin().userId()));
        take(id).andExpect(status().isConflict());
        cancel(student, id).andExpect(status().isConflict());
        pay(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PAGADO"))
                .andExpect(jsonPath("$.referencia").value("BAC-778"))
                .andExpect(jsonPath("$.fechaPago").isNotEmpty())
                .andExpect(jsonPath("$.numeroCuenta").value(Matchers.nullValue()));
        reject(id).andExpect(status().isConflict());
        wallet(student)
                .andExpect(jsonPath("$.balanceDisponible").value(100.00))
                .andExpect(jsonPath("$.enRetiro").value(0.00))
                .andExpect(jsonPath("$.totalRetirado").value(250.00))
                .andExpect(jsonPath("$.totalGanado").value(350.00));

        // El mas nuevo primero.
        Integer second = requested(student, "100.00");
        send(get("/api/wallet/withdrawals?page=0&size=1"), student, "")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].idRetiro").value(second));
        assertThat(jdbcTemplate.queryForList(
                "SELECT accion FROM auditoria_sistema WHERE tabla_afectada = 'retiros' AND id_registro_afectado = ?"
                        + " ORDER BY id_auditoria",
                String.class, id
        )).containsExactly("SOLICITAR_RETIRO", "TOMAR_RETIRO", "PAGAR_RETIRO");
        send(get("/api/notifications"), student, "")
                .andExpect(jsonPath("$[0].tipo").value("PAGO"))
                .andExpect(jsonPath("$[0].idReferencia").value(Matchers.nullValue()))
                .andExpect(jsonPath("$[0].mensaje").value(Matchers.containsString("BAC-778")));
    }

    @Test
    void cancellingOrRejectingReturnsTheMoney() throws Exception {
        Session student = studentWithAccount("300.00");

        Integer cancelled = requested(student, "300.00");
        cancel(student, cancelled).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADO"));
        cancel(student, cancelled).andExpect(status().isConflict());
        take(cancelled).andExpect(status().isConflict());
        available(student, 300.00);

        Integer pending = requested(student, "300.00");
        send(post("/api/admin/withdrawals/{id}/reject", pending), admin(), "{\"motivo\":\" \"}")
                .andExpect(status().isBadRequest());
        reject(pending).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADO"))
                .andExpect(jsonPath("$.motivoRechazo").value("La cuenta no existe"));
        available(student, 300.00);

        Integer inProgress = requested(student, "300.00");
        take(inProgress).andExpect(status().isOk());
        reject(inProgress).andExpect(status().isOk()).andExpect(jsonPath("$.numeroCuenta").value(Matchers.nullValue()));
        available(student, 300.00);
        send(get("/api/notifications"), student, "")
                .andExpect(jsonPath("$[0].mensaje").value(Matchers.containsString("La cuenta no existe")));
    }

    @Test
    void theAmountHasToBeValidAndCoveredByTheBalance() throws Exception {
        Session student = student();
        released(student, "150.00");
        request(student, "100.00").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("cuenta")));
        saveAccount(student).andExpect(status().isOk());

        for (String amount : List.of("0", "-100", "100.001", "null", "1e400", "\"abc\"")) {
            request(student, amount).andExpect(status().isBadRequest());
        }
        request(student, "99.99").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("100.00")));
        request(student, "150.01").andExpect(status().isConflict());

        Integer first = requested(student, "100.00");
        request(student, "50.00").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("retiro abierto")));
        take(first).andExpect(status().isOk());
        pay(first).andExpect(status().isOk());

        // Menos del minimo, solo si es todo lo que queda.
        request(student, "49.99").andExpect(status().isBadRequest());
        requested(student, "50.00");
        available(student, 0.00);
    }

    @Test
    void askingForMoneyNeedsAVerifiedIdentity() throws Exception {
        Session student = studentWithAccount("300.00");
        jdbcTemplate.update("DELETE FROM verificaciones_identidad WHERE id_usuario = ?", student.userId());

        request(student, "300.00").andExpect(status().isForbidden());
    }

    /**
     * Ningun flujo saca hoy a un pago de PAGO_LIBERADO. Si pasara (una correccion a mano), el saldo
     * no queda negativo a la vista ni se puede retirar, y administracion se entera antes de pagar.
     */
    @Test
    void aReleasedPaymentThatIsLaterRevokedIsNoticedBeforePaying() throws Exception {
        Session student = studentWithAccount("300.00");
        Integer id = requested(student, "200.00");
        jdbcTemplate.update("UPDATE pagos SET estado_pago = 'PAGO_REVOCADO' WHERE id_estudiante = ?", student.userId());

        available(student, 0.00);
        take(id).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("ya no cubren")));
        reject(id).andExpect(status().isOk());
        request(student, "200.00").andExpect(status().isConflict());
    }

    /** Un retiro de prueba no se paga con dinero real, ni al reves. */
    @Test
    void aWithdrawalOfAnotherEnvironmentCannotBePaid() throws Exception {
        Session student = studentWithAccount("300.00");
        Integer id = requested(student, "200.00");
        jdbcTemplate.update("UPDATE retiros SET entorno_pago = 'PRODUCCION' WHERE id_retiro = ?", id);

        available(student, 300.00);
        take(id).andExpect(status().isConflict());
        jdbcTemplate.update(
                "UPDATE retiros SET estado_retiro = 'EN_PROCESO', id_admin = ? WHERE id_retiro = ?", admin().userId(), id
        );
        pay(id).andExpect(status().isConflict());
        reject(id).andExpect(status().isOk());
    }

    // --- Simultaneidad ------------------------------------------------------

    @Test
    void twoSimultaneousRequestsLeaveASingleWithdrawal() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session student = studentWithAccount("300.00");

            List<Integer> statuses = simultaneously(
                    () -> code(request(student, "200.00")),
                    () -> code(request(student, "200.00"))
            );

            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
            available(student, 100.00);
        }
    }

    /** Sin el bloqueo, la solicitud leeria el saldo de antes de que se pagara el otro retiro. */
    @Test
    void theBalanceIsReadOnlyAfterLockingTheAccount() throws Exception {
        Session student = studentWithAccount("300.00");
        try (var executor = Executors.newSingleThreadExecutor()) {
            Future<Integer> late = transactionTemplate.execute(status -> {
                jdbcTemplate.queryForList(
                        "SELECT 1 FROM usuarios WHERE id_usuario = ? FOR NO KEY UPDATE", student.userId()
                );
                Future<Integer> request = executor.submit(() -> code(request(student, "300.00")));
                waitUntilSomeoneIsBlocked();
                jdbcTemplate.update(
                        """
                        INSERT INTO retiros (id_usuario, id_metodo_cobro, monto, entorno_pago, estado_retiro,
                                             id_admin, referencia, fecha_pago)
                        SELECT id_usuario, id_metodo_cobro, 300, 'SANDBOX', 'PAGADO', ?, 'REF', CURRENT_TIMESTAMP
                        FROM metodos_cobro_usuario WHERE id_usuario = ?
                        """,
                        adminId(), student.userId()
                );
                return request;
            });
            assertThat(late.get(20, TimeUnit.SECONDS)).isEqualTo(409);
        }
        assertThat(count("retiros WHERE id_usuario = " + student.userId())).isEqualTo(1);
    }

    @Test
    void cancellingAndTakingAtTheSameTimeHasASingleWinner() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session student = studentWithAccount("300.00");
            Integer id = requested(student, "300.00");

            List<Integer> statuses = simultaneously(() -> code(cancel(student, id)), () -> code(take(id)));

            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            assertThat(state(id)).isEqualTo(statuses.getFirst() == 200 ? "CANCELADO" : "EN_PROCESO");
            available(student, statuses.getFirst() == 200 ? 300.00 : 0.00);
        }
    }

    @Test
    void payingTwiceAtTheSameTimeNotifiesOnce() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session student = studentWithAccount("300.00");
            Integer id = requested(student, "300.00");
            take(id).andExpect(status().isOk());

            assertThat(simultaneously(() -> code(pay(id)), () -> code(pay(id)))).containsExactlyInAnyOrder(200, 409);

            assertThat(count("notificaciones WHERE mensaje LIKE '%BAC-778%' AND id_usuario = " + student.userId()))
                    .isEqualTo(1);
            assertThat(count("auditoria_sistema WHERE accion = 'PAGAR_RETIRO' AND id_registro_afectado = " + id))
                    .isEqualTo(1);
        }
    }

    @Test
    void withdrawingWhileTheAccountIsBeingDeletedNeverLosesMoney() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session student = studentWithAccount("300.00");

            assertThat(simultaneously(
                    () -> code(request(student, "300.00")), () -> code(deleteAccount(student))
            )).containsExactly(201, 409);
        }
    }

    @Test
    void theLastPaymentAndTheDeletionOfTheAccountDoNotCollide() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session student = studentWithAccount("300.00");
            Integer id = requested(student, "300.00");
            take(id).andExpect(status().isOk());

            List<Integer> statuses = simultaneously(() -> code(pay(id)), () -> code(deleteAccount(student)));

            assertThat(statuses.getFirst()).isEqualTo(200);
            assertThat(statuses.getLast()).isIn(204, 409);
            assertThat(state(id)).isEqualTo("PAGADO");
        }
    }

    @Test
    void anAccountNumberIsNeverSavedOnADeletedAccount() throws Exception {
        for (int round = 0; round < 5; round++) {
            Session student = student();

            List<Integer> statuses = simultaneously(
                    () -> code(saveAccount(student)), () -> code(deleteAccount(student))
            );

            assertThat(statuses.getFirst()).isIn(200, 401);
            assertThat(statuses.getLast()).isEqualTo(204);
            assertThat(count("metodos_cobro_usuario WHERE numero_cuenta IS NOT NULL AND id_usuario = "
                    + student.userId())).isZero();
        }
    }

    // --- Cuenta para recibir --------------------------------------------------

    @Test
    void thePayoutAccountNeverShowsTheWholeNumber() throws Exception {
        Session student = student();
        send(get("/api/wallet/payout-account"), student, "").andExpect(status().isNoContent());
        send(delete("/api/wallet/payout-account"), student, "").andExpect(status().isNoContent());

        saveAccount(student).andExpect(status().isOk());
        String body = send(get("/api/wallet/payout-account"), student, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.banco").value("BAC"))
                .andExpect(jsonPath("$.nombreBanco").value("BAC"))
                .andExpect(jsonPath("$.tipoCuenta").value("AHORRO"))
                .andExpect(jsonPath("$.titular").value("Ana Prueba"))
                .andExpect(jsonPath("$.ultimosCuatro").value("5678"))
                .andExpect(jsonPath("$.fechaActualizacion").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(ACCOUNT_NUMBER);
        // Dos personas pueden compartir una cuenta.
        saveAccount(student()).andExpect(status().isOk());

        send(delete("/api/wallet/payout-account"), student, "").andExpect(status().isNoContent());
        send(get("/api/wallet/payout-account"), student, "").andExpect(status().isNoContent());
        assertThat(count("metodos_cobro_usuario WHERE id_usuario = " + student.userId())).isZero();
    }

    @Test
    void thePayoutAccountIsValidatedWithoutRepeatingTheNumber() throws Exception {
        Session student = student();
        for (String[] data : new String[][] {
                {"OTRO", "AHORRO", "Ana Prueba", ACCOUNT_NUMBER}, {"BAC", "OTRA", "Ana Prueba", ACCOUNT_NUMBER},
                {"BAC", "AHORRO", " ", ACCOUNT_NUMBER}, {"BAC", "AHORRO", "Ana Prueba", "12345"},
                {"BAC", "AHORRO", "Ana Prueba", "123456789012345678901"}, {"BAC", "AHORRO", "Ana Prueba", "36012345678a"}
        }) {
            String response = saveAccount(student, data[0], data[1], data[2], data[3], PASSWORD)
                    .andExpect(status().isBadRequest())
                    .andReturn().getResponse().getContentAsString();
            assertThat(response).doesNotContain(data[3]);
        }
        assertThat(count("metodos_cobro_usuario WHERE id_usuario = " + student.userId())).isZero();
    }

    @Test
    void changingThePayoutAccountNeedsThePasswordAndTellsThePerson() throws Exception {
        Session student = studentWithAccount("300.00");
        Integer paid = requested(student, "100.00");
        saveAccount(student, "BANPRO", "CORRIENTE", "Otra Persona", "99988877766", PASSWORD)
                .andExpect(status().isConflict());
        send(delete("/api/wallet/payout-account"), student, "").andExpect(status().isConflict());
        take(paid).andExpect(status().isOk());
        saveAccount(student, "BANPRO", "CORRIENTE", "Otra Persona", "99988877766", PASSWORD)
                .andExpect(status().isConflict());
        pay(paid).andExpect(status().isOk());

        saveAccount(student, "BANPRO", "CORRIENTE", "Otra Persona", "99988877766", "Incorrecta1")
                .andExpect(status().isBadRequest());
        send(get("/api/wallet/payout-account"), student, "").andExpect(jsonPath("$.banco").value("BAC"));
        saveAccount(student, "BANPRO", "CORRIENTE", "Otra Persona", "999-888 77766", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreBanco").value("Banpro"))
                .andExpect(jsonPath("$.ultimosCuatro").value("7766"));
        send(get("/api/notifications"), student, "")
                .andExpect(jsonPath("$[0].tipo").value("PAGO"))
                .andExpect(jsonPath("$[0].mensaje").value(Matchers.containsString("7766")));

        // El retiro ya pagado sigue diciendo a que cuenta fue.
        Integer second = requested(student, "100.00");
        send(get("/api/wallet/withdrawals"), student, "")
                .andExpect(jsonPath("$[0].idRetiro").value(second))
                .andExpect(jsonPath("$[0].ultimosCuatro").value("7766"))
                .andExpect(jsonPath("$[1].nombreBanco").value("BAC"))
                .andExpect(jsonPath("$[1].ultimosCuatro").value("5678"));
    }

    @Test
    void wrongPasswordsWhenChangingThePayoutAccountAreLimited() throws Exception {
        Session student = student();
        for (int attempt = 0; attempt < 5; attempt++) {
            saveAccount(student, "BAC", "AHORRO", "Ana Prueba", ACCOUNT_NUMBER, "Incorrecta1")
                    .andExpect(status().isBadRequest());
        }
        saveAccount(student).andExpect(status().isTooManyRequests());
        deleteAccount(student).andExpect(status().isTooManyRequests());
    }

    // --- Permisos y privacidad ------------------------------------------------

    @Test
    void onlyAdministratorsHandleWithdrawalsAndNobodyTouchesSomeoneElses() throws Exception {
        Session student = studentWithAccount("300.00");
        Session other = student();
        Integer id = requested(student, "300.00");

        cancel(other, id).andExpect(status().isNotFound());
        send(get("/api/wallet/withdrawals"), other, "").andExpect(jsonPath("$").isEmpty());
        for (MockHttpServletRequestBuilder request : List.of(
                get("/api/admin/withdrawals"),
                post("/api/admin/withdrawals/{id}/take", id),
                post("/api/admin/withdrawals/{id}/pay", id),
                post("/api/admin/withdrawals/{id}/reject", id)
        )) {
            send(request, student, "{\"referencia\":\"X\",\"motivo\":\"X\"}").andExpect(status().isForbidden());
        }
        assertThat(state(id)).isEqualTo("PENDIENTE");
        take(999999).andExpect(status().isNotFound());
        cancel(student, 999999).andExpect(status().isNotFound());
        send(get("/api/admin/withdrawals?estado=OTRO"), admin(), "").andExpect(status().isBadRequest());

        Session adminWithMoney = session(OTHER_ADMIN_EMAIL, "");
        released(adminWithMoney, "300.00");
        saveAccount(adminWithMoney).andExpect(status().isOk());
        Integer own = requested(adminWithMoney, "300.00");
        for (String action : List.of("take", "pay", "reject")) {
            send(post("/api/admin/withdrawals/{id}/" + action, own), adminWithMoney,
                    "{\"referencia\":\"X\",\"motivo\":\"X\"}").andExpect(status().isForbidden());
        }
        take(own).andExpect(status().isOk());
        send(post("/api/admin/withdrawals/{id}/pay", own), adminWithMoney, "{\"referencia\":\"X\"}")
                .andExpect(status().isForbidden());
    }

    /** Si otra persona lo rechazara mientras se transfiere, el monto volveria al saldo ya pagado. */
    @Test
    void onlyWhoTookAWithdrawalCanCloseIt() throws Exception {
        Session taker = session(THIRD_ADMIN_EMAIL, "");
        Session student = studentWithAccount("600.00");
        Integer id = requested(student, "300.00");
        send(post("/api/admin/withdrawals/{id}/take", id), taker, "").andExpect(status().isOk());

        reject(id).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("otra persona")));
        pay(id).andExpect(status().isConflict());
        assertThat(state(id)).isEqualTo("EN_PROCESO");
        available(student, 300.00);
        send(post("/api/admin/withdrawals/{id}/pay", id), taker, "{\"referencia\":\"BAC-9\"}")
                .andExpect(status().isOk());

        // Quien lo tomo dejo de administrar: el retiro no puede quedar trabado para siempre.
        Integer abandoned = requested(student, "300.00");
        send(post("/api/admin/withdrawals/{id}/take", abandoned), taker, "").andExpect(status().isOk());
        jdbcTemplate.update("DELETE FROM usuario_roles WHERE id_usuario = ?", taker.userId());
        reject(abandoned).andExpect(status().isOk());
        available(student, 300.00);
    }

    @Test
    void administratorsAreToldAboutANewWithdrawal() throws Exception {
        admin();
        Session student = studentWithAccount("300.00");
        requested(student, "287.00");

        send(get("/api/notifications"), admin(), "")
                .andExpect(jsonPath("$[0].titulo").value("Hay un retiro por pagar"))
                .andExpect(jsonPath("$[0].mensaje").value(Matchers.containsString("287.00")))
                .andExpect(jsonPath("$[0].mensaje").value(Matchers.containsString("prueba")));
        assertThat(count("notificaciones WHERE titulo = 'Hay un retiro por pagar' AND id_usuario = " + student.userId()))
                .isZero();
    }

    @Test
    void theAccountNumberOnlyAppearsWhileAnAdministratorIsPaying(CapturedOutput output) throws Exception {
        Session student = studentWithAccount("300.00");
        Integer id = requested(student, "300.00");
        String row = "$[?(@.idRetiro == %d)].numeroCuenta".formatted(id);
        adminList("PENDIENTE").andExpect(jsonPath(row).value(Matchers.contains(Matchers.nullValue())));
        take(id).andExpect(status().isOk());
        adminList("EN_PROCESO").andExpect(jsonPath(row).value(Matchers.contains(ACCOUNT_NUMBER)));
        String own = send(get("/api/wallet/withdrawals"), student, "").andReturn().getResponse().getContentAsString();
        assertThat(own).doesNotContain(ACCOUNT_NUMBER);
        // Un descuido al escribir no puede dejar el numero en avisos ni en auditoria.
        send(post("/api/admin/withdrawals/{id}/pay", id), admin(), "{\"referencia\":\"cuenta 360-1234 5678\"}")
                .andExpect(status().isBadRequest());
        send(post("/api/admin/withdrawals/{id}/reject", id), admin(), "{\"motivo\":\"No existe la 36012345678\"}")
                .andExpect(status().isBadRequest());
        pay(id).andExpect(status().isOk());
        adminList("PAGADO").andExpect(jsonPath(row).value(Matchers.contains(Matchers.nullValue())));

        for (String table : List.of("auditoria_sistema", "notificaciones", "retiros", "intentos_login")) {
            assertThat(jdbcTemplate.queryForList("SELECT CAST(t AS text) FROM " + table + " t", String.class))
                    .as(table).noneMatch(text -> text.contains(ACCOUNT_NUMBER));
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT referencia_tokenizada FROM metodos_cobro_usuario WHERE id_usuario = ?",
                String.class, student.userId()
        )).doesNotContain("5678901").doesNotContain(ACCOUNT_NUMBER);
        assertThat(output.getAll()).doesNotContain(ACCOUNT_NUMBER);
    }

    @Test
    void administratorsSeeTheOldestRequestFirst() throws Exception {
        Integer first = requested(studentWithAccount("300.00"), "300.00");
        Integer second = requested(studentWithAccount("300.00"), "300.00");
        jdbcTemplate.update(
                "UPDATE retiros SET fecha_solicitud = fecha_solicitud - interval '1 year' WHERE id_retiro = ?", second
        );

        List<Integer> ids = JsonPath.read(
                adminList("PENDIENTE").andReturn().getResponse().getContentAsString(), "$[*].idRetiro"
        );
        assertThat(ids).startsWith(second).containsSubsequence(second, first);
    }

    // --- Eliminar la cuenta -----------------------------------------------------

    @Test
    void theAccountCanBeDeletedOnceTheMoneyWasWithdrawn() throws Exception {
        Session student = studentWithAccount("300.00");
        payment(student, "PRODUCCION", "PAGO_LIBERADO", "1000.00");
        deleteAccount(student).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("saldo disponible")));
        Integer id = requested(student, "300.00");
        deleteAccount(student).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("retiro abierto")));
        take(id).andExpect(status().isOk());
        deleteAccount(student).andExpect(status().isConflict());
        pay(id).andExpect(status().isOk());

        deleteAccount(student).andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForMap(
                "SELECT titular, numero_cuenta, ultimos_cuatro FROM metodos_cobro_usuario WHERE id_usuario = ?",
                student.userId()
        )).containsEntry("titular", null).containsEntry("numero_cuenta", null).containsEntry("ultimos_cuatro", null);
        assertThat(state(id)).isEqualTo("PAGADO");
        adminList("PAGADO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.idRetiro == %d)].monto", id).value(300.00));
    }

    // --- Esquema ------------------------------------------------------------------

    @Test
    void theAccountNumberIsStoredEncrypted() throws Exception {
        Session student = studentWithAccount("300.00");

        assertThat(storedNumber(student)).startsWith("v1.").doesNotContain(ACCOUNT_NUMBER);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE metodos_cobro_usuario SET numero_cuenta = ? WHERE id_usuario = ?",
                ACCOUNT_NUMBER, student.userId()
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    /** Los numeros guardados antes de cifrar y los de una clave anterior se renuevan al arrancar. */
    @Test
    void theNumbersAlreadyStoredAreEncryptedWithTheCurrentKey() throws Exception {
        Session plain = studentWithAccount("300.00");
        Session oldKey = studentWithAccount("300.00");
        Session lostKey = studentWithAccount("300.00");
        String previous = "clave-anterior-de-prueba-0123456789-abc";
        storeAsIs(plain, ACCOUNT_NUMBER);
        storeAsIs(oldKey, new AccountNumberCipher(previous, "", true).encrypt(ACCOUNT_NUMBER, contextOf(oldKey)));
        String unreadable = new AccountNumberCipher("clave-perdida-de-prueba-0123456789-abc", "", true)
                .encrypt(ACCOUNT_NUMBER, contextOf(lostKey));
        storeAsIs(lostKey, unreadable);

        AccountNumberCipher rotated = new AccountNumberCipher(ENCRYPTION_KEY, previous, true);
        new AccountNumberKeyRotation(accountRepository, rotated).afterSingletonsInstantiated();

        for (Session student : List.of(plain, oldKey)) {
            assertThat(rotated.usesCurrentKey(storedNumber(student))).isTrue();
            Integer id = requested(student, "300.00");
            take(id).andExpect(status().isOk()).andExpect(jsonPath("$.numeroCuenta").value(ACCOUNT_NUMBER));
            reject(id).andExpect(status().isOk());
        }
        // Con la clave perdida no se toca nada, y quien paga se entera en vez de ver un numero malo.
        assertThat(storedNumber(lostKey)).isEqualTo(unreadable);
        Integer id = requested(lostKey, "300.00");
        take(id).andExpect(status().isConflict());
        assertThat(state(id)).isEqualTo("PENDIENTE");
        reject(id).andExpect(status().isOk());
    }

    private String storedNumber(Session student) {
        return jdbcTemplate.queryForObject(
                "SELECT numero_cuenta FROM metodos_cobro_usuario WHERE id_usuario = ?", String.class, student.userId()
        );
    }

    private String contextOf(Session student) {
        return jdbcTemplate.queryForObject(
                "SELECT id_usuario || ':' || referencia_tokenizada FROM metodos_cobro_usuario WHERE id_usuario = ?",
                String.class, student.userId()
        );
    }

    /** Como quedo una fila escrita antes de esta version, cuando la base no exigia el cifrado. */
    private void storeAsIs(Session student, String number) {
        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.execute("ALTER TABLE metodos_cobro_usuario DROP CONSTRAINT ck_metodos_cobro_numero_cifrado");
            jdbcTemplate.update(
                    "UPDATE metodos_cobro_usuario SET numero_cuenta = ? WHERE id_usuario = ?", number, student.userId()
            );
            jdbcTemplate.execute("""
                    ALTER TABLE metodos_cobro_usuario ADD CONSTRAINT ck_metodos_cobro_numero_cifrado
                    CHECK (numero_cuenta LIKE 'v1.%') NOT VALID
                    """);
        });
    }

    @Test
    void theDatabaseRejectsWhatTheServiceShouldNeverWrite() throws Exception {
        Session student = studentWithAccount("300.00");
        Integer id = requested(student, "300.00");
        for (String change : List.of(
                "monto = 0", "entorno_pago = 'EXTERNO'", "estado_retiro = 'OTRO'", "estado_retiro = 'EN_PROCESO'",
                "estado_retiro = 'PAGADO', id_admin = " + adminId(),
                "estado_retiro = 'RECHAZADO', id_admin = " + adminId(),
                "estado_retiro = 'EN_PROCESO', id_admin = id_usuario"
        )) {
            assertThatThrownBy(() -> jdbcTemplate.update("UPDATE retiros SET " + change + " WHERE id_retiro = ?", id))
                    .as(change).isInstanceOf(DataIntegrityViolationException.class);
        }
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO retiros (id_usuario, id_metodo_cobro, monto, entorno_pago)
                SELECT id_usuario, id_metodo_cobro, 1, 'PRODUCCION' FROM retiros WHERE id_retiro = ?
                """, id
        )).hasMessageContaining("uq_retiros_abierto");
    }

    // --- Ayudas ---------------------------------------------------------------------

    private record Session(Integer userId, String token) { }

    private Session student() throws Exception {
        return session(
                "estudiante.retiro%d@uni.edu.ni".formatted(SEQUENCE.incrementAndGet()),
                ",\"idUniversidad\":3,\"idCarrera\":33"
        );
    }

    private Session studentWithAccount(String balance) throws Exception {
        Session student = student();
        released(student, balance);
        saveAccount(student).andExpect(status().isOk());
        return student;
    }

    private Session admin() throws Exception {
        if (admin == null) {
            admin = session(ADMIN_EMAIL, "");
        }
        return admin;
    }

    /** Para usar dentro de lambdas que no admiten excepciones. */
    private Integer adminId() {
        try {
            return admin().userId();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void waitUntilSomeoneIsBlocked() {
        for (int attempt = 0; attempt < 100; attempt++) {
            if (count("pg_stat_activity WHERE wait_event_type = 'Lock'") > 0) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException exception) {
                throw new IllegalStateException(exception);
            }
        }
    }

    private void released(Session student, String amount) {
        payment(student, "SANDBOX", "PAGO_LIBERADO", amount);
    }

    private void payment(Session student, String environment, String state, String amount) {
        Integer clientId = adminId();
        boolean cash = "EXTERNO".equals(environment);
        Integer taskId = jdbcTemplate.queryForObject(
                """
                INSERT INTO tareas (titulo, descripcion, presupuesto, estado_tarea, id_categoria, id_cliente,
                                    tipo_oportunidad)
                VALUES ('Trabajo', 'Prueba', 100, 'ASIGNADA', 1, ?, 'TAREA') RETURNING id_tarea
                """,
                Integer.class, clientId
        );
        Integer jobId = jdbcTemplate.queryForObject(
                """
                INSERT INTO trabajos_asignados (id_tarea, id_estudiante, estado_trabajo)
                VALUES (?, ?, 'FINALIZADO') RETURNING id_trabajo
                """,
                Integer.class, taskId, studentRow(student)
        );
        jdbcTemplate.update(
                """
                INSERT INTO pagos (id_trabajo, id_cliente, id_estudiante, monto_estudiante, monto_total_cliente,
                                   porcentaje_comision_plataforma, estado_pago, entorno_pago, proveedor_pago,
                                   metodo_pago)
                VALUES (?, ?, ?, CAST(? AS numeric), CAST(? AS numeric), 0, ?, ?, ?, ?)
                """,
                jobId, clientId, student.userId(), amount, amount, state, environment,
                cash ? "EXTERNO" : "PAGADITO", cash ? "EFECTIVO" : "PAGADITO"
        );
    }

    private Integer studentRow(Session student) {
        jdbcTemplate.update(
                "INSERT INTO usuarios_estudiantes (id_usuario, id_carrera) VALUES (?, 33) ON CONFLICT DO NOTHING",
                student.userId()
        );
        return student.userId();
    }

    private ResultActions saveAccount(Session user) throws Exception {
        return saveAccount(user, "BAC", "AHORRO", " Ana  Prueba ", "360-1234 5678", PASSWORD);
    }

    private ResultActions saveAccount(
            Session user, String bank, String type, String holder, String number, String password
    ) throws Exception {
        return send(put("/api/wallet/payout-account"), user, """
                {"banco":"%s","tipoCuenta":"%s","titular":"%s","numeroCuenta":"%s","password":"%s"}
                """.formatted(bank, type, holder, number, password));
    }

    private ResultActions request(Session user, String amount) throws Exception {
        return send(post("/api/wallet/withdrawals"), user, "{\"monto\":%s}".formatted(amount));
    }

    private Integer requested(Session user, String amount) throws Exception {
        return JsonPath.read(
                request(user, amount).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.idRetiro"
        );
    }

    private ResultActions cancel(Session user, Integer id) throws Exception {
        return send(post("/api/wallet/withdrawals/{id}/cancel", id), user, "");
    }

    private ResultActions take(Integer id) throws Exception {
        return send(post("/api/admin/withdrawals/{id}/take", id), admin(), "");
    }

    private ResultActions pay(Integer id) throws Exception {
        return send(post("/api/admin/withdrawals/{id}/pay", id), admin(), "{\"referencia\":\" BAC-778 \"}");
    }

    private ResultActions reject(Integer id) throws Exception {
        return send(post("/api/admin/withdrawals/{id}/reject", id), admin(), "{\"motivo\":\"La cuenta no existe\"}");
    }

    private ResultActions adminList(String state) throws Exception {
        return send(get("/api/admin/withdrawals?page=0&size=100&estado=" + state), admin(), "")
                .andExpect(status().isOk());
    }

    private ResultActions deleteAccount(Session user) throws Exception {
        return send(post("/api/account/delete"), user, "{\"password\":\"%s\"}".formatted(PASSWORD));
    }

    private ResultActions wallet(Session user) throws Exception {
        return send(get("/api/wallet"), user, "").andExpect(status().isOk());
    }

    private void available(Session user, double amount) throws Exception {
        wallet(user).andExpect(jsonPath("$.balanceDisponible").value(amount));
    }

    private String state(Integer id) {
        return jdbcTemplate.queryForObject("SELECT estado_retiro FROM retiros WHERE id_retiro = ?", String.class, id);
    }

    private long count(String fromClause) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + fromClause, Long.class);
    }

    private Integer code(ResultActions result) {
        return result.andReturn().getResponse().getStatus();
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

    private ResultActions send(MockHttpServletRequestBuilder request, Session session, String body)
            throws Exception {
        return mockMvc.perform(request
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /** Registra la cuenta por la API y le aprueba la identidad, que Didit resolveria afuera. */
    private Session session(String correo, String extraFields) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Ana","apellido":"Prueba","correo":"%s","password":"%s"%s}
                                """.formatted(correo, PASSWORD, extraFields)))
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
                userId, UUID.randomUUID()
        );
        return new Session(userId, JsonPath.read(response, "$.token"));
    }
}
