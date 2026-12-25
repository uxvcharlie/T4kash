package com.t4kash.api.finance.service;

import com.t4kash.api.finance.entity.EstadoRetiro;
import com.t4kash.api.finance.repository.PagoRepository;
import com.t4kash.api.finance.repository.RetiroRepository;
import com.t4kash.api.finance.repository.WithdrawalTotalProjection;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Unica cuenta del saldo que se puede retirar. Para decidir con el resultado, quien llama tiene
 * que haber bloqueado antes a la persona (AccountLockService).
 *
 * <p>Solo cuenta el entorno actual de Pagadito: el saldo de Sandbox es de prueba y no puede
 * volverse dinero real al pasar a produccion.
 */
@Service
public class StudentBalanceService {
    private static final String SANDBOX = "SANDBOX";

    private final PagoRepository paymentRepository;
    private final RetiroRepository withdrawalRepository;
    private final String environment;

    public StudentBalanceService(
            PagoRepository paymentRepository,
            RetiroRepository withdrawalRepository,
            @Value("${app.pagadito.environment:SANDBOX}") String environment
    ) {
        this.paymentRepository = paymentRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.environment = environment.toUpperCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public StudentBalance balanceOf(Integer userId) {
        BigDecimal released = paymentRepository.sumStudentAmountByStatuses(
                userId, environment, List.of(PaymentService.PAYMENT_RELEASED)
        );
        List<WithdrawalTotalProjection> totals = withdrawalRepository.sumByState(userId, environment);
        BigDecimal open = sum(totals, EstadoRetiro.ABIERTOS);
        BigDecimal paid = sum(totals, Set.of(EstadoRetiro.PAGADO));
        return new StudentBalance(money(released.subtract(open).subtract(paid)), open, paid);
    }

    public String environment() {
        return environment;
    }

    public boolean isTestMoney() {
        return SANDBOX.equals(environment);
    }

    private BigDecimal sum(List<WithdrawalTotalProjection> totals, Collection<EstadoRetiro> states) {
        return money(totals.stream()
                .filter(total -> states.contains(total.getEstado()))
                .map(WithdrawalTotalProjection::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
