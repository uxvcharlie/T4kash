package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.CreateApplicationRequest
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.session.UserSession
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.viewmodel.MarketplaceUiState
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel

/** [isIdentityVerified] va en `null` mientras no se sepa. */
@Composable
fun OpportunityDetailScreen(
    taskId: Int,
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onApply: () -> Unit,
    onOpenMap: () -> Unit,
    onManageApplications: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenJob: (Int) -> Unit,
    onQuickClaimed: (Int) -> Unit,
    onVerifyIdentity: () -> Unit,
    isIdentityVerified: Boolean? = null
) {
    val state = viewModel.uiState
    val task = state.taskById(taskId)
    val user = UserSession.current?.user
    val isStudent = user?.roles?.contains("ESTUDIANTE") == true
    val application = state.myApplications
        .filter { it.idTarea == taskId }
        .maxByOrNull { it.numeroIntento }
    val job = state.jobs.firstOrNull { it.idTarea == taskId }
    var dialog by rememberSaveable { mutableStateOf<DetailDialog?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(taskId) {
        viewModel.clearWithdrawFeedback()
        viewModel.loadTask(taskId)
        viewModel.loadTaskAttachments(taskId)
        viewModel.refreshJobs(force = true)
        if (isStudent) viewModel.loadMyApplications(force = true)
    }
    LaunchedEffect(state.sentApplication?.idPostulacion) {
        if (state.sentApplication != null) {
            dialog = null
            onApply()
        }
    }
    LaunchedEffect(state.claimedQuickJob?.idTrabajo) {
        state.claimedQuickJob?.idTrabajo?.let(onQuickClaimed)
    }
    LaunchedEffect(state.taskReportMessage) {
        if (state.taskReportMessage != null && dialog == DetailDialog.REPORT) dialog = null
    }
    SnackbarMessage(
        state.taskReportMessage,
        snackbarHostState,
        viewModel::clearTaskReportFeedback
    )
    SnackbarMessage(state.withdrawMessage, snackbarHostState, viewModel::clearWithdrawFeedback)

    if (task != null) {
        DetailDialogs(
            dialog = dialog,
            task = task,
            application = application,
            state = state,
            viewModel = viewModel,
            onDismiss = { dialog = null }
        )
    }

    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = "Oportunidad", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (task != null) {
                val action = opportunityAction(
                    task = task,
                    userId = user?.id,
                    isStudent = isStudent,
                    application = application,
                    job = job,
                    activeJobs = activeJobCount(state.jobs, user?.id),
                    isVerified = isIdentityVerified,
                    isChecking = isStudent && application == null &&
                        state.isLoadingMyApplications,
                    now = nicaraguaNow()
                )
                OpportunityActionBar(
                    action = action,
                    onStep = { step ->
                        when (step) {
                            OpportunityStep.REVIEW_APPLICATIONS -> onManageApplications()
                            OpportunityStep.OPEN_JOB -> job?.let { onOpenJob(it.idTrabajo) }
                            OpportunityStep.VERIFY -> onVerifyIdentity()
                            OpportunityStep.APPLY -> {
                                viewModel.clearApplicationFeedback()
                                dialog = DetailDialog.APPLY
                            }

                            OpportunityStep.CLAIM -> {
                                viewModel.clearQuickTaskFeedback()
                                dialog = DetailDialog.CLAIM
                            }

                            OpportunityStep.WITHDRAW -> {
                                viewModel.clearWithdrawFeedback()
                                dialog = DetailDialog.WITHDRAW
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when {
            task != null -> OpportunityDetailContent(
                task = task,
                category = state.categories
                    .firstOrNull { it.idCategoria == task.idCategoria }
                    ?.nombreCategoria,
                isOwner = task.idCliente == user?.id,
                state = state,
                onRetry = { viewModel.loadTask(taskId) },
                onRetryAttachments = { viewModel.loadTaskAttachments(taskId, force = true) },
                onOpenMap = onOpenMap,
                onOpenProfile = onOpenProfile,
                onReport = {
                    viewModel.clearTaskReportFeedback()
                    dialog = DetailDialog.REPORT
                },
                modifier = modifier
            )

            state.taskError != null -> Box(
                modifier = modifier.padding(T4Spacing.md),
                contentAlignment = Alignment.Center
            ) {
                ConnectionErrorState(
                    message = state.taskError,
                    onRetry = { viewModel.loadTask(taskId) }
                )
            }

            else -> T4LoadingState(
                modifier = modifier,
                message = "Cargando la oportunidad…"
            )
        }
    }
}

private enum class DetailDialog { APPLY, WITHDRAW, CLAIM, REPORT }

@Composable
private fun DetailDialogs(
    dialog: DetailDialog?,
    task: TaskDto,
    application: ApplicationDto?,
    state: MarketplaceUiState,
    viewModel: MarketplaceViewModel,
    onDismiss: () -> Unit
) {
    when (dialog) {
        null -> Unit
        DetailDialog.APPLY -> ApplyDialog(
            task = task,
            isSending = state.isApplying,
            error = state.applicationError,
            onConfirm = { message, price ->
                viewModel.applyToTask(task.idTarea, CreateApplicationRequest(message, price))
            },
            onDismiss = onDismiss
        )

        // Al retirarse deja de estar pendiente, y con eso se cierra el diálogo.
        DetailDialog.WITHDRAW -> if (
            application != null &&
            application.estadoPostulacion.equals("PENDIENTE", ignoreCase = true)
        ) {
            WithdrawDialog(
                application = application,
                isWithdrawing = state.withdrawingApplicationId == application.idPostulacion,
                error = state.withdrawError,
                onConfirm = { viewModel.withdrawApplication(application.idPostulacion) },
                onDismiss = onDismiss
            )
        } else {
            LaunchedEffect(Unit) { onDismiss() }
        }

        DetailDialog.CLAIM -> ClaimQuickTaskDialog(
            task = task,
            distanceKm = null,
            isClaiming = state.claimingQuickTaskId != null,
            error = state.quickTasksError,
            onConfirm = { viewModel.claimQuickTask(task.idTarea) },
            onDismiss = onDismiss
        )

        DetailDialog.REPORT -> ReportTaskDialog(
            taskTitle = task.titulo,
            isSending = state.isReportingTask,
            error = state.taskReportError,
            onConfirm = { category, description ->
                viewModel.reportTask(task.idTarea, category, description)
            },
            onDismiss = onDismiss
        )
    }
}
