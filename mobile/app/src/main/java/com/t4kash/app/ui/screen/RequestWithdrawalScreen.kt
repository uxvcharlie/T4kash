package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.theme.T4AmountStyles
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.viewmodel.IdentityVerificationViewModel
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel
import com.t4kash.app.ui.viewmodel.WithdrawalsUiState
import com.t4kash.app.ui.viewmodel.WithdrawalsViewModel

@Composable
fun RequestWithdrawalScreen(
    walletViewModel: MarketplaceViewModel,
    withdrawalsViewModel: WithdrawalsViewModel,
    identityViewModel: IdentityVerificationViewModel,
    onBack: () -> Unit,
    onRequested: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenWithdrawals: () -> Unit,
    onVerifyIdentity: () -> Unit
) {
    val wallet = walletViewModel.uiState.wallet
    val state = withdrawalsViewModel.uiState
    val identity = identityViewModel.uiState
    val reload = {
        walletViewModel.loadWallet(force = true)
        withdrawalsViewModel.load()
    }

    LaunchedEffect(Unit) {
        withdrawalsViewModel.clearRequestError()
        // Se entra con todo cargado, salvo que Android haya cerrado la app en el medio.
        if (wallet == null || state.withdrawals == null) reload()
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Pedir un retiro",
                onBack = { if (!state.isRequesting) onBack() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            if (wallet == null) {
                walletViewModel.uiState.walletError?.let {
                    ConnectionErrorState(message = it, onRetry = reload)
                } ?: T4LoadingState(message = "Cargando tu saldo…")
                return@Column
            }
            val step = withdrawalStep(
                wallet,
                state,
                identity.status?.verificada,
                identity.isLoading
            )
            when {
                // Mientras se manda, el formulario se queda quieto.
                step is WithdrawalStep.Ready || state.isRequesting -> RequestForm(
                    wallet = wallet,
                    state = state,
                    onlyFullBalance = (step as? WithdrawalStep.Ready)?.onlyFullBalance == true,
                    onRequest = { amount ->
                        withdrawalsViewModel.request(
                            amount = amount,
                            onChanged = { walletViewModel.loadWallet(force = true) },
                            onRequested = onRequested
                        )
                    },
                    onEdit = withdrawalsViewModel::clearRequestError,
                    onOpenAccount = onOpenAccount,
                    onVerifyIdentity = onVerifyIdentity
                )

                step == WithdrawalStep.Unavailable -> EmptyState(
                    title = "Todavía no se puede retirar",
                    message = "Tu saldo queda guardado en tu cuenta de T4KASH.",
                    actionLabel = "Volver",
                    onAction = onBack
                )

                else -> {
                    state.requestError?.let { InlineError(it) }
                    WithdrawalCard(
                        step = step,
                        minimum = wallet.minimumWithdrawal,
                        isLoading = state.isLoading,
                        actions = WithdrawalActions(
                            onWithdraw = {},
                            onVerifyIdentity = onVerifyIdentity,
                            onOpenAccount = onOpenAccount,
                            onOpenWithdrawals = onOpenWithdrawals,
                            onRetry = reload
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.RequestForm(
    wallet: WalletDto,
    state: WithdrawalsUiState,
    onlyFullBalance: Boolean,
    onRequest: (Double) -> Unit,
    onEdit: () -> Unit,
    onOpenAccount: () -> Unit,
    onVerifyIdentity: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val available = wallet.balanceDisponible
    val minimum = wallet.minimumWithdrawal
    val everything = amountText(available)
    var typed by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    var isConfirming by rememberSaveable { mutableStateOf(false) }
    val text = if (onlyFullBalance) everything else typed
    val error = withdrawalAmountError(text, available, minimum)

    fun submit() {
        focusManager.clearFocus()
        showError = error != null
        isConfirming = error == null
    }

    val amount = parseAmount(text)
    if (isConfirming && error == null && amount != null) {
        ConfirmRequestDialog(
            amount = amount,
            state = state,
            isTest = wallet.saldoDePrueba == true,
            onConfirm = {
                isConfirming = false
                onRequest(amount)
            },
            onDismiss = { isConfirming = false }
        )
    }

    if (wallet.saldoDePrueba == true) TestBalanceNotice()
    SectionCard {
        T4InfoRow(label = "Tenés disponible") {
            T4Amount(available, style = T4AmountStyles.medium)
        }
        T4TextField(
            value = text,
            onValueChange = {
                typed = it
                showError = false
                onEdit()
            },
            label = "Monto a retirar",
            helper = if (onlyFullBalance) {
                "Tu saldo no pasa del mínimo de ${formatNioCurrency(minimum)}: se retira completo."
            } else {
                "Mínimo ${formatNioCurrency(minimum)}. Máximo ${formatNioCurrency(available)}."
            },
            error = error.takeIf { showError },
            enabled = !state.isRequesting,
            readOnly = onlyFullBalance,
            trailingIcon = if (onlyFullBalance) {
                null
            } else {
                {
                    TextButton(
                        onClick = {
                            typed = everything
                            showError = false
                            onEdit()
                        },
                        modifier = Modifier.semantics {
                            contentDescription = "Retirar todo tu saldo"
                        },
                        enabled = !state.isRequesting
                    ) {
                        Text("Todo")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submit() })
        )
        T4InfoRow(
            label = "Lo mandamos a",
            value = state.account?.summary.orEmpty(),
            stacked = true
        )
        TextButton(onClick = onOpenAccount, enabled = !state.isRequesting) {
            Text("Usar otra cuenta")
        }
    }
    state.requestError?.let { InlineError(it) }
    if (state.needsIdentity) {
        T4PrimaryButton(
            text = "Verificar mi identidad",
            onClick = onVerifyIdentity,
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        T4PrimaryButton(
            text = "Pedir retiro",
            onClick = ::submit,
            modifier = Modifier.fillMaxWidth(),
            loading = state.isRequesting,
            loadingText = if (state.uncertainRequest == null) {
                "Mandando tu solicitud…"
            } else {
                "Consultando si llegó…"
            }
        )
    }
}

@Composable
private fun ConfirmRequestDialog(
    amount: Double,
    state: WithdrawalsUiState,
    isTest: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val account = state.account
    ActionDialog(
        title = "¿Pedir este retiro?",
        confirmLabel = "Sí, pedirlo",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    ) {
        T4InfoRow(label = "Monto") { T4Amount(amount) }
        T4InfoRow(label = "Banco", value = bankName(account?.nombreBanco, account?.banco))
        T4InfoRow(label = "Termina en", value = account?.ultimosCuatro.orEmpty())
        if (isTest) {
            DialogText("Es saldo de prueba: no va a llegar dinero real a tu banco.")
        } else {
            DialogText("Revisá que sea tu cuenta: ahí te hacemos la transferencia.")
        }
        DialogText("El monto queda apartado de tu saldo hasta que se pague o lo canceles.")
    }
}
