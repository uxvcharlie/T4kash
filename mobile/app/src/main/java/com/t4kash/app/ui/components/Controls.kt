package com.t4kash.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4BorderStrong
import com.t4kash.app.ui.theme.T4KASHTheme
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4TextMuted

private val ButtonPadding = PaddingValues(
    horizontal = T4Spacing.lg,
    vertical = T4Spacing.sm
)

/**
 * Acción principal de la pantalla; debería haber una sola visible. Para que ocupe todo
 * el ancho, pasale `Modifier.fillMaxWidth()`. No le fijes la altura: crece con la letra.
 *
 * Con [loading] muestra el indicador y no responde a toques. [loadingText] reemplaza el
 * texto mientras tanto ("Enviando…").
 */
@Composable
fun T4PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    leadingIcon: ImageVector? = null
) {
    // Cargando no es lo mismo que deshabilitado: se conservan los colores activos para
    // que el texto se siga leyendo.
    val colors = if (loading) {
        ButtonDefaults.buttonColors(
            disabledContainerColor = MaterialTheme.colorScheme.primary,
            disabledContentColor = MaterialTheme.colorScheme.onPrimary
        )
    } else {
        ButtonDefaults.buttonColors()
    }
    Button(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = T4Size.button)
            .loadingSemantics(loading),
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.medium,
        colors = colors,
        contentPadding = ButtonPadding
    ) {
        ButtonContent(text, loading, loadingText, leadingIcon)
    }
}

/** Acción alternativa a la principal: volver, reintentar, actualizar. */
@Composable
fun T4SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    leadingIcon: ImageVector? = null
) {
    val colors = if (loading) {
        ButtonDefaults.outlinedButtonColors(
            contentColor = T4Primary,
            disabledContentColor = T4Primary
        )
    } else {
        ButtonDefaults.outlinedButtonColors(contentColor = T4Primary)
    }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = T4Size.button)
            .loadingSemantics(loading),
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.medium,
        colors = colors,
        border = BorderStroke(
            1.dp,
            if (enabled || loading) T4BorderStrong else T4Border
        ),
        contentPadding = ButtonPadding
    ) {
        ButtonContent(text, loading, loadingText, leadingIcon)
    }
}

@Composable
private fun ButtonContent(
    text: String,
    loading: Boolean,
    loadingText: String?,
    leadingIcon: ImageVector?
) {
    if (loading) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = LocalContentColor.current
        )
        Spacer(modifier = Modifier.width(T4Spacing.xs))
    } else if (leadingIcon != null) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(T4Spacing.xs))
    }
    Text(
        text = if (loading) loadingText ?: text else text,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center
    )
}

private fun Modifier.loadingSemantics(loading: Boolean): Modifier {
    return if (loading) semantics { stateDescription = "Cargando" } else this
}

/**
 * Filtro que se prende y se apaga. El área táctil mide 48 dp aunque el chip se vea más
 * bajo, así que en una fila basta con separar los chips `T4Spacing.xs`.
 *
 * [containerColor] y [contentColor] son los colores sin seleccionar, por ejemplo los de
 * [t4CategoryColors]. Seleccionado siempre va en menta y con una marca, para no depender
 * solo del color.
 */
@Composable
fun T4FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    containerColor: Color = T4Surface,
    contentColor: Color = T4TextMuted
) {
    val icon = if (selected) Icons.Filled.Check else leadingIcon
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                modifier = Modifier.padding(vertical = T4Spacing.xs),
                style = MaterialTheme.typography.labelLarge
            )
        },
        modifier = modifier,
        enabled = enabled,
        leadingIcon = icon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                )
            }
        },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = containerColor,
            labelColor = contentColor,
            iconColor = contentColor,
            selectedContainerColor = T4Mint,
            selectedLabelColor = T4MintDark,
            selectedLeadingIconColor = T4MintDark
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = T4BorderStrong,
            selectedBorderColor = T4MintDark,
            selectedBorderWidth = 1.dp
        )
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Preview(name = "Letra grande", fontScale = 2f, showBackground = true)
@Composable
private fun ButtonsPreview() {
    T4KASHTheme {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            val fullWidth = Modifier.fillMaxWidth()
            T4PrimaryButton("Publicar tarea", {}, fullWidth)
            T4PrimaryButton(
                text = "Publicar tarea",
                onClick = {},
                modifier = fullWidth,
                loading = true,
                loadingText = "Publicando…"
            )
            T4PrimaryButton("Publicar tarea", {}, fullWidth, enabled = false)
            T4SecondaryButton(
                text = "Actualizar",
                onClick = {},
                modifier = fullWidth,
                leadingIcon = Icons.Filled.Refresh
            )
            T4SecondaryButton("Actualizar", {}, fullWidth, loading = true)
            T4SecondaryButton("Actualizar", {}, fullWidth, enabled = false)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Composable
private fun FilterChipsPreview() {
    T4KASHTheme {
        Row(
            modifier = Modifier.padding(T4Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            val category = t4CategoryColors(2)
            T4FilterChip("Todas", selected = true, onClick = {})
            T4FilterChip("Pendientes", selected = false, onClick = {})
            T4FilterChip(
                label = "Diseño",
                selected = false,
                onClick = {},
                containerColor = category.container,
                contentColor = category.content
            )
        }
    }
}
