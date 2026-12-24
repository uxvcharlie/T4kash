package com.t4kash.api.finance.dto;

import com.t4kash.api.finance.entity.Pago;
import com.t4kash.api.finance.entity.ReembolsoPago;
import com.t4kash.api.identity.dto.PublicIdentityResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminRefundResponse(
        Integer idReembolso,
        Integer idPago,
        Integer idTrabajo,
        PublicIdentityResponse cliente,
        BigDecimal monto,
        String moneda,
        String motivo,
        String estado,
        String referenciaProveedor,
        LocalDateTime fechaSolicitud
) {
    public static AdminRefundResponse fromEntity(
            ReembolsoPago refund,
            Pago payment,
            PublicIdentityResponse client
    ) {
        return new AdminRefundResponse(
                refund.getIdReembolso(),
                refund.getIdPago(),
                payment.getIdTrabajo(),
                client,
                refund.getMontoReembolso(),
                refund.getMoneda(),
                refund.getMotivo(),
                refund.getEstadoReembolso(),
                refund.getReferenciaProveedor(),
                refund.getFechaSolicitud()
        );
    }
}
