package com.t4kash.api.communication.entity;

/** De que trata una notificacion y, por lo tanto, a que apunta su referencia. */
public enum TipoNotificacion {
    /** Referencia: idTarea. */
    TAREA,
    /** Referencia: idTarea. */
    POSTULACION,
    /** Referencia: idTrabajo. */
    TRABAJO,
    /** Referencia: idTrabajo, o ninguna si es de un retiro o de la cuenta para recibirlo. */
    PAGO,
    /** Referencia: idConversacion. */
    CHAT,
    /** Referencia: idPublicacion. */
    RED,
    VERIFICACION,
    CUENTA
}
