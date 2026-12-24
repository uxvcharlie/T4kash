package com.t4kash.api.communication.service;

import com.t4kash.api.communication.entity.TipoNotificacion;

/** Aviso ya guardado que falta enviar al telefono de la persona. */
public record PushNotification(
        Integer userId,
        String title,
        String message,
        TipoNotificacion type,
        Integer referenceId
) {
}
