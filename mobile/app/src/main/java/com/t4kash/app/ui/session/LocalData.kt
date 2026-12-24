package com.t4kash.app.ui.session

import android.content.Context
import com.t4kash.app.ui.components.AppPreferences
import com.t4kash.app.ui.push.PushPreferences

/**
 * Borra lo que la app guardó en este teléfono, después de eliminar la cuenta. El token de
 * push se borra aparte, al terminar la sesión.
 */
internal fun clearLocalData(context: Context) {
    UserSession.clear()
    AppPreferences.clear(context)
    PushPreferences.clear(context)
    // Copias de las fotos y documentos que se eligieron para subir.
    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
}
