package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4CommissionBreakdown
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PatternSurface
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.modalityLabel
import com.t4kash.app.ui.components.opportunityTypeLabel
import com.t4kash.app.ui.components.taskStatusLabel
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.theme.T4AmountStyles
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.viewmodel.MarketplaceUiState

@Composable
internal fun OpportunityDetailContent(
    task: TaskDto,
    category: String?,
    isOwner: Boolean,
    state: MarketplaceUiState,
    onRetry: () -> Unit,
    onRetryAttachments: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(T4Spacing.md),
        verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
    ) {
        state.taskError?.let { error ->
            item(key = "error") {
                SectionCard {
                    ActionError(error)
                    T4SecondaryButton(
                        text = "Reintentar",
                        onClick = onRetry,
                        leadingIcon = Icons.Filled.Refresh
                    )
                }
            }
        }
        item(key = "resumen") { OpportunityHero(task) }
        item(key = "pago") { EarningsCard(task, isOwner) }
        item(key = "descripcion") {
            SectionCard(title = "Qué hay que hacer") {
                Text(
                    text = task.descripcion,
                    style = MaterialTheme.typography.bodyLarge,
                    color = T4Text
                )
            }
        }
        item(key = "detalles") { OpportunityFacts(task, category, onOpenMap) }
        task.cliente?.let { client ->
            item(key = "cliente") {
                SectionCard(title = "Quién publica") {
                    PersonRow(client, "Cliente", onOpenProfile)
                }
            }
        }
        if (state.showsAttachmentsOf(task.idTarea)) {
            item(key = "archivos") { OpportunityAttachments(task, state, onRetryAttachments) }
        }
        if (!isOwner && !task.hasStatus("CANCELADA")) {
            item(key = "reportar") {
                TextButton(
                    onClick = onReport,
                    modifier = Modifier.heightIn(min = T4Size.touchTarget)
                ) {
                    Icon(imageVector = Icons.Filled.Flag, contentDescription = null)
                    Text(
                        text = "Reportar esta publicación",
                        modifier = Modifier.padding(start = T4Spacing.xs)
                    )
                }
            }
        }
    }
}

@Composable
private fun OpportunityHero(task: TaskDto) {
    T4PatternSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(T4Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = opportunityTypeLabel(task.tipoOportunidad),
                    modifier = Modifier.padding(end = T4Spacing.xs),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                T4StatusPill(taskStatusLabel(task.estadoTarea))
            }
            Text(
                text = task.titulo,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            T4Amount(
                amount = task.presupuesto,
                style = T4AmountStyles.large,
                color = T4Mint
            )
            Text(
                text = "Presupuesto publicado",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
        }
    }
}

/** Lo que recibe quien hace el trabajo o, para el dueño, lo que va a pagar. */
@Composable
private fun EarningsCard(task: TaskDto, isOwner: Boolean) {
    if (task.presupuesto <= 0.0) {
        SectionCard(title = "El pago") {
            SupportingText("El precio se acuerda con tu propuesta.")
        }
        return
    }
    val isCash = task.isQuickTask
    val quote = quotePayment(task.presupuesto, isCash)
    val allowsCash = task.modalidad.equals(IN_PERSON_MODALITY, ignoreCase = true)
    val agreed = formatNioCurrency(quote.agreed)
    SectionCard(title = if (isOwner) "Cuánto vas a pagar" else "Cuánto recibís") {
        when {
            isCash -> {
                T4InfoRow(label = if (isOwner) "En efectivo" else "Recibís en efectivo") {
                    T4Amount(quote.agreed)
                }
                SupportingText(
                    "Sin comisión. El pago es directo entre ustedes: T4KASH no guarda ni " +
                        "protege ese dinero."
                )
            }

            isOwner -> {
                T4CommissionBreakdown(
                    total = quote.total,
                    commission = quote.total - quote.studentReceives,
                    net = quote.studentReceives,
                    totalLabel = "Vas a pagar en total"
                )
                SupportingText(
                    "Es lo que pagarías con el presupuesto publicado. " +
                        if (allowsCash) "En efectivo son $agreed, sin comisión." else
                            "Si aceptás otra propuesta, cambia."
                )
            }

            else -> {
                T4CommissionBreakdown(
                    total = quote.agreed,
                    commission = quote.agreed - quote.studentReceives,
                    net = quote.studentReceives,
                    totalLabel = "Presupuesto",
                    commissionLabel = "Comisión T4KASH ($STUDENT_FEE_PERCENT\u00A0%)",
                    netLabel = "Recibís"
                )
                SupportingText(
                    if (allowsCash) {
                        "Así es con pago protegido. Si el cliente elige pagarte en efectivo, " +
                            "recibís los $agreed completos."
                    } else {
                        "El cliente paga antes de que empecés y el dinero queda protegido " +
                            "hasta que apruebe tu entrega."
                    }
                )
            }
        }
    }
}

@Composable
private fun OpportunityFacts(task: TaskDto, category: String?, onOpenMap: () -> Unit) {
    SectionCard(title = "Detalles") {
        category?.let { T4InfoRow(label = "Categoría", value = it) }
        T4InfoRow(label = "Modalidad", value = modalityLabel(task.modalidad))
        T4InfoRow(
            label = if (task.isQuickTask) "Disponible hasta" else "Postulaciones hasta",
            value = formatApiDateTime(task.fechaLimitePostulacion, emptyValue = "Sin fecha")
        )
        if (task.isQuickTask) {
            T4InfoRow(label = "Tiempo para hacerla", value = QUICK_TASK_TIME)
        } else {
            T4InfoRow(
                label = "Entrega",
                value = formatApiDateTime(task.fechaLimite, emptyValue = "A convenir")
            )
        }
        if (task.hasPlaceOnMap) {
            T4InfoRow(
                label = "Lugar · Ver en el mapa",
                value = task.placeText(),
                icon = Icons.Filled.Place,
                stacked = true,
                onClick = onOpenMap
            )
        }
    }
}

@Composable
private fun OpportunityAttachments(
    task: TaskDto,
    state: MarketplaceUiState,
    onRetry: () -> Unit
) {
    SectionCard(title = "Archivos") {
        if (state.loadedTaskAttachmentsTaskId == task.idTarea) {
            state.taskAttachments.forEach { StoredAttachmentRow(attachment = it) }
        }
        if (state.isLoadingTaskAttachments) {
            T4LoadingState(message = "Cargando archivos…", compact = true)
        }
        state.taskAttachmentsError?.let { error ->
            ActionError(error)
            T4SecondaryButton(
                text = "Reintentar",
                onClick = onRetry,
                leadingIcon = Icons.Filled.Refresh
            )
        }
    }
}

private fun MarketplaceUiState.showsAttachmentsOf(taskId: Int): Boolean =
    isLoadingTaskAttachments || taskAttachmentsError != null ||
        (loadedTaskAttachmentsTaskId == taskId && taskAttachments.isNotEmpty())

/** Barra fija con lo que se puede hacer, por encima de la barra de gestos. */
@Composable
internal fun OpportunityActionBar(
    action: OpportunityAction,
    onStep: (OpportunityStep) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = T4Surface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = T4Spacing.md, vertical = T4Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            action.notice?.let { notice ->
                Text(
                    text = notice,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = T4Text
                )
            }
            val label = action.label
            if (label != null) {
                T4PrimaryButton(
                    text = label,
                    onClick = { action.primary?.let(onStep) },
                    modifier = Modifier.fillMaxWidth(),
                    loading = action.isChecking
                )
            }
            action.secondary?.let { step ->
                T4SecondaryButton(
                    text = if (step == OpportunityStep.APPLY) "Postularme igual" else step.label,
                    onClick = { onStep(step) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

internal val TaskDto.hasPlaceOnMap: Boolean
    get() = latitud != null && longitud != null &&
        !modalidad.equals(REMOTE_MODALITY, ignoreCase = true)

/** Solo el dueño y quien ya tiene el trabajo reciben la dirección. */
internal fun TaskDto.placeText(): String =
    direccionReferencia?.takeIf { it.isNotBlank() }
        ?: "Zona aproximada. La dirección exacta la ve quien toma el trabajo."

internal const val QUICK_TASK_TIME = "3 horas desde que la tomás"
