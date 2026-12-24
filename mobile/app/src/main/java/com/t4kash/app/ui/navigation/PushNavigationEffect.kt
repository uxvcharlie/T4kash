package com.t4kash.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.t4kash.app.ui.push.PushInbox
import com.t4kash.app.ui.push.PushNavigation
import com.t4kash.app.ui.push.pushNavigation

/** Abre la pantalla de la notificación que se tocó. [onArrival] avisa que llegó un push
 * con la app abierta. */
@Composable
internal fun PushNavigationEffect(
    navController: NavHostController,
    hasSession: Boolean,
    onOpen: () -> Unit,
    onArrival: () -> Unit
) {
    val pendingRoute by PushInbox.pendingRoute.collectAsState()
    val arrivals by PushInbox.arrivals.collectAsState()
    val entry by navController.currentBackStackEntryAsState()

    LaunchedEffect(entry) {
        PushInbox.visibleRoute = entry
            ?.takeIf { it.destination.route == Routes.CONVERSATION }
            ?.arguments
            ?.getInt(Routes.CONVERSATION_ID_ARG)
            ?.let(Routes::conversation)
    }
    LaunchedEffect(pendingRoute, hasSession, entry) {
        val route = pendingRoute ?: return@LaunchedEffect
        when (pushNavigation(hasSession, entry?.destination?.route)) {
            PushNavigation.WAIT -> Unit
            PushNavigation.DROP -> PushInbox.clearPending()
            PushNavigation.OPEN -> {
                PushInbox.clearPending()
                navController.navigate(route) { launchSingleTop = true }
                onOpen()
            }
        }
    }
    LaunchedEffect(arrivals) {
        if (arrivals > 0 && hasSession) onArrival()
    }
}
