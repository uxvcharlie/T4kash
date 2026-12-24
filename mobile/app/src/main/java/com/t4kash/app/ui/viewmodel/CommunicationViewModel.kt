package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.model.ConversationDto
import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.model.NotificationDto
import com.t4kash.app.ui.repository.CommunicationRepository
import com.t4kash.app.ui.service.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CommunicationUiState(
    val conversations: List<ConversationDto> = emptyList(),
    val messages: List<MessageDto> = emptyList(),
    val notifications: List<NotificationDto> = emptyList(),
    val activeConversationId: Int? = null,
    val isLoadingOverview: Boolean = false,
    val isLoadingMessages: Boolean = false,
    /** Mensajes escritos que el servidor todavía no confirmó, en orden. */
    val outbox: List<PendingMessage> = emptyList(),
    val overviewError: String? = null,
    val messageError: String? = null
) {
    val unreadMessages: Long
        get() = conversations.sumOf { it.mensajesNoLeidos }

    val unreadNotifications: Int
        get() = notifications.count { !it.leida }
}

class CommunicationViewModel(
    private val repository: CommunicationRepository =
        CommunicationRepository(),
    scope: CoroutineScope? = null,
    currentUserId: () -> Int? = connectedUserId
) : ViewModel() {
    var uiState by mutableStateOf(CommunicationUiState())
        private set

    /** Mensaje más nuevo que se vio de cada conversación. */
    private val lastSeenMessageIds = mutableMapOf<Int, Int>()
    private val sessionScope = SessionScope(scope ?: viewModelScope, currentUserId) {
        lastSeenMessageIds.clear()
        uiState = CommunicationUiState()
    }
    private var overviewJob: Job? = null
    private var messageLoadJob: Job? = null
    private var lastLocalId = 0

    // De a uno: dos envíos a la vez pueden llegar al servidor en otro orden.
    private val sendLock = Mutex()

    fun refreshOverview(force: Boolean = false) {
        syncSession()
        if (!force && overviewJob?.isActive == true) return
        overviewJob?.cancel()
        overviewJob = sessionScope.launch {
            uiState = uiState.copy(
                isLoadingOverview = true,
                overviewError = null
            )
            when (val result = repository.loadOverview()) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        conversations = result.data.conversations,
                        notifications = result.data.notifications,
                        isLoadingOverview = false,
                        overviewError = null
                    )
                }

                is ApiResult.Error -> {
                    uiState = uiState.copy(
                        isLoadingOverview = false,
                        overviewError = result.message
                    )
                }
            }
        }
    }

    /**
     * Mantiene al día la conversación hasta que se cancele. La pantalla la llama solo
     * mientras se ve, para no consultar en segundo plano.
     */
    suspend fun watchConversation(
        conversationId: Int,
        intervalMillis: Long = POLLING_INTERVAL_MILLIS
    ) {
        loadMessages(
            conversationId,
            silent = uiState.messages.any { it.idConversacion == conversationId }
        )
        while (true) {
            delay(intervalMillis)
            loadMessages(conversationId, silent = true)
        }
    }

    /** [silent]: actualización automática, sin indicador ni error sobre lo que ya se ve. */
    fun loadMessages(
        conversationId: Int,
        silent: Boolean = false
    ) {
        if (uiState.activeConversationId != conversationId) {
            messageLoadJob?.cancel()
        }
        if (messageLoadJob?.isActive == true) return
        messageLoadJob = sessionScope.launch {
            uiState = uiState.copy(
                activeConversationId = conversationId,
                isLoadingMessages = !silent,
                messageError = if (silent) uiState.messageError else null
            )
            when (val result = repository.loadMessages(conversationId)) {
                is ApiResult.Success -> {
                    if (uiState.activeConversationId != conversationId) return@launch
                    showMessages(conversationId, result.data)
                    uiState = uiState.copy(
                        isLoadingMessages = false,
                        messageError = null,
                        conversations = uiState.conversations.map { item ->
                            if (item.idConversacion == conversationId) {
                                item.copy(mensajesNoLeidos = 0)
                            } else {
                                item
                            }
                        }
                    )
                    repository.markConversationRead(conversationId)
                }

                is ApiResult.Error -> {
                    if (uiState.activeConversationId != conversationId) return@launch
                    uiState = uiState.copy(
                        isLoadingMessages = false,
                        messageError = if (silent) uiState.messageError else result.message
                    )
                }
            }
        }
    }

    /** El mensaje aparece al instante en [CommunicationUiState.outbox]; si falla, queda ahí. */
    fun sendMessage(conversationId: Int, content: String) {
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return
        val message = PendingMessage(
            localId = ++lastLocalId,
            conversationId = conversationId,
            content = cleanContent,
            // Sin haber visto la conversación, un mensaje viejo igual se tomaría por este.
            lastKnownMessageId = lastSeenMessageIds[conversationId] ?: Int.MAX_VALUE
        )
        sessionScope.launch {
            uiState = uiState.copy(outbox = uiState.outbox + message)
            sendLock.withLock { deliver(message) }
        }
    }

    /** Antes de volver a mandarlo revisa que no haya llegado: así no se duplica. */
    fun retryMessage(localId: Int) {
        val message = uiState.outbox.firstOrNull { it.localId == localId && it.hasFailed }
            ?: return
        updateOutbox(localId) { it.copy(error = null) }
        sessionScope.launch {
            sendLock.withLock {
                val current = repository.loadMessages(message.conversationId)
                if (current is ApiResult.Success) {
                    showMessages(message.conversationId, current.data)
                }
                if (uiState.outbox.any { it.localId == localId }) deliver(message)
            }
        }
    }

    fun discardMessage(localId: Int) {
        uiState = uiState.copy(
            outbox = uiState.outbox.filterNot { it.localId == localId && it.hasFailed }
        )
    }

    private fun showMessages(conversationId: Int, messages: List<MessageDto>) {
        lastSeenMessageIds[conversationId] = messages.maxOfOrNull { it.idMensaje } ?: 0
        uiState = uiState.copy(
            messages = if (uiState.activeConversationId == conversationId) {
                messages
            } else {
                uiState.messages
            },
            outbox = uiState.outbox.withoutDelivered(conversationId, messages)
        )
    }

    private suspend fun deliver(message: PendingMessage) {
        when (val result = repository.sendMessage(message.conversationId, message.content)) {
            is ApiResult.Success -> {
                // Una carga que salió antes traería la conversación sin este mensaje.
                messageLoadJob?.cancel()
                lastSeenMessageIds[message.conversationId] = result.data.idMensaje
                uiState = uiState.copy(
                    isLoadingMessages = false,
                    outbox = uiState.outbox
                        .filterNot { it.localId == message.localId }
                        .afterMessage(message.conversationId, result.data.idMensaje),
                    messages = (uiState.messages + result.data).distinctBy { it.idMensaje },
                    conversations = uiState.conversations.map { item ->
                        if (item.idConversacion == message.conversationId) {
                            item.copy(
                                ultimoMensaje = result.data.contenido,
                                fechaUltimoMensaje = result.data.fechaEnvio
                            )
                        } else {
                            item
                        }
                    }
                )
            }

            is ApiResult.Error -> updateOutbox(message.localId) {
                it.copy(error = result.message)
            }
        }
    }

    private fun updateOutbox(localId: Int, transform: (PendingMessage) -> PendingMessage) {
        uiState = uiState.copy(
            outbox = uiState.outbox.map { if (it.localId == localId) transform(it) else it }
        )
    }

    fun markNotificationRead(notificationId: Int) {
        val current = uiState.notifications.firstOrNull {
            it.idNotificacion == notificationId
        } ?: return
        if (current.leida) return

        sessionScope.launch {
            when (val result = repository.markNotificationRead(notificationId)) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        notifications = uiState.notifications.map { item ->
                            if (item.idNotificacion == notificationId) {
                                result.data
                            } else {
                                item
                            }
                        }
                    )
                }

                is ApiResult.Error -> {
                    uiState = uiState.copy(overviewError = result.message)
                }
            }
        }
    }

    fun markAllNotificationsRead() {
        if (uiState.unreadNotifications == 0) return
        sessionScope.launch {
            when (val result = repository.markAllNotificationsRead()) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        notifications = uiState.notifications.map {
                            it.copy(leida = true)
                        }
                    )
                }

                is ApiResult.Error -> {
                    uiState = uiState.copy(overviewError = result.message)
                }
            }
        }
    }

    /** Borra los datos si la cuenta conectada ya no es la que los cargó. */
    fun syncSession() = sessionScope.sync()

    private companion object {
        const val POLLING_INTERVAL_MILLIS = 5_000L
    }
}
