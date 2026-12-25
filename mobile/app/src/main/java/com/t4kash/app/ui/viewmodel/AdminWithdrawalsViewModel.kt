package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.repository.WithdrawalRepository
import com.t4kash.app.ui.service.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

data class AdminWithdrawalsUiState(
    /** Pendientes y en proceso. `null` mientras no se pudo cargar. */
    val withdrawals: List<AdminWithdrawalDto>? = null,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    /** El servidor es anterior a los retiros. */
    val isUnsupported: Boolean = false,
    /** El retiro que se está pagando, en su propia pantalla. */
    val openId: Int? = null,
    val workingId: Int? = null,
    /** El último retiro en el que falló una acción, con [actionError]. */
    val errorId: Int? = null,
    val actionError: String? = null,
    val infoMessage: String? = null
) {
    val open: AdminWithdrawalDto?
        get() = withdrawals?.firstOrNull { it.idRetiro == openId }

    fun errorFor(withdrawalId: Int): String? = actionError.takeIf { errorId == withdrawalId }
}

/**
 * Retiros que administración paga a mano. Tiene los números de cuenta completos, por eso
 * vive solo mientras el panel está abierto.
 */
class AdminWithdrawalsViewModel(
    private val repository: WithdrawalRepository = WithdrawalRepository(),
    scope: CoroutineScope? = null,
    private val currentUserId: () -> Int? = connectedUserId
) : ViewModel() {
    var uiState by mutableStateOf(AdminWithdrawalsUiState())
        private set

    private var loadJob: Job? = null
    private val sessionScope = SessionScope(scope ?: viewModelScope, currentUserId) {
        uiState = AdminWithdrawalsUiState()
    }

    fun load() {
        sessionScope.sync()
        if (uiState.isLoading || uiState.workingId != null) return
        loadJob = sessionScope.launch { reload() }
    }

    /** Lo deja en proceso y abre los datos para transferir. */
    fun take(withdrawalId: Int) = work(withdrawalId) {
        when (val result = repository.take(withdrawalId)) {
            is ApiResult.Success -> uiState = uiState.copy(
                withdrawals = uiState.withdrawals
                    ?.map { if (it.idRetiro == withdrawalId) result.data else it },
                openId = withdrawalId
            )

            is ApiResult.Error -> if (result.needsReload && reload()) {
                val current = find(withdrawalId)
                val isMine = current?.atendidoPor != null &&
                    current.atendidoPor.idUsuario == currentUserId()
                if (isMine && result.isUncertain) {
                    uiState = uiState.copy(openId = withdrawalId)
                } else {
                    showError(withdrawalId, result.message)
                }
            } else {
                showError(withdrawalId, result.message)
            }
        }
    }

    fun pay(withdrawalId: Int, reference: String) = close(
        withdrawalId = withdrawalId,
        done = { amount, person -> "Registraste el pago de $amount a $person." },
        // Quien transfirió no puede quedarse pensando que tiene que hacerlo otra vez.
        notSaved = "El pago no quedó registrado. Marcalo de nuevo, pero no repitas la " +
            "transferencia.",
        action = { repository.pay(withdrawalId, reference.trim()) }
    )

    fun reject(withdrawalId: Int, reason: String) = close(
        withdrawalId = withdrawalId,
        done = { amount, person ->
            "Rechazaste el retiro de $person. Los $amount volvieron a su saldo."
        },
        notSaved = "El rechazo no quedó registrado. Intentá de nuevo.",
        action = { repository.reject(withdrawalId, reason.trim()) }
    )

    fun open(withdrawalId: Int) {
        uiState = uiState.copy(openId = withdrawalId, errorId = null, actionError = null)
    }

    fun closeDetail() {
        if (uiState.workingId != null) return
        uiState = uiState.copy(openId = null, errorId = null, actionError = null)
    }

    fun clearError() {
        uiState = uiState.copy(errorId = null, actionError = null)
    }

    fun clearInfo() {
        uiState = uiState.copy(infoMessage = null)
    }

    private fun close(
        withdrawalId: Int,
        done: (amount: String, person: String) -> String,
        notSaved: String,
        action: suspend () -> ApiResult<AdminWithdrawalDto>
    ) = work(withdrawalId) {
        val target = find(withdrawalId)
        when (val result = action()) {
            is ApiResult.Success -> uiState = uiState.copy(
                withdrawals = uiState.withdrawals?.filterNot { it.idRetiro == withdrawalId },
                openId = null,
                infoMessage = done(
                    formatNioCurrency(target?.monto ?: result.data.monto),
                    target?.persona?.nombreCompleto ?: "esta persona"
                )
            )

            is ApiResult.Error -> {
                val isReloaded = result.needsReload && reload()
                val message = when {
                    !result.isUncertain -> result.message
                    !isReloaded -> UNKNOWN_MESSAGE
                    find(withdrawalId) == null -> CLOSED_MESSAGE
                    else -> notSaved
                }
                showError(withdrawalId, message)
            }
        }
    }

    private fun work(withdrawalId: Int, action: suspend () -> Unit) {
        sessionScope.sync()
        if (uiState.workingId != null) return
        loadJob?.cancel()
        // Antes de lanzar nada: el segundo toque ya tiene que encontrarlo ocupado.
        uiState = uiState.copy(
            isLoading = false,
            workingId = withdrawalId,
            errorId = null,
            actionError = null
        )
        sessionScope.launch {
            action()
            uiState = uiState.copy(workingId = null)
        }
    }

    private suspend fun reload(): Boolean {
        uiState = uiState.copy(isLoading = true, loadError = null)
        return when (val result = repository.loadOpenForAdmin()) {
            is ApiResult.Success -> {
                uiState = uiState.copy(
                    isLoading = false,
                    isUnsupported = false,
                    withdrawals = result.data
                )
                true
            }

            is ApiResult.Error -> {
                val isUnsupported = result.httpCode == 404 && uiState.withdrawals == null
                uiState = uiState.copy(
                    isLoading = false,
                    isUnsupported = isUnsupported,
                    loadError = result.message.takeUnless { isUnsupported }
                )
                false
            }
        }
    }

    private fun find(withdrawalId: Int): AdminWithdrawalDto? =
        uiState.withdrawals?.firstOrNull { it.idRetiro == withdrawalId }

    private fun showError(withdrawalId: Int, message: String) {
        uiState = if (find(withdrawalId) != null) {
            uiState.copy(errorId = withdrawalId, actionError = message)
        } else {
            // Ya no está en la lista: el aviso no tiene una tarjeta donde mostrarse.
            uiState.copy(openId = null, infoMessage = message)
        }
    }

    // Con un 409 la lista quedó vieja: alguien más lo tomó, lo pagó o lo canceló.
    private val ApiResult.Error.needsReload: Boolean
        get() = isUncertain || httpCode == 409

    private companion object {
        const val UNKNOWN_MESSAGE = "Se cortó la conexión y no sabemos si quedó registrado. No " +
            "repitas ninguna transferencia: actualizá la lista antes de seguir."
        const val CLOSED_MESSAGE = "La respuesta no llegó, pero el retiro ya no está abierto. No " +
            "repitas ninguna transferencia."
    }
}
