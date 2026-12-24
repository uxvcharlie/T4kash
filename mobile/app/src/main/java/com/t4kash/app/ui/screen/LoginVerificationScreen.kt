package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.viewmodel.AuthViewModel

@Composable
fun LoginVerificationScreen(
    initialEmail: String,
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onVerified: () -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val uiState = viewModel.uiState

    fun submit() {
        error = codeError(code)
        if (error == null) {
            focusManager.clearFocus()
            viewModel.verifyLogin(initialEmail, code, onVerified)
        }
    }

    AccessLayout(
        title = "Confirmar acceso",
        heading = "Revisá tu correo",
        description = "Escribí el código que te enviamos a $initialEmail.",
        onBack = onBack
    ) {
        CodeField(
            value = code,
            onValueChange = {
                code = it
                error = null
                viewModel.clearError()
            },
            error = error,
            onDone = ::submit
        )
        uiState.errorMessage?.let { InlineError(it) }
        uiState.infoMessage?.let { AccessNotice(it) }
        T4PrimaryButton(
            text = "Entrar",
            onClick = ::submit,
            modifier = Modifier.fillMaxWidth(),
            loading = uiState.isLoading,
            loadingText = "Comprobando…"
        )
        ResendCodeButton(
            sentCode = uiState.sentCode,
            email = initialEmail,
            enabled = !uiState.isLoading,
            onResend = { viewModel.resendLoginVerification(initialEmail) }
        )
    }
}
