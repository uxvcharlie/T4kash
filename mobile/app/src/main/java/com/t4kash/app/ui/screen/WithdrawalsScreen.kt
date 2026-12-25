package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.WithdrawalDto
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.viewmodel.WithdrawalsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WithdrawalsScreen(
    viewModel: WithdrawalsViewModel,
    onBack: () -> Unit,
    onWalletChanged: () -> Unit
) {
    val state = viewModel.uiState
    val withdrawals = state.withdrawals
    val snackbarHostState = remember { SnackbarHostState() }
    var cancellingId by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { viewModel.load() }
    SnackbarMessage(state.infoMessage, snackbarHostState, viewModel::clearInfo)
    withdrawals?.firstOrNull { it.idRetiro == cancellingId && it.canCancel }?.let { withdrawal ->
        ActionDialog(
            title = "¿Cancelar este retiro?",
            confirmLabel = "Sí, cancelarlo",
            onConfirm = {
                cancellingId = null
                viewModel.cancel(withdrawal, onWalletChanged)
            },
            onDismiss = { cancellingId = null }
        ) {
            T4InfoRow(label = "Vuelve a tu saldo") { T4Amount(withdrawal.monto) }
            DialogText("No se hace la transferencia. Después podés pedir otro retiro.")
        }
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Mis retiros",
                onBack = onBack,
                actions = {
                    IconButton(onClick = viewModel::load, enabled = !state.isLoading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar retiros")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (withdrawals == null && state.loadError == null && !state.isUnsupported) {
            T4LoadingState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                message = "Cargando tus retiros…"
            )
            return@Scaffold
        }
        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = viewModel::load,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(T4Spacing.md),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                state.cancelError?.let { item(key = "error-cancelar") { InlineError(it) } }
                state.loadError?.let { error ->
                    item(key = "error") {
                        // Con la lista a la vista, el aviso no la tapa.
                        if (withdrawals == null) {
                            ConnectionErrorState(message = error, onRetry = viewModel::load)
                        } else {
                            InlineError(error)
                        }
                    }
                }
                if (withdrawals.isNullOrEmpty() && state.loadError == null) {
                    item(key = "vacio") {
                        EmptyState(
                            title = "Todavía no pediste retiros",
                            message = "Cuando pidas uno, acá ves en qué va y la referencia del " +
                                "banco.",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong
                        )
                    }
                }
                items(withdrawals.orEmpty(), key = { "retiro-${it.idRetiro}" }) { withdrawal ->
                    WithdrawalHistoryCard(
                        withdrawal = withdrawal,
                        isCancelling = state.cancellingId == withdrawal.idRetiro,
                        onCancel = { cancellingId = withdrawal.idRetiro }
                    )
                }
                if (state.hasMore) {
                    item(key = "mas") {
                        T4SecondaryButton(
                            text = "Ver más",
                            onClick = viewModel::loadMore,
                            modifier = Modifier.fillMaxWidth(),
                            loading = state.isLoadingMore,
                            loadingText = "Cargando…"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WithdrawalHistoryCard(
    withdrawal: WithdrawalDto,
    isCancelling: Boolean,
    onCancel: () -> Unit
) {
    SectionCard {
        WithdrawalSummary(withdrawal)
        if (withdrawal.canCancel) {
            T4SecondaryButton(
                text = "Cancelar retiro",
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
                loading = isCancelling,
                loadingText = "Cancelando…"
            )
        }
    }
}
