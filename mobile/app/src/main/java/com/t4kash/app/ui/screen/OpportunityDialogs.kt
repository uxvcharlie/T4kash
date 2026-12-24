package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.formatDistance
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import java.util.Date

@Composable
internal fun ApplyDialog(
    task: TaskDto,
    isSending: Boolean,
    error: String?,
    onConfirm: (message: String?, price: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var message by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable {
        mutableStateOf(if (task.presupuesto > 0) amountText(task.presupuesto) else "")
    }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val amount = parseAmount(price)?.takeIf { it > 0 }
    ActionDialog(
        title = "Postularme",
        confirmLabel = "Enviar postulación",
        onConfirm = {
            if (amount == null) {
                showErrors = true
            } else {
                onConfirm(message.trim().takeIf { it.isNotEmpty() }, amount)
            }
        },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding(),
        loading = isSending,
        loadingLabel = "Enviando…",
        error = error
    ) {
        T4TextField(
            value = price,
            onValueChange = { price = it },
            label = "Cuánto pedís (C$)",
            helper = "Podés dejar el presupuesto publicado.",
            error = "Escribí un monto mayor que cero.".takeIf { showErrors && amount == null },
            enabled = !isSending,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            )
        )
        if (amount != null) {
            T4InfoRow(label = "Recibís con pago protegido") {
                T4Amount(quotePayment(amount, cash = false).studentReceives)
            }
        }
        T4TextField(
            value = message,
            onValueChange = { message = it },
            label = "Mensaje (opcional)",
            helper = "Contá por qué sos buena opción.",
            maxLength = MAX_APPLICATION_MESSAGE_LENGTH,
            enabled = !isSending,
            singleLine = false,
            minLines = 3,
            maxLines = 5
        )
        DialogText("Postularte no te compromete: podés retirarte hasta que te elijan.")
    }
}

@Composable
internal fun WithdrawDialog(
    application: ApplicationDto,
    isWithdrawing: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ActionDialog(
        title = "¿Retirar tu postulación?",
        confirmLabel = "Retirar",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        loading = isWithdrawing,
        loadingLabel = "Retirando…",
        error = error
    ) {
        DialogText("El cliente ya no te va a poder elegir.")
        DialogText(
            when (val left = remainingAttempts(application)) {
                0 -> "Era tu último intento: no vas a poder postularte de nuevo."
                1 -> "Podés volver a postularte una vez más mientras siga abierta."
                else -> "Podés volver a postularte hasta $left veces mientras siga abierta."
            }
        )
    }
}

/** Tomar una tarea rápida crea el compromiso al instante: se confirma con todo a la vista. */
@Composable
internal fun ClaimQuickTaskDialog(
    task: TaskDto,
    distanceKm: Double?,
    isClaiming: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ActionDialog(
        title = "¿Tomar esta tarea?",
        confirmLabel = "Sí, tomarla",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        loading = isClaiming,
        loadingLabel = "Tomando…",
        error = error
    ) {
        Text(
            text = task.titulo,
            style = MaterialTheme.typography.titleMedium,
            color = T4Text
        )
        DialogText(task.descripcion)
        T4InfoRow(label = "Recibís en efectivo") { T4Amount(task.presupuesto) }
        T4InfoRow(
            label = "Plazo",
            value = "3 horas, hasta el " +
                nicaraguaDisplayDate(Date().time + QUICK_TASK_WORK_MILLIS),
            stacked = true
        )
        T4InfoRow(
            label = distanceKm?.let { "Lugar · a ${formatDistance(it)}" } ?: "Lugar",
            value = task.placeText(),
            stacked = true
        )
        DialogText(
            "El trabajo empieza apenas confirmés y ocupa uno de tus dos cupos. Coordinás " +
                "por chat y te pagan en persona, sin comisión: T4KASH no guarda ni protege " +
                "ese dinero."
        )
    }
}

@Composable
internal fun ReportTaskDialog(
    taskTitle: String,
    isSending: Boolean,
    error: String?,
    onConfirm: (category: String, description: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    ActionDialog(
        title = "Reportar publicación",
        confirmLabel = "Enviar reporte",
        onConfirm = {
            category?.let { onConfirm(it, description.trim().ifBlank { null }) }
                ?: run { showErrors = true }
        },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding(),
        loading = isSending,
        loadingLabel = "Enviando…",
        error = error
    ) {
        Text(
            text = taskTitle,
            style = MaterialTheme.typography.titleSmall,
            color = T4Text
        )
        DialogText("¿Qué problema tiene?")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
            REPORT_CATEGORIES.forEach { (code, label) ->
                T4FilterChip(
                    label = label,
                    selected = category == code,
                    onClick = { category = code },
                    enabled = !isSending
                )
            }
        }
        if (showErrors && category == null) ActionError("Elegí un motivo.")
        T4TextField(
            value = description,
            onValueChange = { description = it },
            label = "Detalle (opcional)",
            maxLength = MAX_REPORT_LENGTH,
            enabled = !isSending,
            singleLine = false,
            minLines = 3,
            maxLines = 5
        )
    }
}

private val REPORT_CATEGORIES = listOf(
    "POSIBLE_ESTAFA" to "Posible estafa",
    "INFORMACION_FALSA" to "Información falsa",
    "CONTENIDO_INAPROPIADO" to "Contenido inapropiado",
    "PUBLICACION_DUPLICADA" to "Está repetida",
    "OTRO" to "Otro"
)

private const val MAX_APPLICATION_MESSAGE_LENGTH = 500
private const val MAX_REPORT_LENGTH = 700
