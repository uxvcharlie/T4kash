package com.t4kash.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class IdentityAndAmountTest {
    @Test
    fun initialsUseTheFirstTwoWords() {
        assertEquals("AL", initialsOf("Andrea López"))
        assertEquals("ÁM", initialsOf("  ángela   maría Ruiz "))
        assertEquals("C", initialsOf("Carlos"))
    }

    @Test
    fun initialsSkipSymbols() {
        assertEquals("JP", initialsOf("(Juan) 🎓 Pérez"))
    }

    @Test
    fun missingNameUsesBrandInitials() {
        assertEquals("TK", initialsOf(null))
        assertEquals("TK", initialsOf("   "))
    }

    @Test
    fun spokenAmountReadsAsCordobas() {
        assertEquals("450 córdobas", spokenNioAmount(450.0))
        assertEquals("656 córdobas con 50 centavos", spokenNioAmount(656.5))
        assertEquals("1 córdoba con 1 centavo", spokenNioAmount(1.01))
        assertEquals("menos 4 córdobas con 20 centavos", spokenNioAmount(-4.2))
        assertEquals("0 córdobas", spokenNioAmount(0.0))
    }

    @Test
    fun unreadCounterIsCappedAndSpoken() {
        assertEquals("3", unreadBadgeText(3))
        assertEquals("99+", unreadBadgeText(140))
        assertEquals("1 mensaje sin leer", unreadBadgeDescription(1))
        assertEquals("140 mensajes sin leer", unreadBadgeDescription(140))
    }
}
