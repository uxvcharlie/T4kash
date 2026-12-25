package com.t4kash.api.finance.repository;

import com.t4kash.api.finance.entity.EstadoRetiro;

import java.math.BigDecimal;

public interface WithdrawalTotalProjection {
    EstadoRetiro getEstado();

    BigDecimal getTotal();
}
