package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.t4kash.app.ui.components.SearchableSelectionDialog
import com.t4kash.app.ui.components.SelectionOption
import com.t4kash.app.ui.components.T4PasswordField
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.detectUniversityFromEmail
import com.t4kash.app.ui.extractEmailDomain
import com.t4kash.app.ui.model.CareerDto
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onVerificationRequired: (String) -> Unit
) {
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var careerId by rememberSaveable { mutableStateOf<Int?>(null) }
    var studentCard by rememberSaveable { mutableStateOf("") }
    var errors by remember { mutableStateOf(RegisterErrors()) }
    val fields = remember { RegisterFields() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val autofillManager = LocalAutofillManager.current
    val uiState = viewModel.uiState
    val university = detectUniversityFromEmail(email, uiState.universities)
    // Girar el teléfono vuelve a dibujar la pantalla: solo se pierde la carrera si cambió
    // la universidad.
    var careerUniversityId by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { viewModel.loadUniversities() }
    LaunchedEffect(university?.idUniversidad) {
        if (careerUniversityId != university?.idUniversidad) {
            careerUniversityId = university?.idUniversidad
            careerId = null
            studentCard = ""
        }
        if (university == null) {
            viewModel.clearCareers()
        } else {
            viewModel.loadCareers(university.idUniversidad)
        }
    }

    fun submit() {
        errors = registerErrors(
            firstName = firstName,
            lastName = lastName,
            email = email,
            needsCareer = university != null && careerId == null,
            password = password,
            confirmation = confirmation
        )
        val firstInvalid = fields.firstInvalid(errors)
        if (firstInvalid != null) {
            // El formulario es largo: el error puede haber quedado fuera de la vista.
            scope.launch { firstInvalid.bringIntoView() }
            return
        }
        focusManager.clearFocus()
        viewModel.register(
            firstName = firstName,
            lastName = lastName,
            email = email,
            password = password,
            universityId = university?.idUniversidad,
            careerId = careerId.takeIf { university != null },
            studentCard = studentCard.takeIf { university != null },
            onVerificationRequired = { verificationEmail ->
                autofillManager?.commit()
                onVerificationRequired(verificationEmail)
            }
        )
    }

    AccessLayout(
        title = "Crear cuenta",
        heading = "Creá tu cuenta",
        description = "Con cualquier correo podés publicar. Para postularte a trabajos usá el " +
            "de tu universidad.",
        onBack = onBack
    ) {
        NameField(
            value = firstName,
            onValueChange = {
                firstName = it
                errors = errors.copy(firstName = null)
                viewModel.clearError()
            },
            label = "Nombre",
            error = errors.firstName,
            type = ContentType.PersonFirstName,
            modifier = Modifier.bringIntoViewRequester(fields.firstName)
        )
        NameField(
            value = lastName,
            onValueChange = {
                lastName = it
                errors = errors.copy(lastName = null)
                viewModel.clearError()
            },
            label = "Apellido",
            error = errors.lastName,
            type = ContentType.PersonLastName,
            modifier = Modifier.bringIntoViewRequester(fields.lastName)
        )
        EmailField(
            value = email,
            onValueChange = {
                email = it
                errors = errors.copy(email = null, career = null)
                viewModel.clearError()
            },
            error = errors.email,
            helper = when {
                university != null -> university.nombreUniversidad
                extractEmailDomain(email) == null || uiState.universities.isEmpty() -> null
                else -> "No es un correo universitario: vas a poder publicar, no postularte."
            },
            modifier = Modifier.bringIntoViewRequester(fields.email)
        )
        if (university != null) {
            CareerSelector(
                careers = uiState.careers,
                selectedId = careerId,
                isLoading = uiState.isLoadingOptions,
                error = errors.career,
                onSelected = {
                    careerId = it
                    errors = errors.copy(career = null)
                    viewModel.clearError()
                },
                onReload = { viewModel.loadCareers(university.idUniversidad) },
                modifier = Modifier.bringIntoViewRequester(fields.career)
            )
            T4TextField(
                value = studentCard,
                onValueChange = {
                    studentCard = it.take(MAX_STUDENT_CARD_LENGTH)
                    viewModel.clearError()
                },
                label = "Carnet universitario (opcional)",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                )
            )
        }
        T4PasswordField(
            value = password,
            onValueChange = {
                password = it
                errors = errors.copy(password = null)
                viewModel.clearError()
            },
            helper = "Al menos 8 caracteres.",
            error = errors.password,
            isNewPassword = true,
            imeAction = ImeAction.Next,
            modifier = Modifier.bringIntoViewRequester(fields.password)
        )
        T4PasswordField(
            value = confirmation,
            onValueChange = {
                confirmation = it
                errors = errors.copy(confirmation = null)
                viewModel.clearError()
            },
            label = "Repetir contraseña",
            error = errors.confirmation,
            isNewPassword = true,
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.bringIntoViewRequester(fields.confirmation)
        )
        uiState.errorMessage?.let { InlineError(it) }
        T4PrimaryButton(
            text = "Crear cuenta",
            onClick = ::submit,
            modifier = Modifier.fillMaxWidth(),
            loading = uiState.isLoading,
            loadingText = "Creando cuenta…"
        )
    }
}

/** Para llevar la vista al primer campo con error, en el orden en que se leen. */
private class RegisterFields {
    val firstName = BringIntoViewRequester()
    val lastName = BringIntoViewRequester()
    val email = BringIntoViewRequester()
    val career = BringIntoViewRequester()
    val password = BringIntoViewRequester()
    val confirmation = BringIntoViewRequester()

    fun firstInvalid(errors: RegisterErrors): BringIntoViewRequester? = listOf(
        errors.firstName to firstName,
        errors.lastName to lastName,
        errors.email to email,
        errors.career to career,
        errors.password to password,
        errors.confirmation to confirmation
    ).firstOrNull { (error, _) -> error != null }?.second
}

@Composable
private fun NameField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    type: ContentType,
    modifier: Modifier = Modifier
) {
    T4TextField(
        value = value,
        onValueChange = { onValueChange(it.take(MAX_NAME_LENGTH)) },
        label = label,
        modifier = modifier.semantics { contentType = type },
        error = error,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next
        )
    )
}

@Composable
private fun CareerSelector(
    careers: List<CareerDto>,
    selectedId: Int?,
    isLoading: Boolean,
    error: String?,
    onSelected: (Int) -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier
) {
    var choosing by remember { mutableStateOf(false) }
    val selected = careers.firstOrNull { it.idCarrera == selectedId }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Carrera",
            style = MaterialTheme.typography.bodyMedium,
            color = T4TextMuted
        )
        T4SecondaryButton(
            text = when {
                selected != null -> selected.nombreCarrera
                careers.isEmpty() && !isLoading -> "Volver a cargar las carreras"
                else -> "Elegir carrera"
            },
            onClick = { if (careers.isEmpty()) onReload() else choosing = true },
            modifier = Modifier.fillMaxWidth(),
            loading = isLoading,
            loadingText = "Cargando carreras…",
            leadingIcon = Icons.Filled.School
        )
        error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(start = T4Spacing.md, top = T4Spacing.xxs)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
    if (choosing) {
        SearchableSelectionDialog(
            title = "Elegí tu carrera",
            options = careers.map { SelectionOption(it.idCarrera, it.nombreCarrera) },
            selectedId = selectedId,
            onDismiss = { choosing = false },
            onSelected = onSelected
        )
    }
}
