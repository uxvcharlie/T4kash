package com.t4kash.app.ui.service

import com.t4kash.app.ui.model.AdminRefundDto
import com.t4kash.app.ui.model.ConfirmRefundRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface AdminRefundApiService {
    @GET("admin/refunds")
    suspend fun getRefunds(
        @Query("estado") status: String = "PENDIENTE",
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100
    ): List<AdminRefundDto>

    @POST("admin/refunds/{refundId}/confirm")
    suspend fun confirmRefund(
        @Path("refundId") refundId: Int,
        @Body request: ConfirmRefundRequest
    ): AdminRefundDto
}
