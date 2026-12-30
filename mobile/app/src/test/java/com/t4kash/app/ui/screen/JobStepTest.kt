package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.DeliveryReviewDto
import com.t4kash.app.ui.model.JobDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class JobStepTest {

    @Test
    fun justAccepted_clientPaysAndStudentWaits() {
        val job = job("PENDIENTE_PAGO", protectedPayment("PENDIENTE_PAGO", canPay = true))

        val client = client(job)
        assertEquals(JobAction.PAY, client.action)
        assertEquals(JobTurn.MINE, client.turn)
        assertEquals("Pendiente de pago", client.status.text)

        val student = student(job)
        assertEquals(JobTurn.OTHER, student.turn)
        assertEquals(JobAction.CHECK_PAYMENT, student.action)
        assertTrue(student.detail.startsWith("No empecés"))
    }

    @Test
    fun everyFailedPayment_canBePaidAgain() {
        listOf("PAGO_FALLIDO", "PAGO_CANCELADO", "PAGO_EXPIRADO", "PAGO_REVOCADO").forEach { code ->
            val step = client(job("PENDIENTE_PAGO", protectedPayment(code, canPay = true)))
            assertEquals(code, JobAction.PAY, step.action)
            assertFalse(code, step.status.text == "Pendiente de pago")
        }
    }

    @Test
    fun openCheckout_asksToCheckInsteadOfPayingTwice() {
        val open = protectedPayment("PENDIENTE_PAGO", expiresAt = "2026-12-24T10:05:00")
        assertEquals(JobAction.CHECK_PAYMENT, client(job("PENDIENTE_PAGO", open)).action)

        val registered = protectedPayment("PAGO_REGISTRADO")
        assertEquals(JobAction.CHECK_PAYMENT, client(job("PENDIENTE_PAGO", registered)).action)

        val reopened = client(job("PENDIENTE_PAGO", registered.copy(puedePagar = true)))
        assertEquals(JobAction.PAY, reopened.action)
        assertEquals("Tu pago quedó abierto en Pagadito", reopened.title)

        val expired = open.copy(fechaExpiracion = "2026-12-24T09:55:00")
        assertEquals(JobAction.PAY, client(job("PENDIENTE_PAGO", expired)).action)
    }

    @Test
    fun paymentBeingVerified_dependsOnPagadito() {
        val job = job("PENDIENTE_PAGO", protectedPayment("PAGO_EN_VERIFICACION"))

        listOf(client(job), student(job)).forEach { step ->
            assertEquals(JobTurn.PAGADITO, step.turn)
            assertEquals(JobAction.CHECK_PAYMENT, step.action)
        }
    }

    @Test
    fun paymentConfirmedBeforeTheJobReloads_isAlreadyInProgress() {
        val job = job("PENDIENTE_PAGO", protectedPayment("FONDOS_RETENIDOS"))

        assertEquals("En proceso", client(job).status.text)
        assertNull(client(job).action)
        assertEquals(JobAction.DELIVER, student(job).action)
    }

    @Test
    fun missingPayment_doesNotOfferToPay() {
        val step = client(job("PENDIENTE_PAGO", payment = null))

        assertEquals(JobTurn.MINE, step.turn)
        assertNull(step.action)
    }

    @Test
    fun inProgress_studentDeliversAndClientWaits() {
        val job = job("EN_PROCESO")

        assertEquals(JobAction.DELIVER, student(job).action)
        assertEquals(JobTurn.MINE, student(job).turn)
        assertNull(client(job).action)
        assertEquals(JobTurn.OTHER, client(job).turn)
    }

    @Test
    fun pendingDelivery_clientReviewsAndStudentWaits() {
        val job = job("EN_PROCESO", deadline = "2026-12-01T10:00:00")
        val deliveries = listOf(delivery("ENVIADA"), delivery("CAMBIOS_SOLICITADOS"))

        assertEquals(JobAction.REVIEW_DELIVERY, client(job, deliveries).action)
        assertEquals(JobTurn.OTHER, student(job, deliveries).turn)
        assertNull(student(job, deliveries).action)
        assertFalse("Ya entregó: no está vencido", student(job, deliveries).overdue)
    }

    @Test
    fun requestedChanges_goBackToTheStudent() {
        val deliveries = listOf(delivery("CAMBIOS_SOLICITADOS"))

        val step = student(job("EN_PROCESO"), deliveries)
        assertEquals("El cliente pidió cambios", step.title)
        assertEquals(JobAction.DELIVER, step.action)
        assertEquals(JobTurn.OTHER, client(job("EN_PROCESO"), deliveries).turn)
    }

    @Test
    fun unknownDeliveries_doNotOfferToDeliver() {
        val step = jobStep(job("EN_PROCESO"), JobRole.STUDENT, null, null, NOW)

        assertNull(step.action)
        assertEquals(JobTurn.MINE, step.turn)
    }

    @Test
    fun overdue_isVisibleForBoth() {
        val job = job("EN_PROCESO", deadline = "2026-12-24T09:59:59")

        listOf(client(job), student(job)).forEach { step ->
            assertTrue(step.overdue)
            assertEquals("Plazo vencido", step.status.text)
        }
        assertFalse(client(job("EN_PROCESO", deadline = null)).overdue)
    }

    @Test
    fun cash_neverPromisesProtectedMoney() {
        val states = listOf("EN_PROCESO", "PAGO_EFECTIVO_PENDIENTE", "FINALIZADO")
        val deliveryStates = listOf(emptyList(), listOf(delivery("ENVIADA")))
        states.forEach { status ->
            deliveryStates.forEach { deliveries ->
                val job = job(status, cashPayment())
                listOf(client(job, deliveries), student(job, deliveries)).forEach { step ->
                    assertFalse(step.detail, step.detail.contains("protegido"))
                }
            }
        }
    }

    @Test
    fun cashAfterApproval_studentConfirms() {
        val job = job("PAGO_EFECTIVO_PENDIENTE", cashPayment())

        assertEquals(JobAction.CONFIRM_CASH, student(job).action)
        assertEquals(JobTurn.MINE, student(job).turn)
        assertNull(client(job).action)
        assertEquals(JobTurn.OTHER, client(job).turn)
    }

    @Test
    fun dispute_isReviewedByTheTeamAndShowsItsOwnLabel() {
        val job = job("EN_PROCESO", protectedPayment("EN_DISPUTA"))

        listOf(client(job), student(job)).forEach { step ->
            assertEquals("En disputa", step.status.text)
            assertEquals(JobTurn.ADMIN, step.turn)
            assertNull(step.action)
        }
    }

    @Test
    fun finished_offersToRateOnlyWhenItIsKnownToBeMissing() {
        val job = job("FINALIZADO", protectedPayment("PAGO_LIBERADO"))

        assertEquals(JobAction.RATE, jobStep(job, JobRole.CLIENT, emptyList(), false, NOW).action)
        assertNull(jobStep(job, JobRole.CLIENT, emptyList(), true, NOW).action)
        assertNull(jobStep(job, JobRole.CLIENT, emptyList(), null, NOW).action)
        assertTrue(student(job).detail.contains("saldo"))
    }

    @Test
    fun cancelledJobs_haveNothingLeftToDo() {
        val cancelled = job("CANCELADO", protectedPayment("CANCELADO"))
        val refunded = job("CANCELADO_DISPUTA", protectedPayment("REEMBOLSADO"))

        listOf(cancelled, refunded).forEach { job ->
            listOf(client(job), student(job)).forEach { step ->
                assertNull(step.action)
                assertEquals(JobTurn.NOBODY, step.turn)
            }
        }
        assertEquals("Cancelado por disputa", client(refunded).status.text)
        assertTrue(client(refunded).detail.contains("se te reembolsa"))
    }

    @Test
    fun unknownStatus_isReadableAndOffersNothing() {
        val job = job("EN_PAUSA_ADMINISTRATIVA")

        val step = client(job)
        assertEquals("En pausa administrativa", step.title)
        assertEquals(T4StatusTone.NEUTRAL, step.status.tone)
        assertNull(step.action)
        val permissions = jobPermissions(job, JobRole.CLIENT, emptyList())
        assertFalse(permissions.canCancel || permissions.canDispute || permissions.canReview)
    }

    @Test
    fun someoneOutsideTheJob_canDoNothing() {
        listOf("PENDIENTE_PAGO", "EN_PROCESO", "PAGO_EFECTIVO_PENDIENTE", "FINALIZADO").forEach {
            val step = jobStep(job(it), null, emptyList(), false, NOW)
            assertNull(it, step.action)
        }
        assertEquals(JobPermissions(), jobPermissions(job("EN_PROCESO"), null, emptyList()))
    }

    @Test
    fun cancel_onlyWithoutMoneyOrDeliveries() {
        fun canCancel(job: JobDto, deliveries: List<DeliveryDto>? = emptyList()) =
            jobPermissions(job, JobRole.CLIENT, deliveries).canCancel

        val unpaid = job("PENDIENTE_PAGO", protectedPayment("PENDIENTE_PAGO"))
        assertTrue(canCancel(unpaid))
        assertTrue(canCancel(unpaid, deliveries = null))
        assertTrue(canCancel(job("PENDIENTE_PAGO", protectedPayment("PAGO_EXPIRADO"))))
        assertTrue(canCancel(job("EN_PROCESO", cashPayment())))

        assertFalse(canCancel(job("EN_PROCESO", cashPayment()), deliveries = null))
        assertFalse(canCancel(job("EN_PROCESO", cashPayment()), listOf(delivery("ENVIADA"))))
        assertFalse(canCancel(job("EN_PROCESO", protectedPayment("FONDOS_RETENIDOS"))))
        assertFalse(canCancel(job("PENDIENTE_PAGO", protectedPayment("PAGO_EN_VERIFICACION"))))
        assertFalse(canCancel(job("PAGO_EFECTIVO_PENDIENTE", cashPayment())))
        assertFalse(canCancel(job("FINALIZADO", cashPayment("PAGO_EXTERNO_CONFIRMADO"))))
    }

    @Test
    fun dispute_onlyWhileTheMoneyIsHeld() {
        fun canDispute(job: JobDto) =
            jobPermissions(job, JobRole.STUDENT, emptyList()).canDispute

        assertTrue(canDispute(job("EN_PROCESO")))
        assertFalse(canDispute(job("EN_PROCESO", protectedPayment("EN_DISPUTA"))))
        assertFalse(canDispute(job("EN_PROCESO", cashPayment())))
        assertFalse(canDispute(job("FINALIZADO", protectedPayment("PAGO_LIBERADO"))))
    }

    @Test
    fun review_isNotPossibleDuringADispute() {
        val deliveries = listOf(delivery("ENVIADA"))
        fun canReview(job: JobDto, role: JobRole = JobRole.CLIENT) =
            jobPermissions(job, role, deliveries).canReview

        assertTrue(canReview(job("EN_PROCESO")))
        assertTrue(canReview(job("EN_PROCESO", cashPayment())))
        assertFalse(canReview(job("EN_PROCESO", protectedPayment("EN_DISPUTA"))))
        assertFalse(canReview(job("EN_PROCESO"), JobRole.STUDENT))
    }

    @Test
    fun pagadito_isOnlyAskedAboutPaymentsThatWereOpened() {
        assertFalse(protectedPayment("PENDIENTE_PAGO").mayBePaidInPagadito)
        assertTrue(protectedPayment("PENDIENTE_PAGO", expiresAt = NOW).mayBePaidInPagadito)
        assertTrue(protectedPayment("PAGO_REGISTRADO").mayBePaidInPagadito)
        assertFalse(cashPayment().mayBePaidInPagadito)
    }

    @Test
    fun nicaraguaTime_doesNotDependOnThePhone() {
        assertEquals("1969-12-31T18:00:00", nicaraguaNow(Date(0)))
        assertTrue(isPast("2026-12-24T09:59:59.123456", NOW))
        assertFalse(isPast("2026-12-24T10:00:01", NOW))
        assertFalse(isPast(null, NOW))
    }

    @Test
    fun unpaidJob_saysWhenItIsCancelledToBothSides() {
        val job = job("PENDIENTE_PAGO", protectedPayment("PENDIENTE_PAGO", canPay = true))
            .copy(fechaLimitePago = "2026-12-25T09:30:00")

        listOf(client(job), student(job)).forEach { step ->
            assertTrue(step.detail, step.detail.contains("25/12/2026 · 09:30"))
            assertTrue(step.detail, step.detail.contains("se cancela"))
        }
        // Con Pagadito verificando el pago ya no corre el plazo.
        val verifying = job.copy(pago = protectedPayment("PAGO_EN_VERIFICACION"))
        listOf(client(verifying), student(verifying)).forEach { step ->
            assertFalse(step.detail, step.detail.contains("se cancela"))
        }
    }

    @Test
    fun unansweredDelivery_saysWhenItIsApprovedAlone() {
        val job = job("EN_PROCESO", protectedPayment("FONDOS_RETENIDOS"))
        val waiting = listOf(delivery("ENVIADA").copy(fechaAprobacionAutomatica = "2026-12-31T18:00:00"))

        listOf(client(job, waiting), student(job, waiting)).forEach { step ->
            assertTrue(step.detail, step.detail.contains("31/12/2026 · 18:00"))
        }
        // Un servidor anterior, o un pago en efectivo, no manda la fecha.
        val withoutDate = listOf(delivery("ENVIADA"))
        listOf(client(job, withoutDate), student(job, withoutDate)).forEach { step ->
            assertFalse(step.detail, step.detail.contains("antes del"))
        }
    }

    @Test
    fun reviewNote_isOnlyAttributedToTheClientWhenTheClientWroteIt() {
        val byClient = DeliveryReviewDto(1, 1, 7, "CAMBIOS_SOLICITADOS", "Falta una parte", NOW, "REGISTRADA")

        assertEquals("Cambios que pidió el cliente", byClient.author)
        assertEquals("T4KASH", byClient.copy(idUsuarioRevisa = null).author)
    }

    private fun client(job: JobDto, deliveries: List<DeliveryDto> = emptyList()) =
        jobStep(job, JobRole.CLIENT, deliveries, hasRated = null, now = NOW)

    private fun student(job: JobDto, deliveries: List<DeliveryDto> = emptyList()) =
        jobStep(job, JobRole.STUDENT, deliveries, hasRated = null, now = NOW)
}
