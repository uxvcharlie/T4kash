package com.t4kash.app.ui.screen

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.t4kash.app.ui.GeoPoint
import com.t4kash.app.ui.model.TaskDto
import kotlinx.coroutines.delay
import org.maplibre.compose.location.UserLocationState
import org.maplibre.compose.location.rememberDefaultLocationProvider
import org.maplibre.compose.location.rememberNullLocationProvider
import org.maplibre.compose.location.rememberUserLocationState
import org.maplibre.spatialk.geojson.Position

/** Permiso de ubicación. Con [isBlocked], Android ya no pregunta: solo se da en Ajustes. */
internal class LocationAccess(
    val isGranted: Boolean,
    val isBlocked: Boolean,
    private val ask: () -> Unit,
    private val openSettings: () -> Unit
) {
    val actionLabel: String
        get() = if (isBlocked) "Abrir ajustes" else "Permitir ubicación"

    fun request() = if (isBlocked) openSettings() else ask()
}

@Composable
internal fun rememberLocationAccess(): LocationAccess {
    val context = LocalContext.current
    var isGranted by remember { mutableStateOf(context.hasLocationPermission()) }
    var isBlocked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        isGranted = context.hasLocationPermission()
        isBlocked = !isGranted && context.findActivity()?.let { activity ->
            LOCATION_PERMISSIONS.none {
                ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
            }
        } == true
    }
    // El permiso también cambia desde los ajustes del teléfono.
    LifecycleResumeEffect(Unit) {
        isGranted = context.hasLocationPermission()
        onPauseOrDispose { }
    }
    return LocationAccess(
        isGranted = isGranted,
        isBlocked = isBlocked && !isGranted,
        ask = { launcher.launch(LOCATION_PERMISSIONS) },
        openSettings = context::openAppSettings
    )
}

@SuppressLint("MissingPermission")
@Composable
internal fun rememberPhoneLocation(isGranted: Boolean): UserLocationState =
    rememberUserLocationState(
        if (isGranted) rememberDefaultLocationProvider() else rememberNullLocationProvider()
    )

internal val UserLocationState.usablePosition: Position?
    get() = location?.position?.value?.takeIf { it.toGeoPoint().isValid() }

/** Pasa a `true` cuando la ubicación tarda tanto que quizás está apagada. */
@Composable
internal fun rememberIsLocationLate(isWaiting: Boolean): Boolean {
    var isLate by remember { mutableStateOf(false) }
    LaunchedEffect(isWaiting) {
        isLate = false
        if (isWaiting) {
            delay(LOCATION_PATIENCE_MILLIS)
            isLate = true
        }
    }
    return isLate
}

internal fun Position.toGeoPoint() = GeoPoint(latitude, longitude)

internal fun TaskDto.geoPoint(): GeoPoint? {
    return GeoPoint(latitud ?: return null, longitud ?: return null).takeIf { it.isValid() }
}

internal fun Context.openLocationSettings() =
    openSettingsScreen(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))

private fun Context.openAppSettings() = openSettingsScreen(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
)

private fun Context.openSettingsScreen(intent: Intent) {
    runCatching { startActivity(intent) }
}

private fun Context.hasLocationPermission(): Boolean = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

private const val LOCATION_PATIENCE_MILLIS = 15_000L
