package com.t4kash.api.finance.service;

import com.t4kash.api.exception.ResourceConflictException;

/** El numero guardado no se puede descifrar: se perdio la clave o alguien altero la fila. */
public class UnreadableAccountNumberException extends ResourceConflictException {
    public UnreadableAccountNumberException() {
        super("No pudimos leer el número de esta cuenta. Rechazá el retiro y pedile a la persona que la guarde de nuevo.");
    }
}
