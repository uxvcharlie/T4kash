package com.t4kash.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.NotificationDto
import com.t4kash.app.ui.relativeTime
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4PrimaryContainer
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4SurfaceVariant
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.CommunicationViewModel

@Composable
fun NotificationsScreen(
    viewModel: CommunicationViewModel,
    onBack: () -> Unit,
    onOpenNotification: (NotificationDto) -> Unit
) {
    val state = viewModel.uiState
    val reminder = rememberNotificationReminder()

    LaunchedEffect(Unit) { viewModel.refreshOverview() }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Avisos",
                subtitle = unreadNotificationsSummary(state.unreadNotifications),
                onBack = onBack,
                actions = {
                    if (state.unreadNotifications > 0) {
                        TextButton(onClick = viewModel::markAllNotificationsRead) {
                            Text("Leer todos")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoadingOverview && state.notifications.isNotEmpty(),
            onRefresh = { viewModel.refreshOverview(force = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(T4Spacing.md),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                when {
                    state.notifications.isEmpty() && state.overviewError != null -> item {
                        ConnectionErrorState(
                            message = state.overviewError,
                            onRetry = { viewModel.refreshOverview(force = true) }
                        )
                    }

                    state.notifications.isEmpty() && state.isLoadingOverview -> item {
                        T4LoadingState(message = "Cargando avisos…")
                    }

                    state.notifications.isEmpty() -> item {
                        EmptyState(
                            title = "No tenés avisos",
                            message = "Acá vas a ver postulaciones, mensajes, pagos y entregas.",
                            icon = Icons.Filled.Notifications
                        )
                    }

                    else -> {
                        state.overviewError?.let { error -> item { InlineError(error) } }
                        reminder?.let { item { NotificationReminder(it) } }
                        items(
                            items = state.notifications,
                            key = { it.idNotificacion }
                        ) { notification ->
                            NotificationCard(
                                notification = notification,
                                onClick = {
                                    viewModel.markNotificationRead(notification.idNotificacion)
                                    onOpenNotification(notification)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(notification: NotificationDto, onClick: () -> Unit) {
    val unread = !notification.leida
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { stateDescription = if (unread) "Sin leer" else "Leído" },
        colors = CardDefaults.cardColors(containerColor = T4Surface),
        border = BorderStroke(1.dp, if (unread) T4Primary else T4Border),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(T4Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (unread) T4PrimaryContainer else T4SurfaceVariant,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = notificationIcon(notification.tipo),
                    contentDescription = null,
                    tint = if (unread) T4PrimaryDark else T4TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
            ) {
                Text(
                    text = notification.titulo,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    color = T4Text
                )
                Text(
                    text = notification.mensaje,
                    style = MaterialTheme.typography.bodyMedium,
                    color = T4TextMuted
                )
                Text(
                    text = relativeTime(notification.fechaCreacion),
                    style = MaterialTheme.typography.labelMedium,
                    color = T4TextMuted
                )
            }
            if (unread) {
                Box(
                    modifier = Modifier
                        .padding(top = T4Spacing.xxs)
                        .size(10.dp)
                        .background(T4Primary, CircleShape)
                )
            }
        }
    }
}

private fun notificationIcon(type: String?): ImageVector = when (type?.trim()?.uppercase()) {
    "TAREA", "POSTULACION", "TRABAJO" -> Icons.Filled.Work
    "PAGO" -> Icons.Filled.AccountBalanceWallet
    "CHAT" -> Icons.Filled.ChatBubble
    "RED" -> Icons.Filled.Group
    "VERIFICACION" -> Icons.Filled.VerifiedUser
    "CUENTA" -> Icons.Filled.Person
    else -> Icons.Filled.Notifications
}
