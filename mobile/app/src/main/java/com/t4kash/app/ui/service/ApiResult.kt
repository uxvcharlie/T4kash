package com.t4kash.app.ui.service

sealed interface ApiResult<out T> {
    data class Success<out T>(val data: T) : ApiResult<T>

    /** [message] ya está listo para mostrarse. */
    data class Error(
        val message: String,
        val kind: ApiErrorKind = ApiErrorKind.UNKNOWN,
        /** Código con el que contestó el servidor; `null` si no llegó a contestar. */
        val httpCode: Int? = null
    ) : ApiResult<Nothing>
}
