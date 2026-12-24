package com.t4kash.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.components.T4BottomBar
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.model.NetworkFeedScope
import com.t4kash.app.ui.model.NetworkPostDto
import com.t4kash.app.ui.navigation.Routes
import com.t4kash.app.ui.session.SessionUser
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.NetworkViewModel

@Composable
fun NetworkScreen(
    viewModel: NetworkViewModel,
    user: SessionUser,
    onNavigate: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (Int) -> Unit,
    unreadMessages: Long = 0
) {
    val state = viewModel.uiState
    val snackbarHostState = remember { SnackbarHostState() }
    var composing by remember { mutableStateOf(false) }
    val postActions = rememberPostActions(viewModel, onOpenProfile, onOpenPost)

    LaunchedEffect(Unit) {
        if (state.posts.isEmpty()) viewModel.refresh()
    }
    if (composing) {
        NetworkComposerSheet(
            post = null,
            isSubmitting = state.isSubmitting,
            error = state.errorMessage,
            onDismiss = { composing = false },
            onSubmit = { content, type, visibility, comments ->
                viewModel.submitPost(null, content, type, visibility, comments) {
                    composing = false
                }
            }
        )
    }
    NetworkCommentsSheet(viewModel, onOpenProfile)
    NetworkFeedback(viewModel, snackbarHostState, enabled = !composing)

    Scaffold(
        containerColor = T4Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            T4TopBar(
                title = "Red",
                subtitle = if (state.showingSaved) {
                    "Publicaciones guardadas"
                } else {
                    "Comunidad estudiantil"
                },
                actions = {
                    IconButton(onClick = viewModel::showSavedPosts) {
                        Icon(
                            imageVector = if (state.showingSaved) {
                                Icons.Filled.Bookmark
                            } else {
                                Icons.Filled.BookmarkBorder
                            },
                            contentDescription = if (state.showingSaved) {
                                "Volver a todas las publicaciones"
                            } else {
                                "Ver guardadas"
                            }
                        )
                    }
                }
            )
        },
        bottomBar = {
            T4BottomBar(
                currentRoute = Routes.NETWORK,
                onNavigate = onNavigate,
                onReselect = { viewModel.refresh(showLoading = false) },
                unreadMessages = unreadMessages
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(showLoading = false) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(T4Spacing.md),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                if (!state.showingSaved) {
                    item { NewPostPrompt(user = user, onClick = { composing = true }) }
                    item { ScopeSelector(state.selectedScope, viewModel::selectScope) }
                }
                when {
                    state.isLoading -> item {
                        T4LoadingState(message = "Cargando publicaciones…")
                    }

                    state.posts.isEmpty() && state.errorMessage != null -> item {
                        ConnectionErrorState(
                            message = state.errorMessage,
                            onRetry = { viewModel.refresh() }
                        )
                    }

                    state.posts.isEmpty() -> item {
                        EmptyFeed(saved = state.showingSaved, scope = state.selectedScope)
                    }

                    else -> items(state.posts, key = { it.idPublicacion }) { post ->
                        NetworkPostCard(
                            post = post,
                            originalPost = state.posts.firstOrNull {
                                it.idPublicacion == post.idPublicacionOrigen
                            },
                            isBusy = post.idPublicacion in state.busyPostIds,
                            actions = postActions
                        )
                    }
                }
            }
        }
    }
}

/**
 * Acciones de una publicación, con los diálogos de editar y borrar incluidos: son los
 * mismos en la lista y en la pantalla de una sola publicación.
 */
@Composable
internal fun rememberPostActions(
    viewModel: NetworkViewModel,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (Int) -> Unit,
    onDeleted: () -> Unit = {}
): NetworkPostActions {
    val state = viewModel.uiState
    var editing by remember { mutableStateOf<NetworkPostDto?>(null) }
    var deleting by remember { mutableStateOf<NetworkPostDto?>(null) }

    editing?.let { post ->
        NetworkComposerSheet(
            post = post,
            isSubmitting = state.isSubmitting,
            error = state.errorMessage,
            onDismiss = { editing = null },
            onSubmit = { content, type, visibility, comments ->
                viewModel.submitPost(post.idPublicacion, content, type, visibility, comments) {
                    editing = null
                }
            }
        )
    }
    deleting?.let { post ->
        ActionDialog(
            title = "¿Eliminar tu publicación?",
            confirmLabel = "Eliminar",
            onConfirm = {
                deleting = null
                viewModel.deletePost(post.idPublicacion, onDeleted)
            },
            onDismiss = { deleting = null }
        ) {
            DialogText("Deja de verse en la red, con sus comentarios. No se puede deshacer.")
        }
    }
    return remember(viewModel, onOpenProfile, onOpenPost) {
        NetworkPostActions(
            onOpenProfile = onOpenProfile,
            onOpenPost = onOpenPost,
            onReact = viewModel::react,
            onComments = viewModel::openComments,
            onShare = viewModel::sharePost,
            onSave = viewModel::toggleSaved,
            onEdit = {
                viewModel.clearFeedback()
                editing = it
            },
            onDelete = { deleting = it }
        )
    }
}

/** Resultado de las acciones. Con una hoja abierta el error ya se muestra adentro. */
@Composable
internal fun NetworkFeedback(
    viewModel: NetworkViewModel,
    hostState: SnackbarHostState,
    enabled: Boolean = true
) {
    val state = viewModel.uiState
    val error = state.errorMessage.takeIf {
        enabled && !state.isSubmitting && state.posts.isNotEmpty()
    }
    SnackbarMessage(state.infoMessage ?: error, hostState, viewModel::clearFeedback)
}

@Composable
private fun NewPostPrompt(user: SessionUser, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = T4Surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, T4Border)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = T4Size.touchTarget)
                .padding(T4Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            T4Avatar(name = user.fullName, size = 40.dp)
            Text(
                text = "Compartí una idea, una pregunta o un avance",
                modifier = Modifier.weight(1f),
                color = T4TextMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            Icon(Icons.Filled.Add, contentDescription = null, tint = T4Primary)
        }
    }
}

@Composable
private fun ScopeSelector(selected: NetworkFeedScope, onSelect: (NetworkFeedScope) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
        items(NetworkFeedScope.entries) { scope ->
            T4FilterChip(
                label = scope.label,
                selected = scope == selected,
                onClick = { onSelect(scope) }
            )
        }
    }
}

@Composable
private fun EmptyFeed(saved: Boolean, scope: NetworkFeedScope) {
    if (saved) {
        EmptyState(
            title = "No guardaste ninguna publicación",
            message = "Tocá el marcador de una publicación para tenerla acá.",
            icon = Icons.Filled.BookmarkBorder
        )
        return
    }
    EmptyState(
        title = "Todavía no hay publicaciones",
        message = when (scope) {
            NetworkFeedScope.CONNECTIONS ->
                "Acá vas a ver lo que publiquen las personas de tu red."

            NetworkFeedScope.UNIVERSITY -> "Nadie de tu universidad publicó todavía."
            NetworkFeedScope.FOR_YOU -> "Compartí la primera."
        },
        icon = Icons.Filled.Group
    )
}
