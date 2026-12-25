package com.t4kash.api.finance.entity;

import java.util.Set;

/**
 * PENDIENTE, EN_PROCESO y PAGADO, en ese orden. EN_PROCESO existe para que la persona no cancele
 * mientras le transfieren y para que dos administradores no paguen lo mismo.
 */
public enum EstadoRetiro {
    PENDIENTE,
    EN_PROCESO,
    PAGADO,
    CANCELADO,
    RECHAZADO;

    /** Los que todavia pueden terminar pagados: solo puede haber uno por persona. */
    public static final Set<EstadoRetiro> ABIERTOS = Set.of(PENDIENTE, EN_PROCESO);
}
