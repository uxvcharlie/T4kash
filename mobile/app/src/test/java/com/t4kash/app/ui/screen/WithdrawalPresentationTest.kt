package com.t4kash.app.ui.screen

import com.google.gson.Gson
import com.t4kash.app.ui.components.T4StatusLabel
import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.WithdrawalDto
import com.t4kash.app.ui.viewmodel.UncertainRequest
import com.t4kash.app.ui.viewmodel.WithdrawalsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WithdrawalPresentationTest {
    private val loaded =
        WithdrawalsUiState(account = payoutAccount, withdrawals = emptyList())

    private fun step(
        wallet: WalletDto = wallet(475.0),
        state: WithdrawalsUiState = loaded,
        verified: Boolean? = true,
        loadingIdentity: Boolean = false
    ) = withdrawalStep(wallet, state, verified, loadingIdentity)

    @Test
    fun olderServer_leavesTheWalletWithoutWithdrawals() {
        assertEquals(WithdrawalStep.Unavailable, step(wallet = wallet(475.0, extra = "")))
        assertEquals(WithdrawalStep.Unavailable, step(state = loaded.copy(isUnsupported = true)))
    }

    @Test
    fun step_asksForTheFirstThingThatIsMissing() {
        assertEquals(WithdrawalStep.NoBalance, step(wallet = wallet(0.0), verified = false))
        assertEquals(
            WithdrawalStep.VerifyIdentity,
            step(state = loaded.copy(account = null), verified = false)
        )
        assertEquals(WithdrawalStep.AddAccount, step(state = loaded.copy(account = null)))
        assertEquals(WithdrawalStep.Ready(onlyFullBalance = false), step())
    }

    @Test
    fun balanceUpToTheMinimum_canOnlyBeWithdrawnWhole() {
        assertEquals(WithdrawalStep.Ready(onlyFullBalance = true), step(wallet = wallet(40.0)))
        assertEquals(WithdrawalStep.Ready(onlyFullBalance = true), step(wallet = wallet(100.0)))
        assertEquals(WithdrawalStep.Ready(onlyFullBalance = false), step(wallet = wallet(100.01)))
    }

    @Test
    fun openWithdrawal_replacesTheButton() {
        val open = withdrawal(3, "EN_PROCESO")
        val state = loaded.copy(withdrawals = listOf(open, withdrawal(2, "PAGADO")))

        assertEquals(WithdrawalStep.Open(open), step(state = state))
        // También sin saldo: el que había está en ese retiro.
        assertEquals(WithdrawalStep.Open(open), step(wallet = wallet(0.0), state = state))
    }

    @Test
    fun unknownState_isOpenOnlyIfThereIsMoneyInWithdrawal() {
        val unknown = withdrawal(3, "EN_REVISION_BANCARIA")
        assertEquals(unknown, openWithdrawal(listOf(unknown), 250.0))
        assertNull(openWithdrawal(listOf(unknown), 0.0))
        assertNull(openWithdrawal(listOf(unknown), null))
        assertNull(openWithdrawal(listOf(withdrawal(2, "CANCELADO")), 250.0))
    }

    @Test
    fun uncertainRequest_doesNotOfferAnother() {
        val state = loaded.copy(uncertainRequest = UncertainRequest(emptySet()))
        assertEquals(WithdrawalStep.Uncertain, step(state = state))
    }

    @Test
    fun missingData_isNotAnswered() {
        assertEquals(WithdrawalStep.Loading, step(state = WithdrawalsUiState()))
        assertEquals(
            WithdrawalStep.LoadFailed("Sin red"),
            step(state = WithdrawalsUiState(loadError = "Sin red"))
        )
        assertEquals(WithdrawalStep.Loading, step(verified = null, loadingIdentity = true))
        // No se pudo consultar la identidad: decide el servidor.
        assertEquals(WithdrawalStep.Ready(false), step(verified = null))
    }

    @Test
    fun amount_acceptsCommaAndPoint() {
        listOf("250", "250.50", "250,50", "C$ 475", "475.00").forEach {
            assertNull(it, withdrawalAmountError(it, 475.0, 100.0))
        }
    }

    @Test
    fun amount_explainsEachProblem() {
        fun error(text: String, available: Double = 475.0) =
            withdrawalAmountError(text, available, 100.0).orEmpty()

        assertTrue(error("").startsWith("Escribí"))
        assertTrue(error("abc").startsWith("No entendemos"))
        assertTrue(error("250.505.1").startsWith("No entendemos"))
        assertTrue(error("0").contains("mayor que cero"))
        assertTrue(error("475.01").contains("C$ 475.00"))
        assertTrue(error("99.99").contains("mínimo es C$ 100.00"))
        assertTrue(error("20", available = 40.0).contains("completo"))
        assertEquals("", error("40", available = 40.0))
    }

    @Test
    fun amount_comparesCentsAndNotBinaryFractions() {
        assertNull(withdrawalAmountError("300.30", 100.10 + 200.20, 100.0))
        assertNull(withdrawalAmountError(amountText(0.1 + 0.2), 0.1 + 0.2, 100.0))
    }

    @Test
    fun status_hasALabelAndToneForEachCode() {
        mapOf(
            "PENDIENTE" to T4StatusTone.PENDING,
            "en_proceso" to T4StatusTone.PROGRESS,
            "PAGADO" to T4StatusTone.SUCCESS,
            "CANCELADO" to T4StatusTone.NEUTRAL,
            "RECHAZADO" to T4StatusTone.DANGER
        ).forEach { (code, tone) -> assertEquals(code, tone, withdrawalStatusLabel(code).tone) }
        assertEquals(
            T4StatusLabel("En revision bancaria", T4StatusTone.NEUTRAL),
            withdrawalStatusLabel("EN_REVISION_BANCARIA")
        )
        assertEquals("Sin estado", withdrawalStatusLabel(null).text)
    }

    @Test
    fun explanation_saysWhereTheMoneyIs() {
        fun text(status: String?, test: Boolean? = false) =
            withdrawalExplanation(withdrawal(1, status).copy(esPrueba = test)).orEmpty()

        assertTrue(text("CANCELADO").contains("volvió a tu saldo"))
        assertTrue(text("RECHAZADO").contains("volvió a tu saldo"))
        assertTrue(text("PAGADO").contains("Te transferimos"))
        assertTrue(text("PAGADO", test = true).contains("no llegó dinero real"))
        assertTrue(text("EN_PROCESO", test = true).contains("no llega dinero real"))
        assertEquals("", text("OTRO"))
    }

    @Test
    fun cancel_isOnlyForPending() {
        assertTrue(withdrawal(1, "PENDIENTE").canCancel)
        listOf("EN_PROCESO", "PAGADO", "OTRO", null).forEach {
            assertFalse(it.toString(), withdrawal(1, it).canCancel)
        }
    }

    @Test
    fun withdrawalWithoutOptionalFields_isShownAnyway() {
        val bare = Gson().fromJson("""{"idRetiro":1,"monto":80}""", WithdrawalDto::class.java)

        assertEquals("Sin estado", withdrawalStatusLabel(bare.estado).text)
        assertNull(withdrawalExplanation(bare))
        assertEquals("Cuenta sin datos", accountSummary(bare.nombreBanco, bare.ultimosCuatro))
        assertEquals("terminada en 3344", accountSummary(null, "3344"))
    }

    @Test
    fun admin_takesThenPaysAndNeverTheirOwn() {
        val admin = 7
        assertEquals(
            AdminWithdrawalAction.TAKE,
            adminWithdrawalAction(adminWithdrawal(1, "PENDIENTE"), admin)
        )
        assertEquals(
            AdminWithdrawalAction.PAY,
            adminWithdrawalAction(adminWithdrawal(1, "EN_PROCESO", takenBy = admin), admin)
        )
        assertEquals(
            AdminWithdrawalAction.NONE,
            adminWithdrawalAction(adminWithdrawal(1, "PENDIENTE", person = admin), admin)
        )
        assertEquals(
            AdminWithdrawalAction.NONE,
            adminWithdrawalAction(adminWithdrawal(1, "OTRO"), admin)
        )
    }

    @Test
    fun admin_seesWhoElseIsPaying() {
        assertEquals("Admin 8", adminWithdrawal(1, "EN_PROCESO", takenBy = 8).takenByOther(7))
        assertNull(adminWithdrawal(1, "EN_PROCESO", takenBy = 7).takenByOther(7))
        assertNull(adminWithdrawal(1, "PENDIENTE").takenByOther(7))
    }

    @Test
    fun admin_doesNotCloseWhatAnotherPersonIsPaying() {
        fun action(takenBy: Int?) =
            adminWithdrawalAction(adminWithdrawal(1, "EN_PROCESO", takenBy), adminId = 7)

        assertEquals(AdminWithdrawalAction.TAKEN_BY_OTHER, action(takenBy = 8))
        assertEquals(AdminWithdrawalAction.PAY, action(takenBy = 7))
        // Si el servidor no dice quién lo tomó, decide él al recibir el pago.
        assertEquals(AdminWithdrawalAction.PAY, action(takenBy = null))
    }

    @Test
    fun transferWarning_onlyDisappearsWhenItIsSurelyReal() {
        assertNull(transferWarning(false))
        assertTrue(transferWarning(true)!!.title.contains("no transfieras", ignoreCase = true))
        assertNotNull(transferWarning(null))
    }

    @Test
    fun balanceConflict_isTheOneThatOpensTheWallet() {
        assertTrue(isAboutBalance("Tenés saldo disponible en tu billetera."))
        assertTrue(isAboutBalance("Tenés un retiro abierto."))
        assertFalse(isAboutBalance("Todavía tenés trabajos sin terminar."))
    }

    @Test
    fun wallet_showsWhatIsInWithdrawalAndWithdrawn() {
        val extra = ""","enRetiro":250,"totalRetirado":300,"montoMinimoRetiro":100"""
        val totals = walletSummary(wallet(0.0, extra), STUDENT_ID).student!!
        assertEquals(250.0, totals.inWithdrawal, 0.0)
        assertEquals(300.0, totals.withdrawn, 0.0)

        val older = walletSummary(wallet(0.0, extra = ""), STUDENT_ID).student!!
        assertEquals(0.0, older.inWithdrawal, 0.0)
    }
}
