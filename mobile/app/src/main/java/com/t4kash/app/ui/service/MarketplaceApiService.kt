package com.t4kash.app.ui.service

import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.AcceptApplicationRequest
import com.t4kash.app.ui.model.AdminSummaryDto
import com.t4kash.app.ui.model.AttachmentDto
import com.t4kash.app.ui.model.CancelJobRequest
import com.t4kash.app.ui.model.CategoryDto
import com.t4kash.app.ui.model.CreateApplicationRequest
import com.t4kash.app.ui.model.CreateDeliveryCommentRequest
import com.t4kash.app.ui.model.CreateDeliveryRequest
import com.t4kash.app.ui.model.CreatePaymentDisputeRequest
import com.t4kash.app.ui.model.CreateTaskRequest
import com.t4kash.app.ui.model.CreateTaskReportRequest
import com.t4kash.app.ui.model.CreateRatingRequest
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.RatingDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.CheckoutDto
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.PaymentDisputeDto
import com.t4kash.app.ui.model.QuickTaskDto
import com.t4kash.app.ui.model.RequestDeliveryChangesRequest
import com.t4kash.app.ui.model.ResolvePaymentDisputeRequest
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.ReviewStudentVerificationRequest
import com.t4kash.app.ui.model.ReviewReportRequest
import com.t4kash.app.ui.model.ReportDto
import com.t4kash.app.ui.model.StudentVerificationDto
import com.t4kash.app.ui.model.TaskDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.PUT
import retrofit2.http.Query
import okhttp3.MultipartBody

interface MarketplaceApiService {
    @GET("categories")
    suspend fun getCategories(): List<CategoryDto>

    @GET("tasks")
    suspend fun getTasks(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): List<TaskDto>

    @GET("tasks/mine")
    suspend fun getMyTasks(
        @Query("page") page: Int,
        @Query("size") size: Int
    ): List<TaskDto>

    @GET("tasks/{taskId}")
    suspend fun getTask(@Path("taskId") taskId: Int): TaskDto

    @POST("tasks")
    suspend fun createTask(@Body request: CreateTaskRequest): TaskDto

    @PUT("tasks/{taskId}")
    suspend fun updateTask(
        @Path("taskId") taskId: Int,
        @Body request: CreateTaskRequest
    ): TaskDto

    @DELETE("tasks/{taskId}")
    suspend fun cancelTask(@Path("taskId") taskId: Int): TaskDto

    @GET("quick-tasks/nearby")
    suspend fun getNearbyQuickTasks(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("radiusKm") radiusKm: Double
    ): List<QuickTaskDto>

    @POST("quick-tasks/{taskId}/claim")
    suspend fun claimQuickTask(@Path("taskId") taskId: Int): JobDto

    @POST("tasks/{taskId}/applications")
    suspend fun applyToTask(
        @Path("taskId") taskId: Int,
        @Body request: CreateApplicationRequest
    ): ApplicationDto

    @GET("tasks/{taskId}/applications")
    suspend fun getApplications(
        @Path("taskId") taskId: Int
    ): List<ApplicationDto>

    @GET("applications/me")
    suspend fun getMyApplications(): List<ApplicationDto>

    @POST("applications/{applicationId}/accept")
    suspend fun acceptApplication(
        @Path("applicationId") applicationId: Int,
        @Body request: AcceptApplicationRequest
    ): JobDto

    @POST("applications/{applicationId}/reject")
    suspend fun rejectApplication(
        @Path("applicationId") applicationId: Int
    ): ApplicationDto

    @POST("applications/{applicationId}/withdraw")
    suspend fun withdrawApplication(
        @Path("applicationId") applicationId: Int
    ): ApplicationDto

    @GET("jobs")
    suspend fun getJobs(): List<JobDto>

    @POST("jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: Int,
        @Body request: CancelJobRequest
    ): JobDto

    @GET("jobs/{jobId}/deliveries")
    suspend fun getDeliveries(
        @Path("jobId") jobId: Int
    ): List<DeliveryDto>

    @POST("jobs/{jobId}/deliveries")
    suspend fun createDelivery(
        @Path("jobId") jobId: Int,
        @Body request: CreateDeliveryRequest
    ): DeliveryDto

    @POST("deliveries/{deliveryId}/approve")
    suspend fun approveDelivery(
        @Path("deliveryId") deliveryId: Int
    ): DeliveryDto

    @GET("jobs/{jobId}/ratings")
    suspend fun getRatings(@Path("jobId") jobId: Int): List<RatingDto>

    @POST("jobs/{jobId}/ratings")
    suspend fun createRating(
        @Path("jobId") jobId: Int,
        @Body request: CreateRatingRequest
    ): RatingDto

    @POST("deliveries/{deliveryId}/request-changes")
    suspend fun requestDeliveryChanges(
        @Path("deliveryId") deliveryId: Int,
        @Body request: RequestDeliveryChangesRequest
    ): DeliveryDto

    @POST("deliveries/{deliveryId}/comments")
    suspend fun commentDelivery(
        @Path("deliveryId") deliveryId: Int,
        @Body request: CreateDeliveryCommentRequest
    ): DeliveryDto

    @GET("wallet")
    suspend fun getWallet(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): WalletDto

    @POST("jobs/{jobId}/payment/checkout")
    suspend fun createPaymentCheckout(
        @Path("jobId") jobId: Int
    ): CheckoutDto

    @POST("jobs/{jobId}/payment/cash/confirm-receipt")
    suspend fun confirmCashReceipt(
        @Path("jobId") jobId: Int
    ): PaymentDto

    @POST("payments/{paymentId}/refresh")
    suspend fun refreshPayment(
        @Path("paymentId") paymentId: Int
    ): PaymentDto

    @POST("payments/{paymentId}/disputes")
    suspend fun openPaymentDispute(
        @Path("paymentId") paymentId: Int,
        @Body request: CreatePaymentDisputeRequest
    ): PaymentDisputeDto

    @GET("tasks/{taskId}/attachments")
    suspend fun getTaskAttachments(
        @Path("taskId") taskId: Int
    ): List<AttachmentDto>

    @Multipart
    @POST("tasks/{taskId}/attachments")
    suspend fun uploadTaskAttachment(
        @Path("taskId") taskId: Int,
        @Part file: MultipartBody.Part
    ): AttachmentDto

    @GET("jobs/{jobId}/attachments")
    suspend fun getJobAttachments(
        @Path("jobId") jobId: Int
    ): List<AttachmentDto>

    @Multipart
    @POST("deliveries/{deliveryId}/attachments")
    suspend fun uploadDeliveryAttachment(
        @Path("deliveryId") deliveryId: Int,
        @Part file: MultipartBody.Part
    ): AttachmentDto

    @Multipart
    @POST("student-verifications/me/attachments")
    suspend fun uploadStudentVerificationAttachment(
        @Part file: MultipartBody.Part
    ): AttachmentDto

    @POST("tasks/{taskId}/reports")
    suspend fun createTaskReport(
        @Path("taskId") taskId: Int,
        @Body request: CreateTaskReportRequest
    ): ReportDto

    @GET("reports/me")
    suspend fun getMyReports(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): List<ReportDto>

    @GET("admin/summary")
    suspend fun getAdminSummary(): AdminSummaryDto

    @GET("admin/tasks")
    suspend fun getAdminTasks(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): List<TaskDto>

    @GET("admin/reports")
    suspend fun getAdminReports(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): List<ReportDto>

    @GET("admin/payment-disputes")
    suspend fun getAdminPaymentDisputes(): List<PaymentDisputeDto>

    @DELETE("admin/tasks/{taskId}")
    suspend fun cancelTaskAsAdmin(
        @Path("taskId") taskId: Int
    ): TaskDto

    @POST("admin/reports/{reportId}/review")
    suspend fun reviewReport(
        @Path("reportId") reportId: Int,
        @Body request: ReviewReportRequest
    ): ReportDto

    @POST("admin/payment-disputes/{disputeId}/resolve")
    suspend fun resolvePaymentDispute(
        @Path("disputeId") disputeId: Int,
        @Body request: ResolvePaymentDisputeRequest
    ): PaymentDisputeDto

    @GET("student-verifications/pending")
    suspend fun getPendingStudentVerifications(): List<StudentVerificationDto>

    @POST("student-verifications/{userId}/approve")
    suspend fun approveStudentVerification(
        @Path("userId") userId: Int,
        @Body request: ReviewStudentVerificationRequest
    ): StudentVerificationDto

    @POST("student-verifications/{userId}/reject")
    suspend fun rejectStudentVerification(
        @Path("userId") userId: Int,
        @Body request: ReviewStudentVerificationRequest
    ): StudentVerificationDto
}
