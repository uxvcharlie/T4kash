package com.t4kash.app.ui.theme

import androidx.compose.ui.graphics.Color

// Paleta de docs/MANUAL_DE_MARCA.md. El azul de marca solo va en el logotipo y en
// superficies de marca (splash, onboarding); lo que se toca en pantalla va en índigo.
val T4Brand = Color(0xFF0A74FF)
val T4BrandDeep = Color(0xFF0053C7)
val T4BrandWash = Color(0xFFE5EFFF)
val T4BrandDark = Color(0xFF191919)
val T4Primary = Color(0xFF5749FD)
val T4PrimarySoft = Color(0xFF6B5EFF)
val T4PrimaryDark = Color(0xFF3D2FE0)
val T4PrimaryContainer = Color(0xFFECE9FF)
val T4Mint = Color(0xFFB9FF66)
val T4MintDark = Color(0xFF285000)
val T4Background = Color(0xFFF7F8FC)
val T4Surface = Color(0xFFFFFFFF)
val T4SurfaceVariant = Color(0xFFF0F1F7)
val T4Border = Color(0xFFE2E4EC)
val T4Text = T4BrandDark
val T4TextMuted = Color(0xFF5E6070)
val T4TextSoft = Color(0xFF8A8C99)
val T4Amber = Color(0xFF557500)
val T4AmberContainer = Color(0xFFE5FFBE)
val T4Success = Color(0xFF12A957)
val T4Orange = Color(0xFFFF7A1A)
val T4Danger = Color(0xFFBA1A1A)

// Los tonos de estado del manual no llegan a 4.5:1 como texto (éxito 3.07, aviso
// 2.61 sobre blanco). Estas variantes son para texto e íconos con significado.
val T4SuccessText = Color(0xFF0A7038)
val T4OrangeText = Color(0xFF9A3D00)
val T4OrangeContainer = Color(0xFFFFE8D1)
val T4DangerContainer = Color(0xFFFFE4E4)

// T4Border (1.27:1) solo separa y decora. El contorno de un control que se toca
// necesita 3:1 para distinguirse del fondo.
val T4BorderStrong = Color(0xFF7E8192)

val Purple80 = T4PrimaryContainer
val PurpleGrey80 = T4Border
val Pink80 = T4AmberContainer

val Purple40 = T4Primary
val PurpleGrey40 = T4TextMuted
val Pink40 = T4Amber
