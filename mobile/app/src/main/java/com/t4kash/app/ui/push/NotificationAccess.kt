package com.t4kash.app.ui.push

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect

internal enum class NotificationAccess {
    /** Falta la configuración de Firebase: no se ofrece nada. */
    UNAVAILABLE,
    ENABLED,

    /** Se puede mostrar la pregunta de Android. */
    CAN_ASK,

    /** Android ya no pregunta: se activan desde los ajustes del teléfono. */
    BLOCKED
}

internal fun notificationAccess(
    isAvailable: Boolean,
    isEnabled: Boolean,
    sdk: Int,
    wasAsked: Boolean,
    canAskAgain: Boolean
): NotificationAccess = when {
    !isAvailable -> NotificationAccess.UNAVAILABLE
    isEnabled -> NotificationAccess.ENABLED
    // Antes de Android 13 vienen activadas: si no lo están, la persona las apagó.
    sdk < Build.VERSION_CODES.TIRAMISU -> NotificationAccess.BLOCKED
    !wasAsked || canAskAgain -> NotificationAccess.CAN_ASK
    else -> NotificationAccess.BLOCKED
}

internal class NotificationAccessState(
    val access: NotificationAccess,
    /** Pide el permiso o abre los ajustes del teléfono, según lo que corresponda. */
    val request: () -> Unit
)

/** Se vuelve a consultar al regresar a la pantalla, por si cambió en los ajustes. */
@Composable
internal fun rememberNotificationAccess(): NotificationAccessState {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val read = {
        notificationAccess(
            isAvailable = PushRegistration.isAvailable(context),
            isEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            sdk = Build.VERSION.SDK_INT,
            wasAsked = PushPreferences.wasAsked(context),
            canAskAgain = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS
                )
        )
    }
    var access by remember { mutableStateOf(read()) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        PushPreferences.setAsked(context)
        access = read()
    }
    LifecycleResumeEffect(Unit) {
        access = read()
        onPauseOrDispose { }
    }
    return NotificationAccessState(access) {
        if (access == NotificationAccess.CAN_ASK &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.openNotificationSettings()
        }
    }
}

private fun Context.openNotificationSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    } else {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
    }
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Algunos teléfonos no tienen esta pantalla: no hay otra a la que llevar.
    }
}

internal object PushPreferences {
    private const val NAME = "t4kash_push"
    private const val KEY_ASKED = "permission_asked"
    private const val KEY_DISMISSED = "reminder_dismissed"

    fun wasAsked(context: Context): Boolean = preferences(context).getBoolean(KEY_ASKED, false)

    fun setAsked(context: Context) = preferences(context).edit { putBoolean(KEY_ASKED, true) }

    fun isReminderDismissed(context: Context): Boolean =
        preferences(context).getBoolean(KEY_DISMISSED, false)

    fun dismissReminder(context: Context) =
        preferences(context).edit { putBoolean(KEY_DISMISSED, true) }

    fun clear(context: Context) = preferences(context).edit { clear() }

    private fun preferences(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
}
