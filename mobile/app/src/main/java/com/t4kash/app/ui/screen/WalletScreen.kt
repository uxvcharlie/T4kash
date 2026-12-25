package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.components.paymentMethodLabel
import com.t4kash.app.ui.components.paymentStatusLabel
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.WalletMovementDto
import com.t4kash.app.ui.session.UserSession
import com.t4kash.app.ui.theme.T4AmountStyles
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.IdentityVerificationViewModel
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel
import com.t4kash.app.ui.viewmodel.WithdrawalsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    viewModel: MarketplaceViewModel,
    withdrawalsViewModel: WithdrawalsViewModel,
    identityViewModel: IdentityVerificationViewModel,
    onBack: () -> Unit,
    onOpenJob: (Int) -> Unit,
    onWithdraw: () -> Unit,
    onOpenPayoutAccount: () -> Unit,
    onOpenWithdrawals: () -> Unit,
    onVerifyIdentity: () -> Unit
) {
    val state = viewModel.uiState
    val wallet = state.wallet
    val currentUserId = UserSession.currentUserId
    val withdrawals = withdrawalsViewModel.uiState
    val identity = identityViewModel.uiState
    // Un servidor anterior no tiene esas rutas: no se las pide.
    val supportsWithdrawals = wallet?.supportsWithdrawals == true
    val snackbarHostState = remember { SnackbarHostState() }
    val refresh = {
        viewModel.loadWallet(force = true)
        viewModel.refreshJobs(force = true)
        if (supportsWithdrawals) withdrawalsViewModel.load()
    }
    val actions = WithdrawalActions(
        onWithdraw = onWithdraw,
        onVerifyIdentity = onVerifyIdentity,
        onOpenAccount = onOpenPayoutAccount,
        onOpenWithdrawals = onOpenWithdrawals,
        onRetry = {
            viewModel.loadWallet(force = true)
            withdrawalsViewModel.load()
        }
    )

    LaunchedEffect(Unit) {
        viewModel.loadWallet()
        // De los trabajos sale el título de cada pago.
        viewModel.refreshJobs()
    }
    LaunchedEffect(supportsWithdrawals) {
        if (supportsWithdrawals) withdrawalsViewModel.load()
    }
    SnackbarMessage(
        withdrawals.infoMessage,
        snackbarHostState,
        withdrawalsViewModel::clearInfo
    )

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Billetera",
                subtitle = "Tus pagos y tu saldo",
                onBack = onBack,
                actions = {
                    IconButton(onClick = refresh, enabled = !state.isLoadingWallet) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualizar billetera"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (wallet == null && state.walletError == null) {
            T4LoadingState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                message = "Cargando tu billetera…"
            )
            return@Scaffold
        }
        PullToRefreshBox(
            isRefreshing = state.isLoadingWallet,
            onRefresh = refresh,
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
                state.walletError?.let { error ->
                    item(key = "error") {
                        ConnectionErrorState(message = error, onRetry = refresh)
                    }
                }
                if (wallet == null) return@LazyColumn

                val summary = walletSummary(wallet, currentUserId)
                summary.student?.let { totals ->
                    if (wallet.saldoDePrueba == true) {
                        item(key = "saldo-de-prueba") { TestBalanceNotice() }
                    }
                    item(key = "saldo-estudiante") {
                        StudentBalanceCard(totals, supportsWithdrawals)
                    }
                    val step = withdrawalStep(
                        wallet = wallet,
                        state = withdrawals,
                        identityVerified = identity.status?.verificada,
                        isLoadingIdentity = identity.isLoading
                    )
                    if (step != WithdrawalStep.Unavailable) {
                        item(key = "retirar") {
                            WithdrawalCard(
                                step = step,
                                minimum = wallet.minimumWithdrawal,
                                isLoading = withdrawals.isLoading,
                                actions = actions
                            )
                        }
                        item(key = "accesos-retiros") {
                            WithdrawalLinks(
                                accountDetail = withdrawals.account?.summary
                                    ?: "El banco donde recibís tu dinero",
                                actions = actions
                            )
                        }
                    }
                }
                summary.client?.let { totals ->
                    item(key = "saldo-cliente") { ClientTotalsCard(totals) }
                }
                // Con saldo de prueba ya se avisó arriba.
                if (
                    wallet.pagos.any { it.isTestMode } &&
                    (summary.student == null || wallet.saldoDePrueba != true)
                ) {
                    item(key = "modo-prueba") { TestModeNotice() }
                }

                item(key = "titulo-pagos") { WalletSectionTitle("Pagos por trabajo") }
                if (wallet.pagos.isEmpty()) {
                    item(key = "sin-pagos") {
                        EmptyState(
                            title = "Todavía no hay pagos",
                            message = "Cuando se acepte una postulación, el pago de ese " +
                                "trabajo aparece acá.",
                            icon = Icons.Filled.Payments
                        )
                    }
                }
                items(items = wallet.pagos, key = { "pago-${it.idPago}" }) { payment ->
                    PaymentCard(
                        payment = payment,
                        role = if (payment.idCliente == currentUserId) {
                            JobRole.CLIENT
                        } else {
                            JobRole.STUDENT
                        },
                        title = state.jobs
                            .firstOrNull { it.idTrabajo == payment.idTrabajo }
                            ?.displayTitle
                            ?: "Trabajo #${payment.idTrabajo}",
                        onClick = { onOpenJob(payment.idTrabajo) }
                    )
                }

                if (wallet.disputas.isNotEmpty()) {
                    item(key = "titulo-disputas") { WalletSectionTitle("Disputas") }
                    items(items = wallet.disputas, key = { "disputa-${it.idDisputa}" }) {
                        DisputeCard(it)
                    }
                }
                if (wallet.reembolsos.isNotEmpty()) {
                    item(key = "titulo-reembolsos") { WalletSectionTitle("Reembolsos") }
                    items(items = wallet.reembolsos, key = { "reembolso-${it.idReembolso}" }) {
                        RefundCard(it)
                    }
                }

                item(key = "titulo-movimientos") { WalletSectionTitle("Movimientos") }
                if (wallet.movimientos.isEmpty()) {
                    item(key = "sin-movimientos") {
                        EmptyState(
                            title = "Todavía no hay movimientos",
                            message = "Acá ves cada vez que un pago se protege, se libera o " +
                                "se devuelve.",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong
                        )
                    }
                }
                items(
                    items = wallet.movimientos,
                    key = { "movimiento-${it.idTransaccion}" }
                ) { MovementCard(it) }
            }
        }
    }
}

@Composable
private fun WalletSectionTitle(text: String) {
    SectionTitle(text = text, modifier = Modifier.padding(top = T4Spacing.xs))
}

@Composable
private fun StudentBalanceCard(totals: StudentTotals, supportsWithdrawals: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = T4Primary,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier.padding(T4Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text("Disponible en T4KASH", style = MaterialTheme.typography.titleSmall)
                T4Amount(
                    amount = totals.available,
                    style = T4AmountStyles.large,
                    color = Color.White
                )
            }
            if (totals.inWithdrawal > 0) {
                BalanceRow("En retiro, apartado de tu saldo", totals.inWithdrawal)
            }
            if (totals.withdrawn > 0) BalanceRow("Ya retirado", totals.withdrawn)
            BalanceRow("Retenido hasta que aprueben tu entrega", totals.held)
            BalanceRow("Comisión que se te descontó", totals.commission)
            BalanceRow("Total ganado, con el efectivo", totals.earned)
            if (!supportsWithdrawals) {
                Text(
                    text = "Por ahora no se puede retirar a un banco: el saldo queda guardado " +
                        "en tu cuenta de T4KASH.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun BalanceRow(label: String, amount: Double) {
    T4InfoRow(label = label, labelColor = Color.White) {
        T4Amount(amount = amount, style = T4AmountStyles.small, color = Color.White)
    }
}

@Composable
private fun ClientTotalsCard(totals: ClientTotals) {
    SectionCard(title = "Lo que contrataste") {
        T4InfoRow(label = "Pagaste en total") { T4Amount(totals.paid) }
        T4InfoRow(label = "De eso, sigue protegido") {
            T4Amount(totals.protectedAmount, style = T4AmountStyles.small)
        }
        SupportingText("Lo protegido le llega al estudiante cuando aprobás su entrega.")
    }
}

@Composable
private fun PaymentCard(
    payment: PaymentDto,
    role: JobRole,
    title: String,
    onClick: () -> Unit
) {
    SectionCard(onClick = onClick) {
        T4StatusPill(paymentStatusLabel(payment.estadoPago))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = T4Text
        )
        Text(
            text = (if (role == JobRole.CLIENT) "Lo contrataste" else "Lo hacés vos") +
                " · ${paymentMethodLabel(payment.metodoPago)}",
            style = MaterialTheme.typography.bodyMedium,
            color = T4TextMuted
        )
        val shown = paymentAmount(payment, role)
        T4InfoRow(label = shown.label) { T4Amount(shown.amount) }
        Text(
            text = if (role == JobRole.CLIENT && payment.puedePagar) {
                "Ir a pagar"
            } else {
                "Ver trabajo"
            },
            style = MaterialTheme.typography.labelLarge,
            color = T4PrimaryDark
        )
    }
}

@Composable
private fun MovementCard(movement: WalletMovementDto) {
    val view = movementView(movement)
    SectionCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = view.title,
                style = MaterialTheme.typography.titleSmall,
                color = T4Text
            )
            when (view.direction) {
                MovementDirection.IN -> Row {
                    // TalkBack ya dice que entró por el nombre y el detalle.
                    Text(
                        text = "+ ",
                        modifier = Modifier.clearAndSetSemantics {},
                        style = T4AmountStyles.small,
                        color = T4MintDark
                    )
                    T4Amount(movement.monto, style = T4AmountStyles.small, color = T4MintDark)
                }

                MovementDirection.OUT -> T4Amount(
                    amount = movement.monto,
                    style = T4AmountStyles.small,
                    color = T4Danger,
                    deduction = true
                )

                MovementDirection.NONE -> T4Amount(
                    amount = movement.monto,
                    style = T4AmountStyles.small,
                    color = T4TextMuted
                )
            }
        }
        view.detail?.let { SupportingText(it) }
        Text(
            text = formatApiDateTime(movement.fechaRegistro),
            style = MaterialTheme.typography.bodySmall,
            color = T4TextMuted
        )
    }
}
