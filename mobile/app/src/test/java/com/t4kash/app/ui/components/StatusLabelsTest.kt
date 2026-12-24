package com.t4kash.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StatusLabelsTest {
    @Test
    fun taskCodesHaveHumanLabels() {
        assertLabels(
            ::taskStatusLabel,
            "PUBLICADA" to "Publicada",
            "ASIGNADA" to "Asignada",
            "CERRADA" to "Cerrada",
            "CANCELADA" to "Cancelada"
        )
    }

    @Test
    fun jobCodesHaveHumanLabels() {
        assertLabels(
            { jobStatusLabel(it) },
            "PENDIENTE_PAGO" to "Pendiente de pago",
            "EN_PROCESO" to "En proceso",
            "PAGO_EFECTIVO_PENDIENTE" to "Efectivo por confirmar",
            "FINALIZADO" to "Finalizado",
            "CANCELADO" to "Cancelado",
            "CANCELADO_DISPUTA" to "Cancelado por disputa"
        )
    }

    @Test
    fun overdueOnlyAppliesToJobsInProgress() {
        assertEquals("Plazo vencido", jobStatusLabel("EN_PROCESO", overdue = true).text)
        assertEquals("Finalizado", jobStatusLabel("FINALIZADO", overdue = true).text)
        assertEquals(
            "Cancelado por disputa",
            jobStatusLabel("CANCELADO_DISPUTA", overdue = true).text
        )
    }

    @Test
    fun paymentCodesHaveHumanLabels() {
        assertLabels(
            ::paymentStatusLabel,
            "PENDIENTE_PAGO" to "Pendiente de pago",
            "PAGO_REGISTRADO" to "Pago registrado",
            "PAGO_EN_VERIFICACION" to "Pago en verificación",
            "FONDOS_RETENIDOS" to "Fondos retenidos",
            "PAGO_LIBERADO" to "Pago liberado",
            "PAGO_EXTERNO_PENDIENTE" to "Efectivo pendiente",
            "PAGO_EXTERNO_CONFIRMADO" to "Efectivo confirmado",
            "PAGO_FALLIDO" to "Pago fallido",
            "PAGO_CANCELADO" to "Pago cancelado",
            "PAGO_EXPIRADO" to "Pago expirado",
            "PAGO_REVOCADO" to "Pago revocado",
            "EN_DISPUTA" to "En disputa",
            "REEMBOLSADO" to "Reembolsado"
        )
    }

    @Test
    fun applicationCodesHaveHumanLabels() {
        assertLabels(
            ::applicationStatusLabel,
            "PENDIENTE" to "Pendiente",
            "ACEPTADA" to "Aceptada",
            "RECHAZADA" to "Rechazada",
            "CANCELADA_TAREA" to "Tarea cancelada",
            "CANCELADA_LIMITE" to "Cancelada por límite de trabajos"
        )
    }

    @Test
    fun walletAndDeliveryCodesHaveHumanLabels() {
        assertLabels(
            ::deliveryStatusLabel,
            "ENVIADA" to "Enviada",
            "APROBADA" to "Aprobada",
            "CAMBIOS_SOLICITADOS" to "Cambios solicitados"
        )
        assertLabels(
            ::disputeStatusLabel,
            "ABIERTA" to "Abierta",
            "NEGOCIACION" to "En negociación",
            "ESPERANDO_EVIDENCIA" to "Esperando evidencia",
            "EN_REVISION" to "En revisión",
            "RESUELTA_ESTUDIANTE" to "Resuelta a favor del estudiante",
            "RESUELTA_CLIENTE" to "Resuelta a favor del cliente"
        )
        assertEquals("Pago creado", movementTypeLabel("PAGO_CREADO"))
        assertEquals("Efectivo confirmado", movementTypeLabel("PAGO_EFECTIVO_CONFIRMADO"))
        assertEquals("Pago liberado por disputa", movementTypeLabel("PAGO_LIBERADO_DISPUTA"))
        assertEquals("Disputa abierta", movementTypeLabel("DISPUTA_ABIERTA"))
        assertEquals("Reembolso confirmado", movementTypeLabel("REEMBOLSO_CONFIRMADO"))
        assertEquals("Fondos retenidos", movementTypeLabel("FONDOS_RETENIDOS"))
        assertEquals("Pago liberado", movementTypeLabel("PAGO_LIBERADO"))
    }

    @Test
    fun modalityAndTypeCodesHaveHumanLabels() {
        assertEquals("Remota", modalityLabel("REMOTA"))
        assertEquals("Remota", modalityLabel("REMOTO"))
        assertEquals("Presencial", modalityLabel("PRESENCIAL"))
        assertEquals("Híbrida", modalityLabel("HIBRIDA"))
        assertEquals("Oportunidad", opportunityTypeLabel("TAREA"))
        assertEquals("Tarea rápida", opportunityTypeLabel("RAPIDA"))
        assertEquals("Pago protegido", paymentMethodLabel("PAGADITO"))
        assertEquals("Efectivo", paymentMethodLabel("EFECTIVO"))
    }

    @Test
    fun codesIgnoreCaseAndSpaces() {
        assertEquals("Híbrida", modalityLabel(" hibrida "))
        assertEquals("Publicada", taskStatusLabel("publicada").text)
    }

    @Test
    fun unknownCodeStaysReadableAndNeutral() {
        val label = paymentStatusLabel("EN_ESPERA_BANCO")

        assertEquals("En espera banco", label.text)
        assertEquals(T4StatusTone.NEUTRAL, label.tone)
        assertEquals("Al aire libre", modalityLabel("AL_AIRE_LIBRE"))
    }

    @Test
    fun missingCodeSaysSo() {
        assertEquals("Sin estado", taskStatusLabel(null).text)
        assertEquals("Sin estado", jobStatusLabel("  ").text)
        assertEquals("Sin definir", modalityLabel(null))
    }

    private fun assertLabels(
        label: (String?) -> T4StatusLabel,
        vararg expected: Pair<String, String>
    ) {
        expected.forEach { (code, text) ->
            assertEquals(code, text, label(code).text)
            assertFalse(code, label(code).text.contains('_'))
        }
    }
}
