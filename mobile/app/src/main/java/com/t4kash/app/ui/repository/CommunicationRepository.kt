package com.t4kash.app.ui.repository

import com.t4kash.app.ui.model.CommunicationOverview
import com.t4kash.app.ui.model.CreateMessageRequest
import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.model.NotificationDto
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.service.CommunicationApiService
import com.t4kash.app.ui.service.RetrofitClient
import com.t4kash.app.ui.service.apiCall
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class CommunicationRepository(
    private val api: CommunicationApiService =
        RetrofitClient.communicationApiService
) {
    suspend fun loadOverview(): ApiResult<CommunicationOverview> {
        return apiCall("No se pudo cargar tu actividad.") {
            coroutineScope {
                val conversations = async { api.getConversations() }
                val notifications = async { api.getNotifications() }
                CommunicationOverview(
                    conversations = conversations.await(),
                    notifications = notifications.await()
                )
            }
        }
    }

    suspend fun loadMessages(
        conversationId: Int
    ): ApiResult<List<MessageDto>> {
        return apiCall("No se pudieron cargar los mensajes.") {
            api.getMessages(conversationId)
        }
    }

    suspend fun sendMessage(
        conversationId: Int,
        content: String
    ): ApiResult<MessageDto> {
        return apiCall("No se pudo enviar el mensaje.") {
            api.sendMessage(
                conversationId,
                CreateMessageRequest(content)
            )
        }
    }

    suspend fun markConversationRead(
        conversationId: Int
    ): ApiResult<Unit> {
        return apiCall("No se pudo actualizar la lectura.") {
            api.markConversationRead(conversationId)
        }
    }

    suspend fun markNotificationRead(
        notificationId: Int
    ): ApiResult<NotificationDto> {
        return apiCall("No se pudo actualizar la notificación.") {
            api.markNotificationRead(notificationId)
        }
    }

    suspend fun markAllNotificationsRead(): ApiResult<Unit> {
        return apiCall("No se pudieron actualizar las notificaciones.") {
            api.markAllNotificationsRead()
        }
    }
}
