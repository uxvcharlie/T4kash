package com.t4kash.app.ui.service

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionInterceptorTest {
    private val sentTokens = mutableListOf<String?>()
    private val expiredTokens = mutableListOf<String>()

    @Test
    fun unauthorizedResponse_reportsTheTokenThatWasSent() {
        call(token = "token-a", code = 401)

        assertEquals(listOf<String?>("Bearer token-a"), sentTokens)
        assertEquals(listOf("token-a"), expiredTokens)
    }

    @Test
    fun wrongPasswordWithoutSession_doesNotExpireAnything() {
        call(token = null, code = 401)

        assertNull(sentTokens.single())
        assertTrue(expiredTokens.isEmpty())
    }

    @Test
    fun requestWithItsOwnToken_isNotOverwrittenNorReported() {
        call(token = "token-b", code = 401, header = "Bearer token-a")

        assertEquals(listOf<String?>("Bearer token-a"), sentTokens)
        assertTrue(expiredTokens.isEmpty())
    }

    @Test
    fun successfulResponse_keepsTheSession() {
        call(token = "token-a", code = 200)

        assertTrue(expiredTokens.isEmpty())
    }

    private fun call(token: String?, code: Int, header: String? = null) {
        val client = OkHttpClient.Builder()
            .addInterceptor(SessionInterceptor({ token }, { expiredTokens += it }))
            .addInterceptor { chain ->
                sentTokens += chain.request().header("Authorization")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("prueba")
                    .body("".toResponseBody())
                    .build()
            }
            .build()
        val request = Request.Builder().url("https://prueba.invalid/api/jobs").apply {
            header?.let { header("Authorization", it) }
        }.build()
        client.newCall(request).execute().close()
    }
}
