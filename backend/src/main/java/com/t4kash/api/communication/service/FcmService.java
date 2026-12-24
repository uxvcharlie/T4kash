package com.t4kash.api.communication.service;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Map;

@Service
public class FcmService {
    private static final Logger LOGGER = LoggerFactory.getLogger(FcmService.class);

    /** Sin FIREBASE_CREDENTIALS_JSON no hay a donde enviar. */
    public boolean isEnabled() {
        return !FirebaseApp.getApps().isEmpty();
    }

    /**
     * Envia un push. Devuelve false solo si Firebase dice que el token ya no sirve; un fallo
     * pasajero devuelve true, porque el telefono sigue siendo valido.
     */
    public boolean send(String targetToken, String title, String body, Map<String, String> data) {
        Message message = Message.builder()
                .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                .putAllData(data)
                .setToken(targetToken)
                .build();
        try {
            String response = FirebaseMessaging.getInstance().send(message);
            LOGGER.debug("Notificacion push enviada a Firebase. ID: {}", response);
            return true;
        } catch (FirebaseMessagingException exception) {
            LOGGER.warn(
                    "Firebase rechazo una notificacion push ({}): {}",
                    exception.getMessagingErrorCode(),
                    exception.getMessage()
            );
            return !isDeadToken(exception.getMessagingErrorCode(), exception.getMessage());
        }
    }

    /**
     * INVALID_ARGUMENT tambien lo provoca un mensaje mal armado: solo cuenta como token muerto
     * si Firebase nombra al token. Si no, un error nuestro borraria los de todo el mundo.
     */
    static boolean isDeadToken(MessagingErrorCode code, String detail) {
        return code == MessagingErrorCode.UNREGISTERED
                || code == MessagingErrorCode.SENDER_ID_MISMATCH
                || (code == MessagingErrorCode.INVALID_ARGUMENT
                    && detail != null
                    && detail.toLowerCase(Locale.ROOT).contains("registration token"));
    }
}
