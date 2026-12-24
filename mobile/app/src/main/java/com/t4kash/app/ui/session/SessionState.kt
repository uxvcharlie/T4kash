package com.t4kash.app.ui.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sesión en memoria. Se modifica desde el hilo principal y desde los de OkHttp, por eso
 * cada cambio es atómico.
 */
internal class SessionState {
    private val mutableSession = MutableStateFlow<AuthSession?>(null)
    private var pendingExpiration = false

    val session: StateFlow<AuthSession?> = mutableSession.asStateFlow()

    @Synchronized
    fun start(session: AuthSession?) {
        pendingExpiration = false
        mutableSession.value = session
    }

    @Synchronized
    fun end() = start(null)

    /**
     * Cierra la sesión de [token]. Devuelve `false` si ya no es la actual: otra petición
     * la cerró antes, o la respuesta es de una cuenta anterior.
     */
    @Synchronized
    fun expire(token: String): Boolean {
        if (mutableSession.value?.token != token) return false
        pendingExpiration = true
        mutableSession.value = null
        return true
    }

    /** Dice, una sola vez, si la última sesión la cerró el servidor y no la persona. */
    @Synchronized
    fun consumeExpiration(): Boolean = pendingExpiration.also { pendingExpiration = false }

    /** Devuelve la sesión actualizada, o `null` si [user] no es quien tiene la sesión. */
    @Synchronized
    fun update(user: SessionUser): AuthSession? {
        val updated = mutableSession.value
            ?.takeIf { it.user.id == user.id }
            ?.copy(user = user)
            ?: return null
        mutableSession.value = updated
        return updated
    }
}
