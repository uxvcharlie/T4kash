package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.t4kash.app.ui.components.T4PasswordField
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.viewmodel.AuthViewModel

@Composable
fun ForgotPasswordScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onCodeRequested: (String) -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val uiState = viewModel.uiState

    fun submit() {
        error = emailError(email)
        if (error == null) viewModel.requestPasswordReset(email, onCodeRequested)
    }

    AccessLayout(
        title = "Recuperar cuenta",
        heading = "¿Olvidaste tu contraseña?",
        description = "Escribí el correo de tu cuenta y te enviamos un código para cambiarla.",
        onBack = onBack
    ) {
        EmailField(
            value = email,
            onValueChange = {
                email = it
                error = null
                viewModel.clearError()
            },
            error = error,
            imeAction = ImeAction.Done,
            onDone = ::submit
        )
        uiState.errorMessage?.let { InlineError(it) }
        T4PrimaryButton(
            text = "Enviar código",
            onClick = ::submit,
            modifier = Modifier.fillMaxWidth(),
            loading = uiState.isLoading,
            loadingText = "Enviando…"
        )
    }
}

@Composable
fun ResetPasswordScreen(
    initialEmail: String,
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var codeIssue by remember { mutableStateOf<String?>(null) }
    var passwordIssue by remember { mutableStateOf<String?>(null) }
    var confirmationIssue by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val autofillManager = LocalAutofillManager.current
    val uiState = viewModel.uiState

    fun submit() {
        codeIssue = codeError(code)
        passwordIssue = newPasswordError(password)
        confirmationIssue = confirmationError(password, confirmation)
        if (codeIssue == null && passwordIssue == null && confirmationIssue == null) {
            focusManager.clearFocus()
            viewModel.resetPassword(initialEmail, code, password) {
                autofillManager?.commit()
                onSuccess()
            }
        }
    }

    AccessLayout(
        title = "Nueva contraseña",
        heading = "Elegí una contraseña nueva",
        description = "Escribí el código que te enviamos a $initialEmail y tu contraseña nueva.",
        onBack = onBack
    ) {
        CodeField(
            value = code,
            onValueChange = {
                code = it
                codeIssue = null
                viewModel.clearError()
            },
            error = codeIssue,
            imeAction = ImeAction.Next
        )
        T4PasswordField(
            value = password,
            onValueChange = {
                password = it
                passwordIssue = null
                viewModel.clearError()
            },
            label = "Contraseña nueva",
            helper = "Al menos 8 caracteres.",
            error = passwordIssue,
            isNewPassword = true,
            imeAction = ImeAction.Next
        )
        T4PasswordField(
            value = confirmation,
            onValueChange = {
                confirmation = it
                confirmationIssue = null
                viewModel.clearError()
            },
            label = "Repetir contraseña",
            error = confirmationIssue,
            isNewPassword = true,
            keyboardActions = KeyboardActions(onDone = { submit() })
        )
        uiState.errorMessage?.let { InlineError(it) }
        uiState.infoMessage?.let { AccessNotice(it) }
        T4PrimaryButton(
            text = "Cambiar contraseña",
            onClick = ::submit,
            modifier = Modifier.fillMaxWidth(),
            loading = uiState.isLoading,
            loadingText = "Guardando…"
        )
        ResendCodeButton(
            sentCode = uiState.sentCode,
            email = initialEmail,
            enabled = !uiState.isLoading,
            onResend = { viewModel.requestPasswordReset(initialEmail) {} }
        )
    }
}
