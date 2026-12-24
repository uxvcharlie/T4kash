package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.humanizeCode
import java.util.Locale

internal data class NetworkOption(val code: String, val label: String)

internal val networkPostKinds = listOf(
    NetworkOption("TEXTO", "Publicación"),
    NetworkOption("PREGUNTA", "Pregunta"),
    NetworkOption("PROYECTO", "Proyecto"),
    NetworkOption("LOGRO", "Logro"),
    NetworkOption("RECURSO", "Recurso"),
    NetworkOption("EVENTO", "Evento")
)

internal val networkVisibilities = listOf(
    NetworkOption("PUBLICA", "Todos"),
    NetworkOption("CONEXIONES", "Conexiones"),
    NetworkOption("UNIVERSIDAD", "Mi universidad")
)

internal val networkReactions = listOf(
    NetworkOption("ME_GUSTA", "Me gusta"),
    NetworkOption("APOYO", "Apoyo"),
    NetworkOption("CELEBRAR", "Celebrar"),
    NetworkOption("INTERESA", "Me interesa")
)

/** Tipo de publicación. Un código que la app no conoce sale legible, nunca crudo. */
internal fun postKindLabel(code: String?): String = when {
    code.matches("COMPARTIDA") -> "Compartida"
    else -> networkPostKinds.labelOf(code) ?: humanizeCode(code, emptyValue = "Publicación")
}

internal fun visibilityLabel(code: String?): String =
    networkVisibilities.labelOf(code) ?: humanizeCode(code, emptyValue = "Todos")

/** Para TalkBack: "3 reacciones, tocá para reaccionar", o la tuya si ya reaccionaste. */
internal fun reactionsDescription(total: Long, mine: String?): String {
    val count = if (total == 1L) "1 reacción" else "$total reacciones"
    val own = mine?.let {
        networkReactions.labelOf(it) ?: humanizeCode(it, emptyValue = "Reaccionaste")
    }
    return if (own == null) "Reaccionar. $count" else "Tu reacción: $own. $count"
}

internal fun commentsDescription(total: Long): String = when (total) {
    0L -> "Comentar. Todavía no hay comentarios"
    1L -> "Ver 1 comentario"
    else -> "Ver $total comentarios"
}

private fun List<NetworkOption>.labelOf(code: String?): String? =
    firstOrNull { code.matches(it.code) }?.label

private fun String?.matches(code: String): Boolean =
    orEmpty().trim().uppercase(Locale.ROOT) == code
