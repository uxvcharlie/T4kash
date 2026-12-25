package com.t4kash.app.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Mientras está en pantalla, bloquea las capturas y la vista previa de apps recientes, y
 * evita que el autocompletado del teléfono ofrezca guardar el número de cuenta. Los
 * diálogos que se abren encima heredan el bloqueo.
 */
@Composable
internal fun SensitiveScreen() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, view) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val hasAutofill = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        val autofillBefore = if (hasAutofill) view.importantForAutofill else null
        if (hasAutofill) {
            view.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (hasAutofill && autofillBefore != null) {
                view.importantForAutofill = autofillBefore
            }
        }
    }
}

/** Copia el número marcado como sensible: el teléfono no lo muestra en la vista previa. */
internal fun copyAccountNumber(context: Context, number: String) {
    val clip = ClipData.newPlainText(ACCOUNT_CLIP_LABEL, number)
    clip.description.extras = PersistableBundle().apply {
        putBoolean(EXTRA_IS_SENSITIVE, true)
    }
    context.clipboard.setPrimaryClip(clip)
}

/** Borra el número del portapapeles, si nadie copió otra cosa después. */
internal fun forgetCopiedAccountNumber(context: Context) {
    val clipboard = context.clipboard
    if (clipboard.primaryClipDescription?.label != ACCOUNT_CLIP_LABEL) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        clipboard.clearPrimaryClip()
    } else {
        clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
    }
}

private val Context.clipboard: ClipboardManager
    get() = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

private const val ACCOUNT_CLIP_LABEL = "Número de cuenta"

// Es ClipDescription.EXTRA_IS_SENSITIVE, que recién existe como constante en Android 13.
private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
