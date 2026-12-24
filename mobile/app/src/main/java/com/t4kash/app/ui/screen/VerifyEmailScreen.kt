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
fun VerifyEmailScreen(
    initialEmail: String,
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onVerified: () -> Unit
) {
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var code by rememberSaveable { mutableStateOf("") }
    var emailIssue by remember { mutableStateOf<String?>(null) }
    var codeIssue by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val uiState = viewModel.uiState

    fun submit() {
        emailIssue = emailError(email)
        codeIssue = codeError(code)
        if (emailIssue == null && codeIssue == null) {
            focusManager.clearFocus()
            viewModel.verifyEmail(email, code, onVerified)
        }
    }

    AccessLayout(
        title = "Activar cuenta",
        heading = "Confirmá tu correo",
        description = "Escribí el código que te enviamos. Con eso tu cuenta queda activa.",
        onBack = onBack
    ) {
        EmailField(
            value = email,
            onValueChange = {
                email = it
                emailIssue = null
                viewModel.clearError()
            },
            error = emailIssue
        )
        CodeField(
            value = code,
            onValueChange = {
                code = it
                codeIssue = null
                viewModel.clearError()
            },
            error = codeIssue,
            onDone = ::submit
        )
        uiState.errorMessage?.let { InlineError(it) }
        uiState.infoMessage?.let { AccessNotice(it) }
        T4PrimaryButton(
            text = "Activar cuenta",
            onClick = ::submit,
            modifier = Modifier.fillMaxWidth(),
            loading = uiState.isLoading,
            loadingText = "Comprobando…"
        )
        ResendCodeButton(
            sentCode = uiState.sentCode,
            email = email,
            enabled = !uiState.isLoading,
            onResend = {
                emailIssue = emailError(email)
                if (emailIssue == null) viewModel.resendVerification(email)
            }
        )
    }
}
