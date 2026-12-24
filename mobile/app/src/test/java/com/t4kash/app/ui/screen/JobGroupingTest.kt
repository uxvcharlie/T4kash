package com.t4kash.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JobGroupingTest {

    @Test
    fun jobsWaitingForMe_goFirstAndOverdueOnesBeforeTheRest() {
        val jobs = listOf(
            job("FINALIZADO", id = 1),
            job("EN_PROCESO", id = 2, deadline = "2026-12-30T10:00:00"),
            job("EN_PROCESO", id = 3, deadline = "2026-12-10T10:00:00"),
            job("EN_PROCESO", id = 4, deadline = null),
            job("EN_PROCESO", id = 5, deadline = "2026-12-26T10:00:00"),
            job("PENDIENTE_PAGO", protectedPayment("PENDIENTE_PAGO"), id = 6)
        )

        val groups = groupJobs(jobs, STUDENT_ID, emptyMap(), NOW)

        assertEquals(
            listOf(JobGroup.MY_TURN, JobGroup.WAITING, JobGroup.CLOSED),
            groups.keys.toList()
        )
        assertEquals(listOf(3, 5, 2, 4), groups.ids(JobGroup.MY_TURN))
        assertEquals(listOf(6), groups.ids(JobGroup.WAITING))
        assertEquals(listOf(1), groups.ids(JobGroup.CLOSED))
    }

    @Test
    fun pendingDelivery_movesTheJobToTheClient() {
        val jobs = listOf(job("EN_PROCESO", id = 2), job("EN_PROCESO", id = 3))
        val deliveries = mapOf(3 to listOf(delivery("ENVIADA")))

        val groups = groupJobs(jobs, CLIENT_ID, deliveries, NOW)

        assertEquals(listOf(3), groups.ids(JobGroup.MY_TURN))
        assertEquals(listOf(2), groups.ids(JobGroup.WAITING))
    }

    @Test
    fun jobsOfOtherPeople_areNotListed() {
        assertTrue(groupJobs(listOf(job("EN_PROCESO")), 99, emptyMap(), NOW).isEmpty())
    }

    private fun Map<JobGroup, List<JobListItem>>.ids(group: JobGroup) =
        getValue(group).map { it.job.idTrabajo }
}
