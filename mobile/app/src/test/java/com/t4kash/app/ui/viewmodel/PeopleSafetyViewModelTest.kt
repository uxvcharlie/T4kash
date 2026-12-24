package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.model.ReportUserRequest
import com.t4kash.app.ui.repository.AccountSafetyRepository
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleSafetyViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private var userId: Int? = 1
    private val viewModel =
        PeopleSafetyViewModel(AccountSafetyRepository(api.create()), scope) { userId }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun blockAndUnblock_keepTheListUpToDate() {
        var changes = 0
        api.on("blockUser") { }
        api.on("unblockUser") { }
        api.on("getBlockedUsers") { listOf(person(7)) }

        viewModel.block(7, "Luis") { changes++ }
        assertTrue(viewModel.uiState.isBlocked(7))
        assertFalse(viewModel.uiState.isSubmitting)

        viewModel.unblock(7, "Luis") { changes++ }
        assertFalse(viewModel.uiState.isBlocked(7))
        assertEquals(2, changes)
    }

    @Test
    fun failedBlock_keepsTheDialogOpen() {
        var blocked = false
        api.on("blockUser") { throw IOException("sin red") }

        viewModel.block(7, "Luis") { blocked = true }

        assertFalse(blocked)
        assertTrue(viewModel.uiState.actionError.orEmpty().isNotBlank())
        assertFalse(viewModel.uiState.isSubmitting)
    }

    @Test
    fun failedLoad_isNotAnEmptyList() {
        api.on("getBlockedUsers") { throw IOException("sin red") }

        viewModel.loadBlocked()

        assertNull(viewModel.uiState.blocked)
        assertTrue(viewModel.uiState.loadError.orEmpty().isNotBlank())
    }

    @Test
    fun report_sendsNoEmptyDescription() {
        var sent: Any? = null
        api.on("reportUser") { parameters ->
            sent = parameters[1]
            throw IOException("sin red")
        }

        viewModel.report(7, "OTRO", "   ")

        assertEquals(ReportUserRequest("OTRO", null), sent)
    }

    @Test
    fun anotherAccount_doesNotSeeTheList() {
        api.on("getBlockedUsers") { listOf(person(7)) }
        viewModel.loadBlocked()

        userId = 2
        viewModel.syncSession()

        assertNull(viewModel.uiState.blocked)
    }

    private fun person(id: Int) = PublicIdentityDto(
        idUsuario = id,
        nombreUsuario = "luis",
        nombreCompleto = "Luis Pérez",
        nombreUniversidad = null,
        nombreCarrera = null,
        estudianteVerificado = false
    )
}
