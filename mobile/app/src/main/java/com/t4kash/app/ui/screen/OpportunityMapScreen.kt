package com.t4kash.app.ui.screen

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.GeoPoint
import com.t4kash.app.ui.components.SearchableSelectionDialog
import com.t4kash.app.ui.components.SelectionOption
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.distanceInKilometers
import com.t4kash.app.ui.formatDistance
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.session.UserSession
import com.t4kash.app.ui.theme.T4BrandDark
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraState
import org.maplibre.compose.camera.rememberCameraState
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.location.LocationPuck
import org.maplibre.compose.location.LocationPuckColors
import org.maplibre.compose.location.UserLocationState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.ClickResult
import org.maplibre.spatialk.geojson.Position
import kotlin.math.roundToLong

/**
 * Mapa de oportunidades y, con [quickMode], radar de tareas rápidas alrededor del teléfono.
 * [isIdentityVerified] va en `null` mientras no se sepa.
 */
@Composable
fun OpportunityMapScreen(
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onTaskSelected: (Int) -> Unit,
    focusedTaskId: Int? = null,
    quickMode: Boolean = false,
    onQuickClaimed: (Int) -> Unit = {},
    onOpenJob: (Int) -> Unit = {},
    onVerifyIdentity: () -> Unit = {},
    isIdentityVerified: Boolean? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = viewModel.uiState
    val focusedTask = state.taskById(focusedTaskId)?.takeIf { it.hasPlaceOnMap }
    val locatedTasks = remember(state.tasks, state.quickTasks, focusedTask, quickMode) {
        val listed = if (quickMode) {
            state.quickTasks.map { it.tarea }.filter { it.hasStatus("PUBLICADA") }
        } else {
            openOpportunities(state.tasks)
        }
        (listOfNotNull(focusedTask) + listed)
            .distinctBy { it.idTarea }
            .filter { it.hasPlaceOnMap && it.geoPoint() != null }
    }
    val quickDistances = remember(state.quickTasks) {
        state.quickTasks.associate { it.tarea.idTarea to it.distanciaKm }
    }

    val access = rememberLocationAccess()
    val locationState = rememberPhoneLocation(access.isGranted)
    val userPosition = locationState.usablePosition
    val isLocationLate = rememberIsLocationLate(access.isGranted && userPosition == null)

    var radiusKm by rememberSaveable(quickMode) {
        mutableFloatStateOf(if (quickMode) 1f else MAX_MAP_RADIUS_KM)
    }
    val visibleTasks = remember(locatedTasks, userPosition, radiusKm, focusedTaskId) {
        locatedTasks.filter { task ->
            val distance = userPosition?.let { task.distanceFrom(it) }
            quickMode || distance == null || task.idTarea == focusedTaskId ||
                distance <= radiusKm
        }
    }
    fun distanceOf(task: TaskDto): Double? =
        quickDistances[task.idTarea].takeIf { quickMode }
            ?: userPosition?.let { task.distanceFrom(it) }

    var selectedTaskId by rememberSaveable(focusedTaskId) { mutableStateOf(focusedTaskId) }
    val selectedTask = visibleTasks.firstOrNull { it.idTarea == selectedTaskId }
    var searchCount by rememberSaveable { mutableIntStateOf(0) }
    var hasAskedForLocation by rememberSaveable { mutableStateOf(false) }
    var hasCenteredCamera by rememberSaveable { mutableStateOf(false) }
    val mapLoader = rememberMapLoader()
    var showList by rememberSaveable { mutableStateOf(false) }
    var claimTaskId by rememberSaveable { mutableStateOf<Int?>(null) }
    var hasSubmittedClaim by rememberSaveable { mutableStateOf(false) }
    val cameraState = rememberCameraState(
        firstPosition = CameraPosition(target = DEFAULT_MAP_POSITION, zoom = 11.5)
    )

    LaunchedEffect(Unit) {
        if (quickMode) {
            viewModel.clearQuickTaskFeedback()
            viewModel.refreshJobs()
            // El radar no sirve sin ubicación. El mapa común la pide solo si la persona quiere.
            if (!access.isGranted && !hasAskedForLocation) {
                hasAskedForLocation = true
                access.request()
            }
        } else {
            viewModel.refresh()
            if (focusedTaskId != null && focusedTask == null) viewModel.loadTask(focusedTaskId)
        }
    }
    // El GPS se mueve unos metros todo el tiempo: se busca de nuevo cada cien, más o menos.
    val searchPoint = userPosition?.let { it.latitude.rounded() to it.longitude.rounded() }
    LaunchedEffect(quickMode, searchPoint, radiusKm, searchCount) {
        if (!quickMode || searchPoint == null) return@LaunchedEffect
        delay(SEARCH_DELAY_MILLIS)
        viewModel.searchQuickTasks(
            latitude = searchPoint.first,
            longitude = searchPoint.second,
            radiusKm = radiusKm.toDouble()
        )
    }
    LaunchedEffect(state.claimedQuickJob?.idTrabajo) {
        state.claimedQuickJob?.idTrabajo?.let(onQuickClaimed)
    }
    val firstPlace = locatedTasks.firstOrNull()?.geoPoint()
    LaunchedEffect(focusedTask?.idTarea, userPosition != null, firstPlace, access.isGranted) {
        if (hasCenteredCamera) return@LaunchedEffect
        val focusedPlace = focusedTask?.geoPoint()
        val target = focusedPlace?.toPosition()
            ?: userPosition.takeIf { focusedTaskId == null }
            ?: firstPlace?.toPosition().takeIf { focusedTaskId == null && !access.isGranted }
            ?: return@LaunchedEffect
        hasCenteredCamera = focusedPlace != null || userPosition != null
        cameraState.animateTo(CameraPosition(target = target, zoom = 14.0))
    }

    fun select(task: TaskDto) {
        selectedTaskId = task.idTarea
        task.geoPoint()?.let { place ->
            scope.launch {
                cameraState.animateTo(CameraPosition(target = place.toPosition(), zoom = 15.0))
            }
        }
    }

    if (showList) {
        SearchableSelectionDialog(
            title = if (quickMode) "Tareas rápidas" else "Oportunidades",
            options = visibleTasks.map { task ->
                SelectionOption(
                    task.idTarea,
                    listOfNotNull(
                        task.titulo,
                        formatNioCurrency(task.presupuesto).replace(' ', '\u00A0'),
                        distanceOf(task)?.let(::formatDistance)
                    ).joinToString(" · ")
                )
            },
            selectedId = selectedTaskId,
            onDismiss = { showList = false },
            onSelected = { id -> visibleTasks.firstOrNull { it.idTarea == id }?.let(::select) }
        )
    }
    state.quickTasks.firstOrNull { it.tarea.idTarea == claimTaskId }?.let { quickTask ->
        ClaimQuickTaskDialog(
            task = quickTask.tarea,
            distanceKm = quickTask.distanciaKm,
            isClaiming = state.claimingQuickTaskId != null,
            error = state.quickTasksError.takeIf { hasSubmittedClaim },
            onConfirm = {
                hasSubmittedClaim = true
                viewModel.claimQuickTask(quickTask.tarea.idTarea)
            },
            onDismiss = {
                claimTaskId = null
                viewModel.clearQuickTaskFeedback()
                // Si no se pudo tomar, puede que ya no esté.
                if (hasSubmittedClaim) searchCount += 1
            }
        )
    }

    Scaffold(
        topBar = {
            T4TopBar(title = if (quickMode) "Tareas rápidas" else "Mapa", onBack = onBack)
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            key(mapLoader.attempt) {
                OpportunityMap(
                    tasks = visibleTasks,
                    selectedTask = selectedTask,
                    cameraState = cameraState,
                    locationState = locationState.takeIf { access.isGranted },
                    onTaskSelected = { selectedTaskId = it },
                    onLoaded = mapLoader::onLoaded,
                    onFailed = mapLoader::onFailed
                )
            }
            if (!mapLoader.isVisible) MapBackdrop()
            if (quickMode && userPosition != null && mapLoader.isVisible) {
                RadarPulse(modifier = Modifier.align(Alignment.Center))
            }
            val status = mapStatus(
                isQuick = quickMode,
                hasPermission = access.isGranted,
                hasPosition = userPosition != null,
                isLocationLate = isLocationLate,
                isLoading = if (quickMode) state.isLoadingQuickTasks else state.isLoading,
                hasError = if (quickMode) {
                    state.quickTasksError != null && claimTaskId == null
                } else {
                    state.errorMessage != null
                },
                errorKind = state.errorKind.takeIf { !quickMode },
                locatedCount = locatedTasks.size,
                visibleCount = visibleTasks.size
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 420.dp)
                    .fillMaxSize()
                    .padding(horizontal = T4Spacing.sm)
                    // Abajo queda a la vista la atribución del mapa, que es obligatoria.
                    .padding(top = T4Spacing.sm, bottom = MAP_ATTRIBUTION_HEIGHT),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(if (selectedTask == null) 4f else 1f, fill = false),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
                ) {
                    MapPanel(
                        status = status,
                        isQuick = quickMode,
                        visibleCount = visibleTasks.size,
                        errorMessage = if (quickMode) state.quickTasksError else state.errorMessage,
                        access = access,
                        isLocationLate = isLocationLate,
                        radiusKm = radiusKm.takeIf { userPosition != null },
                        isCompact = selectedTask != null,
                        isMapVisible = mapLoader.isVisible,
                        onRadiusChange = { radiusKm = it },
                        onRetry = {
                            if (quickMode) searchCount += 1 else viewModel.refresh(force = true)
                            if (mapLoader.isBroken) mapLoader.reload()
                        },
                        onShowList = { showList = true },
                        onOpenLocationSettings = context::openLocationSettings,
                        onBack = onBack,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!mapLoader.isBroken || selectedTask == null && status != MapStatus.OFFLINE) {
                        MapLoadState(
                            isLoading = mapLoader.isLoading,
                            isBroken = mapLoader.isBroken,
                            onRetry = mapLoader::reload,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(top = T4Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
                ) {
                    if (!mapLoader.isBroken) {
                        FloatingActionButton(
                            onClick = {
                                if (userPosition == null) {
                                    if (access.isGranted) {
                                        context.openLocationSettings()
                                    } else {
                                        access.request()
                                    }
                                } else {
                                    scope.launch {
                                        cameraState.animateTo(
                                            CameraPosition(target = userPosition, zoom = 15.0)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.align(Alignment.End),
                            containerColor = T4Mint,
                            contentColor = T4BrandDark
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = if (userPosition == null) {
                                    "Activar mi ubicación"
                                } else {
                                    "Centrar en mi ubicación"
                                }
                            )
                        }
                    }
                    selectedTask?.let { task ->
                        val user = UserSession.current?.user
                        val job = state.jobs.firstOrNull { it.idTarea == task.idTarea }
                        MapTaskCard(
                            task = task,
                            distanceKm = distanceOf(task),
                            action = if (quickMode) {
                                opportunityAction(
                                    task = task,
                                    userId = user?.id,
                                    isStudent = user?.roles?.contains("ESTUDIANTE") == true,
                                    application = null,
                                    job = job,
                                    activeJobs = activeJobCount(state.jobs, user?.id),
                                    isVerified = isIdentityVerified,
                                    isChecking = false,
                                    now = nicaraguaNow()
                                )
                            } else {
                                null
                            },
                            onStep = { step ->
                                when (step) {
                                    OpportunityStep.CLAIM -> {
                                        viewModel.clearQuickTaskFeedback()
                                        hasSubmittedClaim = false
                                        claimTaskId = task.idTarea
                                    }

                                    OpportunityStep.VERIFY -> onVerifyIdentity()
                                    OpportunityStep.OPEN_JOB -> job?.let { onOpenJob(it.idTrabajo) }
                                    else -> onTaskSelected(task.idTarea)
                                }
                            },
                            onOpenDetail = { onTaskSelected(task.idTarea) },
                            onClose = { selectedTaskId = null },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpportunityMap(
    tasks: List<TaskDto>,
    selectedTask: TaskDto?,
    cameraState: CameraState,
    locationState: UserLocationState?,
    onTaskSelected: (Int) -> Unit,
    onLoaded: () -> Unit,
    onFailed: () -> Unit
) {
    val taskGeoJson = remember(tasks) { tasks.toGeoJson() }
    val selectedGeoJson = remember(selectedTask) { selectedTask?.let { listOf(it).toGeoJson() } }
    MaplibreMap(
        modifier = Modifier.fillMaxSize(),
        baseStyle = BaseStyle.Uri(OPEN_FREE_MAP_STYLE_URI),
        cameraState = cameraState,
        options = PHONE_MAP_OPTIONS,
        onMapLoadFinished = onLoaded,
        onMapLoadFailed = { onFailed() }
    ) {
        val taskSource = rememberGeoJsonSource(data = GeoJsonData.JsonString(taskGeoJson))
        // El halo también recibe el toque: el punto solo mide 24 dp.
        CircleLayer(
            id = "t4kash-task-halo",
            source = taskSource,
            radius = const(24.dp),
            color = const(T4Primary.copy(alpha = 0.18f)),
            strokeColor = const(Color.Transparent),
            onClick = { features ->
                val taskId = features.firstOrNull()
                    ?.properties
                    ?.get("idTarea")
                    ?.jsonPrimitive
                    ?.intOrNull
                if (taskId != null) {
                    onTaskSelected(taskId)
                    ClickResult.Consume
                } else {
                    ClickResult.Pass
                }
            }
        )
        CircleLayer(
            id = "t4kash-tasks",
            source = taskSource,
            radius = const(9.dp),
            color = const(T4Primary),
            strokeColor = const(Color.White),
            strokeWidth = const(3.dp)
        )
        selectedGeoJson?.let { geoJson ->
            CircleLayer(
                id = "t4kash-selected-task",
                source = rememberGeoJsonSource(data = GeoJsonData.JsonString(geoJson)),
                radius = const(12.dp),
                color = const(T4Mint),
                strokeColor = const(T4BrandDark),
                strokeWidth = const(3.dp)
            )
        }
        locationState?.let {
            LocationPuck(
                idPrefix = "t4kash-user",
                location = it.location,
                cameraState = cameraState,
                colors = phonePuckColors()
            )
        }
    }
}

internal fun phonePuckColors() = LocationPuckColors(
    dotFillColorCurrentLocation = T4Mint,
    dotFillColorOldLocation = T4TextMuted,
    dotStrokeColor = T4BrandDark,
    shadowColor = T4BrandDark,
    accuracyStrokeColor = T4Mint,
    accuracyFillColor = T4Mint.copy(alpha = 0.18f),
    bearingColor = T4Primary
)

@Composable
private fun RadarPulse(modifier: Modifier = Modifier) {
    val progress by rememberInfiniteTransition(label = "radar").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar-pulse"
    )
    Canvas(modifier = modifier.size(220.dp)) {
        listOf(0f, 0.33f, 0.66f).forEach { offset ->
            val wave = (progress + offset) % 1f
            drawCircle(
                color = T4Mint.copy(alpha = (1f - wave) * 0.55f),
                radius = size.minDimension * 0.5f * wave,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

private fun List<TaskDto>.toGeoJson(): String {
    val features = JSONArray()
    forEach { task ->
        val place = task.geoPoint() ?: return@forEach
        features.put(
            JSONObject()
                .put("type", "Feature")
                .put(
                    "geometry",
                    JSONObject()
                        .put("type", "Point")
                        .put(
                            "coordinates",
                            JSONArray().put(place.longitude).put(place.latitude)
                        )
                )
                .put("properties", JSONObject().put("idTarea", task.idTarea))
        )
    }
    return JSONObject()
        .put("type", "FeatureCollection")
        .put("features", features)
        .toString()
}

private fun TaskDto.distanceFrom(position: Position): Double? =
    geoPoint()?.let { distanceInKilometers(position.toGeoPoint(), it) }

private fun GeoPoint.toPosition() =
    Position(latitude = latitude, longitude = longitude)

private fun Double.rounded(): Double = (this * 1_000).roundToLong() / 1_000.0

internal const val MAX_MAP_RADIUS_KM = 50f
internal const val MAX_RADAR_RADIUS_KM = 5f
private const val SEARCH_DELAY_MILLIS = 350L
