package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.viewmodel.NetworkViewModel

/** Una sola publicación, como la abre un aviso. [viewModel] es propio de esta pantalla. */
@Composable
fun NetworkPostScreen(
    postId: Int,
    viewModel: NetworkViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (Int) -> Unit
) {
    val state = viewModel.uiState
    // Compartir agrega la publicación nueva a la lista: acá solo interesa la pedida.
    val post = state.posts.firstOrNull { it.idPublicacion == postId }
    val snackbarHostState = remember { SnackbarHostState() }
    val postActions = rememberPostActions(viewModel, onOpenProfile, onOpenPost, onDeleted = onBack)

    LaunchedEffect(postId) {
        if (post == null) viewModel.loadPost(postId)
    }
    NetworkCommentsSheet(viewModel, onOpenProfile)
    NetworkFeedback(viewModel, snackbarHostState)

    Scaffold(
        containerColor = T4Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { T4TopBar(title = "Publicación", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(T4Spacing.md)
        ) {
            when {
                post != null -> NetworkPostCard(
                    post = post,
                    originalPost = null,
                    isBusy = post.idPublicacion in state.busyPostIds,
                    actions = postActions
                )

                state.errorMessage != null -> ConnectionErrorState(
                    message = state.errorMessage,
                    onRetry = { viewModel.loadPost(postId) }
                )

                else -> T4LoadingState(message = "Abriendo la publicación…")
            }
        }
    }
}
