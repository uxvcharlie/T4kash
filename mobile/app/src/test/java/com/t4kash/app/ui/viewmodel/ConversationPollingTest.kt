package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.repository.CommunicationRepository
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationPollingTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private val viewModel =
        CommunicationViewModel(CommunicationRepository(api.create()), scope) { 1 }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun polling_stopsWhenTheScreenIsNoLongerVisible() = runBlocking {
        api.on("getMessages") { emptyList<MessageDto>() }
        api.on("markConversationRead") { }
        val visible = launch { viewModel.watchConversation(1, intervalMillis = 10) }
        // Sin contar con que la máquina llegue a tiempo: alcanza con que vuelva a consultar.
        withTimeout(10_000) { while (api.count("getMessages") < 2) delay(5) }
        visible.cancel()
        visible.join()
        val callsWhenHidden = api.count("getMessages")

        delay(100)

        assertEquals(callsWhenHidden, api.count("getMessages"))
    }

    @Test
    fun silentFailure_doesNotCoverTheConversationWithAnError() {
        api.on("getMessages") { emptyList<MessageDto>() }
        api.on("markConversationRead") { }
        viewModel.loadMessages(1)
        api.on("getMessages") { throw IOException("reset") }

        viewModel.loadMessages(1, silent = true)

        assertNull(viewModel.uiState.messageError)
    }
}
