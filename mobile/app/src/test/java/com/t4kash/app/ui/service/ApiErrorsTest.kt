package com.t4kash.app.ui.service

import com.google.gson.JsonSyntaxException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiErrorsTest {

    @Test
    fun backendDetail_isShownAsItComes() {
        val error = http(409, """{"title":"Conflict","detail":"Esta tarea ya tiene un trabajo."}""")
            .toApiError(FALLBACK)

        assertEquals("Esta tarea ya tiene un trabajo.", error.message)
        assertEquals(ApiErrorKind.REQUEST, error.kind)
    }

    @Test
    fun providerFailureWithDetail_keepsTheBackendMessage() {
        val error = http(502, """{"detail":"Pagadito no respondió."}""").toApiError(FALLBACK)

        assertEquals("Pagadito no respondió.", error.message)
        assertEquals(ApiErrorKind.SERVER, error.kind)
    }

    @Test
    fun gatewayErrorWithoutDetail_meansTheServerIsWakingUp() {
        listOf(502, 503, 504).forEach { code ->
            val error = http(code, "<html>Bad Gateway</html>").toApiError(FALLBACK)

            assertEquals(ApiErrorKind.SERVER_WAKING, error.kind)
            assertIsReadable(error.message)
        }
    }

    @Test
    fun internalError_neverShowsTechnicalText() {
        val error = http(
            500,
            """{"status":500,"error":"Internal Server Error","detail":"NullPointerException at Foo"}"""
        ).toApiError(FALLBACK)

        assertEquals(ApiErrorKind.SERVER, error.kind)
        assertIsReadable(error.message)
    }

    @Test
    fun connectionFailures_areOffline() {
        listOf(
            UnknownHostException("Unable to resolve host \"t4kash\""),
            ConnectException("Failed to connect to /10.0.2.2:443"),
            IOException("unexpected end of stream")
        ).forEach { exception ->
            val error = exception.toApiError(FALLBACK)

            assertEquals(ApiErrorKind.OFFLINE, error.kind)
            assertIsReadable(error.message)
        }
    }

    @Test
    fun timeouts_areNotReportedAsOffline() {
        listOf(
            SocketTimeoutException("timeout"),
            InterruptedIOException("timeout")
        ).forEach { exception ->
            val error = exception.toApiError(FALLBACK)

            assertEquals(ApiErrorKind.TIMEOUT, error.kind)
            assertIsReadable(error.message)
        }
    }

    @Test
    fun unauthorized_isASessionError() {
        val error = http(401, "").toApiError(FALLBACK)

        assertEquals(ApiErrorKind.SESSION, error.kind)
        assertIsReadable(error.message)
    }

    @Test
    fun clientErrorWithoutDetail_usesTheFallbackOfTheAction() {
        assertEquals(FALLBACK, http(400, "").toApiError(FALLBACK).message)
        assertEquals(FALLBACK, http(400, """{"detail":null}""").toApiError(FALLBACK).message)
        assertEquals(FALLBACK, http(400, """["raro"]""").toApiError(FALLBACK).message)
    }

    @Test
    fun unexpectedException_usesTheFallback() {
        val error = JsonSyntaxException("Expected BEGIN_OBJECT but was STRING")
            .toApiError(FALLBACK)

        assertEquals(FALLBACK, error.message)
        assertEquals(ApiErrorKind.UNKNOWN, error.kind)
    }

    @Test(expected = CancellationException::class)
    fun cancellation_isNotAnError() {
        CancellationException("cancelado").toApiError(FALLBACK)
    }

    private fun assertIsReadable(message: String) {
        listOf("HTTP", "Exception", "timeout", "Failed", "Unable", "stream", "Error").forEach {
            assertFalse("Texto crudo en: $message", message.contains(it))
        }
    }

    private fun http(code: Int, body: String) = HttpException(
        Response.error<Any>(code, body.toResponseBody("application/json".toMediaType()))
    )

    private companion object {
        const val FALLBACK = "No se pudo enviar la entrega."
    }
}
