package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.T4StatusLabel
import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.components.jobStatusLabel
import com.t4kash.app.ui.components.paymentStatusLabel
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.DeliveryReviewDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.PaymentDto
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal enum class JobRole { CLIENT, STUDENT }

/** De quién depende que el trabajo avance. */
internal enum class JobTurn { MINE, OTHER, PAGADITO, ADMIN, NOBODY }

internal enum class JobAction {
    PAY,
    CHECK_PAYMENT,
    DELIVER,
    REVIEW_DELIVERY,
    CONFIRM_CASH,
    RATE
}

/** En qué está el trabajo y qué sigue, visto por una de las dos partes. */
internal data class JobStep(
    val status: T4StatusLabel,
    val title: String,
    val detail: String,
    val turn: JobTurn = JobTurn.NOBODY,
    val action: JobAction? = null,
    val overdue: Boolean = false
)

/** Lo que el backend acepta en este momento, además de la acción principal. */
internal data class JobPermissions(
    val canCancel: Boolean = false,
    val canDispute: Boolean = false,
    val canDeliver: Boolean = false,
    val canReview: Boolean = false,
    val canComment: Boolean = false
)

internal fun JobDto.roleOf(userId: Int?): JobRole? = when {
    isStudent(userId) -> JobRole.STUDENT
    isClient(userId) -> JobRole.CLIENT
    else -> null
}

/**
 * Decide qué sigue en un trabajo. [deliveries] y [hasRated] van en `null` si todavía no se
 * sabe; en ese caso no ofrece la acción que depende de ellos. [now] es la hora de Nicaragua,
 * con la forma de [nicaraguaNow].
 */
internal fun jobStep(
    job: JobDto,
    role: JobRole?,
    deliveries: List<DeliveryDto>?,
    hasRated: Boolean?,
    now: String
): JobStep {
    val payment = job.pago
    val isClient = role == JobRole.CLIENT
    return when (job.currentStatus()) {
        "PENDIENTE_PAGO" -> paymentStep(payment, role, now, job.fechaLimitePago)
        "EN_PROCESO" -> if (payment.hasStatus("EN_DISPUTA")) {
            JobStep(
                status = paymentStatusLabel("EN_DISPUTA"),
                title = "El pago está en disputa",
                detail = "El equipo de T4KASH está revisando el caso. El dinero sigue " +
                    "congelado hasta que haya una resolución.",
                turn = JobTurn.ADMIN
            )
        } else {
            workStep(job, role, deliveries, now)
        }

        "PAGO_EFECTIVO_PENDIENTE" -> JobStep(
            status = jobStatusLabel(job.estadoTrabajo),
            title = when (role) {
                JobRole.STUDENT -> "Confirmá que recibiste el efectivo"
                else -> "Falta que el estudiante confirme el efectivo"
            },
            detail = when (role) {
                JobRole.STUDENT -> "El cliente aprobó tu entrega y dice que ya te pagó. " +
                    "Confirmá solo si ya tenés el dinero."

                else -> "La entrega ya está aprobada. El trabajo termina cuando el " +
                    "estudiante confirme que recibió el dinero."
            },
            turn = if (role == JobRole.STUDENT) JobTurn.MINE else JobTurn.OTHER,
            action = JobAction.CONFIRM_CASH.takeIf { role == JobRole.STUDENT }
        )

        "FINALIZADO" -> JobStep(
            status = jobStatusLabel(job.estadoTrabajo),
            title = "El trabajo terminó",
            detail = finishedDetail(payment, isClient),
            action = JobAction.RATE.takeIf { role != null && hasRated == false }
        )

        "CANCELADO" -> JobStep(
            status = jobStatusLabel(job.estadoTrabajo),
            title = "El trabajo se canceló",
            detail = "El acuerdo terminó antes de pagarse. Ya no hay nada pendiente " +
                "entre ustedes."
        )

        "CANCELADO_DISPUTA" -> JobStep(
            status = jobStatusLabel(job.estadoTrabajo),
            title = "La disputa se resolvió a favor del cliente",
            detail = if (isClient) {
                "El trabajo quedó cancelado y se te reembolsa lo que pagaste."
            } else {
                "El trabajo quedó cancelado y el dinero se le reembolsa al cliente."
            }
        )

        else -> jobStatusLabel(job.estadoTrabajo).let { status ->
            JobStep(
                status = status,
                title = status.text,
                detail = "Actualizá para ver lo último de este trabajo. Si el mensaje sigue, " +
                    "puede que necesités una versión más nueva de la app."
            )
        }
    }
}

internal fun jobPermissions(
    job: JobDto,
    role: JobRole?,
    deliveries: List<DeliveryDto>?
): JobPermissions {
    if (role == null) return JobPermissions()
    val payment = job.pago
    val status = job.currentStatus()
    val inProgress = status == "EN_PROCESO"
    val hasPendingReview = deliveries?.any { it.isPendingReview } == true
    return JobPermissions(
        // Antes de pagar no puede haber entregas, así que no hace falta haberlas cargado.
        canCancel = (deliveries?.isEmpty() ?: (status == "PENDIENTE_PAGO")) &&
            (status == "PENDIENTE_PAGO" || inProgress) &&
            (payment == null || payment.estadoPago.uppercase(Locale.ROOT) in UNPAID_STATES),
        canDispute = inProgress && payment != null &&
            !payment.isCash &&
            payment.hasStatus("FONDOS_RETENIDOS") &&
            payment.entornoPago.equals("SANDBOX", ignoreCase = true),
        canDeliver = role == JobRole.STUDENT && inProgress &&
            deliveries != null && !hasPendingReview,
        canReview = role == JobRole.CLIENT && inProgress && hasPendingReview &&
            (payment == null || payment.isCash || payment.hasStatus("FONDOS_RETENIDOS")),
        canComment = status != "FINALIZADO"
    )
}

private fun paymentStep(
    payment: PaymentDto?,
    role: JobRole?,
    now: String,
    deadline: String?
): JobStep {
    val code = payment?.estadoPago?.uppercase(Locale.ROOT)
    val status = when (code) {
        null, "PENDIENTE_PAGO" -> jobStatusLabel("PENDIENTE_PAGO")
        else -> paymentStatusLabel(code)
    }
    if (code == "PAGO_EN_VERIFICACION") {
        return JobStep(
            status = status,
            title = "Pagadito está verificando el pago",
            detail = if (role == JobRole.CLIENT) {
                "No tenés que pagar de nuevo. El trabajo empieza cuando Pagadito lo confirme."
            } else {
                "No empecés todavía. Te avisamos cuando el dinero esté protegido."
            },
            turn = JobTurn.PAGADITO,
            action = JobAction.CHECK_PAYMENT.takeIf { role != null }
        )
    }
    if (role != JobRole.CLIENT) {
        return JobStep(
            status = status,
            title = "Falta que el cliente pague",
            detail = "No empecés todavía. Te avisamos cuando el dinero esté protegido." +
                deadline.sentence { " Si no paga antes del $it, el trabajo se cancela." },
            turn = JobTurn.OTHER,
            action = JobAction.CHECK_PAYMENT.takeIf { role != null && payment != null }
        )
    }
    if (payment != null && !payment.canCheckout(now)) {
        return JobStep(
            status = status,
            title = "Tenés un pago abierto en Pagadito",
            detail = "Comprobá el pago para ver si ya se completó." +
                deadline.sentence { " Si no pagás antes del $it, el trabajo se cancela." },
            turn = JobTurn.MINE,
            action = JobAction.CHECK_PAYMENT
        )
    }
    return JobStep(
        status = status,
        title = when (code) {
            "PAGO_REGISTRADO" -> "Tu pago quedó abierto en Pagadito"
            "PAGO_FALLIDO" -> "Pagadito no pudo completar el pago"
            "PAGO_CANCELADO" -> "El pago se canceló en Pagadito"
            "PAGO_EXPIRADO" -> "El enlace de pago venció"
            "PAGO_REVOCADO" -> "Pagadito revocó el pago"
            else -> "Pagá para que empiece el trabajo"
        },
        detail = when (code) {
            "PAGO_REGISTRADO" -> "Seguí con el mismo enlace. No se te cobra dos veces."

            "PAGO_FALLIDO", "PAGO_CANCELADO", "PAGO_EXPIRADO", "PAGO_REVOCADO" ->
                "Pagá de nuevo para que el estudiante pueda empezar."

            else -> "El dinero queda protegido y el estudiante lo recibe cuando aprobés " +
                "su entrega."
        } + deadline.sentence { " Si no pagás antes del $it, el trabajo se cancela." },
        turn = JobTurn.MINE,
        action = JobAction.PAY.takeIf { payment != null }
    )
}

private fun workStep(
    job: JobDto,
    role: JobRole?,
    deliveries: List<DeliveryDto>?,
    now: String
): JobStep {
    val payment = job.pago
    val isCash = payment?.isCash == true
    val isProtected = payment.hasStatus("FONDOS_RETENIDOS")
    val pendingReview = deliveries.orEmpty().firstOrNull { it.isPendingReview }
    if (pendingReview != null) {
        val deadline = pendingReview.fechaAprobacionAutomatica
        val status = T4StatusLabel("Entrega por revisar", T4StatusTone.PENDING)
        return if (role == JobRole.CLIENT) {
            JobStep(
                status = status,
                title = "Revisá la entrega",
                detail = if (isCash) {
                    "Aprobala cuando el trabajo esté bien y ya hayas pagado el efectivo. Si " +
                        "falta algo, pedí cambios."
                } else {
                    "Si está bien, aprobala y el estudiante recibe el pago. Si falta algo, " +
                        "pedí cambios."
                } + deadline.sentence {
                    " Si no respondés antes del $it, se aprueba sola y el pago se libera."
                },
                turn = JobTurn.MINE,
                action = JobAction.REVIEW_DELIVERY
            )
        } else {
            JobStep(
                status = status,
                title = "El cliente tiene que revisar la entrega",
                detail = "Si pide cambios, vas a poder enviar otra versión." +
                    deadline.sentence { " Si no responde antes del $it, tu pago se libera solo." },
                turn = JobTurn.OTHER
            )
        }
    }
    val overdue = isPast(job.fechaEntregaEsperada, now)
    val status = jobStatusLabel("EN_PROCESO", overdue)
    // El backend las manda de la más nueva a la más vieja.
    val changesRequested = deliveries?.firstOrNull()
        ?.estadoEntrega.equals("CAMBIOS_SOLICITADOS", ignoreCase = true)
    if (role == JobRole.STUDENT) {
        return JobStep(
            status = status,
            title = when {
                changesRequested -> "El cliente pidió cambios"
                overdue -> "El plazo venció: entregá cuanto antes"
                else -> "Hacé el trabajo y entregalo"
            },
            detail = when {
                changesRequested -> "Leé la observación en tu última entrega y enviá una " +
                    "nueva versión."

                isCash -> "El cliente te paga en efectivo cuando entregués. T4KASH no guarda " +
                    "ese dinero."

                isProtected -> "El dinero ya está protegido y lo recibís cuando el cliente " +
                    "apruebe tu entrega."

                else -> "El cliente revisa tu entrega y la aprueba o pide cambios."
            },
            turn = JobTurn.MINE,
            action = JobAction.DELIVER.takeIf { deliveries != null },
            overdue = overdue
        )
    }
    return JobStep(
        status = status,
        title = when {
            overdue -> "El plazo venció y falta la entrega"
            changesRequested -> "El estudiante está haciendo los cambios"
            else -> "El estudiante está trabajando"
        },
        detail = when {
            overdue -> "Escribile por el chat para saber qué pasó."
            isCash -> "Te avisamos cuando entregue. Le pagás en efectivo; T4KASH no guarda " +
                "ese dinero."

            isProtected -> "Te avisamos cuando entregue. El dinero sigue protegido hasta que " +
                "aprobés."

            else -> "Te avisamos cuando entregue."
        },
        turn = JobTurn.OTHER,
        overdue = overdue
    )
}

private fun finishedDetail(payment: PaymentDto?, isClient: Boolean): String = when {
    payment.hasStatus("PAGO_EXTERNO_CONFIRMADO") -> if (isClient) {
        "El estudiante confirmó que recibió el efectivo."
    } else {
        "Confirmaste que recibiste el efectivo."
    }

    payment.hasStatus("PAGO_LIBERADO") -> if (isClient) {
        "El estudiante ya recibió el pago."
    } else {
        "El pago ya está en tu saldo de T4KASH."
    }

    else -> "La entrega quedó aprobada."
}

/**
 * El pago se confirma antes de que se vuelva a leer el trabajo: durante ese momento manda
 * el pago, para no pedirle al cliente que pague dos veces.
 */
private fun JobDto.currentStatus(): String {
    val code = estadoTrabajo.trim().uppercase(Locale.ROOT)
    return if (code == "PENDIENTE_PAGO" && pago.hasStatus("FONDOS_RETENIDOS")) {
        "EN_PROCESO"
    } else {
        code
    }
}

/** Un servidor anterior no manda los plazos: sin fecha no se dice nada. */
private fun String?.sentence(text: (String) -> String): String =
    if (isNullOrBlank()) "" else text(formatApiDateTime(this))

internal val DeliveryReviewDto.author: String
    get() = if (idUsuarioRevisa == null) "T4KASH" else "Cambios que pidió el cliente"

internal val PaymentDto.isCash: Boolean
    get() = metodoPago.equals("EFECTIVO", ignoreCase = true)

internal val DeliveryDto.isPendingReview: Boolean
    get() = estadoEntrega.equals("ENVIADA", ignoreCase = true)

/** `puedePagar` se calculó al responder; un enlace abierto puede haber vencido después. */
private fun PaymentDto.canCheckout(now: String): Boolean =
    puedePagar || (hasStatus("PENDIENTE_PAGO") && isPast(fechaExpiracion, now))

/** Se abrió un enlace de Pagadito y puede haberse pagado sin que la app lo sepa. */
internal val PaymentDto.mayBePaidInPagadito: Boolean
    get() = awaitsPagadito && (fechaExpiracion != null || !hasStatus("PENDIENTE_PAGO"))

internal fun PaymentDto?.hasStatus(code: String): Boolean =
    this?.estadoPago.equals(code, ignoreCase = true)

/** Estados en los que nadie puso dinero todavía, según `PaymentService` del backend. */
internal val UNPAID_STATES = setOf(
    "PENDIENTE_PAGO",
    "PAGO_REGISTRADO",
    "PAGO_FALLIDO",
    "PAGO_CANCELADO",
    "PAGO_EXPIRADO",
    "PAGO_REVOCADO",
    "PAGO_EXTERNO_PENDIENTE"
)

private const val API_DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss"

/** La hora de Nicaragua con la forma en que viajan las fechas del backend. */
internal fun nicaraguaNow(date: Date = Date()): String =
    SimpleDateFormat(API_DATE_PATTERN, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("America/Managua")
    }.format(date)

/** Las dos fechas son hora de Nicaragua con el mismo formato: el orden del texto alcanza. */
internal fun isPast(apiDate: String?, now: String): Boolean =
    !apiDate.isNullOrBlank() && apiDate.take(now.length) < now
