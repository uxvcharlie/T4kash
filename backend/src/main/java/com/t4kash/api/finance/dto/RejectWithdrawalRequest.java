package com.t4kash.api.finance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectWithdrawalRequest(
        @NotBlank(message = "Escribí el motivo del rechazo.")
        @Size(max = 300, message = "El motivo no puede superar los 300 caracteres.")
        String motivo
) {
}
