package com.t4kash.app.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.maplibre.compose.map.MapOptions
import org.maplibre.compose.map.OrnamentOptions

internal const val OPEN_FREE_MAP_STYLE_URI =
    "https://tiles.openfreemap.org/styles/liberty"

internal val DEFAULT_MAP_POSITION = org.maplibre.spatialk.geojson.Position(
    latitude = 12.11499,
    longitude = -86.23617
)

// La brújula y la escala quedarían debajo de los paneles.
internal val PHONE_MAP_OPTIONS = MapOptions(
    ornamentOptions = OrnamentOptions(isCompassEnabled = false, isScaleBarEnabled = false)
)

internal val MAP_ATTRIBUTION_HEIGHT = 40.dp

/** Cómo va la carga del mapa. [attempt] cambia en cada reintento para volver a crearlo. */
internal class MapLoader {
    var isLoading by mutableStateOf(true)
        private set
    var isBroken by mutableStateOf(false)
        private set
    var attempt by mutableIntStateOf(0)
        private set

    val isVisible: Boolean
        get() = !isLoading && !isBroken

    fun onLoaded() {
        isLoading = false
        isBroken = false
    }

    fun onFailed() {
        // Si ya se veía, un fallo suelto no es motivo para taparlo.
        if (isLoading) isBroken = true
        isLoading = false
    }

    fun reload() {
        isLoading = true
        isBroken = false
        attempt += 1
    }
}

@Composable
internal fun rememberMapLoader(): MapLoader {
    val loader = remember { MapLoader() }
    // Sin red, el visor se queda esperando y nunca avisa que falló.
    LaunchedEffect(loader.attempt) {
        delay(MAP_PATIENCE_MILLIS)
        loader.onFailed()
    }
    return loader
}

private const val MAP_PATIENCE_MILLIS = 15_000L
