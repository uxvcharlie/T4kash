package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.IdentityVerificationStatusDto
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.IdentityVerificationViewModel

@Composable
fun IdentityVerificationScreen(
    viewModel: IdentityVerificationViewModel,
    onBack: () -> Unit
) {
    val state = viewModel.uiState
    val uriHandler = LocalUriHandler.current
    var consentAccepted by rememberSaveable { mutableStateOf(false) }
    var waitingForBrowser by rememberSaveable { mutableStateOf(false) }
    var browserMissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.load(force = true) }
    LaunchedEffect(state.verificationUrl) {
        state.verificationUrl?.let { url ->
            browserMissing = runCatching { uriHandler.openUri(url) }.isFailure
            waitingForBrowser = !browserMissing
            viewModel.consumeVerificationUrl()
        }
    }
    LifecycleResumeEffect(Unit) {
        // Vuelve del navegador: el resultado puede estar listo.
        if (waitingForBrowser) {
            waitingForBrowser = false
            viewModel.refresh()
        }
        onPauseOrDispose { }
    }

    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = "Verificación de identidad", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            val status = state.status
            when {
                status != null -> {
                    val action = identityAction(status.estado)
                    IdentityStatusCard(status)
                    if (action != null) IdentityPrivacy()
                    if (action?.needsConsent == true) {
                        ConsentCheckbox(consentAccepted) { consentAccepted = it }
                    }
                    if (browserMissing) InlineError(NO_BROWSER_MESSAGE)
                    state.errorMessage?.let { InlineError(it) }
                    action?.let {
                        T4PrimaryButton(
                            text = it.label,
                            onClick = {
                                browserMissing = false
                                viewModel.start()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !it.needsConsent || consentAccepted,
                            loading = state.isStarting,
                            loadingText = "Abriendo…",
                            leadingIcon = Icons.AutoMirrored.Filled.OpenInNew
                        )
                    }
                    if (status.idVerificacion != null) {
                        T4SecondaryButton(
                            text = "Actualizar estado",
                            onClick = viewModel::refresh,
                            modifier = Modifier.fillMaxWidth(),
                            loading = state.isRefreshing,
                            loadingText = "Consultando…",
                            leadingIcon = Icons.Filled.Refresh
                        )
                    }
                }

                state.errorMessage != null -> ConnectionErrorState(
                    message = state.errorMessage,
                    onRetry = { viewModel.load(force = true) }
                )

                else -> T4LoadingState(message = "Consultando el estado…")
            }
        }
    }
}

@Composable
private fun IdentityStatusCard(status: IdentityVerificationStatusDto) {
    AccountCard {
        Column(
            modifier = Modifier
                .padding(T4Spacing.md)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            T4StatusPill(identityStatusLabel(status.estado))
            Text(
                text = identityMessage(status),
                style = MaterialTheme.typography.bodyLarge,
                color = T4Text
            )
            status.fechaActualizacion?.let {
                Text(
                    text = "Actualizado: ${formatApiDateTime(it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = T4TextMuted
                )
            }
        }
    }
}

@Composable
private fun IdentityPrivacy() {
    AccountCard(title = "Cómo funciona") {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            PrivacyPoint(
                "La hace Didit, en tu navegador",
                "Te va a pedir tu documento y una foto de tu cara en el momento."
            )
            PrivacyPoint(
                "T4KASH no guarda tus fotos",
                "Solo guardamos el resultado, las fechas y un dato cifrado que evita cuentas " +
                    "repetidas. No guardamos el número de tu documento."
            )
            PrivacyPoint(
                "Podés seguir usando la app",
                "Sin verificarte podés explorar, publicar en la red y postularte. Para aceptar " +
                    "trabajos pagados y usar la billetera hace falta."
            )
        }
    }
}

@Composable
private fun PrivacyPoint(title: String, detail: String) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = T4Text)
        Text(text = detail, style = MaterialTheme.typography.bodyMedium, color = T4TextMuted)
    }
}

@Composable
private fun ConsentCheckbox(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = T4Size.touchTarget)
            .padding(vertical = T4Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = "Acepto que Didit procese mi documento y la foto de mi cara para verificar " +
                "mi identidad.",
            style = MaterialTheme.typography.bodyMedium,
            color = T4Text,
            modifier = Modifier.weight(1f)
        )
    }
}

private const val NO_BROWSER_MESSAGE =
    "No encontramos un navegador en este teléfono. Instalá o activá uno y volvé a intentar."
