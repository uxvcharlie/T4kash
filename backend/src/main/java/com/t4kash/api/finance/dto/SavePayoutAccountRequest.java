package com.t4kash.api.finance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SavePayoutAccountRequest(
        @NotBlank(message = "Elegí tu banco.")
        String banco,
        @NotBlank(message = "Elegí el tipo de cuenta.")
        String tipoCuenta,
        @NotBlank(message = "Escribí el nombre del titular de la cuenta.")
        @Size(max = 120, message = "El nombre del titular no puede superar los 120 caracteres.")
        String titular,
        // El formato lo revisa el servicio: el error de una anotacion lleva adentro el valor rechazado.
        @NotBlank(message = "Escribí el número de cuenta.")
        String numeroCuenta,
        @NotBlank(message = "Escribí tu contraseña.")
        String password
) {
    /** Sin esto, cualquier registro de la solicitud mostraria la cuenta y la contrasena. */
    @Override
    public String toString() {
        return "SavePayoutAccountRequest[banco=" + banco + "]";
    }
}
