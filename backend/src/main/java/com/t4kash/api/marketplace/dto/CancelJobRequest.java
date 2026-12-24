package com.t4kash.api.marketplace.dto;

import jakarta.validation.constraints.Size;

public record CancelJobRequest(
        @Size(max = 300, message = "El motivo no puede superar los 300 caracteres.")
        String motivo
) {
}
