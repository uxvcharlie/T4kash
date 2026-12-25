package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.WithdrawalDto
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4DangerContainer
import com.t4kash.app.ui.theme.T4OrangeContainer
import com.t4kash.app.ui.theme.T4OrangeText
import com.t4kash.app.ui.theme.T4Spacing

/** Adónde lleva cada acción de la tarjeta de retiros de la billetera. */
internal class WithdrawalActions(
    val onWithdraw: () -> Unit,
    val onVerifyIdentity: () -> Unit,
    val onOpenAccount: () -> Unit,
    val onOpenWithdrawals: () -> Unit,
    val onRetry: () -> Unit
)

/** Lo que se puede hacer ahora con el saldo, con una sola acción principal. */
@Composable
internal fun WithdrawalCard(
    step: WithdrawalStep,
    minimum: Double,
    isLoading: Boolean,
    actions: WithdrawalActions
) {
    if (step == WithdrawalStep.Unavailable) return
    SectionCard(
        title = if (step is WithdrawalStep.Open) "Tu retiro en curso" else "Retirar a tu banco"
    ) {
        when (step) {
            WithdrawalStep.Unavailable -> Unit
            WithdrawalStep.Loading ->
                T4LoadingState(message = "Consultando tus retiros…", compact = true)

            is WithdrawalStep.LoadFailed -> {
                ActionError(step.message)
                RetryButton("Reintentar", isLoading, actions.onRetry)
            }

            WithdrawalStep.Uncertain -> {
                SupportingText(UNCERTAIN_REQUEST_TEXT)
                RetryButton("Consultar mi solicitud", isLoading, actions.onRetry)
            }

            is WithdrawalStep.Open -> {
                WithdrawalSummary(step.withdrawal)
                T4SecondaryButton(
                    text = if (step.withdrawal.canCancel) "Ver o cancelar" else "Ver mi retiro",
                    onClick = actions.onOpenWithdrawals,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            WithdrawalStep.NoBalance -> SupportingText(
                "Todavía no tenés saldo para retirar. Vas a tenerlo cuando aprueben una " +
                    "entrega tuya con pago protegido."
            )

            WithdrawalStep.VerifyIdentity -> {
                SupportingText(
                    "Antes de retirar tenés que verificar tu identidad. Así nadie más puede " +
                        "sacar tu dinero."
                )
                MainAction("Verificar mi identidad", actions.onVerifyIdentity)
            }

            WithdrawalStep.AddAccount -> {
                SupportingText("Decinos a qué cuenta de banco te mandamos el dinero.")
                MainAction("Registrar mi cuenta", actions.onOpenAccount)
            }

            is WithdrawalStep.Ready -> {
                SupportingText(
                    if (step.onlyFullBalance) {
                        "Tu saldo no pasa del mínimo de ${formatNioCurrency(minimum)}, pero lo " +
                            "podés retirar completo."
                    } else {
                        "Desde ${formatNioCurrency(minimum)}. Una persona de administración " +
                            "revisa el pedido y te hace la transferencia."
                    }
                )
                MainAction("Retirar", actions.onWithdraw)
            }
        }
    }
}

@Composable
internal fun WithdrawalLinks(accountDetail: String, actions: WithdrawalActions) {
    AccountCard {
        AccountMenuItem(
            icon = Icons.Filled.AccountBalance,
            title = "Cuenta para recibir",
            detail = accountDetail,
            onClick = actions.onOpenAccount
        )
        HorizontalDivider(color = T4Border)
        AccountMenuItem(
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            title = "Mis retiros",
            detail = "Estado, fecha y referencia de cada uno",
            onClick = actions.onOpenWithdrawals
        )
    }
}

/** Estado, monto, destino y qué pasó con el dinero. */
@Composable
internal fun WithdrawalSummary(withdrawal: WithdrawalDto) {
    WithdrawalPills(withdrawal.estado, isTest = withdrawal.esPrueba == true)
    T4InfoRow(label = "Monto") { T4Amount(withdrawal.monto) }
    T4InfoRow(
        label = "Cuenta",
        value = accountSummary(withdrawal.nombreBanco, withdrawal.ultimosCuatro)
    )
    withdrawal.fechaSolicitud?.let {
        T4InfoRow(label = "Lo pediste", value = formatApiDateTime(it))
    }
    withdrawal.fechaPago?.let {
        T4InfoRow(label = "Se pagó", value = formatApiDateTime(it))
    }
    withdrawal.referencia?.takeIf { it.isNotBlank() }?.let {
        T4InfoRow(label = "Referencia del banco", value = it, stacked = true)
    }
    withdrawal.motivoRechazo?.takeIf { it.isNotBlank() }?.let {
        T4InfoRow(label = "Motivo del rechazo", value = it, stacked = true)
    }
    withdrawalExplanation(withdrawal)?.let { SupportingText(it) }
}

@Composable
internal fun WithdrawalPills(status: String?, isTest: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
    ) {
        T4StatusPill(withdrawalStatusLabel(status))
        if (isTest) T4StatusPill("De prueba", T4StatusTone.WARNING)
    }
}

@Composable
internal fun TestBalanceNotice(modifier: Modifier = Modifier) {
    WarningCard(
        title = "Es saldo de prueba",
        detail = "Podés probar un retiro completo, pero no llega dinero real a tu banco.",
        containerColor = T4OrangeContainer,
        contentColor = T4OrangeText,
        modifier = modifier
    )
}

/** Antes de transferir. Va en rojo y arriba de todo: un error acá cuesta dinero de verdad. */
@Composable
internal fun TransferWarningCard(warning: TransferWarning, modifier: Modifier = Modifier) {
    WarningCard(
        title = warning.title,
        detail = warning.detail,
        containerColor = T4Danger,
        contentColor = Color.White,
        modifier = modifier
    )
}

/** Otra persona ya está pagando este retiro. */
@Composable
internal fun TakenByOtherNotice(name: String, modifier: Modifier = Modifier) {
    WarningCard(
        title = "Lo está atendiendo $name",
        detail = "Solo esa persona lo puede marcar como pagado o rechazar. No " +
            "transfieras vos también.",
        containerColor = T4DangerContainer,
        contentColor = T4Danger,
        modifier = modifier
    )
}

@Composable
private fun WarningCard(
    title: String,
    detail: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(T4Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun MainAction(text: String, onClick: () -> Unit) {
    T4PrimaryButton(text = text, onClick = onClick, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun RetryButton(text: String, isLoading: Boolean, onRetry: () -> Unit) {
    T4PrimaryButton(
        text = text,
        onClick = onRetry,
        modifier = Modifier.fillMaxWidth(),
        loading = isLoading,
        loadingText = "Consultando…"
    )
}

internal const val UNCERTAIN_REQUEST_TEXT = "Se cortó la conexión y no sabemos si tu solicitud " +
    "de retiro llegó. No la mandes otra vez: consultá primero."
