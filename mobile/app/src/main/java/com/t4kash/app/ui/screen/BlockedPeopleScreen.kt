package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.PeopleSafetyViewModel

/** Personas bloqueadas, para poder desbloquearlas. */
@Composable
fun BlockedPeopleScreen(
    viewModel: PeopleSafetyViewModel,
    onBack: () -> Unit,
    onUnblocked: () -> Unit
) {
    val state = viewModel.uiState
    val snackbarHostState = remember { SnackbarHostState() }
    var unblocking by remember { mutableStateOf<SafetyTarget?>(null) }

    LaunchedEffect(Unit) { viewModel.loadBlocked(force = true) }
    SnackbarMessage(state.infoMessage, snackbarHostState, viewModel::clearInfo)
    unblocking?.let { target ->
        UnblockDialog(target, viewModel, onChanged = onUnblocked) {
            unblocking = null
            viewModel.clearActionError()
        }
    }

    Scaffold(
        containerColor = T4Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { T4TopBar(title = "Personas bloqueadas", onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            val blocked = state.blocked
            when {
                blocked == null && state.loadError != null -> item {
                    ConnectionErrorState(
                        message = state.loadError,
                        onRetry = { viewModel.loadBlocked(force = true) }
                    )
                }

                blocked == null -> item { T4LoadingState() }
                blocked.isEmpty() -> item {
                    EmptyState(
                        title = "No bloqueaste a nadie",
                        message = "Podés bloquear a alguien desde su perfil o desde el chat.",
                        icon = Icons.Filled.Block
                    )
                }

                else -> items(blocked, key = { it.idUsuario }) { person ->
                    BlockedPerson(person) {
                        unblocking = SafetyTarget(person.idUsuario, person.nombreCompleto)
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedPerson(person: PublicIdentityDto, onUnblock: () -> Unit) {
    AccountCard {
        Column(modifier = Modifier.padding(T4Spacing.sm)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                T4Avatar(name = person.nombreCompleto)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = person.nombreCompleto,
                        style = MaterialTheme.typography.titleSmall,
                        color = T4Text
                    )
                    Text(
                        text = "@${person.nombreUsuario}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = T4TextMuted
                    )
                }
            }
            TextButton(
                onClick = onUnblock,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = T4Size.touchTarget)
                    .semantics { contentDescription = "Desbloquear a ${person.nombreCompleto}" }
            ) {
                Text("Desbloquear")
            }
        }
    }
}
