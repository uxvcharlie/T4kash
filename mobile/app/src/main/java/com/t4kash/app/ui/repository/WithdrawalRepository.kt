package com.t4kash.app.ui.repository

import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.model.PayWithdrawalRequest
import com.t4kash.app.ui.model.PayoutAccountDto
import com.t4kash.app.ui.model.RejectWithdrawalRequest
import com.t4kash.app.ui.model.RequestWithdrawalRequest
import com.t4kash.app.ui.model.SavePayoutAccountRequest
import com.t4kash.app.ui.model.WithdrawalDto
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.service.RetrofitClient
import com.t4kash.app.ui.service.WithdrawalApiService
import com.t4kash.app.ui.service.apiCall
import retrofit2.HttpException

class WithdrawalRepository(
    private val api: WithdrawalApiService = RetrofitClient.withdrawalApiService
) {
    /** `null` si la persona todavía no registró una cuenta. */
    suspend fun loadAccount(): ApiResult<PayoutAccountDto?> =
        apiCall("No se pudo cargar tu cuenta para recibir.") {
            val response = api.getPayoutAccount()
            if (!response.isSuccessful) throw HttpException(response)
            response.body()
        }

    suspend fun saveAccount(request: SavePayoutAccountRequest): ApiResult<PayoutAccountDto> =
        apiCall("No se pudo guardar tu cuenta para recibir.") { api.savePayoutAccount(request) }

    suspend fun deleteAccount(): ApiResult<Unit> =
        apiCall("No se pudo quitar tu cuenta para recibir.") { api.deletePayoutAccount() }

    suspend fun loadWithdrawals(page: Int): ApiResult<List<WithdrawalDto>> =
        apiCall("No se pudieron cargar tus retiros.") {
            api.getWithdrawals(page, WITHDRAWALS_PAGE_SIZE)
        }

    suspend fun request(amount: Double): ApiResult<WithdrawalDto> =
        apiCall("No se pudo pedir el retiro.") {
            api.requestWithdrawal(RequestWithdrawalRequest(amount))
        }

    suspend fun cancel(withdrawalId: Int): ApiResult<WithdrawalDto> =
        apiCall("No se pudo cancelar el retiro.") { api.cancelWithdrawal(withdrawalId) }

    /**
     * Los que faltan pagar, primero los que ya están en proceso. Se piden después de los
     * pendientes, así uno que alguien toma en el medio aparece igual.
     */
    suspend fun loadOpenForAdmin(): ApiResult<List<AdminWithdrawalDto>> =
        apiCall("No se pudieron cargar los retiros.") {
            val pending = api.getAdminWithdrawals("PENDIENTE")
            val inProgress = api.getAdminWithdrawals("EN_PROCESO")
            (inProgress + pending).distinctBy { it.idRetiro }
        }

    suspend fun take(withdrawalId: Int): ApiResult<AdminWithdrawalDto> =
        apiCall("No se pudo tomar el retiro.") { api.takeWithdrawal(withdrawalId) }

    suspend fun pay(withdrawalId: Int, reference: String): ApiResult<AdminWithdrawalDto> =
        apiCall("No se pudo marcar el retiro como pagado.") {
            api.payWithdrawal(withdrawalId, PayWithdrawalRequest(reference))
        }

    suspend fun reject(withdrawalId: Int, reason: String): ApiResult<AdminWithdrawalDto> =
        apiCall("No se pudo rechazar el retiro.") {
            api.rejectWithdrawal(withdrawalId, RejectWithdrawalRequest(reason))
        }
}

internal const val WITHDRAWALS_PAGE_SIZE = 20
