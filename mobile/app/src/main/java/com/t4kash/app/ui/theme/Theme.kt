package com.t4kash.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Se definen todos los roles a propósito: el que falta toma el lavanda de Material
// y aparece en diálogos, menús y hojas inferiores.
internal val T4LightColorScheme = lightColorScheme(
    primary = T4Primary,
    onPrimary = Color.White,
    primaryContainer = T4PrimaryContainer,
    onPrimaryContainer = T4PrimaryDark,
    inversePrimary = T4Mint,
    secondary = T4MintDark,
    onSecondary = Color.White,
    secondaryContainer = T4Mint,
    onSecondaryContainer = T4MintDark,
    tertiary = T4Amber,
    onTertiary = Color.White,
    tertiaryContainer = T4AmberContainer,
    onTertiaryContainer = T4BrandDark,
    background = T4Background,
    onBackground = T4Text,
    surface = T4Surface,
    onSurface = T4Text,
    surfaceVariant = T4SurfaceVariant,
    onSurfaceVariant = T4TextMuted,
    // Blanco: la elevación tonal no debe teñir las superficies de índigo.
    surfaceTint = T4Surface,
    inverseSurface = T4BrandDark,
    inverseOnSurface = T4Background,
    error = T4Danger,
    onError = Color.White,
    errorContainer = T4DangerContainer,
    onErrorContainer = T4Danger,
    outline = T4BorderStrong,
    outlineVariant = T4Border,
    scrim = Color.Black,
    surfaceBright = T4Surface,
    surfaceDim = T4Border,
    surfaceContainerLowest = T4Surface,
    surfaceContainerLow = T4Surface,
    surfaceContainer = T4Surface,
    surfaceContainerHigh = T4Surface,
    surfaceContainerHighest = T4SurfaceVariant,
    primaryFixed = T4PrimaryContainer,
    primaryFixedDim = T4PrimaryContainer,
    onPrimaryFixed = T4PrimaryDark,
    onPrimaryFixedVariant = T4PrimaryDark,
    secondaryFixed = T4Mint,
    secondaryFixedDim = T4Mint,
    onSecondaryFixed = T4MintDark,
    onSecondaryFixedVariant = T4MintDark,
    tertiaryFixed = T4AmberContainer,
    tertiaryFixedDim = T4AmberContainer,
    onTertiaryFixed = T4BrandDark,
    onTertiaryFixedVariant = T4MintDark
)

/** Tema de T4KASH. Solo existe en claro: el manual de marca no define modo oscuro. */
@Composable
fun T4KASHTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = T4LightColorScheme,
        typography = Typography,
        shapes = T4Shapes,
        content = content
    )
}
