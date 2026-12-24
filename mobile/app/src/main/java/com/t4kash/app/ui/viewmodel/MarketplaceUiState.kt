package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.AdminSummaryDto
import com.t4kash.app.ui.model.AttachmentDto
import com.t4kash.app.ui.model.CategoryDto
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.RatingDto
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.model.StudentVerificationDto
import com.t4kash.app.ui.model.ReportDto
import com.t4kash.app.ui.model.QuickTaskDto
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.PaymentDisputeDto
import com.t4kash.app.ui.service.ApiErrorKind

data class MarketplaceUiState(
    val isLoading: Boolean = false,
    val categories: List<CategoryDto> = emptyList(),
    val tasks: List<TaskDto> = emptyList(),
    val errorMessage: String? = null,
    val errorKind: ApiErrorKind? = null,
    /** La primera carga está tardando: probablemente el servidor estaba apagado. */
    val isWakingServer: Boolean = false,
    /** Todas las publicaciones de la cuenta, en cualquier estado y con ubicación exacta. */
    val myTasks: List<TaskDto> = emptyList(),
    val isLoadingMyTasks: Boolean = false,
    val myTasksError: String? = null,
    /** Postulaciones sin decidir de mis publicaciones, por tarea. Falta la que no se pudo cargar. */
    val pendingApplications: Map<Int, Int> = emptyMap(),
    /** Tareas pedidas por id: [tasks] solo trae las últimas publicadas. */
    val openedTasks: Map<Int, TaskDto> = emptyMap(),
    val loadingTaskId: Int? = null,
    val taskError: String? = null,
    val isPublishing: Boolean = false,
    val publishError: String? = null,
    val publishedTask: TaskDto? = null,
    val isApplying: Boolean = false,
    val applicationError: String? = null,
    val sentApplication: ApplicationDto? = null,
    val myApplications: List<ApplicationDto> = emptyList(),
    val isLoadingMyApplications: Boolean = false,
    val myApplicationsError: String? = null,
    val withdrawingApplicationId: Int? = null,
    val withdrawError: String? = null,
    val withdrawMessage: String? = null,
    val managedTaskId: Int? = null,
    val loadedApplicationsTaskId: Int? = null,
    val applications: List<ApplicationDto> = emptyList(),
    val isLoadingApplications: Boolean = false,
    val applicationsError: String? = null,
    val updatingApplicationId: Int? = null,
    val applicationActionMessage: String? = null,
    /** Trabajo recién creado al aceptar una postulación; la pantalla lo abre y lo limpia. */
    val acceptedJobId: Int? = null,
    val jobs: List<JobDto> = emptyList(),
    val isLoadingJobs: Boolean = false,
    val jobsError: String? = null,
    /** Entregas de los trabajos en proceso, por trabajo. Falta el que no se pudo cargar. */
    val activeDeliveries: Map<Int, List<DeliveryDto>> = emptyMap(),
    val cancellingJobId: Int? = null,
    val jobCancelError: String? = null,
    val jobCancelMessage: String? = null,
    val managedJobId: Int? = null,
    val loadedDeliveriesJobId: Int? = null,
    val deliveries: List<DeliveryDto> = emptyList(),
    val isLoadingDeliveries: Boolean = false,
    val deliveriesError: String? = null,
    val isSendingDelivery: Boolean = false,
    val approvingDeliveryId: Int? = null,
    val reviewingDeliveryId: Int? = null,
    val commentingDeliveryId: Int? = null,
    val deliveryActionMessage: String? = null,
    val loadedRatingsJobId: Int? = null,
    val ratings: List<RatingDto> = emptyList(),
    val isLoadingRatings: Boolean = false,
    val ratingsError: String? = null,
    val isSubmittingRating: Boolean = false,
    val ratingActionMessage: String? = null,
    val loadedTaskAttachmentsTaskId: Int? = null,
    val loadingTaskAttachmentsTaskId: Int? = null,
    val taskAttachments: List<AttachmentDto> = emptyList(),
    val loadedJobAttachmentsJobId: Int? = null,
    val loadingJobAttachmentsJobId: Int? = null,
    val jobAttachments: List<AttachmentDto> = emptyList(),
    val isLoadingTaskAttachments: Boolean = false,
    val isLoadingJobAttachments: Boolean = false,
    val isUploadingAttachments: Boolean = false,
    val taskAttachmentsError: String? = null,
    val jobAttachmentsError: String? = null,
    val attachmentsError: String? = null,
    val attachmentsUploadedTaskId: Int? = null,
    val isUpdatingTask: Boolean = false,
    val updatedTask: TaskDto? = null,
    val taskMutationError: String? = null,
    val cancelledTaskId: Int? = null,
    val isUploadingStudentProof: Boolean = false,
    val studentProofMessage: String? = null,
    val studentProofError: String? = null,
    val isReportingTask: Boolean = false,
    val reportedTaskId: Int? = null,
    val taskReportMessage: String? = null,
    val taskReportError: String? = null,
    val adminSummary: AdminSummaryDto? = null,
    val adminTasks: List<TaskDto> = emptyList(),
    val adminReports: List<ReportDto> = emptyList(),
    val adminPaymentDisputes: List<PaymentDisputeDto> = emptyList(),
    val pendingStudentVerifications: List<StudentVerificationDto> = emptyList(),
    val isLoadingAdmin: Boolean = false,
    val adminActionKey: String? = null,
    val adminMessage: String? = null,
    val adminError: String? = null,
    val wallet: WalletDto? = null,
    val isLoadingWallet: Boolean = false,
    val walletError: String? = null,
    val processingPaymentId: Int? = null,
    val checkoutUrl: String? = null,
    /** Pago que se abrió en Pagadito y del que falta saber el resultado. */
    val checkoutPaymentId: Int? = null,
    val paymentMessage: String? = null,
    val openingDisputePaymentId: Int? = null,
    val quickTasks: List<QuickTaskDto> = emptyList(),
    val isLoadingQuickTasks: Boolean = false,
    val quickTasksError: String? = null,
    val claimingQuickTaskId: Int? = null,
    val claimedQuickJob: JobDto? = null
) {
    /** Busca primero donde la tarea viene completa; la lista pública puede ocultar la ubicación. */
    fun taskById(taskId: Int?): TaskDto? =
        myTasks.firstOrNull { it.idTarea == taskId }
            ?: openedTasks[taskId]
            ?: tasks.firstOrNull { it.idTarea == taskId }

    /** Cambia la tarea en todos los lugares donde está cargada. */
    internal fun mapTask(taskId: Int, transform: (TaskDto) -> TaskDto): MarketplaceUiState {
        fun List<TaskDto>.changed() = map { if (it.idTarea == taskId) transform(it) else it }
        return copy(
            tasks = tasks.changed(),
            myTasks = myTasks.changed(),
            openedTasks = openedTasks.mapValues { (id, task) ->
                if (id == taskId) transform(task) else task
            }
        )
    }
}
