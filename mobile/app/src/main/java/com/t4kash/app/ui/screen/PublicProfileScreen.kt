package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.activityStamp
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.PublicIdentityDto
import com.t4kash.app.ui.model.PublicProfileDto
import com.t4kash.app.ui.model.RatingDto
import com.t4kash.app.ui.monthAndYear
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.PeopleSafetyViewModel
import com.t4kash.app.ui.viewmodel.PublicProfileViewModel
import java.util.Locale

@Composable
fun PublicProfileScreen(
    username: String,
    viewModel: PublicProfileViewModel,
    safetyViewModel: PeopleSafetyViewModel,
    currentUserId: Int?,
    onBack: () -> Unit,
    onSafetyChanged: () -> Unit
) {
    val state = viewModel.uiState
    val identity = state.profile?.identidad
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(username) { viewModel.load(username) }
    SnackbarMessage(
        safetyViewModel.uiState.infoMessage,
        snackbarHostState,
        safetyViewModel::clearInfo
    )

    Scaffold(
        containerColor = T4Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            T4TopBar(
                title = "Perfil",
                onBack = onBack,
                actions = {
                    // Nadie se bloquea ni se reporta a sí mismo.
                    if (identity != null && identity.idUsuario != currentUserId) {
                        PersonSafetyMenu(
                            target = SafetyTarget(identity.idUsuario, identity.nombreCompleto),
                            viewModel = safetyViewModel,
                            onChanged = onSafetyChanged
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            when {
                state.profile != null -> profileContent(
                    profile = state.profile,
                    isBlocked = safetyViewModel.uiState.isBlocked(
                        state.profile.identidad.idUsuario
                    )
                )

                state.errorMessage != null -> item {
                    ConnectionErrorState(
                        message = state.errorMessage,
                        onRetry = { viewModel.load(username) }
                    )
                }

                else -> item { T4LoadingState(message = "Cargando perfil…") }
            }
        }
    }
}

private fun LazyListScope.profileContent(
    profile: PublicProfileDto,
    isBlocked: Boolean
) {
    item { PublicHeader(profile.identidad, isBlocked) }
    item {
        AccountCard(title = "Reputación") {
            Column(
                modifier = Modifier.padding(T4Spacing.md),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
            ) {
                val average = profile.promedioCalificacion
                if (average == null || profile.totalCalificaciones == 0L) {
                    Text(
                        text = "Todavía no tiene calificaciones.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = T4TextMuted
                    )
                } else {
                    Text(
                        text = ratingSummary(average, profile.totalCalificaciones),
                        style = MaterialTheme.typography.titleMedium,
                        color = T4Text
                    )
                }
                profile.insignia?.let { T4StatusPill(it, T4StatusTone.SUCCESS) }
                T4InfoRow("Trabajos completados", profile.trabajosCompletados.toString())
                T4InfoRow("Publicaciones", profile.publicaciones.toString())
                T4InfoRow("En T4KASH desde", monthAndYear(profile.miembroDesde))
            }
        }
    }
    if (profile.ultimasResenas.isNotEmpty()) {
        item {
            Text(
                text = "Últimas reseñas",
                style = MaterialTheme.typography.titleMedium,
                color = T4Text,
                modifier = Modifier.semantics { heading() }
            )
        }
        items(profile.ultimasResenas, key = { it.idCalificacion }) { ReviewCard(it) }
    }
}

/** "4.8 de 5, 12 calificaciones" */
internal fun ratingSummary(average: Double, total: Long): String =
    String.format(Locale.US, "%.1f de 5, ", average) +
        if (total == 1L) "1 calificación" else "$total calificaciones"

/**
 * De otra persona solo se sabe si T4KASH validó que es estudiante, no si verificó su
 * identidad. Por eso la píldora nombra lo primero y no dice "cuenta verificada".
 */
@Composable
private fun PublicHeader(identity: PublicIdentityDto, isBlocked: Boolean) {
    AccountCard {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                T4Avatar(name = identity.nombreCompleto, size = 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = identity.nombreCompleto,
                        style = MaterialTheme.typography.titleLarge,
                        color = T4Text
                    )
                    Text(
                        text = "@${identity.nombreUsuario}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = T4TextMuted
                    )
                }
            }
            if (isBlocked) T4StatusPill("Bloqueaste a esta persona", T4StatusTone.DANGER)
            when {
                identity.estudianteVerificado ->
                    T4StatusPill("Estudiante verificado", T4StatusTone.SUCCESS)

                identity.nombreUniversidad != null ->
                    T4StatusPill("Estudiante sin verificar", T4StatusTone.NEUTRAL)
            }
            listOfNotNull(identity.nombreCarrera, identity.nombreUniversidad).forEach {
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = T4TextMuted)
            }
        }
    }
}

@Composable
private fun ReviewCard(review: RatingDto) {
    AccountCard {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            Stars(review.puntuacion)
            review.comentario?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, style = MaterialTheme.typography.bodyLarge, color = T4Text)
            }
            Text(
                text = listOfNotNull(
                    review.calificador?.let { "@${it.nombreUsuario}" },
                    activityStamp(review.fechaCalificacion)
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = T4TextMuted
            )
        }
    }
}

@Composable
private fun Stars(rating: Int) {
    Row(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = if (rating == 1) "1 estrella de 5" else "$rating estrellas de 5"
        }
    ) {
        repeat(5) { index ->
            Icon(
                imageVector = if (index < rating) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = null,
                tint = if (index < rating) T4MintDark else T4TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
