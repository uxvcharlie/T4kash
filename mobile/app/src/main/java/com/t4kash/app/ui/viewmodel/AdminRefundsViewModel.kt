package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.model.AdminRefundDto
import com.t4kash.app.ui.repository.AdminRefundRepository
import com.t4kash.app.ui.service.ApiResult
import kotlinx.coroutines.CoroutineScope

data class AdminRefundsUiState(
    /** `null` mientras no se pudo cargar: no es lo mismo que no haber pendientes. */
    val refunds: List<AdminRefundDto>? = null,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    val isConfirming: Boolean = false,
    val confirmError: String? = null,
    val infoMessage: String? = null
)

/** Reembolsos que un administrador devuelve a mano y después marca como hechos. */
class AdminRefundsViewModel(
    private val repository: AdminRefundRepository = AdminRefundRepository(),
    scope: CoroutineScope? = null,
    currentUserId: () -> Int? = connectedUserId
) : ViewModel() {
    var uiState by mutableStateOf(AdminRefundsUiState())
        private set

    private val sessionScope = SessionScope(scope ?: viewModelScope, currentUserId) {
        uiState = AdminRefundsUiState()
    }

    fun load() {
        if (uiState.isLoading) return
        sessionScope.launch { reload() }
    }

    fun confirm(refundId: Int, reference: String, onConfirmed: () -> Unit) {
        if (uiState.isConfirming) return
        sessionScope.launch {
            uiState = uiState.copy(isConfirming = true, confirmError = null)
            when (val result = repository.confirm(refundId, reference.trim())) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        isConfirming = false,
                        refunds = uiState.refunds?.filterNot { it.idReembolso == refundId },
                        infoMessage = "Marcaste el reembolso como devuelto."
                    )
                    onConfirmed()
                }

                is ApiResult.Error -> {
                    uiState = uiState.copy(isConfirming = false, confirmError = result.message)
                    // Otro administrador ya lo resolvió: la lista quedó vieja.
                    if (result.httpCode == 409) reload()
                }
            }
        }
    }

    fun clearConfirmError() {
        uiState = uiState.copy(confirmError = null)
    }

    fun clearInfo() {
        uiState = uiState.copy(infoMessage = null)
    }

    private suspend fun reload() {
        uiState = uiState.copy(isLoading = true, loadError = null)
        uiState = when (val result = repository.loadPending()) {
            is ApiResult.Success -> uiState.copy(isLoading = false, refunds = result.data)
            is ApiResult.Error -> uiState.copy(isLoading = false, loadError = result.message)
        }
    }
}
