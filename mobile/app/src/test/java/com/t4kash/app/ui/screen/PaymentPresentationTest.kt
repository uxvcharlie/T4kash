package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.refundStatusLabel
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.WalletMovementDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentPresentationTest {

    @Test
    fun breakdown_showsEachSideItsOwnCommission() {
        val payment = protectedPayment("FONDOS_RETENIDOS")

        val client = paymentBreakdown(payment, JobRole.CLIENT)
        assertEquals(550.0, client.total, 0.0)
        assertEquals(50.0, client.commission, 0.0)
        assertEquals(500.0, client.net, 0.0)

        val student = paymentBreakdown(payment, JobRole.STUDENT)
        assertEquals(500.0, student.total, 0.0)
        assertEquals(25.0, student.commission, 0.0)
        assertEquals(475.0, student.net, 0.0)
    }

    @Test
    fun cashBreakdown_hasNoCommission() {
        JobRole.entries.forEach { role ->
            val breakdown = paymentBreakdown(cashPayment(), role)
            assertEquals(0.0, breakdown.commission, 0.0)
            assertEquals(500.0, breakdown.total, 0.0)
            assertEquals(500.0, breakdown.net, 0.0)
        }
    }

    @Test
    fun quote_matchesTheBackendRounding() {
        val quote = quotePayment(333.35, cash = false)
        assertEquals(33.34, quote.clientFee, 0.0)
        assertEquals(366.69, quote.total, 0.0)
        assertEquals(316.68, quote.studentReceives, 0.0)

        val cash = quotePayment(333.35, cash = true)
        assertEquals(333.35, cash.total, 0.0)
        assertEquals(333.35, cash.studentReceives, 0.0)
    }

    @Test
    fun amount_saysWhatHappenedWithTheMoney() {
        fun label(status: String, role: JobRole) =
            paymentAmount(protectedPayment(status), role).label

        assertEquals("Total a pagar", label("PENDIENTE_PAGO", JobRole.CLIENT))
        assertEquals("Vas a recibir", label("PENDIENTE_PAGO", JobRole.STUDENT))
        assertEquals("Recibiste", label("PAGO_LIBERADO", JobRole.STUDENT))
        assertEquals("No se cobró", label("CANCELADO", JobRole.CLIENT))
        assertEquals("Monto del trabajo", label("PAGO_EN_PAUSA", JobRole.CLIENT))
        val refund = paymentAmount(protectedPayment("REEMBOLSADO"), JobRole.STUDENT)
        assertEquals(LabeledAmount("Se reembolsa al cliente", 550.0), refund)
    }

    @Test
    fun walletOfAClient_showsWhatWasPaidAndWhatIsStillProtected() {
        val summary = walletSummary(
            wallet(
                protectedPayment("FONDOS_RETENIDOS"),
                protectedPayment("PAGO_LIBERADO"),
                cashPayment("PAGO_EXTERNO_CONFIRMADO"),
                protectedPayment("PENDIENTE_PAGO"),
                protectedPayment("REEMBOLSADO")
            ),
            CLIENT_ID
        )

        assertNull(summary.student)
        assertEquals(ClientTotals(paid = 1600.0, protectedAmount = 550.0), summary.client)
    }

    @Test
    fun walletOfAStudent_showsOnlyTheCommissionAlreadyDiscounted() {
        val summary = walletSummary(
            wallet(protectedPayment("PAGO_LIBERADO"), protectedPayment("FONDOS_RETENIDOS"))
                .copy(balanceDisponible = 475.0, fondosRetenidos = 475.0, totalGanado = 475.0),
            STUDENT_ID
        )

        assertNull(summary.client)
        assertEquals(StudentTotals(475.0, 475.0, 475.0, 25.0), summary.student)
    }

    @Test
    fun emptyWallet_stillShowsTheBalance() {
        val summary = walletSummary(wallet(), STUDENT_ID)

        assertNotNull(summary.student)
        assertNull(summary.client)
    }

    @Test
    fun movements_haveSignOnlyWhenMoneyMoved() {
        fun direction(code: String) = movementView(movement(code)).direction

        listOf("PAGO_CREADO", "PAGO_CANCELADO", "FONDOS_RETENIDOS", "DISPUTA_ABIERTA").forEach {
            assertEquals(it, MovementDirection.NONE, direction(it))
        }
        listOf(
            "PAGO_LIBERADO",
            "PAGO_LIBERADO_DISPUTA",
            "PAGO_EFECTIVO_CONFIRMADO",
            "REEMBOLSO_CONFIRMADO"
        ).forEach { assertEquals(it, MovementDirection.IN, direction(it)) }
        listOf("COBRO_DUPLICADO", "COBRO_TRAS_CANCELACION").forEach {
            assertEquals(it, MovementDirection.OUT, direction(it))
        }
    }

    @Test
    fun unknownMovement_isReadableAndKeepsItsDescription() {
        val view = movementView(movement("AJUSTE_MANUAL", "Corrección de saldo"))

        assertEquals(
            MovementView("Ajuste manual", "Corrección de saldo", MovementDirection.NONE),
            view
        )
    }

    @Test
    fun refundLabels_areNotRawCodes() {
        assertEquals("Reembolso pendiente", refundStatusLabel("PENDIENTE").text)
        assertEquals("Reembolso confirmado", refundStatusLabel("CONFIRMADO").text)
        assertEquals("En camino", refundStatusLabel("EN_CAMINO").text)
        assertEquals("Reembolsar al cliente", disputeSolutionLabel("REEMBOLSO_CLIENTE"))
    }

    private fun wallet(vararg payments: PaymentDto) = WalletDto(
        moneda = "NIO",
        balanceDisponible = 0.0,
        fondosRetenidos = 0.0,
        totalGanado = 0.0,
        pagos = payments.toList(),
        movimientos = emptyList(),
        disputas = emptyList(),
        reembolsos = emptyList(),
        desembolsos = emptyList()
    )

    private fun movement(code: String, description: String? = null) = WalletMovementDto(
        idTransaccion = 1,
        idPago = 3,
        tipoMovimiento = code,
        saldoAfectado = "NINGUNO",
        monto = 10.0,
        moneda = "NIO",
        estadoMovimiento = "REGISTRADO",
        proveedorPago = "PAGADITO",
        descripcion = description,
        fechaRegistro = NOW
    )
}
