package com.t4kash.app.ui.screen

import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.service.ApiErrorKind
import java.text.Normalizer
import java.util.Locale

/** Qué muestra la lista de Inicio. Un error nunca puede verse como una lista vacía. */
internal enum class FeedStatus {
    LOADING,

    /** La primera carga sigue en marcha, pero el servidor tarda porque estaba apagado. */
    WAKING_LOADING,

    /** El servidor no terminó de arrancar y hay que volver a intentar. */
    WAKING,
    OFFLINE,
    ERROR,

    /** De verdad no hay oportunidades abiertas. */
    EMPTY,

    /** Hay oportunidades, pero ninguna pasa la búsqueda o el filtro. */
    NO_RESULTS,
    CONTENT
}

internal fun feedStatus(
    openCount: Int,
    visibleCount: Int,
    isLoading: Boolean,
    isWakingServer: Boolean,
    hasError: Boolean,
    errorKind: ApiErrorKind?
): FeedStatus = when {
    visibleCount > 0 -> FeedStatus.CONTENT
    openCount > 0 -> FeedStatus.NO_RESULTS
    isLoading && isWakingServer -> FeedStatus.WAKING_LOADING
    isLoading -> FeedStatus.LOADING
    !hasError -> FeedStatus.EMPTY
    errorKind == ApiErrorKind.OFFLINE -> FeedStatus.OFFLINE
    errorKind == ApiErrorKind.SERVER_WAKING -> FeedStatus.WAKING
    else -> FeedStatus.ERROR
}

/** Las que se listan en Inicio. Las rápidas tienen su propio radar. */
internal fun openOpportunities(tasks: List<TaskDto>): List<TaskDto> =
    tasks.filter { it.hasStatus("PUBLICADA") && !it.isQuickTask }

/** [categoryId] en 0 no filtra por categoría. */
internal fun filterOpportunities(
    tasks: List<TaskDto>,
    query: String,
    categoryId: Int
): List<TaskDto> {
    val text = query.searchable()
    return tasks.filter { task ->
        (categoryId == 0 || task.idCategoria == categoryId) &&
            (text in task.titulo.searchable() || text in task.descripcion.searchable())
    }
}

// Casi nadie escribe las tildes al buscar.
private fun String.searchable(): String =
    Normalizer.normalize(trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(ACCENTS, "")

private val ACCENTS = Regex("\\p{Mn}+")
