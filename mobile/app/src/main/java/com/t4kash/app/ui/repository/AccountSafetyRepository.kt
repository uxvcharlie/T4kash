package com.t4kash.app.ui.repository

import com.t4kash.app.ui.model.DeleteAccountRequest
import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.model.ReportDto
import com.t4kash.app.ui.model.ReportUserRequest
import com.t4kash.app.ui.service.AccountSafetyApiService
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.service.RetrofitClient
import com.t4kash.app.ui.service.apiCall

class AccountSafetyRepository(
    private val api: AccountSafetyApiService = RetrofitClient.accountSafetyApiService
) {
    suspend fun loadBlockedUsers(): ApiResult<List<PublicIdentityDto>> =
        apiCall("No se pudo cargar la lista de personas bloqueadas.") {
            api.getBlockedUsers()
        }

    suspend fun blockUser(userId: Int): ApiResult<Unit> =
        apiCall("No se pudo bloquear a esta persona.") { api.blockUser(userId) }

    suspend fun unblockUser(userId: Int): ApiResult<Unit> =
        apiCall("No se pudo desbloquear a esta persona.") { api.unblockUser(userId) }

    suspend fun reportUser(
        userId: Int,
        category: String,
        description: String
    ): ApiResult<ReportDto> = apiCall("No se pudo enviar el reporte.") {
        api.reportUser(
            userId,
            ReportUserRequest(category, description.trim().takeIf { it.isNotEmpty() })
        )
    }

    suspend fun deleteAccount(password: String): ApiResult<Unit> =
        apiCall("No se pudo eliminar la cuenta.") {
            api.deleteAccount(DeleteAccountRequest(password))
        }
}
