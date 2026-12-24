package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.t4kash.app.ui.push.NotificationAccess
import com.t4kash.app.ui.push.PushPreferences
import com.t4kash.app.ui.push.rememberNotificationAccess
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text

internal class NotificationReminderState(val activate: () -> Unit, val dismiss: () -> Unit)

/**
 * Ofrece activar las notificaciones donde se entiende para qué sirven: en los mensajes y en
 * los avisos. Es `null` si ya están activas, si no hay push o si la persona dijo "Ahora no".
 */
@Composable
internal fun rememberNotificationReminder(): NotificationReminderState? {
    val context = LocalContext.current
    val notifications = rememberNotificationAccess()
    var dismissed by remember { mutableStateOf(PushPreferences.isReminderDismissed(context)) }
    val isPending = notifications.access == NotificationAccess.CAN_ASK ||
        notifications.access == NotificationAccess.BLOCKED
    if (dismissed || !isPending) return null
    return NotificationReminderState(activate = notifications.request) {
        PushPreferences.dismissReminder(context)
        dismissed = true
    }
}

@Composable
internal fun NotificationReminder(state: NotificationReminderState) {
    AccountCard {
        Column(modifier = Modifier.padding(T4Spacing.md)) {
            Text(
                text = "Enterate al momento cuando te escriban, te acepten o te paguen.",
                style = MaterialTheme.typography.bodyLarge,
                color = T4Text
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                TextButton(
                    onClick = state.activate,
                    modifier = Modifier.heightIn(min = T4Size.touchTarget)
                ) {
                    Text("Activar avisos")
                }
                TextButton(
                    onClick = state.dismiss,
                    modifier = Modifier.heightIn(min = T4Size.touchTarget)
                ) {
                    Text("Ahora no")
                }
            }
        }
    }
}
