package com.t4kash.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostTaskFormTest {
    private val now = requireNotNull(nicaraguaMillis(NOW))
    private val valid = PostTaskForm(
        title = "Afiche para la feria",
        description = "Necesito un afiche a color en tamaño A3.",
        budget = "500",
        applicationDeadline = now + HOUR,
        taskDeadline = now + 2 * HOUR,
        categoryId = 3
    )

    @Test
    fun amounts_acceptCommaOrPointAsDecimal() {
        mapOf(
            "500" to 500.0,
            "500.5" to 500.5,
            "500,50" to 500.5,
            " C$ 1,500.50 " to 1500.5,
            "1.500,50" to 1500.5,
            "1,500" to 1500.0,
            "1.500" to 1500.0,
            "1,250,000" to 1_250_000.0,
            "0.75" to 0.75,
            ".5" to 0.5
        ).forEach { (text, expected) ->
            assertEquals(text, expected, parseAmount(text)!!, 0.0)
        }
    }

    @Test
    fun amounts_rejectWhatCannotBeRead() {
        listOf("", " ", "abc", "-5", "12.345,6,7", "1,50,00", "1.2345", "0,500", "5e3", ".", "1,2.3")
            .forEach { assertNull(it, parseAmount(it)) }
    }

    @Test
    fun amountText_goesBackToTheSameAmount() {
        listOf(500.0, 500.5, 1234567.89, 0.05).forEach {
            assertEquals(it, parseAmount(amountText(it))!!, 0.0)
        }
        assertEquals("500", amountText(500.0))
    }

    @Test
    fun emptyForm_explainsEveryFieldInScreenOrder() {
        val errors = PostTaskForm().errors(now)

        assertEquals(
            listOf(
                PostTaskField.TITLE,
                PostTaskField.DESCRIPTION,
                PostTaskField.CATEGORY,
                PostTaskField.BUDGET,
                PostTaskField.APPLICATION_DEADLINE,
                PostTaskField.TASK_DEADLINE
            ),
            errors.keys.toList()
        )
    }

    @Test
    fun validForm_hasNoErrors() {
        assertTrue(valid.errors(now).isEmpty())
    }

    @Test
    fun budget_mustBePositiveAndFitTheServer() {
        listOf("0", "0.00", "100000000").forEach {
            assertEquals(
                it,
                setOf(PostTaskField.BUDGET),
                valid.copy(budget = it).errors(now).keys
            )
        }
    }

    @Test
    fun deadlines_mustBeInTheFutureAndInOrder() {
        assertEquals(
            setOf(PostTaskField.APPLICATION_DEADLINE),
            valid.copy(applicationDeadline = now).errors(now).keys
        )
        assertEquals(
            setOf(PostTaskField.TASK_DEADLINE),
            valid.copy(taskDeadline = valid.applicationDeadline).errors(now).keys
        )
    }

    @Test
    fun inPersonTask_needsAPlace() {
        val inPerson = valid.copy(modality = "PRESENCIAL")

        assertEquals(setOf(PostTaskField.LOCATION), inPerson.errors(now).keys)
        assertTrue(inPerson.copy(latitude = 12.1, longitude = -86.2).errors(now).isEmpty())
    }

    @Test
    fun quickTask_isInPersonHasNoDatesAndHasAMaximum() {
        val quick = valid.copy(
            opportunityType = "RAPIDA",
            modality = "REMOTA",
            applicationDeadline = null,
            taskDeadline = null,
            latitude = 12.1,
            longitude = -86.2
        )

        assertTrue(quick.errors(now).isEmpty())
        assertEquals("PRESENCIAL", quick.toRequest(now)!!.modalidad)
        assertEquals("2026-12-25T10:00:00", quick.toRequest(now)!!.fechaLimitePostulacion)
        assertEquals(
            setOf(PostTaskField.BUDGET),
            quick.copy(budget = "1000.01").errors(now).keys
        )
    }

    @Test
    fun request_usesNicaraguaTimeAndTrimsTheText() {
        val request = valid.copy(title = "  Afiche  ", budget = "1.500,50").toRequest(now)!!

        assertEquals("Afiche", request.titulo)
        assertEquals(1500.5, request.presupuesto, 0.0)
        assertEquals("2026-12-24T11:00:00", request.fechaLimitePostulacion)
        assertEquals("2026-12-24T12:00:00", request.fechaLimite)
    }

    @Test
    fun remoteTask_neverSendsTheChosenPlace() {
        val request = valid
            .copy(latitude = 12.1, longitude = -86.2, address = "Del parque, 2 c. al sur")
            .toRequest(now)!!

        assertNull(request.latitud)
        assertNull(request.longitud)
        assertNull(request.direccionReferencia)
    }

    @Test
    fun invalidForm_isNeverSent() {
        assertNull(PostTaskForm().toRequest(now))
    }

    @Test
    fun editing_keepsCodesThisVersionDoesNotKnow() {
        val form = task(type = "PASANTIA", modality = "EN_BUS").toForm()

        assertFalse(form.isQuick)
        assertEquals("PASANTIA", form.opportunityType)
        assertEquals("EN_BUS", form.modality)
    }

    @Test
    fun editing_startsWithTheSavedValues() {
        val form = task(modality = "REMOTO").toForm()

        assertEquals("REMOTA", form.modality)
        assertEquals("500", form.budget)
        assertEquals(nicaraguaMillis("2026-12-30T10:00:00"), form.applicationDeadline)
        assertTrue(form.errors(now).isEmpty())
    }

    @Test
    fun draft_survivesBeingSavedAndRestored() {
        val draft = valid.copy(latitude = 12.1, longitude = -86.2, address = "Portón azul")

        assertEquals(draft, restoreForm(draft.toSavedList()))
        assertEquals(PostTaskForm(), restoreForm(PostTaskForm().toSavedList()))
    }

    @Test
    fun cost_addsTheClientFeeAndIsUnknownWithoutAnAmount() {
        val cost = publishingCost(valid)!!

        assertEquals(550.0, cost.total, 0.0)
        assertEquals(75.0, cost.commission, 0.0)
        assertEquals(475.0, cost.studentReceives, 0.0)
        assertNull(publishingCost(valid.copy(budget = "abc")))
        assertNull(publishingCost(valid.copy(budget = "0")))
    }

    @Test
    fun cost_ofAQuickTaskHasNoFeeBecauseItIsPaidInCash() {
        val cost = publishingCost(valid.copy(opportunityType = "RAPIDA"))!!

        assertEquals(500.0, cost.total, 0.0)
        assertEquals(0.0, cost.commission, 0.0)
        assertEquals(500.0, cost.studentReceives, 0.0)
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
