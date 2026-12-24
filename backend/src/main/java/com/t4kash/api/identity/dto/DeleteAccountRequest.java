package com.t4kash.api.identity.dto;

import jakarta.validation.constraints.NotBlank;

public record DeleteAccountRequest(
        @NotBlank(message = "Escribí tu contraseña.")
        String password
) {
}
