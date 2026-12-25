package com.t4kash.api.finance.service;

import java.math.BigDecimal;

/**
 * Saldo de una persona en el entorno actual.
 *
 * @param remaining lo liberado menos lo que ya se retiro o esta en camino. Negativo si un pago
 *                  salio de PAGO_LIBERADO despues de pedir el retiro.
 */
public record StudentBalance(BigDecimal remaining, BigDecimal inWithdrawal, BigDecimal withdrawn) {
    public BigDecimal available() {
        return remaining.max(BigDecimal.ZERO.setScale(2));
    }

    /** Los pagos liberados alcanzan para todos los retiros pedidos. */
    public boolean coversWithdrawals() {
        return remaining.signum() >= 0;
    }
}
