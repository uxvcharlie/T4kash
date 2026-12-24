package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.session.UserSession
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4OrangeText
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignedJobsScreen(
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onJobSelected: (Int) -> Unit
) {
    val state = viewModel.uiState
    var filterName by rememberSaveable { mutableStateOf(JobRoleFilter.ALL.name) }
    val filter = JobRoleFilter.valueOf(filterName)
    val groups = groupJobs(
        jobs = state.jobs,
        userId = UserSession.currentUserId,
        deliveries = state.activeDeliveries,
        now = nicaraguaNow()
    )
    val hasJobs = groups.isNotEmpty()
    val visibleGroups = groups
        .mapValues { (_, items) -> items.filter { filter.role == null || it.role == filter.role } }
        .filterValues { it.isNotEmpty() }

    LaunchedEffect(Unit) { viewModel.refreshJobs() }
    // También corre al volver del detalle, donde pudo cambiar una entrega.
    LaunchedEffect(state.jobs) {
        if (state.jobs.isNotEmpty()) viewModel.loadActiveDeliveries()
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Mis trabajos",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshJobs(force = true) },
                        enabled = !state.isLoadingJobs
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualizar trabajos"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.isLoadingJobs && !hasJobs) {
            T4LoadingState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                message = "Cargando tus trabajos…"
            )
            return@Scaffold
        }
        PullToRefreshBox(
            isRefreshing = state.isLoadingJobs,
            onRefresh = { viewModel.refreshJobs(force = true) },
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
                state.jobsError?.let { error ->
                    item(key = "error") {
                        ConnectionErrorState(
                            message = error,
                            onRetry = { viewModel.refreshJobs(force = true) }
                        )
                    }
                }
                if (hasJobs) {
                    item(key = "filtros") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                            JobRoleFilter.entries.forEach { option ->
                                T4FilterChip(
                                    label = option.label,
                                    selected = filter == option,
                                    onClick = { filterName = option.name }
                                )
                            }
                        }
                    }
                }
                if (visibleGroups.isEmpty() && (hasJobs || state.jobsError == null)) {
                    item(key = "vacio") {
                        EmptyState(
                            title = if (hasJobs) filter.emptyTitle else "Todavía no tenés trabajos",
                            message = if (hasJobs) {
                                "Elegí otro filtro para ver los demás."
                            } else {
                                "Cuando te acepten una postulación, o aceptes a alguien para " +
                                    "una tarea tuya, el trabajo aparece acá."
                            },
                            icon = Icons.Filled.WorkHistory
                        )
                    }
                }
                visibleGroups.forEach { (group, items) ->
                    item(key = group.name) {
                        SectionTitle(
                            text = "${group.title} (${items.size})",
                            modifier = Modifier.padding(top = T4Spacing.xs)
                        )
                    }
                    items(items = items, key = { it.job.idTrabajo }) { item ->
                        JobListCard(
                            item = item,
                            group = group,
                            budget = state.taskById(item.job.idTarea)?.presupuesto,
                            onClick = { onJobSelected(item.job.idTrabajo) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JobListCard(
    item: JobListItem,
    group: JobGroup,
    budget: Double?,
    onClick: () -> Unit
) {
    val (job, role, step) = item
    SectionCard(onClick = onClick) {
        T4StatusPill(step.status)
        Text(
            text = job.displayTitle,
            style = MaterialTheme.typography.titleMedium,
            color = T4Text
        )
        Text(
            text = when (role) {
                JobRole.STUDENT -> "Lo hacés vos para ${job.otherPersonName(role)}"
                JobRole.CLIENT -> "Contrataste ${job.toOtherPerson(role)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = T4TextMuted
        )
        // Terminado o cancelado ya lo dice la píldora.
        if (group != JobGroup.CLOSED) {
            Text(
                text = step.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (group == JobGroup.MY_TURN) T4PrimaryDark else T4TextMuted
            )
            job.fechaEntregaEsperada?.let {
                T4InfoRow(
                    label = if (step.overdue) "Venció" else "Entrega esperada",
                    value = formatApiDateTime(it),
                    labelColor = if (step.overdue) T4OrangeText else T4TextMuted,
                    valueColor = if (step.overdue) T4OrangeText else T4Text
                )
            }
        }
        val shown = job.pago?.let { paymentAmount(it, role) }
            ?: budget?.let { LabeledAmount("Presupuesto", it) }
        shown?.let { T4InfoRow(label = it.label) { T4Amount(it.amount) } }
    }
}

private enum class JobRoleFilter(
    val label: String,
    val role: JobRole?,
    val emptyTitle: String
) {
    ALL("Todos", null, "Todavía no tenés trabajos"),
    STUDENT("Los que hago", JobRole.STUDENT, "No estás haciendo ningún trabajo"),
    CLIENT("Los que contraté", JobRole.CLIENT, "No contrataste ningún trabajo")
}
