package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.repository.CommunicationRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageOutboxTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private val viewModel =
        CommunicationViewModel(CommunicationRepository(api.create()), scope) { 1 }
    private val server = mutableListOf(message(10, "Hola", own = false))

    init {
        api.on("getMessages") { server.toList() }
        api.on("markConversationRead") { }
        viewModel.loadMessages(CHAT)
    }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun failedMessage_keepsItsTextAndCanBeRetried() {
        api.on("sendMessage") { throw IOException("sin red") }

        viewModel.sendMessage(CHAT, "  Ya voy  ")

        val failed = viewModel.uiState.outbox.single()
        assertEquals("Ya voy", failed.content)
        assertTrue(failed.hasFailed)

        acceptMessages()
        viewModel.retryMessage(failed.localId)

        assertTrue(viewModel.uiState.outbox.isEmpty())
        assertEquals(listOf("Hola", "Ya voy"), viewModel.uiState.messages.map { it.contenido })
    }

    @Test
    fun failedMessage_survivesTheAutomaticRefresh() {
        api.on("sendMessage") { throw IOException("sin red") }
        viewModel.sendMessage(CHAT, "Ya voy")

        viewModel.loadMessages(CHAT, silent = true)

        assertTrue(viewModel.uiState.outbox.single().hasFailed)
    }

    @Test
    fun retry_doesNotDuplicateAMessageThatDidArrive() {
        api.on("sendMessage") {
            server += message(11, "Ya voy")
            throw IOException("se cortó al recibir la respuesta")
        }
        viewModel.sendMessage(CHAT, "Ya voy")

        viewModel.retryMessage(viewModel.uiState.outbox.single().localId)

        assertTrue(viewModel.uiState.outbox.isEmpty())
        assertEquals(1, api.count("sendMessage"))
        assertEquals(listOf(10, 11), viewModel.uiState.messages.map { it.idMensaje })
    }

    @Test
    fun aRepeatedText_isNotMistakenForTheOneAlreadyDelivered() {
        acceptMessages()
        api.on("sendMessage") {
            if (server.size > 1) throw IOException("sin red")
            message(11, "ok").also { server += it }
        }
        viewModel.sendMessage(CHAT, "ok")
        viewModel.sendMessage(CHAT, "ok")

        viewModel.loadMessages(CHAT, silent = true)

        assertTrue(viewModel.uiState.outbox.single().hasFailed)
    }

    @Test
    fun messages_leaveInTheOrderTheyWereWritten() {
        val firstAnswer = CompletableDeferred<Unit>()
        val sent = mutableListOf<String>()
        api.on("sendMessage") { parameters ->
            val text = parameters[1].toString()
            sent += text
            if (sent.size == 1) firstAnswer.await()
            message(10 + sent.size, "mensaje ${sent.size}")
        }

        viewModel.sendMessage(CHAT, "primero")
        viewModel.sendMessage(CHAT, "segundo")
        assertEquals(1, sent.size)
        assertEquals(2, viewModel.uiState.outbox.size)
        firstAnswer.complete(Unit)

        assertEquals(2, sent.size)
        assertTrue(sent[0].contains("primero"))
        assertTrue(viewModel.uiState.outbox.isEmpty())
    }

    @Test
    fun discard_onlyRemovesFailedMessages() {
        val answer = CompletableDeferred<Unit>()
        api.on("sendMessage") {
            answer.await()
            throw IOException("sin red")
        }
        viewModel.sendMessage(CHAT, "Ya voy")
        val id = viewModel.uiState.outbox.single().localId

        viewModel.discardMessage(id)
        assertFalse(viewModel.uiState.outbox.isEmpty())
        answer.complete(Unit)
        viewModel.discardMessage(id)

        assertTrue(viewModel.uiState.outbox.isEmpty())
    }

    @Test
    fun anotherConversation_doesNotDeliverThePending() {
        val pending = PendingMessage(1, CHAT, "ok", lastKnownMessageId = 0, error = "x")

        assertEquals(listOf(pending), listOf(pending).withoutDelivered(9, listOf(message(5, "ok"))))
        assertEquals(
            listOf(pending),
            listOf(pending).withoutDelivered(CHAT, listOf(message(5, "ok", own = false)))
        )
    }

    @Test
    fun withoutSeeingTheConversation_anOldEqualMessageIsNotTheNewOne() {
        api.on("sendMessage") { throw IOException("sin red") }
        viewModel.sendMessage(OTHER_CHAT, "Hola")

        api.on("getMessages") { listOf(message(3, "Hola").copy(idConversacion = OTHER_CHAT)) }
        viewModel.loadMessages(OTHER_CHAT)

        assertTrue(viewModel.uiState.outbox.single().hasFailed)
    }

    private fun acceptMessages() = api.on("sendMessage") {
        message(server.last().idMensaje + 1, "Ya voy").also { server += it }
    }

    private fun message(id: Int, text: String, own: Boolean = true) = MessageDto(
        idMensaje = id,
        idConversacion = CHAT,
        idUsuarioEmisor = if (own) 1 else 2,
        nombreEmisor = "Ana",
        nombreUsuarioEmisor = "ana",
        contenido = text,
        fechaEnvio = "2026-12-24T10:00:00",
        leido = false,
        fechaLectura = null,
        propio = own
    )

    private companion object {
        const val CHAT = 1
        const val OTHER_CHAT = 2
    }
}
