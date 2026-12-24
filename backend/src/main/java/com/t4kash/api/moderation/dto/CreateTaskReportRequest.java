package com.t4kash.api.moderation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTaskReportRequest(
        @NotBlank(message = "Elegí una categoría.")
        String categoriaReporte,

        @Size(max = 700, message = "La descripción no puede superar los 700 caracteres.")
        String descripcion
) {
}
