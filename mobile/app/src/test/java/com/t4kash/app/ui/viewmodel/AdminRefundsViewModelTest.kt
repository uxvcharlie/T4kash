package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.AdminRefundDto
import com.t4kash.app.ui.model.ConfirmRefundRequest
import com.t4kash.app.ui.repository.AdminRefundRepository
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AdminRefundsViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private val viewModel = AdminRefundsViewModel(AdminRefundRepository(api.create()), scope) { 1 }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun confirm_sendsTheReferenceAndRemovesTheRefund() {
        var sent: Any? = null
        api.on("getRefunds") { listOf(refund(1), refund(2)) }
        api.on("confirmRefund") { parameters ->
            sent = parameters[1]
            refund(1)
        }
        viewModel.load()

        var confirmed = false
        viewModel.confirm(1, " BAC 8841 ") { confirmed = true }

        assertEquals(ConfirmRefundRequest("BAC 8841"), sent)
        assertEquals(listOf(2), viewModel.uiState.refunds?.map { it.idReembolso })
        assertTrue(confirmed)
    }

    @Test
    fun alreadyResolved_explainsItAndReloads() {
        api.on("getRefunds") { listOf(refund(1)) }
        viewModel.load()
        api.on("getRefunds") { emptyList<AdminRefundDto>() }
        api.on("confirmRefund") {
            throw HttpException(
                Response.error<Unit>(
                    409,
                    "{\"detail\":\"Este reembolso ya no está pendiente.\"}".toResponseBody()
                )
            )
        }

        var confirmed = false
        viewModel.confirm(1, "x") { confirmed = true }

        assertFalse(confirmed)
        assertEquals("Este reembolso ya no está pendiente.", viewModel.uiState.confirmError)
        assertEquals(emptyList<AdminRefundDto>(), viewModel.uiState.refunds)
    }

    @Test
    fun failedLoad_isNotAnEmptyList() {
        api.on("getRefunds") { throw IOException("sin red") }
        viewModel.load()

        assertNull(viewModel.uiState.refunds)
        assertTrue(viewModel.uiState.loadError.orEmpty().isNotBlank())
    }

    private fun refund(id: Int) = AdminRefundDto(
        idReembolso = id,
        idPago = id,
        idTrabajo = id,
        cliente = "Ana Ruiz",
        monto = 250.0,
        moneda = "NIO",
        motivo = "TRABAJO_CANCELADO",
        estado = "PENDIENTE",
        referenciaProveedor = null,
        fechaSolicitud = null
    )
}
