package com.t4kash.app.ui.repository

import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.AcceptApplicationRequest
import com.t4kash.app.ui.model.AdminDashboardData
import com.t4kash.app.ui.model.AttachmentDto
import com.t4kash.app.ui.model.CancelJobRequest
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
import com.t4kash.app.ui.model.MarketplaceHomeData
import com.t4kash.app.ui.model.PendingAttachment
import com.t4kash.app.ui.model.ReviewStudentVerificationRequest
import com.t4kash.app.ui.model.ReviewReportRequest
import com.t4kash.app.ui.model.ReportDto
import com.t4kash.app.ui.model.StudentVerificationDto
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.service.MarketplaceApiService
import com.t4kash.app.ui.service.RetrofitClient
import com.t4kash.app.ui.service.apiCall
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class MarketplaceRepository(
    private val api: MarketplaceApiService = RetrofitClient.marketplaceApiService
) {
    suspend fun loadHomeData(): ApiResult<MarketplaceHomeData> {
        return apiCall("No se pudieron cargar las oportunidades.") {
            coroutineScope {
                val categories = async { api.getCategories() }
                val tasks = async { api.getTasks() }
                MarketplaceHomeData(
                    categories = categories.await(),
                    tasks = tasks.await()
                )
            }
        }
    }

    suspend fun loadMyTasks(): ApiResult<List<TaskDto>> {
        return apiCall("No se pudieron cargar tus publicaciones.") {
            val tasks = mutableListOf<TaskDto>()
            for (page in 0 until MY_TASKS_MAX_PAGES) {
                val batch = api.getMyTasks(page, MY_TASKS_PAGE_SIZE)
                tasks += batch
                if (batch.size < MY_TASKS_PAGE_SIZE) break
            }
            // Publicar mientras se pagina corre las filas y puede repetir una.
            tasks.distinctBy { it.idTarea }
        }
    }

    suspend fun loadTask(taskId: Int): ApiResult<TaskDto> {
        return apiCall("No se pudo cargar la oportunidad.") {
            api.getTask(taskId)
        }
    }

    suspend fun createTask(request: CreateTaskRequest): ApiResult<TaskDto> {
        return apiCall("No se pudo publicar la oportunidad.") {
            api.createTask(request)
        }
    }

    suspend fun updateTask(
        taskId: Int,
        request: CreateTaskRequest
    ): ApiResult<TaskDto> {
        return apiCall("No se pudo actualizar la oportunidad.") {
            api.updateTask(taskId, request)
        }
    }

    suspend fun cancelTask(taskId: Int): ApiResult<TaskDto> {
        return apiCall("No se pudo cancelar la oportunidad.") {
            api.cancelTask(taskId)
        }
    }

    suspend fun applyToTask(
        taskId: Int,
        request: CreateApplicationRequest
    ): ApiResult<ApplicationDto> {
        return apiCall("No se pudo enviar la postulación.") {
            api.applyToTask(taskId, request)
        }
    }

    suspend fun loadApplications(taskId: Int): ApiResult<List<ApplicationDto>> {
        return apiCall("No se pudieron cargar las postulaciones.") {
            api.getApplications(taskId)
        }
    }

    suspend fun loadMyApplications(): ApiResult<List<ApplicationDto>> {
        return apiCall("No se pudo cargar tu historial de postulaciones.") {
            api.getMyApplications()
        }
    }

    suspend fun acceptApplication(
        applicationId: Int,
        paymentMethod: String
    ): ApiResult<JobDto> {
        return apiCall("No se pudo aceptar la postulación.") {
            api.acceptApplication(
                applicationId,
                AcceptApplicationRequest(paymentMethod)
            )
        }
    }

    suspend fun rejectApplication(applicationId: Int): ApiResult<ApplicationDto> {
        return apiCall("No se pudo rechazar la postulación.") {
            api.rejectApplication(applicationId)
        }
    }

    suspend fun withdrawApplication(applicationId: Int): ApiResult<ApplicationDto> {
        return apiCall("No se pudo retirar la postulación.") {
            api.withdrawApplication(applicationId)
        }
    }

    suspend fun cancelJob(jobId: Int, request: CancelJobRequest): ApiResult<JobDto> {
        return apiCall("No se pudo cancelar el trabajo.") {
            api.cancelJob(jobId, request)
        }
    }

    suspend fun loadJobs(): ApiResult<List<JobDto>> {
        return apiCall("No se pudieron cargar los trabajos asignados.") {
            api.getJobs()
        }
    }

    suspend fun loadDeliveries(jobId: Int): ApiResult<List<DeliveryDto>> {
        return apiCall("No se pudieron cargar las entregas.") {
            api.getDeliveries(jobId)
        }
    }

    suspend fun createDelivery(
        jobId: Int,
        request: CreateDeliveryRequest
    ): ApiResult<DeliveryDto> {
        return apiCall("No se pudo enviar la entrega.") {
            api.createDelivery(jobId, request)
        }
    }

    suspend fun approveDelivery(deliveryId: Int): ApiResult<DeliveryDto> {
        return apiCall("No se pudo aprobar la entrega.") {
            api.approveDelivery(deliveryId)
        }
    }

    suspend fun loadRatings(jobId: Int): ApiResult<List<RatingDto>> {
        return apiCall("No se pudieron cargar las calificaciones.") {
            api.getRatings(jobId)
        }
    }

    suspend fun createRating(
        jobId: Int,
        request: CreateRatingRequest
    ): ApiResult<RatingDto> {
        return apiCall("No se pudo enviar la calificación.") {
            api.createRating(jobId, request)
        }
    }

    suspend fun requestDeliveryChanges(
        deliveryId: Int,
        request: RequestDeliveryChangesRequest
    ): ApiResult<DeliveryDto> {
        return apiCall("No se pudieron solicitar los cambios.") {
            api.requestDeliveryChanges(deliveryId, request)
        }
    }

    suspend fun commentDelivery(
        deliveryId: Int,
        request: CreateDeliveryCommentRequest
    ): ApiResult<DeliveryDto> {
        return apiCall("No se pudo registrar el comentario.") {
            api.commentDelivery(deliveryId, request)
        }
    }

    suspend fun loadNearbyQuickTasks(
        latitude: Double,
        longitude: Double,
        radiusKm: Double
    ): ApiResult<List<QuickTaskDto>> {
        return apiCall("No se pudieron buscar tareas rápidas.") {
            api.getNearbyQuickTasks(latitude, longitude, radiusKm)
        }
    }

    suspend fun claimQuickTask(taskId: Int): ApiResult<JobDto> {
        return apiCall("No se pudo tomar la tarea rápida.") {
            api.claimQuickTask(taskId)
        }
    }

    suspend fun loadWallet(): ApiResult<WalletDto> {
        return apiCall("No se pudo cargar tu billetera.") {
            api.getWallet()
        }
    }

    suspend fun createPaymentCheckout(jobId: Int): ApiResult<CheckoutDto> {
        return apiCall("No se pudo abrir Pagadito.") {
            api.createPaymentCheckout(jobId)
        }
    }

    suspend fun confirmCashReceipt(jobId: Int): ApiResult<PaymentDto> {
        return apiCall("No se pudo confirmar el pago en efectivo.") {
            api.confirmCashReceipt(jobId)
        }
    }

    suspend fun refreshPayment(paymentId: Int): ApiResult<PaymentDto> {
        return apiCall("No se pudo actualizar el pago.") {
            api.refreshPayment(paymentId)
        }
    }

    suspend fun openPaymentDispute(
        paymentId: Int,
        reason: String,
        description: String,
        requestedSolution: String
    ): ApiResult<PaymentDisputeDto> {
        return apiCall("No se pudo abrir la disputa.") {
            api.openPaymentDispute(
                paymentId,
                CreatePaymentDisputeRequest(reason, description, requestedSolution)
            )
        }
    }

    suspend fun loadTaskAttachments(taskId: Int): ApiResult<List<AttachmentDto>> {
        return apiCall("No se pudieron cargar los archivos de la tarea.") {
            api.getTaskAttachments(taskId)
        }
    }

    suspend fun loadJobAttachments(jobId: Int): ApiResult<List<AttachmentDto>> {
        return apiCall("No se pudieron cargar los archivos del trabajo.") {
            api.getJobAttachments(jobId)
        }
    }

    suspend fun uploadTaskAttachment(
        taskId: Int,
        attachment: PendingAttachment
    ): ApiResult<AttachmentDto> {
        return uploadAttachment(attachment) { file ->
            api.uploadTaskAttachment(taskId, file)
        }
    }

    suspend fun uploadDeliveryAttachment(
        deliveryId: Int,
        attachment: PendingAttachment
    ): ApiResult<AttachmentDto> {
        return uploadAttachment(attachment) { file ->
            api.uploadDeliveryAttachment(deliveryId, file)
        }
    }

    suspend fun uploadStudentVerificationAttachment(
        attachment: PendingAttachment
    ): ApiResult<AttachmentDto> {
        return uploadAttachment(attachment) { file ->
            api.uploadStudentVerificationAttachment(file)
        }
    }

    suspend fun createTaskReport(
        taskId: Int,
        category: String,
        description: String?
    ): ApiResult<ReportDto> {
        return apiCall("No se pudo enviar el reporte.") {
            api.createTaskReport(
                taskId,
                CreateTaskReportRequest(category, description)
            )
        }
    }

    suspend fun loadAdminDashboard(): ApiResult<AdminDashboardData> {
        return apiCall("No se pudo cargar el panel administrativo.") {
            coroutineScope {
                val summary = async { api.getAdminSummary() }
                val verifications = async { api.getPendingStudentVerifications() }
                val reports = async { api.getAdminReports() }
                val tasks = async { api.getAdminTasks() }
                val paymentDisputes = async { api.getAdminPaymentDisputes() }
                AdminDashboardData(
                    summary = summary.await(),
                    verifications = verifications.await(),
                    reports = reports.await(),
                    tasks = tasks.await(),
                    paymentDisputes = paymentDisputes.await()
                )
            }
        }
    }

    suspend fun approveStudentVerification(
        userId: Int,
        observation: String?
    ): ApiResult<StudentVerificationDto> {
        return apiCall("No se pudo aprobar la verificación.") {
            api.approveStudentVerification(
                userId,
                ReviewStudentVerificationRequest(observation)
            )
        }
    }

    suspend fun rejectStudentVerification(
        userId: Int,
        observation: String?
    ): ApiResult<StudentVerificationDto> {
        return apiCall("No se pudo rechazar la verificación.") {
            api.rejectStudentVerification(
                userId,
                ReviewStudentVerificationRequest(observation)
            )
        }
    }

    suspend fun cancelTaskAsAdmin(taskId: Int): ApiResult<TaskDto> {
        return apiCall("No se pudo retirar la publicación.") {
            api.cancelTaskAsAdmin(taskId)
        }
    }

    suspend fun reviewReport(
        reportId: Int,
        status: String,
        observation: String?,
        removeTask: Boolean
    ): ApiResult<ReportDto> {
        return apiCall("No se pudo revisar el reporte.") {
            api.reviewReport(
                reportId,
                ReviewReportRequest(
                    estadoReporte = status,
                    observacion = observation,
                    retirarPublicacion = removeTask
                )
            )
        }
    }

    suspend fun resolvePaymentDispute(
        disputeId: Int,
        decision: String,
        resolution: String
    ): ApiResult<PaymentDisputeDto> {
        return apiCall("No se pudo resolver la disputa.") {
            api.resolvePaymentDispute(
                disputeId,
                ResolvePaymentDisputeRequest(decision, resolution)
            )
        }
    }

    private suspend fun uploadAttachment(
        attachment: PendingAttachment,
        upload: suspend (MultipartBody.Part) -> AttachmentDto
    ): ApiResult<AttachmentDto> {
        val localFile = File(attachment.localPath)
        if (!localFile.isFile) {
            return ApiResult.Error("El archivo ${attachment.name} ya no está disponible.")
        }
        return apiCall("No se pudo subir ${attachment.name}.") {
            val filePart = MultipartBody.Part.createFormData(
                "file",
                attachment.name,
                localFile.asRequestBody(attachment.mimeType.toMediaType())
            )
            upload(filePart).also { localFile.delete() }
        }
    }

    private companion object {
        const val MY_TASKS_PAGE_SIZE = 100

        // Tope de seguridad: 2000 publicaciones propias.
        const val MY_TASKS_MAX_PAGES = 20
    }
}
