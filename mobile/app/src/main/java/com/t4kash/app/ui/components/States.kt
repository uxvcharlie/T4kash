package com.t4kash.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4KASHTheme
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

/**
 * Carga de una pantalla o de una sección. Para centrarla en toda la pantalla, pasale
 * `Modifier.fillMaxSize()`. Dentro de un botón, usá el `loading` del botón.
 *
 * Con [compact] queda en una sola fila, para tarjetas y listas.
 */
@Composable
fun T4LoadingState(
    modifier: Modifier = Modifier,
    message: String = "Cargando…",
    compact: Boolean = false
) {
    val announced = modifier.semantics(mergeDescendants = true) {
        liveRegion = LiveRegionMode.Polite
    }
    if (compact) {
        Row(
            modifier = announced.padding(vertical = T4Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = T4TextMuted
            )
        }
    } else {
        Column(
            modifier = announced
                .fillMaxWidth()
                .padding(vertical = T4Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                T4Spacing.sm,
                Alignment.CenterVertically
            )
        ) {
            CircularProgressIndicator()
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = T4TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** No hay nada que mostrar y no es un error. [action] recibe un botón propio. */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Inbox,
    action: (@Composable () -> Unit)? = null
) {
    StateCard(
        icon = icon,
        iconTint = T4Primary,
        title = title,
        message = message,
        modifier = modifier,
        action = action
    )
}

/** Estado vacío con el botón que saca de ahí: "Publicá tu primera tarea". */
@Composable
fun EmptyState(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Inbox
) {
    EmptyState(
        title = title,
        message = message,
        modifier = modifier,
        icon = icon,
        action = { T4PrimaryButton(text = actionLabel, onClick = onAction) }
    )
}

/** Algo falló. Sin [onRetry] no muestra el botón, para errores que no se arreglan repitiendo. */
@Composable
fun T4ErrorState(
    message: String,
    modifier: Modifier = Modifier,
    title: String = "No pudimos cargar la información",
    icon: ImageVector = Icons.Filled.Warning,
    retryLabel: String = "Reintentar",
    onRetry: (() -> Unit)? = null
) {
    StateCard(
        icon = icon,
        iconTint = MaterialTheme.colorScheme.error,
        title = title,
        message = message,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        action = onRetry?.let {
            {
                T4SecondaryButton(
                    text = retryLabel,
                    onClick = it,
                    leadingIcon = Icons.Filled.Refresh
                )
            }
        }
    )
}

/** El teléfono no tiene conexión. Si el que falló fue el servidor, usá [T4ErrorState]. */
@Composable
fun T4OfflineState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = "Revisá tu wifi o tus datos móviles y volvé a intentar."
) {
    T4ErrorState(
        message = message,
        modifier = modifier,
        title = "Sin conexión a internet",
        icon = Icons.Filled.CloudOff,
        onRetry = onRetry
    )
}

/** Forma corta de [T4ErrorState] para cuando falla la carga de una pantalla. */
@Composable
fun ConnectionErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    T4ErrorState(message = message, modifier = modifier, onRetry = onRetry)
}

@Composable
private fun StateCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = T4Surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, T4Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(T4Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(T4Spacing.sm))
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = T4Text
            )
            Spacer(modifier = Modifier.height(T4Spacing.xs))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = T4TextMuted
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(T4Spacing.md))
                action()
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Composable
private fun LoadingStatePreview() {
    T4KASHTheme {
        Column(modifier = Modifier.padding(T4Spacing.md)) {
            T4LoadingState(message = "Cargando oportunidades…")
            T4LoadingState(message = "Procesando el pago…", compact = true)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Composable
private fun EmptyStatePreview() {
    T4KASHTheme {
        EmptyState(
            title = "Todavía no publicaste tareas",
            message = "Contá qué necesitás y recibí postulaciones de estudiantes.",
            actionLabel = "Publicar tarea",
            onAction = {},
            modifier = Modifier.padding(T4Spacing.md)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Composable
private fun ErrorStatesPreview() {
    T4KASHTheme {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            T4ErrorState(
                message = "El servidor tardó demasiado en responder.",
                onRetry = {}
            )
            T4OfflineState(onRetry = {})
        }
    }
}
