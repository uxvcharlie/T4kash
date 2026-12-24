package com.t4kash.app.ui.screen

import com.t4kash.app.ui.isSameLocalDay
import com.t4kash.app.ui.messageDayLabel
import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.viewmodel.PendingMessage
import java.util.Date
import java.util.TimeZone

/** Una fila de la conversación. [key] no cambia mientras la fila sea la misma. */
internal sealed interface ConversationRow {
    val key: String

    data class Day(val label: String, override val key: String) : ConversationRow

    data class Message(val message: MessageDto) : ConversationRow {
        override val key = "message-${message.idMensaje}"
    }

    data class Pending(val message: PendingMessage) : ConversationRow {
        override val key = "pending-${message.localId}"
    }
}

/** Mensajes en orden, con un título por día. Los que no salieron van siempre al final. */
internal fun conversationRows(
    messages: List<MessageDto>,
    pending: List<PendingMessage>,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault()
): List<ConversationRow> = buildList {
    messages.forEachIndexed { index, message ->
        val previous = messages.getOrNull(index - 1)
        if (previous == null || !isSameLocalDay(previous.fechaEnvio, message.fechaEnvio, zone)) {
            add(
                ConversationRow.Day(
                    label = messageDayLabel(message.fechaEnvio, now, zone),
                    key = "day-${message.idMensaje}"
                )
            )
        }
        add(ConversationRow.Message(message))
    }
    pending.forEach { add(ConversationRow.Pending(it)) }
}

/** "3 mensajes sin leer", o que no hay nada pendiente. */
internal fun unreadSummary(unread: Long): String = when (unread) {
    0L -> "Estás al día"
    1L -> "1 mensaje sin leer"
    else -> "$unread mensajes sin leer"
}

internal fun unreadNotificationsSummary(unread: Int): String = when (unread) {
    0 -> "No tenés avisos sin leer"
    1 -> "1 sin leer"
    else -> "$unread sin leer"
}
