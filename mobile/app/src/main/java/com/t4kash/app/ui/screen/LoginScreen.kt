package com.t4kash.app.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.t4kash.app.R
import com.t4kash.app.ui.components.T4LightPatternHeader
import com.t4kash.app.ui.components.T4PasswordField
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginVerification: (String) -> Unit,
    onRegister: () -> Unit,
    onVerifyEmail: () -> Unit,
    onForgotPassword: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    // La contraseña no se guarda en el estado de la pantalla: quedaría escrita en disco.
    var password by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf(LoginErrors()) }
    val focusManager = LocalFocusManager.current
    val autofillManager = LocalAutofillManager.current
    val uiState = viewModel.uiState

    fun submit() {
        errors = loginErrors(email, password)
        if (errors.isValid) {
            focusManager.clearFocus()
            viewModel.login(email, password) { verificationEmail ->
                autofillManager?.commit()
                onLoginVerification(verificationEmail)
            }
        }
    }

    Scaffold(containerColor = T4Background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            T4LightPatternHeader(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(80.dp)
                        .align(Alignment.Center),
                    shape = MaterialTheme.shapes.large,
                    color = Color.White,
                    shadowElevation = 8.dp
                ) {
                    Image(
                        painter = painterResource(R.drawable.t4kash_logo),
                        contentDescription = "T4KASH",
                        contentScale = ContentScale.Crop
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(T4Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                Text(
                    text = "Iniciá sesión",
                    style = MaterialTheme.typography.headlineMedium,
                    color = T4Text,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Te vamos a mandar un código a tu correo para confirmar que sos vos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = T4TextMuted
                )
                uiState.sessionNotice?.let { AccessNotice(it) }
                EmailField(
                    value = email,
                    onValueChange = {
                        email = it
                        errors = errors.copy(email = null)
                        viewModel.clearError()
                    },
                    error = errors.email
                )
                T4PasswordField(
                    value = password,
                    onValueChange = {
                        password = it
                        errors = errors.copy(password = null)
                        viewModel.clearError()
                    },
                    error = errors.password,
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )
                uiState.errorMessage?.let { InlineError(it) }
                T4PrimaryButton(
                    text = "Continuar",
                    onClick = ::submit,
                    modifier = Modifier.fillMaxWidth(),
                    loading = uiState.isLoading,
                    loadingText = "Entrando…"
                )
                AccessLink("Olvidé mi contraseña") {
                    viewModel.clearError()
                    onForgotPassword()
                }
                AccessLink("Crear una cuenta") {
                    viewModel.clearError()
                    onRegister()
                }
                AccessLink("Ya tengo un código para activar mi cuenta") {
                    viewModel.clearError()
                    onVerifyEmail()
                }
            }
        }
    }
}

@Composable
private fun AccessLink(text: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = T4Size.touchTarget)
    ) {
        Text(text)
    }
}
