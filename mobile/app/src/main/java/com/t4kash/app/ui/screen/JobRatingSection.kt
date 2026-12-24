package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4ErrorState
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.model.RatingDto
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

/** Las dos calificaciones del trabajo. El botón para calificar está arriba, en el estado. */
@Composable
internal fun RatingSection(
    myRating: RatingDto?,
    otherRating: RatingDto?,
    isLoading: Boolean,
    loadError: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (loadError != null) {
        T4ErrorState(
            message = loadError,
            modifier = modifier,
            title = "No pudimos cargar las calificaciones",
            onRetry = onRetry
        )
        return
    }
    SectionCard(modifier = modifier, title = "Calificaciones") {
        if (isLoading) {
            T4LoadingState(message = "Cargando calificaciones…", compact = true)
        } else {
            RatingEntry("La que diste", myRating, "Todavía no calificaste este trabajo.")
            RatingEntry("La que recibiste", otherRating, "Todavía no te calificaron.")
        }
    }
}

@Composable
private fun RatingEntry(title: String, rating: RatingDto?, emptyText: String) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = T4Text
        )
        if (rating == null) {
            SupportingText(emptyText)
        } else {
            StarRow(score = rating.puntuacion)
            rating.comentario?.takeIf { it.isNotBlank() }?.let { SupportingText(it) }
        }
    }
}

@Composable
private fun StarRow(score: Int) {
    Row(modifier = Modifier.clearAndSetSemantics { contentDescription = starsLabel(score) }) {
        repeat(MAX_STARS) { index -> StarIcon(filled = index < score, sizeDp = 22) }
    }
}

@Composable
private fun StarIcon(filled: Boolean, sizeDp: Int) {
    Icon(
        imageVector = if (filled) Icons.Filled.Star else Icons.Filled.StarBorder,
        contentDescription = null,
        tint = if (filled) T4MintDark else T4TextMuted,
        modifier = Modifier.size(sizeDp.dp)
    )
}

@Composable
internal fun RatingDialog(
    ratedPerson: String,
    isSubmitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (Int, String?) -> Unit
) {
    var score by rememberSaveable { mutableIntStateOf(0) }
    var comment by rememberSaveable { mutableStateOf("") }
    var missingScore by rememberSaveable { mutableStateOf(false) }

    ActionDialog(
        title = "¿Cómo te fue con $ratedPerson?",
        confirmLabel = "Enviar calificación",
        onConfirm = {
            if (score < 1) {
                missingScore = true
            } else {
                onSubmit(score, comment.trim().takeIf { it.isNotEmpty() })
            }
        },
        onDismiss = onDismiss,
        loading = isSubmitting,
        loadingLabel = "Enviando…",
        error = if (missingScore) "Elegí de 1 a 5 estrellas." else error
    ) {
        FlowRow(modifier = Modifier.selectableGroup()) {
            repeat(MAX_STARS) { index ->
                val value = index + 1
                Box(
                    modifier = Modifier
                        .size(T4Size.touchTarget)
                        .selectable(
                            selected = score == value,
                            enabled = !isSubmitting,
                            role = Role.RadioButton,
                            onClick = {
                                score = value
                                missingScore = false
                            }
                        )
                        .semantics { contentDescription = starsLabel(value) },
                    contentAlignment = Alignment.Center
                ) {
                    StarIcon(filled = index < score, sizeDp = 32)
                }
            }
        }
        T4TextField(
            value = comment,
            onValueChange = { comment = it },
            label = "Comentario (opcional)",
            maxLength = MAX_RATING_COMMENT_LENGTH,
            enabled = !isSubmitting,
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )
    }
}

private fun starsLabel(score: Int): String =
    if (score == 1) "1 estrella de $MAX_STARS" else "$score estrellas de $MAX_STARS"

private const val MAX_STARS = 5
private const val MAX_RATING_COMMENT_LENGTH = 500
