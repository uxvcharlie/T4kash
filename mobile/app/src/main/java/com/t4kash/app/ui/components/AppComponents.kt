package com.t4kash.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t4kash.app.R
import com.t4kash.app.ui.navigation.Routes
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4BrandDark
import com.t4kash.app.ui.theme.T4KASHTheme
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4SurfaceVariant
import com.t4kash.app.ui.theme.T4TextMuted

data class BottomDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val T4BottomDestinations = listOf(
    BottomDestination(Routes.MARKETPLACE, "Inicio", Icons.Filled.Home),
    BottomDestination(Routes.NETWORK, "Red", Icons.Filled.Group),
    BottomDestination(Routes.POST, "Publicar", Icons.Filled.AddBox),
    BottomDestination(Routes.CHAT, "Chat", Icons.Filled.ChatBubble),
    BottomDestination(Routes.PROFILE, "Perfil", Icons.Filled.Person)
)

data class T4CategoryColors(
    val container: Color,
    val content: Color
)

private val T4CategoryPalette = listOf(
    T4CategoryColors(Color(0xFFE4E9FF), Color(0xFF263FA9)),
    T4CategoryColors(Color(0xFFDDF6F3), Color(0xFF006B62)),
    T4CategoryColors(Color(0xFFE5FFBE), Color(0xFF314600)),
    T4CategoryColors(Color(0xFFFFE8D1), Color(0xFF874500)),
    T4CategoryColors(Color(0xFFF0E7FF), Color(0xFF6531A8)),
    T4CategoryColors(Color(0xFFFFE5EA), Color(0xFF9F1239)),
    T4CategoryColors(Color(0xFFFFF4C2), Color(0xFF6F5B00)),
    T4CategoryColors(Color(0xFFE7EDF1), Color(0xFF344054)),
    T4CategoryColors(Color(0xFFE2F4D7), Color(0xFF315C1B)),
    T4CategoryColors(Color(0xFFDFF1FF), Color(0xFF1D4E89)),
    T4CategoryColors(Color(0xFFFBE8D9), Color(0xFF744018)),
    T4CategoryColors(Color(0xFFF8E2F1), Color(0xFF84285E))
)

fun t4CategoryColors(categoryId: Int): T4CategoryColors {
    val index = Math.floorMod(categoryId - 1, T4CategoryPalette.size)
    return T4CategoryPalette[index]
}

@Composable
fun T4BrandMark(
    modifier: Modifier = Modifier,
    showName: Boolean = true,
    tint: Color = T4Primary
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(38.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, T4Border)
        ) {
            Image(
                painter = painterResource(R.drawable.t4kash_logo),
                contentDescription = "Logotipo de T4KASH",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Crop
            )
        }
        if (showName) {
            Text(
                text = "T4KASH",
                color = tint,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

/**
 * Barra superior. El isotipo solo aparece en las pantallas raíz: con [onBack], la flecha
 * ya ocupa ese lugar y el título necesita el espacio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun T4TopBar(
    title: String = "T4KASH",
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    // No es la barra de Material porque tiene altura fija: con letra grande corta el título.
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Surface(color = T4Background) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .heightIn(min = TopAppBarDefaults.TopAppBarExpandedHeight)
                .padding(start = if (onBack == null) T4Spacing.md else 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalContentColor provides T4Primary) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                } else {
                    Image(
                        painter = painterResource(R.drawable.t4kash_logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            start = if (onBack == null) 10.dp else T4Spacing.xxs,
                            top = T4Spacing.xs,
                            end = T4Spacing.xs,
                            bottom = T4Spacing.xs
                        )
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.semantics { heading() },
                        color = T4Primary,
                        fontWeight = FontWeight.Bold,
                        style = if (largeText) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.titleLarge
                        }
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            color = T4TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                actions()
            }
        }
    }
}

private const val LARGE_FONT_SCALE = 1.3f

/**
 * Barra inferior de las pantallas raíz. [unreadMessages] pone el contador en la pestaña
 * Chat; con 0 no se muestra.
 */
@Composable
fun T4BottomBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onReselect: (String) -> Unit = {},
    unreadMessages: Long = 0
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = T4Surface,
        shadowElevation = 10.dp
    ) {
        // El margen del sistema va dentro de la superficie: así el blanco llega hasta el
        // borde y no queda una franja gris bajo la barra.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .padding(horizontal = T4Spacing.xs, vertical = 6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            T4BottomDestinations.forEach { destination ->
                BottomBarItem(
                    destination = destination,
                    selected = currentRoute == destination.route,
                    unreadCount = if (destination.route == Routes.CHAT) unreadMessages else 0,
                    onClick = {
                        if (currentRoute == destination.route) {
                            onReselect(destination.route)
                        } else {
                            onNavigate(destination.route)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BottomBarItem(
    destination: BottomDestination,
    selected: Boolean,
    unreadCount: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (selected) T4Primary else T4TextMuted
    val labelStyle = MaterialTheme.typography.labelSmall
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick
            )
            .heightIn(min = 60.dp)
            .padding(T4Spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(22.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(if (selected) T4Primary else Color.Transparent)
        )
        Spacer(modifier = Modifier.height(T4Spacing.xxs))
        BadgedBox(
            badge = {
                if (unreadCount > 0) {
                    Badge(
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = unreadBadgeDescription(unreadCount)
                        }
                    ) {
                        Text(unreadBadgeText(unreadCount))
                    }
                }
            }
        ) {
            // Sin descripción: la etiqueta de abajo ya nombra la pestaña.
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
        }
        // Con letra grande la etiqueta se achica lo justo para entrar en su quinta parte
        // del ancho, en vez de cortarse.
        Text(
            text = destination.label,
            color = color,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 8.sp,
                maxFontSize = labelStyle.fontSize,
                stepSize = 0.5.sp
            ),
            style = labelStyle,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun unreadBadgeText(count: Long): String {
    return if (count > MAX_BADGE_COUNT) "$MAX_BADGE_COUNT+" else count.toString()
}

internal fun unreadBadgeDescription(count: Long): String {
    return if (count == 1L) "1 mensaje sin leer" else "$count mensajes sin leer"
}

private const val MAX_BADGE_COUNT = 99L

@Composable
fun T4LightPatternHeader(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(T4Surface)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawLightT4Pattern()
        }
        content()
    }
}

private fun DrawScope.drawLightT4Pattern() {
    val lavender = Color(0xFFD9D4FF)
    val navy = Color(0xFF10173D)

    drawRect(
        color = T4Primary,
        topLeft = Offset(0f, 0f),
        size = Size(size.width * 0.23f, size.height * 0.36f)
    )
    drawCircle(
        color = T4Mint,
        radius = size.minDimension * 0.095f,
        center = Offset(size.width * 0.11f, size.height * 0.37f)
    )
    drawRect(
        color = T4Mint,
        topLeft = Offset(0f, size.height * 0.52f),
        size = Size(size.width * 0.22f, size.height * 0.10f)
    )
    drawTriangle(
        color = navy,
        first = Offset(0f, size.height * 0.65f),
        second = Offset(size.width * 0.22f, size.height),
        third = Offset(0f, size.height)
    )
    drawCircle(
        color = lavender,
        radius = size.minDimension * 0.15f,
        center = Offset(size.width * 0.29f, size.height * 0.80f)
    )
    drawRoundRect(
        color = T4Mint,
        topLeft = Offset(size.width * 0.76f, size.height * 0.30f),
        size = Size(size.width * 0.16f, size.height * 0.43f),
        cornerRadius = CornerRadius(size.width * 0.08f)
    )
    drawRect(
        color = T4Primary,
        topLeft = Offset(size.width * 0.84f, size.height * 0.70f),
        size = Size(size.width * 0.16f, size.height * 0.22f)
    )
    drawTriangle(
        color = navy,
        first = Offset(size.width * 0.79f, 0f),
        second = Offset(size.width, 0f),
        third = Offset(size.width, size.height * 0.28f)
    )
    drawTriangle(
        color = lavender,
        first = Offset(size.width * 0.84f, 0f),
        second = Offset(size.width, 0f),
        third = Offset(size.width, size.height * 0.19f)
    )
    drawCircle(
        color = T4Mint,
        radius = size.minDimension * 0.055f,
        center = Offset(size.width * 0.95f, size.height * 0.69f)
    )
}

@Composable
fun T4PatternSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    patternAlpha: Float = 0.72f,
    overlayAlpha: Float = 0.58f,
    animated: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val motion = if (animated) {
        rememberInfiniteTransition(label = "T4PatternMotion")
            .animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 4200,
                        easing = LinearEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "T4PatternOffset"
            )
            .value
    } else {
        0f
    }
    val overlay = if (animated) {
        Brush.verticalGradient(
            listOf(
                T4BrandDark.copy(alpha = overlayAlpha),
                T4BrandDark.copy(alpha = (overlayAlpha - 0.10f).coerceAtLeast(0f)),
                T4BrandDark.copy(alpha = overlayAlpha)
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                T4BrandDark.copy(alpha = 0.92f),
                T4BrandDark.copy(alpha = overlayAlpha),
                T4BrandDark.copy(alpha = (overlayAlpha - 0.18f).coerceAtLeast(0f))
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(T4BrandDark)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val horizontalMotion = motion * size.width * 0.035f
            val verticalMotion = motion * size.height * 0.025f
            if (animated) {
                drawExpandedT4Pattern(
                    horizontalMotion = horizontalMotion,
                    verticalMotion = verticalMotion,
                    alpha = patternAlpha
                )
            } else {
                drawCompactT4Pattern(alpha = patternAlpha)
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(overlay)
        )
        content()
    }
}

private fun DrawScope.drawCompactT4Pattern(alpha: Float) {
    val purple = T4Primary.copy(alpha = alpha)
    val mint = T4Mint.copy(alpha = alpha)
    val navy = Color(0xFF20228F).copy(alpha = alpha)

    drawRect(
        color = navy,
        topLeft = Offset(size.width * 0.58f, 0f),
        size = Size(size.width * 0.25f, size.height * 0.48f)
    )
    drawRoundRect(
        color = mint,
        topLeft = Offset(size.width * 0.76f, -size.height * 0.24f),
        size = Size(size.width * 0.18f, size.height * 0.92f),
        cornerRadius = CornerRadius(size.width * 0.09f)
    )
    drawTriangle(
        color = purple,
        first = Offset(size.width * 0.70f, size.height),
        second = Offset(size.width, size.height * 0.28f),
        third = Offset(size.width, size.height)
    )
    drawCircle(
        color = mint,
        radius = size.minDimension * 0.16f,
        center = Offset(size.width * 0.96f, size.height * 0.72f)
    )
    drawCircle(
        color = purple.copy(alpha = alpha * 0.45f),
        radius = size.minDimension * 0.25f,
        center = Offset(size.width * 0.12f, -size.height * 0.08f)
    )
}

private fun DrawScope.drawExpandedT4Pattern(
    horizontalMotion: Float,
    verticalMotion: Float,
    alpha: Float
) {
    val purple = T4Primary.copy(alpha = alpha)
    val mint = T4Mint.copy(alpha = alpha)
    val navy = Color(0xFF20228F).copy(alpha = alpha)

    drawRoundRect(
        color = purple,
        topLeft = Offset(
            -size.width * 0.12f + horizontalMotion,
            -size.height * 0.04f + verticalMotion
        ),
        size = Size(size.width * 0.42f, size.height * 0.20f),
        cornerRadius = CornerRadius(size.width * 0.10f)
    )
    drawRect(
        color = navy,
        topLeft = Offset(size.width * 0.26f - horizontalMotion, 0f),
        size = Size(size.width * 0.34f, size.height * 0.19f)
    )
    drawRoundRect(
        color = mint,
        topLeft = Offset(
            size.width * 0.61f + horizontalMotion,
            -size.height * 0.07f
        ),
        size = Size(size.width * 0.22f, size.height * 0.36f),
        cornerRadius = CornerRadius(size.width * 0.11f)
    )
    drawRoundRect(
        color = purple,
        topLeft = Offset(
            -size.width * 0.15f - horizontalMotion,
            size.height * 0.31f
        ),
        size = Size(size.width * 0.45f, size.height * 0.27f),
        cornerRadius = CornerRadius(size.width * 0.13f)
    )
    drawTriangle(
        color = mint,
        first = Offset(size.width * 0.42f, size.height * 0.35f + verticalMotion),
        second = Offset(size.width * 0.66f, size.height * 0.59f + verticalMotion),
        third = Offset(size.width * 0.42f, size.height * 0.59f + verticalMotion)
    )
    drawCircle(
        color = navy,
        radius = size.width * 0.16f,
        center = Offset(
            size.width * 0.34f + horizontalMotion,
            size.height * 0.74f
        )
    )
    drawTriangle(
        color = purple,
        first = Offset(size.width * 0.69f - horizontalMotion, size.height),
        second = Offset(size.width, size.height * 0.73f),
        third = Offset(size.width, size.height)
    )
    drawCircle(
        color = mint,
        radius = size.width * 0.08f,
        center = Offset(
            size.width * 0.95f - horizontalMotion,
            size.height * 0.45f + verticalMotion
        )
    )
    drawRect(
        color = mint,
        topLeft = Offset(
            size.width * 0.08f,
            size.height * 0.78f - verticalMotion
        ),
        size = Size(size.width * 0.13f, size.width * 0.13f)
    )
}

private fun DrawScope.drawTriangle(
    color: Color,
    first: Offset,
    second: Offset,
    third: Offset
) {
    val path = Path().apply {
        moveTo(first.x, first.y)
        lineTo(second.x, second.y)
        lineTo(third.x, third.y)
        close()
    }
    drawPath(path = path, color = color)
}

@Composable
fun StatusChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    containerColor: Color? = null,
    contentColor: Color? = null
) {
    val background = containerColor ?: if (selected) T4Mint else T4SurfaceVariant
    val content = contentColor ?: if (selected) T4MintDark else T4TextMuted

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = background,
        contentColor = content
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ScreenPadding(content: @Composable (PaddingValues) -> Unit) {
    content(PaddingValues(horizontal = 16.dp, vertical = 16.dp))
}

@Preview(showBackground = true)
@Preview(name = "Letra grande", fontScale = 2f, showBackground = true)
@Composable
private fun BottomBarPreview() {
    T4KASHTheme {
        T4BottomBar(
            currentRoute = Routes.MARKETPLACE,
            onNavigate = {},
            unreadMessages = 3
        )
    }
}

@Preview(showBackground = true)
@Preview(name = "Letra grande", fontScale = 2f, showBackground = true)
@Composable
private fun TopBarPreview() {
    T4KASHTheme {
        Column {
            T4TopBar(title = "Chat", subtitle = "Conversaciones")
            T4TopBar(
                title = "Billetera",
                subtitle = "Pagos protegidos y actividad",
                onBack = {}
            )
        }
    }
}
