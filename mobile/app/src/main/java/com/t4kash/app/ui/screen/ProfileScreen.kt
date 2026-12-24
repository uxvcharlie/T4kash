package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.components.T4BottomBar
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.PendingAttachment
import com.t4kash.app.ui.navigation.Routes
import com.t4kash.app.ui.session.SessionUser
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.IdentityVerificationViewModel
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel
import com.t4kash.app.ui.viewmodel.PublicProfileViewModel

@Composable
fun ProfileScreen(
    viewModel: MarketplaceViewModel,
    profileViewModel: PublicProfileViewModel,
    identityViewModel: IdentityVerificationViewModel,
    user: SessionUser,
    onNavigate: (String) -> Unit,
    onOpenPublications: (String) -> Unit,
    onOpenJobs: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenIdentityVerification: () -> Unit,
    onOpenAdmin: () -> Unit,
    onLogout: () -> Unit,
    unreadMessages: Long = 0
) {
    val state = viewModel.uiState
    val identityState = identityViewModel.uiState
    var editingUsername by remember { mutableStateOf(false) }
    val needsStudentVerification = user.universityName != null && !user.hasRole("ESTUDIANTE")
    val jobs = state.jobs.filter { it.isStudent(user.id) || it.isClient(user.id) }

    LaunchedEffect(Unit) {
        viewModel.refreshJobs()
        viewModel.loadMyTasks()
        identityViewModel.load(force = true)
    }
    if (editingUsername) {
        UsernameDialog(
            current = user.username,
            viewModel = profileViewModel,
            onClose = {
                profileViewModel.clearFeedback()
                editingUsername = false
            }
        )
    }

    Scaffold(
        containerColor = T4Background,
        topBar = { T4TopBar(title = "Perfil") },
        bottomBar = {
            T4BottomBar(
                currentRoute = Routes.PROFILE,
                onNavigate = onNavigate,
                unreadMessages = unreadMessages
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            item {
                ProfileHeader(
                    user = user,
                    // Sin respuesta del servidor no se afirma nada sobre la identidad.
                    identityCode = identityState.status?.estado,
                    onEditUsername = {
                        profileViewModel.clearFeedback()
                        editingUsername = true
                    }
                )
            }
            item {
                AccountCard {
                    AccountMenuItem(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = "Billetera",
                        detail = "Saldo, pagos y movimientos",
                        onClick = onOpenWallet
                    )
                    HorizontalDivider(color = T4Border)
                    AccountMenuItem(
                        icon = Icons.Filled.WorkHistory,
                        title = "Mis trabajos",
                        detail = jobsSummary(
                            total = jobs.size,
                            finished = jobs.count {
                                it.estadoTrabajo.equals("FINALIZADO", ignoreCase = true)
                            }
                        ),
                        onClick = onOpenJobs
                    )
                    HorizontalDivider(color = T4Border)
                    AccountMenuItem(
                        icon = Icons.Filled.Campaign,
                        title = "Mis publicaciones",
                        detail = publicationsSummary(
                            total = state.myTasks.size,
                            active = state.myTasks.count {
                                it.estadoTarea.equals("PUBLICADA", ignoreCase = true)
                            }
                        ),
                        onClick = { onOpenPublications("ALL") }
                    )
                }
            }
            if (needsStudentVerification) {
                item { StudentVerificationCard(viewModel) }
            }
            item {
                AccountCard(title = "Cuenta") {
                    AccountMenuItem(
                        icon = Icons.Filled.VerifiedUser,
                        title = "Verificación de identidad",
                        detail = when {
                            identityState.status != null ->
                                identityStatusLabel(identityState.status.estado).text

                            identityState.errorMessage != null ->
                                "No pudimos consultar el estado"

                            else -> "Consultando el estado…"
                        },
                        onClick = onOpenIdentityVerification
                    )
                    HorizontalDivider(color = T4Border)
                    AccountMenuItem(
                        icon = Icons.Filled.Settings,
                        title = "Ajustes",
                        detail = "Avisos, chat, bloqueos y eliminar cuenta",
                        onClick = onOpenSettings
                    )
                    if (user.hasRole("ADMIN")) {
                        HorizontalDivider(color = T4Border)
                        AccountMenuItem(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = "Administración",
                            detail = "Validaciones, reportes y reembolsos",
                            onClick = onOpenAdmin
                        )
                    }
                }
            }
            item {
                AccountCard(title = "Tus datos") {
                    Column(
                        modifier = Modifier.padding(T4Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
                    ) {
                        T4InfoRow("Correo", user.email, icon = Icons.Filled.Mail, stacked = true)
                        user.universityName?.let {
                            T4InfoRow(
                                "Universidad", it, icon = Icons.Filled.School, stacked = true
                            )
                        }
                        user.careerName?.let {
                            T4InfoRow("Carrera", it, icon = Icons.Filled.School, stacked = true)
                        }
                    }
                }
            }
            item {
                T4SecondaryButton(
                    text = "Cerrar sesión",
                    onClick = onLogout,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = Icons.AutoMirrored.Filled.Logout
                )
            }
        }
    }
}

private fun SessionUser.hasRole(role: String): Boolean =
    roles.any { it.equals(role, ignoreCase = true) }

internal fun jobsSummary(total: Int, finished: Int): String = when (total) {
    0 -> "Todavía no tenés trabajos"
    1 -> if (finished == 1) "1 trabajo, terminado" else "1 trabajo, sin terminar"
    else -> "$total trabajos, $finished " + if (finished == 1) "terminado" else "terminados"
}

internal fun publicationsSummary(total: Int, active: Int): String = when (total) {
    0 -> "Todavía no publicaste"
    1 -> if (active == 1) "1 publicación, activa" else "1 publicación, no está activa"
    else -> "$total publicaciones, $active " + if (active == 1) "activa" else "activas"
}

@Composable
private fun ProfileHeader(user: SessionUser, identityCode: String?, onEditUsername: () -> Unit) {
    AccountCard {
        Column(
            modifier = Modifier.padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                T4Avatar(name = user.fullName, size = 56.dp, initials = user.initials)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = T4Text
                    )
                    Text(
                        text = if (user.username.isBlank()) {
                            "Sin nombre de usuario"
                        } else {
                            "@${user.username}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = T4TextMuted
                    )
                }
            }
            identityCode?.let { T4StatusPill(identityStatusLabel(it)) }
            TextButton(
                onClick = onEditUsername,
                modifier = Modifier.heightIn(min = T4Size.touchTarget)
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null)
                Text(
                    text = "Cambiar nombre de usuario",
                    modifier = Modifier.padding(start = T4Spacing.xs)
                )
            }
        }
    }
}

@Composable
private fun UsernameDialog(
    current: String,
    viewModel: PublicProfileViewModel,
    onClose: () -> Unit
) {
    val state = viewModel.uiState
    var draft by remember { mutableStateOf(current) }
    var error by remember { mutableStateOf<String?>(null) }
    ActionDialog(
        title = "Cambiar nombre de usuario",
        confirmLabel = "Guardar",
        onConfirm = {
            error = usernameError(draft)
            if (error == null) viewModel.updateUsername(draft, onClose)
        },
        onDismiss = onClose,
        loading = state.isUpdating,
        loadingLabel = "Guardando…"
    ) {
        DialogText("Después de cambiarlo tenés que esperar 30 días para volver a hacerlo.")
        T4TextField(
            value = draft,
            onValueChange = {
                draft = it.trim().removePrefix("@").lowercase()
                error = null
                viewModel.clearFeedback()
            },
            label = "Nombre de usuario",
            helper = "Letras, números, puntos y guiones bajos.",
            error = error ?: state.errorMessage,
            maxLength = MAX_USERNAME_LENGTH,
            leadingIcon = Icons.Filled.AlternateEmail,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii
            )
        )
    }
}

@Composable
private fun StudentVerificationCard(viewModel: MarketplaceViewModel) {
    val state = viewModel.uiState
    var files by remember { mutableStateOf<List<PendingAttachment>>(emptyList()) }
    var pickerError by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)) {
        AttachmentPickerSection(
            attachments = files,
            onAttachmentsChange = {
                files = it.take(1)
                pickerError = null
            },
            onError = { pickerError = it },
            enabled = !state.isUploadingStudentProof,
            title = "Validar que sos estudiante"
        )
        Text(
            text = "Subí una foto de tu carnet o una constancia de tu universidad.",
            style = MaterialTheme.typography.bodyMedium,
            color = T4TextMuted
        )
        (pickerError ?: state.studentProofError)?.let { InlineError(it) }
        state.studentProofMessage?.let {
            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = T4Text)
        }
        T4PrimaryButton(
            text = "Enviar para revisión",
            onClick = { files.firstOrNull()?.let(viewModel::uploadStudentVerificationProof) },
            modifier = Modifier.fillMaxWidth(),
            enabled = files.isNotEmpty(),
            loading = state.isUploadingStudentProof,
            loadingText = "Enviando…"
        )
    }
}
