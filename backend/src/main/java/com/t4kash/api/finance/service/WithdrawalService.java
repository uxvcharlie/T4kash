package com.t4kash.api.finance.service;

import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.config.PaginationSupport;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.exception.ResourceNotFoundException;
import com.t4kash.api.finance.dto.WithdrawalResponse;
import com.t4kash.api.finance.entity.EstadoRetiro;
import com.t4kash.api.finance.entity.MetodoCobro;
import com.t4kash.api.finance.entity.Retiro;
import com.t4kash.api.finance.repository.MetodoCobroRepository;
import com.t4kash.api.finance.repository.RetiroRepository;
import com.t4kash.api.identity.repository.UsuarioRolRepository;
import com.t4kash.api.identity.service.AccountLockService;
import com.t4kash.api.identity.service.IdentityVerificationPolicyService;
import com.t4kash.api.moderation.service.AuditService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Retiros que pide la propia persona. Los atiende WithdrawalAdminService. */
@Service
public class WithdrawalService {
    static final String AUDIT_TABLE = "retiros";
    static final String ADMIN_ROLE = "ADMIN";

    private final RetiroRepository withdrawalRepository;
    private final MetodoCobroRepository accountRepository;
    private final StudentBalanceService balanceService;
    private final AccountLockService accountLock;
    private final IdentityVerificationPolicyService identityVerificationPolicy;
    private final UsuarioRolRepository roleRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final BigDecimal minimumAmount;

    public WithdrawalService(
            RetiroRepository withdrawalRepository,
            MetodoCobroRepository accountRepository,
            StudentBalanceService balanceService,
            AccountLockService accountLock,
            IdentityVerificationPolicyService identityVerificationPolicy,
            UsuarioRolRepository roleRepository,
            NotificationService notificationService,
            AuditService auditService,
            @Value("${app.payouts.minimum-amount:100.00}") BigDecimal minimumAmount
    ) {
        this.withdrawalRepository = withdrawalRepository;
        this.accountRepository = accountRepository;
        this.balanceService = balanceService;
        this.accountLock = accountLock;
        this.identityVerificationPolicy = identityVerificationPolicy;
        this.roleRepository = roleRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.minimumAmount = minimumAmount.setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public List<WithdrawalResponse> list(Integer userId, int page, int size) {
        List<Retiro> withdrawals = withdrawalRepository.findByIdUsuarioOrderByFechaSolicitudDescIdRetiroDesc(
                userId, PaginationSupport.page(page, size)
        );
        Map<Integer, MetodoCobro> accounts = accountRepository
                .findAllById(withdrawals.stream().map(Retiro::getIdMetodoCobro).distinct().toList())
                .stream()
                .collect(Collectors.toMap(MetodoCobro::getIdMetodoCobro, Function.identity()));
        return withdrawals.stream()
                .map(withdrawal -> WithdrawalResponse.fromEntity(
                        withdrawal, accounts.get(withdrawal.getIdMetodoCobro())
                ))
                .toList();
    }

    /** Todo se decide con la persona bloqueada: dos solicitudes a la vez no ven el mismo saldo. */
    @Transactional
    public WithdrawalResponse request(Integer userId, BigDecimal requestedAmount, String ipAddress, String userAgent) {
        accountLock.lockActive(userId);
        identityVerificationPolicy.requireApproved(userId, "pedir un retiro");
        MetodoCobro account = accountRepository.findActive(userId)
                .orElseThrow(() -> new ResourceConflictException(
                        "Agregá la cuenta donde querés recibir tu dinero antes de pedir un retiro."
                ));
        if (withdrawalRepository.existsByIdUsuarioAndEstadoRetiroIn(userId, EstadoRetiro.ABIERTOS)) {
            throw new ResourceConflictException("Ya tenés un retiro abierto. Esperá a que se cierre para pedir otro.");
        }
        BigDecimal amount = requestedAmount.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal available = balanceService.balanceOf(userId).available();
        if (amount.compareTo(available) > 0) {
            throw new ResourceConflictException(
                    "Tu saldo disponible es de NIO " + available.toPlainString() + ", así que no alcanza para ese retiro."
            );
        }
        if (amount.compareTo(minimumAmount) < 0 && amount.compareTo(available) != 0) {
            throw new IllegalArgumentException(
                    "El retiro mínimo es de NIO " + minimumAmount.toPlainString()
                            + ". Podés retirar menos solo si es todo tu saldo."
            );
        }

        LocalDateTime now = LocalDateTime.now();
        Retiro withdrawal = new Retiro();
        withdrawal.setIdUsuario(userId);
        withdrawal.setIdMetodoCobro(account.getIdMetodoCobro());
        withdrawal.setMonto(amount);
        withdrawal.setMoneda("NIO");
        withdrawal.setEntornoPago(balanceService.environment());
        withdrawal.setEstadoRetiro(EstadoRetiro.PENDIENTE);
        withdrawal.setFechaSolicitud(now);
        withdrawal.setFechaActualizacion(now);
        Retiro saved = withdrawalRepository.save(withdrawal);
        auditService.record(
                userId, "SOLICITAR_RETIRO", AUDIT_TABLE, saved.getIdRetiro(),
                null, auditData(saved), ipAddress, userAgent
        );
        notifyAdministrators(saved);
        return WithdrawalResponse.fromEntity(saved, account);
    }

    /** Lo paga una persona: si nadie se entera, el dinero no sale. */
    private void notifyAdministrators(Retiro withdrawal) {
        String message = "Pidieron un retiro de %s %s. Atendelo desde Administración, en Finanzas.%s".formatted(
                withdrawal.getMoneda(),
                withdrawal.getMonto().toPlainString(),
                balanceService.isTestMoney() ? " Es saldo de prueba: no transfieras dinero real." : ""
        );
        for (Integer adminId : roleRepository.findActiveUserIds(ADMIN_ROLE)) {
            // Nadie atiende su propio retiro.
            if (!adminId.equals(withdrawal.getIdUsuario())) {
                notificationService.create(adminId, "Hay un retiro por pagar", message, TipoNotificacion.CUENTA, null);
            }
        }
    }

    @Transactional
    public WithdrawalResponse cancel(Integer userId, Integer withdrawalId, String ipAddress, String userAgent) {
        accountLock.lockActive(userId);
        Retiro withdrawal = withdrawalRepository.findOwnedForUpdate(withdrawalId, userId)
                .orElseThrow(WithdrawalService::notFound);
        if (withdrawal.getEstadoRetiro() != EstadoRetiro.PENDIENTE) {
            throw new ResourceConflictException(withdrawal.getEstadoRetiro() == EstadoRetiro.EN_PROCESO
                    ? "Ya estamos transfiriendo este retiro, así que no se puede cancelar."
                    : "Este retiro ya está cerrado.");
        }
        Map<String, Object> before = auditData(withdrawal);
        withdrawal.setEstadoRetiro(EstadoRetiro.CANCELADO);
        withdrawal.setFechaActualizacion(LocalDateTime.now());
        withdrawalRepository.save(withdrawal);
        auditService.record(
                userId, "CANCELAR_RETIRO", AUDIT_TABLE, withdrawalId,
                before, auditData(withdrawal), ipAddress, userAgent
        );
        return WithdrawalResponse.fromEntity(
                withdrawal, accountRepository.findById(withdrawal.getIdMetodoCobro()).orElseThrow()
        );
    }

    public BigDecimal minimumAmount() {
        return minimumAmount;
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("No encontramos ese retiro.");
    }

    static Map<String, Object> auditData(Retiro withdrawal) {
        return Map.of("estado", withdrawal.getEstadoRetiro().name(), "monto", withdrawal.getMonto());
    }
}
