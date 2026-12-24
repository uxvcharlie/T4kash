package com.t4kash.api.moderation.dto;

import jakarta.validation.constraints.Size;

public record BlockUserRequest(
        @Size(max = 300, message = "El motivo no puede superar los 300 caracteres.")
        String motivo
) {
}
