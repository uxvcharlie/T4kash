package com.t4kash.api.finance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PayWithdrawalRequest(
        @NotBlank(message = "Escribí la referencia de la transferencia.")
        @Size(max = 150, message = "La referencia no puede superar los 150 caracteres.")
        String referencia
) {
}
