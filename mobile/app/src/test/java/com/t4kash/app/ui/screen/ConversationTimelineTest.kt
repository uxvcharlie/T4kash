package com.t4kash.app.ui.screen

import com.t4kash.app.ui.apiInstant
import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.viewmodel.PendingMessage
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationTimelineTest {
    private val managua = TimeZone.getTimeZone("America/Managua")
    private val now = checkNotNull(apiInstant("2026-12-24T10:00:00"))

    @Test
    fun messages_areGroupedByDay() {
        val rows = conversationRows(
            messages = listOf(
                message(1, "2026-12-21T09:00:00"),
                message(2, "2026-12-23T23:59:00"),
                message(3, "2026-12-24T00:01:00"),
                message(4, "2026-12-24T08:00:00")
            ),
            pending = listOf(PendingMessage(7, 1, "Ya voy", 4, error = "Sin conexión")),
            now = now,
            zone = managua
        )

        assertEquals(
            listOf("Lunes 21 de diciembre", "1", "Ayer", "2", "Hoy", "3", "4", "Ya voy"),
            rows.map {
                when (it) {
                    is ConversationRow.Day -> it.label
                    is ConversationRow.Message -> it.message.idMensaje.toString()
                    is ConversationRow.Pending -> it.message.content
                }
            }
        )
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test
    fun emptyConversation_hasNoRows() {
        assertTrue(conversationRows(emptyList(), emptyList(), now, managua).isEmpty())
    }

    @Test
    fun unreadSummary_agreesInNumber() {
        assertEquals("Estás al día", unreadSummary(0))
        assertEquals("1 mensaje sin leer", unreadSummary(1))
        assertEquals("12 mensajes sin leer", unreadSummary(12))
        assertEquals("1 sin leer", unreadNotificationsSummary(1))
    }

    private fun message(id: Int, date: String) = MessageDto(
        idMensaje = id,
        idConversacion = 1,
        idUsuarioEmisor = 1,
        nombreEmisor = "Ana",
        nombreUsuarioEmisor = "ana",
        contenido = "Hola",
        fechaEnvio = date,
        leido = false,
        fechaLectura = null,
        propio = true
    )
}
