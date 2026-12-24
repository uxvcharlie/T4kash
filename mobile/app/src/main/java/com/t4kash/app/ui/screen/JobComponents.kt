package com.t4kash.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.components.T4CommissionBreakdown
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

/** Tarjeta blanca de las pantallas de trabajos y dinero. Con [onClick] se toca entera. */
@Composable
internal fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val body: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            title?.let { SectionTitle(it) }
            content()
        }
    }
    val colors = CardDefaults.cardColors(containerColor = T4Surface)
    val border = BorderStroke(1.dp, T4Border)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = colors,
            border = border,
            content = body
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = colors,
            border = border,
            content = body
        )
    }
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = T4Text
    )
}

@Composable
internal fun SupportingText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = T4TextMuted
    )
}

/** Error del servidor junto a la acción que falló. TalkBack lo lee cuando aparece. */
@Composable
internal fun ActionError(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = T4Danger
    )
}

/** La otra persona del trabajo. Se toca para abrir su perfil. */
@Composable
internal fun PersonRow(
    person: PublicIdentityDto,
    roleLabel: String,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Ver perfil") { onOpenProfile(person.nombreUsuario) }
            .heightIn(min = T4Size.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T4Avatar(name = person.nombreCompleto, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = person.nombreCompleto,
                style = MaterialTheme.typography.titleSmall,
                color = T4Text
            )
            Text(
                text = "$roleLabel · @${person.nombreUsuario}",
                style = MaterialTheme.typography.bodySmall,
                color = T4TextMuted
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = T4TextMuted
        )
    }
}

/** El desglose visto por una de las partes. */
@Composable
internal fun PaymentBreakdownRows(
    payment: PaymentDto,
    role: JobRole,
    modifier: Modifier = Modifier
) {
    val breakdown = paymentBreakdown(payment, role)
    T4CommissionBreakdown(
        total = breakdown.total,
        commission = breakdown.commission,
        net = breakdown.net,
        modifier = modifier,
        processorFee = breakdown.processorFee,
        totalLabel = breakdown.totalLabel,
        commissionLabel = breakdown.commissionLabel,
        netLabel = breakdown.netLabel
    )
}

/**
 * Diálogo de estas pantallas. El contenido se desplaza, para que con letra grande no se
 * pierdan ni el texto ni los botones.
 */
@Composable
internal fun ActionDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    loadingLabel: String? = null,
    error: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                content()
                error?.let { ActionError(it) }
            }
        },
        // Los dos botones van juntos: en ranuras separadas, con letra grande el principal
        // ocupa dos líneas y tapa a "Volver".
        confirmButton = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = T4Size.button),
                    enabled = !loading
                ) {
                    Text("Volver")
                }
                T4PrimaryButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    loading = loading,
                    loadingText = loadingLabel
                )
            }
        }
    )
}

/** Muestra un aviso una sola vez y avisa cuando ya se leyó, para poder borrarlo. */
@Composable
internal fun SnackbarMessage(
    message: String?,
    hostState: SnackbarHostState,
    onShown: () -> Unit
) {
    LaunchedEffect(message) {
        if (message != null) {
            hostState.showSnackbar(message)
            onShown()
        }
    }
}
