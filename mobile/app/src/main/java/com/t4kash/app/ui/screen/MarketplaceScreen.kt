package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.viewmodel.compose.viewModel
import com.t4kash.app.ui.components.SearchableSelectionDialog
import com.t4kash.app.ui.components.SelectionOption
import com.t4kash.app.ui.components.T4BottomBar
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.navigation.Routes
import com.t4kash.app.ui.session.SessionUser
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen(
    viewModel: MarketplaceViewModel = viewModel(),
    user: SessionUser? = null,
    currentRoute: String = Routes.MARKETPLACE,
    onNavigate: (String) -> Unit = {},
    onTaskSelected: (TaskDto) -> Unit = {},
    onOpenMap: () -> Unit = {},
    onOpenQuickTasks: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    unreadNotifications: Int = 0,
    unreadMessages: Long = 0
) {
    val state = viewModel.uiState
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableIntStateOf(0) }
    var showCategories by rememberSaveable { mutableStateOf(false) }

    val openTasks = remember(state.tasks) { openOpportunities(state.tasks) }
    val visibleTasks = remember(openTasks, query, categoryId) {
        filterOpportunities(openTasks, query, categoryId)
    }
    val categoryNames = remember(state.categories) {
        state.categories.associate { it.idCategoria to it.nombreCategoria }
    }
    val retry = { viewModel.refresh(force = true) }

    if (showCategories) {
        SearchableSelectionDialog(
            title = "Filtrar por categoría",
            options = state.categories.map { SelectionOption(it.idCategoria, it.nombreCategoria) },
            selectedId = categoryId.takeIf { it != 0 },
            onDismiss = { showCategories = false },
            onSelected = { categoryId = it }
        )
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            HomeTopBar(
                user = user,
                unreadNotifications = unreadNotifications,
                onOpenNotifications = onOpenNotifications,
                onOpenProfile = onOpenProfile
            )
        },
        bottomBar = {
            T4BottomBar(
                currentRoute = currentRoute,
                onNavigate = onNavigate,
                onReselect = { if (it == Routes.MARKETPLACE) retry() },
                unreadMessages = unreadMessages
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.tasks.isNotEmpty(),
            onRefresh = retry,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(T4Spacing.md),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                item(key = "buscar") {
                    T4TextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "Buscar oportunidades",
                        leadingIcon = Icons.Filled.Search,
                        trailingIcon = if (query.isEmpty()) {
                            null
                        } else {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Borrar la búsqueda"
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
                    )
                }
                if (state.categories.isNotEmpty()) {
                    item(key = "categorias") {
                        CategoryFilters(
                            categories = state.categories,
                            selectedId = categoryId,
                            onSelected = { categoryId = it },
                            onShowAll = { showCategories = true }
                        )
                    }
                }
                item(key = "rapidas") { QuickTasksCard(onClick = onOpenQuickTasks) }
                item(key = "titulo") {
                    FeedHeader(count = visibleTasks.size, onOpenMap = onOpenMap)
                }
                if (state.errorMessage != null && openTasks.isNotEmpty()) {
                    item(key = "desactualizado") {
                        StaleFeedNotice(message = state.errorMessage, onRetry = retry)
                    }
                }
                val status = feedStatus(
                    openCount = openTasks.size,
                    visibleCount = visibleTasks.size,
                    isLoading = state.isLoading,
                    isWakingServer = state.isWakingServer,
                    hasError = state.errorMessage != null,
                    errorKind = state.errorKind
                )
                if (status == FeedStatus.CONTENT) {
                    items(visibleTasks, key = { it.idTarea }) { task ->
                        OpportunityCard(
                            task = task,
                            category = categoryNames[task.idCategoria],
                            onClick = { onTaskSelected(task) }
                        )
                    }
                } else {
                    item(key = "estado") {
                        FeedState(
                            status = status,
                            errorMessage = state.errorMessage,
                            onRetry = retry,
                            onClearFilters = {
                                query = ""
                                categoryId = 0
                            },
                            onPublish = { onNavigate(Routes.POST) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
