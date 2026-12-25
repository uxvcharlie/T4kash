package com.t4kash.api.finance.dto;

import com.t4kash.api.finance.entity.MetodoCobro;
import com.t4kash.api.finance.entity.Retiro;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WithdrawalResponse(
        Integer idRetiro,
        BigDecimal monto,
        String moneda,
        String estado,
        boolean esPrueba,
        String nombreBanco,
        String ultimosCuatro,
        String referencia,
        String motivoRechazo,
        LocalDateTime fechaSolicitud,
        LocalDateTime fechaActualizacion,
        LocalDateTime fechaPago
) {
    public static WithdrawalResponse fromEntity(Retiro withdrawal, MetodoCobro account) {
        return new WithdrawalResponse(
                withdrawal.getIdRetiro(),
                withdrawal.getMonto(),
                withdrawal.getMoneda(),
                withdrawal.getEstadoRetiro().name(),
                "SANDBOX".equals(withdrawal.getEntornoPago()),
                account.getNombreBanco(),
                account.getUltimosCuatro(),
                withdrawal.getReferencia(),
                withdrawal.getMotivoRechazo(),
                withdrawal.getFechaSolicitud(),
                withdrawal.getFechaActualizacion(),
                withdrawal.getFechaPago()
        );
    }
}
