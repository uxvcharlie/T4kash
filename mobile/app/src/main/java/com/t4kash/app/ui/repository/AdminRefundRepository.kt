package com.t4kash.app.ui.repository

import com.t4kash.app.ui.model.AdminRefundDto
import com.t4kash.app.ui.model.ConfirmRefundRequest
import com.t4kash.app.ui.service.AdminRefundApiService
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.service.RetrofitClient
import com.t4kash.app.ui.service.apiCall

class AdminRefundRepository(
    private val api: AdminRefundApiService = RetrofitClient.adminRefundApiService
) {
    suspend fun loadPending(): ApiResult<List<AdminRefundDto>> =
        apiCall("No se pudieron cargar los reembolsos.") { api.getRefunds() }

    suspend fun confirm(refundId: Int, reference: String): ApiResult<AdminRefundDto> =
        apiCall("No se pudo marcar el reembolso como devuelto.") {
            api.confirmRefund(refundId, ConfirmRefundRequest(reference))
        }
}
