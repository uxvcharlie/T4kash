package com.t4kash.app.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.T4BottomBar
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.PendingAttachment
import com.t4kash.app.ui.navigation.Routes
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PostTaskScreen(
    currentRoute: String = Routes.POST,
    viewModel: MarketplaceViewModel,
    onNavigate: (String) -> Unit,
    onTaskPublished: (Int) -> Unit,
    editTaskId: Int? = null,
    onBack: (() -> Unit)? = null,
    unreadMessages: Long = 0
) {
    val state = viewModel.uiState
    val isEditing = editTaskId != null
    val editingTask = state.taskById(editTaskId)
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val targets = remember { PostTaskTargets() }

    var form by rememberSaveable(stateSaver = FormSaver) { mutableStateOf(PostTaskForm()) }
    var original by rememberSaveable(stateSaver = FormSaver) { mutableStateOf(PostTaskForm()) }
    var attachments by rememberSaveable(stateSaver = AttachmentsSaver) {
        mutableStateOf(emptyList())
    }
    var isReady by rememberSaveable { mutableStateOf(!isEditing) }
    var hasEntered by rememberSaveable { mutableStateOf(false) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var attachmentError by remember { mutableStateOf<String?>(null) }

    val savedTask = if (isEditing) state.updatedTask else state.publishedTask
    val isBusy = state.isPublishing || state.isUpdatingTask || state.isUploadingAttachments
    val canEdit = !isBusy && savedTask == null
    val hasChanges = form != original || attachments.isNotEmpty()

    fun finish(taskId: Int) {
        viewModel.clearAttachmentFeedback()
        viewModel.clearPublishFeedback()
        onTaskPublished(taskId)
    }

    fun leave() {
        when {
            isBusy -> Unit
            // Ya está publicada: volver no puede ofrecer publicarla otra vez.
            savedTask != null -> finish(savedTask.idTarea)
            hasChanges -> showDiscard = true
            else -> onBack?.invoke() ?: onNavigate(Routes.MARKETPLACE)
        }
    }

    fun submit() {
        val now = System.currentTimeMillis()
        val firstError = form.errors(now).keys.firstOrNull()
        if (firstError != null) {
            showErrors = true
            scope.launch { targets.show(firstError) }
            return
        }
        val request = form.toRequest(now) ?: return
        focusManager.clearFocus()
        if (editTaskId == null) {
            viewModel.publishTask(request)
        } else {
            viewModel.updateTask(editTaskId, request)
        }
    }

    LaunchedEffect(Unit) {
        // Solo al entrar. Al girar, el aviso de «ya se publicó» todavía hace falta.
        if (!hasEntered) {
            hasEntered = true
            viewModel.clearAttachmentFeedback()
            viewModel.clearPublishFeedback()
        }
        if (editTaskId != null && editingTask == null) viewModel.loadTask(editTaskId)
        viewModel.refresh()
    }
    LaunchedEffect(editingTask?.idTarea) {
        if (editingTask != null && !isReady) {
            original = editingTask.toForm()
            form = original
            isReady = true
        }
    }
    LaunchedEffect(
        savedTask?.idTarea,
        state.isUploadingAttachments,
        state.attachmentsUploadedTaskId,
        state.attachmentsError
    ) {
        val taskId = savedTask?.idTarea ?: return@LaunchedEffect
        when {
            attachments.isEmpty() || state.attachmentsUploadedTaskId == taskId -> finish(taskId)
            !state.isUploadingAttachments && state.attachmentsError == null ->
                viewModel.uploadTaskAttachments(taskId, attachments)
        }
    }

    BackHandler(enabled = hasChanges || isBusy || savedTask != null, onBack = ::leave)

    if (showDiscard) {
        ActionDialog(
            title = if (isEditing) "¿Descartar los cambios?" else "¿Descartar el borrador?",
            confirmLabel = "Descartar",
            onConfirm = {
                showDiscard = false
                attachments.forEach { File(it.localPath).delete() }
                attachments = emptyList()
                form = original
                showErrors = false
                onBack?.invoke() ?: onNavigate(Routes.MARKETPLACE)
            },
            onDismiss = { showDiscard = false }
        ) {
            DialogText("Se pierde lo que escribiste en esta pantalla.")
        }
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = if (isEditing) "Editar publicación" else "Publicar",
                onBack = if (onBack == null) null else ::leave
            )
        },
        bottomBar = {
            if (!isEditing) {
                T4BottomBar(
                    currentRoute = currentRoute,
                    onNavigate = onNavigate,
                    unreadMessages = unreadMessages
                )
            }
        }
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        if (!isReady) {
            EditLoadState(
                error = state.taskError,
                onRetry = { editTaskId?.let(viewModel::loadTask) },
                modifier = modifier
            )
            return@Scaffold
        }
        val errors = if (showErrors) form.errors(System.currentTimeMillis()) else emptyMap()
        // Sin lista perezosa: hay que poder llevar el foco a un campo que no está a la vista.
        Column(
            modifier = modifier
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            TaskTypeSection(form, canEdit) { form = it }
            TaskDescriptionSection(
                form = form,
                errors = errors,
                targets = targets,
                categories = state.categories,
                isLoadingCategories = state.isLoading,
                enabled = canEdit,
                onRetryCategories = { viewModel.refresh(force = true) },
                onChange = { form = it }
            )
            TaskPlaceSection(form, errors, targets, canEdit) { form = it }
            TaskBudgetSection(form, errors, targets, canEdit) { form = it }
            TaskDatesSection(form, errors, targets, canEdit) { form = it }
            AttachmentPickerSection(
                attachments = attachments,
                onAttachmentsChange = {
                    attachments = it
                    attachmentError = null
                },
                onError = { attachmentError = it },
                enabled = canEdit
            )
            attachmentError?.let { ActionError(it) }

            val uploadError = state.attachmentsError
            if (savedTask != null && uploadError != null) {
                UploadErrorSection(
                    error = uploadError,
                    isEditing = isEditing,
                    onRetry = {
                        viewModel.clearAttachmentFeedback()
                        viewModel.uploadTaskAttachments(savedTask.idTarea, attachments)
                    },
                    onContinue = { finish(savedTask.idTarea) }
                )
            } else {
                (state.publishError ?: state.taskMutationError)?.let { ActionError(it) }
                if (errors.isNotEmpty()) ActionError("Revisá los campos marcados en rojo.")
                T4PrimaryButton(
                    text = when {
                        isEditing -> "Guardar cambios"
                        form.isQuick -> "Publicar tarea rápida"
                        else -> "Publicar oportunidad"
                    },
                    onClick = ::submit,
                    modifier = Modifier.fillMaxWidth(),
                    loading = !canEdit,
                    loadingText = when {
                        state.isPublishing -> "Publicando…"
                        state.isUpdatingTask -> "Guardando…"
                        else -> "Subiendo archivos…"
                    }
                )
            }
        }
    }
}

@Composable
private fun EditLoadState(error: String?, onRetry: () -> Unit, modifier: Modifier) {
    if (error == null) {
        T4LoadingState(modifier = modifier, message = "Cargando la publicación…")
    } else {
        Box(
            modifier = modifier.padding(T4Spacing.md),
            contentAlignment = Alignment.Center
        ) {
            ConnectionErrorState(message = error, onRetry = onRetry)
        }
    }
}

@Composable
private fun UploadErrorSection(
    error: String,
    isEditing: Boolean,
    onRetry: () -> Unit,
    onContinue: () -> Unit
) {
    SectionCard(title = if (isEditing) "Los cambios ya se guardaron" else "Ya está publicada") {
        SupportingText("Pero no pudimos subir los archivos.")
        ActionError(error)
        T4PrimaryButton(
            text = "Reintentar",
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth()
        )
        T4SecondaryButton(
            text = "Seguir sin archivos",
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private val FormSaver = listSaver<PostTaskForm, String>(
    save = { it.toSavedList() },
    restore = ::restoreForm
)

private val AttachmentsSaver = listSaver<List<PendingAttachment>, String>(
    save = { list ->
        list.flatMap { listOf(it.name, it.mimeType, it.localPath, it.sizeBytes.toString()) }
    },
    restore = { saved ->
        saved.chunked(4)
            .map { (name, type, path, size) -> PendingAttachment(name, type, path, size.toLong()) }
            // Android pudo borrar la copia temporal mientras la app estaba cerrada.
            .filter { File(it.localPath).exists() }
    }
)
