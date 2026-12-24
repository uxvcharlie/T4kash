package com.t4kash.app.ui.service

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Agrega el token y avisa cuando el servidor lo rechaza. Avisa con el token que viajó,
 * no con el actual: la respuesta pudo tardar y ya haber otra cuenta conectada.
 */
internal class SessionInterceptor(
    private val accessToken: () -> String?,
    private val onUnauthorized: (token: String) -> Unit
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = accessToken()?.takeIf { it.isNotBlank() }
        if (token == null || request.header(AUTHORIZATION) != null) {
            return chain.proceed(request)
        }
        val response = chain.proceed(
            request.newBuilder().header(AUTHORIZATION, bearer(token)).build()
        )
        if (response.code == 401) {
            onUnauthorized(token)
        }
        return response
    }

    companion object {
        const val AUTHORIZATION = "Authorization"

        fun bearer(token: String): String = "Bearer $token"
    }
}
