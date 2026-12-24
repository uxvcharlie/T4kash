package com.t4kash.app.ui.navigation

/**
 * Pantalla que abre una notificación, o `null` si no lleva a ninguna. El significado de
 * [idReferencia] depende de [tipo]: tarea, trabajo o conversación.
 */
fun notificationRoute(tipo: String?, idReferencia: Int?): String? {
    val id = idReferencia?.takeIf { it > 0 }
    return when (tipo?.trim()?.uppercase()) {
        "TAREA", "POSTULACION" -> id?.let(Routes::taskDetails)
        "TRABAJO", "PAGO" -> id?.let(Routes::jobDetails)
        "CHAT" -> id?.let(Routes::conversation)
        // La red todavía no tiene pantalla para una sola publicación.
        "RED" -> Routes.NETWORK
        "VERIFICACION" -> Routes.IDENTITY_VERIFICATION
        "CUENTA" -> Routes.PROFILE
        else -> null
    }
}
