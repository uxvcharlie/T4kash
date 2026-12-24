package com.t4kash.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.StatusChip
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.model.NetworkPostDto
import com.t4kash.app.ui.model.PublicIdentityDto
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

/** Lo que se puede hacer con una publicación, igual en la lista y en su propia pantalla. */
internal data class NetworkPostActions(
    val onOpenProfile: (String) -> Unit,
    val onOpenPost: (Int) -> Unit,
    val onReact: (NetworkPostDto, String) -> Unit,
    val onComments: (NetworkPostDto) -> Unit,
    val onShare: (NetworkPostDto) -> Unit,
    val onSave: (NetworkPostDto) -> Unit,
    val onEdit: (NetworkPostDto) -> Unit,
    val onDelete: (NetworkPostDto) -> Unit
)

@Composable
internal fun NetworkPostCard(
    post: NetworkPostDto,
    originalPost: NetworkPostDto?,
    isBusy: Boolean,
    actions: NetworkPostActions,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = T4Surface),
        border = BorderStroke(1.dp, T4Border)
    ) {
        Row(
            modifier = Modifier.padding(
                start = T4Spacing.md,
                top = T4Spacing.sm,
                end = T4Spacing.xs
            ),
            verticalAlignment = Alignment.Top
        ) {
            AuthorRow(
                author = post.autor,
                detail = listOfNotNull(
                    relativeTime(post.fechaPublicacion),
                    visibilityLabel(post.visibilidad),
                    "editada".takeIf { post.fechaEdicion != null }
                ).joinToString(" · "),
                onClick = { actions.onOpenProfile(post.autor.nombreUsuario) },
                modifier = Modifier.weight(1f)
            )
            if (post.propia) {
                OwnPostMenu(
                    canEdit = !post.isShare,
                    enabled = !isBusy,
                    onEdit = { actions.onEdit(post) },
                    onDelete = { actions.onDelete(post) }
                )
            }
        }
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            // "Publicación" no agrega nada: solo se nombra lo que es otra cosa.
            if (!post.tipoPublicacion.equals("TEXTO", ignoreCase = true)) {
                StatusChip(
                    text = postKindLabel(post.tipoPublicacion),
                    containerColor = T4PrimaryContainer,
                    contentColor = T4PrimaryDark
                )
            }
            post.contenido?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, style = MaterialTheme.typography.bodyLarge, color = T4Text)
            }
            post.idPublicacionOrigen?.let { sourceId ->
                SharedPost(original = originalPost, onClick = { actions.onOpenPost(sourceId) })
            }
        }
        HorizontalDivider(color = T4Border)
        PostActions(post = post, isBusy = isBusy, actions = actions)
        if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

private val NetworkPostDto.isShare: Boolean
    get() = tipoPublicacion.equals("COMPARTIDA", ignoreCase = true)

/** Avatar, nombre y un dato de quien escribió. Se toca para abrir su perfil. */
@Composable
internal fun AuthorRow(
    author: PublicIdentityDto,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = "Abrir perfil", onClick = onClick)
            .heightIn(min = T4Size.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T4Avatar(name = author.nombreCompleto, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(T4Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = author.nombreCompleto,
                    style = MaterialTheme.typography.titleSmall,
                    color = T4Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (author.estudianteVerificado) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Estudiante verificado",
                        tint = T4Primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = T4TextMuted
            )
        }
    }
}

@Composable
private fun OwnPostMenu(
    canEdit: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, enabled = enabled) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Opciones de tu publicación")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (canEdit) {
                DropdownMenuItem(
                    text = { Text("Editar") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onEdit()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Eliminar", color = T4Danger) },
                leadingIcon = {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = T4Danger)
                },
                onClick = {
                    expanded = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun SharedPost(original: NetworkPostDto?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = T4SurfaceVariant
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = T4Size.touchTarget)
                .padding(T4Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
        ) {
            original?.let {
                Text(
                    text = it.autor.nombreCompleto,
                    style = MaterialTheme.typography.titleSmall,
                    color = T4Text
                )
                Text(
                    text = it.contenido.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = T4TextMuted,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Ver la publicación original",
                style = MaterialTheme.typography.labelLarge,
                color = T4PrimaryDark
            )
        }
    }
}

@Composable
private fun PostActions(post: NetworkPostDto, isBusy: Boolean, actions: NetworkPostActions) {
    var showReactions by remember { mutableStateOf(false) }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = T4Spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box {
            PostAction(
                icon = post.miReaccion?.let(::reactionIcon) ?: Icons.Filled.FavoriteBorder,
                count = post.totalReacciones,
                description = reactionsDescription(post.totalReacciones, post.miReaccion),
                selected = post.miReaccion != null,
                enabled = !isBusy,
                onClick = { showReactions = true }
            )
            DropdownMenu(
                expanded = showReactions,
                onDismissRequest = { showReactions = false }
            ) {
                networkReactions.forEach { reaction ->
                    val isMine = reaction.code == post.miReaccion
                    DropdownMenuItem(
                        text = {
                            Text(if (isMine) "Quitar ${reaction.label}" else reaction.label)
                        },
                        leadingIcon = {
                            Icon(reactionIcon(reaction.code), contentDescription = null)
                        },
                        onClick = {
                            showReactions = false
                            actions.onReact(post, reaction.code)
                        }
                    )
                }
            }
        }
        if (post.permiteComentarios) {
            PostAction(
                icon = Icons.Filled.ChatBubbleOutline,
                count = post.totalComentarios,
                description = commentsDescription(post.totalComentarios),
                onClick = { actions.onComments(post) }
            )
        }
        PostAction(
            icon = Icons.Filled.Share,
            count = post.totalCompartidas,
            description = "Compartir en la red. " +
                if (post.totalCompartidas == 1L) "1 vez" else "${post.totalCompartidas} veces",
            enabled = !isBusy,
            onClick = { actions.onShare(post) }
        )
        PostAction(
            icon = if (post.guardada) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
            count = 0,
            description = if (post.guardada) "Quitar de guardadas" else "Guardar",
            selected = post.guardada,
            enabled = !isBusy,
            onClick = { actions.onSave(post) }
        )
    }
}

@Composable
private fun PostAction(
    icon: ImageVector,
    count: Long,
    description: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val color = if (selected) T4Primary else T4TextMuted
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                if (enabled) onClick { onClick(); true } else disabled()
            }
            .heightIn(min = T4Size.touchTarget)
            .widthIn(min = T4Size.touchTarget)
            .padding(horizontal = T4Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(
            T4Spacing.xs,
            Alignment.CenterHorizontally
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = color
            )
        }
    }
}

private fun reactionIcon(reaction: String): ImageVector = when (reaction) {
    "CELEBRAR" -> Icons.Filled.Celebration
    "INTERESA" -> Icons.Filled.Interests
    "APOYO" -> Icons.Filled.ThumbUp
    else -> Icons.Filled.Favorite
}
