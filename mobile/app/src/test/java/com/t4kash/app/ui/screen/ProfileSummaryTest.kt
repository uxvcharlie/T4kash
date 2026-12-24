package com.t4kash.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileSummaryTest {
    @Test
    fun jobs_areCountedInWords() {
        assertEquals("Todavía no tenés trabajos", jobsSummary(0, 0))
        assertEquals("1 trabajo, terminado", jobsSummary(1, 1))
        assertEquals("5 trabajos, 1 terminado", jobsSummary(5, 1))
        assertEquals("5 trabajos, 0 terminados", jobsSummary(5, 0))
    }

    @Test
    fun publications_areCountedInWords() {
        assertEquals("Todavía no publicaste", publicationsSummary(0, 0))
        assertEquals("1 publicación, activa", publicationsSummary(1, 1))
        assertEquals("3 publicaciones, 2 activas", publicationsSummary(3, 2))
    }

    @Test
    fun rating_isReadAsASentence() {
        assertEquals("4.8 de 5, 12 calificaciones", ratingSummary(4.8, 12))
        assertEquals("5.0 de 5, 1 calificación", ratingSummary(5.0, 1))
    }
}
