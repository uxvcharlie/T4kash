package com.t4kash.app.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4PatternSurface
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.components.applicationStatusLabel
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4Spacing

@Composable
fun ApplicationSentScreen(
    application: ApplicationDto?,
    task: TaskDto?,
    onViewOpportunity: () -> Unit,
    onExplore: () -> Unit
) {
    var started by rememberSaveable { mutableStateOf(false) }
    val iconScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.5f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 320f),
        label = "successIconScale"
    )
    LaunchedEffect(Unit) { started = true }

    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = "Postulación enviada") }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            item(key = "enviada") { SentHero(task?.titulo, iconScale) }
            item(key = "resumen") {
                SectionCard(title = "Tu postulación") {
                    T4InfoRow(label = "Estado") {
                        T4StatusPill(
                            applicationStatusLabel(application?.estadoPostulacion ?: "PENDIENTE")
                        )
                    }
                    val price = application?.precioPropuesto ?: task?.presupuesto
                    if (price != null && price > 0) {
                        T4InfoRow(label = "Pediste") { T4Amount(price) }
                        T4InfoRow(label = "Recibís con pago protegido") {
                            T4Amount(quotePayment(price, cash = false).studentReceives)
                        }
                    }
                    T4InfoRow(
                        label = "Intento",
                        value = "${application?.numeroIntento ?: 1} de $MAX_ATTEMPTS"
                    )
                }
            }
            item(key = "sigue") {
                SectionCard(title = "Qué sigue") {
                    SupportingText(
                        "El cliente revisa las postulaciones y te avisamos cuando decida. " +
                            "Mientras tanto podés retirarla desde la oportunidad."
                    )
                }
            }
            item(key = "acciones") {
                Column(verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                    T4PrimaryButton(
                        text = "Seguir explorando",
                        onClick = onExplore,
                        modifier = Modifier.fillMaxWidth()
                    )
                    T4SecondaryButton(
                        text = "Ver la oportunidad",
                        onClick = onViewOpportunity,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SentHero(taskTitle: String?, iconScale: Float) {
    T4PatternSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(T4Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            Surface(
                modifier = Modifier
                    .size(72.dp)
                    .scale(iconScale),
                shape = CircleShape,
                color = T4Mint
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = T4MintDark,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Text(
                text = "¡Listo! Ya te postulaste",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (taskTitle != null) {
                Text(
                    text = taskTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
