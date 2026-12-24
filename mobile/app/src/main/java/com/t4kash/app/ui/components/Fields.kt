package com.t4kash.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import com.t4kash.app.ui.theme.T4AmountStyles
import com.t4kash.app.ui.theme.T4KASHTheme
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface

/**
 * Campo de texto de la app, a todo el ancho y visible sobre el teclado.
 *
 * El [error] se muestra debajo del campo y reemplaza a [helper] mientras exista. Con
 * [maxLength] aparece el contador y no se aceptan más caracteres que ese máximo.
 */
@Composable
fun T4TextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    helper: String? = null,
    error: String? = null,
    maxLength: Int? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val message = error ?: helper
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(if (maxLength == null) input else input.take(maxLength))
        },
        modifier = modifier
            .fillMaxWidth()
            .keepVisibleAboveKeyboard()
            .then(
                if (error != null) Modifier.semantics { this.error(error) } else Modifier
            ),
        enabled = enabled,
        readOnly = readOnly,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let {
            { Icon(imageVector = it, contentDescription = null) }
        },
        trailingIcon = trailingIcon,
        supportingText = if (message != null || maxLength != null) {
            {
                FieldSupport(
                    message = message,
                    isError = error != null,
                    length = value.length,
                    maxLength = maxLength
                )
            }
        } else {
            null
        },
        isError = error != null,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = T4Surface,
            unfocusedContainerColor = T4Surface,
            errorContainerColor = T4Surface
        )
    )
}

@Composable
private fun FieldSupport(
    message: String?,
    isError: Boolean,
    length: Int,
    maxLength: Int?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)
    ) {
        Text(
            text = message.orEmpty(),
            modifier = Modifier
                .weight(1f)
                .then(
                    if (isError) {
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    } else {
                        Modifier
                    }
                )
        )
        if (maxLength != null) {
            Text(
                text = "$length/$maxLength",
                modifier = Modifier.semantics {
                    contentDescription = "$length de $maxLength caracteres"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = T4AmountStyles.small.fontFeatureSettings
                )
            )
        }
    }
}

/**
 * Campo de contraseña con el botón de mostrar y ocultar incluido.
 *
 * Usá [isNewPassword] al crear o cambiar una contraseña, para que el gestor del teléfono
 * ofrezca guardarla en vez de autocompletar la anterior.
 */
@Composable
fun T4PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Contraseña",
    helper: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    isNewPassword: Boolean = false,
    leadingIcon: ImageVector? = Icons.Filled.Lock,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var visible by remember { mutableStateOf(false) }
    T4TextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier.semantics {
            contentType = if (isNewPassword) ContentType.NewPassword else ContentType.Password
        },
        helper = helper,
        error = error,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) {
                        Icons.Filled.VisibilityOff
                    } else {
                        Icons.Filled.Visibility
                    },
                    contentDescription = if (visible) {
                        "Ocultar contraseña"
                    } else {
                        "Mostrar contraseña"
                    }
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = keyboardActions,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F8FC)
@Composable
private fun FieldsPreview() {
    T4KASHTheme {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            T4TextField(
                value = "",
                onValueChange = {},
                label = "Título",
                helper = "Decí en pocas palabras qué necesitás.",
                maxLength = 120
            )
            T4TextField(
                value = "50",
                onValueChange = {},
                label = "Presupuesto",
                error = "El monto mínimo es C$ 100.00."
            )
            T4TextField(
                value = "Necesito un afiche para la feria universitaria.",
                onValueChange = {},
                label = "Descripción",
                singleLine = false,
                minLines = 3,
                maxLength = 700
            )
            T4PasswordField(value = "secreta", onValueChange = {})
        }
    }
}
