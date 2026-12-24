package com.t4kash.app.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.t4kash.app.ui.model.AuthResponse
import com.t4kash.app.ui.model.AuthenticatedUserDto
import com.t4kash.app.ui.model.CareerDto
import com.t4kash.app.ui.model.LoginRequest
import com.t4kash.app.ui.model.RegisterRequest
import com.t4kash.app.ui.model.ResetPasswordRequest
import com.t4kash.app.ui.model.UniversityDto
import com.t4kash.app.ui.model.VerifyEmailRequest
import com.t4kash.app.ui.model.VerifyLoginRequest
import com.t4kash.app.ui.repository.AuthRepository
import com.t4kash.app.ui.service.ApiResult
import com.t4kash.app.ui.session.AuthSession
import com.t4kash.app.ui.session.SessionUser
import com.t4kash.app.ui.session.UserSession
import kotlinx.coroutines.launch

/** Último código pedido, para saber cuándo se puede pedir otro para ese correo. */
data class SentCode(val email: String, val at: Long)

data class AuthUiState(
    val isLoading: Boolean = false,
    val isLoadingOptions: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    /** Por qué hay que volver a iniciar sesión. Se muestra en el inicio de sesión. */
    val sessionNotice: String? = null,
    val sentCode: SentCode? = null,
    val universities: List<UniversityDto> = emptyList(),
    val careers: List<CareerDto> = emptyList(),
    val careersUniversityId: Int? = null
)

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository(),
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {
    var uiState by mutableStateOf(AuthUiState())
        private set

    fun login(
        email: String,
        password: String,
        onVerificationRequired: (String) -> Unit
    ) {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null,
                sessionNotice = null
            )
            when (
                val result = repository.login(
                    LoginRequest(email.trim(), password)
                )
            ) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        isLoading = false,
                        sentCode = SentCode(result.data.correo, clock())
                    )
                    onVerificationRequired(result.data.correo)
                }

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun loadUniversities() {
        if (uiState.universities.isNotEmpty() || uiState.isLoadingOptions) return
        viewModelScope.launch {
            uiState = uiState.copy(isLoadingOptions = true, errorMessage = null)
            when (val result = repository.getUniversities()) {
                is ApiResult.Success -> uiState = uiState.copy(
                    isLoadingOptions = false,
                    universities = result.data
                )

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoadingOptions = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun loadCareers(universityId: Int) {
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoadingOptions = true,
                careers = emptyList(),
                careersUniversityId = universityId,
                errorMessage = null
            )
            when (val result = repository.getCareers(universityId)) {
                is ApiResult.Success -> {
                    if (uiState.careersUniversityId == universityId) {
                        uiState = uiState.copy(
                            isLoadingOptions = false,
                            careers = result.data
                        )
                    }
                }

                is ApiResult.Error -> {
                    if (uiState.careersUniversityId == universityId) {
                        uiState = uiState.copy(
                            isLoadingOptions = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun clearCareers() {
        uiState = uiState.copy(
            isLoadingOptions = false,
            careers = emptyList(),
            careersUniversityId = null
        )
    }

    fun register(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        universityId: Int?,
        careerId: Int?,
        studentCard: String?,
        onVerificationRequired: (String) -> Unit
    ) {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )
            val result = repository.register(
                RegisterRequest(
                    nombre = firstName.trim(),
                    apellido = lastName.trim(),
                    correo = email.trim(),
                    password = password,
                    idUniversidad = universityId,
                    idCarrera = careerId,
                    carnetUniversitario = studentCard?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
            when (result) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        isLoading = false,
                        sentCode = SentCode(result.data.correo, clock())
                    )
                    onVerificationRequired(result.data.correo)
                }

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun verifyEmail(
        email: String,
        code: String,
        onSuccess: () -> Unit
    ) {
        executeAuth(
            request = {
                repository.verifyEmail(
                    VerifyEmailRequest(
                        correo = email.trim(),
                        codigo = code.trim()
                    )
                )
            },
            onSuccess = onSuccess
        )
    }

    fun verifyLogin(
        email: String,
        code: String,
        onSuccess: () -> Unit
    ) {
        executeAuth(
            request = {
                repository.verifyLogin(
                    VerifyLoginRequest(
                        correo = email.trim(),
                        codigo = code.trim()
                    )
                )
            },
            onSuccess = onSuccess
        )
    }

    fun resendLoginVerification(email: String) {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )
            when (val result = repository.resendLoginVerification(email.trim())) {
                is ApiResult.Success -> uiState = uiState.copy(
                    isLoading = false,
                    infoMessage = "Te enviamos otro código.",
                    sentCode = SentCode(email.trim(), clock())
                )

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun requestPasswordReset(
        email: String,
        onCodeRequested: (String) -> Unit
    ) {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )
            when (val result = repository.forgotPassword(email.trim())) {
                is ApiResult.Success -> {
                    uiState = uiState.copy(
                        isLoading = false,
                        // No se confirma si la cuenta existe: diría quién usa la app.
                        infoMessage = "Si la cuenta existe, el código ya va en camino.",
                        sentCode = SentCode(email.trim(), clock())
                    )
                    onCodeRequested(email.trim())
                }

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
        onSuccess: () -> Unit
    ) {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )
            when (
                val result = repository.resetPassword(
                    ResetPasswordRequest(
                        correo = email.trim(),
                        codigo = code.trim(),
                        nuevaPassword = newPassword
                    )
                )
            ) {
                is ApiResult.Success -> {
                    UserSession.clear()
                    uiState = uiState.copy(
                        isLoading = false,
                        sessionNotice = "Cambiaste tu contraseña. Iniciá sesión con la nueva."
                    )
                    onSuccess()
                }

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun resendVerification(email: String) {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )
            when (val result = repository.resendVerification(email.trim())) {
                is ApiResult.Success -> uiState = uiState.copy(
                    isLoading = false,
                    infoMessage = "Te enviamos otro código.",
                    sentCode = SentCode(email.trim(), clock())
                )

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }

    /** Si el servidor rechaza la sesión guardada, la cierra el interceptor de red. */
    fun validateStoredSession() {
        if (UserSession.current == null) return
        viewModelScope.launch {
            val result = repository.getCurrentUser()
            if (result is ApiResult.Success) {
                UserSession.updateUser(result.data.toSessionUser())
            }
        }
    }

    /**
     * Cierra la sesión en el teléfono al instante y después avisa al servidor: esperar su
     * respuesta dejaría los datos a la vista mientras arranca o si no hay conexión.
     */
    fun logout() {
        val token = UserSession.accessToken ?: return
        UserSession.clear()
        uiState = AuthUiState()
        viewModelScope.launch { repository.logout(token) }
    }

    fun showSessionExpired() {
        uiState = AuthUiState(
            sessionNotice = "Tu sesión venció. Iniciá sesión de nuevo para continuar."
        )
    }

    fun showAccountDeleted() {
        uiState = AuthUiState(sessionNotice = "Eliminaste tu cuenta. Gracias por usar T4KASH.")
    }

    fun clearError() {
        if (uiState.errorMessage != null || uiState.infoMessage != null) {
            uiState = uiState.copy(errorMessage = null, infoMessage = null)
        }
    }

    private fun executeAuth(
        request: suspend () -> ApiResult<AuthResponse>,
        onSuccess: () -> Unit
    ) {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )
            when (val result = request()) {
                is ApiResult.Success -> {
                    UserSession.save(result.data.toSession())
                    uiState = uiState.copy(isLoading = false)
                    onSuccess()
                }

                is ApiResult.Error -> uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }
}

private fun AuthResponse.toSession(): AuthSession {
    return AuthSession(
        token = token,
        expiresAt = fechaExpiracion,
        user = usuario.toSessionUser()
    )
}

private fun AuthenticatedUserDto.toSessionUser(): SessionUser {
    return SessionUser(
        id = idUsuario,
        username = nombreUsuario,
        firstName = nombre,
        lastName = apellido,
        email = correo,
        universityName = nombreUniversidad,
        careerName = nombreCarrera,
        accountStatus = estadoUsuario,
        roles = roles.toSet()
    )
}
