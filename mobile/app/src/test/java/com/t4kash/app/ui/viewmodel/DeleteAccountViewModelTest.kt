package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.repository.AccountSafetyRepository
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

class DeleteAccountViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private val viewModel =
        DeleteAccountViewModel(AccountSafetyRepository(api.create()), scope)
    private var deleted = false

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun wrongPassword_goesNextToTheField() {
        answer(400, "La contraseña no es correcta.")

        assertEquals("La contraseña no es correcta.", viewModel.uiState.passwordError)
        assertNull(viewModel.uiState.pendingReason)
        assertFalse(deleted)
    }

    @Test
    fun conflict_showsTheReasonAsReceived() {
        val reason = "Tenés C$ 120.00 disponibles en tu billetera. Retiralos antes."
        answer(409, reason)

        assertEquals(reason, viewModel.uiState.pendingReason)
        assertNull(viewModel.uiState.passwordError)
        assertFalse(deleted)
    }

    @Test
    fun connectionError_doesNotCloseTheAccount() {
        api.on("deleteAccount") { throw IOException("sin red") }
        viewModel.delete("clave12345") { deleted = true }

        assertTrue(viewModel.uiState.error.orEmpty().isNotBlank())
        assertFalse(viewModel.uiState.isDeleting)
        assertFalse(deleted)
    }

    @Test
    fun success_notifiesOnce() {
        api.on("deleteAccount") { }
        viewModel.delete("clave12345") { deleted = true }

        assertTrue(deleted)
        assertEquals(1, api.count("deleteAccount"))
    }

    @Test
    fun emptyPassword_isNotSent() {
        viewModel.delete("") { deleted = true }

        assertTrue(viewModel.uiState.passwordError.orEmpty().isNotBlank())
        assertEquals(0, api.calls.size)
        assertFalse(deleted)
    }

    private fun answer(code: Int, detail: String) {
        api.on("deleteAccount") {
            throw HttpException(
                Response.error<Unit>(code, "{\"detail\":\"$detail\"}".toResponseBody())
            )
        }
        viewModel.delete("clave12345") { deleted = true }
    }
}
