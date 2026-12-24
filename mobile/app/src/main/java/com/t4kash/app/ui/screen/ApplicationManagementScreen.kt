package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.components.applicationStatusLabel
import com.t4kash.app.ui.components.paymentMethodLabel
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.theme.T4AmountStyles
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationManagementScreen(
    taskId: Int,
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenJob: (Int) -> Unit
) {
    val state = viewModel.uiState
    val task = state.taskById(taskId)
    val applications = state.applications.takeIf { state.loadedApplicationsTaskId == taskId }
        .orEmpty()
    val job = state.jobs.firstOrNull { it.idTarea == taskId }
    val snackbarHostState = remember { SnackbarHostState() }
    var filterName by rememberSaveable { mutableStateOf(ApplicationFilter.ALL.name) }
    val filter = ApplicationFilter.valueOf(filterName)
    var decisionId by rememberSaveable { mutableStateOf<Int?>(null) }
    var isAccepting by rememberSaveable { mutableStateOf(false) }
    var hasSubmitted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(taskId) {
        if (task == null) viewModel.loadTask(taskId)
        viewModel.loadApplications(taskId, force = true)
        viewModel.refreshJobs()
    }
    // El paso siguiente a aceptar es pagar, y eso se hace en el trabajo.
    LaunchedEffect(state.acceptedJobId) {
        state.acceptedJobId?.let { jobId ->
            viewModel.clearAcceptedJob()
            onOpenJob(jobId)
        }
    }
    SnackbarMessage(
        state.applicationActionMessage,
        snackbarHostState,
        viewModel::clearApplicationActionMessage
    )

    // Al decidirse deja de estar pendiente, y con eso se cierra el diálogo.
    applications.firstOrNull { it.idPostulacion == decisionId && it.isPending }?.let { selected ->
        val isSubmitting = state.updatingApplicationId == selected.idPostulacion
        val error = state.applicationsError.takeIf { hasSubmitted }
        val close = { decisionId = null }
        if (isAccepting) {
            AcceptApplicationDialog(
                application = selected,
                agreedPrice = selected.precioPropuesto ?: task?.presupuesto,
                allowCash = task?.modalidad.equals("PRESENCIAL", ignoreCase = true),
                otherPending = applications.count { it.isPending } - 1,
                isSubmitting = isSubmitting,
                error = error,
                onConfirm = { method ->
                    hasSubmitted = true
                    viewModel.acceptApplication(selected, method)
                },
                onDismiss = close
            )
        } else {
            RejectApplicationDialog(
                application = selected,
                isSubmitting = isSubmitting,
                error = error,
                onConfirm = {
                    hasSubmitted = true
                    viewModel.rejectApplication(selected)
                },
                onDismiss = close
            )
        }
    }

    fun decide(application: ApplicationDto, accept: Boolean) {
        decisionId = application.idPostulacion
        isAccepting = accept
        hasSubmitted = false
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Postulaciones",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { viewModel.loadApplications(taskId, force = true) },
                        enabled = !state.isLoadingApplications
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualizar postulaciones"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (state.isLoadingApplications && applications.isEmpty()) {
            T4LoadingState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                message = "Cargando postulaciones…"
            )
            return@Scaffold
        }
        val visible = applications.filter { filter.matches(it) }
        val hasAccepted = applications.any { it.hasStatus("ACEPTADA") }
        PullToRefreshBox(
            isRefreshing = state.isLoadingApplications,
            onRefresh = { viewModel.loadApplications(taskId, force = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = T4Spacing.md,
                    end = T4Spacing.md,
                    bottom = T4Spacing.xl
                ),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                item(key = "tarea") {
                    SectionCard {
                        Text(
                            text = task?.titulo ?: "Oportunidad #$taskId",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            color = T4Text
                        )
                        SupportingText(applicationSummary(applications))
                        if (hasAccepted && job != null) {
                            val mustPay = job.pago?.puedePagar == true
                            T4PrimaryButton(
                                text = if (mustPay) "Ir a pagar" else "Ver el trabajo",
                                onClick = { onOpenJob(job.idTrabajo) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                state.applicationsError?.takeIf { decisionId == null }?.let { error ->
                    item(key = "error") {
                        ConnectionErrorState(
                            message = error,
                            onRetry = { viewModel.loadApplications(taskId, force = true) }
                        )
                    }
                }
                if (applications.isNotEmpty()) {
                    item(key = "filtros") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                            ApplicationFilter.entries.forEach { option ->
                                T4FilterChip(
                                    label = option.label,
                                    selected = filter == option,
                                    onClick = { filterName = option.name }
                                )
                            }
                        }
                    }
                }
                if (visible.isEmpty() && state.applicationsError == null) {
                    item(key = "vacio") {
                        EmptyState(
                            title = if (applications.isEmpty()) {
                                "Todavía no hay postulaciones"
                            } else {
                                "No hay postulaciones con este estado"
                            },
                            message = if (applications.isEmpty()) {
                                "Te avisamos cuando un estudiante se postule."
                            } else {
                                "Elegí otro filtro para ver las demás."
                            }
                        )
                    }
                }
                items(items = visible, key = { it.idPostulacion }) { application ->
                    ApplicationCard(
                        application = application,
                        budget = task?.presupuesto,
                        canAccept = !hasAccepted,
                        isUpdating = state.updatingApplicationId == application.idPostulacion,
                        actionsEnabled = state.updatingApplicationId == null,
                        onOpenProfile = onOpenProfile,
                        onAccept = { decide(application, accept = true) },
                        onReject = { decide(application, accept = false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApplicationCard(
    application: ApplicationDto,
    budget: Double?,
    canAccept: Boolean,
    isUpdating: Boolean,
    actionsEnabled: Boolean,
    onOpenProfile: (String) -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    SectionCard {
        T4StatusPill(applicationStatusLabel(application.estadoPostulacion))
        application.estudiante?.let { PersonRow(it, "Estudiante", onOpenProfile) }
            ?: SectionTitle("Estudiante")
        val price = application.precioPropuesto
        if (price != null) {
            T4InfoRow(label = "Pide") { T4Amount(price) }
        } else if (budget != null) {
            T4InfoRow(label = "Acepta tu presupuesto") { T4Amount(budget) }
        }
        Text(
            text = application.mensaje?.takeIf { it.isNotBlank() } ?: "No dejó un mensaje.",
            style = MaterialTheme.typography.bodyMedium,
            color = T4Text
        )
        Text(
            text = "Se postuló el ${formatApiDateTime(application.fechaPostulacion)}",
            style = MaterialTheme.typography.bodySmall,
            color = T4TextMuted
        )
        if (application.isPending) {
            // Con varias postulaciones no hay una principal: el botón lleno va en el diálogo.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
            ) {
                if (canAccept) {
                    T4SecondaryButton(
                        text = "Aceptar",
                        onClick = onAccept,
                        modifier = Modifier.weight(1f),
                        enabled = actionsEnabled
                    )
                }
                T4SecondaryButton(
                    text = "Rechazar",
                    onClick = onReject,
                    modifier = Modifier.weight(1f),
                    enabled = actionsEnabled,
                    loading = isUpdating
                )
            }
        }
    }
}

@Composable
private fun AcceptApplicationDialog(
    application: ApplicationDto,
    agreedPrice: Double?,
    allowCash: Boolean,
    otherPending: Int,
    isSubmitting: Boolean,
    error: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var method by rememberSaveable { mutableStateOf(PROTECTED_PAYMENT) }
    val isCash = method == CASH_PAYMENT
    ActionDialog(
        title = "¿Aceptar a ${application.studentName}?",
        confirmLabel = if (isCash) "Aceptar" else "Aceptar e ir a pagar",
        onConfirm = { onConfirm(method) },
        onDismiss = onDismiss,
        loading = isSubmitting,
        loadingLabel = "Aceptando…",
        error = error
    ) {
        if (allowCash) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                listOf(PROTECTED_PAYMENT, CASH_PAYMENT).forEach { option ->
                    T4FilterChip(
                        label = paymentMethodLabel(option),
                        selected = method == option,
                        onClick = { method = option },
                        enabled = !isSubmitting
                    )
                }
            }
        }
        if (agreedPrice != null) {
            val quote = quotePayment(agreedPrice, isCash)
            if (!isCash) {
                T4InfoRow(label = "Precio acordado") {
                    T4Amount(quote.agreed, style = T4AmountStyles.small)
                }
                T4InfoRow(label = "Comisión T4KASH ($CLIENT_FEE_PERCENT\u00A0%)") {
                    T4Amount(quote.clientFee, style = T4AmountStyles.small)
                }
            }
            T4InfoRow(label = if (isCash) "Vas a pagar en efectivo" else "Vas a pagar en total") {
                T4Amount(quote.total)
            }
            T4InfoRow(label = "Recibe el estudiante") {
                T4Amount(quote.studentReceives, style = T4AmountStyles.small)
            }
        }
        DialogText(
            if (isCash) {
                "Le pagás en persona cuando entregue, sin comisión. T4KASH no guarda ni " +
                    "protege ese dinero."
            } else {
                "El trabajo empieza cuando pagues. El dinero queda protegido hasta que " +
                    "aprobés la entrega. El total definitivo lo ves antes de pagar."
            }
        )
        when {
            otherPending == 1 -> DialogText("La otra postulación pendiente queda rechazada.")
            otherPending > 1 ->
                DialogText("Las otras $otherPending postulaciones pendientes quedan rechazadas.")
        }
    }
}

@Composable
private fun RejectApplicationDialog(
    application: ApplicationDto,
    isSubmitting: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ActionDialog(
        title = "¿Rechazar a ${application.studentName}?",
        confirmLabel = "Rechazar",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        loading = isSubmitting,
        loadingLabel = "Rechazando…",
        error = error
    ) {
        DialogText("Le avisamos que no quedó. Tu publicación sigue abierta para los demás.")
    }
}

private fun applicationSummary(applications: List<ApplicationDto>): String {
    val received = applications.size
    val pending = applications.count { it.isPending }
    return "${if (received == 1) "1 recibida" else "$received recibidas"} · " +
        if (pending == 1) "1 pendiente" else "$pending pendientes"
}

private val ApplicationDto.studentName: String
    get() = estudiante?.nombreCompleto ?: "este estudiante"

private fun ApplicationDto.hasStatus(code: String): Boolean =
    estadoPostulacion.equals(code, ignoreCase = true)

private val ApplicationDto.isPending: Boolean
    get() = hasStatus("PENDIENTE")

private const val PROTECTED_PAYMENT = "PAGADITO"
private const val CASH_PAYMENT = "EFECTIVO"

private enum class ApplicationFilter(val label: String, private val status: String?) {
    ALL("Todas", null),
    PENDING("Pendientes", "PENDIENTE"),
    ACCEPTED("Aceptadas", "ACEPTADA"),
    REJECTED("Rechazadas", "RECHAZADA");

    fun matches(application: ApplicationDto): Boolean =
        status == null || application.hasStatus(status)
}
