package com.t4kash.app.ui.screen

import com.t4kash.app.ui.model.ReportDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReportLabelsTest {
    @Test
    fun labels_neverShowRawCodes() {
        assertEquals("Posible estafa", reportCategoryLabel("POSIBLE_ESTAFA"))
        assertEquals("Suplantacion de identidad", reportCategoryLabel("SUPLANTACION_DE_IDENTIDAD"))
        assertEquals("Sin motivo", reportCategoryLabel(null))
        assertEquals("Sin revisar", reportStatusLabel("PENDIENTE").text)
        assertEquals("Escalado a soporte", reportStatusLabel("ESCALADO_A_SOPORTE").text)
        assertFalse(personReportCategories.any { it.code == "PUBLICACION_DUPLICADA" })
    }

    @Test
    fun subject_isTheTaskOrThePerson() {
        assertEquals("Mudanza", reportSubject(report(taskId = 4, title = "Mudanza")))
        assertEquals("Publicación #4", reportSubject(report(taskId = 4)))
        assertEquals(
            "Persona: luis@uni.edu.ni",
            reportSubject(report(userId = 7, email = "luis@uni.edu.ni"))
        )
        assertEquals("Persona #7", reportSubject(report(userId = 7)))
    }

    private fun report(
        taskId: Int? = null,
        title: String? = null,
        userId: Int? = null,
        email: String? = null
    ) = ReportDto(
        idReporte = 1,
        idUsuarioReporta = 1,
        correoReporta = null,
        idUsuarioReportado = userId,
        correoReportado = email,
        idTarea = taskId,
        tituloTarea = title,
        motivo = "",
        descripcion = null,
        estadoReporte = "PENDIENTE",
        fechaReporte = "2026-12-24T10:00:00",
        tipoReporte = "",
        categoriaReporte = "OTRO"
    )
}
