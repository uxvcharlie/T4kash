package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.PayoutAccountDto
import com.t4kash.app.ui.model.SavePayoutAccountRequest
import com.t4kash.app.ui.model.WithdrawalDto
import com.t4kash.app.ui.repository.WITHDRAWALS_PAGE_SIZE
import com.t4kash.app.ui.repository.WithdrawalRepository
import com.t4kash.app.ui.service.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class WithdrawalsUiState(
    /** Solo vale cuando [withdrawals] ya cargó: `null` es que no registró ninguna. */
    val account: PayoutAccountDto? = null,
    /** El más nuevo primero. `null` mientras no se pudo cargar. */
    val withdrawals: List<WithdrawalDto>? = null,
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadError: String? = null,
    /** El servidor es anterior a los retiros. */
    val isUnsupported: Boolean = false,
    val isRequesting: Boolean = false,
    val requestError: String? = null,
    /** El servidor pide la identidad verificada. */
    val needsIdentity: Boolean = false,
    /** Se mandó una solicitud y no se sabe si llegó. No se puede mandar otra hasta saberlo. */
    val uncertainRequest: UncertainRequest? = null,
    val isSavingAccount: Boolean = false,
    val accountError: String? = null,
    val passwordError: String? = null,
    val cancellingId: Int? = null,
    val cancelError: String? = null,
    val infoMessage: String? = null
)

/** [knownIds] son los retiros que ya existían antes de mandarla. */
data class UncertainRequest(val knownIds: Set<Int>)

/** Retiros y cuenta para recibir de la persona conectada. */
class WithdrawalsViewModel(
    private val repository: WithdrawalRepository = WithdrawalRepository(),
    scope: CoroutineScope? = null,
    currentUserId: () -> Int? = connectedUserId
) : ViewModel() {
    var uiState by mutableStateOf(WithdrawalsUiState())
        private set

    private var loadJob: Job? = null
    private val sessionScope = SessionScope(scope ?: viewModelScope, currentUserId) {
        uiState = WithdrawalsUiState()
    }

    fun load() {
        syncSession()
        if (uiState.isLoading || isChanging) return
        stopLoading()
        loadJob = sessionScope.launch { reload() }
    }

    fun loadMore() {
        val loaded = uiState.withdrawals ?: return
        if (!uiState.hasMore || uiState.isLoading || uiState.isLoadingMore || isChanging) return
        loadJob = sessionScope.launch {
            uiState = uiState.copy(isLoadingMore = true, loadError = null)
            uiState = when (
                val result = repository.loadWithdrawals(loaded.size / WITHDRAWALS_PAGE_SIZE)
            ) {
                is ApiResult.Success -> uiState.copy(
                    isLoadingMore = false,
                    withdrawals = (loaded + result.data).distinctBy { it.idRetiro },
                    hasMore = result.data.size >= WITHDRAWALS_PAGE_SIZE
                )

                is ApiResult.Error ->
                    uiState.copy(isLoadingMore = false, loadError = result.message)
            }
        }
    }

    /**
     * Pide el retiro una sola vez. [onChanged] avisa que el saldo pudo cambiar y
     * [onRequested], que la solicitud existe.
     */
    fun request(amount: Double, onChanged: () -> Unit, onRequested: () -> Unit) {
        syncSession()
        val known = uiState.withdrawals ?: return
        if (isChanging || uiState.uncertainRequest != null) return
        stopLoading()
        // Antes de lanzar nada: el segundo toque ya tiene que encontrarlo ocupado.
        uiState = uiState.copy(isRequesting = true, requestError = null, needsIdentity = false)
        sessionScope.launch {
            when (val result = repository.request(amount)) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        isRequesting = false,
                        withdrawals = listOf(result.data) + known,
                        infoMessage = requestedMessage(result.data.monto)
                    )
                    onChanged()
                    onRequested()
                }

                is ApiResult.Error -> if (result.isUncertain) {
                    uiState = uiState.copy(
                        uncertainRequest = UncertainRequest(known.map { it.idRetiro }.toSet())
                    )
                    val arrived = reload() && uiState.requestError == null
                    uiState = uiState.copy(isRequesting = false)
                    if (arrived) {
                        onChanged()
                        onRequested()
                    }
                } else {
                    uiState = uiState.copy(
                        requestError = result.message,
                        needsIdentity = result.httpCode == 403
                    )
                    // El saldo, la cuenta o el retiro abierto cambiaron por otro lado.
                    if (result.httpCode == 409) {
                        reload()
                        onChanged()
                    }
                    uiState = uiState.copy(isRequesting = false)
                }
            }
        }
    }

    fun cancel(withdrawal: WithdrawalDto, onChanged: () -> Unit) {
        syncSession()
        if (isChanging) return
        stopLoading()
        val id = withdrawal.idRetiro
        uiState = uiState.copy(cancellingId = id, cancelError = null)
        sessionScope.launch {
            when (val result = repository.cancel(id)) {
                is ApiResult.Success -> uiState = uiState.copy(
                    withdrawals = uiState.withdrawals
                        ?.map { if (it.idRetiro == id) result.data else it },
                    infoMessage = cancelledMessage(withdrawal.monto)
                )

                is ApiResult.Error -> {
                    val message = result.message
                    val isReloaded = (result.isUncertain || result.httpCode == 409) && reload()
                    val wasCancelled = result.isUncertain && isReloaded &&
                        uiState.withdrawals.orEmpty().any {
                            it.idRetiro == id && it.estado.equals("CANCELADO", ignoreCase = true)
                        }
                    uiState = when {
                        wasCancelled ->
                            uiState.copy(infoMessage = cancelledMessage(withdrawal.monto))

                        result.isUncertain && !isReloaded -> uiState.copy(
                            cancelError = "No sabemos si el retiro se canceló. Actualizá la " +
                                "lista para ver cómo quedó."
                        )

                        else -> uiState.copy(cancelError = message)
                    }
                }
            }
            uiState = uiState.copy(cancellingId = null)
            onChanged()
        }
    }

    fun saveAccount(request: SavePayoutAccountRequest, onSaved: () -> Unit) =
        changeAccount {
            when (val result = repository.saveAccount(request)) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        account = result.data,
                        infoMessage = "Guardamos tu cuenta para recibir."
                    )
                    onSaved()
                }

                is ApiResult.Error -> {
                    val isPassword = result.httpCode == 400 &&
                        result.message.contains("contraseña", ignoreCase = true)
                    uiState = if (isPassword) {
                        uiState.copy(passwordError = result.message)
                    } else {
                        uiState.copy(accountError = result.message)
                    }
                    if (result.httpCode == 409) reload()
                }
            }
        }

    fun deleteAccount(onDeleted: () -> Unit) = changeAccount {
        val result = repository.deleteAccount()
        if (result is ApiResult.Error) {
            val wasDeleted = (result.isUncertain || result.httpCode == 409) && reload() &&
                uiState.account == null
            if (!wasDeleted) {
                uiState = uiState.copy(accountError = result.message)
                return@changeAccount
            }
        }
        uiState = uiState.copy(
            account = null,
            infoMessage = "Quitamos tu cuenta para recibir."
        )
        onDeleted()
    }

    fun clearRequestError() {
        uiState = uiState.copy(requestError = null, needsIdentity = false)
    }

    fun clearAccountErrors() {
        uiState = uiState.copy(accountError = null, passwordError = null)
    }

    fun clearInfo() {
        uiState = uiState.copy(infoMessage = null)
    }

    /** Borra los datos si la cuenta conectada ya no es la que los cargó. */
    fun syncSession() = sessionScope.sync()

    private val isChanging: Boolean
        get() = uiState.isRequesting || uiState.isSavingAccount || uiState.cancellingId != null

    private fun changeAccount(action: suspend () -> Unit) {
        syncSession()
        if (isChanging) return
        stopLoading()
        uiState = uiState.copy(isSavingAccount = true, accountError = null, passwordError = null)
        sessionScope.launch {
            action()
            uiState = uiState.copy(isSavingAccount = false)
        }
    }

    /** Una carga anterior al cambio traería la lista vieja y taparía la nueva. */
    private fun stopLoading() {
        loadJob?.cancel()
        uiState = uiState.copy(isLoading = false, isLoadingMore = false)
    }

    /** Devuelve `true` si trajo los datos. También resuelve la solicitud que quedó en duda. */
    private suspend fun reload(): Boolean {
        uiState = uiState.copy(isLoading = true, loadError = null)
        val (account, withdrawals) = coroutineScope {
            val account = async { repository.loadAccount() }
            val withdrawals = async { repository.loadWithdrawals(page = 0) }
            account.await() to withdrawals.await()
        }
        if (account is ApiResult.Success && withdrawals is ApiResult.Success) {
            uiState = uiState.copy(
                isLoading = false,
                isUnsupported = false,
                account = account.data,
                withdrawals = withdrawals.data,
                hasMore = withdrawals.data.size >= WITHDRAWALS_PAGE_SIZE
            )
            uiState.uncertainRequest?.let { resolve(it, withdrawals.data) }
            return true
        }
        val error = (withdrawals as? ApiResult.Error) ?: (account as ApiResult.Error)
        val isUnsupported = error.httpCode == 404 && uiState.withdrawals == null
        uiState = uiState.copy(
            isLoading = false,
            isUnsupported = isUnsupported,
            loadError = error.message.takeUnless { isUnsupported }
        )
        return false
    }

    private fun resolve(request: UncertainRequest, withdrawals: List<WithdrawalDto>) {
        val arrived = withdrawals.firstOrNull { it.idRetiro !in request.knownIds }
        uiState = uiState.copy(
            uncertainRequest = null,
            infoMessage = arrived?.let { requestedMessage(it.monto) } ?: uiState.infoMessage,
            requestError = REQUEST_LOST_MESSAGE.takeIf { arrived == null }
        )
    }

    private companion object {
        const val REQUEST_LOST_MESSAGE = "Se cortó la conexión y tu solicitud no llegó. Tu " +
            "saldo sigue igual: podés pedirla de nuevo."
    }

    private fun requestedMessage(amount: Double) =
        "Pediste un retiro de ${formatNioCurrency(amount)}. Te avisamos cuando se pague."

    private fun cancelledMessage(amount: Double) =
        "Cancelaste el retiro. Los ${formatNioCurrency(amount)} volvieron a tu saldo."
}

/** No se sabe si el servidor llegó a hacer el cambio: no contestó, o falló al contestar. */
internal val ApiResult.Error.isUncertain: Boolean
    get() = httpCode == null || httpCode >= 500
