package com.t4kash.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun t4TextStyle(
    weight: FontWeight,
    size: Int,
    lineHeight: Int
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp
)

// Escala completa: el estilo que falta toma el de Material, con otro interletrado.
val Typography = Typography(
    displayLarge = t4TextStyle(FontWeight.ExtraBold, size = 48, lineHeight = 56),
    displayMedium = t4TextStyle(FontWeight.ExtraBold, size = 40, lineHeight = 48),
    displaySmall = t4TextStyle(FontWeight.ExtraBold, size = 36, lineHeight = 44),
    headlineLarge = t4TextStyle(FontWeight.ExtraBold, size = 32, lineHeight = 38),
    headlineMedium = t4TextStyle(FontWeight.Bold, size = 24, lineHeight = 30),
    headlineSmall = t4TextStyle(FontWeight.Bold, size = 20, lineHeight = 26),
    titleLarge = t4TextStyle(FontWeight.SemiBold, size = 18, lineHeight = 24),
    titleMedium = t4TextStyle(FontWeight.SemiBold, size = 16, lineHeight = 22),
    titleSmall = t4TextStyle(FontWeight.SemiBold, size = 14, lineHeight = 20),
    bodyLarge = t4TextStyle(FontWeight.Normal, size = 16, lineHeight = 24),
    bodyMedium = t4TextStyle(FontWeight.Normal, size = 14, lineHeight = 20),
    bodySmall = t4TextStyle(FontWeight.Normal, size = 12, lineHeight = 16),
    labelLarge = t4TextStyle(FontWeight.SemiBold, size = 14, lineHeight = 18),
    labelMedium = t4TextStyle(FontWeight.Medium, size = 12, lineHeight = 16),
    labelSmall = t4TextStyle(FontWeight.Medium, size = 11, lineHeight = 14)
)

/**
 * Estilos para montos. Llevan cifras tabulares ("tnum") para que los números no
 * bailen al actualizarse y queden alineados en columnas.
 */
object T4AmountStyles {
    /** Saldo principal de una pantalla. */
    val large = Typography.headlineLarge.copy(fontFeatureSettings = TABULAR_FIGURES)

    /** Precio en una tarjeta o total de un desglose. */
    val medium = Typography.titleLarge.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = TABULAR_FIGURES
    )

    /** Monto dentro de una fila o de un movimiento. */
    val small = Typography.titleSmall.copy(fontFeatureSettings = TABULAR_FIGURES)
}

private const val TABULAR_FIGURES = "tnum"
