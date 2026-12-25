package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.viewmodel.AdminWithdrawalsUiState

/** Retiros que hay que transferir a mano, dentro de la lista de administración. */
internal fun LazyListScope.adminWithdrawals(
    state: AdminWithdrawalsUiState,
    adminId: Int?,
    onRetry: () -> Unit,
    onTake: (AdminWithdrawalDto) -> Unit,
    onOpen: (AdminWithdrawalDto) -> Unit,
    onReject: (AdminWithdrawalDto) -> Unit
) {
    if (state.isUnsupported) return
    item(key = "retiros-titulo") { AdminSectionTitle("Retiros por pagar") }
    val withdrawals = state.withdrawals
    // Con una lista ya cargada, un fallo al actualizar no la quita, pero se avisa.
    if (withdrawals != null && state.loadError != null) {
        item(key = "retiros-error") { InlineError(state.loadError) }
    }
    when {
        withdrawals == null && state.loadError != null -> item(key = "retiros-sin-cargar") {
            ConnectionErrorState(message = state.loadError, onRetry = onRetry)
        }

        withdrawals == null -> item(key = "retiros-cargando") {
            T4LoadingState(message = "Cargando retiros…")
        }

        withdrawals.isEmpty() -> item(key = "retiros-vacio") {
            EmptyState(
                title = "Sin retiros por pagar",
                message = "Acá vas a ver a quién hay que transferirle su saldo."
            )
        }

        else -> items(withdrawals, key = { "retiro-${it.idRetiro}" }) { withdrawal ->
            AdminWithdrawalCard(
                withdrawal = withdrawal,
                adminId = adminId,
                isWorking = state.workingId == withdrawal.idRetiro,
                isBusy = state.workingId != null,
                error = state.errorFor(withdrawal.idRetiro),
                onTake = { onTake(withdrawal) },
                onOpen = { onOpen(withdrawal) },
                onReject = { onReject(withdrawal) }
            )
        }
    }
}

@Composable
private fun AdminWithdrawalCard(
    withdrawal: AdminWithdrawalDto,
    adminId: Int?,
    isWorking: Boolean,
    isBusy: Boolean,
    error: String?,
    onTake: () -> Unit,
    onOpen: () -> Unit,
    onReject: () -> Unit
) {
    SectionCard {
        transferWarning(withdrawal.esPrueba)?.let { TransferWarningCard(it) }
        withdrawal.takenByOther(adminId)?.let { TakenByOtherNotice(it) }
        WithdrawalPills(withdrawal.estado, isTest = withdrawal.esPrueba == true)
        PersonHeading(withdrawal)
        T4InfoRow(label = "A transferir") { T4Amount(withdrawal.monto) }
        T4InfoRow(
            label = "Cuenta",
            value = accountSummary(withdrawal.nombreBanco, withdrawal.ultimosCuatro)
        )
        withdrawal.fechaSolicitud?.let { T4InfoRow("Pedido el", formatApiDateTime(it)) }
        error?.let { ActionError(it) }
        when (adminWithdrawalAction(withdrawal, adminId)) {
            AdminWithdrawalAction.TAKE -> {
                SupportingText("Al tomarlo ya no se puede cancelar y ves el número de cuenta.")
                T4PrimaryButton(
                    text = "Tomar retiro",
                    onClick = onTake,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy || isWorking,
                    loading = isWorking,
                    loadingText = "Guardando…"
                )
                T4SecondaryButton(
                    text = "Rechazar",
                    onClick = onReject,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy
                )
            }

            AdminWithdrawalAction.PAY -> T4PrimaryButton(
                text = "Ver datos para transferir",
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isBusy
            )

            AdminWithdrawalAction.TAKEN_BY_OTHER -> T4SecondaryButton(
                text = "Ver retiro",
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isBusy
            )

            AdminWithdrawalAction.NONE -> if (withdrawal.isOwnedBy(adminId)) {
                SupportingText("Es tu propio retiro: lo tiene que atender otra persona.")
            }
        }
    }
}

@Composable
internal fun PersonHeading(withdrawal: AdminWithdrawalDto) {
    Text(
        text = withdrawal.personName,
        style = MaterialTheme.typography.titleMedium,
        color = T4Text
    )
    withdrawal.persona?.nombreUsuario?.let { SupportingText("@$it") }
}

@Composable
internal fun RejectWithdrawalDialog(
    withdrawal: AdminWithdrawalDto,
    isWorking: Boolean,
    error: String?,
    onConfirm: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    // Fuera del estado guardado: el motivo puede nombrar datos de la cuenta.
    var reason by remember { mutableStateOf("") }
    var isMissing by remember { mutableStateOf(false) }
    ActionDialog(
        title = "¿Rechazar este retiro?",
        confirmLabel = "Rechazar",
        onConfirm = {
            isMissing = reason.isBlank()
            if (!isMissing) onConfirm(reason)
        },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding(),
        loading = isWorking,
        loadingLabel = "Guardando…",
        error = error
    ) {
        T4InfoRow(label = withdrawal.personName) { T4Amount(withdrawal.monto) }
        DialogText("El dinero vuelve a su saldo. Si ya transferiste, no lo rechacés.")
        T4TextField(
            value = reason,
            onValueChange = {
                reason = it
                isMissing = false
            },
            label = "Motivo",
            helper = "La persona lo va a leer.",
            error = if (isMissing) "Escribí el motivo." else null,
            maxLength = MAX_REASON_LENGTH,
            singleLine = false,
            minLines = 2,
            maxLines = 5
        )
    }
}

private const val MAX_REASON_LENGTH = 300
