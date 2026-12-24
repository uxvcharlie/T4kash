package com.t4kash.app.ui.repository

import com.t4kash.app.ui.model.CreateNetworkCommentRequest
import com.t4kash.app.ui.model.CreateNetworkPostRequest
import com.t4kash.app.ui.model.NetworkCommentDto
import com.t4kash.app.ui.model.NetworkPostDto
import com.t4kash.app.ui.model.NetworkReactionRequest
import com.t4kash.app.ui.model.UpdateNetworkCommentRequest
import com.t4kash.app.ui.model.UpdateNetworkPostRequest
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.service.NetworkApiService
import com.t4kash.app.ui.service.RetrofitClient
import com.t4kash.app.ui.service.apiCall

class NetworkRepository(
    private val api: NetworkApiService = RetrofitClient.networkApiService
) {
    suspend fun loadFeed(scope: String): ApiResult<List<NetworkPostDto>> =
        apiCall("No se pudo cargar la red.") {
            api.getFeed(scope)
        }

    suspend fun loadSavedPosts(): ApiResult<List<NetworkPostDto>> =
        apiCall("No se pudieron cargar tus publicaciones guardadas.") {
            api.getSavedPosts()
        }

    suspend fun loadPost(postId: Int): ApiResult<NetworkPostDto> =
        apiCall("No se pudo abrir la publicación.") {
            api.getPost(postId)
        }

    suspend fun createPost(
        request: CreateNetworkPostRequest
    ): ApiResult<NetworkPostDto> = apiCall("No se pudo publicar el contenido.") {
        api.createPost(request)
    }

    suspend fun updatePost(
        postId: Int,
        request: UpdateNetworkPostRequest
    ): ApiResult<NetworkPostDto> = apiCall("No se pudo editar la publicación.") {
        api.updatePost(postId, request)
    }

    suspend fun deletePost(postId: Int): ApiResult<NetworkPostDto> =
        apiCall("No se pudo eliminar la publicación.") {
            api.deletePost(postId)
        }

    suspend fun setReaction(
        postId: Int,
        reaction: String
    ): ApiResult<NetworkPostDto> = apiCall("No se pudo registrar tu reacción.") {
        api.setReaction(postId, NetworkReactionRequest(reaction))
    }

    suspend fun removeReaction(postId: Int): ApiResult<NetworkPostDto> =
        apiCall("No se pudo quitar tu reacción.") {
            api.removeReaction(postId)
        }

    suspend fun setSaved(
        postId: Int,
        saved: Boolean
    ): ApiResult<NetworkPostDto> = apiCall("No se pudo actualizar el guardado.") {
        if (saved) api.savePost(postId) else api.removeSavedPost(postId)
    }

    suspend fun loadComments(
        postId: Int
    ): ApiResult<List<NetworkCommentDto>> = apiCall(
        "No se pudieron cargar los comentarios."
    ) {
        api.getComments(postId)
    }

    suspend fun createComment(
        postId: Int,
        content: String,
        parentCommentId: Int?
    ): ApiResult<NetworkCommentDto> = apiCall("No se pudo publicar el comentario.") {
        api.createComment(
            postId,
            CreateNetworkCommentRequest(content, parentCommentId)
        )
    }

    suspend fun updateComment(
        commentId: Int,
        content: String
    ): ApiResult<NetworkCommentDto> = apiCall("No se pudo editar el comentario.") {
        api.updateComment(commentId, UpdateNetworkCommentRequest(content))
    }

    suspend fun deleteComment(
        commentId: Int
    ): ApiResult<NetworkCommentDto> = apiCall("No se pudo eliminar el comentario.") {
        api.deleteComment(commentId)
    }
}
