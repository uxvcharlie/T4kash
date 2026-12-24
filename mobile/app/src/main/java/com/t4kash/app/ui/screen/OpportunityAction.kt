package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.applicationStatusLabel
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.TaskDto

internal enum class OpportunityStep(val label: String) {
    REVIEW_APPLICATIONS("Revisar postulaciones"),
    OPEN_JOB("Ver el trabajo"),
    APPLY("Postularme"),
    CLAIM("Tomar esta tarea"),
    VERIFY("Verificar mi identidad"),
    WITHDRAW("Retirar postulación")
}

/** Lo que se puede hacer con una oportunidad y, si no se puede nada, por qué. */
internal data class OpportunityAction(
    val primary: OpportunityStep? = null,
    val secondary: OpportunityStep? = null,
    val notice: String? = null,
    val label: String? = primary?.label,
    val isChecking: Boolean = false
)

/**
 * Decide el botón principal del detalle. [application] es el último intento de la persona,
 * [job] el trabajo que salió de esta tarea y [isVerified] va en `null` si todavía no se
 * sabe. [now] es la hora de Nicaragua, con la forma de [nicaraguaNow].
 */
internal fun opportunityAction(
    task: TaskDto,
    userId: Int?,
    isStudent: Boolean,
    application: ApplicationDto?,
    job: JobDto?,
    activeJobs: Int,
    isVerified: Boolean?,
    isChecking: Boolean,
    now: String
): OpportunityAction {
    if (task.idCliente == userId) return ownerAction(task, job, now)
    if (application.hasStatus("ACEPTADA") || job?.isStudent(userId) == true) {
        return OpportunityAction(
            primary = OpportunityStep.OPEN_JOB.takeIf { job != null },
            notice = if (job != null) {
                "Este trabajo es tuyo."
            } else {
                "Te eligieron. El trabajo está en tu perfil, en Trabajos asignados."
            }
        )
    }
    if (application.hasStatus("PENDIENTE") && !task.hasStatus("CANCELADA")) {
        return OpportunityAction(
            secondary = OpportunityStep.WITHDRAW,
            notice = "Ya te postulaste. Te avisamos cuando el cliente decida."
        )
    }
    closedNotice(task, now)?.let { return OpportunityAction(notice = it) }
    if (isChecking) {
        return OpportunityAction(label = "Revisando tus postulaciones…", isChecking = true)
    }
    return openTaskAction(task, isStudent, application, activeJobs, isVerified)
}

private fun openTaskAction(
    task: TaskDto,
    isStudent: Boolean,
    application: ApplicationDto?,
    activeJobs: Int,
    isVerified: Boolean?
): OpportunityAction {
    val attempt = (application?.numeroIntento ?: 0) + 1
    return when {
        !isStudent -> OpportunityAction(
            notice = "Para tomar trabajos necesitás una cuenta de estudiante."
        )

        activeJobs >= MAX_ACTIVE_JOBS -> OpportunityAction(
            notice = "Ya tenés dos trabajos en curso. Terminá uno para tomar otro."
        )

        task.isQuickTask -> if (isVerified == false) {
            OpportunityAction(
                primary = OpportunityStep.VERIFY,
                notice = "Para tomar una tarea rápida primero verificá tu identidad."
            )
        } else {
            OpportunityAction(OpportunityStep.CLAIM)
        }

        application != null && RETRY_STATES.none(application::hasStatus) -> OpportunityAction(
            notice = "Tu postulación: " +
                "${applicationStatusLabel(application.estadoPostulacion).text}."
        )

        attempt > MAX_ATTEMPTS -> OpportunityAction(
            notice = "Ya usaste tus tres intentos para esta oportunidad."
        )

        isVerified == false -> OpportunityAction(
            primary = OpportunityStep.VERIFY,
            secondary = OpportunityStep.APPLY,
            notice = "Podés postularte, pero para que te elijan tenés que verificar tu identidad."
        )

        application != null -> OpportunityAction(
            primary = OpportunityStep.APPLY,
            notice = "Tu postulación anterior: " +
                applicationStatusLabel(application.estadoPostulacion).text.lowercase() +
                ". Este sería tu intento $attempt de $MAX_ATTEMPTS.",
            label = "Volver a postularme"
        )

        else -> OpportunityAction(OpportunityStep.APPLY)
    }
}

private fun ownerAction(task: TaskDto, job: JobDto?, now: String): OpportunityAction = when {
    job != null -> OpportunityAction(
        primary = OpportunityStep.OPEN_JOB,
        notice = "Ya elegiste quién hace este trabajo."
    )

    task.hasStatus("CANCELADA") -> OpportunityAction(notice = "Esta publicación está cancelada.")

    task.isQuickTask -> OpportunityAction(
        notice = closedNotice(task, now)
            ?: "Es tu publicación. Te avisamos cuando un estudiante la tome."
    )

    task.hasStatus("PUBLICADA") && isPast(task.fechaLimitePostulacion, now) ||
        task.hasStatus("CERRADA") -> OpportunityAction(
        primary = OpportunityStep.REVIEW_APPLICATIONS,
        notice = "El plazo para postularse terminó. Todavía podés elegir entre quienes " +
            "se postularon."
    )

    else -> OpportunityAction(OpportunityStep.REVIEW_APPLICATIONS)
}

/** Por qué la tarea no recibe a nadie más, o `null` si sigue abierta. */
private fun closedNotice(task: TaskDto, now: String): String? = when {
    task.hasStatus("ASIGNADA") -> "Ya eligieron a otra persona para este trabajo."
    task.hasStatus("CANCELADA") -> "Esta publicación se canceló."
    task.hasStatus("CERRADA") || isPast(task.fechaLimitePostulacion, now) ->
        "El plazo para postularse terminó."

    !task.hasStatus("PUBLICADA") -> "Por ahora esta oportunidad no recibe postulaciones."
    else -> null
}

/** Trabajos que ocupan uno de los dos cupos del estudiante, con las reglas del backend. */
internal fun activeJobCount(jobs: List<JobDto>, userId: Int?): Int = jobs.count { job ->
    job.isStudent(userId) &&
        ACTIVE_JOB_STATES.any { job.estadoTrabajo.equals(it, ignoreCase = true) }
}

internal fun remainingAttempts(application: ApplicationDto): Int =
    (MAX_ATTEMPTS - application.numeroIntento).coerceAtLeast(0)

internal val TaskDto.isQuickTask: Boolean
    get() = tipoOportunidad.equals(QUICK_TASK_TYPE, ignoreCase = true)

internal fun TaskDto.hasStatus(code: String): Boolean =
    estadoTarea.equals(code, ignoreCase = true)

private fun ApplicationDto?.hasStatus(code: String): Boolean =
    this?.estadoPostulacion.equals(code, ignoreCase = true)

internal const val QUICK_TASK_TYPE = "RAPIDA"
internal const val MAX_ATTEMPTS = 3
private const val MAX_ACTIVE_JOBS = 2
private val ACTIVE_JOB_STATES = listOf("EN_PROCESO", "PENDIENTE_PAGO", "PAGO_EFECTIVO_PENDIENTE")

// Con cualquier otro estado, el backend no admite un intento nuevo.
private val RETRY_STATES = listOf("RECHAZADA", "RETIRADA", "CANCELADA_LIMITE")
