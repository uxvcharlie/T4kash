package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.repository.AccountSafetyRepository
import com.t4kash.app.ui.service.ApiResult
import kotlinx.coroutines.CoroutineScope

data class PeopleSafetyUiState(
    /** `null` mientras no se pudo cargar: no es lo mismo que no haber bloqueado a nadie. */
    val blocked: List<PublicIdentityDto>? = null,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    /** Bloquear, desbloquear o reportar en curso. */
    val isSubmitting: Boolean = false,
    val actionError: String? = null,
    val infoMessage: String? = null
) {
    fun isBlocked(userId: Int): Boolean = blocked.orEmpty().any { it.idUsuario == userId }
}

/** Bloquear y reportar personas. */
class PeopleSafetyViewModel(
    private val repository: AccountSafetyRepository = AccountSafetyRepository(),
    scope: CoroutineScope? = null,
    currentUserId: () -> Int? = connectedUserId
) : ViewModel() {
    var uiState by mutableStateOf(PeopleSafetyUiState())
        private set

    private val sessionScope = SessionScope(scope ?: viewModelScope, currentUserId) {
        uiState = PeopleSafetyUiState()
    }

    fun loadBlocked(force: Boolean = false) {
        syncSession()
        if (uiState.isLoading || (!force && uiState.blocked != null)) return
        sessionScope.launch {
            uiState = uiState.copy(isLoading = true, loadError = null)
            uiState = when (val result = repository.loadBlockedUsers()) {
                is ApiResult.Success -> uiState.copy(isLoading = false, blocked = result.data)
                is ApiResult.Error -> uiState.copy(isLoading = false, loadError = result.message)
            }
        }
    }

    fun block(userId: Int, name: String, onBlocked: () -> Unit = {}) = submit {
        when (val result = repository.blockUser(userId)) {
            is ApiResult.Success -> {
                // La respuesta no trae a la persona: se pide la lista de nuevo.
                val blocked = repository.loadBlockedUsers()
                uiState = uiState.copy(
                    blocked = (blocked as? ApiResult.Success)?.data,
                    infoMessage = "Bloqueaste a $name."
                )
                onBlocked()
            }

            is ApiResult.Error -> uiState = uiState.copy(actionError = result.message)
        }
    }

    fun unblock(userId: Int, name: String, onUnblocked: () -> Unit = {}) = submit {
        when (val result = repository.unblockUser(userId)) {
            is ApiResult.Success -> {
                uiState = uiState.copy(
                    blocked = uiState.blocked?.filterNot { it.idUsuario == userId },
                    infoMessage = "Desbloqueaste a $name."
                )
                onUnblocked()
            }

            is ApiResult.Error -> uiState = uiState.copy(actionError = result.message)
        }
    }

    fun report(
        userId: Int,
        category: String,
        description: String,
        onReported: () -> Unit = {}
    ) = submit {
        when (val result = repository.reportUser(userId, category, description)) {
            is ApiResult.Success -> {
                uiState = uiState.copy(
                    infoMessage = "Recibimos tu reporte. El equipo de T4KASH lo va a revisar."
                )
                onReported()
            }

            is ApiResult.Error -> uiState = uiState.copy(actionError = result.message)
        }
    }

    fun clearActionError() {
        uiState = uiState.copy(actionError = null)
    }

    fun clearInfo() {
        uiState = uiState.copy(infoMessage = null)
    }

    /** Borra los datos si la cuenta conectada ya no es la que los cargó. */
    fun syncSession() = sessionScope.sync()

    private fun submit(action: suspend () -> Unit) {
        if (uiState.isSubmitting) return
        sessionScope.launch {
            uiState = uiState.copy(isSubmitting = true, actionError = null, infoMessage = null)
            action()
            uiState = uiState.copy(isSubmitting = false)
        }
    }
}
