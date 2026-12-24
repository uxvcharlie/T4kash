package com.t4kash.app.ui.screen

import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.JobDto
import java.util.Locale

internal enum class JobGroup(val title: String) {
    MY_TURN("Te toca a vos"),
    WAITING("En curso"),
    CLOSED("Terminados")
}

internal data class JobListItem(
    val job: JobDto,
    val role: JobRole,
    val step: JobStep
)

/**
 * Los trabajos de la persona, primero los que esperan algo de ella. Dentro de cada grupo
 * abierto van antes los vencidos y después los de plazo más cercano.
 */
internal fun groupJobs(
    jobs: List<JobDto>,
    userId: Int?,
    deliveries: Map<Int, List<DeliveryDto>>,
    now: String
): Map<JobGroup, List<JobListItem>> {
    val items = jobs.mapNotNull { job ->
        val role = job.roleOf(userId) ?: return@mapNotNull null
        val step = jobStep(job, role, deliveries[job.idTrabajo], hasRated = null, now = now)
        JobListItem(job, role, step)
    }
    val byGroup = items.groupBy { item ->
        when {
            item.job.isClosed -> JobGroup.CLOSED
            item.step.turn == JobTurn.MINE -> JobGroup.MY_TURN
            else -> JobGroup.WAITING
        }
    }
    val openOrder = compareByDescending<JobListItem> { it.step.overdue }
        .thenBy { it.job.fechaEntregaEsperada ?: NO_DEADLINE }
    return JobGroup.entries.mapNotNull { group ->
        val groupItems = byGroup[group] ?: return@mapNotNull null
        group to if (group == JobGroup.CLOSED) {
            groupItems.sortedByDescending { it.job.fechaInicio }
        } else {
            groupItems.sortedWith(openOrder)
        }
    }.toMap()
}

private val JobDto.isClosed: Boolean
    get() = estadoTrabajo.trim().uppercase(Locale.ROOT) in CLOSED_STATES

private val CLOSED_STATES = setOf("FINALIZADO", "CANCELADO", "CANCELADO_DISPUTA")

/** Ordena los que no tienen plazo después de cualquier fecha. */
private const val NO_DEADLINE = "9999"
