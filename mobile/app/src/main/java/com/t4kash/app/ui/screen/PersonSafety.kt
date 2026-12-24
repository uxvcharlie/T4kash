package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.viewmodel.PeopleSafetyViewModel

internal data class SafetyTarget(val userId: Int, val name: String)

private enum class SafetyDialog { BLOCK, UNBLOCK, REPORT }

/** Menú para bloquear o reportar a una persona. [onChanged] avisa que cambió el bloqueo. */
@Composable
internal fun PersonSafetyMenu(
    target: SafetyTarget,
    viewModel: PeopleSafetyViewModel,
    onChanged: () -> Unit,
    onOpenProfile: (() -> Unit)? = null
) {
    val state = viewModel.uiState
    var expanded by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<SafetyDialog?>(null) }
    val isBlocked = state.isBlocked(target.userId)
    val close = {
        dialog = null
        viewModel.clearActionError()
    }

    LaunchedEffect(target.userId) { viewModel.loadBlocked() }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Opciones de ${target.name}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            onOpenProfile?.let {
                DropdownMenuItem(
                    text = { Text("Ver perfil") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    onClick = {
                        expanded = false
                        it()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Reportar") },
                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                onClick = {
                    expanded = false
                    dialog = SafetyDialog.REPORT
                }
            )
            DropdownMenuItem(
                text = { Text(if (isBlocked) "Desbloquear" else "Bloquear") },
                leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                onClick = {
                    expanded = false
                    dialog = if (isBlocked) SafetyDialog.UNBLOCK else SafetyDialog.BLOCK
                }
            )
        }
    }
    when (dialog) {
        SafetyDialog.BLOCK -> BlockDialog(
            name = target.name,
            isSubmitting = state.isSubmitting,
            error = state.actionError,
            onConfirm = {
                viewModel.block(target.userId, target.name) {
                    close()
                    onChanged()
                }
            },
            onDismiss = close
        )

        SafetyDialog.UNBLOCK -> UnblockDialog(target, viewModel, onChanged, close)
        SafetyDialog.REPORT -> ReportPersonDialog(
            name = target.name,
            isSubmitting = state.isSubmitting,
            error = state.actionError,
            onConfirm = { category, description ->
                viewModel.report(target.userId, category, description, close)
            },
            onDismiss = close
        )

        null -> Unit
    }
}

@Composable
private fun BlockDialog(
    name: String,
    isSubmitting: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ActionDialog(
        title = "¿Bloquear a $name?",
        confirmLabel = "Bloquear",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        loading = isSubmitting,
        loadingLabel = "Bloqueando…",
        error = error
    ) {
        DialogText("Ninguno va a ver las publicaciones ni los comentarios del otro.")
        DialogText("Tampoco van a poder postularse a las oportunidades del otro.")
        DialogText("Si ya tienen un trabajo en curso, el trabajo y su chat siguen hasta terminar.")
        DialogText("No le avisamos. Podés desbloquear cuando querás desde Ajustes.")
    }
}

@Composable
internal fun UnblockDialog(
    target: SafetyTarget,
    viewModel: PeopleSafetyViewModel,
    onChanged: () -> Unit,
    onClose: () -> Unit
) {
    val state = viewModel.uiState
    ActionDialog(
        title = "¿Desbloquear a ${target.name}?",
        confirmLabel = "Desbloquear",
        onConfirm = {
            viewModel.unblock(target.userId, target.name) {
                onClose()
                onChanged()
            }
        },
        onDismiss = onClose,
        loading = state.isSubmitting,
        loadingLabel = "Desbloqueando…",
        error = state.actionError
    ) {
        DialogText("Van a volver a ver lo que publica el otro y a poder trabajar juntos.")
    }
}

@Composable
private fun ReportPersonDialog(
    name: String,
    isSubmitting: Boolean,
    error: String?,
    onConfirm: (category: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    var category by remember { mutableStateOf<String?>(null) }
    var description by remember { mutableStateOf("") }
    var missingCategory by remember { mutableStateOf(false) }
    ActionDialog(
        title = "Reportar a $name",
        confirmLabel = "Enviar reporte",
        onConfirm = {
            val chosen = category
            missingCategory = chosen == null
            if (chosen != null) onConfirm(chosen, description)
        },
        onDismiss = onDismiss,
        loading = isSubmitting,
        loadingLabel = "Enviando…",
        error = if (missingCategory) "Elegí un motivo." else error
    ) {
        DialogText("Lo revisa el equipo de T4KASH. No le decimos quién lo reportó.")
        Column(modifier = Modifier.selectableGroup()) {
            personReportCategories.forEach { option ->
                CategoryOption(option.label, selected = option.code == category) {
                    category = option.code
                    missingCategory = false
                }
            }
        }
        T4TextField(
            value = description,
            onValueChange = { description = it },
            label = "Contanos qué pasó (opcional)",
            maxLength = MAX_DESCRIPTION_LENGTH,
            singleLine = false,
            minLines = 3,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        )
    }
}

@Composable
private fun CategoryOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = T4Size.touchTarget),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = T4Text,
            modifier = Modifier.padding(start = T4Spacing.sm)
        )
    }
}

private const val MAX_DESCRIPTION_LENGTH = 700
