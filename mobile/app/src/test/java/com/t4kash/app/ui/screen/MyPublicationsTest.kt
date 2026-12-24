package com.t4kash.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MyPublicationsTest {
    private val now = requireNotNull(nicaraguaMillis(NOW))

    @Test
    fun reviewLabel_saysHowManyAreWaiting() {
        assertEquals("Revisar 1 postulación", reviewLabel(task(), pending = 1))
        assertEquals("Revisar 3 postulaciones", reviewLabel(task(), pending = 3))
        assertEquals("Ver postulaciones", reviewLabel(task(), pending = 0))
        assertEquals("Ver postulaciones", reviewLabel(task(), pending = null))
    }

    @Test
    fun reviewLabel_isMissingWhenThereIsNothingToReview() {
        assertNull(reviewLabel(task(type = "RAPIDA"), pending = null))
        assertNull(reviewLabel(task("CANCELADA"), pending = null))
    }

    @Test
    fun deadline_isReadInNicaraguaTime() {
        assertEquals(
            "Se cierra en 6 días",
            deadlineSummary(task(applicationDeadline = "2026-12-30T10:00:00"), now)
        )
        assertEquals(
            "Se cierra en 1 hora",
            deadlineSummary(task(applicationDeadline = "2026-12-24T11:20:00"), now)
        )
        assertEquals(
            "Se cierra en menos de una hora",
            deadlineSummary(task(applicationDeadline = "2026-12-24T10:20:00"), now)
        )
        assertEquals(
            "El plazo terminó",
            deadlineSummary(task(applicationDeadline = "2026-12-24T09:20:00"), now)
        )
    }

    @Test
    fun deadline_onlyMattersWhileTheTaskIsOpen() {
        assertNull(deadlineSummary(task("ASIGNADA"), now))
        assertNull(deadlineSummary(task("CODIGO_NUEVO"), now))
        assertNull(deadlineSummary(task(applicationDeadline = null), now))
    }

    @Test
    fun unknownStatus_isOnlyListedUnderAll() {
        val unknown = task("EN_PAUSA")

        assertEquals(
            listOf(PublicationFilter.ALL),
            PublicationFilter.entries.filter { it.matches(unknown) }
        )
        assertTrue(PublicationFilter.CANCELLED.matches(task("CANCELADA")))
        assertEquals(PublicationFilter.ALL, PublicationFilter.fromRoute("LO_QUE_SEA"))
    }
}
