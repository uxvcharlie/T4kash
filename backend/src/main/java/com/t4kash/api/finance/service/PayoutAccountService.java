package com.t4kash.api.finance.service;

import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.finance.dto.PayoutAccountResponse;
import com.t4kash.api.finance.dto.SavePayoutAccountRequest;
import com.t4kash.api.finance.entity.Banco;
import com.t4kash.api.finance.entity.EstadoRetiro;
import com.t4kash.api.finance.entity.MetodoCobro;
import com.t4kash.api.finance.entity.TipoCuenta;
import com.t4kash.api.finance.repository.MetodoCobroRepository;
import com.t4kash.api.finance.repository.RetiroRepository;
import com.t4kash.api.identity.service.AccountLockService;
import com.t4kash.api.identity.service.PasswordConfirmationService;
import com.t4kash.api.moderation.service.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * La cuenta bancaria donde una persona recibe sus retiros. El numero completo no sale de aqui
 * hacia registros, auditoria, avisos ni errores.
 */
@Service
public class PayoutAccountService {
    private static final Pattern NUMBER_SEPARATORS = Pattern.compile("[\\s-]");
    private static final Pattern ACCOUNT_NUMBER = Pattern.compile("[0-9]{6,20}");
    private static final String ACTIVE = "ACTIVO";
    private static final String INACTIVE = "INACTIVO";
    private static final String AUDIT_TABLE = "metodos_cobro_usuario";

    private final MetodoCobroRepository accountRepository;
    private final RetiroRepository withdrawalRepository;
    private final AccountLockService accountLock;
    private final PasswordConfirmationService passwordConfirmation;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AccountNumberCipher numberCipher;
    private final TransactionTemplate transactions;

    public PayoutAccountService(
            MetodoCobroRepository accountRepository,
            RetiroRepository withdrawalRepository,
            AccountLockService accountLock,
            PasswordConfirmationService passwordConfirmation,
            NotificationService notificationService,
            AuditService auditService,
            AccountNumberCipher numberCipher,
            TransactionTemplate transactions
    ) {
        this.accountRepository = accountRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.accountLock = accountLock;
        this.passwordConfirmation = passwordConfirmation;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.numberCipher = numberCipher;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public Optional<PayoutAccountResponse> find(Integer userId) {
        return accountRepository.findActive(userId).map(PayoutAccountResponse::fromEntity);
    }

    /** Con una sesion robada no alcanza para desviar el dinero: pide la contraseña y avisa. */
    public PayoutAccountResponse save(
            Integer userId,
            SavePayoutAccountRequest request,
            String ipAddress,
            String userAgent
    ) {
        Banco bank = parse(Banco.class, request.banco(), "Ese banco no está disponible para retiros.");
        TipoCuenta type = parse(
                TipoCuenta.class, request.tipoCuenta(), "El tipo de cuenta debe ser AHORRO o CORRIENTE."
        );
        String number = NUMBER_SEPARATORS.matcher(request.numeroCuenta()).replaceAll("");
        if (!ACCOUNT_NUMBER.matcher(number).matches()) {
            throw new IllegalArgumentException("El número de cuenta debe tener entre 6 y 20 dígitos.");
        }
        passwordConfirmation.require(
                userId, request.password(), "CLAVE_INVALIDA_AL_CAMBIAR_CUENTA", ipAddress, userAgent
        );
        return transactions.execute(status -> {
            accountLock.lockActive(userId);
            requireNoOpenWithdrawal(userId, "cambiar");
            Map<String, Object> before = accountRepository.findActive(userId).map(this::retire).orElse(null);
            MetodoCobro account = create(userId, bank, type, request.titular(), number);
            auditService.record(
                    userId, "CAMBIAR_CUENTA_RETIRO", AUDIT_TABLE, account.getIdMetodoCobro(),
                    before, auditData(account), ipAddress, userAgent
            );
            notificationService.create(
                    userId,
                    "Cambió tu cuenta para retiros",
                    "Tus retiros van a llegar a la cuenta de %s terminada en %s. Si no fuiste vos, cambiá tu contraseña."
                            .formatted(account.getNombreBanco(), account.getUltimosCuatro()),
                    TipoNotificacion.PAGO,
                    null
            );
            return PayoutAccountResponse.fromEntity(account);
        });
    }

    @Transactional
    public void delete(Integer userId, String ipAddress, String userAgent) {
        accountLock.lockActive(userId);
        requireNoOpenWithdrawal(userId, "borrar");
        accountRepository.findActive(userId).ifPresent(account -> {
            Integer accountId = account.getIdMetodoCobro();
            auditService.record(
                    userId, "BORRAR_CUENTA_RETIRO", AUDIT_TABLE, accountId, retire(account), null, ipAddress, userAgent
            );
        });
    }

    private void requireNoOpenWithdrawal(Integer userId, String action) {
        if (withdrawalRepository.existsByIdUsuarioAndEstadoRetiroIn(userId, EstadoRetiro.ABIERTOS)) {
            throw new ResourceConflictException(
                    "Tenés un retiro abierto. Vas a poder " + action + " tu cuenta cuando se cierre."
            );
        }
    }

    private MetodoCobro create(Integer userId, Banco bank, TipoCuenta type, String holder, String number) {
        LocalDateTime now = LocalDateTime.now();
        MetodoCobro account = new MetodoCobro();
        account.setIdUsuario(userId);
        account.setProveedor("TRANSFERENCIA");
        account.setAliasMetodo(bank.getNombre());
        // Al azar y no derivada del numero: dos personas pueden compartir una cuenta sin que se note.
        account.setReferenciaTokenizada(UUID.randomUUID().toString());
        account.setUltimosCuatro(number.substring(number.length() - 4));
        account.setMoneda("NIO");
        account.setPredeterminado(true);
        account.setEstadoMetodo(ACTIVE);
        account.setFechaCreacion(now);
        account.setFechaActualizacion(now);
        account.setBanco(bank);
        account.setTipoCuenta(type);
        account.setTitular(holder.trim().replaceAll("\\s+", " "));
        account.setNumeroCuenta(numberCipher.encrypt(number, account.contextoDeCifrado()));
        return accountRepository.save(account);
    }

    /**
     * Si algun retiro la uso, la fila queda como constancia de a donde fue el dinero; si no, no
     * hay motivo para guardarla. Escribe ya, porque el indice unico no admite dos activas ni un
     * instante. Devuelve lo que va a la auditoria.
     */
    private Map<String, Object> retire(MetodoCobro account) {
        Map<String, Object> before = auditData(account);
        if (withdrawalRepository.existsByIdMetodoCobro(account.getIdMetodoCobro())) {
            account.setPredeterminado(false);
            account.setEstadoMetodo(INACTIVE);
            account.setFechaActualizacion(LocalDateTime.now());
        } else {
            accountRepository.delete(account);
        }
        accountRepository.flush();
        return before;
    }

    private Map<String, Object> auditData(MetodoCobro account) {
        return Map.of("banco", account.getBanco().name(), "tipoCuenta", account.getTipoCuenta().name());
    }

    private <T extends Enum<T>> T parse(Class<T> type, String value, String message) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(message);
        }
    }
}
