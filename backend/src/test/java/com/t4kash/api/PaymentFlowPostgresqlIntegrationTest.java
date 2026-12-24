package com.t4kash.api;

import com.jayway.jsonpath.JsonPath;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.finance.service.PagaditoClient;
import com.t4kash.api.finance.service.PagaditoWebhookVerifier;
import com.t4kash.api.finance.service.PaymentService;
import com.t4kash.api.identity.service.VerificationEmailService;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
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
    void loweringTheBudgetDoesNotChangeWhatAPendingApplicationIsWorth() throws Exception {
        Job job = pendingJobAfterLoweringTheBudgetTo("10");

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
        return pendingJobAfterLoweringTheBudgetTo(null);
    }

    private Job pendingJobAfterLoweringTheBudgetTo(String loweredBudget) throws Exception {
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
        if (loweredBudget != null) {
            send(put("/api/tasks/{id}", taskId), client, taskBody(loweredBudget));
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
