package com.t4kash.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.t4kash.app.ui.activityStamp
import com.t4kash.app.ui.components.AppPreferences
import com.t4kash.app.ui.components.ChatBackground
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4Avatar
import com.t4kash.app.ui.components.T4BottomBar
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.components.unreadBadgeDescription
import com.t4kash.app.ui.components.unreadBadgeText
import com.t4kash.app.ui.messageTime
import com.t4kash.app.ui.model.ConversationDto
import com.t4kash.app.ui.model.MessageDto
import com.t4kash.app.ui.navigation.Routes
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Border
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4DangerContainer
import com.t4kash.app.ui.theme.T4Primary
import com.t4kash.app.ui.theme.T4PrimaryContainer
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Surface
import com.t4kash.app.ui.theme.T4SurfaceVariant
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted
import com.t4kash.app.ui.viewmodel.CommunicationViewModel
import com.t4kash.app.ui.viewmodel.PendingMessage
import com.t4kash.app.ui.viewmodel.PeopleSafetyViewModel

@Composable
fun ChatScreen(
    viewModel: CommunicationViewModel,
    onNavigate: (String) -> Unit,
    onOpenConversation: (Int) -> Unit,
    onOpenNotifications: () -> Unit
) {
    val state = viewModel.uiState
    val reminder = rememberNotificationReminder()
    var query by rememberSaveable { mutableStateOf("") }
    val conversations = remember(state.conversations, query) {
        state.conversations.filter { it.matches(query) }
    }

    LaunchedEffect(Unit) { viewModel.refreshOverview() }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Mensajes",
                subtitle = unreadSummary(state.unreadMessages),
                actions = {
                    NotificationButton(
                        unreadCount = state.unreadNotifications,
                        onClick = onOpenNotifications
                    )
                }
            )
        },
        bottomBar = {
            T4BottomBar(
                currentRoute = Routes.CHAT,
                onNavigate = onNavigate,
                onReselect = { viewModel.refreshOverview(force = true) },
                unreadMessages = state.unreadMessages
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoadingOverview && state.conversations.isNotEmpty(),
            onRefresh = { viewModel.refreshOverview(force = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(T4Spacing.md),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
            ) {
                when {
                    state.conversations.isEmpty() && state.overviewError != null -> item {
                        ConnectionErrorState(
                            message = state.overviewError,
                            onRetry = { viewModel.refreshOverview(force = true) }
                        )
                    }

                    state.conversations.isEmpty() && state.isLoadingOverview -> item {
                        T4LoadingState(message = "Cargando conversaciones…")
                    }

                    state.conversations.isEmpty() -> item {
                        EmptyState(
                            title = "Todavía no tenés conversaciones",
                            message = "El chat se abre cuando se acepta una postulación.",
                            icon = Icons.Filled.ChatBubbleOutline
                        )
                    }

                    else -> {
                        state.overviewError?.let { error ->
                            item { InlineError(error) }
                        }
                        reminder?.let { item { NotificationReminder(it) } }
                        item {
                            T4TextField(
                                value = query,
                                onValueChange = { query = it },
                                label = "Buscar por persona o trabajo",
                                leadingIcon = Icons.Filled.Search
                            )
                        }
                        if (conversations.isEmpty()) {
                            item {
                                EmptyState(
                                    title = "Sin resultados",
                                    message = "Probá con el nombre de la persona o del trabajo.",
                                    icon = Icons.Filled.Search
                                )
                            }
                        }
                        items(items = conversations, key = { it.idConversacion }) { conversation ->
                            ConversationCard(
                                conversation = conversation,
                                onClick = { onOpenConversation(conversation.idConversacion) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ConversationDto.matches(query: String): Boolean {
    val text = query.trim()
    return text.isEmpty() ||
        listOf(nombreParticipante, nombreUsuarioParticipante.orEmpty(), tituloTarea)
            .any { it.contains(text, ignoreCase = true) }
}

@Composable
fun ConversationScreen(
    conversationId: Int,
    viewModel: CommunicationViewModel,
    safetyViewModel: PeopleSafetyViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onSafetyChanged: () -> Unit
) {
    val state = viewModel.uiState
    val snackbarHostState = remember { SnackbarHostState() }
    val conversation = state.conversations.firstOrNull { it.idConversacion == conversationId }
    val rows = remember(state.messages, state.outbox, conversationId) {
        conversationRows(
            messages = state.messages.filter { it.idConversacion == conversationId },
            pending = state.outbox.filter { it.conversationId == conversationId }
        ).asReversed()
    }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val chatTheme = remember { AppPreferences.getChatBackgroundTheme(context) }
    var draft by rememberSaveable(conversationId) { mutableStateOf("") }
    var stickToBottom by remember(conversationId) { mutableStateOf(true) }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(conversationId, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.watchConversation(conversationId)
        }
    }
    LaunchedEffect(conversation == null) {
        // Se puede entrar directo desde un aviso, sin haber pasado por la lista.
        if (conversation == null) viewModel.refreshOverview()
    }
    SnackbarMessage(
        safetyViewModel.uiState.infoMessage,
        snackbarHostState,
        safetyViewModel::clearInfo
    )
    // La lista va de abajo hacia arriba: el índice 0 es lo último y queda sobre el teclado.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.firstVisibleItemIndex }
            .collect { (scrolling, firstVisible) ->
                if (scrolling) stickToBottom = firstVisible == 0
            }
    }
    LaunchedEffect(rows.firstOrNull()?.key) {
        if (rows.isNotEmpty() && stickToBottom) listState.animateScrollToItem(0)
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = conversation?.nombreParticipante ?: "Conversación",
                subtitle = conversation?.tituloTarea,
                onBack = onBack,
                actions = {
                    if (conversation != null) {
                        PersonSafetyMenu(
                            target = SafetyTarget(
                                conversation.idParticipante,
                                conversation.nombreParticipante
                            ),
                            viewModel = safetyViewModel,
                            onChanged = onSafetyChanged,
                            onOpenProfile = conversation.nombreUsuarioParticipante
                                ?.let { username -> { onOpenProfile(username) } }
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (conversation?.isClosed == true) {
                ClosedConversationNotice()
            } else {
                MessageComposer(
                    value = draft,
                    onValueChange = { draft = it },
                    onSend = {
                        stickToBottom = true
                        viewModel.sendMessage(conversationId, draft)
                        draft = ""
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ChatBackground(theme = chatTheme, modifier = Modifier.fillMaxSize())
            when {
                rows.isNotEmpty() -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = true,
                    contentPadding = PaddingValues(T4Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
                ) {
                    items(items = rows, key = { it.key }) { row ->
                        when (row) {
                            is ConversationRow.Day -> DaySeparator(row.label)
                            is ConversationRow.Message -> MessageBubble(row.message)
                            is ConversationRow.Pending -> PendingBubble(
                                message = row.message,
                                onRetry = { viewModel.retryMessage(row.message.localId) },
                                onDiscard = { viewModel.discardMessage(row.message.localId) }
                            )
                        }
                    }
                }

                state.messageError != null -> ConnectionErrorState(
                    message = state.messageError,
                    onRetry = { viewModel.loadMessages(conversationId) },
                    modifier = Modifier.padding(T4Spacing.md)
                )

                state.isLoadingMessages || state.activeConversationId != conversationId ->
                    T4LoadingState(
                        modifier = Modifier.fillMaxSize(),
                        message = "Cargando mensajes…"
                    )

                else -> EmptyState(
                    title = "Empezá la conversación",
                    message = "Escribí el primer mensaje sobre este trabajo.",
                    modifier = Modifier.padding(T4Spacing.md),
                    icon = Icons.Filled.ChatBubbleOutline
                )
            }
        }
    }
}

private val ConversationDto.isClosed: Boolean
    get() = !estadoConversacion.equals("ABIERTA", ignoreCase = true)

@Composable
private fun DaySeparator(label: String) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(shape = CircleShape, color = T4SurfaceVariant) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = T4TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = T4Spacing.sm, vertical = T4Spacing.xxs)
                    .semantics { heading() }
            )
        }
    }
}

@Composable
private fun ConversationCard(conversation: ConversationDto, onClick: () -> Unit) {
    val unread = conversation.mensajesNoLeidos
    val hasUnread = unread > 0
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = T4Surface),
        border = BorderStroke(1.dp, if (hasUnread) T4Primary else T4Border),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(T4Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.sm)
        ) {
            T4Avatar(
                name = conversation.nombreParticipante,
                containerColor = if (hasUnread) T4Primary else T4PrimaryContainer,
                contentColor = if (hasUnread) Color.White else T4PrimaryDark
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
            ) {
                Text(
                    text = conversation.nombreParticipante,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium,
                    color = T4Text
                )
                Text(
                    text = conversation.tituloTarea,
                    style = MaterialTheme.typography.bodySmall,
                    color = T4TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = conversation.ultimoMensaje ?: "Todavía no hay mensajes",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hasUnread) T4Text else T4TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(T4Spacing.xs)
            ) {
                Text(
                    text = activityStamp(conversation.fechaUltimoMensaje),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasUnread) T4PrimaryDark else T4TextMuted
                )
                if (hasUnread) {
                    Badge(
                        containerColor = T4Primary,
                        contentColor = Color.White,
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = unreadBadgeDescription(unread)
                        }
                    ) {
                        Text(unreadBadgeText(unread))
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: MessageDto) {
    val own = message.propio
    BubbleRow(own = own, color = if (own) T4Primary else T4Surface, border = T4Border) {
        val contentColor = if (own) Color.White else T4Text
        Text(
            text = message.contenido,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor
        )
        BubbleFooter(
            text = messageTime(message.fechaEnvio),
            color = if (own) Color.White else T4TextMuted,
            icon = when {
                !own -> null
                message.leido -> Icons.Filled.DoneAll
                else -> Icons.Filled.Done
            },
            iconDescription = if (message.leido) "Leído" else "Enviado"
        )
    }
}

/** Mensaje propio que todavía no confirmó el servidor. Si falló, ofrece reintentar. */
@Composable
private fun PendingBubble(
    message: PendingMessage,
    onRetry: () -> Unit,
    onDiscard: () -> Unit
) {
    if (message.error == null) {
        BubbleRow(own = true, color = T4PrimaryContainer, border = T4PrimaryContainer) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = T4Text
            )
            BubbleFooter("Enviando…", T4PrimaryDark, Icons.Filled.Schedule)
        }
        return
    }
    BubbleRow(own = true, color = T4DangerContainer, border = T4Danger) {
        Text(
            text = message.content,
            style = MaterialTheme.typography.bodyLarge,
            color = T4Text
        )
        Column(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            BubbleFooter("No se envió", T4Danger, Icons.Filled.ErrorOutline)
            Text(
                text = message.error,
                style = MaterialTheme.typography.bodySmall,
                color = T4Text
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = T4Size.touchTarget)
            ) {
                Text("Reintentar", color = T4PrimaryDark)
            }
            TextButton(
                onClick = onDiscard,
                modifier = Modifier.heightIn(min = T4Size.touchTarget)
            ) {
                Text("Descartar", color = T4Danger)
            }
        }
    }
}

@Composable
private fun BubbleRow(
    own: Boolean,
    color: Color,
    border: Color,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val maxBubbleWidth = maxWidth * 0.82f
        Surface(
            modifier = Modifier
                .align(if (own) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = maxBubbleWidth)
                .semantics(mergeDescendants = true) {
                    if (own) stateDescription = "Tu mensaje"
                },
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (own) 16.dp else 4.dp,
                bottomEnd = if (own) 4.dp else 16.dp
            ),
            color = color,
            border = BorderStroke(1.dp, border).takeIf { border != color && color != T4Primary }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = T4Spacing.sm, vertical = T4Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun BubbleFooter(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    iconDescription: String? = null
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(T4Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = color)
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = iconDescription,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ClosedConversationNotice() {
    Surface(color = T4Surface) {
        Text(
            text = "Esta conversación se cerró y ya no admite mensajes.",
            style = MaterialTheme.typography.bodyMedium,
            color = T4TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(T4Spacing.md)
        )
    }
}

@Composable
private fun MessageComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    val remaining = MAX_MESSAGE_LENGTH - value.length
    Surface(color = T4Surface, shadowElevation = 10.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = T4Spacing.sm, vertical = T4Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { onValueChange(it.take(MAX_MESSAGE_LENGTH)) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Escribí un mensaje") },
                supportingText = if (remaining <= LENGTH_WARNING) {
                    { Text("Te quedan $remaining caracteres") }
                } else {
                    null
                },
                shape = MaterialTheme.shapes.extraLarge,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = T4Primary,
                    unfocusedContainerColor = T4SurfaceVariant,
                    focusedContainerColor = T4SurfaceVariant
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                ),
                maxLines = 4
            )
            IconButton(
                onClick = onSend,
                enabled = value.isNotBlank(),
                modifier = Modifier
                    .padding(vertical = T4Spacing.xxs)
                    .size(T4Size.touchTarget),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = T4Primary,
                    contentColor = Color.White,
                    disabledContainerColor = T4SurfaceVariant,
                    disabledContentColor = T4TextMuted
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Enviar mensaje",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationButton(unreadCount: Int, onClick: () -> Unit) {
    Box {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = if (unreadCount > 0) {
                    "Avisos, ${unreadNotificationsSummary(unreadCount)}"
                } else {
                    "Avisos"
                }
            )
        }
        // Fuera del botón, que es redondo y con letra grande recorta el número.
        if (unreadCount > 0) {
            Badge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = T4Spacing.xxs, end = T4Spacing.xxs)
                    .clearAndSetSemantics { }
            ) {
                Text(unreadBadgeText(unreadCount.toLong()))
            }
        }
    }
}

/** Falla al actualizar algo que ya se ve: no tapa el contenido. */
@Composable
internal fun InlineError(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = T4DangerContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = T4Danger,
            modifier = Modifier
                .padding(T4Spacing.sm)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

private const val MAX_MESSAGE_LENGTH = 2000
private const val LENGTH_WARNING = 100
