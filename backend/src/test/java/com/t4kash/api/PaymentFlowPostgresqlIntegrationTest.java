package com.t4kash.api;

import com.jayway.jsonpath.JsonPath;
import com.t4kash.api.exception.PaymentProviderException;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.finance.service.PagaditoClient;
import com.t4kash.api.finance.service.PagaditoWebhookVerifier;
import com.t4kash.api.finance.service.PaymentService;
import com.t4kash.api.identity.service.VerificationEmailService;
import com.t4kash.api.maintenance.DeadlineJobs;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Flujo de pagos contra el esquema real: las restricciones de la base, los
 * bloqueos y las transacciones no se ven con repositorios simulados.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class PaymentFlowPostgresqlIntegrationTest {
    private static final String ADMIN_EMAIL = "admin.pagos@gmail.com";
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
    private PaymentService paymentService;

    @Autowired
    private DeadlineJobs deadlineJobs;

    @MockitoBean
    private VerificationEmailService emailService;

    @MockitoBean
    private PagaditoClient pagaditoClient;

    @MockitoBean
    private PagaditoWebhookVerifier webhookVerifier;

    @BeforeEach
    void providerIssuesOneTokenPerCheckout() {
        when(pagaditoClient.checkout(anyString(), any(), anyString(), anyString()))
                .thenAnswer(invocation -> newCheckout());
        when(webhookVerifier.verify(any(), any(), any())).thenReturn(true);
    }

    @Test
    void disputeCanBeOpenedAndResolvedForTheStudent() throws Exception {
        Job job = heldJob();
        Integer disputeId = openDispute(job.client(), job);

        assertThat(paymentState(job)).isEqualTo("EN_DISPUTA");
        // Congelado sigue siendo dinero retenido, no disponible.
        wallet(job.student())
                .andExpect(jsonPath("$.fondosRetenidos").value(95.00))
                .andExpect(jsonPath("$.balanceDisponible").value(0.00));

        resolveDispute(disputeId, "LIBERAR_ESTUDIANTE", "El trabajo cumple con lo acordado.")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoDisputa").value("RESUELTA_ESTUDIANTE"));

        assertThat(paymentState(job)).isEqualTo("PAGO_LIBERADO");
        wallet(job.student())
                .andExpect(jsonPath("$.fondosRetenidos").value(0.00))
                .andExpect(jsonPath("$.balanceDisponible").value(95.00))
                .andExpect(jsonPath("$.totalGanado").value(95.00));
    }

    @Test
    void disputeCanBeOpenedAndResolvedForTheClient() throws Exception {
        Job job = heldJob();
        Integer disputeId = openDispute(job.student(), job);

        // 900 caracteres: el DTO admite hasta 1000 y el reembolso guarda ese mismo texto.
        resolveDispute(disputeId, "REEMBOLSAR_CLIENTE", "Incumplido. ".repeat(75))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoDisputa").value("RESUELTA_CLIENTE"));

        assertThat(paymentState(job)).isEqualTo("REEMBOLSADO");
        wallet(job.student())
                .andExpect(jsonPath("$.fondosRetenidos").value(0.00))
                .andExpect(jsonPath("$.balanceDisponible").value(0.00))
                .andExpect(jsonPath("$.totalGanado").value(0.00));
        wallet(job.client())
                .andExpect(jsonPath("$.reembolsos[0].montoReembolso").value(110.00))
                .andExpect(jsonPath("$.movimientos[0].saldoAfectado").value("REEMBOLSADO"));
    }

    /** Los retiros cuentan con esto: ni Pagadito ni una disputa tardia sacan dinero ya liberado. */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void aReleasedPaymentStaysReleased(CapturedOutput output) throws Exception {
        Job job = heldJob();
        resolveDispute(openDispute(job.client(), job), "LIBERAR_ESTUDIANTE", "Cumple con lo acordado.")
                .andExpect(status().isOk());

        webhook(column(job, "referencia_comercio"), column(job, "referencia_proveedor"), "REVOKED")
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/payments/{id}/disputes", job.paymentId())
                        .header(HttpHeaders.AUTHORIZATION, job.client().bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivo":"Entrega","descripcion":"Me arrepentí después de pagar.",
                                 "solucionSolicitada":"REEMBOLSO_CLIENTE"}
                                """))
                .andExpect(status().isConflict());

        assertThat(paymentState(job)).isEqualTo("PAGO_LIBERADO");
        wallet(job.student()).andExpect(jsonPath("$.balanceDisponible").value(95.00));
        // No se deshace solo, pero tiene que quedar a la vista: ese dinero ya no esta.
        assertThat(output.getAll()).contains("Pagadito revoco el pago " + job.paymentId());
    }

    @Test
    void paidTokenOfOneJobCannotConfirmAnother() throws Exception {
        Job cheap = heldJob();
        Job expensive = pendingJob();
        String paidToken = column(cheap, "referencia_proveedor");

        mockMvc.perform(get("/api/payments/pagadito/return")
                        .queryParam("token", paidToken)
                        .queryParam("ern", column(expensive, "referencia_comercio")))
                .andExpect(status().isConflict());

        assertThat(paymentState(expensive)).isEqualTo("PENDIENTE_PAGO");
        assertThat(column(expensive, "referencia_proveedor")).isNull();
    }

    @Test
    void raisingTheBudgetDoesNotChangeWhatAPendingApplicationIsWorth() throws Exception {
        Job job = pendingJobAfterRaisingTheBudgetTo("500");

        assertThat(jdbcTemplate.queryForObject(
                "SELECT monto_total_cliente FROM pagos WHERE id_pago = ?",
                BigDecimal.class,
                job.paymentId()
        )).isEqualByComparingTo("110.00");
    }

    @Test
    void paymentOnTheReplacedLinkIsAppliedAndTheSecondChargeIsQueuedForRefund() throws Exception {
        Job job = pendingJob();
        checkout(job).andExpect(status().isOk());
        String firstToken = column(job, "referencia_proveedor");
        String firstReference = column(job, "referencia_comercio");
        expireCheckout(job);
        providerReports(firstToken, "EXPIRED");
        checkout(job).andExpect(status().isOk());
        String secondToken = column(job, "referencia_proveedor");
        String secondReference = column(job, "referencia_comercio");
        assertThat(secondToken).isNotEqualTo(firstToken);

        webhook(firstReference, firstToken, "COMPLETED").andExpect(status().isOk());

        assertThat(paymentState(job)).isEqualTo("FONDOS_RETENIDOS");
        assertThat(column(job, "referencia_proveedor")).isEqualTo(firstToken);

        webhook(secondReference, secondToken, "COMPLETED").andExpect(status().isOk());
        webhook(secondReference, secondToken, "COMPLETED").andExpect(status().isOk());

        assertThat(paymentState(job)).isEqualTo("FONDOS_RETENIDOS");
        assertThat(jdbcTemplate.queryForList(
                "SELECT estado_reembolso FROM reembolsos_pago WHERE id_pago = ? AND referencia_proveedor = ?",
                String.class,
                job.paymentId(),
                secondToken
        )).containsExactly("PENDIENTE");
        wallet(job.student()).andExpect(jsonPath("$.fondosRetenidos").value(95.00));
    }

    @Test
    void checkoutAppliesThePreviousPaymentInsteadOfChargingAgain() throws Exception {
        Job job = pendingJob();
        checkout(job).andExpect(status().isOk());
        String token = column(job, "referencia_proveedor");
        expireCheckout(job);
        providerReports(token, "COMPLETED");
        org.mockito.Mockito.clearInvocations(pagaditoClient);

        checkout(job).andExpect(status().isConflict());

        verify(pagaditoClient, never()).checkout(any(), any(), any(), any());
        assertThat(paymentState(job)).isEqualTo("FONDOS_RETENIDOS");
        assertThat(column(job, "referencia_proveedor")).isEqualTo(token);
    }

    /** Volver de Pagadito sin pagar no puede dejar al cliente esperando a que venza el enlace. */
    @Test
    void leavingPagaditoWithoutPayingGivesTheSameLinkAgain() throws Exception {
        Job job = pendingJob();
        checkout(job).andExpect(status().isOk());
        String token = column(job, "referencia_proveedor");
        providerReports(token, "REGISTERED");
        org.mockito.Mockito.clearInvocations(pagaditoClient);
        // Al volver, la app consulta el estado antes de que el cliente toque nada.
        mockMvc.perform(post("/api/payments/{id}/refresh", job.paymentId())
                        .header(HttpHeaders.AUTHORIZATION, job.client().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puedePagar").value(true));

        checkout(job)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutUrl").value(org.hamcrest.Matchers.endsWith(token)));

        verify(pagaditoClient, never()).checkout(any(), any(), any(), any());
        assertThat(column(job, "referencia_proveedor")).isEqualTo(token);
    }

    @Test
    void simultaneousCheckoutsDeliverASingleLinkWithoutHoldingAConnection() throws Exception {
        Job job = pendingJob();
        CyclicBarrier bothAtTheProvider = new CyclicBarrier(2);
        List<Boolean> insideTransaction = new ArrayList<>();
        when(pagaditoClient.checkout(anyString(), any(), anyString(), anyString()))
                .thenAnswer(invocation -> {
                    synchronized (insideTransaction) {
                        insideTransaction.add(
                                TransactionSynchronizationManager.isActualTransactionActive()
                        );
                    }
                    bothAtTheProvider.await(20, TimeUnit.SECONDS);
                    return newCheckout();
                });
        Callable<String> attempt = () -> paymentService
                .createCheckout(job.client().userId(), job.jobId())
                .checkoutUrl();

        List<String> delivered = new ArrayList<>();
        int rejected = 0;
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (Future<String> result : executor.invokeAll(List.of(attempt, attempt))) {
                try {
                    delivered.add(result.get());
                } catch (ExecutionException exception) {
                    assertThat(exception.getCause()).isInstanceOf(ResourceConflictException.class);
                    rejected++;
                }
            }
        }

        assertThat(insideTransaction).containsExactly(false, false);
        assertThat(rejected).isEqualTo(1);
        assertThat(delivered).singleElement().asString()
                .endsWith(column(job, "referencia_proveedor"));
    }

    @Test
    void eitherSideCanCancelAnUnpaidJobAndTheStudentRecoversTheSlot() throws Exception {
        Job job = pendingJob();
        Integer taskId = taskOf(job);

        cancel(job, job.student(), "{\"motivo\":\"Se me cruzó un examen.\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idTrabajo").value(job.jobId()))
                .andExpect(jsonPath("$.estadoTrabajo").value("CANCELADO"))
                .andExpect(jsonPath("$.pago.estadoPago").value("CANCELADO"))
                .andExpect(jsonPath("$.pago.puedePagar").value(false))
                .andExpect(jsonPath("$.cliente.idUsuario").value(job.client().userId()));

        assertThat(jobState(job)).isEqualTo("CANCELADO");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado_tarea FROM tareas WHERE id_tarea = ?", String.class, taskId
        )).isEqualTo("CANCELADA");
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, job.client().bearer()))
                .andExpect(jsonPath("$[0].tipo").value("TRABAJO"))
                .andExpect(jsonPath("$[0].idReferencia").value(job.jobId()))
                .andExpect(jsonPath("$[0].mensaje").value(Matchers.containsString(
                        "Se me cruzó un examen."
                )));
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT datos_despues::text FROM auditoria_sistema
                WHERE accion = 'CANCELAR_TRABAJO' AND id_registro_afectado = ? AND id_usuario = ?
                """,
                String.class,
                job.jobId(),
                job.student().userId()
        )).contains("Se me cruzó un examen.");

        cancel(job, job.client(), "").andExpect(status().isConflict());
        checkout(job).andExpect(status().isConflict());

        // Con el cupo liberado puede tener otros dos trabajos activos.
        assignAnotherJob(job.student());
        assignAnotherJob(job.student());

        Job other = pendingJob();
        cancel(other, other.client(), null).andExpect(status().isOk());
        assertThat(paymentState(other)).isEqualTo("CANCELADO");
    }

    @Test
    void jobsWithPaidMoneyOrFromOtherPeopleCannotBeCancelled() throws Exception {
        Job held = heldJob();
        cancel(held, pendingJob().client(), "").andExpect(status().isForbidden());
        cancel(held, held.client(), "").andExpect(status().isConflict());
        assertThat(paymentState(held)).isEqualTo("FONDOS_RETENIDOS");
        assertThat(jobState(held)).isEqualTo("EN_PROCESO");

        Job verifying = pendingJob();
        checkout(verifying).andExpect(status().isOk());
        providerReports(column(verifying, "referencia_proveedor"), "VERIFYING");
        cancel(verifying, verifying.student(), "").andExpect(status().isConflict());
        assertThat(paymentState(verifying)).isEqualTo("PAGO_EN_VERIFICACION");
        assertThat(jobState(verifying)).isEqualTo("PENDIENTE_PAGO");

        cancel(held, held.client(), "{\"motivo\":\"%s\"}".formatted("x".repeat(301)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancellingFindsOutThatTheClientHasJustPaid() throws Exception {
        Job job = pendingJob();
        checkout(job).andExpect(status().isOk());
        providerReports(column(job, "referencia_proveedor"), "COMPLETED");

        cancel(job, job.student(), "").andExpect(status().isConflict());

        assertThat(paymentState(job)).isEqualTo("FONDOS_RETENIDOS");
        assertThat(jobState(job)).isEqualTo("EN_PROCESO");
        assertThat(refunds(job)).isEmpty();
    }

    @Test
    void aLinkPaidAfterCancellingIsQueuedForRefundWithoutActivatingTheJob() throws Exception {
        Job job = pendingJob();
        checkout(job).andExpect(status().isOk());
        String firstToken = column(job, "referencia_proveedor");
        String firstReference = column(job, "referencia_comercio");
        expireCheckout(job);
        providerReports(firstToken, "EXPIRED");
        checkout(job).andExpect(status().isOk());
        String token = column(job, "referencia_proveedor");
        String reference = column(job, "referencia_comercio");
        // Pagadito no responde: igual se cancela, porque un cobro tardio queda por devolver.
        when(pagaditoClient.getStatus(eq(token))).thenThrow(new PaymentProviderException("Sin respuesta."));
        cancel(job, job.client(), "").andExpect(status().isOk());

        webhook(reference, token, "COMPLETED").andExpect(status().isOk());
        webhook(reference, token, "COMPLETED").andExpect(status().isOk());

        assertThat(refunds(job)).containsExactly("PENDIENTE " + token);
        assertThat(paymentState(job)).isEqualTo("CANCELADO");
        assertThat(jobState(job)).isEqualTo("CANCELADO");
        wallet(job.student())
                .andExpect(jsonPath("$.fondosRetenidos").value(0.00))
                .andExpect(jsonPath("$.totalGanado").value(0.00));
        wallet(job.client())
                .andExpect(jsonPath("$.reembolsos[0].montoReembolso").value(110.00))
                .andExpect(jsonPath("$.reembolsos[0].estadoReembolso").value("PENDIENTE"));
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, job.client().bearer()))
                .andExpect(jsonPath("$[0].tipo").value("PAGO"))
                .andExpect(jsonPath("$[0].idReferencia").value(job.jobId()));

        // El enlace reemplazado es otro cobro real, y tambien se devuelve.
        providerReports(firstToken, "COMPLETED");
        mockMvc.perform(get("/api/payments/pagadito/return")
                        .queryParam("token", firstToken)
                        .queryParam("ern", firstReference))
                .andExpect(status().isOk());
        assertThat(refunds(job)).containsExactlyInAnyOrder("PENDIENTE " + token, "PENDIENTE " + firstToken);

        webhook(reference, token, "EXPIRED").andExpect(status().isOk());
        assertThat(paymentState(job)).isEqualTo("CANCELADO");
    }

    @Test
    void cancellingWhileThePaymentArrivesNeverLosesTheMoney() throws Exception {
        for (int round = 0; round < 5; round++) {
            Job job = pendingJob();
            checkout(job).andExpect(status().isOk());
            String token = column(job, "referencia_proveedor");
            String reference = column(job, "referencia_comercio");
            providerReports(token, "REGISTERED");
            CyclicBarrier start = new CyclicBarrier(2);
            Callable<Integer> cancellation = () -> {
                start.await(20, TimeUnit.SECONDS);
                return cancel(job, job.student(), "").andReturn().getResponse().getStatus();
            };
            Callable<Integer> charge = () -> {
                start.await(20, TimeUnit.SECONDS);
                return webhook(reference, token, "COMPLETED").andReturn().getResponse().getStatus();
            };

            int cancelled;
            try (var executor = Executors.newFixedThreadPool(2)) {
                List<Future<Integer>> results = executor.invokeAll(List.of(cancellation, charge));
                cancelled = results.get(0).get();
                assertThat(results.get(1).get()).isEqualTo(200);
            }

            if (cancelled == 200) {
                assertThat(List.of(paymentState(job), jobState(job))).containsExactly("CANCELADO", "CANCELADO");
                assertThat(refunds(job)).containsExactly("PENDIENTE " + token);
            } else {
                assertThat(cancelled).isEqualTo(409);
                assertThat(List.of(paymentState(job), jobState(job)))
                        .containsExactly("FONDOS_RETENIDOS", "EN_PROCESO");
                assertThat(refunds(job)).isEmpty();
            }
        }
    }

    @Test
    void aCheckoutBeingCreatedDuringTheCancellationIsNotDelivered() throws Exception {
        Job job = pendingJob();
        when(pagaditoClient.checkout(anyString(), any(), anyString(), anyString()))
                .thenAnswer(invocation -> {
                    cancel(job, job.student(), "").andExpect(status().isOk());
                    return newCheckout();
                });

        checkout(job).andExpect(status().isConflict());

        assertThat(paymentState(job)).isEqualTo("CANCELADO");
        assertThat(column(job, "referencia_proveedor")).isNull();
    }

    @Test
    void cashJobsCanBeCancelledUntilThereIsADelivery() throws Exception {
        Job untouched = cashJob();
        cancel(untouched, untouched.student(), "").andExpect(status().isOk());
        assertThat(paymentState(untouched)).isEqualTo("CANCELADO");
        assertThat(refunds(untouched)).isEmpty();
        // Ya no es el estudiante asignado: deja de ver el domicilio del cliente.
        mockMvc.perform(get("/api/tasks/{id}", taskOf(untouched))
                        .header(HttpHeaders.AUTHORIZATION, untouched.student().bearer()))
                .andExpect(jsonPath("$.latitud").value(12.135));

        Job delivered = cashJob();
        Integer deliveryId = JsonPath.read(send(
                post("/api/jobs/{id}/deliveries", delivered.jobId()),
                delivered.student(),
                "{\"descripcionEntrega\":\"Listo el mandado.\"}"
        ), "$.idEntrega");
        cancel(delivered, delivered.client(), "").andExpect(status().isConflict());
        send(post("/api/deliveries/{id}/approve", deliveryId), delivered.client(), "");
        cancel(delivered, delivered.client(), "").andExpect(status().isConflict());
        send(post("/api/jobs/{id}/payment/cash/confirm-receipt", delivered.jobId()), delivered.student(), "");
        cancel(delivered, delivered.student(), "").andExpect(status().isConflict());
        assertThat(paymentState(delivered)).isEqualTo("PAGO_EXTERNO_CONFIRMADO");
        assertThat(jobState(delivered)).isEqualTo("FINALIZADO");
    }

    // --- Plazos ---------------------------------------------------------------

    @Test
    void anUnansweredDeliveryIsApprovedAndPaidAfterSevenDaysWithNotice() throws Exception {
        Job job = heldJob();
        Integer deliveryId = deliver(job);
        assertClose(approvalDeadline(job), LocalDateTime.now().plusDays(7));

        age("entregas", "fecha_entrega", "4 days 23 hours", "id_entrega", deliveryId);
        deadlineJobs.approveUnansweredDeliveries();
        assertThat(notices(job.client(), "TRABAJO", job.jobId())).doesNotContain("Revisá una entrega");

        age("entregas", "fecha_entrega", "2 hours", "id_entrega", deliveryId);
        deadlineJobs.approveUnansweredDeliveries();
        deadlineJobs.approveUnansweredDeliveries();
        assertThat(notices(job.client(), "TRABAJO", job.jobId())).containsOnlyOnce("Revisá una entrega");
        assertThat(paymentState(job)).isEqualTo("FONDOS_RETENIDOS");

        age("entregas", "fecha_entrega", "2 days", "id_entrega", deliveryId);
        age("entregas", "fecha_aviso_aprobacion", "2 days", "id_entrega", deliveryId);
        deadlineJobs.approveUnansweredDeliveries();

        assertThat(List.of(paymentState(job), jobState(job))).containsExactly("PAGO_LIBERADO", "FINALIZADO");
        wallet(job.student()).andExpect(jsonPath("$.balanceDisponible").value(95.00));
        assertThat(notices(job.student(), "TRABAJO", job.jobId())).contains("Tu pago se liberó");
        assertThat(notices(job.client(), "TRABAJO", job.jobId())).contains("Entrega aprobada sin respuesta");
        // Nadie la aprobo: no se le atribuye al cliente.
        deliveries(job)
                .andExpect(jsonPath("$[0].estadoEntrega").value("APROBADA"))
                .andExpect(jsonPath("$[0].fechaAprobacionAutomatica").value(Matchers.nullValue()))
                .andExpect(jsonPath("$[0].revisiones[0].idUsuarioRevisa").value(Matchers.nullValue()))
                .andExpect(jsonPath("$[0].revisiones[0].observacion").isNotEmpty());
        assertThat(jdbcTemplate.queryForList(
                "SELECT id_usuario FROM auditoria_sistema WHERE accion = 'APROBAR_ENTREGA_AUTOMATICA' AND id_registro_afectado = ?",
                Integer.class, deliveryId
        )).containsExactly((Integer) null);
    }

    /** Render gratis duerme el servidor: el aviso puede salir cuando los siete dias ya pasaron. */
    @Test
    void aLateNoticeStillGivesTheClientTwoDays() throws Exception {
        Job job = heldJob();
        Integer deliveryId = deliver(job);
        age("entregas", "fecha_entrega", "30 days", "id_entrega", deliveryId);

        deadlineJobs.approveUnansweredDeliveries();
        deadlineJobs.approveUnansweredDeliveries();
        assertThat(paymentState(job)).isEqualTo("FONDOS_RETENIDOS");
        assertClose(approvalDeadline(job), LocalDateTime.now().plusDays(2));

        age("entregas", "fecha_aviso_aprobacion", "47 hours", "id_entrega", deliveryId);
        deadlineJobs.approveUnansweredDeliveries();
        assertThat(paymentState(job)).isEqualTo("FONDOS_RETENIDOS");

        age("entregas", "fecha_aviso_aprobacion", "1 hour", "id_entrega", deliveryId);
        deadlineJobs.approveUnansweredDeliveries();
        assertThat(paymentState(job)).isEqualTo("PAGO_LIBERADO");
    }

    @Test
    void anAnsweredDisputedOrCashDeliveryIsNeverApprovedByTime() throws Exception {
        Job disputed = heldJob();
        Integer disputedDelivery = deliver(disputed);
        openDispute(disputed.client(), disputed);
        Job withChanges = heldJob();
        Integer returned = deliver(withChanges);
        send(post("/api/deliveries/{id}/request-changes", returned), withChanges.client(),
                "{\"observacion\":\"Falta la segunda parte.\"}");
        Job cash = cashJob();
        Integer cashDelivery = deliver(cash);
        for (Integer deliveryId : List.of(disputedDelivery, returned, cashDelivery)) {
            age("entregas", "fecha_entrega", "30 days", "id_entrega", deliveryId);
            jdbcTemplate.update(
                    "UPDATE entregas SET fecha_aviso_aprobacion = LOCALTIMESTAMP - interval '5 days' WHERE id_entrega = ?",
                    deliveryId
            );
        }
        // Corregir la entrega empieza la cuenta de nuevo.
        deliver(withChanges);

        deadlineJobs.approveUnansweredDeliveries();

        assertThat(List.of(paymentState(disputed), jobState(disputed))).containsExactly("EN_DISPUTA", "EN_PROCESO");
        assertThat(List.of(paymentState(withChanges), jobState(withChanges)))
                .containsExactly("FONDOS_RETENIDOS", "EN_PROCESO");
        assertClose(approvalDeadline(withChanges), LocalDateTime.now().plusDays(7));
        assertThat(List.of(paymentState(cash), jobState(cash)))
                .containsExactly("PAGO_EXTERNO_PENDIENTE", "EN_PROCESO");
        deliveries(cash).andExpect(jsonPath("$[0].fechaAprobacionAutomatica").value(Matchers.nullValue()));
    }

    @Test
    void disputingWhileTheDeadlineArrivesHasASingleWinner() throws Exception {
        for (int round = 0; round < 5; round++) {
            Job job = heldJob();
            Integer deliveryId = deliver(job);
            age("entregas", "fecha_entrega", "8 days", "id_entrega", deliveryId);
            jdbcTemplate.update(
                    "UPDATE entregas SET fecha_aviso_aprobacion = LOCALTIMESTAMP - interval '3 days' WHERE id_entrega = ?",
                    deliveryId
            );
            CyclicBarrier start = new CyclicBarrier(2);
            Callable<Integer> dispute = () -> {
                start.await(20, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/payments/{id}/disputes", job.paymentId())
                        .header(HttpHeaders.AUTHORIZATION, job.client().bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivo":"Entrega","descripcion":"No corresponde a lo que pedí.",
                                 "solucionSolicitada":"REEMBOLSO_CLIENTE"}
                                """)).andReturn().getResponse().getStatus();
            };
            Callable<Integer> deadline = () -> {
                start.await(20, TimeUnit.SECONDS);
                return deadlineJobs.approveUnansweredDeliveries();
            };

            boolean disputed;
            try (var executor = Executors.newFixedThreadPool(2)) {
                List<Future<Integer>> results = executor.invokeAll(List.of(dispute, deadline));
                results.get(1).get();
                int answer = results.get(0).get();
                assertThat(answer).isIn(200, 409);
                disputed = answer == 200;
            }

            assertThat(List.of(paymentState(job), jobState(job))).isEqualTo(disputed
                    ? List.of("EN_DISPUTA", "EN_PROCESO")
                    : List.of("PAGO_LIBERADO", "FINALIZADO"));
            wallet(job.student()).andExpect(jsonPath("$.balanceDisponible").value(disputed ? 0.00 : 95.00));
        }
    }

    @Test
    void anUnpaidJobIsCancelledAfterADayWithNotice() throws Exception {
        Job job = pendingJob();
        assertClose(paymentDeadline(job), LocalDateTime.now().plusHours(24));

        age("trabajos_asignados", "fecha_inicio", "19 hours", "id_trabajo", job.jobId());
        deadlineJobs.cancelUnpaidJobs();
        assertThat(notices(job.client(), "TRABAJO", job.jobId())).doesNotContain("Falta tu pago");

        age("trabajos_asignados", "fecha_inicio", "2 hours", "id_trabajo", job.jobId());
        deadlineJobs.cancelUnpaidJobs();
        deadlineJobs.cancelUnpaidJobs();
        assertThat(notices(job.client(), "TRABAJO", job.jobId())).containsOnlyOnce("Falta tu pago");
        assertThat(jobState(job)).isEqualTo("PENDIENTE_PAGO");

        age("trabajos_asignados", "fecha_inicio", "4 hours", "id_trabajo", job.jobId());
        age("trabajos_asignados", "fecha_aviso_pago", "4 hours", "id_trabajo", job.jobId());
        deadlineJobs.cancelUnpaidJobs();

        assertThat(List.of(paymentState(job), jobState(job))).containsExactly("CANCELADO", "CANCELADO");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado_tarea FROM tareas WHERE id_tarea = ?", String.class, taskOf(job)
        )).isEqualTo("CANCELADA");
        assertThat(paymentDeadline(job)).isNull();
        for (Session person : List.of(job.client(), job.student())) {
            assertThat(notices(person, "TRABAJO", job.jobId())).contains("Trabajo cancelado por falta de pago");
        }
        checkout(job).andExpect(status().isConflict());
        // Los dos cupos del estudiante vuelven a estar libres.
        assignAnotherJob(job.student());
        assignAnotherJob(job.student());
    }

    @Test
    void theDeadlineFindsOutThatTheClientHasJustPaid() throws Exception {
        Job job = overdueJobWithAnExpiredLink();
        providerReports(column(job, "referencia_proveedor"), "COMPLETED");

        deadlineJobs.cancelUnpaidJobs();

        assertThat(List.of(paymentState(job), jobState(job))).containsExactly("FONDOS_RETENIDOS", "EN_PROCESO");
    }

    @Test
    void aJobIsNotCancelledWhileItCouldStillBeGettingPaid() throws Exception {
        Job job = overdueJobWithAnExpiredLink();
        String token = column(job, "referencia_proveedor");

        when(pagaditoClient.getStatus(eq(token))).thenThrow(new PaymentProviderException("Sin respuesta"));
        deadlineJobs.cancelUnpaidJobs();
        assertThat(jobState(job)).isEqualTo("PENDIENTE_PAGO");

        // El cliente acaba de abrir el enlace: todavia tiene sus diez minutos.
        reset(pagaditoClient);
        providerReports(token, "REGISTERED");
        jdbcTemplate.update(
                "UPDATE pagos SET fecha_expiracion = LOCALTIMESTAMP + interval '5 minutes' WHERE id_pago = ?",
                job.paymentId()
        );
        deadlineJobs.cancelUnpaidJobs();
        assertThat(jobState(job)).isEqualTo("PENDIENTE_PAGO");

        expireCheckout(job);
        deadlineJobs.cancelUnpaidJobs();
        assertThat(jobState(job)).isEqualTo("CANCELADO");
    }

    private Job overdueJobWithAnExpiredLink() throws Exception {
        Job job = pendingJob();
        checkout(job).andExpect(status().isOk());
        expireCheckout(job);
        jdbcTemplate.update(
                """
                UPDATE trabajos_asignados SET fecha_inicio = LOCALTIMESTAMP - interval '2 days',
                       fecha_aviso_pago = LOCALTIMESTAMP - interval '1 day'
                WHERE id_trabajo = ?
                """,
                job.jobId()
        );
        return job;
    }

    private Integer deliver(Job job) throws Exception {
        return JsonPath.read(send(
                post("/api/jobs/{id}/deliveries", job.jobId()), job.student(),
                "{\"descripcionEntrega\":\"Trabajo terminado.\"}"
        ), "$.idEntrega");
    }

    private ResultActions deliveries(Job job) throws Exception {
        return mockMvc.perform(get("/api/jobs/{id}/deliveries", job.jobId())
                .header(HttpHeaders.AUTHORIZATION, job.client().bearer())).andExpect(status().isOk());
    }

    private LocalDateTime approvalDeadline(Job job) throws Exception {
        return date(JsonPath.read(
                deliveries(job).andReturn().getResponse().getContentAsString(), "$[0].fechaAprobacionAutomatica"
        ));
    }

    private LocalDateTime paymentDeadline(Job job) throws Exception {
        List<String> dates = JsonPath.read(
                mockMvc.perform(get("/api/jobs").header(HttpHeaders.AUTHORIZATION, job.client().bearer()))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(),
                "$[?(@.idTrabajo == %d)].fechaLimitePago".formatted(job.jobId())
        );
        assertThat(dates).hasSize(1);
        return date(dates.getFirst());
    }

    private static LocalDateTime date(String value) {
        return value == null ? null : LocalDateTime.parse(value);
    }

    private static void assertClose(LocalDateTime actual, LocalDateTime expected) {
        assertThat(actual).isNotNull();
        assertThat(Duration.between(actual, expected).abs()).isLessThan(Duration.ofMinutes(2));
    }

    /** Corre una fecha hacia atras: es lo mismo que dejar pasar el tiempo. */
    private void age(String table, String column, String interval, String key, Integer id) {
        assertThat(jdbcTemplate.update(
                "UPDATE %1$s SET %2$s = %2$s - interval '%3$s' WHERE %4$s = ? AND %2$s IS NOT NULL"
                        .formatted(table, column, interval, key),
                id
        )).isEqualTo(1);
    }

    private List<String> notices(Session person, String type, Integer reference) {
        return jdbcTemplate.queryForList(
                "SELECT titulo FROM notificaciones WHERE id_usuario = ? AND tipo = ? AND id_referencia = ?",
                String.class, person.userId(), type, reference
        );
    }

    private record Session(Integer userId, String token) {
        String bearer() {
            return "Bearer " + token;
        }
    }

    private record Job(Session client, Session student, Integer jobId, Integer paymentId) { }

    private static PagaditoClient.Checkout newCheckout() {
        String token = "token-" + UUID.randomUUID();
        return new PagaditoClient.Checkout("https://sandbox.pagadito.com/?token=" + token, token);
    }

    /** Trabajo aceptado por C$ 100.00 y todavia sin checkout. */
    private Job pendingJob() throws Exception {
        return pendingJobAfterRaisingTheBudgetTo(null);
    }

    private Job pendingJobAfterRaisingTheBudgetTo(String raisedBudget) throws Exception {
        int sequence = SEQUENCE.incrementAndGet();
        Session client = verifiedSession("cliente.pago%d@gmail.com".formatted(sequence), "");
        Session student = verifiedSession(
                "estudiante.pago%d@uni.edu.ni".formatted(sequence),
                ",\"idUniversidad\":3,\"idCarrera\":33"
        );
        Integer taskId = JsonPath.read(
                send(post("/api/tasks"), client, taskBody("100")), "$.idTarea"
        );
        Integer applicationId = JsonPath.read(
                send(post("/api/tasks/{id}/applications", taskId), student, "{\"mensaje\":\"Me interesa\"}"),
                "$.idPostulacion"
        );
        if (raisedBudget != null) {
            send(put("/api/tasks/{id}", taskId), client, taskBody(raisedBudget));
        }
        Integer jobId = JsonPath.read(
                send(
                        post("/api/applications/{id}/accept", applicationId),
                        client,
                        "{\"metodoPago\":\"PAGADITO\"}"
                ),
                "$.idTrabajo"
        );
        Integer paymentId = jdbcTemplate.queryForObject(
                "SELECT id_pago FROM pagos WHERE id_trabajo = ?", Integer.class, jobId
        );
        return new Job(client, student, jobId, paymentId);
    }

    /** Tarea rapida tomada desde el radar: se paga en efectivo y empieza en proceso. */
    private Job cashJob() throws Exception {
        int sequence = SEQUENCE.incrementAndGet();
        Session client = verifiedSession("cliente.efectivo%d@gmail.com".formatted(sequence), "");
        Session student = verifiedSession(
                "estudiante.efectivo%d@uni.edu.ni".formatted(sequence),
                ",\"idUniversidad\":3,\"idCarrera\":33"
        );
        Integer taskId = JsonPath.read(send(post("/api/tasks"), client, """
                {"titulo":"Mandado","descripcion":"Prueba de efectivo","presupuesto":100,
                 "idCategoria":1,"tipoOportunidad":"RAPIDA","modalidad":"PRESENCIAL",
                 "latitud":12.136412,"longitud":-86.251437}
                """), "$.idTarea");
        Integer jobId = JsonPath.read(
                send(post("/api/quick-tasks/{id}/claim", taskId), student, ""), "$.idTrabajo"
        );
        return new Job(client, student, jobId, jdbcTemplate.queryForObject(
                "SELECT id_pago FROM pagos WHERE id_trabajo = ?", Integer.class, jobId
        ));
    }

    private void assignAnotherJob(Session student) throws Exception {
        Session client = verifiedSession(
                "cliente.cupo%d@gmail.com".formatted(SEQUENCE.incrementAndGet()), ""
        );
        Integer taskId = JsonPath.read(send(post("/api/tasks"), client, taskBody("100")), "$.idTarea");
        Integer applicationId = JsonPath.read(
                send(post("/api/tasks/{id}/applications", taskId), student, "{\"mensaje\":\"Me interesa\"}"),
                "$.idPostulacion"
        );
        send(post("/api/applications/{id}/accept", applicationId), client, "{\"metodoPago\":\"PAGADITO\"}");
    }

    /** {@code body} nulo o vacio: el motivo es opcional y tambien el cuerpo. */
    private ResultActions cancel(Job job, Session who, String body) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/jobs/{id}/cancel", job.jobId())
                .header(HttpHeaders.AUTHORIZATION, who.bearer());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private String jobState(Job job) {
        return jdbcTemplate.queryForObject(
                "SELECT estado_trabajo FROM trabajos_asignados WHERE id_trabajo = ?", String.class, job.jobId()
        );
    }

    private Integer taskOf(Job job) {
        return jdbcTemplate.queryForObject(
                "SELECT id_tarea FROM trabajos_asignados WHERE id_trabajo = ?", Integer.class, job.jobId()
        );
    }

    private List<String> refunds(Job job) {
        return jdbcTemplate.queryForList(
                "SELECT estado_reembolso || ' ' || referencia_proveedor FROM reembolsos_pago WHERE id_pago = ?",
                String.class,
                job.paymentId()
        );
    }

    private Job heldJob() throws Exception {
        Job job = pendingJob();
        checkout(job).andExpect(status().isOk());
        providerReports(column(job, "referencia_proveedor"), "COMPLETED");
        mockMvc.perform(post("/api/payments/{id}/refresh", job.paymentId())
                        .header(HttpHeaders.AUTHORIZATION, job.client().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoPago").value("FONDOS_RETENIDOS"));
        return job;
    }

    private static String taskBody(String budget) {
        return """
                {"titulo":"Trabajo con pago","descripcion":"Prueba del flujo de pagos",
                 "presupuesto":%s,"idCategoria":1,"tipoOportunidad":"TAREA","modalidad":"REMOTA"}
                """.formatted(budget);
    }

    private void providerReports(String token, String providerStatus) {
        when(pagaditoClient.getStatus(eq(token)))
                .thenReturn(new PagaditoClient.TransactionStatus(providerStatus, "REF-1", null));
    }

    private ResultActions checkout(Job job) throws Exception {
        return mockMvc.perform(post("/api/jobs/{id}/payment/checkout", job.jobId())
                .header(HttpHeaders.AUTHORIZATION, job.client().bearer()));
    }

    private void expireCheckout(Job job) {
        jdbcTemplate.update(
                "UPDATE pagos SET fecha_expiracion = fecha_creacion - interval '1 minute' WHERE id_pago = ?",
                job.paymentId()
        );
    }

    private ResultActions webhook(String reference, String token, String providerStatus) throws Exception {
        String body = """
                {"id":"%s","event_type":"TRANSACTION.STATUS.CHANGE",
                 "resource":{"ern":"%s","token":"%s","status":"%s",
                             "amount":{"total":"110.00","currency":"NIO"}}}
                """.formatted(UUID.randomUUID(), reference, token, providerStatus);
        return mockMvc.perform(post("/api/payments/pagadito/webhook")
                .contentType(MediaType.APPLICATION_JSON)
                .header("PAGADITO-NOTIFICATION-ID", "1")
                .header("PAGADITO-NOTIFICATION-TIMESTAMP", "1")
                .header("PAGADITO-AUTH-ALGO", "sha256withrsa")
                .header("PAGADITO-CERT-URL", "https://pagadito.com/cert")
                .header("PAGADITO-SIGNATURE", "firma")
                .content(body));
    }

    private Integer openDispute(Session who, Job job) throws Exception {
        return JsonPath.read(send(post("/api/payments/{id}/disputes", job.paymentId()), who, """
                {"motivo":"Entrega","descripcion":"No nos ponemos de acuerdo con la entrega.",
                 "solucionSolicitada":"PAGO_ESTUDIANTE"}
                """), "$.idDisputa");
    }

    private ResultActions resolveDispute(Integer disputeId, String decision, String resolution)
            throws Exception {
        return mockMvc.perform(post("/api/admin/payment-disputes/{id}/resolve", disputeId)
                .header(HttpHeaders.AUTHORIZATION, admin().bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"%s\",\"resolucion\":\"%s\"}".formatted(decision, resolution)));
    }

    private static Session admin;

    private Session admin() throws Exception {
        if (admin == null) {
            admin = verifiedSession(ADMIN_EMAIL, "");
        }
        return admin;
    }

    private ResultActions wallet(Session session) throws Exception {
        return mockMvc.perform(get("/api/wallet").header(HttpHeaders.AUTHORIZATION, session.bearer()))
                .andExpect(status().isOk());
    }

    private String paymentState(Job job) {
        return column(job, "estado_pago");
    }

    private String column(Job job, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM pagos WHERE id_pago = ?", String.class, job.paymentId()
        );
    }

    private String send(MockHttpServletRequestBuilder request, Session session, String body)
            throws Exception {
        return mockMvc.perform(request
                        .header(HttpHeaders.AUTHORIZATION, session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
    }

    /** Registra la cuenta por la API y le aprueba la identidad, que Didit resolveria afuera. */
    private Session verifiedSession(String correo, String extraFields) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Prueba","apellido":"Pagos","correo":"%s","password":"Clave12345"%s}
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
