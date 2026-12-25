package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.humanizeCode
import com.t4kash.app.ui.components.movementTypeLabel
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.WalletMovementDto
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

internal data class LabeledAmount(val label: String, val amount: Double)

/** El monto que le importa a cada parte, con lo que pasó con ese dinero. */
internal fun paymentAmount(payment: PaymentDto, role: JobRole): LabeledAmount {
    val isClient = role == JobRole.CLIENT
    val label = when (payment.estadoPago.uppercase(Locale.ROOT)) {
        "FONDOS_RETENIDOS" -> if (isClient) "Pagaste y está protegido" else "Vas a recibir"
        "EN_DISPUTA" -> "Congelado por la disputa"
        "PAGO_LIBERADO" -> if (isClient) "Pagaste" else "Recibiste"
        // El cliente puede haber pagado ya: falta que el estudiante lo confirme.
        "PAGO_EXTERNO_PENDIENTE" -> "Monto en efectivo"

        "PAGO_EXTERNO_CONFIRMADO" ->
            if (isClient) "Pagaste en efectivo" else "Recibiste en efectivo"

        "REEMBOLSADO" -> if (isClient) "Se te reembolsa" else "Se reembolsa al cliente"
        "CANCELADO" -> if (isClient) "No se cobró" else "No se pagó"
        "PAGO_EN_VERIFICACION", in UNPAID_STATES ->
            if (isClient) "Total a pagar" else "Vas a recibir"

        else -> "Monto del trabajo"
    }
    // Lo que se devuelve es todo lo que pagó el cliente, no la parte del estudiante.
    val showsClientTotal = isClient || payment.hasStatus("REEMBOLSADO")
    return LabeledAmount(
        label = label,
        amount = if (showsClientTotal) payment.montoTotalCliente else payment.montoEstudiante
    )
}

/** Las cuentas de una de las partes, con su propia comisión y no la suma de las dos. */
internal data class PaymentBreakdown(
    val total: Double,
    val commission: Double,
    val processorFee: Double,
    val net: Double,
    val totalLabel: String,
    val commissionLabel: String,
    val netLabel: String
)

/** El precio que acordaron, antes de sumar o restar comisiones. */
internal val PaymentDto.agreedAmount: Double
    get() = (montoEstudiante.toMoney() + comisionEstudiante.toMoney()).toDouble()

internal fun paymentBreakdown(payment: PaymentDto, role: JobRole): PaymentBreakdown =
    if (role == JobRole.CLIENT) {
        PaymentBreakdown(
            total = payment.montoTotalCliente,
            commission = payment.comisionCliente,
            processorFee = payment.comisionProcesador + payment.impuestoProcesador,
            net = payment.agreedAmount,
            totalLabel = if (payment.isCash) "Total en efectivo" else "Total con comisión",
            commissionLabel = "Comisión T4KASH a tu cargo",
            netLabel = "Precio acordado"
        )
    } else {
        PaymentBreakdown(
            total = payment.agreedAmount,
            commission = payment.comisionEstudiante,
            processorFee = 0.0,
            net = payment.montoEstudiante,
            totalLabel = "Precio acordado",
            commissionLabel = "Comisión T4KASH que se te descuenta",
            netLabel = "Lo que recibís"
        )
    }

/**
 * Lo que el cliente va a pagar si acepta una propuesta. Repite el cálculo de
 * `PaymentService.createForAcceptedApplication`, porque la API todavía no lo ofrece antes de
 * aceptar. Los porcentajes son los valores por defecto del backend y no incluyen cargos de la
 * pasarela: el monto definitivo llega en el pago del trabajo.
 */
internal data class PaymentQuote(
    val agreed: Double,
    val clientFee: Double,
    val total: Double,
    val studentReceives: Double
)

internal fun quotePayment(agreed: Double, cash: Boolean): PaymentQuote {
    val price = agreed.toMoney()
    val clientFee = price.percentage(if (cash) 0 else CLIENT_FEE_PERCENT)
    val studentFee = price.percentage(if (cash) 0 else STUDENT_FEE_PERCENT)
    return PaymentQuote(
        agreed = price.toDouble(),
        clientFee = clientFee.toDouble(),
        total = (price + clientFee).toDouble(),
        studentReceives = (price - studentFee).toDouble()
    )
}

private fun Double.toMoney(): BigDecimal =
    BigDecimal.valueOf(this).setScale(2, RoundingMode.HALF_UP)

private fun BigDecimal.percentage(percent: Int): BigDecimal =
    multiply(BigDecimal(percent)).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)

internal const val CLIENT_FEE_PERCENT = 10
internal const val STUDENT_FEE_PERCENT = 5

/** Totales de la billetera para cada papel que tuvo la persona. */
internal data class WalletSummary(
    val student: StudentTotals?,
    val client: ClientTotals?
)

internal data class StudentTotals(
    val available: Double,
    val held: Double,
    val earned: Double,
    val commission: Double,
    val inWithdrawal: Double = 0.0,
    val withdrawn: Double = 0.0
)

/** [paid] incluye lo que sigue protegido y deja afuera lo que se reembolsó. */
internal data class ClientTotals(val paid: Double, val protectedAmount: Double)

/**
 * Los saldos del estudiante los calcula el backend. Los del cliente y la comisión descontada
 * salen de los pagos que trae la billetera, porque la API no los suma.
 */
internal fun walletSummary(wallet: WalletDto, userId: Int?): WalletSummary {
    val asStudent = wallet.pagos.filter { it.idEstudiante == userId }
    val asClient = wallet.pagos.filter { it.idCliente == userId }
    val hasBalance = wallet.balanceDisponible > 0 || wallet.fondosRetenidos > 0 ||
        wallet.totalGanado > 0 || (wallet.enRetiro ?: 0.0) > 0 ||
        (wallet.totalRetirado ?: 0.0) > 0
    fun List<PaymentDto>.sumClientTotal(vararg states: String): Double =
        filter { payment -> states.any(payment::hasStatus) }
            .sumOf { it.montoTotalCliente.toMoney() }
            .toDouble()
    return WalletSummary(
        student = StudentTotals(
            available = wallet.balanceDisponible,
            held = wallet.fondosRetenidos,
            earned = wallet.totalGanado,
            commission = asStudent.filter { it.hasStatus("PAGO_LIBERADO") }
                .sumOf { it.comisionEstudiante.toMoney() }
                .toDouble(),
            inWithdrawal = wallet.enRetiro ?: 0.0,
            withdrawn = wallet.totalRetirado ?: 0.0
        ).takeIf { hasBalance || asStudent.isNotEmpty() || asClient.isEmpty() },
        client = ClientTotals(
            paid = asClient.sumClientTotal(
                "FONDOS_RETENIDOS",
                "EN_DISPUTA",
                "PAGO_LIBERADO",
                "PAGO_EXTERNO_CONFIRMADO"
            ),
            protectedAmount = asClient.sumClientTotal("FONDOS_RETENIDOS", "EN_DISPUTA")
        ).takeIf { asClient.isNotEmpty() }
    )
}

/** Si el movimiento sumó o restó dinero de la persona, o solo dejó constancia. */
internal enum class MovementDirection { IN, OUT, NONE }

internal data class MovementView(
    val title: String,
    val detail: String?,
    val direction: MovementDirection
)

internal fun movementView(movement: WalletMovementDto): MovementView {
    val code = movement.tipoMovimiento.trim().uppercase(Locale.ROOT)
    val label = movementTypeLabel(code)
    return when (code) {
        "PAGO_CREADO" -> MovementView(
            label,
            "Se acordó el pago. Todavía no se movió dinero.",
            MovementDirection.NONE
        )

        "PAGO_CANCELADO" ->
            MovementView(label, "El trabajo se canceló sin pagarse.", MovementDirection.NONE)

        "FONDOS_RETENIDOS" -> MovementView(
            label,
            "El cliente pagó. Lo recibís cuando apruebe tu entrega.",
            MovementDirection.NONE
        )

        "PAGO_LIBERADO" ->
            MovementView(label, "Entró a tu saldo de T4KASH.", MovementDirection.IN)

        "PAGO_LIBERADO_DISPUTA" -> MovementView(
            label,
            "La disputa se resolvió a tu favor y entró a tu saldo.",
            MovementDirection.IN
        )

        "PAGO_EFECTIVO_CONFIRMADO" ->
            MovementView(label, "Lo recibiste en persona, fuera de T4KASH.", MovementDirection.IN)

        "DISPUTA_ABIERTA" -> MovementView(
            label,
            "El dinero queda congelado hasta que haya una resolución.",
            MovementDirection.NONE
        )

        "REEMBOLSO_CONFIRMADO" ->
            MovementView(label, "Se te devuelve lo que pagaste.", MovementDirection.IN)

        "COBRO_DUPLICADO" -> MovementView(
            label,
            "Pagaste dos veces. Hay un reembolso pendiente.",
            MovementDirection.OUT
        )

        "COBRO_TRAS_CANCELACION" -> MovementView(
            label,
            "El pago llegó después de cancelar. Hay un reembolso pendiente.",
            MovementDirection.OUT
        )

        else -> MovementView(
            label,
            movement.descripcion?.takeIf { it.isNotBlank() },
            MovementDirection.NONE
        )
    }
}

internal fun disputeSolutionLabel(code: String?): String =
    when (code.orEmpty().trim().uppercase(Locale.ROOT)) {
        "PAGO_ESTUDIANTE" -> "Pagarle al estudiante"
        "REEMBOLSO_CLIENTE" -> "Reembolsar al cliente"
        else -> humanizeCode(code, emptyValue = "Sin definir")
    }
