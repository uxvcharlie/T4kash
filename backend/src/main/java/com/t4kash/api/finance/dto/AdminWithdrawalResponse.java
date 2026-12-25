package com.t4kash.api.finance.dto;

import com.t4kash.api.finance.entity.EstadoRetiro;
import com.t4kash.api.finance.entity.MetodoCobro;
import com.t4kash.api.finance.entity.Retiro;
import com.t4kash.api.identity.dto.PublicIdentityResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminWithdrawalResponse(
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
        LocalDateTime fechaPago,
        PublicIdentityResponse persona,
        String titular,
        String tipoCuenta,
        PublicIdentityResponse atendidoPor,
        String numeroCuenta
) {
    /** El numero completo solo sale mientras alguien esta transfiriendo. */
    public static AdminWithdrawalResponse fromEntity(
            Retiro withdrawal,
            MetodoCobro account,
            PublicIdentityResponse person,
            PublicIdentityResponse admin
    ) {
        WithdrawalResponse base = WithdrawalResponse.fromEntity(withdrawal, account);
        return new AdminWithdrawalResponse(
                base.idRetiro(),
                base.monto(),
                base.moneda(),
                base.estado(),
                base.esPrueba(),
                base.nombreBanco(),
                base.ultimosCuatro(),
                base.referencia(),
                base.motivoRechazo(),
                base.fechaSolicitud(),
                base.fechaActualizacion(),
                base.fechaPago(),
                person,
                account.getTitular(),
                account.getTipoCuenta() == null ? null : account.getTipoCuenta().name(),
                admin,
                withdrawal.getEstadoRetiro() == EstadoRetiro.EN_PROCESO ? account.getNumeroCuenta() : null
        );
    }

    /** Para que el numero de cuenta no llegue a un registro. */
    @Override
    public String toString() {
        return "AdminWithdrawalResponse[idRetiro=" + idRetiro + ", estado=" + estado + "]";
    }
}
