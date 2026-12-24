package com.t4kash.app.ui.navigation

/**
 * Pantalla que abre una notificación, o `null` si no lleva a ninguna. El significado de
 * [idReferencia] depende de [tipo]: tarea, trabajo, conversación
 * o publicación.
 */
fun notificationRoute(tipo: String?, idReferencia: Int?): String? {
    val id = idReferencia?.takeIf { it > 0 }
    return when (tipo?.trim()?.uppercase()) {
        "TAREA", "POSTULACION" -> id?.let(Routes::taskDetails)
        "TRABAJO", "PAGO" -> id?.let(Routes::jobDetails)
        "CHAT" -> id?.let(Routes::conversation)
        "RED" -> id?.let(Routes::networkPost) ?: Routes.NETWORK
        "VERIFICACION" -> Routes.IDENTITY_VERIFICATION
        "CUENTA" -> Routes.PROFILE
        else -> null
    }
}
