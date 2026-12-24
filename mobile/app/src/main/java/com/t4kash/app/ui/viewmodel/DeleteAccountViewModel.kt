package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.repository.AccountSafetyRepository
import com.t4kash.app.ui.service.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class DeleteAccountUiState(
    val isDeleting: Boolean = false,
    /** La contraseña no coincide: va junto al campo. */
    val passwordError: String? = null,
    /** Lo que hay que resolver antes, tal como lo explica el servidor. */
    val pendingReason: String? = null,
    val error: String? = null
)

class DeleteAccountViewModel(
    private val repository: AccountSafetyRepository = AccountSafetyRepository(),
    private val scope: CoroutineScope? = null
) : ViewModel() {
    var uiState by mutableStateOf(DeleteAccountUiState())
        private set

    fun delete(password: String, onDeleted: () -> Unit) {
        if (uiState.isDeleting) return
        if (password.isEmpty()) {
            uiState = DeleteAccountUiState(passwordError = "Escribí tu contraseña.")
            return
        }
        (scope ?: viewModelScope).launch {
            uiState = DeleteAccountUiState(isDeleting = true)
            when (val result = repository.deleteAccount(password)) {
                is ApiResult.Success -> {
                    uiState = DeleteAccountUiState()
                    onDeleted()
                }

                is ApiResult.Error -> uiState = when (result.httpCode) {
                    400 -> DeleteAccountUiState(passwordError = result.message)
                    409 -> DeleteAccountUiState(pendingReason = result.message)
                    else -> DeleteAccountUiState(error = result.message)
                }
            }
        }
    }

    fun clearFeedback() {
        if (!uiState.isDeleting) uiState = DeleteAccountUiState()
    }
}
