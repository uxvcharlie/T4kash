package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.PayoutAccountDto
import com.t4kash.app.ui.model.RequestWithdrawalRequest
import com.t4kash.app.ui.model.WithdrawalDto
import com.t4kash.app.ui.repository.WithdrawalRepository
import com.t4kash.app.ui.screen.accountRequest
import com.t4kash.app.ui.screen.payoutAccount
import com.t4kash.app.ui.screen.withdrawal
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class WithdrawalsViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private var userId: Int? = 1
    private val viewModel =
        WithdrawalsViewModel(WithdrawalRepository(api.create()), scope) { userId }
    private var changes = 0
    private var requested = 0

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun load_withoutAccount_is204AndNotAnError() {
        server(account = null)
        viewModel.load()

        assertNull(viewModel.uiState.account)
        assertNull(viewModel.uiState.loadError)
        assertEquals(emptyList<WithdrawalDto>(), viewModel.uiState.withdrawals)
    }

    @Test
    fun olderServer_isUnsupportedAndNotAnError() {
        api.on("getPayoutAccount") { Response.error<PayoutAccountDto>(404, "".toResponseBody()) }
        api.on("getWithdrawals") { throw http(404, "No existe.") }
        viewModel.load()

        assertTrue(viewModel.uiState.isUnsupported)
        assertNull(viewModel.uiState.loadError)
    }

    @Test
    fun doubleTap_sendsOneRequest() {
        val answer = CompletableDeferred<Unit>()
        val sent = mutableListOf<Any?>()
        server()
        api.on("requestWithdrawal") { parameters ->
            sent += parameters[0]
            answer.await()
            withdrawal(1, "PENDIENTE")
        }
        viewModel.load()
        request()
        request()
        answer.complete(Unit)

        assertEquals(listOf(RequestWithdrawalRequest(250.0)), sent)
        assertEquals(1, requested)
        assertEquals(listOf(1), viewModel.uiState.withdrawals?.map { it.idRetiro })
        assertTrue(viewModel.uiState.infoMessage.orEmpty().contains("C$ 250.00"))
    }

    @Test
    fun lostAnswer_thatDidArrive_isNotSentAgain() {
        server(withdrawals = listOf(withdrawal(1, "PAGADO")))
        viewModel.load()
        api.on("requestWithdrawal") {
            server(withdrawals = listOf(withdrawal(2, "PENDIENTE"), withdrawal(1, "PAGADO")))
            throw IOException("sin red")
        }
        request()

        assertEquals(1, api.count("requestWithdrawal"))
        assertNull(viewModel.uiState.uncertainRequest)
        assertNull(viewModel.uiState.requestError)
        assertEquals(1, requested)
        assertEquals(1, changes)
    }

    @Test
    fun lostAnswer_thatDidNotArrive_canBeSentAgain() {
        server(withdrawals = listOf(withdrawal(1, "PAGADO")))
        api.on("requestWithdrawal") { throw IOException("sin red") }
        viewModel.load()
        request()

        assertTrue(viewModel.uiState.requestError.orEmpty().contains("no llegó"))
        assertNull(viewModel.uiState.uncertainRequest)
        assertFalse(viewModel.uiState.isRequesting)
        assertEquals(0, requested)
    }

    @Test
    fun withoutNetworkToCheck_blocksUntilItIsKnown() {
        server()
        viewModel.load()
        api.on("requestWithdrawal") { throw IOException("sin red") }
        api.on("getWithdrawals") { throw IOException("sin red") }
        request()
        request()

        assertEquals(1, api.count("requestWithdrawal"))
        assertNotNull(viewModel.uiState.uncertainRequest)
        assertFalse(viewModel.uiState.isRequesting)

        server(withdrawals = listOf(withdrawal(5, "PENDIENTE")))
        viewModel.load()
        assertNull(viewModel.uiState.uncertainRequest)
        assertNull(viewModel.uiState.requestError)
        assertTrue(viewModel.uiState.infoMessage.orEmpty().startsWith("Pediste un retiro"))
    }

    @Test
    fun gatewayError_isAlsoUncertain() {
        server()
        viewModel.load()
        api.on("requestWithdrawal") {
            server(withdrawals = listOf(withdrawal(2, "PENDIENTE")))
            throw HttpException(Response.error<Unit>(504, "".toResponseBody()))
        }
        request()

        assertEquals(1, requested)
    }

    @Test
    fun rejectedRequest_showsTheReasonOfTheServer() {
        server()
        viewModel.load()
        api.on("requestWithdrawal") { throw http(403, "Verificá tu identidad.") }
        request()
        assertEquals("Verificá tu identidad.", viewModel.uiState.requestError)
        assertTrue(viewModel.uiState.needsIdentity)

        api.on("requestWithdrawal") {
            server(withdrawals = listOf(withdrawal(9, "PENDIENTE")))
            throw http(409, "Ya tenés un retiro abierto.")
        }
        request()
        assertEquals("Ya tenés un retiro abierto.", viewModel.uiState.requestError)
        assertFalse(viewModel.uiState.needsIdentity)
        assertEquals(listOf(9), viewModel.uiState.withdrawals?.map { it.idRetiro })
        assertEquals(0, requested)
    }

    @Test
    fun lateLoad_doesNotHideTheNewWithdrawal() {
        server()
        viewModel.load()
        val late = CompletableDeferred<Unit>()
        api.on("getWithdrawals") {
            late.await()
            emptyList<WithdrawalDto>()
        }
        api.on("requestWithdrawal") { withdrawal(1, "PENDIENTE") }
        viewModel.load()
        request()
        late.complete(Unit)

        assertEquals(1, viewModel.uiState.withdrawals?.size)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun cancel_saysTheMoneyCameBack() {
        val open = withdrawal(1, "PENDIENTE")
        server(withdrawals = listOf(open))
        api.on("cancelWithdrawal") { withdrawal(1, "CANCELADO") }
        viewModel.load()
        viewModel.cancel(open) { changes++ }

        assertEquals("CANCELADO", viewModel.uiState.withdrawals?.single()?.estado)
        assertTrue(viewModel.uiState.infoMessage.orEmpty().contains("volvieron a tu saldo"))
        assertEquals(1, changes)
    }

    @Test
    fun cancel_whenItWasAlreadyTaken_showsTheNewState() {
        val open = withdrawal(1, "PENDIENTE")
        server(withdrawals = listOf(open))
        viewModel.load()
        api.on("cancelWithdrawal") {
            server(withdrawals = listOf(withdrawal(1, "EN_PROCESO")))
            throw http(409, "Ya lo están pagando.")
        }
        viewModel.cancel(open) { changes++ }

        assertEquals("Ya lo están pagando.", viewModel.uiState.cancelError)
        assertEquals("EN_PROCESO", viewModel.uiState.withdrawals?.single()?.estado)
        assertNull(viewModel.uiState.infoMessage)
    }

    @Test
    fun cancel_withoutAnswer_checksHowItEnded() {
        val open = withdrawal(1, "PENDIENTE")
        server(withdrawals = listOf(open))
        viewModel.load()
        api.on("cancelWithdrawal") {
            server(withdrawals = listOf(withdrawal(1, "CANCELADO")))
            throw IOException("sin red")
        }
        viewModel.cancel(open) { changes++ }

        assertNull(viewModel.uiState.cancelError)
        assertTrue(viewModel.uiState.infoMessage.orEmpty().contains("volvieron a tu saldo"))
    }

    @Test
    fun wrongPassword_goesNextToTheField() {
        server(account = null)
        viewModel.load()
        api.on("savePayoutAccount") { throw http(400, "La contraseña no es correcta.") }
        var saved = false
        viewModel.saveAccount(accountRequest()) { saved = true }

        assertEquals("La contraseña no es correcta.", viewModel.uiState.passwordError)
        assertNull(viewModel.uiState.accountError)
        assertFalse(saved)

        api.on("savePayoutAccount") { throw http(429, "Demasiados intentos.") }
        viewModel.saveAccount(accountRequest()) { saved = true }
        assertEquals("Demasiados intentos.", viewModel.uiState.accountError)
        assertNull(viewModel.uiState.passwordError)
    }

    @Test
    fun account_isSavedAndRemoved() {
        server(account = null)
        viewModel.load()
        api.on("savePayoutAccount") { payoutAccount }
        api.on("deletePayoutAccount") { }
        viewModel.saveAccount(accountRequest()) {}
        assertEquals(payoutAccount, viewModel.uiState.account)

        viewModel.deleteAccount {}
        assertNull(viewModel.uiState.account)
        assertFalse(viewModel.uiState.isSavingAccount)
    }

    @Test
    fun loadMore_addsTheNextPageWithoutRepeating() {
        api.on("getPayoutAccount") { Response.success(payoutAccount) }
        api.on("getWithdrawals") { parameters ->
            if (parameters[0] == 0) {
                (40 downTo 21).map { withdrawal(it, "PAGADO") }
            } else {
                (21 downTo 18).map { withdrawal(it, "PAGADO") }
            }
        }
        viewModel.load()
        assertTrue(viewModel.uiState.hasMore)
        viewModel.loadMore()

        assertEquals((40 downTo 18).toList(), viewModel.uiState.withdrawals?.map { it.idRetiro })
        assertFalse(viewModel.uiState.hasMore)
    }

    @Test
    fun sessionEnd_erasesTheAccountAndTheWithdrawals() {
        server(withdrawals = listOf(withdrawal(1, "PAGADO")))
        viewModel.load()
        userId = null
        viewModel.syncSession()

        assertEquals(WithdrawalsUiState(), viewModel.uiState)
    }

    private fun request() =
        viewModel.request(250.0, onChanged = { changes++ }, onRequested = { requested++ })

    private fun server(
        account: PayoutAccountDto? = payoutAccount,
        withdrawals: List<WithdrawalDto> = emptyList()
    ) {
        api.on("getPayoutAccount") {
            if (account == null) Response.success<PayoutAccountDto>(204, null)
            else Response.success(account)
        }
        api.on("getWithdrawals") { withdrawals }
    }

    private fun http(code: Int, detail: String) = HttpException(
        Response.error<Unit>(code, "{\"detail\":\"$detail\"}".toResponseBody())
    )
}
