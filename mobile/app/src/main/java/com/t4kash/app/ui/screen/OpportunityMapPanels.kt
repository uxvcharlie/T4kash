package com.t4kash.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4ErrorState
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.modalityLabel
import com.t4kash.app.ui.formatDistance
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import kotlin.math.roundToInt

private class PanelText(
    val title: String,
    val detail: String? = null,
    val actionLabel: String? = null,
    val onAction: () -> Unit = {}
)

/** Explica qué se ve en el mapa. [radiusKm] va en `null` si no se sabe desde dónde medir. */
@Composable
internal fun MapPanel(
    status: MapStatus,
    isQuick: Boolean,
    visibleCount: Int,
    errorMessage: String?,
    access: LocationAccess,
    isLocationLate: Boolean,
    radiusKm: Float?,
    isCompact: Boolean,
    isMapVisible: Boolean,
    onRadiusChange: (Float) -> Unit,
    onRetry: () -> Unit,
    onShowList: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val maxRadius = if (isQuick) MAX_RADAR_RADIUS_KM else MAX_MAP_RADIUS_KM
    val text = when (status) {
        MapStatus.NEEDS_PERMISSION -> PanelText(
            title = "Activá tu ubicación",
            detail = "El radar busca tareas rápidas cerca de donde estás." +
                if (access.isBlocked) " Dale el permiso a T4KASH en los ajustes." else "",
            actionLabel = access.actionLabel,
            onAction = access::request
        )

        MapStatus.LOCATING -> PanelText("Buscando tu ubicación…")
        MapStatus.LOCATION_NOT_FOUND -> PanelText(
            title = "No encontramos tu ubicación",
            detail = "Revisá que la ubicación del teléfono esté encendida.",
            actionLabel = "Abrir ajustes",
            onAction = onOpenLocationSettings
        )

        MapStatus.LOADING -> PanelText(
            if (isQuick) "Buscando tareas rápidas…" else "Cargando oportunidades…"
        )

        MapStatus.OFFLINE -> PanelText(
            title = "Sin conexión a internet",
            detail = "Revisá tu wifi o tus datos móviles y volvé a intentar.",
            actionLabel = "Reintentar",
            onAction = onRetry
        )

        MapStatus.ERROR -> PanelText(
            title = if (isQuick) "No pudimos buscar" else "No pudimos cargar las oportunidades",
            detail = errorMessage,
            actionLabel = "Reintentar",
            onAction = onRetry
        )

        MapStatus.NOTHING_LOCATED -> PanelText(
            title = "No hay oportunidades en el mapa",
            detail = "Las que se hacen a distancia no tienen un lugar: están en la lista.",
            actionLabel = "Ver la lista",
            onAction = onBack
        )

        MapStatus.OUT_OF_RADIUS -> PanelText(
            title = if (isQuick) {
                "No hay tareas rápidas cerca"
            } else {
                "No hay oportunidades en este radio"
            },
            detail = if ((radiusKm ?: maxRadius) < maxRadius) {
                "Probá con un radio más grande."
            } else {
                "Ya estás buscando en el radio más grande. Volvé a mirar más tarde."
            },
            actionLabel = "Buscar de nuevo".takeIf { isQuick },
            onAction = onRetry
        )

        MapStatus.RESULTS -> PanelText(
            title = resultsTitle(isQuick, visibleCount),
            detail = when {
                radiusKm != null && isMapVisible ->
                    "Tocá un punto para verla. Los lugares son aproximados."

                radiusKm != null -> "Los lugares son aproximados."
                !access.isGranted -> "Con tu ubicación te decimos qué tan lejos están."
                isLocationLate -> "No encontramos tu ubicación. Revisá que esté encendida."
                else -> "Buscando tu ubicación…"
            },
            actionLabel = access.actionLabel.takeIf { !access.isGranted },
            onAction = access::request
        )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = T4Surface,
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = T4Spacing.md, vertical = T4Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
        ) {
            Text(
                text = text.title,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.titleMedium,
                color = T4Text
            )
            if (!isCompact || status != MapStatus.RESULTS) {
                text.detail?.let { SupportingText(it) }
            }
            if (!isCompact && radiusKm != null) {
                RadiusSlider(isQuick, radiusKm, maxRadius, onRadiusChange)
            }
            if (!isCompact && (text.actionLabel != null || visibleCount > 0)) {
                FlowRow(
                    modifier = Modifier.padding(top = T4Spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    text.actionLabel?.let { label ->
                        T4SecondaryButton(text = label, onClick = text.onAction)
                    }
                    if (visibleCount > 0) {
                        TextButton(
                            onClick = onShowList,
                            modifier = Modifier.heightIn(min = T4Size.touchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = null
                            )
                            Text("Ver en lista", Modifier.padding(start = T4Spacing.xs))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadiusSlider(
    isQuick: Boolean,
    radiusKm: Float,
    maxRadius: Float,
    onRadiusChange: (Float) -> Unit
) {
    val radius = radiusText(radiusKm)
    T4InfoRow(label = "Radio de búsqueda", value = radius)
    Slider(
        value = radiusKm,
        onValueChange = onRadiusChange,
        modifier = Modifier.semantics {
            contentDescription = "Radio de búsqueda"
            stateDescription = radius
        },
        valueRange = (if (isQuick) 0.25f else 5f)..maxRadius,
        steps = if (isQuick) 18 else 8
    )
}

private fun radiusText(radiusKm: Float): String = if (radiusKm < 1f) {
    "${(radiusKm * 1000).roundToInt()} m"
} else {
    "${amountText(radiusKm.toDouble())} km"
}

private fun resultsTitle(isQuick: Boolean, count: Int): String = when {
    isQuick && count == 1 -> "1 tarea rápida cerca"
    isQuick -> "$count tareas rápidas cerca"
    count == 1 -> "1 oportunidad en el mapa"
    else -> "$count oportunidades en el mapa"
}

/** Tapa el visor, que queda negro y sigue recibiendo gestos aunque no haya mapa. */
@Composable
internal fun MapBackdrop() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(T4Background)
            .pointerInput(Unit) { }
    )
}

@Composable
internal fun MapLoadState(
    isLoading: Boolean,
    isBroken: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isBroken) {
        T4ErrorState(
            title = "No pudimos cargar el mapa",
            message = "Revisá tu conexión y volvé a intentar.",
            modifier = modifier.verticalScroll(rememberScrollState()),
            icon = Icons.Filled.Map,
            onRetry = onRetry
        )
    } else if (isLoading) {
        Surface(modifier = modifier, shape = MaterialTheme.shapes.large, color = T4Surface) {
            T4LoadingState(
                modifier = Modifier.padding(horizontal = T4Spacing.md),
                message = "Cargando el mapa…",
                compact = true
            )
        }
    }
}

/** La oportunidad tocada en el mapa. [action] solo se usa en el radar. */
@Composable
internal fun MapTaskCard(
    task: TaskDto,
    distanceKm: Double?,
    action: OpportunityAction?,
    onStep: (OpportunityStep) -> Unit,
    onOpenDetail: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = T4Surface,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = task.titulo,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    color = T4Text
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Cerrar",
                        tint = T4TextMuted
                    )
                }
            }
            T4InfoRow(
                label = listOfNotNull(
                    modalityLabel(task.modalidad),
                    distanceKm?.let { "a ${formatDistance(it)}" }
                ).joinToString(" · ")
            ) {
                T4Amount(task.presupuesto)
            }
            action?.notice?.let { SupportingText(it) }
            val step = action?.primary
            if (step != null) {
                T4PrimaryButton(
                    text = step.label,
                    onClick = { onStep(step) },
                    modifier = Modifier.fillMaxWidth()
                )
                T4SecondaryButton(
                    text = "Ver detalle",
                    onClick = onOpenDetail,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                T4PrimaryButton(
                    text = "Ver detalle",
                    onClick = onOpenDetail,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
