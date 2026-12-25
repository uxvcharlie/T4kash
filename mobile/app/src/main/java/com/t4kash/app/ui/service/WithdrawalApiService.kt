package com.t4kash.app.ui.service

import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.model.PayWithdrawalRequest
import com.t4kash.app.ui.model.PayoutAccountDto
import com.t4kash.app.ui.model.RejectWithdrawalRequest
import com.t4kash.app.ui.model.RequestWithdrawalRequest
import com.t4kash.app.ui.model.SavePayoutAccountRequest
import com.t4kash.app.ui.model.WithdrawalDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface WithdrawalApiService {
    /** Contesta 204, sin cuerpo, si la persona no registró ninguna. */
    @GET("wallet/payout-account")
    suspend fun getPayoutAccount(): Response<PayoutAccountDto>

    @PUT("wallet/payout-account")
    suspend fun savePayoutAccount(@Body request: SavePayoutAccountRequest): PayoutAccountDto

    @DELETE("wallet/payout-account")
    suspend fun deletePayoutAccount()

    @GET("wallet/withdrawals")
    suspend fun getWithdrawals(
        @Query("page") page: Int,
        @Query("size") size: Int
    ): List<WithdrawalDto>

    @POST("wallet/withdrawals")
    suspend fun requestWithdrawal(@Body request: RequestWithdrawalRequest): WithdrawalDto

    @POST("wallet/withdrawals/{withdrawalId}/cancel")
    suspend fun cancelWithdrawal(@Path("withdrawalId") withdrawalId: Int): WithdrawalDto

    @GET("admin/withdrawals")
    suspend fun getAdminWithdrawals(
        @Query("estado") status: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100
    ): List<AdminWithdrawalDto>

    @POST("admin/withdrawals/{withdrawalId}/take")
    suspend fun takeWithdrawal(@Path("withdrawalId") withdrawalId: Int): AdminWithdrawalDto

    @POST("admin/withdrawals/{withdrawalId}/pay")
    suspend fun payWithdrawal(
        @Path("withdrawalId") withdrawalId: Int,
        @Body request: PayWithdrawalRequest
    ): AdminWithdrawalDto

    @POST("admin/withdrawals/{withdrawalId}/reject")
    suspend fun rejectWithdrawal(
        @Path("withdrawalId") withdrawalId: Int,
        @Body request: RejectWithdrawalRequest
    ): AdminWithdrawalDto
}
