package com.t4kash.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.theme.T4AmountStyles
import com.t4kash.app.ui.theme.T4KASHTheme
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Fila de etiqueta y valor. En línea, el valor va a la derecha y baja a la línea
 * siguiente si no cabe. Con [stacked], el valor va debajo de la etiqueta.
 *
 * Sobre fondos oscuros, pasá los colores: `labelColor`, `valueColor` e `iconTint`.
 */
@Composable
fun T4InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    stacked: Boolean = false,
    onClick: (() -> Unit)? = null,
    labelColor: Color = T4TextMuted,
    valueColor: Color = T4Text,
    iconTint: Color = T4Primary
) {
    T4InfoRow(
        label = label,
        modifier = modifier,
        icon = icon,
        stacked = stacked,
        onClick = onClick,
        labelColor = labelColor,
        iconTint = iconTint
    ) {
        Text(
            text = value,
            style = if (stacked) {
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.titleSmall
            },
            color = valueColor
        )
    }
}

/** Igual que la anterior, con un componente como valor: un [T4Amount] o una [T4StatusPill]. */
@Composable
fun T4InfoRow(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    stacked: Boolean = false,
    onClick: (() -> Unit)? = null,
    labelColor: Color = T4TextMuted,
    iconTint: Color = T4Primary,
    value: @Composable () -> Unit
) {
    val interaction = if (onClick != null) {
        Modifier
            .clickable(onClick = onClick)
            .heightIn(min = T4Size.touchTarget)
    } else {
        // Une etiqueta y valor en una sola lectura de TalkBack.
        Modifier.semantics(mergeDescendants = true) {}
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(interaction),
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        if (stacked) {
            Column(modifier = Modifier.weight(1f)) {
                InfoLabel(label, labelColor)
                value()
            }
        } else {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                InfoLabel(
                    text = label,
                    color = labelColor,
                    modifier = Modifier.padding(end = T4Spacing.sm)
                )
                value()
            }
        }
    }
}

@Composable
private fun InfoLabel(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = color
    )
}

/** Iniciales de un nombre completo: las de sus dos primeras palabras, o "TK" si no hay. */
fun initialsOf(name: String?): String {
    return name.orEmpty()
        .split(' ')
        .mapNotNull { word -> word.firstOrNull(Char::isLetterOrDigit)?.uppercase() }
        .take(2)
        .joinToString("")
        .ifBlank { "TK" }
}

/**
 * Avatar con iniciales. Como el nombre suele estar al lado, TalkBack lo salta; si el
 * avatar es lo único que se toca, pasá [contentDescription] ("Abrir tu perfil").
 *
 * [initials] permite usar unas ya calculadas, como las de `SessionUser.initials`.
 */
@Composable
fun T4Avatar(
    name: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    initials: String = initialsOf(name),
    containerColor: Color = T4Primary,
    contentColor: Color = Color.White,
    shape: Shape = RoundedCornerShape(size / 4),
    contentDescription: String? = null
) {
    // La letra sale del tamaño del avatar y no de la escala del sistema: es un dibujo
    // decorativo y, agrandada, se cortaría.
    val fontSize = with(LocalDensity.current) { (size * 0.36f).toSp() }
    Box(
        modifier = modifier
            .clearAndSetSemantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = contentColor,
            fontSize = fontSize,
            lineHeight = TextUnit.Unspecified,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Monto en córdobas, con cifras tabulares y sin partirse en dos líneas. [style] es uno
 * de los [T4AmountStyles]. Con [deduction] lleva el signo menos adelante.
 */
@Composable
fun T4Amount(
    amount: Double,
    modifier: Modifier = Modifier,
    style: TextStyle = T4AmountStyles.medium,
    color: Color = T4Text,
    deduction: Boolean = false
) {
    val spoken = spokenNioAmount(if (deduction) -abs(amount) else amount)
    Text(
        text = if (deduction) {
            "− " + formatNioCurrency(abs(amount))
        } else {
            formatNioCurrency(amount)
        },
        modifier = modifier.semantics { contentDescription = spoken },
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false
    )
}

// TalkBack lee "C$" como "ce dólar", que en un monto es un dato equivocado.
internal fun spokenNioAmount(amount: Double): String {
    val totalCents = (abs(amount) * 100).roundToLong()
    val units = totalCents / 100
    val cents = totalCents % 100
    return buildString {
        if (amount < 0 && totalCents > 0) append("menos ")
        append(units)
        append(if (units == 1L) " córdoba" else " córdobas")
        if (cents > 0) {
            append(" con ")
            append(cents)
            append(if (cents == 1L) " centavo" else " centavos")
        }
    }
}

/** Píldora de estado con texto y tono ya resueltos por las funciones de `StatusLabels.kt`. */
@Composable
fun T4StatusPill(
    status: T4StatusLabel,
    modifier: Modifier = Modifier
) {
    T4StatusPill(text = status.text, tone = status.tone, modifier = modifier)
}

/** Píldora de estado con texto propio, para lo que no viene de un código del backend. */
@Composable
fun T4StatusPill(
    text: String,
    tone: T4StatusTone,
    modifier: Modifier = Modifier
) {
    StatusChip(
        text = text,
        modifier = modifier,
        containerColor = tone.container,
        contentColor = tone.content
    )
}

/**
 * Desglose de un pago: total, comisión de T4KASH y neto. Muestra los montos que recibe,
 * no los calcula. [processorFee] es el costo de la pasarela; si no es cero lleva su
 * propia fila, porque sin ella la resta no cuadra.
 */
@Composable
fun T4CommissionBreakdown(
    total: Double,
    commission: Double,
    net: Double,
    modifier: Modifier = Modifier,
    processorFee: Double = 0.0,
    totalLabel: String = "Total que paga el cliente",
    commissionLabel: String = "Comisión T4KASH",
    netLabel: String = "Recibe el estudiante"
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
    ) {
        T4InfoRow(label = totalLabel) {
            T4Amount(total, style = T4AmountStyles.small)
        }
        T4InfoRow(label = commissionLabel) {
            T4Amount(
                amount = commission,
                style = T4AmountStyles.small,
                deduction = commission > 0.0
            )
        }
        if (processorFee > 0.0) {
            T4InfoRow(label = "Procesamiento del pago") {
                T4Amount(processorFee, style = T4AmountStyles.small, deduction = true)
            }
        }
        HorizontalDivider()
        T4InfoRow(label = netLabel, labelColor = T4Text) {
            T4Amount(net)
        }
    }
}

/** Desglose de un pago tal como lo devuelve el backend. */
@Composable
fun T4CommissionBreakdown(
    payment: PaymentDto,
    modifier: Modifier = Modifier
) {
    T4CommissionBreakdown(
        total = payment.montoTotalCliente,
        commission = payment.comisionPlataforma,
        net = payment.montoEstudiante,
        modifier = modifier,
        processorFee = payment.comisionProcesador + payment.impuestoProcesador
    )
}

@Preview(showBackground = true)
@Preview(name = "Letra grande", fontScale = 2f, showBackground = true)
@Composable
private fun InfoRowPreview() {
    T4KASHTheme {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            T4InfoRow(
                label = "Entrega esperada",
                value = "12/08/2026 · 18:00",
                icon = Icons.Filled.CalendarMonth
            )
            T4InfoRow(
                label = "Universidad",
                value = "Universidad Nacional Autónoma de Nicaragua",
                icon = Icons.Filled.CalendarMonth,
                stacked = true
            )
            T4InfoRow(label = "Presupuesto", icon = Icons.Filled.Payments) {
                T4Amount(450.0, style = T4AmountStyles.small)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IdentityAndStatusPreview() {
    T4KASHTheme {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                T4Avatar("Andrea López")
                T4Avatar("Carlos", size = 36.dp)
            }
            T4Amount(1250.5, style = T4AmountStyles.large)
            T4StatusTone.entries.forEach { tone ->
                T4StatusPill(text = tone.name, tone = tone)
            }
            T4StatusPill(paymentStatusLabel("FONDOS_RETENIDOS"))
        }
    }
}

@Preview(showBackground = true)
@Preview(name = "Letra grande", fontScale = 2f, showBackground = true)
@Composable
private fun CommissionBreakdownPreview() {
    T4KASHTheme {
        T4CommissionBreakdown(
            total = 715.0,
            commission = 97.5,
            net = 617.5,
            modifier = Modifier.padding(T4Spacing.md)
        )
    }
}
