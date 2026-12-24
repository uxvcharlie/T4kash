package com.t4kash.app.ui.push

import com.t4kash.app.ui.navigation.notificationRoute
import com.t4kash.app.ui.navigation.requiresSession

/** Datos que el backend manda en cada push y que Android repite al tocar la notificación. */
internal const val PUSH_TYPE_KEY = "tipo"
internal const val PUSH_REFERENCE_KEY = "idReferencia"

/** Pantalla que abre un push, o `null` si no lleva a ninguna. */
internal fun pushRoute(type: String?, reference: String?): String? =
    notificationRoute(type, reference?.trim()?.toIntOrNull())

internal enum class PushNavigation { OPEN, WAIT, DROP }

/**
 * Qué hacer con la pantalla que pidió un push. [currentRoute] es la ruta declarada en el
 * grafo. Sin sesión se descarta: la cuenta que entre después puede ser otra.
 */
internal fun pushNavigation(hasSession: Boolean, currentRoute: String?): PushNavigation = when {
    !hasSession -> PushNavigation.DROP
    // Todavía está la pantalla de inicio, que al terminar taparía a la que se abra.
    !requiresSession(currentRoute) -> PushNavigation.WAIT
    else -> PushNavigation.OPEN
}
