package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.T4ErrorState
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.PendingAttachment
import com.t4kash.app.ui.session.UserSession
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.viewmodel.MarketplaceUiState
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel
import kotlinx.coroutines.launch

@Composable
fun JobDetailScreen(
    jobId: Int,
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit
) {
    val state = viewModel.uiState
    val job = state.jobs.firstOrNull { it.idTrabajo == jobId }
    val snackbarHostState = remember { SnackbarHostState() }
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(jobId) {
        viewModel.clearDeliveryFeedback()
        viewModel.clearRatingFeedback()
        viewModel.clearPaymentFeedback()
        viewModel.clearJobCancelFeedback()
        viewModel.refreshJobs(force = job == null)
        viewModel.loadDeliveries(jobId, force = true)
        viewModel.loadJobAttachments(jobId)
        viewModel.loadRatings(jobId)
    }
    // La billetera trae el detalle de disputas y reembolsos, que el trabajo no incluye.
    val needsWallet = job?.mayHaveClaims == true
    LaunchedEffect(jobId, needsWallet) {
        if (needsWallet) viewModel.loadWallet()
    }
    LaunchedEffect(state.checkoutUrl) {
        state.checkoutUrl?.let { url ->
            runCatching { uriHandler.openUri(url) }
            viewModel.clearCheckoutUrl()
        }
    }
    SnackbarMessage(state.paymentMessage, snackbarHostState, viewModel::clearPaymentFeedback)
    SnackbarMessage(
        state.deliveryActionMessage,
        snackbarHostState,
        viewModel::clearDeliveryFeedback
    )
    SnackbarMessage(state.ratingActionMessage, snackbarHostState, viewModel::clearRatingFeedback)
    SnackbarMessage(state.jobCancelMessage, snackbarHostState, viewModel::clearJobCancelFeedback)

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Detalle del trabajo",
                subtitle = job?.let { "Acuerdo #${it.idTrabajo}" },
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.refreshJobs(force = true)
                            viewModel.loadDeliveries(jobId, force = true)
                            viewModel.loadJobAttachments(jobId, force = true)
                            viewModel.loadRatings(jobId, force = true)
                            viewModel.refreshPaymentOnReturn(jobId)
                            if (needsWallet) viewModel.loadWallet(force = true)
                        },
                        enabled = !state.isLoadingJobs && !state.isLoadingDeliveries
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualizar trabajo"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding()
        when {
            job != null -> JobDetailContent(
                job = job,
                state = state,
                viewModel = viewModel,
                onOpenProfile = onOpenProfile,
                modifier = contentModifier
            )

            state.isLoadingJobs -> T4LoadingState(
                modifier = contentModifier,
                message = "Cargando el trabajo…"
            )

            else -> Box(
                modifier = contentModifier.padding(T4Spacing.md),
                contentAlignment = Alignment.Center
            ) {
                ConnectionErrorState(
                    message = state.jobsError ?: "No encontramos este trabajo.",
                    onRetry = { viewModel.refreshJobs(force = true) }
                )
            }
        }
    }
}

private sealed interface JobDialog {
    data class Approve(val delivery: DeliveryDto) : JobDialog
    data class RequestChanges(val delivery: DeliveryDto) : JobDialog
    data class Comment(val delivery: DeliveryDto) : JobDialog
    data object ConfirmCash : JobDialog
    data object Dispute : JobDialog
    data object Cancel : JobDialog
    data object Rate : JobDialog
}

@Composable
private fun JobDetailContent(
    job: JobDto,
    state: MarketplaceUiState,
    viewModel: MarketplaceViewModel,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val jobId = job.idTrabajo
    val payment = job.pago
    val currentUserId = UserSession.currentUserId
    val role = job.roleOf(currentUserId)
    val deliveries = state.deliveries.takeIf { state.loadedDeliveriesJobId == jobId }
    val ratings = state.ratings.takeIf { state.loadedRatingsJobId == jobId }
    val step = jobStep(
        job = job,
        role = role,
        deliveries = deliveries,
        hasRated = ratings?.any { it.idCalificador == currentUserId },
        now = nicaraguaNow()
    )
    val permissions = jobPermissions(job, role, deliveries)
    val isFinished = job.estadoTrabajo.equals("FINALIZADO", ignoreCase = true)

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var dialog by remember(jobId) { mutableStateOf<JobDialog?>(null) }
    var showDeliveryForm by rememberSaveable(jobId) { mutableStateOf(false) }
    var description by rememberSaveable(jobId) { mutableStateOf("") }
    var attachments by remember(jobId) { mutableStateOf<List<PendingAttachment>>(emptyList()) }

    val isFormVisible = showDeliveryForm && (permissions.canDeliver || state.isSendingDelivery)
    // Lo que hay que revisar va justo debajo del estado; el resto, en el historial.
    val deliveryToReview = deliveries.orEmpty()
        .firstOrNull { it.isPendingReview }
        .takeIf { permissions.canReview }

    LaunchedEffect(deliveries, permissions.canDeliver, state.isSendingDelivery) {
        if (deliveries != null && !permissions.canDeliver && !state.isSendingDelivery) {
            showDeliveryForm = false
            description = ""
            attachments = emptyList()
        }
    }

    // Después de aprobar, entregar o pagar, lo que importa es el estado nuevo.
    var shownStep by rememberSaveable(jobId) { mutableStateOf(step.title) }
    LaunchedEffect(step.title) {
        if (shownStep != step.title) {
            shownStep = step.title
            listState.animateScrollToItem(0)
        }
    }

    fun openDeliveryForm() {
        showDeliveryForm = true
        scope.launch { listState.animateScrollToItem(SECOND_ITEM) }
    }

    fun runAction(action: JobAction) {
        when (action) {
            JobAction.PAY -> payment?.let { viewModel.openPaymentCheckout(jobId, it.idPago) }
            JobAction.CHECK_PAYMENT -> payment?.let {
                // Sin un pago abierto no hay nada que consultarle a Pagadito.
                if (it.mayBePaidInPagadito) {
                    viewModel.refreshPayment(it.idPago)
                } else {
                    viewModel.refreshJobs(force = true)
                }
            }

            JobAction.DELIVER -> openDeliveryForm()
            JobAction.REVIEW_DELIVERY ->
                scope.launch { listState.animateScrollToItem(SECOND_ITEM) }

            JobAction.CONFIRM_CASH -> dialog = JobDialog.ConfirmCash
            JobAction.RATE -> dialog = JobDialog.Rate
        }
    }

    val deliveryCard: @Composable (DeliveryDto, String) -> Unit = { delivery, title ->
        DeliveryCard(
            delivery = delivery,
            title = title,
            currentUserId = currentUserId,
            canReview = permissions.canReview && delivery.isPendingReview,
            canComment = permissions.canComment,
            isApproving = state.approvingDeliveryId == delivery.idEntrega,
            isReviewing = state.reviewingDeliveryId == delivery.idEntrega,
            isCommenting = state.commentingDeliveryId == delivery.idEntrega,
            attachments = state.jobAttachments.filter { it.idEntrega == delivery.idEntrega },
            onApprove = { dialog = JobDialog.Approve(delivery) },
            onRequestChanges = { dialog = JobDialog.RequestChanges(delivery) },
            onComment = { dialog = JobDialog.Comment(delivery) }
        )
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(
            start = T4Spacing.md,
            end = T4Spacing.md,
            bottom = T4Spacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
    ) {
        item(key = "estado") {
            JobStatusCard(
                job = job,
                role = role,
                step = step,
                isLoadingStep = deliveries == null && state.isLoadingDeliveries,
                showAction = !isFormVisible,
                isProcessing = state.processingPaymentId != null &&
                    state.processingPaymentId == payment?.idPago ||
                    step.action == JobAction.CHECK_PAYMENT && state.isLoadingJobs,
                error = state.walletError.takeIf { dialog != JobDialog.Dispute },
                onAction = ::runAction
            )
        }
        if (isFormVisible) {
            item(key = "formulario") {
                DeliveryForm(
                    description = description,
                    onDescriptionChange = { description = it },
                    attachments = attachments,
                    onAttachmentsChange = { attachments = it },
                    isSending = state.isSendingDelivery,
                    serverError = state.deliveriesError,
                    onSubmit = { viewModel.submitDelivery(jobId, description, attachments) },
                    onCancel = { showDeliveryForm = false }
                )
            }
        } else if (deliveryToReview != null) {
            item(key = "entrega-${deliveryToReview.idEntrega}") {
                deliveryCard(deliveryToReview, "Entrega por revisar")
            }
        }
        if (!isFormVisible) {
            state.deliveriesError?.let { error ->
                item(key = "error-entregas") {
                    if (deliveries == null) {
                        T4ErrorState(
                            message = error,
                            title = "No pudimos cargar las entregas",
                            onRetry = { viewModel.loadDeliveries(jobId, force = true) }
                        )
                    } else {
                        ActionError(error)
                    }
                }
            }
        }
        if (payment != null) {
            if (role != null) {
                item(key = "pago") {
                    JobPaymentCard(
                        payment = payment,
                        role = role,
                        publishedBudget = state.taskById(job.idTarea)?.presupuesto
                    )
                }
            }
            state.wallet?.disputas.orEmpty()
                .filter { it.idPago == payment.idPago }
                .forEach { item(key = "disputa-${it.idDisputa}") { DisputeCard(it) } }
            state.wallet?.reembolsos.orEmpty()
                .filter { it.idPago == payment.idPago }
                .forEach { item(key = "reembolso-${it.idReembolso}") { RefundCard(it) } }
        }
        if (isFinished && role != null) {
            item(key = "calificaciones") {
                RatingSection(
                    myRating = ratings?.firstOrNull { it.idCalificador == currentUserId },
                    otherRating = ratings?.firstOrNull { it.idCalificador != currentUserId },
                    isLoading = ratings == null && state.isLoadingRatings,
                    loadError = state.ratingsError.takeIf { ratings == null },
                    onRetry = { viewModel.loadRatings(jobId, force = true) }
                )
            }
        }

        // El backend las manda de la más nueva a la más vieja.
        val history = deliveries.orEmpty()
            .mapIndexed { index, delivery -> delivery to deliveries.orEmpty().size - index }
            .filter { (delivery, _) -> delivery != deliveryToReview }
        if (history.isNotEmpty()) {
            item(key = "historial") { SectionTitle("Entregas") }
            items(
                items = history,
                key = { (delivery, _) -> "historial-${delivery.idEntrega}" }
            ) { (delivery, number) -> deliveryCard(delivery, "Entrega $number") }
        }
        state.jobAttachmentsError?.let { error ->
            item(key = "error-archivos") { ActionError(error) }
        }

        item(key = "datos") { JobInfoCard(job, role, onOpenProfile) }

        // En una disputa entregar no es lo que sigue, pero todavía se puede.
        val canStillDeliver = permissions.canDeliver && !isFormVisible &&
            step.action != JobAction.DELIVER
        if (permissions.canCancel || permissions.canDispute || canStillDeliver) {
            item(key = "opciones") {
                SectionCard(title = "Otras opciones") {
                    if (canStillDeliver) {
                        T4SecondaryButton(
                            text = "Enviar entrega",
                            onClick = ::openDeliveryForm,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (permissions.canDispute) {
                        SupportingText(
                            "Si no se ponen de acuerdo, el equipo de T4KASH puede congelar " +
                                "el pago y decidir."
                        )
                        T4SecondaryButton(
                            text = "Abrir una disputa",
                            onClick = {
                                viewModel.clearPaymentFeedback()
                                dialog = JobDialog.Dispute
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (permissions.canCancel) {
                        TextButton(
                            onClick = {
                                viewModel.clearJobCancelFeedback()
                                dialog = JobDialog.Cancel
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = T4Size.touchTarget),
                            colors = ButtonDefaults.textButtonColors(contentColor = T4Danger)
                        ) {
                            Text("Cancelar trabajo")
                        }
                    }
                }
            }
        }
    }

    JobDialogs(
        dialog = dialog,
        job = job,
        role = role,
        state = state,
        viewModel = viewModel,
        onDismiss = { dialog = null }
    )
}

@Composable
private fun JobDialogs(
    dialog: JobDialog?,
    job: JobDto,
    role: JobRole?,
    state: MarketplaceUiState,
    viewModel: MarketplaceViewModel,
    onDismiss: () -> Unit
) {
    val payment = job.pago
    LaunchedEffect(state.ratingActionMessage, state.jobCancelMessage, payment?.estadoPago) {
        val isDone = when (dialog) {
            JobDialog.Rate -> state.ratingActionMessage != null
            JobDialog.Cancel -> state.jobCancelMessage != null
            JobDialog.Dispute -> payment.hasStatus("EN_DISPUTA")
            else -> false
        }
        if (isDone) onDismiss()
    }
    if (role == null) return
    when (dialog) {
        null -> Unit
        is JobDialog.Approve -> ApproveDeliveryDialog(
            job = job,
            onConfirm = {
                onDismiss()
                viewModel.approveDelivery(dialog.delivery)
            },
            onDismiss = onDismiss
        )

        is JobDialog.RequestChanges -> RequestChangesDialog(
            onConfirm = {
                onDismiss()
                viewModel.requestDeliveryChanges(dialog.delivery, it)
            },
            onDismiss = onDismiss
        )

        is JobDialog.Comment -> CommentDeliveryDialog(
            onConfirm = {
                onDismiss()
                viewModel.commentDelivery(dialog.delivery, it)
            },
            onDismiss = onDismiss
        )

        JobDialog.ConfirmCash -> payment?.let {
            ConfirmCashDialog(
                payment = it,
                onConfirm = {
                    onDismiss()
                    viewModel.confirmCashReceipt(job.idTrabajo, it.idPago)
                },
                onDismiss = onDismiss
            )
        }

        JobDialog.Dispute -> payment?.let {
            OpenDisputeDialog(
                payment = it,
                role = role,
                isOpening = state.openingDisputePaymentId == it.idPago,
                error = state.walletError,
                onConfirm = { reason, description, solution ->
                    viewModel.openPaymentDispute(it.idPago, reason, description, solution)
                },
                onDismiss = onDismiss
            )
        }

        JobDialog.Cancel -> CancelJobDialog(
            job = job,
            role = role,
            isCancelling = state.cancellingJobId == job.idTrabajo,
            error = state.jobCancelError,
            onConfirm = { viewModel.cancelJob(job.idTrabajo, it) },
            onDismiss = onDismiss
        )

        JobDialog.Rate -> RatingDialog(
            ratedPerson = job.otherPersonName(role),
            isSubmitting = state.isSubmittingRating,
            error = state.ratingsError,
            onDismiss = onDismiss,
            onSubmit = { score, comment ->
                viewModel.submitRating(job.idTrabajo, score, comment)
            }
        )
    }
}

@Composable
private fun JobInfoCard(job: JobDto, role: JobRole?, onOpenProfile: (String) -> Unit) {
    SectionCard(title = "Datos del trabajo") {
        if (role != JobRole.CLIENT) {
            job.cliente?.let { PersonRow(it, "Cliente", onOpenProfile) }
        }
        if (role != JobRole.STUDENT) {
            job.estudiante?.let { PersonRow(it, "Estudiante", onOpenProfile) }
        }
        T4InfoRow(
            label = "Se acordó",
            value = formatApiDateTime(job.fechaInicio),
            icon = Icons.Filled.Schedule
        )
        T4InfoRow(
            label = "Entrega esperada",
            value = formatApiDateTime(job.fechaEntregaEsperada, emptyValue = "Sin plazo"),
            icon = Icons.Filled.CalendarMonth
        )
    }
}

private val JobDto.mayHaveClaims: Boolean
    get() = pago.hasStatus("EN_DISPUTA") || pago.hasStatus("REEMBOLSADO") ||
        estadoTrabajo.startsWith("CANCELADO", ignoreCase = true)

/** El estado ocupa el primer lugar; lo que abre su botón va siempre en el segundo. */
private const val SECOND_ITEM = 1
