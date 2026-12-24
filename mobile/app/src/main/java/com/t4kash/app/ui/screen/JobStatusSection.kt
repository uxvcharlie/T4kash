package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.theme.T4PrimaryContainer
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4SurfaceVariant
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

/** Lo primero del detalle: en qué está el trabajo, qué falta, a quién le toca y el botón. */
@Composable
internal fun JobStatusCard(
    job: JobDto,
    role: JobRole?,
    step: JobStep,
    isLoadingStep: Boolean,
    showAction: Boolean,
    isProcessing: Boolean,
    error: String?,
    onAction: (JobAction) -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(modifier = modifier) {
        T4StatusPill(step.status)
        Text(
            text = job.displayTitle,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = T4Text
        )
        if (isLoadingStep) {
            T4LoadingState(message = "Revisando las entregas…", compact = true)
        } else {
            JobStepBlock(step = step, turnLabel = step.turn.label(job, role))
        }
        val payment = job.pago
        if (payment != null && role != null) {
            val shown = paymentAmount(payment, role)
            T4InfoRow(label = shown.label) { T4Amount(shown.amount) }
        }
        step.action?.takeIf { showAction && !isLoadingStep }?.let { action ->
            JobActionButton(
                action = action,
                isMyTurn = step.turn != JobTurn.OTHER && step.turn != JobTurn.PAGADITO,
                isProcessing = isProcessing,
                onClick = { onAction(action) }
            )
        }
        error?.let { ActionError(it) }
    }
}

@Composable
private fun JobStepBlock(step: JobStep, turnLabel: String?) {
    val isMine = step.turn == JobTurn.MINE
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (isMine) T4PrimaryContainer else T4SurfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(T4Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
        ) {
            turnLabel?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isMine) T4PrimaryDark else T4TextMuted
                )
            }
            Text(
                text = step.title,
                style = MaterialTheme.typography.titleMedium,
                color = T4Text
            )
            Text(
                text = step.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isMine) T4Text else T4TextMuted
            )
        }
    }
}

@Composable
private fun JobActionButton(
    action: JobAction,
    isMyTurn: Boolean,
    isProcessing: Boolean,
    onClick: () -> Unit
) {
    val fullWidth = Modifier.fillMaxWidth()
    val label = when (action) {
        JobAction.PAY -> "Pagar ahora"
        JobAction.CHECK_PAYMENT -> "Comprobar el pago"
        JobAction.DELIVER -> "Enviar entrega"
        JobAction.REVIEW_DELIVERY -> "Revisar entrega"
        JobAction.CONFIRM_CASH -> "Confirmar que lo recibí"
        JobAction.RATE -> "Calificar"
    }
    val icon = when (action) {
        JobAction.PAY -> Icons.Filled.Payments
        JobAction.CHECK_PAYMENT -> Icons.Filled.Refresh
        JobAction.RATE -> Icons.Filled.Star
        else -> null
    }
    // Comprobar algo que depende de otra persona ayuda, pero no es lo que hay que hacer.
    if (isMyTurn) {
        T4PrimaryButton(
            text = label,
            onClick = onClick,
            modifier = fullWidth,
            loading = isProcessing,
            loadingText = "Un momento…",
            leadingIcon = icon
        )
    } else {
        T4SecondaryButton(
            text = label,
            onClick = onClick,
            modifier = fullWidth,
            loading = isProcessing,
            loadingText = "Un momento…",
            leadingIcon = icon
        )
    }
}

/** A quién le toca, con nombre si se sabe. `null` cuando ya no falta nada. */
internal fun JobTurn.label(job: JobDto, role: JobRole?): String? = when (this) {
    JobTurn.MINE -> "Te toca a vos"
    JobTurn.OTHER -> "Le toca ${job.toOtherPerson(role ?: JobRole.CLIENT)}"
    JobTurn.PAGADITO -> "Le toca a Pagadito"
    JobTurn.ADMIN -> "Le toca al equipo de T4KASH"
    JobTurn.NOBODY -> null
}

internal fun JobDto.otherPersonName(role: JobRole): String = when (role) {
    JobRole.STUDENT -> cliente?.nombreCompleto ?: "el cliente"
    JobRole.CLIENT -> estudiante?.nombreCompleto ?: "el estudiante"
}

/** "a Ana López", o "al cliente" si no llegó el nombre. */
internal fun JobDto.toOtherPerson(role: JobRole): String = when (role) {
    JobRole.STUDENT -> cliente?.let { "a ${it.nombreCompleto}" } ?: "al cliente"
    JobRole.CLIENT -> estudiante?.let { "a ${it.nombreCompleto}" } ?: "al estudiante"
}
