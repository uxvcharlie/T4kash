package com.t4kash.app.ui.service

import com.t4kash.app.ui.model.DeleteAccountRequest
import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.model.ReportDto
import com.t4kash.app.ui.model.ReportUserRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface AccountSafetyApiService {
    @GET("blocks")
    suspend fun getBlockedUsers(): List<PublicIdentityDto>

    @POST("users/{userId}/block")
    suspend fun blockUser(@Path("userId") userId: Int)

    @DELETE("users/{userId}/block")
    suspend fun unblockUser(@Path("userId") userId: Int)

    @POST("users/{userId}/reports")
    suspend fun reportUser(
        @Path("userId") userId: Int,
        @Body request: ReportUserRequest
    ): ReportDto

    @POST("account/delete")
    suspend fun deleteAccount(@Body request: DeleteAccountRequest)
}
