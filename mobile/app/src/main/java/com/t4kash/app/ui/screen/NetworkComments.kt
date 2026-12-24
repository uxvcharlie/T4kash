package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.model.NetworkCommentDto
import com.t4kash.app.ui.relativeTime
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4PrimaryContainer
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4SurfaceVariant
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.NetworkViewModel

/** Hoja de comentarios de la publicación abierta. No muestra nada si no hay ninguna. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NetworkCommentsSheet(viewModel: NetworkViewModel, onOpenProfile: (String) -> Unit) {
    val state = viewModel.uiState
    val post = state.activeCommentsPost ?: return
    var draft by rememberSaveable(post.idPublicacion) { mutableStateOf("") }
    var replyingTo by remember(post.idPublicacion) { mutableStateOf<NetworkCommentDto?>(null) }
    var editing by remember(post.idPublicacion) { mutableStateOf<NetworkCommentDto?>(null) }
    var deleting by remember(post.idPublicacion) { mutableStateOf<NetworkCommentDto?>(null) }

    fun reset() {
        draft = ""
        editing = null
        replyingTo = null
    }

    deleting?.let { comment ->
        ActionDialog(
            title = "¿Eliminar tu comentario?",
            confirmLabel = "Eliminar",
            onConfirm = {
                deleting = null
                if (editing?.idComentario == comment.idComentario) reset()
                viewModel.deleteComment(comment)
            },
            onDismiss = { deleting = null }
        ) {
            DialogText("Nadie lo va a poder leer más. Las respuestas que recibió se mantienen.")
        }
    }

    ModalBottomSheet(
        onDismissRequest = viewModel::closeComments,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = T4Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .imePadding()
        ) {
            Text(
                text = "Comentarios",
                style = MaterialTheme.typography.headlineSmall,
                color = T4Text,
                modifier = Modifier
                    .padding(horizontal = T4Spacing.md, vertical = T4Spacing.xs)
                    .semantics { heading() }
            )
            HorizontalDivider(color = T4Border)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(T4Spacing.md),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                when {
                    state.isLoadingComments -> item {
                        T4LoadingState(message = "Cargando comentarios…")
                    }

                    state.comments.isEmpty() && state.commentsError != null -> item {
                        ConnectionErrorState(
                            message = state.commentsError,
                            onRetry = { viewModel.openComments(post) }
                        )
                    }

                    state.comments.isEmpty() -> item {
                        EmptyState(
                            title = "Todavía no hay comentarios",
                            message = "Escribí el primero.",
                            icon = Icons.Filled.ChatBubbleOutline
                        )
                    }

                    else -> items(state.comments, key = { it.idComentario }) { comment ->
                        CommentRow(
                            comment = comment,
                            onReply = {
                                reset()
                                replyingTo = comment
                            },
                            onEdit = {
                                reset()
                                editing = comment
                                draft = comment.contenido
                            },
                            onDelete = { deleting = comment },
                            onOpenProfile = onOpenProfile
                        )
                    }
                }
            }
            state.commentsError?.takeIf { state.comments.isNotEmpty() }?.let {
                InlineError(it, Modifier.padding(horizontal = T4Spacing.md))
            }
            (editing ?: replyingTo)?.let { target ->
                ComposerContext(
                    text = if (editing != null) {
                        "Estás editando tu comentario"
                    } else {
                        "Respondés a ${target.autor.nombreCompleto}"
                    },
                    onCancel = ::reset
                )
            }
            CommentComposer(
                draft = draft,
                onDraftChange = { draft = it },
                isSubmitting = state.isSubmittingComment,
                onSend = {
                    val edited = editing
                    if (edited != null) {
                        viewModel.updateComment(edited.idComentario, draft, ::reset)
                    } else {
                        viewModel.submitComment(draft, replyingTo?.idComentario, ::reset)
                    }
                }
            )
        }
    }
}

@Composable
private fun ComposerContext(text: String, onCancel: () -> Unit) {
    Surface(color = T4PrimaryContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = T4Spacing.md, end = T4Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = T4PrimaryDark
            )
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = T4Size.touchTarget)
            ) {
                Text("Cancelar")
            }
        }
    }
}

@Composable
private fun CommentComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    isSubmitting: Boolean,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = T4Spacing.sm, vertical = T4Spacing.xs),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { onDraftChange(it.take(MAX_COMMENT_LENGTH)) },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Escribí un comentario") },
            shape = MaterialTheme.shapes.extraLarge,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            maxLines = 4
        )
        IconButton(
            onClick = onSend,
            enabled = draft.isNotBlank() && !isSubmitting,
            modifier = Modifier
                .padding(vertical = T4Spacing.xxs)
                .size(T4Size.touchTarget),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = T4Primary,
                contentColor = Color.White,
                disabledContainerColor = T4SurfaceVariant,
                disabledContentColor = T4TextMuted
            )
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Enviar comentario"
                )
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: NetworkCommentDto,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenProfile: (String) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (comment.idComentarioPadre != null) T4Spacing.xl else 0.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AuthorRow(
                author = comment.autor,
                detail = relativeTime(comment.fechaComentario) +
                    if (comment.fechaEdicion != null) " · editado" else "",
                onClick = { onOpenProfile(comment.autor.nombreUsuario) },
                modifier = Modifier.weight(1f)
            )
            if (comment.propio) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Opciones de tu comentario"
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Editar") },
                            onClick = {
                                showMenu = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar", color = T4Danger) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
        Surface(
            shape = MaterialTheme.shapes.small,
            color = T4SurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = comment.contenido,
                style = MaterialTheme.typography.bodyLarge,
                color = T4Text,
                modifier = Modifier.padding(T4Spacing.sm)
            )
        }
        TextButton(onClick = onReply, modifier = Modifier.heightIn(min = T4Size.touchTarget)) {
            Text("Responder")
        }
    }
}

private const val MAX_COMMENT_LENGTH = 2000
