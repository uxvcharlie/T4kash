package com.t4kash.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Escala de espaciado. Son los mismos valores que `Theme.Spacing` en iOS. */
object T4Spacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
    val xxl = 40.dp
}

object T4Size {
    /** Alto y ancho mínimos de cualquier cosa que se toque. */
    val touchTarget = 48.dp

    /** Alto mínimo de los botones de acción; crece si la letra es grande. */
    val button = 52.dp
}

// extraSmall repite los 8 dp de small porque es la forma que Material les da a los
// campos de texto y a los menús, y en la app esos bordes son de 8 dp.
val T4Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)
