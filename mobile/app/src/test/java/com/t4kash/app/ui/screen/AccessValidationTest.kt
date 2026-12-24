package com.t4kash.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessValidationTest {
    @Test
    fun email_isCheckedBeforeSending() {
        assertNull(emailError(" ana@uni.edu.ni "))
        assertEquals("Escribí tu correo.", emailError("  "))
        listOf("ana", "ana@", "@uni.edu.ni", "ana@uni", "ana lópez@uni.edu.ni").forEach {
            assertNotNull(it, emailError(it))
        }
    }

    @Test
    fun eachError_goesToItsOwnField() {
        assertEquals(
            LoginErrors(password = "Escribí tu contraseña."),
            loginErrors("ana@uni.edu.ni", "")
        )
        assertTrue(loginErrors("ana@uni.edu.ni", "x").isValid)

        val errors = registerErrors("Ana", " ", "ana@uni.edu.ni", true, "corta", "otra")
        assertNull(errors.firstName)
        assertNull(errors.email)
        assertNotNull(errors.lastName)
        assertNotNull(errors.career)
        assertNotNull(errors.password)
        assertNotNull(errors.confirmation)
        assertFalse(errors.isValid)
        assertTrue(
            registerErrors("Ana", "Ruiz", "a@uni.edu.ni", false, "clave1234", "clave1234").isValid
        )
    }

    @Test
    fun password_followsTheServerLimits() {
        assertNotNull(newPasswordError("1234567"))
        assertNull(newPasswordError("12345678"))
        assertNull(newPasswordError("a".repeat(72)))
        assertNotNull(newPasswordError("a".repeat(73)))
    }

    @Test
    fun code_hasSixDigits() {
        assertNull(codeError("123456"))
        assertNotNull(codeError("12345"))
        assertNotNull(codeError("12345a"))
    }

    @Test
    fun username_followsTheServerPattern() {
        listOf("ana", "ana.ruiz_9", "9ana").forEach { assertNull(it, usernameError(it)) }
        listOf("an", ".ana", "ana ruiz", "aña").forEach { assertNotNull(it, usernameError(it)) }
    }

    @Test
    fun resend_waitsOneMinute() {
        assertEquals(0, resendSecondsLeft(null, 5_000))
        assertEquals(60, resendSecondsLeft(1_000, 1_000))
        assertEquals(31, resendSecondsLeft(0, 29_500))
        assertEquals(1, resendSecondsLeft(0, 59_999))
        assertEquals(0, resendSecondsLeft(0, 60_000))
        // El reloj del teléfono puede retroceder: nunca se espera más de un minuto.
        assertEquals(60, resendSecondsLeft(500_000, 0))
    }
}
