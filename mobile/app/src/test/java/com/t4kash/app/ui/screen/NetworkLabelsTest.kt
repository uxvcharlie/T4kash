package com.t4kash.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkLabelsTest {
    @Test
    fun knownCodes_haveTheirOwnLabel() {
        assertEquals("Publicación", postKindLabel("TEXTO"))
        assertEquals("Compartida", postKindLabel(" compartida "))
        assertEquals("Mi universidad", visibilityLabel("UNIVERSIDAD"))
    }

    @Test
    fun unknownCodes_areReadable() {
        assertEquals("Oferta de beca", postKindLabel("OFERTA_DE_BECA"))
        assertEquals("Publicación", postKindLabel(null))
        assertEquals("Solo egresados", visibilityLabel("SOLO_EGRESADOS"))
    }

    @Test
    fun counters_areSpokenInTheirNumber() {
        assertEquals("Reaccionar. 1 reacción", reactionsDescription(1, null))
        assertEquals("Tu reacción: Apoyo. 4 reacciones", reactionsDescription(4, "APOYO"))
        assertEquals("Tu reacción: Me asombra. 2 reacciones", reactionsDescription(2, "ME_ASOMBRA"))
        assertEquals("Ver 1 comentario", commentsDescription(1))
    }
}
