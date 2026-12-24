package com.t4kash.app.ui.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.t4kash.app.ui.session.UserSession

class T4kashMessagingService : FirebaseMessagingService() {
    @Deprecated("El backend todavía envía a un token de Firebase.")
    override fun onNewToken(token: String) = PushRegistration.onTokenChanged()

    /** Solo se llama con la app abierta: el resto de las veces la muestra Android. */
    override fun onMessageReceived(message: RemoteMessage) {
        // Un push que ya venía en camino al cerrar la sesión es de la cuenta anterior.
        if (UserSession.current == null) return
        PushInbox.notifyArrival()
        val type = message.data[PUSH_TYPE_KEY]
        val reference = message.data[PUSH_REFERENCE_KEY]
        val route = pushRoute(type, reference)
        // Si ya está leyendo esa conversación, avisarle molesta.
        if (route != null && route == PushInbox.visibleRoute) return
        val body = message.notification?.body ?: return
        PushNotifications.show(this, message.notification?.title, body, type, reference)
    }
}
