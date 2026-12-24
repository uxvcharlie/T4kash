package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.session.UserSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

/**
 * Trabajo de un ViewModel atado a la cuenta conectada.
 *
 * Los ViewModels viven más que la sesión. Cuando la cuenta cambia, cancela lo pendiente
 * y pide borrar el estado con [onAccountChanged], antes de lanzar nada para la cuenta nueva.
 */
internal class SessionScope(
    private val parent: CoroutineScope,
    private val currentUserId: () -> Int?,
    private val onAccountChanged: () -> Unit
) {
    private var ownerId = currentUserId()
    private var scope = newScope()

    fun launch(block: suspend CoroutineScope.() -> Unit): Job {
        sync()
        return scope.launch(block = block)
    }

    fun sync() {
        val userId = currentUserId()
        if (userId == ownerId) return
        ownerId = userId
        scope.cancel()
        scope = newScope()
        onAccountChanged()
    }

    private fun newScope(): CoroutineScope =
        parent + SupervisorJob(parent.coroutineContext.job)
}

internal val connectedUserId: () -> Int? = { UserSession.currentUserId }
