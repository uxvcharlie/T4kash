package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4PrimaryContainer
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.SentCode
import kotlinx.coroutines.delay

/** Pantalla de acceso: una explicación corta y el formulario. */
@Composable
internal fun AccessLayout(
    title: String,
    heading: String,
    description: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = title, onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            Text(
                text = heading,
                style = MaterialTheme.typography.headlineSmall,
                color = T4Text,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge,
                color = T4TextMuted,
                modifier = Modifier.padding(bottom = T4Spacing.xs)
            )
            content()
        }
    }
}

@Composable
internal fun EmailField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    helper: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {}
) {
    T4TextField(
        value = value,
        onValueChange = onValueChange,
        label = "Correo",
        modifier = modifier.semantics {
            contentType = ContentType.Username + ContentType.EmailAddress
        },
        error = error,
        helper = helper,
        leadingIcon = Icons.Filled.Email,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Email,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() })
    )
}

/** Código de seis números que llega por correo. */
@Composable
internal fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {}
) {
    T4TextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit).take(CODE_LENGTH)) },
        label = "Código de $CODE_LENGTH números",
        modifier = Modifier.semantics { contentType = ContentType.SmsOtpCode },
        error = error,
        helper = "Si no lo ves, revisá el correo no deseado.",
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() })
    )
}

/** Pide otro código. Mientras el servidor no lo aceptaría, muestra cuánto falta. */
@Composable
internal fun ResendCodeButton(
    sentCode: SentCode?,
    email: String,
    enabled: Boolean,
    onResend: () -> Unit
) {
    val sentAt = sentCode?.takeIf { it.email.equals(email.trim(), ignoreCase = true) }?.at
    var now by remember(sentAt) { mutableLongStateOf(System.currentTimeMillis()) }
    val secondsLeft = resendSecondsLeft(sentAt, now)
    LaunchedEffect(sentAt) {
        while (resendSecondsLeft(sentAt, now) > 0) {
            delay(500)
            now = System.currentTimeMillis()
        }
    }
    T4SecondaryButton(
        text = if (secondsLeft > 0) {
            "Pedir otro código en $secondsLeft s"
        } else {
            "Pedir otro código"
        },
        onClick = onResend,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled && secondsLeft == 0
    )
}

/** Aviso que no es un error: "Te enviamos un código". */
@Composable
internal fun AccessNotice(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = T4PrimaryContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = T4PrimaryDark,
            modifier = Modifier
                .padding(T4Spacing.sm)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}
