package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.T4StatusLabel
import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.components.humanizeCode
import com.t4kash.app.ui.model.ReportDto
import java.util.Locale

internal data class ReportCategory(val code: String, val label: String)

private val reportCategories = listOf(
    ReportCategory("CONTENIDO_INAPROPIADO", "Contenido inapropiado"),
    ReportCategory("POSIBLE_ESTAFA", "Posible estafa"),
    ReportCategory("INFORMACION_FALSA", "Información falsa"),
    ReportCategory("PUBLICACION_DUPLICADA", "Publicación duplicada"),
    ReportCategory("OTRO", "Otro motivo")
)

/** Motivos para reportar a una persona: "duplicada" solo tiene sentido en publicaciones. */
internal val personReportCategories =
    reportCategories.filterNot { it.code == "PUBLICACION_DUPLICADA" }

internal fun reportCategoryLabel(code: String?): String =
    reportCategories.firstOrNull { it.code == code.normalized() }?.label
        ?: humanizeCode(code, emptyValue = "Sin motivo")

internal fun reportStatusLabel(code: String?): T4StatusLabel = when (code.normalized()) {
    "PENDIENTE" -> T4StatusLabel("Sin revisar", T4StatusTone.PENDING)
    "RESUELTO" -> T4StatusLabel("Resuelto", T4StatusTone.SUCCESS)
    "DESCARTADO" -> T4StatusLabel("Descartado", T4StatusTone.NEUTRAL)
    else -> T4StatusLabel(humanizeCode(code, emptyValue = "Sin estado"), T4StatusTone.NEUTRAL)
}

/** Qué se reportó: el título de la tarea, o la persona si el reporte no es de una tarea. */
internal fun reportSubject(report: ReportDto): String = when {
    !report.tituloTarea.isNullOrBlank() -> report.tituloTarea
    report.idTarea != null -> "Publicación #${report.idTarea}"
    !report.correoReportado.isNullOrBlank() -> "Persona: ${report.correoReportado}"
    report.idUsuarioReportado != null -> "Persona #${report.idUsuarioReportado}"
    else -> "Sin publicación ni persona"
}

private fun String?.normalized(): String = orEmpty().trim().uppercase(Locale.ROOT)
