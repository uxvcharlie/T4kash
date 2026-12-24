package com.t4kash.app.ui.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Pone en blanco los íconos de las barras del sistema mientras la pantalla está
 * visible. Es para fondos oscuros a pantalla completa, como el splash; el resto de
 * la app usa íconos oscuros desde MainActivity.
 */
@Composable
fun T4LightSystemBarIcons() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val statusBefore = controller.isAppearanceLightStatusBars
        val navigationBefore = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = statusBefore
            controller.isAppearanceLightNavigationBars = navigationBefore
        }
    }
}
