package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text

@Composable
internal fun ApproveDeliveryDialog(
    job: JobDto,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val payment = job.pago
    val isCash = payment?.isCash == true
    ActionDialog(
        title = if (isCash) "¿Ya pagaste el efectivo?" else "¿Aprobar y liberar el pago?",
        confirmLabel = if (isCash) "Sí, ya pagué" else "Aprobar y liberar",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    ) {
        if (isCash) {
            T4InfoRow(label = "Efectivo entregado") { T4Amount(payment.montoTotalCliente) }
            DialogText(
                "Al aprobar, declarás que ya le pagaste ${job.toOtherPerson(JobRole.CLIENT)}. " +
                    "El trabajo termina cuando confirme que lo recibió."
            )
        } else {
            payment?.let {
                T4InfoRow(label = "Recibe ${job.otherPersonName(JobRole.CLIENT)}") {
                    T4Amount(it.montoEstudiante)
                }
            }
            DialogText("El dinero pasa a su saldo de T4KASH y el trabajo queda terminado.")
        }
        IrreversibleText("Si falta algo, volvé y pedí cambios.")
    }
}

@Composable
internal fun ConfirmCashDialog(
    payment: PaymentDto,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ActionDialog(
        title = "¿Ya tenés el efectivo?",
        confirmLabel = "Sí, lo recibí",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    ) {
        T4InfoRow(label = "Efectivo recibido") { T4Amount(payment.montoEstudiante) }
        DialogText(
            "El trabajo queda terminado. T4KASH no puede reclamar ese dinero por vos si " +
                "todavía no te pagaron."
        )
        IrreversibleText()
    }
}

@Composable
internal fun RequestChangesDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var observation by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    ActionDialog(
        title = "Pedir cambios",
        confirmLabel = "Enviar",
        onConfirm = {
            if (observation.trim().length < MIN_OBSERVATION_LENGTH) {
                error = "Escribí al menos $MIN_OBSERVATION_LENGTH caracteres."
            } else {
                onConfirm(observation)
            }
        },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding()
    ) {
        T4TextField(
            value = observation,
            onValueChange = {
                observation = it
                error = null
            },
            label = "¿Qué hay que cambiar?",
            error = error,
            maxLength = MAX_NOTE_LENGTH,
            singleLine = false,
            minLines = 3,
            maxLines = 6
        )
    }
}

@Composable
internal fun CommentDeliveryDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var comment by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    ActionDialog(
        title = "Comentar la entrega",
        confirmLabel = "Comentar",
        onConfirm = {
            if (comment.trim().length < MIN_COMMENT_LENGTH) {
                error = "Escribí un comentario antes de enviarlo."
            } else {
                onConfirm(comment)
            }
        },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding()
    ) {
        T4TextField(
            value = comment,
            onValueChange = {
                comment = it
                error = null
            },
            label = "Comentario",
            error = error,
            maxLength = MAX_NOTE_LENGTH,
            singleLine = false,
            minLines = 2,
            maxLines = 5
        )
    }
}

@Composable
internal fun CancelJobDialog(
    job: JobDto,
    role: JobRole,
    isCancelling: Boolean,
    error: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }
    ActionDialog(
        title = "¿Cancelar el trabajo?",
        confirmLabel = "Cancelar trabajo",
        onConfirm = { onConfirm(reason) },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding(),
        loading = isCancelling,
        loadingLabel = "Cancelando…",
        error = error
    ) {
        DialogText(
            "Le avisamos ${job.toOtherPerson(role)}. " + if (role == JobRole.CLIENT) {
                "Nadie paga nada. Tu publicación también queda cancelada: si todavía " +
                    "necesitás ayuda, vas a tener que publicar otra."
            } else {
                "No se te paga nada y queda libre tu lugar para tomar otro trabajo."
            }
        )
        if (role == JobRole.CLIENT && job.pago?.mayBePaidInPagadito == true) {
            DialogText("Si ya pagaste en Pagadito, comprobá el pago antes de cancelar.")
        }
        IrreversibleText()
        T4TextField(
            value = reason,
            onValueChange = { reason = it },
            label = "Motivo (opcional)",
            helper = "Lo va a ver la otra persona.",
            maxLength = MAX_CANCEL_REASON_LENGTH,
            enabled = !isCancelling,
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )
    }
}

@Composable
internal fun OpenDisputeDialog(
    payment: PaymentDto,
    role: JobRole,
    isOpening: Boolean,
    error: String?,
    onConfirm: (reason: String, description: String, solution: String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var solution by rememberSaveable {
        mutableStateOf(if (role == JobRole.CLIENT) REFUND_CLIENT else PAY_STUDENT)
    }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val isReasonMissing = reason.isBlank()
    val isDescriptionShort = description.trim().length < MIN_DISPUTE_LENGTH

    ActionDialog(
        title = "¿Abrir una disputa?",
        confirmLabel = "Abrir disputa",
        onConfirm = {
            if (isReasonMissing || isDescriptionShort) {
                showErrors = true
            } else {
                onConfirm(reason.trim(), description.trim(), solution)
            }
        },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding(),
        loading = isOpening,
        loadingLabel = "Abriendo…",
        error = error
    ) {
        T4InfoRow(label = "Se congela") { T4Amount(payment.montoTotalCliente) }
        DialogText(
            "Nadie recibe ese dinero hasta que el equipo de T4KASH decida si le paga al " +
                "estudiante o le reembolsa al cliente."
        )
        IrreversibleText("Una vez abierta, no la podés retirar.")
        T4TextField(
            value = reason,
            onValueChange = { reason = it },
            label = "Motivo",
            error = "Escribí el motivo.".takeIf { showErrors && isReasonMissing },
            maxLength = MAX_DISPUTE_REASON_LENGTH,
            enabled = !isOpening
        )
        T4TextField(
            value = description,
            onValueChange = { description = it },
            label = "¿Qué pasó?",
            error = "Escribí al menos $MIN_DISPUTE_LENGTH caracteres."
                .takeIf { showErrors && isDescriptionShort },
            maxLength = MAX_DISPUTE_LENGTH,
            enabled = !isOpening,
            singleLine = false,
            minLines = 3,
            maxLines = 6
        )
        Text(
            text = "¿Qué pedís?",
            style = MaterialTheme.typography.labelLarge,
            color = T4Text
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
            listOf(PAY_STUDENT, REFUND_CLIENT).forEach { option ->
                T4FilterChip(
                    label = disputeSolutionLabel(option),
                    selected = solution == option,
                    onClick = { solution = option },
                    enabled = !isOpening
                )
            }
        }
    }
}

@Composable
internal fun DialogText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = T4Text)
}

@Composable
private fun IrreversibleText(advice: String? = null) {
    Text(
        text = listOfNotNull("No se puede deshacer.", advice).joinToString(" "),
        style = MaterialTheme.typography.titleSmall,
        color = T4Text
    )
}

private const val PAY_STUDENT = "PAGO_ESTUDIANTE"
private const val REFUND_CLIENT = "REEMBOLSO_CLIENTE"

// Los mismos límites que valida el backend.
private const val MIN_OBSERVATION_LENGTH = 10
private const val MIN_COMMENT_LENGTH = 2
private const val MAX_NOTE_LENGTH = 700
private const val MAX_CANCEL_REASON_LENGTH = 300
private const val MAX_DISPUTE_REASON_LENGTH = 120
private const val MIN_DISPUTE_LENGTH = 10
private const val MAX_DISPUTE_LENGTH = 1000
