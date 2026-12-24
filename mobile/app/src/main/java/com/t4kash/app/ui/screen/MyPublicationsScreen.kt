package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.components.modalityLabel
import com.t4kash.app.ui.components.taskStatusLabel
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPublicationsScreen(
    initialFilter: String,
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onTaskSelected: (Int) -> Unit,
    onEditTask: (Int) -> Unit,
    onReviewApplications: (Int) -> Unit,
    onPublish: () -> Unit
) {
    val state = viewModel.uiState
    val tasks = state.myTasks
    var filterName by rememberSaveable(initialFilter) {
        mutableStateOf(PublicationFilter.fromRoute(initialFilter).name)
    }
    val filter = PublicationFilter.valueOf(filterName)
    val visible = tasks.filter(filter::matches)
    var cancelTaskId by rememberSaveable { mutableStateOf<Int?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.clearPublishFeedback()
        viewModel.loadMyTasks()
    }
    // Se cuenta también al volver de revisarlas, porque ahí cambian.
    LaunchedEffect(tasks.map { it.idTarea to it.estadoTarea }) {
        if (tasks.isNotEmpty()) viewModel.loadPendingApplications()
    }
    LaunchedEffect(state.cancelledTaskId) {
        if (state.cancelledTaskId != null) cancelTaskId = null
    }
    SnackbarMessage(
        "Cancelaste la publicación.".takeIf { state.cancelledTaskId != null },
        snackbarHostState,
        viewModel::clearPublishFeedback
    )

    tasks.firstOrNull { it.idTarea == cancelTaskId }?.let { task ->
        ActionDialog(
            title = "¿Cancelar esta publicación?",
            confirmLabel = "Cancelar publicación",
            onConfirm = { viewModel.cancelTask(task.idTarea) },
            onDismiss = {
                cancelTaskId = null
                viewModel.clearPublishFeedback()
            },
            loading = state.isUpdatingTask,
            loadingLabel = "Cancelando…",
            error = state.taskMutationError
        ) {
            Text(
                text = task.titulo,
                style = MaterialTheme.typography.titleSmall,
                color = T4Text
            )
            DialogText(
                "Deja de aparecer y las postulaciones pendientes se cierran. No se puede " +
                    "deshacer: para volver a buscar, tenés que publicar otra."
            )
        }
    }

    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = "Mis publicaciones", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when {
            tasks.isNotEmpty() -> PullToRefreshBox(
                isRefreshing = state.isLoadingMyTasks,
                onRefresh = {
                    viewModel.loadMyTasks(force = true)
                    viewModel.loadPendingApplications()
                },
                modifier = modifier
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
                    item(key = "filtros") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                            PublicationFilter.entries.forEach { option ->
                                T4FilterChip(
                                    label = option.label,
                                    selected = filter == option,
                                    onClick = { filterName = option.name }
                                )
                            }
                        }
                    }
                    state.myTasksError?.let { error ->
                        item(key = "error") {
                            ConnectionErrorState(
                                message = error,
                                onRetry = { viewModel.loadMyTasks(force = true) }
                            )
                        }
                    }
                    if (visible.isEmpty()) {
                        item(key = "vacio") {
                            EmptyState(
                                title = "No tenés publicaciones en este estado",
                                message = "Las demás siguen en Todas.",
                                action = {
                                    T4SecondaryButton(
                                        text = "Ver todas",
                                        onClick = { filterName = PublicationFilter.ALL.name }
                                    )
                                }
                            )
                        }
                    }
                    items(items = visible, key = { it.idTarea }) { task ->
                        PublicationCard(
                            task = task,
                            pending = state.pendingApplications[task.idTarea],
                            onOpen = { onTaskSelected(task.idTarea) },
                            onReview = { onReviewApplications(task.idTarea) },
                            onEdit = { onEditTask(task.idTarea) },
                            onCancel = {
                                viewModel.clearPublishFeedback()
                                cancelTaskId = task.idTarea
                            }
                        )
                    }
                }
            }

            state.isLoadingMyTasks -> T4LoadingState(
                modifier = modifier,
                message = "Cargando tus publicaciones…"
            )

            else -> Box(
                modifier = modifier.padding(T4Spacing.md),
                contentAlignment = Alignment.Center
            ) {
                if (state.myTasksError != null) {
                    ConnectionErrorState(
                        message = state.myTasksError,
                        onRetry = { viewModel.loadMyTasks(force = true) }
                    )
                } else {
                    EmptyState(
                        title = "Todavía no publicaste nada",
                        message = "Contá qué necesitás y recibí postulaciones de estudiantes.",
                        actionLabel = "Publicar una oportunidad",
                        onAction = onPublish
                    )
                }
            }
        }
    }
}

@Composable
private fun PublicationCard(
    task: TaskDto,
    pending: Int?,
    onOpen: () -> Unit,
    onReview: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit
) {
    SectionCard(onClick = onOpen) {
        T4StatusPill(taskStatusLabel(task.estadoTarea))
        Text(
            text = task.titulo,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = T4Text
        )
        T4InfoRow(label = if (task.isQuickTask) "Tarea rápida" else modalityLabel(task.modalidad)) {
            T4Amount(task.presupuesto)
        }
        deadlineSummary(task, System.currentTimeMillis())?.let { SupportingText(it) }
        reviewLabel(task, pending)?.let { label ->
            T4SecondaryButton(
                text = label,
                onClick = onReview,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Filled.Group.takeIf { (pending ?: 0) > 0 }
            )
        }
        if (task.hasStatus("PUBLICADA")) {
            Row(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .heightIn(min = T4Size.touchTarget)
                        .semantics { contentDescription = "Editar ${task.titulo}" }
                ) {
                    Text("Editar")
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .heightIn(min = T4Size.touchTarget)
                        .semantics { contentDescription = "Cancelar ${task.titulo}" }
                ) {
                    Text("Cancelar", color = T4Danger)
                }
            }
        }
    }
}
