package com.t4kash.api.finance.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.config.PaginationSupport;
import com.t4kash.api.exception.ForbiddenOperationException;
import com.t4kash.api.exception.PaymentProviderException;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.exception.ResourceNotFoundException;
import com.t4kash.api.finance.dto.CheckoutResponse;
import com.t4kash.api.finance.dto.PaymentResponse;
import com.t4kash.api.finance.dto.PaymentDisputeResponse;
import com.t4kash.api.finance.dto.PayoutResponse;
import com.t4kash.api.finance.dto.RefundResponse;
import com.t4kash.api.finance.dto.WalletMovementResponse;
import com.t4kash.api.finance.dto.WalletResponse;
import com.t4kash.api.finance.entity.EventoWebhookPago;
import com.t4kash.api.finance.entity.IntentoPago;
import com.t4kash.api.finance.entity.Pago;
import com.t4kash.api.finance.entity.TransaccionPago;
import com.t4kash.api.finance.repository.EventoWebhookPagoRepository;
import com.t4kash.api.finance.repository.DisputaPagoRepository;
import com.t4kash.api.finance.repository.IntentoPagoRepository;
import com.t4kash.api.finance.repository.PagoRepository;
import com.t4kash.api.finance.repository.TransaccionPagoRepository;
import com.t4kash.api.marketplace.entity.Postulacion;
import com.t4kash.api.marketplace.entity.Tarea;
import com.t4kash.api.marketplace.entity.TrabajoAsignado;
import com.t4kash.api.marketplace.repository.TrabajoAsignadoRepository;
import com.t4kash.api.marketplace.service.TaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class PaymentService {
    private static final Logger LOGGER = LoggerFactory.getLogger(PaymentService.class);
    public static final String METHOD_PAGADITO = "PAGADITO";
    public static final String METHOD_CASH = "EFECTIVO";
    public static final String PAYMENT_PENDING = "PENDIENTE_PAGO";
    public static final String FUNDS_HELD = "FONDOS_RETENIDOS";
    public static final String PAYMENT_RELEASED = "PAGO_LIBERADO";
    public static final String PAYMENT_DISPUTED = "EN_DISPUTA";
    public static final String PAYMENT_REFUNDED = "REEMBOLSADO";
    /** El trabajo se cancelo sin pagar. PAGO_CANCELADO es otra cosa: un enlace que cerro Pagadito. */
    public static final String PAYMENT_CANCELLED = "CANCELADO";
    public static final String EXTERNAL_PENDING = "PAGO_EXTERNO_PENDIENTE";
    public static final String EXTERNAL_CONFIRMED = "PAGO_EXTERNO_CONFIRMADO";
    public static final String JOB_CASH_CONFIRMATION_PENDING = "PAGO_EFECTIVO_PENDIENTE";
    private static final String JOB_FINISHED = "FINALIZADO";
    /** El efectivo no pasa por Pagadito: cuenta como ganado, nunca como saldo. */
    private static final String EXTERNAL_ENVIRONMENT = "EXTERNO";

    /** PAGO_REGISTRADO es un enlace abierto sin pagar: se vuelve a entregar el mismo. */
    private static final Set<String> RETRYABLE_STATES = Set.of(
            PAYMENT_PENDING, "PAGO_REGISTRADO", "PAGO_FALLIDO", "PAGO_CANCELADO", "PAGO_EXPIRADO",
            "PAGO_REVOCADO"
    );
    private static final Set<String> TERMINAL_PROVIDER_STATES = Set.of(
            "PAGO_FALLIDO", "PAGO_CANCELADO", "PAGO_EXPIRADO", "PAGO_REVOCADO"
    );
    /** Estados en los que nadie puso dinero todavia. */
    private static final Set<String> UNPAID_STATES = Set.of(
            PAYMENT_PENDING, "PAGO_REGISTRADO", "PAGO_FALLIDO", "PAGO_CANCELADO", "PAGO_EXPIRADO",
            "PAGO_REVOCADO", EXTERNAL_PENDING
    );
    /** El cliente ya pago: otro COMPLETED de un enlace distinto es un cobro de mas. */
    private static final Set<String> CONFIRMED_STATES = Set.of(
            FUNDS_HELD, PAYMENT_RELEASED, PAYMENT_DISPUTED, PAYMENT_REFUNDED
    );
    /** Estados de Pagadito en los que un enlace anterior ya no se puede pagar. */
    private static final Set<String> CLOSED_PROVIDER_STATUSES = Set.of(
            "FAILED", "CANCELED", "EXPIRED", "REVOKED"
    );
    private static final String OPEN_CHECKOUT_MESSAGE =
            "Ya existe un pago abierto. Esperá a que finalice o actualizá su estado.";
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final PagoRepository paymentRepository;
    private final IntentoPagoRepository attemptRepository;
    private final TransaccionPagoRepository movementRepository;
    private final DisputaPagoRepository disputeRepository;
    private final FinancialLedgerService ledgerService;
    private final StudentBalanceService balanceService;
    private final WithdrawalService withdrawalService;
    private final EventoWebhookPagoRepository webhookRepository;
    private final TrabajoAsignadoRepository jobRepository;
    private final TaskService taskService;
    private final PagaditoClient pagaditoClient;
    private final PagaditoWebhookVerifier webhookVerifier;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactions;
    private final BigDecimal clientFeePercent;
    private final BigDecimal studentFeePercent;
    private final BigDecimal processorFeePercent;
    private final BigDecimal processorFixedFee;
    private final BigDecimal processorTaxPercent;
    private final String environment;
    private final String publicBaseUrl;

    public PaymentService(
            PagoRepository paymentRepository,
            IntentoPagoRepository attemptRepository,
            TransaccionPagoRepository movementRepository,
            DisputaPagoRepository disputeRepository,
            FinancialLedgerService ledgerService,
            StudentBalanceService balanceService,
            WithdrawalService withdrawalService,
            EventoWebhookPagoRepository webhookRepository,
            TrabajoAsignadoRepository jobRepository,
            TaskService taskService,
            PagaditoClient pagaditoClient,
            PagaditoWebhookVerifier webhookVerifier,
            NotificationService notificationService,
            ObjectMapper objectMapper,
            TransactionTemplate transactions,
            @Value("${app.payments.client-fee-percent:10.00}") BigDecimal clientFeePercent,
            @Value("${app.payments.student-fee-percent:5.00}") BigDecimal studentFeePercent,
            @Value("${app.pagadito.processor-fee-percent:0}") BigDecimal processorFeePercent,
            @Value("${app.pagadito.processor-fixed-fee:0}") BigDecimal processorFixedFee,
            @Value("${app.pagadito.processor-tax-percent:0}") BigDecimal processorTaxPercent,
            @Value("${app.pagadito.environment:SANDBOX}") String environment,
            @Value("${app.public-base-url:http://localhost:8080}") String publicBaseUrl
    ) {
        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.movementRepository = movementRepository;
        this.disputeRepository = disputeRepository;
        this.ledgerService = ledgerService;
        this.balanceService = balanceService;
        this.withdrawalService = withdrawalService;
        this.webhookRepository = webhookRepository;
        this.jobRepository = jobRepository;
        this.taskService = taskService;
        this.pagaditoClient = pagaditoClient;
        this.webhookVerifier = webhookVerifier;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
        this.transactions = transactions;
        this.clientFeePercent = clientFeePercent;
        this.studentFeePercent = studentFeePercent;
        this.processorFeePercent = processorFeePercent;
        this.processorFixedFee = processorFixedFee;
        this.processorTaxPercent = processorTaxPercent;
        this.environment = environment.toUpperCase(Locale.ROOT);
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
    }

    @Transactional
    public PaymentResponse createForAcceptedApplication(
            TrabajoAsignado job,
            Tarea task,
            Postulacion application,
            String requestedMethod
    ) {
        String method = normalizeMethod(requestedMethod);
        if (METHOD_CASH.equals(method) && !"PRESENCIAL".equals(task.getModalidad())) {
            throw new IllegalArgumentException(
                    "El pago en efectivo solo esta disponible para tareas presenciales."
            );
        }
        BigDecimal agreedAmount = money(
                application.getPrecioPropuesto() == null
                        ? task.getPresupuesto()
                        : application.getPrecioPropuesto()
        );
        if (agreedAmount.signum() <= 0) {
            throw new IllegalArgumentException("El monto acordado debe ser mayor que cero.");
        }

        // El take rate se reparte entre las dos partes: el cliente paga su porcentaje
        // por encima del precio acordado y al estudiante se le retiene el suyo del pago.
        boolean cash = METHOD_CASH.equals(method);
        BigDecimal clientPercent = cash ? BigDecimal.ZERO : clientFeePercent;
        BigDecimal studentPercent = cash ? BigDecimal.ZERO : studentFeePercent;
        BigDecimal feePercent = clientPercent.add(studentPercent);
        BigDecimal clientFee = percentage(agreedAmount, clientPercent);
        BigDecimal studentFee = percentage(agreedAmount, studentPercent);
        BigDecimal studentAmount = money(agreedAmount.subtract(studentFee));
        BigDecimal platformFee = money(clientFee.add(studentFee));
        BigDecimal processorFee = cash
                ? BigDecimal.ZERO
                : money(percentage(agreedAmount, processorFeePercent).add(processorFixedFee));
        BigDecimal processorTax = cash
                ? BigDecimal.ZERO
                : percentage(processorFee, processorTaxPercent);
        BigDecimal total = money(agreedAmount.add(clientFee).add(processorFee).add(processorTax));
        LocalDateTime now = LocalDateTime.now();

        Pago payment = new Pago();
        payment.setIdTrabajo(job.getIdTrabajo());
        payment.setIdCliente(task.getIdCliente());
        payment.setIdEstudiante(application.getIdEstudiante());
        payment.setUuidPago(UUID.randomUUID());
        payment.setProveedorPago(cash ? "EXTERNO" : METHOD_PAGADITO);
        payment.setEntornoPago(cash ? EXTERNAL_ENVIRONMENT : environment);
        payment.setMetodoPago(method);
        payment.setMonedaCobro("NIO");
        payment.setMonedaProcesamiento(cash ? null : "NIO");
        payment.setMontoProcesamiento(cash ? null : total);
        payment.setMontoEstudiante(studentAmount);
        payment.setPorcentajeComisionPlataforma(feePercent);
        payment.setComisionPlataforma(platformFee);
        payment.setComisionCliente(clientFee);
        payment.setComisionEstudiante(studentFee);
        payment.setComisionProcesador(processorFee);
        payment.setImpuestoProcesador(processorTax);
        payment.setMontoTotalCliente(total);
        payment.setEstadoPago(cash ? EXTERNAL_PENDING : PAYMENT_PENDING);
        payment.setReferenciaComercio(newCommerceReference());
        payment.setFechaCreacion(now);
        payment.setFechaActualizacion(now);
        Pago saved = paymentRepository.save(payment);

        recordMovement(
                saved,
                task.getIdCliente(),
                "PAGO_CREADO",
                cash ? "EXTERNO" : "PENDIENTE",
                total,
                "Pago creado para el trabajo #" + job.getIdTrabajo(),
                "PAYMENT_CREATED:" + saved.getUuidPago(),
                null
        );
        return PaymentResponse.fromEntity(saved, task.getIdCliente());
    }

    @Transactional(readOnly = true)
    public PaymentResponse findByJob(Integer currentUserId, Integer jobId) {
        Pago payment = findPaymentByJob(jobId);
        requireParticipant(payment, currentUserId);
        return PaymentResponse.fromEntity(payment, currentUserId);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Integer currentUserId) {
        return getWallet(currentUserId, 0, PaginationSupport.DEFAULT_SIZE);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Integer currentUserId, int page, int size) {
        var pageable = PaginationSupport.page(page, size);
        List<Pago> payments = paymentRepository.findVisibleToUser(
                currentUserId,
                pageable
        );
        List<WalletMovementResponse> movements = movementRepository
                .findTop30ByIdUsuarioOrderByFechaRegistroDesc(currentUserId)
                .stream()
                .map(WalletMovementResponse::fromEntity)
                .toList();
        StudentBalance balance = balanceService.balanceOf(currentUserId);
        BigDecimal held = paymentRepository.sumStudentAmountByStatuses(
                currentUserId,
                environment,
                List.of(FUNDS_HELD, PAYMENT_DISPUTED)
        );
        BigDecimal earned = paymentRepository.sumStudentAmountByStatuses(
                currentUserId,
                environment,
                List.of(PAYMENT_RELEASED)
        ).add(paymentRepository.sumStudentAmountByStatuses(
                currentUserId,
                EXTERNAL_ENVIRONMENT,
                List.of(EXTERNAL_CONFIRMED)
        ));
        return new WalletResponse(
                "NIO",
                balance.available(),
                money(held),
                money(earned),
                payments.stream().map(payment ->
                        PaymentResponse.fromEntity(payment, currentUserId)
                ).toList(),
                movements,
                disputeRepository.findVisibleToUser(currentUserId, pageable).stream()
                        .map(PaymentDisputeResponse::fromEntity)
                        .toList(),
                ledgerService.findRefunds(currentUserId, pageable).stream()
                        .map(RefundResponse::fromEntity)
                        .toList(),
                ledgerService.findPayouts(currentUserId, pageable).stream()
                        .map(PayoutResponse::fromEntity)
                        .toList(),
                balance.inWithdrawal(),
                balance.withdrawn(),
                withdrawalService.minimumAmount(),
                balanceService.isTestMoney()
        );
    }

    /**
     * Entrega el enlace de Pagadito para pagar un trabajo.
     *
     * <p>Las llamadas a Pagadito van fuera de las transacciones para no retener la
     * fila ni una conexion del pool. Lo que evita el doble cobro es que cada paso
     * vuelve a bloquear el pago y revisa que nada haya cambiado: solo recibe su
     * enlace la solicitud cuyo intento sigue siendo el ultimo.
     */
    public CheckoutResponse createCheckout(Integer currentUserId, Integer jobId) {
        CheckoutRequest request = transactions.execute(status -> {
            Pago payment = findPaymentByJob(jobId);
            requireCheckoutAllowed(payment, currentUserId);
            Tarea task = taskService.findTaskEntity(
                    jobRepository.findById(jobId)
                            .orElseThrow(() -> new ResourceNotFoundException("El trabajo indicado no existe."))
                            .getIdTarea()
            );
            return new CheckoutRequest(
                    payment.getIdPago(),
                    payment.getReferenciaProveedor(),
                    payment.getMontoTotalCliente(),
                    task.getIdTarea(),
                    task.getTitulo()
            );
        });
        PagaditoClient.TransactionStatus previousStatus = request.previousToken() == null
                ? null
                : pagaditoClient.getStatus(request.previousToken());

        CheckoutStep step = transactions.execute(
                status -> prepareCheckout(currentUserId, request, previousStatus)
        );
        if (step.conflict() != null) {
            throw new ResourceConflictException(step.conflict());
        }
        if (step.openCheckout() != null) {
            return step.openCheckout();
        }

        PagaditoClient.Checkout checkout = pagaditoClient.checkout(
                step.commerceReference(),
                request.amount(),
                "Trabajo T4KASH: " + request.taskTitle(),
                publicBaseUrl + "/api/tasks/" + request.taskId()
        );
        CheckoutResponse response = transactions.execute(
                status -> openCheckout(request.paymentId(), step.attemptId(), checkout)
        );
        if (response == null) {
            throw new ResourceConflictException(OPEN_CHECKOUT_MESSAGE);
        }
        return response;
    }

    private void requireCheckoutAllowed(Pago payment, Integer currentUserId) {
        if (!payment.getIdCliente().equals(currentUserId)) {
            throw new ForbiddenOperationException("Solo el cliente puede iniciar este pago.");
        }
        if (!METHOD_PAGADITO.equals(payment.getMetodoPago())) {
            throw new ResourceConflictException("Este trabajo fue acordado con pago en efectivo.");
        }
        if (PAYMENT_CANCELLED.equals(payment.getEstadoPago())) {
            throw new ResourceConflictException("Este trabajo fue cancelado, así que ya no se puede pagar.");
        }
        if (!RETRYABLE_STATES.contains(payment.getEstadoPago())) {
            throw new ResourceConflictException("Este pago ya fue procesado o está siendo verificado.");
        }
    }

    /**
     * Decide que hacer segun el enlace anterior: aplicarlo si ya se pago, volver a
     * entregarlo si sigue abierto o registrar un intento nuevo si ya se cerro.
     */
    private CheckoutStep prepareCheckout(
            Integer currentUserId,
            CheckoutRequest request,
            PagaditoClient.TransactionStatus previousStatus
    ) {
        Pago payment = findPaymentForUpdate(request.paymentId());
        requireCheckoutAllowed(payment, currentUserId);
        if (!Objects.equals(payment.getReferenciaProveedor(), request.previousToken())) {
            return CheckoutStep.conflict(OPEN_CHECKOUT_MESSAGE);
        }
        if (previousStatus != null) {
            IntentoPago previous = findAttemptByToken(request.previousToken());
            requireMatchingProviderData(payment, previous, previousStatus);
            String code = previousStatus.status();
            if ("COMPLETED".equals(code) || "VERIFYING".equals(code)) {
                applyProviderStatus(
                        payment, previous, previousStatus, "CHECKOUT_STATUS:" + request.previousToken()
                );
                paymentRepository.save(payment);
                return CheckoutStep.conflict("COMPLETED".equals(code)
                        ? "Tu pago anterior ya fue confirmado. Actualizá el estado; no tenés que pagar de nuevo."
                        : "Pagadito está verificando tu pago anterior. Esperá el resultado antes de pagar de nuevo.");
            }
            if ("REGISTERED".equals(code) && previous.getUrlCheckout() != null) {
                markCheckoutOpen(payment);
                return CheckoutStep.reopen(new CheckoutResponse(
                        payment.getIdPago(), previous.getUrlCheckout(), payment.getEstadoPago()
                ));
            }
            if (!"REGISTERED".equals(code) && !CLOSED_PROVIDER_STATUSES.contains(code)) {
                throw new PaymentProviderException("Pagadito devolvio el estado " + code + ".");
            }
        }
        // El intento se guarda antes de llamar a Pagadito: si algo falla despues, el ERN ya es rastreable.
        IntentoPago attempt = new IntentoPago();
        attempt.setIdPago(payment.getIdPago());
        attempt.setReferenciaComercio(newCommerceReference());
        attempt.setFechaCreacion(LocalDateTime.now());
        IntentoPago saved = attemptRepository.save(attempt);
        return CheckoutStep.create(saved.getIdIntento(), saved.getReferenciaComercio());
    }

    /** Devuelve null si otra solicitud o un pago ganaron mientras Pagadito creaba el enlace. */
    private CheckoutResponse openCheckout(
            Integer paymentId,
            Long attemptId,
            PagaditoClient.Checkout checkout
    ) {
        Pago payment = findPaymentForUpdate(paymentId);
        IntentoPago latest = attemptRepository.findFirstByIdPagoOrderByIdIntentoDesc(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("El intento de pago no existe."));
        if (!latest.getIdIntento().equals(attemptId)
                || !RETRYABLE_STATES.contains(payment.getEstadoPago())) {
            return null;
        }
        latest.setReferenciaProveedor(checkout.transactionToken());
        latest.setUrlCheckout(checkout.url());
        attemptRepository.save(latest);
        payment.setReferenciaComercio(latest.getReferenciaComercio());
        payment.setReferenciaProveedor(checkout.transactionToken());
        markCheckoutOpen(payment);
        return new CheckoutResponse(payment.getIdPago(), checkout.url(), payment.getEstadoPago());
    }

    private void markCheckoutOpen(Pago payment) {
        LocalDateTime now = LocalDateTime.now();
        payment.setEstadoPago(PAYMENT_PENDING);
        payment.setFechaExpiracion(now.plusMinutes(10));
        payment.setFechaActualizacion(now);
        paymentRepository.save(payment);
    }

    public PaymentResponse refreshStatus(Integer currentUserId, Integer paymentId) {
        Pago current = findPayment(paymentId);
        requireParticipant(current, currentUserId);
        if (!METHOD_PAGADITO.equals(current.getMetodoPago())) {
            return PaymentResponse.fromEntity(current, currentUserId);
        }
        String token = current.getReferenciaProveedor();
        if (token == null || token.isBlank()) {
            throw new ResourceConflictException("Este pago aun no tiene una transaccion en Pagadito.");
        }
        PagaditoClient.TransactionStatus providerStatus = pagaditoClient.getStatus(token);
        return PaymentResponse.fromEntity(
                applyStatusOfToken(token, providerStatus, "STATUS_REFRESH:" + token),
                currentUserId
        );
    }

    /**
     * Pregunta a Pagadito por el enlace vigente antes de cancelar: si el cliente acaba de
     * pagar y el webhook no llego, el pago se aplica y {@link #cancelUnpaid} lo rechaza. Si
     * Pagadito no responde se sigue igual, porque un cobro tardio queda para devolver.
     */
    public void syncBeforeCancelling(Integer currentUserId, Integer jobId) {
        Pago payment = paymentRepository.findByIdTrabajo(jobId).orElse(null);
        if (payment == null) {
            return;
        }
        requireParticipant(payment, currentUserId);
        try {
            applyChargeOfOpenLink(payment);
        } catch (PaymentProviderException exception) {
            LOGGER.warn(
                    "No se pudo consultar el pago {} en Pagadito antes de cancelar: {}",
                    payment.getIdPago(),
                    exception.getMessage()
            );
        }
    }

    /**
     * Lo mismo, pero sin nadie que haya decidido cancelar: si Pagadito no responde, la excepcion
     * sale de aqui y el trabajo se queda como esta hasta el proximo intento.
     */
    public void syncBeforeExpiring(Integer jobId) {
        paymentRepository.findByIdTrabajo(jobId).ifPresent(this::applyChargeOfOpenLink);
    }

    private void applyChargeOfOpenLink(Pago payment) {
        String token = payment.getReferenciaProveedor();
        if (token == null || !UNPAID_STATES.contains(payment.getEstadoPago())) {
            return;
        }
        PagaditoClient.TransactionStatus status = pagaditoClient.getStatus(token);
        if (Set.of("COMPLETED", "VERIFYING").contains(status.status())) {
            applyStatusOfToken(token, status, "CANCEL_CHECK:" + token);
        }
    }

    /**
     * Hay dinero del cliente esperando a que se apruebe la entrega. No carga el pago: quien despues lo
     * bloquee para liberarlo tiene que leerlo de nuevo, y no una copia de antes de una disputa.
     */
    public boolean holdsFunds(Integer jobId) {
        return paymentRepository.existsByIdTrabajoAndEstadoPago(jobId, FUNDS_HELD);
    }

    /** Cancela un pago que quien llama ya bloqueo, solo si el dinero no se movio. */
    @Transactional
    public void cancelUnpaid(Pago payment) {
        if (!UNPAID_STATES.contains(payment.getEstadoPago())) {
            throw new ResourceConflictException("PAGO_EN_VERIFICACION".equals(payment.getEstadoPago())
                    ? "Pagadito está verificando el pago de este trabajo. Esperá el resultado."
                    : "El pago de este trabajo ya se hizo, así que no se puede cancelar.");
        }
        payment.setEstadoPago(PAYMENT_CANCELLED);
        payment.setFechaExpiracion(null);
        payment.setFechaActualizacion(LocalDateTime.now());
        paymentRepository.save(payment);
        recordMovement(
                payment,
                payment.getIdCliente(),
                "PAGO_CANCELADO",
                "NINGUNO",
                payment.getMontoTotalCliente(),
                "Pago cancelado junto con el trabajo #" + payment.getIdTrabajo(),
                "PAYMENT_CANCELLED:" + payment.getUuidPago(),
                null
        );
    }

    /**
     * Este retorno es publico: solo vale un token que T4KASH recibio de Pagadito al
     * crear un checkout. Aceptar otro permitiria confirmar un pago con el token de uno ajeno.
     */
    public String processReturn(String transactionToken, String commerceReference) {
        attemptRepository.findByReferenciaProveedor(transactionToken)
                .filter(attempt -> commerceReference == null
                        || commerceReference.isBlank()
                        || commerceReference.equals(attempt.getReferenciaComercio()))
                .orElseThrow(() -> new ResourceConflictException(
                        "El token devuelto no corresponde al pago indicado."
                ));
        return applyStatusOfToken(
                transactionToken,
                pagaditoClient.getStatus(transactionToken),
                "RETURN:" + transactionToken
        ).getEstadoPago();
    }

    private Pago applyStatusOfToken(
            String token,
            PagaditoClient.TransactionStatus providerStatus,
            String idempotencyKey
    ) {
        return transactions.execute(status -> {
            IntentoPago attempt = findAttemptByToken(token);
            Pago payment = findPaymentForUpdate(attempt.getIdPago());
            requireMatchingProviderData(payment, attempt, providerStatus);
            applyProviderStatus(payment, attempt, providerStatus, idempotencyKey);
            return paymentRepository.save(payment);
        });
    }

    private IntentoPago findAttemptByToken(String token) {
        return attemptRepository.findByReferenciaProveedor(token)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "La transacción de Pagadito no pertenece a ningún pago."
                ));
    }

    private void requireMatchingProviderData(
            Pago payment,
            IntentoPago attempt,
            PagaditoClient.TransactionStatus status
    ) {
        boolean sameReference = status.commerceReference() == null
                || status.commerceReference().equals(attempt.getReferenciaComercio());
        boolean sameAmount = status.amount() == null
                || money(status.amount()).compareTo(payment.getMontoTotalCliente()) == 0;
        boolean sameCurrency = status.currency() == null
                || status.currency().equalsIgnoreCase(payment.getMonedaCobro());
        if (!sameReference || !sameAmount || !sameCurrency) {
            LOGGER.warn("Pagadito informo datos que no coinciden con el pago {}.", payment.getIdPago());
            throw new ResourceConflictException(
                    "Los datos que devolvió Pagadito no coinciden con este pago, así que no lo aplicamos."
            );
        }
    }

    /** La firma se valida antes de abrir la transaccion porque descarga el certificado de Pagadito. */
    public void processWebhook(
            String rawBody,
            PagaditoWebhookVerifier.Headers headers
    ) {
        JsonNode root = readJson(rawBody);
        String eventId = requiredText(root, "id");
        String eventType = requiredText(root, "event_type");
        if (isProcessedWebhook(findWebhookEvent(eventId))) {
            return;
        }
        boolean validSignature = webhookVerifier.verify(rawBody, headers, eventId);
        String commerceReference = requiredText(root.path("resource"), "ern");
        // El rechazo se devuelve en lugar de lanzarse para que el evento quede guardado.
        RuntimeException rejection = transactions.execute(status ->
                registerWebhook(root, eventId, eventType, commerceReference, validSignature)
        );
        if (rejection != null) {
            throw rejection;
        }
    }

    private RuntimeException registerWebhook(
            JsonNode root,
            String eventId,
            String eventType,
            String commerceReference,
            boolean validSignature
    ) {
        JsonNode resource = root.path("resource");
        Pago payment = attemptRepository.findPaymentIdByReferenciaComercio(commerceReference)
                .flatMap(paymentRepository::findByIdForUpdate)
                .orElse(null);
        EventoWebhookPago lockedEvent = findWebhookEvent(eventId);
        if (isProcessedWebhook(lockedEvent)) {
            return null;
        }
        EventoWebhookPago event = lockedEvent == null ? new EventoWebhookPago() : lockedEvent;
        int attempts = event.getIntentosProcesamiento() == null
                ? 1
                : event.getIntentosProcesamiento() + 1;
        event.setIdPago(payment == null ? null : payment.getIdPago());
        event.setProveedorPago(METHOD_PAGADITO);
        event.setEntornoPago(environment);
        event.setIdEventoProveedor(eventId);
        event.setTipoEvento(eventType);
        event.setFirmaValida(validSignature);
        event.setPayload(objectMapper.convertValue(root, new TypeReference<>() { }));
        event.setEstadoProcesamiento(validSignature ? "PENDIENTE" : "RECHAZADO");
        event.setIntentosProcesamiento(attempts);
        event.setFechaRecepcion(LocalDateTime.now());
        event.setFechaProcesamiento(null);
        event.setUltimoError(null);
        if (!validSignature) {
            event.setUltimoError("Firma no valida.");
            webhookRepository.save(event);
            return new IllegalArgumentException("La firma del webhook de Pagadito no es valida.");
        }
        if (payment == null) {
            event.setEstadoProcesamiento("ERROR");
            event.setUltimoError("No existe un pago para el ERN recibido.");
            webhookRepository.save(event);
            return new ResourceNotFoundException("No existe un pago para el evento recibido.");
        }
        webhookRepository.save(event);
        String token;
        String providerStatus;
        try {
            validateWebhookAmount(payment, resource.path("amount"));
            token = requiredText(resource, "token");
            providerStatus = requiredText(resource, "status").toUpperCase(Locale.ROOT);
        } catch (IllegalArgumentException exception) {
            event.setEstadoProcesamiento("ERROR");
            event.setUltimoError(exception.getMessage());
            webhookRepository.save(event);
            return exception;
        }
        IntentoPago attempt = attemptRepository.findByReferenciaComercio(commerceReference)
                .orElseThrow(() -> new ResourceNotFoundException("El intento de pago no existe."));
        attempt.setReferenciaProveedor(token);
        attemptRepository.save(attempt);
        if (isCurrentAttempt(payment, attempt)) {
            payment.setReferenciaProveedor(token);
        }
        applyProviderStatus(
                payment,
                attempt,
                new PagaditoClient.TransactionStatus(
                        providerStatus,
                        resource.path("reference").asText(null),
                        resource.path("update_timestamp").asText(null)
                ),
                "WEBHOOK:" + eventId
        );
        paymentRepository.save(payment);
        event.setEstadoProcesamiento("PROCESADO");
        event.setFechaProcesamiento(LocalDateTime.now());
        webhookRepository.save(event);
        return null;
    }

    private EventoWebhookPago findWebhookEvent(String eventId) {
        return webhookRepository
                .findByProveedorPagoAndEntornoPagoAndIdEventoProveedor(
                        METHOD_PAGADITO,
                        environment,
                        eventId
                )
                .orElse(null);
    }

    private boolean isProcessedWebhook(EventoWebhookPago event) {
        return event != null && "PROCESADO".equals(event.getEstadoProcesamiento());
    }

    @Transactional
    public boolean releaseForApprovedDelivery(TrabajoAsignado job) {
        Pago payment = findPaymentByJobForUpdate(job.getIdTrabajo());
        LocalDateTime now = LocalDateTime.now();
        if (METHOD_PAGADITO.equals(payment.getMetodoPago())) {
            if (!FUNDS_HELD.equals(payment.getEstadoPago())) {
                throw new ResourceConflictException(
                        "No se puede aprobar la entrega sin un pago protegido confirmado."
                );
            }
            payment.setEstadoPago(PAYMENT_RELEASED);
            payment.setFechaLiberacion(now);
            ledgerService.registerSandboxPayout(payment);
            recordMovement(
                    payment,
                    payment.getIdEstudiante(),
                    "PAGO_LIBERADO",
                    "DISPONIBLE",
                    payment.getMontoEstudiante(),
                    "Pago liberado por entrega aprobada",
                    "RELEASE:" + payment.getUuidPago(),
                    payment.getReferenciaProveedor()
            );
            payment.setFechaActualizacion(now);
            paymentRepository.save(payment);
            return true;
        }

        if (!EXTERNAL_PENDING.equals(payment.getEstadoPago())) {
            throw new ResourceConflictException(
                    "El pago en efectivo ya fue confirmado o no esta pendiente."
            );
        }
        return false;
    }

    @Transactional
    public PaymentResponse confirmCashReceipt(Integer currentUserId, Integer jobId) {
        Pago payment = paymentRepository.findByIdTrabajoForUpdate(jobId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El trabajo aun no tiene un pago asociado."
                ));
        if (!payment.getIdEstudiante().equals(currentUserId)) {
            throw new ForbiddenOperationException(
                    "Solo el estudiante asignado puede confirmar que recibio el efectivo."
            );
        }
        if (!METHOD_CASH.equals(payment.getMetodoPago())) {
            throw new ResourceConflictException("Este trabajo no utiliza pago en efectivo.");
        }
        if (!EXTERNAL_PENDING.equals(payment.getEstadoPago())) {
            throw new ResourceConflictException("El pago en efectivo ya fue confirmado.");
        }

        TrabajoAsignado job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El trabajo asociado al pago no existe."
                ));
        if (!JOB_CASH_CONFIRMATION_PENDING.equals(job.getEstadoTrabajo())) {
            throw new ResourceConflictException(
                    "El cliente aun no ha aprobado la entrega y declarado el pago."
            );
        }

        LocalDateTime now = LocalDateTime.now();
        payment.setEstadoPago(EXTERNAL_CONFIRMED);
        payment.setFechaConfirmacion(now);
        payment.setFechaLiberacion(now);
        payment.setFechaActualizacion(now);
        paymentRepository.save(payment);
        job.setEstadoTrabajo(JOB_FINISHED);
        jobRepository.save(job);
        recordMovement(
                payment,
                currentUserId,
                "PAGO_EFECTIVO_CONFIRMADO",
                "EXTERNO",
                payment.getMontoEstudiante(),
                "Pago en efectivo confirmado por el estudiante",
                "CASH_CONFIRMED:" + payment.getUuidPago(),
                null
        );
        notificationService.create(
                payment.getIdCliente(),
                "Pago en efectivo confirmado",
                "El estudiante confirmó el pago del trabajo #" + jobId + ".",
                TipoNotificacion.PAGO,
                jobId
        );
        return PaymentResponse.fromEntity(payment, currentUserId);
    }

    private void applyProviderStatus(
            Pago payment,
            IntentoPago attempt,
            PagaditoClient.TransactionStatus providerStatus,
            String idempotencyKey
    ) {
        String status = providerStatus.status();
        if ("COMPLETED".equals(status)) {
            applyCompletedCharge(payment, attempt, providerStatus.reference(), idempotencyKey);
            return;
        }
        // El dinero ya se repartio y no se deshace solo: alguien tiene que verlo.
        if ("REVOKED".equals(status) && CONFIRMED_STATES.contains(payment.getEstadoPago())) {
            LOGGER.warn(
                    "Pagadito revoco el pago {} (intento {}) despues de confirmarlo, en estado {}: hay que revisarlo a mano.",
                    payment.getIdPago(), attempt.getIdIntento(), payment.getEstadoPago()
            );
        }
        // Que un enlace reemplazado venza o falle no dice nada del enlace vigente.
        if (!isCurrentAttempt(payment, attempt)
                || !canApplyProviderStatus(payment.getEstadoPago(), status)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        switch (status) {
            case "REGISTERED" -> payment.setEstadoPago("PAGO_REGISTRADO");
            case "VERIFYING" -> payment.setEstadoPago("PAGO_EN_VERIFICACION");
            case "FAILED" -> payment.setEstadoPago("PAGO_FALLIDO");
            case "CANCELED" -> payment.setEstadoPago("PAGO_CANCELADO");
            case "EXPIRED" -> payment.setEstadoPago("PAGO_EXPIRADO");
            case "REVOKED" -> payment.setEstadoPago("PAGO_REVOCADO");
            default -> throw new PaymentProviderException("Pagadito devolvio el estado " + status + ".");
        }
        payment.setFechaActualizacion(now);
    }

    /**
     * COMPLETED significa que el cliente ya puso el dinero, asi que nunca se descarta:
     * confirma el pago aunque llegue tarde o por un enlace reemplazado, y si el pago
     * ya estaba confirmado por otro enlace, o el trabajo se cancelo sin pagar, queda
     * anotado para devolverlo.
     */
    private void applyCompletedCharge(
            Pago payment,
            IntentoPago attempt,
            String providerReference,
            String idempotencyKey
    ) {
        boolean cancelled = PAYMENT_CANCELLED.equals(payment.getEstadoPago());
        if (!cancelled && !CONFIRMED_STATES.contains(payment.getEstadoPago())) {
            payment.setReferenciaComercio(attempt.getReferenciaComercio());
            payment.setReferenciaProveedor(attempt.getReferenciaProveedor());
            confirmProtectedPayment(payment, providerReference, idempotencyKey);
            payment.setFechaActualizacion(LocalDateTime.now());
            return;
        }
        if (!cancelled && isCurrentAttempt(payment, attempt)) {
            return;
        }
        String reason = cancelled
                ? "Cobro recibido después de cancelar el trabajo."
                : "Cobro repetido del cliente. El pago del trabajo no cambia.";
        if (!ledgerService.registerChargeToRefund(payment, attempt, reason)) {
            return;
        }
        LOGGER.warn(
                "Cobro {} en el pago {} (intento {}): hay un reembolso pendiente de devolver.",
                cancelled ? "posterior a la cancelacion" : "repetido",
                payment.getIdPago(),
                attempt.getIdIntento()
        );
        recordMovement(
                payment,
                payment.getIdCliente(),
                cancelled ? "COBRO_TRAS_CANCELACION" : "COBRO_DUPLICADO",
                "NINGUNO",
                payment.getMontoTotalCliente(),
                cancelled
                        ? "Cobro de un trabajo cancelado; reembolso pendiente"
                        : "Cobro repetido; reembolso pendiente",
                "DUPLICATE:" + attempt.getIdIntento(),
                attempt.getReferenciaProveedor()
        );
        notificationService.create(
                payment.getIdCliente(),
                cancelled ? "Recibimos el pago de un trabajo cancelado" : "Recibimos un pago repetido",
                (cancelled
                        ? "El trabajo #" + payment.getIdTrabajo() + " ya estaba cancelado."
                                + " Registramos un reembolso pendiente por lo que pagaste."
                        : "Pagaste dos veces el trabajo #" + payment.getIdTrabajo()
                                + ". Registramos un reembolso pendiente por el segundo cobro."),
                TipoNotificacion.PAGO,
                payment.getIdTrabajo()
        );
    }

    private boolean isCurrentAttempt(Pago payment, IntentoPago attempt) {
        return attempt.getReferenciaComercio().equals(payment.getReferenciaComercio());
    }

    private boolean canApplyProviderStatus(String currentState, String providerStatus) {
        if (CONFIRMED_STATES.contains(currentState)
                || TERMINAL_PROVIDER_STATES.contains(currentState)
                || PAYMENT_CANCELLED.equals(currentState)) {
            return false;
        }
        if ("PAGO_EN_VERIFICACION".equals(currentState)) {
            return Set.of("VERIFYING", "REVOKED").contains(providerStatus);
        }
        return true;
    }

    private void confirmProtectedPayment(Pago payment, String providerReference, String idempotencyKey) {
        payment.setEstadoPago(FUNDS_HELD);
        payment.setFechaConfirmacion(LocalDateTime.now());
        TrabajoAsignado job = jobRepository.findById(payment.getIdTrabajo())
                .orElseThrow(() -> new ResourceNotFoundException("El trabajo asociado al pago no existe."));
        job.setEstadoTrabajo("EN_PROCESO");
        jobRepository.save(job);
        recordMovement(
                payment,
                payment.getIdEstudiante(),
                "FONDOS_RETENIDOS",
                "RETENIDO",
                payment.getMontoEstudiante(),
                "Pago protegido confirmado; fondos retenidos hasta aprobar la entrega",
                idempotencyKey,
                providerReference
        );
        notificationService.create(
                payment.getIdEstudiante(),
                "Pago protegido confirmado",
                "Ya podés iniciar el trabajo #" + payment.getIdTrabajo() + ".",
                TipoNotificacion.PAGO,
                payment.getIdTrabajo()
        );
    }

    private void recordMovement(
            Pago payment,
            Integer userId,
            String type,
            String affectedBalance,
            BigDecimal amount,
            String description,
            String idempotencyKey,
            String providerReference
    ) {
        if (movementRepository.existsByClaveIdempotencia(idempotencyKey)) {
            return;
        }
        TransaccionPago movement = new TransaccionPago();
        movement.setIdPago(payment.getIdPago());
        movement.setIdUsuario(userId);
        movement.setTipoMovimiento(type);
        movement.setSaldoAfectado(affectedBalance);
        movement.setMonto(money(amount));
        movement.setMoneda("NIO");
        movement.setEstadoMovimiento("REGISTRADO");
        movement.setProveedorPago(payment.getProveedorPago());
        movement.setClaveIdempotencia(idempotencyKey);
        movement.setReferenciaProveedor(providerReference);
        movement.setFechaEventoProveedor(providerReference == null ? null : LocalDateTime.now());
        movement.setFechaRegistro(LocalDateTime.now());
        movement.setDescripcion(description);
        movement.setMetadatos(Map.of("idTrabajo", payment.getIdTrabajo()));
        movementRepository.save(movement);
    }

    private void validateWebhookAmount(Pago payment, JsonNode amount) {
        BigDecimal received = new BigDecimal(requiredText(amount, "total"));
        String currency = requiredText(amount, "currency");
        if (money(received).compareTo(payment.getMontoTotalCliente()) != 0
                || !payment.getMonedaCobro().equalsIgnoreCase(currency)) {
            throw new IllegalArgumentException("El monto del webhook no coincide con el pago registrado.");
        }
    }

    private Pago findPayment(Integer paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("El pago indicado no existe."));
    }

    private Pago findPaymentForUpdate(Integer paymentId) {
        return paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("El pago indicado no existe."));
    }

    private Pago findPaymentByJob(Integer jobId) {
        return paymentRepository.findByIdTrabajo(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("El trabajo aun no tiene un pago asociado."));
    }

    private Pago findPaymentByJobForUpdate(Integer jobId) {
        return paymentRepository.findByIdTrabajoForUpdate(jobId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El trabajo aun no tiene un pago asociado."
                ));
    }

    private void requireParticipant(Pago payment, Integer currentUserId) {
        if (!payment.getIdCliente().equals(currentUserId)
                && !payment.getIdEstudiante().equals(currentUserId)) {
            throw new ForbiddenOperationException("No puedes consultar este pago.");
        }
    }

    private String normalizeMethod(String value) {
        String method = value == null ? METHOD_PAGADITO : value.trim().toUpperCase(Locale.ROOT);
        if (!METHOD_PAGADITO.equals(method) && !METHOD_CASH.equals(method)) {
            throw new IllegalArgumentException("El metodo de pago debe ser PAGADITO o EFECTIVO.");
        }
        return method;
    }

    private String newCommerceReference() {
        return "T4KASH-" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    }

    private BigDecimal percentage(BigDecimal amount, BigDecimal percent) {
        return money(amount.multiply(percent).divide(ONE_HUNDRED, 8, RoundingMode.HALF_UP));
    }

    private BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private JsonNode readJson(String rawBody) {
        try {
            return objectMapper.readTree(rawBody);
        } catch (Exception exception) {
            throw new IllegalArgumentException("El webhook no contiene un JSON valido.");
        }
    }

    private String requiredText(JsonNode node, String field) {
        String value = node.path(field).asText();
        if (value.isBlank()) {
            throw new IllegalArgumentException("El webhook no contiene " + field + ".");
        }
        return value;
    }

    private record CheckoutRequest(
            Integer paymentId,
            String previousToken,
            BigDecimal amount,
            Integer taskId,
            String taskTitle
    ) { }

    /** Resultado de revisar el enlace anterior: conflicto, enlace reutilizable o intento nuevo. */
    private record CheckoutStep(
            String conflict,
            CheckoutResponse openCheckout,
            Long attemptId,
            String commerceReference
    ) {
        static CheckoutStep conflict(String message) {
            return new CheckoutStep(message, null, null, null);
        }

        static CheckoutStep reopen(CheckoutResponse checkout) {
            return new CheckoutStep(null, checkout, null, null);
        }

        static CheckoutStep create(Long attemptId, String commerceReference) {
            return new CheckoutStep(null, null, attemptId, commerceReference);
        }
    }
}
