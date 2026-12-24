package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.CreateApplicationRequest
import com.t4kash.app.ui.model.CreateTaskRequest
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.PendingAttachment
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.repository.MarketplaceRepository
import com.t4kash.app.ui.service.ApiErrorKind
import com.t4kash.app.ui.service.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MarketplaceViewModel(
    private val repository: MarketplaceRepository = MarketplaceRepository(),
    scope: CoroutineScope? = null,
    currentUserId: () -> Int? = connectedUserId
) : ViewModel() {
    var uiState by mutableStateOf(MarketplaceUiState())
        private set

    private val refreshPolicy = RefreshPolicy()
    private val sessionScope = SessionScope(scope ?: viewModelScope, currentUserId) {
        refreshPolicy.clear()
        uiState = MarketplaceUiState()
    }
    private var homeJob: Job? = null
    private var myTasksJob: Job? = null
    private var pendingApplicationsJob: Job? = null
    private var jobsJob: Job? = null
    private var activeDeliveriesJob: Job? = null
    private var walletJob: Job? = null
    private var quickTaskSearchJob: Job? = null
    private val applicationActions = ApplicationActions(
        repository = repository,
        scope = sessionScope,
        state = { uiState },
        updateState = ::updateState
    )
    private val deliveryActions = DeliveryActions(
        repository = repository,
        scope = sessionScope,
        state = { uiState },
        updateState = ::updateState
    )
    private val attachmentActions = AttachmentActions(
        repository = repository,
        scope = sessionScope,
        state = { uiState },
        updateState = ::updateState
    )
    private val ratingActions = RatingActions(
        repository = repository,
        scope = sessionScope,
        state = { uiState },
        updateState = ::updateState
    )

    private val jobActions = JobActions(
        repository = repository,
        scope = sessionScope,
        state = { uiState },
        updateState = ::updateState
    )

    /**
     * Borra los datos si la cuenta conectada ya no es la que los cargó. Va antes de decidir
     * si algo está reciente: lo reciente de otra cuenta no cuenta.
     */
    fun syncSession() = sessionScope.sync()

    fun refresh(force: Boolean = false) {
        syncSession()
        if (
            !refreshPolicy.shouldRefresh(
                target = RefreshTarget.HOME,
                force = force,
                isLoading = uiState.isLoading
            )
        ) {
            return
        }
        homeJob?.cancel()
        homeJob = sessionScope.launch {
            val isFirstLoad = uiState.categories.isEmpty()
            updateState {
                it.copy(
                    isLoading = true,
                    isWakingServer = false,
                    errorMessage = null,
                    errorKind = null
                )
            }
            val slowNotice = launch {
                if (isFirstLoad) {
                    delay(SLOW_LOAD_MILLIS)
                    updateState { it.copy(isWakingServer = true) }
                }
            }
            var result = repository.loadHomeData()
            if (isFirstLoad && result is ApiResult.Error && result.kind.isWorthRetrying) {
                result = repository.loadHomeData()
            }
            slowNotice.cancel()
            when (result) {
                is ApiResult.Success -> {
                    refreshPolicy.markSuccessful(RefreshTarget.HOME)
                    updateState {
                        it.copy(
                            isLoading = false,
                            isWakingServer = false,
                            categories = result.data.categories,
                            tasks = result.data.tasks
                        )
                    }
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isLoading = false,
                        isWakingServer = false,
                        errorMessage = result.message,
                        errorKind = result.kind
                    )
                }
            }
        }
    }

    fun loadMyTasks(force: Boolean = false) {
        syncSession()
        if (
            !refreshPolicy.shouldRefresh(
                target = RefreshTarget.MY_TASKS,
                force = force,
                isLoading = uiState.isLoadingMyTasks
            )
        ) {
            return
        }
        myTasksJob?.cancel()
        myTasksJob = sessionScope.launch {
            updateState { it.copy(isLoadingMyTasks = true, myTasksError = null) }
            when (val result = repository.loadMyTasks()) {
                is ApiResult.Success -> {
                    refreshPolicy.markSuccessful(RefreshTarget.MY_TASKS)
                    updateState {
                        it.copy(isLoadingMyTasks = false, myTasks = result.data)
                    }
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isLoadingMyTasks = false,
                        myTasksError = result.message
                    )
                }
            }
        }
    }

    /**
     * `/tasks/mine` no dice cuántas postulaciones esperan respuesta, así que se pregunta tarea
     * por tarea. Solo las más nuevas que todavía pueden tener alguna, para no saturar la red.
     */
    fun loadPendingApplications() {
        syncSession()
        pendingApplicationsJob?.cancel()
        val taskIds = uiState.myTasks
            .filter { task ->
                !task.tipoOportunidad.equals("RAPIDA", ignoreCase = true) &&
                    (task.estadoTarea.equals("PUBLICADA", ignoreCase = true) ||
                        task.estadoTarea.equals("CERRADA", ignoreCase = true))
            }
            .take(MAX_PENDING_APPLICATION_TASKS)
            .map { it.idTarea }
        pendingApplicationsJob = sessionScope.launch {
            val counts = taskIds
                .map { taskId -> async { taskId to repository.loadApplications(taskId) } }
                .awaitAll()
                .mapNotNull { (taskId, result) ->
                    (result as? ApiResult.Success)?.let { loaded ->
                        taskId to loaded.data.count {
                            it.estadoPostulacion.equals("PENDIENTE", ignoreCase = true)
                        }
                    }
                }
                .toMap()
            updateState { it.copy(pendingApplications = counts) }
        }
    }

    /** Pide siempre la versión actual; mientras tanto se puede mostrar la que ya hay. */
    fun loadTask(taskId: Int) {
        if (uiState.loadingTaskId == taskId) return
        sessionScope.launch {
            updateState { it.copy(loadingTaskId = taskId, taskError = null) }
            val result = repository.loadTask(taskId)
            updateState { current ->
                val updated = when (result) {
                    is ApiResult.Success -> current
                        .copy(openedTasks = current.openedTasks + (taskId to result.data))
                        .mapTask(taskId) { result.data }

                    is ApiResult.Error -> if (current.loadingTaskId == taskId) {
                        current.copy(taskError = result.message)
                    } else {
                        current
                    }
                }
                if (updated.loadingTaskId == taskId) {
                    updated.copy(loadingTaskId = null)
                } else {
                    updated
                }
            }
        }
    }

    fun publishTask(request: CreateTaskRequest) {
        sessionScope.launch {
            updateState {
                it.copy(
                    isPublishing = true,
                    publishError = null,
                    publishedTask = null
                )
            }
            when (val result = repository.createTask(request)) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        isPublishing = false,
                        tasks = current.tasks.withFirst(result.data),
                        myTasks = current.myTasks.withFirst(result.data),
                        publishedTask = result.data
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isPublishing = false,
                        publishError = result.message
                    )
                }
            }
        }
    }

    fun clearPublishFeedback() {
        updateState {
            it.copy(
                publishError = null,
                publishedTask = null,
                taskMutationError = null,
                updatedTask = null,
                cancelledTaskId = null
            )
        }
    }

    fun updateTask(taskId: Int, request: CreateTaskRequest) {
        sessionScope.launch {
            updateState {
                it.copy(
                    isUpdatingTask = true,
                    taskMutationError = null,
                    updatedTask = null
                )
            }
            when (val result = repository.updateTask(taskId, request)) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        isUpdatingTask = false,
                        updatedTask = result.data
                    ).mapTask(result.data.idTarea) { result.data }
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isUpdatingTask = false,
                        taskMutationError = result.message
                    )
                }
            }
        }
    }

    fun cancelTask(taskId: Int) {
        sessionScope.launch {
            updateState {
                it.copy(
                    isUpdatingTask = true,
                    taskMutationError = null,
                    cancelledTaskId = null
                )
            }
            when (val result = repository.cancelTask(taskId)) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        isUpdatingTask = false,
                        cancelledTaskId = taskId
                    ).mapTask(taskId) { result.data }
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isUpdatingTask = false,
                        taskMutationError = result.message
                    )
                }
            }
        }
    }

    fun applyToTask(taskId: Int, request: CreateApplicationRequest) {
        applicationActions.applyToTask(taskId, request)
    }

    fun clearApplicationFeedback() {
        applicationActions.clearFeedback()
    }

    fun loadMyApplications(force: Boolean = false) {
        applicationActions.loadMine(force)
    }

    fun withdrawApplication(applicationId: Int) {
        applicationActions.withdraw(applicationId)
    }

    fun clearWithdrawFeedback() {
        applicationActions.clearWithdrawFeedback()
    }

    fun loadApplications(taskId: Int, force: Boolean = false) {
        applicationActions.load(taskId, force)
    }

    fun acceptApplication(application: ApplicationDto, paymentMethod: String) {
        applicationActions.accept(application, paymentMethod)
    }

    fun searchQuickTasks(latitude: Double, longitude: Double, radiusKm: Double) {
        quickTaskSearchJob?.cancel()
        quickTaskSearchJob = sessionScope.launch {
            updateState {
                it.copy(isLoadingQuickTasks = true, quickTasksError = null)
            }
            when (
                val result = repository.loadNearbyQuickTasks(
                    latitude,
                    longitude,
                    radiusKm
                )
            ) {
                is ApiResult.Success -> updateState {
                    it.copy(
                        isLoadingQuickTasks = false,
                        quickTasks = result.data,
                        quickTasksError = null
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isLoadingQuickTasks = false,
                        quickTasksError = result.message
                    )
                }
            }
        }
    }

    fun claimQuickTask(taskId: Int) {
        if (uiState.claimingQuickTaskId != null) return
        sessionScope.launch {
            updateState {
                it.copy(
                    claimingQuickTaskId = taskId,
                    claimedQuickJob = null,
                    quickTasksError = null
                )
            }
            when (val result = repository.claimQuickTask(taskId)) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        claimingQuickTaskId = null,
                        claimedQuickJob = result.data,
                        quickTasks = current.quickTasks.filterNot {
                            it.tarea.idTarea == taskId
                        }
                    ).mapTask(taskId) { it.copy(estadoTarea = "ASIGNADA") }
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        claimingQuickTaskId = null,
                        quickTasksError = result.message
                    )
                }
            }
        }
    }

    fun clearQuickTaskFeedback() {
        updateState {
            it.copy(quickTasksError = null, claimedQuickJob = null)
        }
    }

    fun rejectApplication(application: ApplicationDto) {
        applicationActions.reject(application)
    }

    fun clearApplicationActionMessage() {
        applicationActions.clearActionMessage()
    }

    fun clearAcceptedJob() {
        applicationActions.clearAcceptedJob()
    }

    fun refreshJobs(force: Boolean = false) {
        syncSession()
        if (
            !refreshPolicy.shouldRefresh(
                target = RefreshTarget.JOBS,
                force = force,
                isLoading = uiState.isLoadingJobs
            )
        ) {
            return
        }
        jobsJob?.cancel()
        jobsJob = sessionScope.launch {
            updateState { it.copy(isLoadingJobs = true, jobsError = null) }
            when (val result = repository.loadJobs()) {
                is ApiResult.Success -> {
                    refreshPolicy.markSuccessful(RefreshTarget.JOBS)
                    updateState {
                        it.copy(
                            jobs = result.data,
                            isLoadingJobs = false
                        )
                    }
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isLoadingJobs = false,
                        jobsError = result.message
                    )
                }
            }
        }
    }

    /**
     * La lista de trabajos no dice si hay una entrega esperando revisión, y de eso depende a
     * quién le toca seguir. Si alguna falla, ese trabajo queda sin el dato y no se avisa.
     */
    fun loadActiveDeliveries() {
        syncSession()
        activeDeliveriesJob?.cancel()
        val jobIds = uiState.jobs
            .filter { it.estadoTrabajo.equals("EN_PROCESO", ignoreCase = true) }
            .map { it.idTrabajo }
        activeDeliveriesJob = sessionScope.launch {
            val loaded = jobIds
                .map { jobId -> async { jobId to repository.loadDeliveries(jobId) } }
                .awaitAll()
                .mapNotNull { (jobId, result) ->
                    (result as? ApiResult.Success)?.let { jobId to it.data }
                }
                .toMap()
            updateState { it.copy(activeDeliveries = loaded) }
        }
    }

    fun cancelJob(jobId: Int, reason: String?) {
        jobActions.cancel(jobId, reason) {
            // El pago también se cancela y la billetera lo muestra.
            if (uiState.wallet != null) loadWallet(force = true)
        }
    }

    fun clearJobCancelFeedback() {
        jobActions.clearFeedback()
    }

    fun loadDeliveries(jobId: Int, force: Boolean = false) {
        deliveryActions.load(jobId, force)
    }

    fun submitDelivery(
        jobId: Int,
        description: String,
        attachments: List<PendingAttachment> = emptyList()
    ) {
        deliveryActions.submit(jobId, description, attachments)
    }

    fun approveDelivery(delivery: DeliveryDto) {
        deliveryActions.approve(delivery)
    }

    fun requestDeliveryChanges(delivery: DeliveryDto, observation: String) {
        deliveryActions.requestChanges(delivery, observation)
    }

    fun commentDelivery(delivery: DeliveryDto, comment: String) {
        deliveryActions.comment(delivery, comment)
    }

    fun clearDeliveryFeedback() {
        deliveryActions.clearFeedback()
    }

    fun loadRatings(jobId: Int, force: Boolean = false) {
        ratingActions.load(jobId, force)
    }

    fun submitRating(jobId: Int, puntuacion: Int, comentario: String?) {
        ratingActions.submit(jobId, puntuacion, comentario)
    }

    fun clearRatingFeedback() {
        ratingActions.clearFeedback()
    }

    fun loadWallet(force: Boolean = false) {
        syncSession()
        if (uiState.isLoadingWallet && !force) return
        walletJob?.cancel()
        walletJob = sessionScope.launch {
            updateState {
                it.copy(isLoadingWallet = true, walletError = null)
            }
            when (val result = repository.loadWallet()) {
                is ApiResult.Success -> updateState {
                    it.copy(
                        wallet = result.data,
                        isLoadingWallet = false,
                        walletError = null
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isLoadingWallet = false,
                        walletError = result.message
                    )
                }
            }
        }
    }

    fun openPaymentCheckout(jobId: Int, paymentId: Int) {
        if (uiState.processingPaymentId != null) return
        sessionScope.launch {
            updateState {
                it.copy(
                    processingPaymentId = paymentId,
                    walletError = null,
                    paymentMessage = null
                )
            }
            when (val result = repository.createPaymentCheckout(jobId)) {
                is ApiResult.Success -> updateState {
                    it.copy(
                        processingPaymentId = null,
                        checkoutUrl = result.data.checkoutUrl,
                        checkoutPaymentId = paymentId,
                        paymentMessage = "Abrimos Pagadito para que completés el pago."
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        processingPaymentId = null,
                        walletError = result.message
                    )
                }
            }
        }
    }

    fun refreshPayment(paymentId: Int) {
        refreshPayment(paymentId, silent = false)
    }

    /**
     * La persona volvió a ver el trabajo, quizá después de pagar en Pagadito. El backend
     * es quien consulta el resultado, así que hay que pedírselo.
     */
    fun refreshPaymentOnReturn(jobId: Int) {
        val payment = uiState.jobs.firstOrNull { it.idTrabajo == jobId }?.pago ?: return
        if (payment.awaitsPagadito) refreshPayment(payment.idPago, silent = true)
    }

    /** Lo mismo desde la billetera, donde el pago abierto no depende de un trabajo en pantalla. */
    fun refreshCheckoutPaymentOnReturn() {
        uiState.checkoutPaymentId?.let { refreshPayment(it, silent = true) }
    }

    /** [silent]: nadie tocó un botón, así que solo se avisa si el estado cambió. */
    private fun refreshPayment(paymentId: Int, silent: Boolean) {
        if (uiState.processingPaymentId != null) return
        sessionScope.launch {
            updateState {
                it.copy(
                    processingPaymentId = paymentId,
                    walletError = null,
                    paymentMessage = null
                )
            }
            when (val result = repository.refreshPayment(paymentId)) {
                is ApiResult.Success -> {
                    val changed = uiState.paymentStatus(paymentId) != result.data.estadoPago
                    updateState {
                        it.withPayment(result.data).copy(
                            processingPaymentId = null,
                            checkoutPaymentId = null,
                            paymentMessage = if (changed || !silent) {
                                "Estado del pago actualizado."
                            } else {
                                null
                            }
                        )
                    }
                    if (changed || !silent) {
                        loadWallet(force = true)
                        refreshJobs(force = true)
                    }
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        processingPaymentId = null,
                        walletError = if (silent) null else result.message
                    )
                }
            }
        }
    }

    fun openPaymentDispute(
        paymentId: Int,
        reason: String,
        description: String,
        requestedSolution: String
    ) {
        if (uiState.openingDisputePaymentId != null) return
        sessionScope.launch {
            updateState {
                it.copy(
                    openingDisputePaymentId = paymentId,
                    walletError = null,
                    paymentMessage = null
                )
            }
            when (
                val result = repository.openPaymentDispute(
                    paymentId,
                    reason,
                    description,
                    requestedSolution
                )
            ) {
                is ApiResult.Success -> {
                    updateState { current ->
                        val disputed = current.jobs
                            .firstNotNullOfOrNull { job ->
                                job.pago?.takeIf { it.idPago == paymentId }
                            }
                            ?.copy(estadoPago = "EN_DISPUTA")
                        (disputed?.let(current::withPayment) ?: current).copy(
                            openingDisputePaymentId = null,
                            paymentMessage = "Disputa abierta. El dinero quedó congelado."
                        )
                    }
                    loadWallet(force = true)
                    refreshJobs(force = true)
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        openingDisputePaymentId = null,
                        walletError = result.message
                    )
                }
            }
        }
    }

    fun confirmCashReceipt(jobId: Int, paymentId: Int) {
        if (uiState.processingPaymentId != null) return
        sessionScope.launch {
            updateState {
                it.copy(
                    processingPaymentId = paymentId,
                    walletError = null,
                    paymentMessage = null
                )
            }
            when (val result = repository.confirmCashReceipt(jobId)) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        processingPaymentId = null,
                        jobs = current.jobs.map { job ->
                            if (job.idTrabajo == jobId) {
                                job.copy(
                                    estadoTrabajo = "FINALIZADO",
                                    pago = result.data
                                )
                            } else {
                                job
                            }
                        },
                        paymentMessage = "Pago en efectivo confirmado. Trabajo finalizado."
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        processingPaymentId = null,
                        walletError = result.message
                    )
                }
            }
        }
    }

    fun clearCheckoutUrl() {
        updateState { it.copy(checkoutUrl = null) }
    }

    fun clearPaymentFeedback() {
        updateState { it.copy(paymentMessage = null, walletError = null) }
    }

    fun loadTaskAttachments(taskId: Int, force: Boolean = false) {
        attachmentActions.loadForTask(taskId, force)
    }

    fun loadJobAttachments(jobId: Int, force: Boolean = false) {
        attachmentActions.loadForJob(jobId, force)
    }

    fun uploadTaskAttachments(
        taskId: Int,
        attachments: List<PendingAttachment>
    ) {
        attachmentActions.uploadForTask(taskId, attachments)
    }

    fun clearAttachmentFeedback() {
        attachmentActions.clearFeedback()
    }

    fun uploadStudentVerificationProof(attachment: PendingAttachment) {
        sessionScope.launch {
            updateState {
                it.copy(
                    isUploadingStudentProof = true,
                    studentProofMessage = null,
                    studentProofError = null
                )
            }
            when (val result = repository.uploadStudentVerificationAttachment(attachment)) {
                is ApiResult.Success -> updateState {
                    it.copy(
                        isUploadingStudentProof = false,
                        studentProofMessage =
                            "Documento enviado. Tu perfil quedó pendiente de revisión."
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isUploadingStudentProof = false,
                        studentProofError = result.message
                    )
                }
            }
        }
    }

    fun reportTask(
        taskId: Int,
        category: String,
        description: String?
    ) {
        sessionScope.launch {
            updateState {
                it.copy(
                    isReportingTask = true,
                    reportedTaskId = null,
                    taskReportMessage = null,
                    taskReportError = null
                )
            }
            when (
                val result = repository.createTaskReport(
                    taskId,
                    category,
                    description
                )
            ) {
                is ApiResult.Success -> updateState {
                    it.copy(
                        isReportingTask = false,
                        reportedTaskId = taskId,
                        taskReportMessage =
                            "Reporte enviado. El equipo de moderación lo revisará."
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isReportingTask = false,
                        taskReportError = result.message
                    )
                }
            }
        }
    }

    fun clearTaskReportFeedback() {
        updateState {
            it.copy(
                reportedTaskId = null,
                taskReportMessage = null,
                taskReportError = null
            )
        }
    }

    fun loadAdminDashboard(force: Boolean = false) {
        if (uiState.isLoadingAdmin || (!force && uiState.adminSummary != null)) {
            return
        }
        sessionScope.launch {
            updateState {
                it.copy(
                    isLoadingAdmin = true,
                    adminError = null,
                    adminMessage = null
                )
            }
            when (val result = repository.loadAdminDashboard()) {
                is ApiResult.Success -> updateState {
                    it.copy(
                        isLoadingAdmin = false,
                        adminSummary = result.data.summary,
                        adminTasks = result.data.tasks,
                        adminReports = result.data.reports,
                        adminPaymentDisputes = result.data.paymentDisputes,
                        pendingStudentVerifications = result.data.verifications
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        isLoadingAdmin = false,
                        adminError = result.message
                    )
                }
            }
        }
    }

    fun approveStudentVerification(userId: Int) {
        reviewStudentVerification(userId, approved = true, observation = null)
    }

    fun rejectStudentVerification(userId: Int, observation: String?) {
        reviewStudentVerification(userId, approved = false, observation = observation)
    }

    fun cancelTaskAsAdmin(taskId: Int) {
        sessionScope.launch {
            updateState {
                it.copy(
                    adminActionKey = "task:$taskId",
                    adminError = null,
                    adminMessage = null
                )
            }
            when (val result = repository.cancelTaskAsAdmin(taskId)) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        adminActionKey = null,
                        adminTasks = current.adminTasks.map {
                            if (it.idTarea == taskId) result.data else it
                        },
                        adminSummary = current.adminSummary?.copy(
                            publicacionesActivas =
                                (current.adminSummary.publicacionesActivas - 1).coerceAtLeast(0)
                        ),
                        adminMessage = "Publicación retirada de T4KASH."
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        adminActionKey = null,
                        adminError = result.message
                    )
                }
            }
        }
    }

    fun reviewReport(
        reportId: Int,
        status: String,
        observation: String?,
        removeTask: Boolean
    ) {
        sessionScope.launch {
            updateState {
                it.copy(
                    adminActionKey = "report:$reportId",
                    adminError = null,
                    adminMessage = null
                )
            }
            when (
                val result = repository.reviewReport(
                    reportId,
                    status,
                    observation,
                    removeTask
                )
            ) {
                is ApiResult.Success -> updateState { current ->
                    val affectedTaskId = result.data.idTarea
                    val removedActiveTask = removeTask &&
                        current.adminTasks.any {
                            it.idTarea == affectedTaskId &&
                                it.estadoTarea.equals("PUBLICADA", true)
                        }
                    current.copy(
                        adminActionKey = null,
                        adminReports = current.adminReports.map {
                            if (it.idReporte == reportId) result.data else it
                        },
                        adminTasks = if (removeTask && affectedTaskId != null) {
                            current.adminTasks.map {
                                if (it.idTarea == affectedTaskId) {
                                    it.copy(estadoTarea = "CANCELADA")
                                } else {
                                    it
                                }
                            }
                        } else {
                            current.adminTasks
                        },
                        adminSummary = current.adminSummary?.copy(
                            reportesPendientes =
                                (current.adminSummary.reportesPendientes - 1)
                                    .coerceAtLeast(0),
                            publicacionesActivas =
                                if (removedActiveTask) {
                                    (current.adminSummary.publicacionesActivas - 1)
                                        .coerceAtLeast(0)
                                } else {
                                    current.adminSummary.publicacionesActivas
                                }
                        ),
                        adminMessage = if (removeTask) {
                            "Reporte resuelto y publicación retirada."
                        } else if (status.equals("RESUELTO", true)) {
                            "Reporte marcado como resuelto."
                        } else {
                            "Reporte descartado."
                        }
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        adminActionKey = null,
                        adminError = result.message
                    )
                }
            }
        }
    }

    fun resolvePaymentDispute(
        disputeId: Int,
        decision: String,
        resolution: String
    ) {
        sessionScope.launch {
            updateState {
                it.copy(
                    adminActionKey = "dispute:$disputeId",
                    adminError = null,
                    adminMessage = null
                )
            }
            when (
                val result = repository.resolvePaymentDispute(
                    disputeId,
                    decision,
                    resolution
                )
            ) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        adminActionKey = null,
                        adminPaymentDisputes = current.adminPaymentDisputes.filterNot {
                            it.idDisputa == disputeId
                        },
                        adminMessage = if (decision == "LIBERAR_ESTUDIANTE") {
                            "Disputa resuelta y desembolso de prueba confirmado."
                        } else {
                            "Disputa resuelta y reembolso de prueba confirmado."
                        }
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        adminActionKey = null,
                        adminError = result.message
                    )
                }
            }
        }
    }

    fun clearAdminFeedback() {
        updateState { it.copy(adminMessage = null, adminError = null) }
    }

    private fun reviewStudentVerification(
        userId: Int,
        approved: Boolean,
        observation: String?
    ) {
        sessionScope.launch {
            updateState {
                it.copy(
                    adminActionKey = "verification:$userId",
                    adminError = null,
                    adminMessage = null
                )
            }
            val result = if (approved) {
                repository.approveStudentVerification(userId, observation)
            } else {
                repository.rejectStudentVerification(userId, observation)
            }
            when (result) {
                is ApiResult.Success -> updateState { current ->
                    current.copy(
                        adminActionKey = null,
                        pendingStudentVerifications =
                            current.pendingStudentVerifications.filterNot {
                                it.idUsuario == userId
                            },
                        adminSummary = current.adminSummary?.copy(
                            verificacionesPendientes =
                                (current.adminSummary.verificacionesPendientes - 1)
                                    .coerceAtLeast(0)
                        ),
                        adminMessage = if (approved) {
                            "Perfil estudiantil aprobado."
                        } else {
                            "Solicitud estudiantil rechazada."
                        }
                    )
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        adminActionKey = null,
                        adminError = result.message
                    )
                }
            }
        }
    }

    private fun updateState(
        transform: (MarketplaceUiState) -> MarketplaceUiState
    ) {
        uiState = transform(uiState)
    }

    private companion object {
        const val SLOW_LOAD_MILLIS = 4_000L
        const val MAX_PENDING_APPLICATION_TASKS = 20
    }
}

private val ApiErrorKind.isWorthRetrying: Boolean
    get() = this == ApiErrorKind.TIMEOUT || this == ApiErrorKind.SERVER_WAKING

private fun List<TaskDto>.withFirst(task: TaskDto): List<TaskDto> =
    listOf(task) + filterNot { it.idTarea == task.idTarea }

private fun MarketplaceUiState.paymentStatus(paymentId: Int): String? =
    jobs.firstNotNullOfOrNull { job -> job.pago?.takeIf { it.idPago == paymentId } }
        ?.estadoPago
        ?: wallet?.pagos?.firstOrNull { it.idPago == paymentId }?.estadoPago

private fun MarketplaceUiState.withPayment(payment: PaymentDto): MarketplaceUiState = copy(
    jobs = jobs.map {
        if (it.pago?.idPago == payment.idPago) it.copy(pago = payment) else it
    },
    wallet = wallet?.copy(
        pagos = wallet.pagos.map { if (it.idPago == payment.idPago) payment else it }
    )
)
