package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.model.PayWithdrawalRequest
import com.t4kash.app.ui.model.RejectWithdrawalRequest
import com.t4kash.app.ui.repository.WithdrawalRepository
import com.t4kash.app.ui.screen.ACCOUNT_NUMBER
import com.t4kash.app.ui.screen.adminWithdrawal
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AdminWithdrawalsViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private var userId: Int? = ADMIN
    private val viewModel =
        AdminWithdrawalsViewModel(WithdrawalRepository(api.create()), scope) { userId }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun load_putsFirstTheOnesInProgress() {
        server(adminWithdrawal(1, "PENDIENTE"), adminWithdrawal(2, "EN_PROCESO", ADMIN))
        viewModel.load()

        assertEquals(listOf(2, 1), viewModel.uiState.withdrawals?.map { it.idRetiro })
    }

    @Test
    fun take_opensTheAccountToTransfer() {
        server(adminWithdrawal(1, "PENDIENTE"))
        api.on("takeWithdrawal") { adminWithdrawal(1, "EN_PROCESO", ADMIN) }
        viewModel.load()
        viewModel.take(1)

        assertEquals(ACCOUNT_NUMBER, viewModel.uiState.open?.numeroCuenta)
        viewModel.closeDetail()
        assertNull(viewModel.uiState.open)
    }

    @Test
    fun take_whenAnotherAdminWasFaster_doesNotOpenIt() {
        server(adminWithdrawal(1, "PENDIENTE"))
        viewModel.load()
        api.on("takeWithdrawal") {
            server(adminWithdrawal(1, "EN_PROCESO", takenBy = 8))
            throw http(409, "Ya lo tomó otra persona.")
        }
        viewModel.take(1)

        assertNull(viewModel.uiState.open)
        assertEquals("Ya lo tomó otra persona.", viewModel.uiState.errorFor(1))
        assertNull(viewModel.uiState.errorFor(2))
    }

    @Test
    fun take_withoutAnswer_opensItIfItWasTakenByMe() {
        server(adminWithdrawal(1, "PENDIENTE"))
        viewModel.load()
        api.on("takeWithdrawal") {
            server(adminWithdrawal(1, "EN_PROCESO", takenBy = ADMIN))
            throw IOException("sin red")
        }
        viewModel.take(1)

        assertEquals(1, viewModel.uiState.openId)
        assertNull(viewModel.uiState.actionError)
    }

    @Test
    fun pay_sendsTheReferenceOnceAndClosesTheDetail() {
        val answer = CompletableDeferred<Unit>()
        val sent = mutableListOf<Any?>()
        openWithdrawal()
        api.on("payWithdrawal") { parameters ->
            sent += parameters[1]
            answer.await()
            adminWithdrawal(1, "PAGADO", ADMIN)
        }
        viewModel.pay(1, " BAC 8841 ")
        viewModel.pay(1, " BAC 8841 ")
        answer.complete(Unit)

        assertEquals(listOf(PayWithdrawalRequest("BAC 8841")), sent)
        assertEquals(emptyList<AdminWithdrawalDto>(), viewModel.uiState.withdrawals)
        assertNull(viewModel.uiState.open)
        assertEquals(
            "Registraste el pago de C$ 250.00 a Luis Mora.",
            viewModel.uiState.infoMessage
        )
    }

    @Test
    fun pay_withoutAnswer_neverSuggestsTransferringAgain() {
        openWithdrawal()
        // No quedó registrado: sigue en proceso.
        api.on("payWithdrawal") { throw IOException("sin red") }
        viewModel.pay(1, "8841")
        assertTrue(viewModel.uiState.errorFor(1).orEmpty().contains("no repitas la transferencia"))
        assertEquals(1, viewModel.uiState.openId)

        // No se pudo ni consultar.
        api.on("getAdminWithdrawals") { throw IOException("sin red") }
        viewModel.pay(1, "8841")
        assertTrue(viewModel.uiState.errorFor(1).orEmpty().contains("no sabemos"))

        // Sí quedó registrado.
        server()
        viewModel.pay(1, "8841")
        assertNull(viewModel.uiState.open)
        assertTrue(viewModel.uiState.infoMessage.orEmpty().contains("ya no está abierto"))
    }

    @Test
    fun reject_sendsTheReasonAndSaysTheMoneyCameBack() {
        var sent: Any? = null
        server(adminWithdrawal(1, "PENDIENTE"))
        api.on("rejectWithdrawal") { parameters ->
            sent = parameters[1]
            adminWithdrawal(1, "RECHAZADO")
        }
        viewModel.load()
        viewModel.reject(1, " La cuenta no existe ")

        assertEquals(RejectWithdrawalRequest("La cuenta no existe"), sent)
        assertTrue(viewModel.uiState.infoMessage.orEmpty().contains("volvieron a su saldo"))
    }

    @Test
    fun conflict_onAClosedWithdrawal_isExplainedOutsideTheCard() {
        openWithdrawal()
        api.on("payWithdrawal") {
            server()
            throw http(409, "Este retiro ya está cerrado.")
        }
        viewModel.pay(1, "8841")

        assertNull(viewModel.uiState.openId)
        assertEquals("Este retiro ya está cerrado.", viewModel.uiState.infoMessage)
    }

    @Test
    fun close_whatAnotherAdminIsPaying_showsTheReasonAndKeepsIt() {
        server(adminWithdrawal(1, "EN_PROCESO", takenBy = 8))
        viewModel.load()
        viewModel.open(1)
        api.on("rejectWithdrawal") { throw http(409, "Lo está atendiendo otra persona.") }
        viewModel.reject(1, "Datos incorrectos")

        assertEquals("Lo está atendiendo otra persona.", viewModel.uiState.errorFor(1))
        assertEquals(1, viewModel.uiState.open?.idRetiro)
        assertNull(viewModel.uiState.infoMessage)
    }

    @Test
    fun olderServer_hidesTheSection() {
        api.on("getAdminWithdrawals") { throw http(404, "No existe.") }
        viewModel.load()

        assertTrue(viewModel.uiState.isUnsupported)
        assertNull(viewModel.uiState.loadError)
    }

    @Test
    fun sessionEnd_erasesTheAccountNumbers() {
        openWithdrawal()
        api.on("getAdminWithdrawals") { throw http(401, "La sesión venció.") }
        userId = null
        viewModel.load()

        assertNull(viewModel.uiState.withdrawals)
        assertNull(viewModel.uiState.openId)
    }

    private fun openWithdrawal() {
        server(adminWithdrawal(1, "EN_PROCESO", ADMIN))
        viewModel.load()
        viewModel.open(1)
    }

    private fun server(vararg withdrawals: AdminWithdrawalDto) {
        api.on("getAdminWithdrawals") { parameters ->
            withdrawals.filter { it.estado == parameters[0] }
        }
    }

    private fun http(code: Int, detail: String) = HttpException(
        Response.error<Unit>(code, "{\"detail\":\"$detail\"}".toResponseBody())
    )

    private companion object {
        const val ADMIN = 7
    }
}
