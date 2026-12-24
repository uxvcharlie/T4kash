package com.t4kash.app.ui.screen

import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.TaskDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpportunityActionTest {

    @Test
    fun openTask_offersToApply() {
        val action = action(task())

        assertEquals(OpportunityStep.APPLY, action.primary)
        assertEquals("Postularme", action.label)
        assertNull(action.secondary)
        assertNull(action.notice)
    }

    @Test
    fun ownTask_isManagedAndNeverAppliedTo() {
        val action = action(task(), userId = CLIENT_ID)

        assertEquals(OpportunityStep.REVIEW_APPLICATIONS, action.primary)
        assertEquals("Revisar postulaciones", action.label)
    }

    @Test
    fun ownExpiredTask_stillAllowsChoosingSomeone() {
        val action = action(task(status = "CERRADA"), userId = CLIENT_ID)

        assertEquals(OpportunityStep.REVIEW_APPLICATIONS, action.primary)
        assertTrue(action.notice!!.contains("plazo"))
    }

    @Test
    fun ownAssignedTask_opensTheJob() {
        val action = action(task("ASIGNADA"), userId = CLIENT_ID, job = job("EN_PROCESO"))

        assertEquals(OpportunityStep.OPEN_JOB, action.primary)
    }

    @Test
    fun ownQuickTask_hasNoApplicationsToReview() {
        val action = action(task(type = "RAPIDA"), userId = CLIENT_ID)

        assertNull(action.primary)
        assertTrue(action.notice!!.contains("tome"))
    }

    @Test
    fun ownCancelledTask_hasNothingToDo() {
        assertNull(action(task("CANCELADA"), userId = CLIENT_ID).primary)
    }

    @Test
    fun pendingApplication_canOnlyBeWithdrawn() {
        val action = action(task(), application = application("PENDIENTE"))

        assertNull(action.primary)
        assertEquals(OpportunityStep.WITHDRAW, action.secondary)
        assertTrue(action.notice!!.startsWith("Ya te postulaste"))
    }

    @Test
    fun pendingApplication_canBeWithdrawnAfterTheDeadline() {
        val action = action(task("CERRADA"), application = application("PENDIENTE"))

        assertEquals(OpportunityStep.WITHDRAW, action.secondary)
    }

    @Test
    fun acceptedApplication_opensTheJob() {
        val action = action(
            task("ASIGNADA"),
            application = application("ACEPTADA"),
            job = job("PENDIENTE_PAGO")
        )

        assertEquals(OpportunityStep.OPEN_JOB, action.primary)
    }

    @Test
    fun withdrawnOrRejectedApplication_allowsAnotherAttempt() {
        listOf("RETIRADA", "RECHAZADA", "CANCELADA_LIMITE").forEach { status ->
            val action = action(task(), application = application(status))

            assertEquals(status, OpportunityStep.APPLY, action.primary)
            assertEquals("Volver a postularme", action.label)
            assertTrue(action.notice!!.contains("2 de 3"))
        }
    }

    @Test
    fun thirdAttempt_wasTheLastOne() {
        val action = action(task(), application = application("RECHAZADA", attempt = 3))

        assertNull(action.primary)
        assertTrue(action.notice!!.contains("tres intentos"))
    }

    @Test
    fun assignedClosedAndCancelledTasks_sayWhyTheyAreNotAvailable() {
        val notices = listOf("ASIGNADA", "CERRADA", "CANCELADA").map { status ->
            val action = action(task(status))
            assertNull(status, action.primary)
            action.notice
        }

        assertEquals(3, notices.filterNotNull().distinct().size)
    }

    @Test
    fun deadlineInThePast_countsAsExpiredEvenIfStillPublished() {
        val action = action(task(applicationDeadline = "2026-12-24T09:59:59"))

        assertNull(action.primary)
        assertTrue(action.notice!!.contains("plazo"))
    }

    @Test
    fun unverifiedStudent_verifiesFirstButCanStillApply() {
        val action = action(task(), isVerified = false)

        assertEquals(OpportunityStep.VERIFY, action.primary)
        assertEquals(OpportunityStep.APPLY, action.secondary)
    }

    @Test
    fun unverifiedStudent_cannotTakeAQuickTask() {
        val action = action(task(type = "RAPIDA"), isVerified = false)

        assertEquals(OpportunityStep.VERIFY, action.primary)
        assertNull(action.secondary)
    }

    @Test
    fun unknownVerification_doesNotGetInTheWay() {
        assertEquals(OpportunityStep.APPLY, action(task(), isVerified = null).primary)
    }

    @Test
    fun quickTask_isTakenInsteadOfAppliedTo() {
        assertEquals(OpportunityStep.CLAIM, action(task(type = "RAPIDA")).primary)
    }

    @Test
    fun twoJobsInProgress_leaveNoRoomForAnother() {
        val jobs = listOf(
            job("PENDIENTE_PAGO", id = 1).copy(idTarea = 70),
            job("PAGO_EFECTIVO_PENDIENTE", id = 2).copy(idTarea = 71),
            job("FINALIZADO", id = 3).copy(idTarea = 72)
        )
        assertEquals(2, activeJobCount(jobs, STUDENT_ID))
        assertEquals(0, activeJobCount(jobs, CLIENT_ID))

        val action = action(task(), activeJobs = 2)

        assertNull(action.primary)
        assertTrue(action.notice!!.contains("dos trabajos"))
    }

    @Test
    fun accountWithoutStudentProfile_isToldWhy() {
        val action = action(task(), isStudent = false)

        assertNull(action.primary)
        assertTrue(action.notice!!.contains("estudiante"))
    }

    @Test
    fun whileTheHistoryLoads_itDoesNotOfferToApply() {
        val action = action(task(), isChecking = true)

        assertNull(action.primary)
        assertTrue(action.isChecking)
    }

    @Test
    fun unknownCodes_offerNothingAndShowNoRawCode() {
        val unknownTask = action(task("EN_PAUSA_ADMIN"))
        assertNull(unknownTask.primary)
        assertTrue('_' !in unknownTask.notice!!)

        val unknownApplication = action(task(), application = application("EN_ESPERA_LEGAL"))
        assertNull(unknownApplication.primary)
        assertNull(unknownApplication.secondary)
        assertTrue(unknownApplication.notice!!.contains("En espera legal"))
    }

    private fun action(
        task: TaskDto,
        userId: Int = STUDENT_ID,
        isStudent: Boolean = true,
        application: ApplicationDto? = null,
        job: JobDto? = null,
        activeJobs: Int = 0,
        isVerified: Boolean? = true,
        isChecking: Boolean = false
    ) = opportunityAction(
        task = task,
        userId = userId,
        isStudent = isStudent,
        application = application,
        job = job,
        activeJobs = activeJobs,
        isVerified = isVerified,
        isChecking = isChecking,
        now = NOW
    )
}
