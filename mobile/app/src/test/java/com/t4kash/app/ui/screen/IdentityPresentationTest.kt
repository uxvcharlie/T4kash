package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.model.IdentityVerificationStatusDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityPresentationTest {
    private val knownCodes = listOf(
        "NO_INICIADA", "PENDIENTE", "EN_PROCESO", "EN_REVISION", "APROBADA", "RECHAZADA",
        "EXPIRADA", "VENCIDA", "ABANDONADA", "REQUIERE_ACCION", "CANCELADA"
    )

    @Test
    fun onlyAnApprovedIdentity_looksVerified() {
        val verified = (knownCodes + listOf("OTRO_ESTADO", "", null))
            .filter { identityStatusLabel(it).tone == T4StatusTone.SUCCESS }

        assertEquals(listOf("APROBADA"), verified)
        assertEquals("Identidad verificada", identityStatusLabel(" aprobada ").text)
    }

    @Test
    fun unknownCodes_areReadableAndOfferNoAction() {
        assertEquals("En espera manual", identityStatusLabel("EN_ESPERA_MANUAL").text)
        assertEquals("Estado sin confirmar", identityStatusLabel(null).text)
        assertNull(identityAction("EN_ESPERA_MANUAL"))
        assertEquals("Texto del servidor", identityMessage(status("EN_ESPERA_MANUAL")))
    }

    @Test
    fun knownCodes_haveTheirOwnExplanation() {
        knownCodes.forEach { code ->
            assertTrue(code, identityMessage(status(code)) != "Texto del servidor")
        }
    }

    @Test
    fun action_dependsOnTheStatus() {
        assertEquals(IdentityAction.START, identityAction("NO_INICIADA"))
        assertEquals(IdentityAction.CONTINUE, identityAction("REQUIERE_ACCION"))
        assertEquals(IdentityAction.RETRY, identityAction("VENCIDA"))
        assertNull(identityAction("APROBADA"))
        assertNull(identityAction("EN_REVISION"))
    }

    private fun status(code: String) = IdentityVerificationStatusDto(
        idVerificacion = 1,
        estado = code,
        estadoProveedor = null,
        verificada = false,
        operacionesProtegidasHabilitadas = false,
        mensaje = "Texto del servidor",
        fechaInicio = null,
        fechaActualizacion = null,
        fechaDecision = null,
        fechaExpiracion = null
    )
}
