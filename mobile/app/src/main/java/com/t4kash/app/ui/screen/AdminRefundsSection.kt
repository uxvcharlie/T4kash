package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.AdminRefundDto
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.viewmodel.AdminRefundsUiState

/** Reembolsos que hay que devolver a mano, dentro de la lista de administración. */
internal fun LazyListScope.adminRefunds(
    state: AdminRefundsUiState,
    onRetry: () -> Unit,
    onConfirm: (AdminRefundDto) -> Unit
) {
    item { AdminSectionTitle("Reembolsos pendientes") }
    val refunds = state.refunds
    // Con una lista ya cargada, un fallo al actualizar no la quita, pero se avisa.
    if (refunds != null && state.loadError != null) item { InlineError(state.loadError) }
    when {
        refunds == null && state.loadError != null -> item {
            ConnectionErrorState(message = state.loadError, onRetry = onRetry)
        }

        refunds == null -> item { T4LoadingState(message = "Cargando reembolsos…") }
        refunds.isEmpty() -> item {
            EmptyState(
                title = "Sin reembolsos pendientes",
                message = "Acá vas a ver el dinero que hay que devolverle a un cliente."
            )
        }

        else -> items(refunds, key = { "refund-${it.idReembolso}" }) { refund ->
            RefundCard(refund = refund, onConfirm = { onConfirm(refund) })
        }
    }
}

@Composable
internal fun AdminSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = T4Text,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
private fun RefundCard(refund: AdminRefundDto, onConfirm: () -> Unit) {
    AccountCard {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            Text(
                text = refund.cliente ?: "Cliente sin nombre",
                style = MaterialTheme.typography.titleMedium,
                color = T4Text
            )
            T4InfoRow(label = "A devolver") { T4Amount(refund.monto) }
            T4InfoRow("Motivo", refund.motivo ?: "Sin motivo")
            T4InfoRow("Pago", refundOrigin(refund))
            refund.fechaSolicitud?.let { T4InfoRow("Pedido el", formatApiDateTime(it)) }
            refund.referenciaProveedor?.let { T4InfoRow("Referencia del cobro", it) }
            T4PrimaryButton(
                text = "Marcar como devuelto",
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

internal fun refundOrigin(refund: AdminRefundDto): String =
    listOfNotNull("#${refund.idPago}", refund.idTrabajo?.let { "trabajo #$it" })
        .joinToString(", ")

@Composable
internal fun ConfirmRefundDialog(
    refund: AdminRefundDto,
    isConfirming: Boolean,
    error: String?,
    onConfirm: (reference: String) -> Unit,
    onDismiss: () -> Unit
) {
    var reference by remember { mutableStateOf("") }
    var missingReference by remember { mutableStateOf(false) }
    ActionDialog(
        title = "¿Ya devolviste el dinero?",
        confirmLabel = "Marcar como devuelto",
        onConfirm = {
            missingReference = reference.isBlank()
            if (!missingReference) onConfirm(reference)
        },
        onDismiss = onDismiss,
        loading = isConfirming,
        loadingLabel = "Guardando…",
        error = error
    ) {
        T4InfoRow(label = refund.cliente ?: "Cliente") { T4Amount(refund.monto) }
        DialogText("Esto no mueve dinero: solo registra la devolución que ya hiciste.")
        T4TextField(
            value = reference,
            onValueChange = {
                reference = it
                missingReference = false
            },
            label = "Referencia de la devolución",
            helper = "El número de la transferencia o del comprobante.",
            error = if (missingReference) "Escribí la referencia." else null,
            maxLength = MAX_REFERENCE_LENGTH
        )
    }
}

private const val MAX_REFERENCE_LENGTH = 150
