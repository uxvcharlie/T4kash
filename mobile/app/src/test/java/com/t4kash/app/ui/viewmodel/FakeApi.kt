package com.t4kash.app.ui.viewmodel

import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlin.coroutines.resumeWithException

internal typealias ApiHandler = suspend (List<Any?>) -> Any?

/**
 * Servicio de Retrofit falso: cada ruta se define por el nombre de su función y puede
 * cambiar durante la prueba. Una ruta sin definir falla, para notar llamadas inesperadas.
 */
internal class FakeApi {
    val calls = mutableListOf<String>()
    private val handlers = mutableMapOf<String, ApiHandler>()

    fun on(name: String, handler: ApiHandler) {
        handlers[name] = handler
    }

    fun count(name: String): Int = calls.count { it == name }

    inline fun <reified T> create(): T = create(T::class.java)

    fun <T> create(type: Class<T>): T {
        val invocation = InvocationHandler { _, method, args ->
            @Suppress("UNCHECKED_CAST")
            val continuation = args.last() as Continuation<Any?>
            val handler: ApiHandler = handlers[method.name] ?: {
                error("Ruta sin definir en la prueba: ${method.name}")
            }
            calls += method.name
            val parameters = args.dropLast(1)
            val call: suspend () -> Any? = { handler(parameters) }
            try {
                call.startCoroutineUninterceptedOrReturn(continuation)
            } catch (exception: Exception) {
                continuation.resumeWithException(exception)
                COROUTINE_SUSPENDED
            }
        }
        return type.cast(
            Proxy.newProxyInstance(type.classLoader, arrayOf(type), invocation)
        )!!
    }
}
