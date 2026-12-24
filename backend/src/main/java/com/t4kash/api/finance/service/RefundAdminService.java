package com.t4kash.api.finance.service;

import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.config.PaginationSupport;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.exception.ResourceNotFoundException;
import com.t4kash.api.finance.dto.AdminRefundResponse;
import com.t4kash.api.finance.entity.Pago;
import com.t4kash.api.finance.entity.ReembolsoPago;
import com.t4kash.api.finance.repository.PagoRepository;
import com.t4kash.api.finance.repository.ReembolsoPagoRepository;
import com.t4kash.api.identity.dto.PublicIdentityResponse;
import com.t4kash.api.identity.service.PublicProfileService;
import com.t4kash.api.moderation.service.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reembolsos que administracion hace a mano en Pagadito y despues confirma aqui. Confirmar no
 * mueve dinero: deja constancia de que ya se devolvio.
 */
@Service
public class RefundAdminService {
    private static final String PENDING = "PENDIENTE";
    private static final String CONFIRMED = "CONFIRMADO";
    private static final Set<String> STATES = Set.of(PENDING, CONFIRMED);

    private final ReembolsoPagoRepository refundRepository;
    private final PagoRepository paymentRepository;
    private final PublicProfileService profileService;
    private final FinancialLedgerService ledgerService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public RefundAdminService(
            ReembolsoPagoRepository refundRepository,
            PagoRepository paymentRepository,
            PublicProfileService profileService,
            FinancialLedgerService ledgerService,
            NotificationService notificationService,
            AuditService auditService
    ) {
        this.refundRepository = refundRepository;
        this.paymentRepository = paymentRepository;
        this.profileService = profileService;
        this.ledgerService = ledgerService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<AdminRefundResponse> list(String requestedState, int page, int size) {
        String state = requestedState.trim().toUpperCase(Locale.ROOT);
        if (!STATES.contains(state)) {
            throw new IllegalArgumentException("El estado debe ser PENDIENTE o CONFIRMADO.");
        }
        List<ReembolsoPago> refunds = refundRepository
                .findByEstadoReembolsoOrderByFechaSolicitudAscIdReembolsoAsc(
                        state,
                        PaginationSupport.page(page, size)
                );
        Map<Integer, Pago> payments = paymentRepository
                .findAllById(refunds.stream().map(ReembolsoPago::getIdPago).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Pago::getIdPago, Function.identity()));
        Map<Integer, PublicIdentityResponse> clients = profileService.getIdentities(
                payments.values().stream().map(Pago::getIdCliente).filter(Objects::nonNull).toList()
        );
        return refunds.stream()
                .map(refund -> {
                    Pago payment = payments.get(refund.getIdPago());
                    return AdminRefundResponse.fromEntity(refund, payment, clients.get(payment.getIdCliente()));
                })
                .toList();
    }

    @Transactional
    public AdminRefundResponse confirm(
            Integer adminId,
            Integer refundId,
            String requestedReference,
            String ipAddress,
            String userAgent
    ) {
        ReembolsoPago refund = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos ese reembolso."));
        if (!PENDING.equals(refund.getEstadoReembolso())) {
            throw new ResourceConflictException("Este reembolso ya no está pendiente.");
        }
        Pago payment = paymentRepository.findById(refund.getIdPago())
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos el pago del reembolso."));
        String reference = requestedReference.trim();
        // La referencia del cobro original queda en la auditoria: la nueva la reemplaza.
        Map<String, Object> before = auditData(refund);
        LocalDateTime now = LocalDateTime.now();
        refund.setEstadoReembolso(CONFIRMED);
        refund.setReferenciaProveedor(reference);
        refund.setFechaProcesamiento(now);
        refund.setFechaConfirmacion(now);
        refundRepository.save(refund);

        ledgerService.recordMovement(
                payment,
                payment.getIdCliente(),
                "REEMBOLSO_CONFIRMADO",
                "REEMBOLSADO",
                refund.getMontoReembolso(),
                "Reembolso confirmado por administración",
                "REFUND:CONFIRMED:" + refundId
        );
        auditService.record(
                adminId,
                "CONFIRMAR_REEMBOLSO",
                "reembolsos_pago",
                refundId,
                before,
                auditData(refund),
                ipAddress,
                userAgent
        );
        notificationService.create(
                payment.getIdCliente(),
                "Reembolso realizado",
                "Te devolvimos %s %s. Referencia: %s.".formatted(
                        refund.getMoneda(), refund.getMontoReembolso().toPlainString(), reference
                ),
                TipoNotificacion.PAGO,
                payment.getIdTrabajo()
        );
        return AdminRefundResponse.fromEntity(
                refund, payment, profileService.getIdentity(payment.getIdCliente())
        );
    }

    private Map<String, Object> auditData(ReembolsoPago refund) {
        return Map.of(
                "estado", refund.getEstadoReembolso(),
                "monto", refund.getMontoReembolso(),
                "referencia", Objects.toString(refund.getReferenciaProveedor(), "")
        );
    }
}
