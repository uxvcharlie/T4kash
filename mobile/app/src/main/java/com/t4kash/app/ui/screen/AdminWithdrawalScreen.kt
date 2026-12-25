package com.t4kash.app.ui.screen

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.theme.T4AmountStyles
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import kotlinx.coroutines.launch

/** Los datos para transferir un retiro en proceso. Es la única que muestra el número completo. */
@Composable
internal fun AdminWithdrawalScreen(
    withdrawal: AdminWithdrawalDto,
    adminId: Int?,
    isWorking: Boolean,
    error: String?,
    snackbarHostState: SnackbarHostState,
    onPay: (reference: String) -> Unit,
    onReject: () -> Unit,
    onClearError: () -> Unit,
    onBack: () -> Unit
) {
    SensitiveScreen()
    var isPaying by remember { mutableStateOf(false) }
    val isTakenByOther =
        adminWithdrawalAction(withdrawal, adminId) == AdminWithdrawalAction.TAKEN_BY_OTHER
    var isReplacing by remember { mutableStateOf(false) }
    // El número y los botones de otra persona no quedan a mano: así nadie paga dos veces.
    val showsActions = !isTakenByOther || isReplacing
    val startPayment = {
        onClearError()
        isPaying = true
    }

    BackHandler(onBack = onBack)
    if (isPaying) {
        ConfirmPaymentDialog(
            withdrawal = withdrawal,
            isWorking = isWorking,
            error = error,
            onConfirm = onPay,
            onDismiss = {
                isPaying = false
                onClearError()
            }
        )
    }

    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = "Pagar retiro", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            transferWarning(withdrawal.esPrueba)?.let { TransferWarningCard(it) }
            withdrawal.takenByOther(adminId)?.let { TakenByOtherNotice(it) }
            SectionCard {
                PersonHeading(withdrawal)
                T4InfoRow(label = "Monto a transferir") {
                    T4Amount(withdrawal.monto, style = T4AmountStyles.large)
                }
            }
            SectionCard(title = "Cuenta de destino") {
                T4InfoRow(label = "Banco", value = bankName(withdrawal.nombreBanco, null))
                T4InfoRow(label = "Tipo", value = accountTypeLabel(withdrawal.tipoCuenta))
                T4InfoRow(
                    label = "Titular",
                    value = withdrawal.titular ?: "Sin datos",
                    stacked = true
                )
                if (showsActions) AccountNumber(withdrawal.numeroCuenta, snackbarHostState)
            }
            if (isTakenByOther) {
                SupportingText(
                    "Si esa persona ya no administra T4KASH, lo podés cerrar vos. Antes " +
                        "confirmá que no haya hecho la transferencia."
                )
            }
            if (!isPaying) error?.let { InlineError(it) }
            when {
                !showsActions -> T4SecondaryButton(
                    text = "Cerrar en su lugar",
                    onClick = { isReplacing = true },
                    modifier = Modifier.fillMaxWidth()
                )

                isTakenByOther -> T4SecondaryButton(
                    text = "Marcar como pagado",
                    onClick = startPayment,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isWorking
                )

                else -> T4PrimaryButton(
                    text = "Marcar como pagado",
                    onClick = startPayment,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isWorking
                )
            }
            if (showsActions) {
                T4SecondaryButton(
                    text = "Rechazar",
                    onClick = {
                        onClearError()
                        onReject()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isWorking
                )
            }
        }
    }
}

@Composable
private fun AccountNumber(number: String?, snackbarHostState: SnackbarHostState) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    if (number.isNullOrBlank()) {
        ActionError("El servidor no mandó el número. Volvé y actualizá la lista.")
        return
    }
    DisposableEffect(Unit) {
        onDispose {
            // Girar el teléfono también pasa por acá, y ahí el número todavía hace falta.
            if (activity?.isChangingConfigurations != true) forgetCopiedAccountNumber(context)
        }
    }
    T4InfoRow(label = "Número de cuenta", stacked = true) {
        Text(
            text = groupedAccountNumber(number),
            // Cifra por cifra: como un solo número, TalkBack leería millones.
            modifier = Modifier.semantics {
                contentDescription = number.toList().joinToString(" ")
            },
            style = T4AmountStyles.medium,
            color = T4Text
        )
    }
    T4SecondaryButton(
        text = "Copiar número",
        onClick = {
            copyAccountNumber(context, number)
            // Desde Android 13 el teléfono ya avisa que se copió.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                scope.launch { snackbarHostState.showSnackbar("Copiaste el número de cuenta.") }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = Icons.Filled.ContentCopy
    )
    SupportingText("Se borra de lo copiado cuando salís de esta pantalla.")
}

@Composable
private fun ConfirmPaymentDialog(
    withdrawal: AdminWithdrawalDto,
    isWorking: Boolean,
    error: String?,
    onConfirm: (reference: String) -> Unit,
    onDismiss: () -> Unit
) {
    var reference by remember { mutableStateOf("") }
    var isMissing by remember { mutableStateOf(false) }
    ActionDialog(
        title = "¿Ya hiciste la transferencia?",
        confirmLabel = "Marcar como pagado",
        onConfirm = {
            isMissing = reference.isBlank()
            if (!isMissing) onConfirm(reference)
        },
        onDismiss = onDismiss,
        modifier = Modifier.imePadding(),
        loading = isWorking,
        loadingLabel = "Guardando…",
        error = error
    ) {
        transferWarning(withdrawal.esPrueba)?.let {
            Text(
                text = it.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        T4InfoRow(label = withdrawal.personName) { T4Amount(withdrawal.monto) }
        DialogText("Esto no mueve dinero: le avisa a la persona que ya le pagaste.")
        T4TextField(
            value = reference,
            onValueChange = {
                reference = it
                isMissing = false
            },
            label = "Referencia del banco",
            helper = "La persona la va a ver.",
            error = if (isMissing) "Escribí la referencia." else null,
            maxLength = MAX_PAYMENT_REFERENCE_LENGTH
        )
    }
}

private const val MAX_PAYMENT_REFERENCE_LENGTH = 150
