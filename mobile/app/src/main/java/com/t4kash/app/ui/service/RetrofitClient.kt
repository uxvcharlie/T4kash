package com.t4kash.app.ui.service

import com.t4kash.app.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import com.t4kash.app.ui.session.UserSession
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

object RetrofitClient {
    private val baseUrl: String
        get() {
            val configuredUrl = BuildConfig.API_BASE_URL.trim()
            return if (configuredUrl.endsWith("/")) configuredUrl else "$configuredUrl/"
        }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            // El backend valida con los mensajes del idioma que pide el cliente.
            chain.proceed(
                chain.request().newBuilder().header("Accept-Language", "es-NI,es").build()
            )
        }
        .addInterceptor(
            SessionInterceptor(
                accessToken = { UserSession.accessToken },
                onUnauthorized = { token -> UserSession.expire(token) }
            )
        )
        .addInterceptor(loggingInterceptor)
        .build()

    /**
     * Render (plan gratis) apaga el API tras unos minutos sin uso y tarda en volver.
     * Esta llamada lo despierta desde la pantalla de inicio con un límite más largo que
     * el resto (90 s). Quien la llama puede dejar de esperar cuando quiera: el servidor
     * sigue arrancando igual. Devuelve false si el API no respondió.
     */
    suspend fun warmUp(): Boolean = suspendCancellableCoroutine { continuation ->
        val client = httpClient.newBuilder()
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()
        val call = client.newCall(Request.Builder().url(baseUrl + "health").get().build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) {
                response.use { continuation.resume(it.isSuccessful) }
            }

            override fun onFailure(call: Call, e: IOException) {
                continuation.resume(false)
            }
        })
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val marketplaceApiService: MarketplaceApiService by lazy {
        retrofit.create(MarketplaceApiService::class.java)
    }

    val authApiService: AuthApiService by lazy {
        retrofit.create(AuthApiService::class.java)
    }

    val communicationApiService: CommunicationApiService by lazy {
        retrofit.create(CommunicationApiService::class.java)
    }

    val networkApiService: NetworkApiService by lazy {
        retrofit.create(NetworkApiService::class.java)
    }

    val identityVerificationApiService: IdentityVerificationApiService by lazy {
        retrofit.create(IdentityVerificationApiService::class.java)
    }

    val accountSafetyApiService: AccountSafetyApiService by lazy {
        retrofit.create(AccountSafetyApiService::class.java)
    }

    val adminRefundApiService: AdminRefundApiService by lazy {
        retrofit.create(AdminRefundApiService::class.java)
    }

    val withdrawalApiService: WithdrawalApiService by lazy {
        retrofit.create(WithdrawalApiService::class.java)
    }
}
