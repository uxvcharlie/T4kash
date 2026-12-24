package com.t4kash.app.ui.push

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Une los push, que llegan por la actividad o por el servicio, con la navegación. */
internal object PushInbox {
    private val pending = MutableStateFlow<String?>(null)
    private val arrived = MutableStateFlow(0)

    /** Pantalla que pidió la notificación que se tocó. */
    val pendingRoute: StateFlow<String?> = pending.asStateFlow()

    /** Cambia con cada push que llega con la app abierta, para actualizar los contadores. */
    val arrivals: StateFlow<Int> = arrived.asStateFlow()

    /** Pantalla que se está viendo, con sus datos: "chat/7". */
    @Volatile
    var visibleRoute: String? = null

    fun open(intent: Intent?) {
        if (intent == null) return
        // Volver desde las apps recientes repite el intento original: ya se atendió.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        pushRoute(
            intent.getStringExtra(PUSH_TYPE_KEY),
            intent.getStringExtra(PUSH_REFERENCE_KEY)
        )?.let { pending.value = it }
    }

    fun clearPending() {
        pending.value = null
    }

    fun notifyArrival() = arrived.update { it + 1 }
}
