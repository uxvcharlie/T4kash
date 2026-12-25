package com.t4kash.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PayoutAccountFormTest {
    private fun form(
        bank: String? = "BAC",
        type: String? = "AHORRO",
        holder: String = " Luis Mora ",
        number: String = "0011-2233 44",
        repeated: String = "0011223344",
        password: String = "clave12345"
    ) = PayoutAccountForm(bank, type, holder, number, repeated, password)

    @Test
    fun complete_sendsOnlyDigitsAndKeepsLeadingZeros() {
        val request = form().toRequest()!!
        assertEquals("0011223344", request.numeroCuenta)
        assertEquals("Luis Mora", request.titular)
        assertEquals("BAC", request.banco)
    }

    @Test
    fun empty_marksEveryFieldInScreenOrder() {
        val form = form(null, null, "", "", "", "")
        assertEquals(PayoutAccountField.entries, form.errors().keys.toList())
        assertNull(form.toRequest())
    }

    @Test
    fun number_hasBetweenSixAndTwentyDigits() {
        fun error(number: String) =
            form(number = number, repeated = number).errors()[PayoutAccountField.NUMBER]

        assertTrue(error("12345").orEmpty().contains("Escribiste 5"))
        assertNull(error("123456"))
        assertNull(error("1".repeat(20)))
        assertTrue(error("1".repeat(21)).orEmpty().contains("Escribiste 21"))
        assertTrue(error("12A456").orEmpty().contains("solo números"))
        assertTrue(error("١٢٣٤٥٦").orEmpty().contains("solo números"))
    }

    @Test
    fun differentNumbers_areNotSent() {
        val form = form(repeated = "0011223345")
        assertEquals(setOf(PayoutAccountField.REPEATED_NUMBER), form.errors().keys)
        assertNull(form.toRequest())
    }

    @Test
    fun number_isNotInTheTextOfTheObjectsThatCarryIt() {
        val form = form()
        listOf(form, form.toRequest()!!, adminWithdrawal(1, "EN_PROCESO")).forEach {
            assertFalse(it.toString().contains(ACCOUNT_NUMBER))
            assertFalse(it.toString().contains("clave12345"))
        }
    }

    @Test
    fun unknownCodes_areReadable() {
        assertEquals("BAC", bankName("BAC", "OTRO"))
        assertEquals("Atlántida", bankName(null, "atlantida"))
        assertEquals("Banco nuevo", bankName("", "BANCO_NUEVO"))
        assertEquals("Banco sin definir", bankName(null, null))
        assertEquals("Ahorro", accountTypeLabel("AHORRO"))
        assertEquals("Sin definir", accountTypeLabel(null))
        assertEquals("0011 2233 44", groupedAccountNumber("0011223344"))
    }
}
