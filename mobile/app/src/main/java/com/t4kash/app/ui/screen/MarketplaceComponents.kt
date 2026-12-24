package com.t4kash.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.components.T4ErrorState
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4OfflineState
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.modalityLabel
import com.t4kash.app.ui.components.t4CategoryColors
import com.t4kash.app.ui.model.CategoryDto
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.session.SessionUser
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

@Composable
internal fun HomeTopBar(
    user: SessionUser?,
    unreadNotifications: Int,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(T4Surface)
            .statusBarsPadding()
            .padding(horizontal = T4Spacing.md, vertical = T4Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = user?.firstName?.takeIf { it.isNotBlank() }?.let { "Hola, $it" } ?: "Hola",
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = T4Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = onOpenNotifications) {
            BadgedBox(
                badge = {
                    if (unreadNotifications > 0) {
                        Badge(modifier = Modifier.clearAndSetSemantics { }) {
                            Text(if (unreadNotifications > 99) "99+" else "$unreadNotifications")
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = if (unreadNotifications > 0) {
                        "Notificaciones, $unreadNotifications sin leer"
                    } else {
                        "Notificaciones"
                    },
                    tint = T4TextMuted
                )
            }
        }
        T4Avatar(
            name = user?.firstName,
            modifier = Modifier
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClick = onOpenProfile),
            size = T4Size.touchTarget,
            initials = user?.initials ?: "TK",
            shape = MaterialTheme.shapes.medium,
            contentDescription = "Abrir tu perfil"
        )
    }
}

@Composable
internal fun QuickTasksCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = T4Mint)
    ) {
        Row(
            modifier = Modifier.padding(T4Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = T4MintDark
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tareas rápidas",
                    style = MaterialTheme.typography.titleMedium,
                    color = T4Text
                )
                Text(
                    text = "Trabajos de pocas horas cerca de vos, pagados en efectivo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = T4MintDark
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = T4Text
            )
        }
    }
}

@Composable
internal fun FeedHeader(count: Int, onOpenMap: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when (count) {
                0 -> "Oportunidades"
                1 -> "1 oportunidad"
                else -> "$count oportunidades"
            },
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = T4Text
        )
        TextButton(
            onClick = onOpenMap,
            modifier = Modifier.heightIn(min = T4Size.touchTarget)
        ) {
            Icon(imageVector = Icons.Filled.Map, contentDescription = null)
            Text("Ver mapa", Modifier.padding(start = T4Spacing.xs))
        }
    }
}

@Composable
internal fun CategoryFilters(
    categories: List<CategoryDto>,
    selectedId: Int,
    onSelected: (Int) -> Unit,
    onShowAll: () -> Unit
) {
    // La elegida desde el diálogo va primero: si no, podría quedar escondida.
    val (selected, others) = categories.partition { it.idCategoria == selectedId }
    val visible = selected + others.take(MAX_CATEGORY_CHIPS - selected.size)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
        item(key = 0) {
            T4FilterChip("Todas", selected = selectedId == 0, onClick = { onSelected(0) })
        }
        items(visible, key = { it.idCategoria }) { category ->
            val colors = t4CategoryColors(category.idCategoria)
            T4FilterChip(
                label = category.nombreCategoria,
                selected = selectedId == category.idCategoria,
                onClick = {
                    onSelected(if (selectedId == category.idCategoria) 0 else category.idCategoria)
                },
                containerColor = colors.container,
                contentColor = colors.content
            )
        }
        if (categories.size > visible.size) {
            item(key = "mas") {
                TextButton(
                    onClick = onShowAll,
                    modifier = Modifier.heightIn(min = T4Size.touchTarget)
                ) {
                    Icon(imageVector = Icons.Filled.Category, contentDescription = null)
                    Text("Más categorías", Modifier.padding(start = T4Spacing.xs))
                }
            }
        }
    }
}

@Composable
internal fun OpportunityCard(task: TaskDto, category: String?, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)) {
            Text(
                text = listOfNotNull(
                    category?.takeIf { it.isNotBlank() },
                    modalityLabel(task.modalidad)
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = T4TextMuted
            )
            Text(
                text = task.titulo,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = T4Text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = task.descripcion,
            style = MaterialTheme.typography.bodyMedium,
            color = T4TextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            if (task.presupuesto > 0) {
                T4Amount(task.presupuesto, Modifier.padding(end = T4Spacing.xs))
            } else {
                Text(
                    text = "Precio a convenir",
                    style = MaterialTheme.typography.titleSmall,
                    color = T4Text
                )
            }
            deadlineSummary(task, System.currentTimeMillis())?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = T4TextMuted
                )
            }
        }
    }
}

/** Falló la actualización, pero sigue en pantalla lo que ya se había cargado. */
@Composable
internal fun StaleFeedNotice(message: String, onRetry: () -> Unit) {
    SectionCard(title = "Puede que esta lista no esté al día") {
        ActionError(message)
        T4SecondaryButton(
            text = "Reintentar",
            onClick = onRetry,
            leadingIcon = Icons.Filled.Refresh
        )
    }
}

@Composable
internal fun FeedState(
    status: FeedStatus,
    errorMessage: String?,
    onRetry: () -> Unit,
    onClearFilters: () -> Unit,
    onPublish: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (status) {
        FeedStatus.CONTENT -> Unit
        FeedStatus.LOADING -> T4LoadingState(modifier, "Cargando oportunidades…")
        FeedStatus.WAKING_LOADING -> Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            T4LoadingState(
                message = "El servidor está arrancando. Puede tardar hasta un minuto…"
            )
            T4SecondaryButton(text = "Reintentar", onClick = onRetry)
        }

        FeedStatus.WAKING -> T4ErrorState(
            title = "El servidor está arrancando",
            message = "Esperá unos segundos y volvé a intentar.",
            modifier = modifier,
            icon = Icons.Filled.CloudOff,
            onRetry = onRetry
        )

        FeedStatus.OFFLINE -> T4OfflineState(onRetry = onRetry, modifier = modifier)
        FeedStatus.ERROR -> T4ErrorState(
            title = "No pudimos cargar las oportunidades",
            message = errorMessage ?: "Intentá de nuevo en unos segundos.",
            modifier = modifier,
            onRetry = onRetry
        )

        FeedStatus.EMPTY -> EmptyState(
            title = "Todavía no hay oportunidades",
            message = "Cuando alguien publique una, la vas a ver acá.",
            modifier = modifier,
            action = { T4SecondaryButton(text = "Publicar la primera", onClick = onPublish) }
        )

        FeedStatus.NO_RESULTS -> EmptyState(
            title = "Nada coincide con tu búsqueda",
            message = "Probá con otras palabras u otra categoría.",
            modifier = modifier,
            icon = Icons.Filled.SearchOff,
            action = { T4SecondaryButton(text = "Quitar filtros", onClick = onClearFilters) }
        )
    }
}

private const val MAX_CATEGORY_CHIPS = 6
