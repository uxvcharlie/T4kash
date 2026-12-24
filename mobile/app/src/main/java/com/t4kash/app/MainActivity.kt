package com.t4kash.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.t4kash.app.ui.navigation.NavGraph
import com.t4kash.app.ui.session.UserSession
import com.t4kash.app.ui.theme.T4KASHTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        // La app solo tiene tema claro. El estilo automático sigue el modo del teléfono
        // y, en oscuro, pinta los íconos blancos sobre nuestro fondo claro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = LEGACY_BAR_SCRIM
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = LEGACY_BAR_SCRIM
            )
        )
        UserSession.initialize(applicationContext)
        setContent {
            T4KASHTheme {
                NavGraph()
            }
        }
    }

    private companion object {
        // Android anterior a 8.0 no oscurece los íconos de navegación y necesita un velo.
        val LEGACY_BAR_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
