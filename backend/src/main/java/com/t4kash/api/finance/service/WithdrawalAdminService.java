package com.t4kash.api.finance.service;

import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.config.PaginationSupport;
import com.t4kash.api.exception.ForbiddenOperationException;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.finance.dto.AdminWithdrawalResponse;
import com.t4kash.api.finance.entity.EstadoRetiro;
import com.t4kash.api.finance.entity.MetodoCobro;
import com.t4kash.api.finance.entity.Retiro;
import com.t4kash.api.finance.repository.MetodoCobroRepository;
import com.t4kash.api.finance.repository.RetiroRepository;
import com.t4kash.api.identity.dto.PublicIdentityResponse;
import com.t4kash.api.identity.repository.UsuarioRolRepository;
import com.t4kash.api.identity.service.AccountLockService;
import com.t4kash.api.identity.service.PublicProfileService;
import com.t4kash.api.moderation.service.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Retiros que administracion transfiere a mano desde el banco y despues marca aqui. Marcar no
 * mueve dinero: deja constancia. Cada paso bloquea primero a la persona y despues el retiro.
 */
@Service
public class WithdrawalAdminService {
    private final RetiroRepository withdrawalRepository;
    private final MetodoCobroRepository accountRepository;
    private final StudentBalanceService balanceService;
    private final AccountLockService accountLock;
    private final UsuarioRolRepository roleRepository;
    private final PublicProfileService profileService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AccountNumberCipher numberCipher;

    public WithdrawalAdminService(
            RetiroRepository withdrawalRepository,
            MetodoCobroRepository accountRepository,
            StudentBalanceService balanceService,
            AccountLockService accountLock,
            UsuarioRolRepository roleRepository,
            PublicProfileService profileService,
            NotificationService notificationService,
            AuditService auditService,
            AccountNumberCipher numberCipher
    ) {
        this.withdrawalRepository = withdrawalRepository;
        this.accountRepository = accountRepository;
        this.balanceService = balanceService;
        this.accountLock = accountLock;
        this.roleRepository = roleRepository;
        this.profileService = profileService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.numberCipher = numberCipher;
    }

    @Transactional(readOnly = true)
    public List<AdminWithdrawalResponse> list(String requestedState, int page, int size) {
        List<Retiro> withdrawals = withdrawalRepository.findByEstadoRetiroOrderByFechaSolicitudAscIdRetiroAsc(
                parseState(requestedState), PaginationSupport.page(page, size)
        );
        return toResponses(withdrawals);
    }

    /** Desde aqui la persona ya no puede cancelar y otro administrador ya no lo puede tomar. */
    @Transactional
    public AdminWithdrawalResponse take(Integer adminId, Integer withdrawalId, String ipAddress, String userAgent) {
        Retiro withdrawal = lock(adminId, withdrawalId);
        if (withdrawal.getEstadoRetiro() != EstadoRetiro.PENDIENTE) {
            throw new ResourceConflictException("Este retiro ya no está pendiente.");
        }
        requireCurrentEnvironment(withdrawal);
        // Ultima revision antes de ver el numero de cuenta: un pago pudo dejar de estar liberado.
        if (!balanceService.balanceOf(withdrawal.getIdUsuario()).coversWithdrawals()) {
            throw new ResourceConflictException(
                    "Los pagos liberados de esta persona ya no cubren este retiro. Revisá sus pagos o rechazalo."
            );
        }
        // Si no se puede leer, no hay a donde transferir: se avisa antes de tomarlo.
        MetodoCobro account = accountOf(withdrawal);
        numberCipher.decrypt(account.getNumeroCuenta(), account.contextoDeCifrado());
        Map<String, Object> before = WithdrawalService.auditData(withdrawal);
        return advance(
                adminId, withdrawal, EstadoRetiro.EN_PROCESO, "TOMAR_RETIRO", before,
                "Tu retiro está en proceso",
                "Estamos transfiriendo tu retiro de %s.".formatted(amount(withdrawal)),
                ipAddress, userAgent
        );
    }

    @Transactional
    public AdminWithdrawalResponse pay(
            Integer adminId,
            Integer withdrawalId,
            String requestedReference,
            String ipAddress,
            String userAgent
    ) {
        Retiro withdrawal = lock(adminId, withdrawalId);
        if (withdrawal.getEstadoRetiro() != EstadoRetiro.EN_PROCESO) {
            throw new ResourceConflictException("Solo se puede marcar como pagado un retiro en proceso.");
        }
        requireNotTakenByOther(adminId, withdrawal);
        requireCurrentEnvironment(withdrawal);
        MetodoCobro account = accountOf(withdrawal);
        String reference = requestedReference.trim();
        requireWithoutAccountNumber(reference, account);
        Map<String, Object> before = WithdrawalService.auditData(withdrawal);
        withdrawal.setReferencia(reference);
        withdrawal.setFechaPago(LocalDateTime.now());
        return advance(
                adminId, withdrawal, EstadoRetiro.PAGADO, "PAGAR_RETIRO", before,
                "Retiro pagado",
                "Transferimos %s a tu cuenta de %s terminada en %s. Referencia: %s.".formatted(
                        amount(withdrawal), account.getNombreBanco(), account.getUltimosCuatro(), reference
                ),
                ipAddress, userAgent
        );
    }

    @Transactional
    public AdminWithdrawalResponse reject(
            Integer adminId,
            Integer withdrawalId,
            String requestedReason,
            String ipAddress,
            String userAgent
    ) {
        Retiro withdrawal = lock(adminId, withdrawalId);
        if (!EstadoRetiro.ABIERTOS.contains(withdrawal.getEstadoRetiro())) {
            throw new ResourceConflictException("Este retiro ya está cerrado.");
        }
        requireNotTakenByOther(adminId, withdrawal);
        String reason = requestedReason.trim();
        requireWithoutAccountNumber(reason, accountOf(withdrawal));
        Map<String, Object> before = WithdrawalService.auditData(withdrawal);
        withdrawal.setMotivoRechazo(reason);
        return advance(
                adminId, withdrawal, EstadoRetiro.RECHAZADO, "RECHAZAR_RETIRO", before,
                "No pudimos hacer tu retiro",
                "Tu retiro de %s fue rechazado y el dinero volvió a tu saldo. Motivo: %s".formatted(
                        amount(withdrawal), reason
                ),
                ipAddress, userAgent
        );
    }

    /** El dueño se lee antes que el retiro para bloquear en el mismo orden que el resto. */
    private Retiro lock(Integer adminId, Integer withdrawalId) {
        Integer ownerId = withdrawalRepository.findOwnerId(withdrawalId).orElseThrow(WithdrawalService::notFound);
        if (ownerId.equals(adminId)) {
            throw new ForbiddenOperationException("No podés atender tu propio retiro.");
        }
        accountLock.lock(ownerId);
        return withdrawalRepository.findOwnedForUpdate(withdrawalId, ownerId).orElseThrow(WithdrawalService::notFound);
    }

    /**
     * Quien lo tomo puede estar transfiriendo: si otra persona lo rechazara, el monto volveria a
     * un saldo ya pagado. Si dejo de administrar, cualquiera lo cierra para que no quede trabado.
     */
    private void requireNotTakenByOther(Integer adminId, Retiro withdrawal) {
        Integer takenBy = withdrawal.getIdAdmin();
        if (takenBy != null
                && !takenBy.equals(adminId)
                && roleRepository.findRoleNames(takenBy).contains(WithdrawalService.ADMIN_ROLE)) {
            throw new ResourceConflictException(
                    "Este retiro lo está atendiendo otra persona. Solo ella puede marcarlo como pagado o rechazarlo."
            );
        }
    }

    /** Un retiro pedido con saldo de prueba no se paga con dinero real. */
    private void requireCurrentEnvironment(Retiro withdrawal) {
        if (!balanceService.environment().equals(withdrawal.getEntornoPago())) {
            throw new ResourceConflictException(
                    "Este retiro se pidió en otro entorno de pagos (" + withdrawal.getEntornoPago()
                            + "), así que no se puede pagar. Rechazalo."
            );
        }
    }

    /** Lo que se escribe aqui llega a avisos y auditoria, donde el numero no puede estar. */
    private void requireWithoutAccountNumber(String text, MetodoCobro account) {
        String number = readableNumber(account);
        if (number != null && text.replaceAll("[\\s-]", "").contains(number)) {
            throw new IllegalArgumentException("No escribás el número de cuenta de la persona en este campo.");
        }
    }

    private AdminWithdrawalResponse advance(
            Integer adminId,
            Retiro withdrawal,
            EstadoRetiro newState,
            String action,
            Map<String, Object> before,
            String title,
            String message,
            String ipAddress,
            String userAgent
    ) {
        withdrawal.setEstadoRetiro(newState);
        withdrawal.setIdAdmin(adminId);
        withdrawal.setFechaActualizacion(LocalDateTime.now());
        withdrawalRepository.save(withdrawal);
        Map<String, Object> after = new HashMap<>(WithdrawalService.auditData(withdrawal));
        if (withdrawal.getReferencia() != null) {
            after.put("referencia", withdrawal.getReferencia());
        }
        if (withdrawal.getMotivoRechazo() != null) {
            after.put("motivo", withdrawal.getMotivoRechazo());
        }
        auditService.record(
                adminId, action, WithdrawalService.AUDIT_TABLE, withdrawal.getIdRetiro(),
                before, after, ipAddress, userAgent
        );
        // Sin referencia: en un aviso PAGO apunta a un trabajo, y un retiro no tiene.
        notificationService.create(withdrawal.getIdUsuario(), title, message, TipoNotificacion.PAGO, null);
        return toResponses(List.of(withdrawal)).getFirst();
    }

    private List<AdminWithdrawalResponse> toResponses(List<Retiro> withdrawals) {
        Map<Integer, MetodoCobro> accounts = accountRepository
                .findAllById(withdrawals.stream().map(Retiro::getIdMetodoCobro).distinct().toList())
                .stream()
                .collect(Collectors.toMap(MetodoCobro::getIdMetodoCobro, Function.identity()));
        Map<Integer, PublicIdentityResponse> people = profileService.getIdentities(
                withdrawals.stream()
                        .flatMap(withdrawal -> Stream.of(withdrawal.getIdUsuario(), withdrawal.getIdAdmin()))
                        .filter(Objects::nonNull)
                        .toList()
        );
        return withdrawals.stream()
                .map(withdrawal -> AdminWithdrawalResponse.fromEntity(
                        withdrawal,
                        accounts.get(withdrawal.getIdMetodoCobro()),
                        people.get(withdrawal.getIdUsuario()),
                        people.get(withdrawal.getIdAdmin()),
                        // El numero completo solo sale mientras alguien esta transfiriendo.
                        withdrawal.getEstadoRetiro() == EstadoRetiro.EN_PROCESO
                                ? readableNumber(accounts.get(withdrawal.getIdMetodoCobro()))
                                : null
                ))
                .toList();
    }

    /** Null si no hay numero o no se puede leer: un retiro ilegible no impide ver ni cerrar los demas. */
    private String readableNumber(MetodoCobro account) {
        if (account.getNumeroCuenta() == null) {
            return null;
        }
        try {
            return numberCipher.decrypt(account.getNumeroCuenta(), account.contextoDeCifrado());
        } catch (UnreadableAccountNumberException exception) {
            return null;
        }
    }

    private MetodoCobro accountOf(Retiro withdrawal) {
        return accountRepository.findById(withdrawal.getIdMetodoCobro()).orElseThrow();
    }

    private String amount(Retiro withdrawal) {
        return withdrawal.getMoneda() + " " + withdrawal.getMonto().toPlainString();
    }

    private EstadoRetiro parseState(String value) {
        try {
            return EstadoRetiro.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "El estado debe ser PENDIENTE, EN_PROCESO, PAGADO, CANCELADO o RECHAZADO."
            );
        }
    }
}
