package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.ConversationDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.model.PublicProfileDto
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.IdentityVerificationStatusDto
import com.t4kash.app.ui.model.NetworkPostDto
import com.t4kash.app.ui.repository.AuthRepository
import com.t4kash.app.ui.repository.CommunicationRepository
import com.t4kash.app.ui.repository.IdentityVerificationRepository
import com.t4kash.app.ui.repository.MarketplaceRepository
import com.t4kash.app.ui.repository.NetworkRepository
import com.google.gson.Gson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los datos de una cuenta no pueden sobrevivir a su sesión. */
class SessionDataTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private var userId: Int? = ANA

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun marketplace_isEmptyAfterTheSessionEnds() {
        api.on("getWallet") { WALLET }
        api.on("getJobs") { listOf(JOB) }
        val viewModel = marketplace()
        viewModel.loadWallet()
        viewModel.refreshJobs()
        assertNotNull(viewModel.uiState.wallet)
        assertEquals(1, viewModel.uiState.jobs.size)

        userId = null
        viewModel.syncSession()

        assertEquals(MarketplaceUiState(), viewModel.uiState)
    }

    @Test
    fun marketplace_ignoresTheLateAnswerOfThePreviousAccount() {
        val lateWallet = CompletableDeferred<Unit>()
        // Peor caso: la respuesta termina de llegar aunque la petición ya esté cancelada.
        api.on("getWallet") {
            withContext(NonCancellable) { lateWallet.await() }
            WALLET
        }
        val viewModel = marketplace()
        viewModel.loadWallet()

        userId = null
        viewModel.syncSession()
        userId = LUIS
        viewModel.syncSession()
        lateWallet.complete(Unit)

        assertNull(viewModel.uiState.wallet)
        assertEquals(false, viewModel.uiState.isLoadingWallet)
    }

    @Test
    fun marketplace_reloadsForTheNextAccountEvenIfDataWasRecent() {
        api.on("getJobs") { listOf(JOB) }
        val viewModel = marketplace()
        viewModel.refreshJobs()
        api.on("getJobs") { emptyList<JobDto>() }

        userId = LUIS
        viewModel.refreshJobs()

        assertEquals(2, api.count("getJobs"))
        assertTrue(viewModel.uiState.jobs.isEmpty())
    }

    @Test
    fun marketplace_changeOfAccountCleansBeforeTheFirstRequest() {
        api.on("getWallet") { WALLET }
        api.on("getJobs") { emptyList<JobDto>() }
        val viewModel = marketplace()
        viewModel.loadWallet()

        // La cuenta cambió y todavía nadie avisó al ViewModel.
        userId = LUIS
        viewModel.refreshJobs()

        assertNull(viewModel.uiState.wallet)
    }

    @Test
    fun marketplace_keepsItsDataWhileTheAccountIsTheSame() {
        api.on("getWallet") { WALLET }
        val viewModel = marketplace()
        viewModel.loadWallet()

        viewModel.syncSession()

        assertNotNull(viewModel.uiState.wallet)
    }

    @Test
    fun chat_isEmptyAndIgnoresLateMessages() {
        val lateMessages = CompletableDeferred<Unit>()
        api.on("getConversations") { listOf(CONVERSATION) }
        api.on("getNotifications") { emptyList<Any>() }
        api.on("getMessages") {
            withContext(NonCancellable) { lateMessages.await() }
            listOf(MESSAGE)
        }
        val viewModel = CommunicationViewModel(
            CommunicationRepository(api.create()), scope
        ) { userId }
        viewModel.refreshOverview()
        viewModel.loadMessages(CONVERSATION.idConversacion)
        assertEquals(1, viewModel.uiState.conversations.size)

        userId = null
        viewModel.syncSession()
        lateMessages.complete(Unit)

        assertEquals(CommunicationUiState(), viewModel.uiState)
        assertEquals(0, api.count("markConversationRead"))
    }

    @Test
    fun chat_ignoresTheLateConfirmationOfASentMessage() {
        val lateSend = CompletableDeferred<Unit>()
        api.on("sendMessage") {
            withContext(NonCancellable) { lateSend.await() }
            MESSAGE
        }
        val viewModel = CommunicationViewModel(
            CommunicationRepository(api.create()), scope
        ) { userId }
        viewModel.sendMessage(1, "Hola")

        userId = null
        viewModel.syncSession()
        lateSend.complete(Unit)

        assertEquals(CommunicationUiState(), viewModel.uiState)
    }

    @Test
    fun network_ignoresTheLateAnswerOfThePreviousAccount() {
        val latePost = CompletableDeferred<Unit>()
        api.on("setReaction") {
            withContext(NonCancellable) { latePost.await() }
            POST
        }
        val viewModel = NetworkViewModel(NetworkRepository(api.create()), scope) { userId }
        viewModel.react(POST, "ME_GUSTA")

        userId = null
        viewModel.syncSession()
        latePost.complete(Unit)

        assertEquals(NetworkUiState(), viewModel.uiState)
    }

    @Test
    fun publicProfile_isEmptyAfterTheSessionEnds() {
        api.on("getPublicProfile") { PROFILE }
        val viewModel = PublicProfileViewModel(AuthRepository(api.create()), scope) { userId }
        viewModel.load("ana")
        assertNotNull(viewModel.uiState.profile)

        userId = null
        viewModel.syncSession()

        assertEquals(PublicProfileUiState(), viewModel.uiState)
    }

    @Test
    fun identityVerification_ignoresTheLateAnswerOfThePreviousAccount() {
        val lateStatus = CompletableDeferred<Unit>()
        api.on("getStatus") {
            withContext(NonCancellable) { lateStatus.await() }
            IDENTITY
        }
        val viewModel = IdentityVerificationViewModel(
            IdentityVerificationRepository(api.create()), scope
        ) { userId }
        viewModel.load()

        userId = null
        viewModel.syncSession()
        lateStatus.complete(Unit)

        assertEquals(IdentityVerificationUiState(), viewModel.uiState)
    }

    private fun marketplace() =
        MarketplaceViewModel(MarketplaceRepository(api.create()), scope) { userId }

    private companion object {
        const val ANA = 1
        const val LUIS = 2

        inline fun <reified T> json(text: String): T = Gson().fromJson(text, T::class.java)

        val WALLET: WalletDto = json("""{"moneda":"NIO","balanceDisponible":450.0}""")
        val JOB: JobDto = json("""{"idTrabajo":1,"idTarea":2,"idEstudiante":1}""")
        val CONVERSATION: ConversationDto =
            json("""{"idConversacion":1,"idTarea":2,"mensajesNoLeidos":3}""")
        val MESSAGE: MessageDto = json("""{"idMensaje":5,"idConversacion":1,"contenido":"Hola"}""")
        val POST: NetworkPostDto = json("""{"idPublicacion":8}""")
        val IDENTITY: IdentityVerificationStatusDto = json("{}")
        val PROFILE: PublicProfileDto = PublicProfileDto(
            identidad = PublicIdentityDto(1, "ana", "Ana López", null, null, true),
            miembroDesde = "",
            publicaciones = 0,
            trabajosCompletados = 0,
            proximoCambioNombreUsuario = null,
            promedioCalificacion = null,
            totalCalificaciones = 0,
            insignia = null,
            ultimasResenas = emptyList()
        )
    }
}
