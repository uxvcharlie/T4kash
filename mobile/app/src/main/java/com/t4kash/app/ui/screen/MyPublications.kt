package com.t4kash.app.ui.screen

import com.t4kash.app.ui.model.TaskDto
import java.util.concurrent.TimeUnit

/** Texto del botón que lleva a las postulaciones, o `null` si esa tarea no las recibe. */
internal fun reviewLabel(task: TaskDto, pending: Int?): String? = when {
    task.isQuickTask || task.hasStatus("CANCELADA") -> null
    pending == null || pending == 0 -> "Ver postulaciones"
    pending == 1 -> "Revisar 1 postulación"
    else -> "Revisar $pending postulaciones"
}

/** Cuánto falta para que se cierre, solo mientras la tarea sigue abierta. */
internal fun deadlineSummary(task: TaskDto, now: Long): String? {
    if (!task.hasStatus("PUBLICADA")) return null
    val remaining = (nicaraguaMillis(task.fechaLimitePostulacion) ?: return null) - now
    val days = TimeUnit.MILLISECONDS.toDays(remaining)
    val hours = TimeUnit.MILLISECONDS.toHours(remaining)
    return when {
        remaining <= 0 -> "El plazo terminó"
        days == 1L -> "Se cierra en 1 día"
        days > 1 -> "Se cierra en $days días"
        hours == 1L -> "Se cierra en 1 hora"
        hours > 1 -> "Se cierra en $hours horas"
        else -> "Se cierra en menos de una hora"
    }
}

internal enum class PublicationFilter(val label: String, private val status: String?) {
    ALL("Todas", null),
    ACTIVE("Abiertas", "PUBLICADA"),
    ASSIGNED("Asignadas", "ASIGNADA"),
    CLOSED("Cerradas", "CERRADA"),
    CANCELLED("Canceladas", "CANCELADA");

    fun matches(task: TaskDto): Boolean = status == null || task.hasStatus(status)

    companion object {
        /** [route] es el código del estado o el nombre del filtro. */
        fun fromRoute(route: String): PublicationFilter = entries.firstOrNull {
            it.status.equals(route, ignoreCase = true) || it.name.equals(route, ignoreCase = true)
        } ?: ALL
    }
}
