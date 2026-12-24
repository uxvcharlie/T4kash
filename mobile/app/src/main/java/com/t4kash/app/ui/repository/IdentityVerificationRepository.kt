package com.t4kash.app.ui.repository

import com.t4kash.app.ui.model.IdentityVerificationSessionDto
import com.t4kash.app.ui.model.IdentityVerificationStatusDto
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.service.IdentityVerificationApiService
import com.t4kash.app.ui.service.RetrofitClient
import com.t4kash.app.ui.service.apiCall

class IdentityVerificationRepository(
    private val api: IdentityVerificationApiService =
        RetrofitClient.identityVerificationApiService
) {
    suspend fun getStatus(): ApiResult<IdentityVerificationStatusDto> = execute {
        api.getStatus()
    }

    suspend fun startSession(): ApiResult<IdentityVerificationSessionDto> = execute {
        api.startSession()
    }

    suspend fun refreshStatus(): ApiResult<IdentityVerificationStatusDto> = execute {
        api.refreshStatus()
    }

    private suspend fun <T> execute(block: suspend () -> T): ApiResult<T> =
        apiCall("No se pudo consultar la verificación de identidad.", block)
}
