package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4PasswordField
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.viewmodel.DeleteAccountViewModel

@Composable
fun DeleteAccountScreen(
    viewModel: DeleteAccountViewModel,
    onBack: () -> Unit,
    onOpenWallet: () -> Unit,
    onDeleted: () -> Unit
) {
    val state = viewModel.uiState
    var password by remember { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }

    if (confirming) {
        ActionDialog(
            title = "¿Eliminar tu cuenta para siempre?",
            confirmLabel = "Eliminar cuenta",
            onConfirm = {
                confirming = false
                viewModel.delete(password, onDeleted)
            },
            onDismiss = { confirming = false }
        ) {
            DialogText("No se puede deshacer. Vas a salir de la app en este momento.")
        }
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Eliminar cuenta",
                onBack = { if (!state.isDeleting) onBack() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            state.pendingReason?.let { reason ->
                PendingReason(reason)
                if (isAboutBalance(reason)) {
                    T4SecondaryButton(
                        text = "Ir a la Billetera",
                        onClick = onOpenWallet,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            AccountCard(title = "Qué se borra") {
                Points(
                    Icons.Filled.DeleteOutline,
                    "Tu nombre, correo, usuario, cuenta bancaria y verificación de identidad.",
                    "Tus archivos personales, avisos, conexiones y lo que guardaste.",
                    "Tus publicaciones y postulaciones abiertas se cancelan."
                )
            }
            AccountCard(title = "Qué se conserva") {
                Points(
                    Icons.Filled.Lock,
                    "Los pagos, los retiros y los trabajos terminados, sin tu nombre. Son parte " +
                        "de las cuentas de la otra persona y del registro del dinero que se movió.",
                    "Los mensajes y las calificaciones de esos trabajos, sin tu nombre."
                )
            }
            T4PasswordField(
                value = password,
                onValueChange = {
                    password = it
                    viewModel.clearFeedback()
                },
                helper = "La pedimos para confirmar que sos vos.",
                error = state.passwordError,
                enabled = !state.isDeleting
            )
            state.error?.let { InlineError(it) }
            T4PrimaryButton(
                text = "Eliminar mi cuenta",
                onClick = {
                    // Con el campo vacío no hay nada que confirmar: muestra el error.
                    if (password.isEmpty()) viewModel.delete(password, onDeleted)
                    else confirming = true
                },
                modifier = Modifier.fillMaxWidth(),
                loading = state.isDeleting,
                loadingText = "Eliminando…"
            )
        }
    }
}

/**
 * El servidor contesta 409 por varios motivos y solo los distingue por el texto. Los de
 * saldo y retiros se resuelven en la billetera.
 */
internal fun isAboutBalance(reason: String): Boolean =
    listOf("saldo", "retiro", "billetera").any { reason.contains(it, ignoreCase = true) }

/** Lo que hay que resolver antes de poder eliminar la cuenta, como lo explica el servidor. */
@Composable
private fun PendingReason(reason: String) {
    AccountCard {
        Row(
            modifier = Modifier
                .padding(T4Spacing.md)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = T4Danger)
            Column(verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)) {
                Text(
                    text = "Todavía no podés eliminar tu cuenta",
                    style = MaterialTheme.typography.titleSmall,
                    color = T4Text
                )
                Text(text = reason, style = MaterialTheme.typography.bodyLarge, color = T4Text)
            }
        }
    }
}

@Composable
private fun Points(icon: ImageVector, vararg points: String) {
    Column(
        modifier = Modifier.padding(T4Spacing.md),
        verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
    ) {
        points.forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = T4Primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = point,
                    style = MaterialTheme.typography.bodyMedium,
                    color = T4Text,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
