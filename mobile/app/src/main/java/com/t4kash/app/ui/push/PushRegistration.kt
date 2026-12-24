package com.t4kash.app.ui.push

import android.content.Context
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.t4kash.app.ui.model.FcmTokenRequest
import com.t4kash.app.ui.repository.AuthRepository
import com.t4kash.app.ui.session.UserSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Mantiene el token de Firebase de acuerdo con la sesión: lo registra mientras hay una y lo
 * borra al cerrarla. Sigue a [UserSession], así vale igual para salir, que venza la sesión o
 * eliminar la cuenta.
 */
// Firebase propone identificar el teléfono de otra forma, pero el backend envía a un token.
@Suppress("DEPRECATION")
internal object PushRegistration {
    private const val TAG = "PushRegistration"
    private const val ATTEMPTS = 4
    private const val RETRY_DELAY_MILLIS = 20_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tokenVersion = MutableStateFlow(0)
    private var started = false

    /** Sin `google-services.json` no hay Firebase: la app funciona igual, sin push. */
    fun isAvailable(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun start(context: Context, repository: AuthRepository = AuthRepository()) {
        val appContext = context.applicationContext
        if (started || !isAvailable(appContext)) return
        started = true
        scope.launch {
            var hadSession = false
            combine(UserSession.session, tokenVersion) { session, version ->
                session?.user?.id to version
            }.distinctUntilChanged().collectLatest { (userId, _) ->
                if (userId != null) {
                    hadSession = true
                    register(repository)
                } else if (hadSession) {
                    hadSession = false
                    withContext(NonCancellable) { forget(appContext) }
                }
            }
        }
    }

    fun onTokenChanged() = tokenVersion.update { it + 1 }

    /** Insiste un poco: el servidor puede estar arrancando cuando se abre la app. */
    private suspend fun register(repository: AuthRepository) {
        repeat(ATTEMPTS) { attempt ->
            if (attempt > 0) delay(RETRY_DELAY_MILLIS * attempt)
            val token = messagingResult { it.token }
            if (token != null && repository.enviarTokenFCM(FcmTokenRequest(token))) return
        }
        Log.w(TAG, "No se pudo registrar el token de push.")
    }

    private suspend fun forget(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
        messagingResult { it.deleteToken() }
    }

    private suspend fun <T> messagingResult(request: (FirebaseMessaging) -> Task<T>): T? =
        suspendCancellableCoroutine { continuation ->
            try {
                request(FirebaseMessaging.getInstance()).addOnCompleteListener { task ->
                    continuation.resume(if (task.isSuccessful) task.result else null)
                }
            } catch (exception: IllegalStateException) {
                Log.w(TAG, "Firebase no está disponible.", exception)
                continuation.resume(null)
            }
        }
}
