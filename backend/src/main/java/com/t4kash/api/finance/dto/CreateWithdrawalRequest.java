package com.t4kash.api.finance.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CreateWithdrawalRequest(
        @NotNull(message = "Escribí cuánto querés retirar.")
        @Positive(message = "El monto tiene que ser mayor que cero.")
        @Digits(integer = 10, fraction = 2, message = "El monto admite dos decimales como máximo.")
        BigDecimal monto
) {
}
