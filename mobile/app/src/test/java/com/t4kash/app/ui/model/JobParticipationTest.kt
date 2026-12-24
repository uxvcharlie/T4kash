package com.t4kash.app.ui.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JobParticipationTest {

    @Test
    fun client_isReadFromTheJob() {
        val job = parse("""{"idTrabajo":1,"idTarea":2,"idEstudiante":10,"idCliente":20,"tituloTarea":"Logo"}""")

        assertTrue(job.isClient(20))
        assertFalse(job.isClient(10))
        assertTrue(job.isStudent(10))
        assertEquals("Logo", job.displayTitle)
    }

    @Test
    fun oldServerWithoutTheNewFields_usesThePaymentOfTheJob() {
        val job = parse("""{"idTrabajo":1,"idTarea":2,"idEstudiante":10,"pago":{"idPago":4,"idCliente":20}}""")

        assertNull(job.idCliente)
        assertTrue(job.isClient(20))
        assertEquals("Trabajo #1", job.displayTitle)
    }

    @Test
    fun withoutSession_nobodyParticipates() {
        val job = parse("""{"idTrabajo":1,"idTarea":2,"idEstudiante":10}""")

        assertFalse(job.isClient(null))
        assertFalse(job.isStudent(null))
    }

    @Test
    fun notificationOfAnOldServer_hasNoDestination() {
        val notification = Gson().fromJson(
            """{"idNotificacion":1,"titulo":"Hola","mensaje":"","leida":false,"fechaCreacion":""}""",
            NotificationDto::class.java
        )

        assertNull(notification.tipo)
        assertNull(notification.idReferencia)
    }

    private fun parse(json: String): JobDto = Gson().fromJson(json, JobDto::class.java)
}
