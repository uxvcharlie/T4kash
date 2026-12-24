package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.MessageDto

/**
 * Mensaje escrito que el servidor todavía no confirmó. Vive aparte de los recibidos porque
 * la conversación se vuelve a cargar cada pocos segundos y lo borraría.
 */
data class PendingMessage(
    val localId: Int,
    val conversationId: Int,
    val content: String,
    /** Último mensaje que se conocía al escribirlo. Sirve para reconocerlo si sí llegó. */
    val lastKnownMessageId: Int,
    /** Por qué no salió; `null` mientras se está enviando. */
    val error: String? = null
) {
    val hasFailed: Boolean
        get() = error != null
}

/**
 * Saca de la cola los que ya están en la conversación: pasa cuando se corta la conexión
 * después de enviar. Sin esto, reintentar un mensaje que sí llegó lo duplica.
 */
internal fun List<PendingMessage>.withoutDelivered(
    conversationId: Int,
    messages: List<MessageDto>
): List<PendingMessage> {
    val claimed = mutableSetOf<Int>()
    val waiting = filterNot { pending ->
        val delivered = messages.firstOrNull {
            pending.conversationId == conversationId &&
                it.propio &&
                it.idMensaje > pending.lastKnownMessageId &&
                it.contenido.trim() == pending.content &&
                it.idMensaje !in claimed
        }
        delivered != null && claimed.add(delivered.idMensaje)
    }
    val lastClaimed = claimed.maxOrNull() ?: return this
    return waiting.afterMessage(conversationId, lastClaimed)
}

/** Un mensaje ya reconocido no puede contar como otro igual que sigue en la cola. */
internal fun List<PendingMessage>.afterMessage(
    conversationId: Int,
    messageId: Int
): List<PendingMessage> = map {
    if (it.conversationId == conversationId) {
        it.copy(lastKnownMessageId = maxOf(it.lastKnownMessageId, messageId))
    } else {
        it
    }
}
