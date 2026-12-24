package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.model.NetworkPostDto
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

/** Hoja para crear una publicación o editar [post]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NetworkComposerSheet(
    post: NetworkPostDto?,
    isSubmitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (content: String, type: String, visibility: String, comments: Boolean) -> Unit
) {
    var content by rememberSaveable { mutableStateOf(post?.contenido.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(post?.tipoPublicacion ?: "TEXTO") }
    var visibility by rememberSaveable { mutableStateOf(post?.visibilidad ?: "PUBLICA") }
    var commentsEnabled by rememberSaveable { mutableStateOf(post?.permiteComentarios ?: true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = T4Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = T4Spacing.md)
                .padding(bottom = T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            Text(
                text = if (post == null) "Nueva publicación" else "Editar publicación",
                style = MaterialTheme.typography.headlineSmall,
                color = T4Text,
                modifier = Modifier.semantics { heading() }
            )
            T4TextField(
                value = content,
                onValueChange = { content = it },
                label = "¿Qué querés compartir?",
                maxLength = MAX_POST_LENGTH,
                singleLine = false,
                minLines = 4,
                maxLines = 10,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                )
            )
            OptionChips("Tipo", networkPostKinds, type) { type = it }
            OptionChips("Quién puede verla", networkVisibilities, visibility) { visibility = it }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = commentsEnabled,
                        role = Role.Switch,
                        onValueChange = { commentsEnabled = it }
                    )
                    .heightIn(min = T4Size.touchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                Text(
                    text = "Permitir comentarios",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = T4Text
                )
                Switch(checked = commentsEnabled, onCheckedChange = null)
            }
            error?.let { InlineError(it) }
            T4PrimaryButton(
                text = if (post == null) "Publicar" else "Guardar cambios",
                onClick = { onSubmit(content, type, visibility, commentsEnabled) },
                modifier = Modifier.fillMaxWidth(),
                enabled = content.isNotBlank(),
                loading = isSubmitting,
                loadingText = if (post == null) "Publicando…" else "Guardando…"
            )
        }
    }
}

@Composable
private fun OptionChips(
    title: String,
    options: List<NetworkOption>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = T4TextMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
            options.forEach { option ->
                T4FilterChip(
                    label = option.label,
                    selected = option.code == selected,
                    onClick = { onSelect(option.code) }
                )
            }
        }
    }
}

private const val MAX_POST_LENGTH = 5000
