package com.t4kash.app.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.disputeStatusLabel
import com.t4kash.app.ui.components.paymentMethodLabel
import com.t4kash.app.ui.components.paymentStatusLabel
import com.t4kash.app.ui.components.refundStatusLabel
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.PaymentDisputeDto
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.RefundDto
import com.t4kash.app.ui.theme.T4AmountStyles

/** Cómo se paga y cuánto pone o recibe quien mira. */
@Composable
internal fun JobPaymentCard(
    payment: PaymentDto,
    role: JobRole,
    publishedBudget: Double?,
    modifier: Modifier = Modifier
) {
    SectionCard(modifier = modifier, title = "Pago") {
        T4StatusPill(paymentStatusLabel(payment.estadoPago))
        T4InfoRow(label = "Forma de pago", value = paymentMethodLabel(payment.metodoPago))
        if (publishedBudget != null && publishedBudget != payment.agreedAmount) {
            T4InfoRow(label = "Presupuesto publicado") {
                T4Amount(publishedBudget, style = T4AmountStyles.small)
            }
        }
        // Si se canceló antes de pagar no hay cuentas que mostrar.
        if (payment.hasStatus("CANCELADO")) return@SectionCard
        PaymentBreakdownRows(payment = payment, role = role)
        if (payment.isCash) {
            SupportingText(
                "Sin comisión: el efectivo pasa directo entre ustedes. T4KASH no guarda ni " +
                    "protege ese dinero."
            )
        } else if (payment.isTestMode) {
            TestModeNotice()
        }
    }
}

internal val PaymentDto.isTestMode: Boolean
    get() = entornoPago.equals("SANDBOX", ignoreCase = true)

@Composable
internal fun TestModeNotice() {
    SupportingText("Pagadito está en modo de prueba: estos pagos no mueven dinero real.")
}

@Composable
internal fun DisputeCard(dispute: PaymentDisputeDto, modifier: Modifier = Modifier) {
    SectionCard(modifier = modifier, title = "Disputa: ${dispute.motivo}") {
        T4StatusPill(disputeStatusLabel(dispute.estadoDisputa))
        T4InfoRow(label = "Monto en disputa") {
            T4Amount(dispute.montoDisputado, style = T4AmountStyles.small)
        }
        T4InfoRow(
            label = "Solución pedida",
            value = disputeSolutionLabel(dispute.solucionSolicitada)
        )
        T4InfoRow(label = "Se abrió", value = formatApiDateTime(dispute.fechaApertura))
        SupportingText(dispute.descripcion)
        dispute.resolucion?.takeIf { it.isNotBlank() }?.let {
            T4InfoRow(label = "Resolución", value = it, stacked = true)
        }
    }
}

@Composable
internal fun RefundCard(refund: RefundDto, modifier: Modifier = Modifier) {
    SectionCard(modifier = modifier, title = "Reembolso al cliente") {
        T4StatusPill(refundStatusLabel(refund.estadoReembolso))
        T4InfoRow(label = "Monto") {
            T4Amount(refund.montoReembolso, style = T4AmountStyles.small)
        }
        T4InfoRow(label = "Se pidió", value = formatApiDateTime(refund.fechaSolicitud))
        refund.fechaConfirmacion?.let {
            T4InfoRow(label = "Se confirmó", value = formatApiDateTime(it))
        }
        if (refund.motivo.isNotBlank()) SupportingText(refund.motivo)
    }
}
