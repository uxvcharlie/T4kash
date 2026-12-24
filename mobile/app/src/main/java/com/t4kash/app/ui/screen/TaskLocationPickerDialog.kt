package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.t4kash.app.ui.GeoPoint
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.theme.T4BrandDark
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import kotlinx.coroutines.launch
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.rememberCameraState
import org.maplibre.compose.location.LocationPuck
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.ClickResult
import org.maplibre.spatialk.geojson.Position

/** Mapa a pantalla completa para marcar el lugar. Funciona también sin permiso de ubicación. */
@Composable
fun TaskLocationPickerDialog(
    initialLatitude: Double?,
    initialLongitude: Double?,
    onDismiss: () -> Unit,
    onLocationSelected: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasInitialPlace = initialLatitude != null && initialLongitude != null
    // Se guarda por separado para no perder el punto al girar el teléfono.
    var latitude by rememberSaveable { mutableStateOf(initialLatitude) }
    var longitude by rememberSaveable { mutableStateOf(initialLongitude) }
    val selected = latitude?.let { lat -> longitude?.let { GeoPoint(lat, it) } }
    val mapLoader = rememberMapLoader()
    val cameraState = rememberCameraState(
        firstPosition = CameraPosition(
            target = selected?.let { Position(latitude = it.latitude, longitude = it.longitude) }
                ?: DEFAULT_MAP_POSITION,
            zoom = if (selected == null) 12.0 else 16.0
        )
    )
    val access = rememberLocationAccess()
    val locationState = rememberPhoneLocation(access.isGranted)
    val userPosition = locationState.usablePosition
    var hasCenteredOnUser by rememberSaveable { mutableStateOf(hasInitialPlace) }

    fun choose(position: Position) {
        latitude = position.latitude
        longitude = position.longitude
    }

    LaunchedEffect(userPosition != null) {
        if (userPosition != null && !hasCenteredOnUser) {
            hasCenteredOnUser = true
            choose(userPosition)
            cameraState.animateTo(CameraPosition(target = userPosition, zoom = 16.0))
        }
    }
    LaunchedEffect(cameraState.isCameraMoving) {
        if (!cameraState.isCameraMoving && mapLoader.isVisible) {
            cameraState.position.target.takeIf { it.toGeoPoint().isValid() }?.let(::choose)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            topBar = { T4TopBar(title = "¿Dónde es?", onBack = onDismiss) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                key(mapLoader.attempt) {
                    MaplibreMap(
                        modifier = Modifier.fillMaxSize(),
                        baseStyle = BaseStyle.Uri(OPEN_FREE_MAP_STYLE_URI),
                        cameraState = cameraState,
                        options = PHONE_MAP_OPTIONS,
                        onMapClick = { position, _ ->
                            choose(position)
                            scope.launch {
                                cameraState.animateTo(
                                    cameraState.position.copy(target = position)
                                )
                            }
                            ClickResult.Consume
                        },
                        onMapLoadFinished = mapLoader::onLoaded,
                        onMapLoadFailed = { mapLoader.onFailed() }
                    ) {
                        if (access.isGranted) {
                            LocationPuck(
                                idPrefix = "t4kash-picker-user",
                                location = locationState.location,
                                cameraState = cameraState,
                                colors = phonePuckColors()
                            )
                        }
                    }
                }
                if (!mapLoader.isVisible) {
                    MapBackdrop()
                } else {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 38.dp)
                            .size(48.dp),
                        tint = if (selected == null) T4TextMuted else T4Primary
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = T4Spacing.sm)
                        .padding(top = T4Spacing.sm, bottom = MAP_ATTRIBUTION_HEIGHT),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        MapLoadState(
                            isLoading = mapLoader.isLoading,
                            isBroken = mapLoader.isBroken,
                            onRetry = mapLoader::reload
                        )
                    }
                    FloatingActionButton(
                        onClick = {
                            when {
                                userPosition != null -> {
                                    choose(userPosition)
                                    scope.launch {
                                        cameraState.animateTo(
                                            CameraPosition(target = userPosition, zoom = 16.0)
                                        )
                                    }
                                }

                                access.isGranted -> context.openLocationSettings()
                                else -> access.request()
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                        containerColor = T4Mint,
                        contentColor = T4BrandDark
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = "Usar mi ubicación"
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = T4Surface,
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(T4Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
                        ) {
                            Text(
                                text = when {
                                    selected != null ->
                                        "Listo: ya hay un lugar elegido. Los demás ven solo la " +
                                            "zona hasta que elijas a alguien."

                                    mapLoader.isBroken ->
                                        "Sin el mapa, solo podés usar tu ubicación actual."

                                    else -> "Mové el mapa hasta que el marcador quede en el lugar."
                                },
                                modifier = Modifier.semantics {
                                    liveRegion = LiveRegionMode.Polite
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = T4Text
                            )
                            T4PrimaryButton(
                                text = "Usar este lugar",
                                onClick = {
                                    selected?.let {
                                        onLocationSelected(it.latitude, it.longitude)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = selected != null
                            )
                        }
                    }
                }
            }
        }
    }
}
