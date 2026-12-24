package com.t4kash.app.ui.service

import com.google.gson.JsonParser
import java.io.IOException
import java.io.InterruptedIOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import retrofit2.HttpException

enum class ApiErrorKind {
    /** El teléfono no llegó al servidor. */
    OFFLINE,

    /** El servidor no contestó a tiempo. */
    TIMEOUT,

    /** Render apagó el servidor por falta de uso y está arrancando. */
    SERVER_WAKING,

    /** El servidor contestó que falló. */
    SERVER,

    /** Falta iniciar sesión o la sesión venció. */
    SESSION,

    /** El servidor rechazó el pedido y explicó por qué. */
    REQUEST,
    UNKNOWN
}

/**
 * Única forma de llamar al API desde los repositorios. Una petición cancelada nunca
 * devuelve resultado: si la sesión terminó mientras esperaba, su respuesta se descarta.
 */
internal suspend fun <T> apiCall(
    fallback: String,
    block: suspend () -> T
): ApiResult<T> {
    val result = try {
        ApiResult.Success(block())
    } catch (exception: Exception) {
        exception.toApiError(fallback)
    }
    currentCoroutineContext().ensureActive()
    return result
}

/** [fallback] describe la acción que falló, para cuando no se sabe nada mejor. */
internal fun Exception.toApiError(fallback: String): ApiResult.Error = when (this) {
    is CancellationException -> throw this
    is HttpException -> toApiError(fallback).copy(httpCode = code())
    // SocketTimeoutException y el límite total de OkHttp heredan de esta.
    is InterruptedIOException -> ApiResult.Error(TIMEOUT_MESSAGE, ApiErrorKind.TIMEOUT)
    is IOException -> ApiResult.Error(OFFLINE_MESSAGE, ApiErrorKind.OFFLINE)
    else -> ApiResult.Error(fallback, ApiErrorKind.UNKNOWN)
}

private fun HttpException.toApiError(fallback: String): ApiResult.Error {
    val code = code()
    val detail = backendDetail()
    return when {
        // Un 500 no lo escribe el backend a propósito: su texto sería técnico.
        code == 500 -> ApiResult.Error(SERVER_MESSAGE, ApiErrorKind.SERVER)
        code == 401 -> ApiResult.Error(detail ?: SESSION_MESSAGE, ApiErrorKind.SESSION)
        detail != null -> ApiResult.Error(
            detail,
            if (code >= 500) ApiErrorKind.SERVER else ApiErrorKind.REQUEST
        )

        // Sin mensaje del backend, el 502-504 lo contesta el proxy mientras arranca el servidor.
        code in 502..504 -> ApiResult.Error(WAKING_MESSAGE, ApiErrorKind.SERVER_WAKING)
        code > 500 -> ApiResult.Error(SERVER_MESSAGE, ApiErrorKind.SERVER)
        code == 403 -> ApiResult.Error(FORBIDDEN_MESSAGE, ApiErrorKind.REQUEST)
        code == 429 -> ApiResult.Error(TOO_MANY_MESSAGE, ApiErrorKind.REQUEST)
        else -> ApiResult.Error(fallback, ApiErrorKind.REQUEST)
    }
}

private fun HttpException.backendDetail(): String? = runCatching {
    JsonParser.parseString(response()?.errorBody()?.string().orEmpty())
        .asJsonObject
        .get("detail")
        .asString
        .trim()
}.getOrNull()?.takeIf { it.isNotEmpty() }

private const val OFFLINE_MESSAGE =
    "No pudimos conectarnos. Revisá tu conexión a internet e intentá de nuevo."
private const val TIMEOUT_MESSAGE =
    "El servidor tardó demasiado en responder. Esperá unos segundos e intentá de nuevo."
private const val WAKING_MESSAGE =
    "El servidor está arrancando. Puede tardar hasta un minuto: intentá de nuevo en unos segundos."
private const val SERVER_MESSAGE =
    "Algo falló de nuestro lado. Intentá de nuevo en unos minutos."
private const val SESSION_MESSAGE = "Tu sesión venció. Iniciá sesión de nuevo."
private const val FORBIDDEN_MESSAGE = "Tu cuenta no tiene permiso para hacer esto."
private const val TOO_MANY_MESSAGE =
    "Hiciste muchos intentos seguidos. Esperá un momento y volvé a probar."
