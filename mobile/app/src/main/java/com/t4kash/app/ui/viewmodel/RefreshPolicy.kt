package com.t4kash.app.ui.viewmodel

internal enum class RefreshTarget {
    HOME,
    MY_TASKS,
    JOBS
}

internal class RefreshPolicy(
    private val maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis
) {
    private val lastSuccessfulRefresh = mutableMapOf<RefreshTarget, Long>()

    fun shouldRefresh(
        target: RefreshTarget,
        force: Boolean,
        isLoading: Boolean
    ): Boolean {
        // Quien fuerza reinicia la carga: Reintentar no puede quedar esperando a la anterior.
        if (force) {
            return true
        }
        if (isLoading) {
            return false
        }
        val lastRefresh = lastSuccessfulRefresh[target] ?: return true
        return currentTimeMillis() - lastRefresh >= maxAgeMillis
    }

    fun markSuccessful(target: RefreshTarget) {
        lastSuccessfulRefresh[target] = currentTimeMillis()
    }

    fun clear() {
        lastSuccessfulRefresh.clear()
    }

    private companion object {
        const val DEFAULT_MAX_AGE_MILLIS = 30_000L
    }
}
