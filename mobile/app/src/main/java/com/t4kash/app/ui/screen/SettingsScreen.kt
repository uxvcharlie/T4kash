package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.AppPreferences
import com.t4kash.app.ui.components.ChatBackground
import com.t4kash.app.ui.components.ChatBackgroundTheme
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.push.NotificationAccess
import com.t4kash.app.ui.push.rememberNotificationAccess
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenBlockedPeople: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    val notifications = rememberNotificationAccess()
    var selectedTheme by remember {
        mutableStateOf(AppPreferences.getChatBackgroundTheme(context))
    }

    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = "Ajustes", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.lg)
        ) {
            // Sin Firebase configurado no hay nada que activar.
            if (notifications.access != NotificationAccess.UNAVAILABLE) {
                AccountCard(title = "Avisos") {
                    AccountMenuItem(
                        icon = Icons.Filled.Notifications,
                        title = "Notificaciones en el teléfono",
                        detail = notificationDetail(notifications.access),
                        onClick = notifications.request
                    )
                }
            }
            AccountCard(title = "Fondo del chat") {
                Column(modifier = Modifier.selectableGroup()) {
                    ChatBackgroundTheme.entries.forEachIndexed { index, theme ->
                        if (index > 0) HorizontalDivider(color = T4Border)
                        ChatThemeOption(theme, selected = theme == selectedTheme) {
                            selectedTheme = theme
                            AppPreferences.setChatBackgroundTheme(context, theme)
                        }
                    }
                }
            }
            AccountCard(title = "Cuenta") {
                AccountMenuItem(
                    icon = Icons.Filled.Block,
                    title = "Personas bloqueadas",
                    detail = "Ver y desbloquear",
                    onClick = onOpenBlockedPeople
                )
                HorizontalDivider(color = T4Border)
                AccountMenuItem(
                    icon = Icons.Filled.DeleteOutline,
                    title = "Eliminar cuenta",
                    detail = "Qué se borra y qué se conserva",
                    onClick = onDeleteAccount,
                    contentColor = T4Danger
                )
            }
        }
    }
}

private fun notificationDetail(access: NotificationAccess): String = when (access) {
    NotificationAccess.ENABLED -> "Activadas"
    NotificationAccess.CAN_ASK -> "Desactivadas. Tocá para activarlas."
    NotificationAccess.BLOCKED -> "Desactivadas. Se activan en los ajustes del teléfono."
    NotificationAccess.UNAVAILABLE -> "No disponibles"
}

@Composable
private fun ChatThemeOption(
    theme: ChatBackgroundTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = T4Spacing.md, vertical = T4Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatBackground(
            theme = theme,
            modifier = Modifier
                .size(width = 56.dp, height = 48.dp)
                .clip(MaterialTheme.shapes.small)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = theme.title,
                style = MaterialTheme.typography.titleSmall,
                color = T4Text
            )
            Text(
                text = theme.description,
                style = MaterialTheme.typography.bodyMedium,
                color = T4TextMuted
            )
        }
        RadioButton(selected = selected, onClick = null)
    }
}
