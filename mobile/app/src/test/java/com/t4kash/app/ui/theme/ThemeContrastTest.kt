package com.t4kash.app.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.t4kash.app.ui.components.T4StatusTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private val lightSurfaces = listOf(T4Surface, T4Background, T4SurfaceVariant)

    @Test
    fun textColorsMeetAaOnEveryLightSurface() {
        val textColors = mapOf(
            "T4Text" to T4Text,
            "T4TextMuted" to T4TextMuted,
            "T4Primary" to T4Primary,
            "T4PrimaryDark" to T4PrimaryDark,
            "T4BrandDeep" to T4BrandDeep,
            "T4MintDark" to T4MintDark,
            "T4Amber" to T4Amber,
            "T4SuccessText" to T4SuccessText,
            "T4OrangeText" to T4OrangeText,
            "T4Danger" to T4Danger
        )
        textColors.forEach { (name, color) ->
            lightSurfaces.forEach { surface ->
                assertContrast(name, color, surface, minimum = 4.5)
            }
        }
    }

    @Test
    fun controlBorderMeetsNonTextContrast() {
        lightSurfaces.forEach { surface ->
            assertContrast("T4BorderStrong", T4BorderStrong, surface, minimum = 3.0)
        }
        assertEquals(T4BorderStrong, T4LightColorScheme.outline)
    }

    @Test
    fun statusTonesMeetAa() {
        T4StatusTone.entries.forEach { tone ->
            assertContrast(tone.name, tone.content, tone.container, minimum = 4.5)
        }
    }

    @Test
    fun schemePairsMeetAa() {
        with(T4LightColorScheme) {
            mapOf(
                "primary" to (onPrimary to primary),
                "primaryContainer" to (onPrimaryContainer to primaryContainer),
                "secondary" to (onSecondary to secondary),
                "secondaryContainer" to (onSecondaryContainer to secondaryContainer),
                "tertiary" to (onTertiary to tertiary),
                "tertiaryContainer" to (onTertiaryContainer to tertiaryContainer),
                "error" to (onError to error),
                "errorContainer" to (onErrorContainer to errorContainer),
                "inverseSurface" to (inverseOnSurface to inverseSurface),
                "inversePrimary" to (inversePrimary to inverseSurface),
                "surfaceContainerHigh" to (onSurfaceVariant to surfaceContainerHigh),
                "surfaceContainerHighest" to (onSurfaceVariant to surfaceContainerHighest)
            ).forEach { (name, pair) ->
                assertContrast(name, pair.first, pair.second, minimum = 4.5)
            }
        }
    }

    @Test
    fun containerRolesDoNotFallBackToMaterialLavender() {
        val material = lightColorScheme()
        with(T4LightColorScheme) {
            assertNotEquals(material.surfaceContainerLow, surfaceContainerLow)
            assertNotEquals(material.surfaceContainer, surfaceContainer)
            assertNotEquals(material.surfaceContainerHigh, surfaceContainerHigh)
            assertNotEquals(material.surfaceContainerHighest, surfaceContainerHighest)
            assertNotEquals(material.surfaceDim, surfaceDim)
            assertNotEquals(material.outlineVariant, outlineVariant)
            assertNotEquals(material.surfaceTint, surfaceTint)
            assertNotEquals(material.primaryFixed, primaryFixed)
        }
    }

    private fun assertContrast(
        name: String,
        foreground: Color,
        background: Color,
        minimum: Double
    ) {
        val first = foreground.luminance() + 0.05
        val second = background.luminance() + 0.05
        val ratio = maxOf(first, second) / minOf(first, second)
        assertTrue("$name da %.2f:1, se necesita $minimum:1".format(ratio), ratio >= minimum)
    }
}
