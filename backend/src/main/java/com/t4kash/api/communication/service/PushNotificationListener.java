package com.t4kash.api.communication.service;

import com.t4kash.api.marketplace.entity.Usuario;
import com.t4kash.api.marketplace.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Envia el push cuando la operacion ya quedo confirmada, en otro hilo.
 *
 * <p>Dentro de la transaccion, una respuesta lenta de Firebase retenia la conexion y los
 * bloqueos, y si despues la operacion fallaba el telefono ya habia mostrado algo que no paso.
 */
@Component
public class PushNotificationListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(PushNotificationListener.class);

    private final UsuarioRepository usuarioRepository;
    private final FcmService fcmService;

    public PushNotificationListener(UsuarioRepository usuarioRepository, FcmService fcmService) {
        this.usuarioRepository = usuarioRepository;
        this.fcmService = fcmService;
    }

    @Async(PushExecutorConfig.EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void send(PushNotification push) {
        try {
            if (!fcmService.isEnabled()) {
                return;
            }
            // Se lee aqui y no al crear el aviso: si la persona cerro sesion en el medio, no le llega.
            String token = usuarioRepository.findById(push.userId())
                    .map(Usuario::getFcmToken)
                    .filter(value -> !value.isBlank())
                    .orElse(null);
            if (token == null) {
                return;
            }
            Map<String, String> data = new LinkedHashMap<>();
            data.put("tipo", push.type().name());
            if (push.referenceId() != null) {
                data.put("idReferencia", push.referenceId().toString());
            }
            if (!fcmService.send(token, push.title(), push.message(), data)) {
                usuarioRepository.clearFcmToken(push.userId(), token);
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("No se pudo enviar la notificacion push: {}", exception.getMessage());
        }
    }
}
