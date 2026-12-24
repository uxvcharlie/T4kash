package com.t4kash.app.ui.screen

import com.t4kash.app.ui.service.ApiErrorKind

/** Qué explica el panel del mapa. */
internal enum class MapStatus {
    /** El radar no puede buscar sin saber dónde está la persona. */
    NEEDS_PERMISSION,
    LOCATING,
    LOCATION_NOT_FOUND,
    LOADING,
    OFFLINE,
    ERROR,

    /** Hay oportunidades abiertas, pero ninguna con un punto en el mapa. */
    NOTHING_LOCATED,
    OUT_OF_RADIUS,
    RESULTS
}

/**
 * El mapa común funciona sin ubicación: solo pierde la distancia y el radio. El radar de
 * tareas rápidas ([isQuick]) sí la necesita, porque el backend busca alrededor de un punto.
 */
internal fun mapStatus(
    isQuick: Boolean,
    hasPermission: Boolean,
    hasPosition: Boolean,
    isLocationLate: Boolean,
    isLoading: Boolean,
    hasError: Boolean,
    errorKind: ApiErrorKind?,
    locatedCount: Int,
    visibleCount: Int
): MapStatus = when {
    isQuick && !hasPosition -> when {
        !hasPermission -> MapStatus.NEEDS_PERMISSION
        isLocationLate -> MapStatus.LOCATION_NOT_FOUND
        else -> MapStatus.LOCATING
    }

    isLoading && (isQuick || visibleCount == 0) -> MapStatus.LOADING
    hasError && (isQuick || locatedCount == 0) ->
        if (errorKind == ApiErrorKind.OFFLINE) MapStatus.OFFLINE else MapStatus.ERROR

    visibleCount > 0 -> MapStatus.RESULTS
    isQuick || locatedCount > 0 -> MapStatus.OUT_OF_RADIUS
    else -> MapStatus.NOTHING_LOCATED
}
