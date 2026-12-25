package com.t4kash.api.finance.dto;

import com.t4kash.api.finance.entity.MetodoCobro;

import java.time.LocalDateTime;

/** La cuenta para recibir retiros. Sin el numero completo, que solo ve administracion al pagar. */
public record PayoutAccountResponse(
        String banco,
        String nombreBanco,
        String tipoCuenta,
        String titular,
        String ultimosCuatro,
        LocalDateTime fechaActualizacion
) {
    public static PayoutAccountResponse fromEntity(MetodoCobro account) {
        return new PayoutAccountResponse(
                account.getBanco().name(),
                account.getNombreBanco(),
                account.getTipoCuenta().name(),
                account.getTitular(),
                account.getUltimosCuatro(),
                account.getFechaActualizacion()
        );
    }
}
