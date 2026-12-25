package com.t4kash.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.t4kash.app.ui.screen.ApplicationSentScreen
import com.t4kash.app.ui.screen.ApplicationManagementScreen
import com.t4kash.app.ui.screen.AdminScreen
import com.t4kash.app.ui.screen.AssignedJobsScreen
import com.t4kash.app.ui.screen.JobDetailScreen
import com.t4kash.app.ui.screen.BlockedPeopleScreen
import com.t4kash.app.ui.screen.ChatScreen
import com.t4kash.app.ui.screen.ConversationScreen
import com.t4kash.app.ui.screen.DeleteAccountScreen
import com.t4kash.app.ui.screen.LoginScreen
import com.t4kash.app.ui.screen.IdentityVerificationScreen
import com.t4kash.app.ui.screen.LoginVerificationScreen
import com.t4kash.app.ui.screen.MarketplaceScreen
import com.t4kash.app.ui.screen.MyPublicationsScreen
import com.t4kash.app.ui.screen.NetworkPostScreen
import com.t4kash.app.ui.screen.NetworkScreen
import com.t4kash.app.ui.screen.NotificationsScreen
import com.t4kash.app.ui.screen.OpportunityDetailScreen
import com.t4kash.app.ui.screen.OpportunityMapScreen
import com.t4kash.app.ui.screen.PostTaskScreen
import com.t4kash.app.ui.screen.ProfileScreen
import com.t4kash.app.ui.screen.PublicProfileScreen
import com.t4kash.app.ui.screen.PayoutAccountScreen
import com.t4kash.app.ui.screen.RegisterScreen
import com.t4kash.app.ui.screen.RequestWithdrawalScreen
import com.t4kash.app.ui.screen.ForgotPasswordScreen
import com.t4kash.app.ui.screen.ResetPasswordScreen
import com.t4kash.app.ui.screen.SettingsScreen
import com.t4kash.app.ui.screen.SplashScreen
import com.t4kash.app.ui.screen.WalletScreen
import com.t4kash.app.ui.screen.WithdrawalsScreen
import com.t4kash.app.ui.screen.VerifyEmailScreen
import com.t4kash.app.ui.viewmodel.MarketplaceViewModel
import com.t4kash.app.ui.viewmodel.IdentityVerificationViewModel
import com.t4kash.app.ui.viewmodel.AuthViewModel
import com.t4kash.app.ui.viewmodel.CommunicationViewModel
import com.t4kash.app.ui.viewmodel.NetworkViewModel
import com.t4kash.app.ui.viewmodel.PeopleSafetyViewModel
import com.t4kash.app.ui.viewmodel.PublicProfileViewModel
import com.t4kash.app.ui.viewmodel.WithdrawalsViewModel
import com.t4kash.app.ui.session.UserSession
import com.t4kash.app.ui.session.clearLocalData

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController()
) {
    val authViewModel: AuthViewModel = viewModel()
    val marketplaceViewModel: MarketplaceViewModel = viewModel()
    val communicationViewModel: CommunicationViewModel = viewModel()
    val networkViewModel: NetworkViewModel = viewModel()
    val publicProfileViewModel: PublicProfileViewModel = viewModel()
    val identityVerificationViewModel: IdentityVerificationViewModel = viewModel()
    val peopleSafetyViewModel: PeopleSafetyViewModel = viewModel()
    val withdrawalsViewModel: WithdrawalsViewModel = viewModel()
    val session by UserSession.session.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        authViewModel.validateStoredSession()
    }
    // Único lugar que reacciona al cambio de cuenta: borra los datos de la anterior y, si
    // no quedó ninguna, lleva a iniciar sesión sin importar cuántas peticiones fallaron.
    LaunchedEffect(session?.user?.id) {
        marketplaceViewModel.syncSession()
        communicationViewModel.syncSession()
        networkViewModel.syncSession()
        publicProfileViewModel.syncSession()
        identityVerificationViewModel.syncSession()
        peopleSafetyViewModel.syncSession()
        withdrawalsViewModel.syncSession()
        if (session != null) {
            marketplaceViewModel.refresh()
            communicationViewModel.refreshOverview()
        } else {
            if (UserSession.consumeExpiration()) {
                authViewModel.showSessionExpired()
            }
            if (requiresSession(navController.currentDestination?.route)) {
                navController.closePrivateScreens()
            }
        }
    }
    PushNavigationEffect(
        navController = navController,
        hasSession = session != null,
        onOpen = {
            communicationViewModel.refreshOverview(force = true)
            marketplaceViewModel.refresh(force = true)
        },
        onArrival = { communicationViewModel.refreshOverview(force = true) }
    )
    // Bloquear cambia lo que se ve en la red y en las oportunidades.
    val onSafetyChanged = {
        networkViewModel.refresh(showLoading = false)
        marketplaceViewModel.refresh(force = true)
    }
    val onBottomNavigate: (String) -> Unit = { route ->
        if (route == Routes.MARKETPLACE) {
            marketplaceViewModel.refresh(force = true)
        }
        if (route == Routes.CHAT) {
            communicationViewModel.refreshOverview()
        }
        if (route == Routes.NETWORK) {
            networkViewModel.refresh(showLoading = false)
        }
        navController.navigateBottom(route)
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onFinished = {
                    val destination = if (session == null) {
                        Routes.LOGIN
                    } else {
                        Routes.MARKETPLACE
                    }
                    navController.navigate(destination) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginVerification = { email ->
                    navController.navigate(Routes.loginVerification(email))
                },
                onRegister = { navController.navigate(Routes.REGISTER) },
                onVerifyEmail = {
                    navController.navigate(Routes.verifyEmail())
                },
                onForgotPassword = {
                    navController.navigate(Routes.FORGOT_PASSWORD)
                }
            )
        }
        composable(
            route = Routes.LOGIN_VERIFICATION,
            arguments = listOf(
                navArgument(Routes.LOGIN_VERIFICATION_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            LoginVerificationScreen(
                initialEmail = backStackEntry.arguments
                    ?.getString(Routes.LOGIN_VERIFICATION_ARG)
                    .orEmpty(),
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onVerified = {
                    navController.navigate(Routes.MARKETPLACE) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.FORGOT_PASSWORD) {
            ForgotPasswordScreen(
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onCodeRequested = { email ->
                    navController.navigate(Routes.resetPassword(email))
                }
            )
        }
        composable(
            route = Routes.RESET_PASSWORD,
            arguments = listOf(
                navArgument(Routes.RESET_PASSWORD_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            ResetPasswordScreen(
                initialEmail = backStackEntry.arguments
                    ?.getString(Routes.RESET_PASSWORD_ARG)
                    .orEmpty(),
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onSuccess = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.LOGIN) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onVerificationRequired = { email ->
                    navController.navigate(Routes.verifyEmail(email))
                }
            )
        }
        composable(
            route = Routes.VERIFY_EMAIL,
            arguments = listOf(
                navArgument(Routes.VERIFY_EMAIL_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            VerifyEmailScreen(
                initialEmail = backStackEntry.arguments
                    ?.getString(Routes.VERIFY_EMAIL_ARG)
                    .orEmpty(),
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onVerified = {
                    navController.navigate(Routes.MARKETPLACE) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.MARKETPLACE) {
            MarketplaceScreen(
                viewModel = marketplaceViewModel,
                currentRoute = Routes.MARKETPLACE,
                user = session?.user,
                onNavigate = onBottomNavigate,
                onTaskSelected = { task -> navController.navigate(Routes.taskDetails(task.idTarea)) },
                onOpenMap = { navController.navigate(Routes.OPPORTUNITY_MAP) },
                onOpenQuickTasks = { navController.navigate(Routes.QUICK_TASKS) },
                onOpenProfile = { navController.navigateBottom(Routes.PROFILE) },
                onOpenNotifications = {
                    navController.navigate(Routes.NOTIFICATIONS)
                },
                unreadNotifications =
                    communicationViewModel.uiState.unreadNotifications,
                unreadMessages = communicationViewModel.uiState.unreadMessages
            )
        }
        composable(Routes.OPPORTUNITY_MAP) {
            OpportunityMapScreen(
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onTaskSelected = { taskId ->
                    navController.navigate(Routes.taskDetails(taskId))
                }
            )
        }
        composable(
            route = Routes.OPPORTUNITY_MAP_TASK,
            arguments = listOf(
                navArgument(Routes.TASK_ID_ARG) { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getInt(Routes.TASK_ID_ARG)
            OpportunityMapScreen(
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onTaskSelected = { selectedTaskId ->
                    navController.navigate(Routes.taskDetails(selectedTaskId))
                },
                focusedTaskId = taskId
            )
        }
        composable(
            route = Routes.TASK_DETAILS,
            arguments = listOf(
                navArgument(Routes.TASK_ID_ARG) { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getInt(Routes.TASK_ID_ARG) ?: 0
            LaunchedEffect(Unit) { identityVerificationViewModel.loadUnlessVerified() }
            OpportunityDetailScreen(
                taskId = taskId,
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onApply = {
                    // Se consume antes de salir: si quedara, volver atrás la abriría otra vez.
                    marketplaceViewModel.clearApplicationFeedback()
                    navController.navigate(Routes.applicationSent(taskId))
                },
                onOpenMap = { navController.navigate(Routes.opportunityMap(taskId)) },
                onManageApplications = {
                    navController.navigate(Routes.taskApplications(taskId))
                },
                onOpenProfile = { username ->
                    navController.navigate(Routes.publicProfile(username))
                },
                onOpenJob = { jobId ->
                    navController.navigate(Routes.jobDetails(jobId)) { launchSingleTop = true }
                },
                onQuickClaimed = { jobId ->
                    marketplaceViewModel.clearQuickTaskFeedback()
                    navController.navigate(Routes.jobDetails(jobId)) {
                        popUpTo(Routes.TASK_DETAILS) { inclusive = true }
                    }
                },
                onVerifyIdentity = {
                    navController.navigate(Routes.IDENTITY_VERIFICATION)
                },
                isIdentityVerified = identityVerificationViewModel.uiState.status?.verificada
            )
        }
        composable(
            route = Routes.TASK_APPLICATIONS,
            arguments = listOf(
                navArgument(Routes.TASK_ID_ARG) { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getInt(Routes.TASK_ID_ARG) ?: 0
            ApplicationManagementScreen(
                taskId = taskId,
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onOpenProfile = { username ->
                    navController.navigate(Routes.publicProfile(username))
                },
                onOpenJob = { jobId ->
                    navController.navigate(Routes.jobDetails(jobId)) { launchSingleTop = true }
                }
            )
        }
        composable(Routes.NETWORK) {
            val currentUser = session?.user ?: return@composable
            NetworkScreen(
                viewModel = networkViewModel,
                user = currentUser,
                onNavigate = onBottomNavigate,
                onOpenProfile = { username ->
                    navController.navigate(Routes.publicProfile(username))
                },
                onOpenPost = { postId ->
                    navController.navigate(Routes.networkPost(postId))
                },
                unreadMessages = communicationViewModel.uiState.unreadMessages
            )
        }
        composable(
            route = Routes.NETWORK_POST,
            arguments = listOf(
                navArgument(Routes.POST_ID_ARG) { type = NavType.IntType }
            )
        ) { backStackEntry ->
            // Con su propio ViewModel, para no reemplazar la lista de la red.
            NetworkPostScreen(
                postId = backStackEntry.arguments?.getInt(Routes.POST_ID_ARG) ?: 0,
                viewModel = viewModel(),
                onBack = { navController.popBackStack() },
                onOpenProfile = { username ->
                    navController.navigate(Routes.publicProfile(username))
                },
                onOpenPost = { postId ->
                    navController.navigate(Routes.networkPost(postId))
                }
            )
        }
        composable(Routes.POST) {
            PostTaskScreen(
                viewModel = marketplaceViewModel,
                onNavigate = onBottomNavigate,
                onTaskPublished = { taskId ->
                    navController.navigate(Routes.taskDetails(taskId)) {
                        popUpTo(Routes.POST) { inclusive = true }
                    }
                },
                unreadMessages = communicationViewModel.uiState.unreadMessages
            )
        }
        composable(Routes.CHAT) {
            ChatScreen(
                viewModel = communicationViewModel,
                onNavigate = onBottomNavigate,
                onOpenConversation = { conversationId ->
                    navController.navigate(
                        Routes.conversation(conversationId)
                    )
                },
                onOpenNotifications = {
                    navController.navigate(Routes.NOTIFICATIONS)
                }
            )
        }
        composable(
            route = Routes.CONVERSATION,
            arguments = listOf(
                navArgument(Routes.CONVERSATION_ID_ARG) {
                    type = NavType.IntType
                }
            )
        ) { backStackEntry ->
            val conversationId = backStackEntry.arguments
                ?.getInt(Routes.CONVERSATION_ID_ARG)
                ?: 0
            ConversationScreen(
                conversationId = conversationId,
                viewModel = communicationViewModel,
                safetyViewModel = peopleSafetyViewModel,
                onBack = { navController.popBackStack() },
                onOpenProfile = { username ->
                    navController.navigate(Routes.publicProfile(username))
                },
                onSafetyChanged = onSafetyChanged
            )
        }
        composable(Routes.NOTIFICATIONS) {
            NotificationsScreen(
                viewModel = communicationViewModel,
                onBack = { navController.popBackStack() },
                onOpenNotification = { notification ->
                    notificationRoute(notification.tipo, notification.idReferencia)
                        ?.let { route ->
                            navController.navigate(route) { launchSingleTop = true }
                        }
                }
            )
        }
        composable(
            route = Routes.TASK_EDIT,
            arguments = listOf(
                navArgument(Routes.TASK_ID_ARG) { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getInt(Routes.TASK_ID_ARG) ?: 0
            PostTaskScreen(
                viewModel = marketplaceViewModel,
                onNavigate = onBottomNavigate,
                editTaskId = taskId,
                onBack = { navController.popBackStack() },
                onTaskPublished = { navController.popBackStack() }
            )
        }
        composable(Routes.PROFILE) {
            val currentUser = session?.user ?: return@composable
            ProfileScreen(
                viewModel = marketplaceViewModel,
                profileViewModel = publicProfileViewModel,
                identityViewModel = identityVerificationViewModel,
                user = currentUser,
                onNavigate = onBottomNavigate,
                onOpenPublications = { filter ->
                    navController.navigate(Routes.myPublications(filter))
                },
                onOpenJobs = { navController.navigate(Routes.ASSIGNED_JOBS) },
                onOpenWallet = { navController.navigate(Routes.WALLET) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenIdentityVerification = {
                    navController.navigate(Routes.IDENTITY_VERIFICATION)
                },
                onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                onLogout = authViewModel::logout,
                unreadMessages = communicationViewModel.uiState.unreadMessages
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenBlockedPeople = { navController.navigate(Routes.BLOCKED_PEOPLE) },
                onDeleteAccount = { navController.navigate(Routes.DELETE_ACCOUNT) }
            )
        }
        composable(Routes.BLOCKED_PEOPLE) {
            BlockedPeopleScreen(
                viewModel = peopleSafetyViewModel,
                onBack = { navController.popBackStack() },
                onUnblocked = onSafetyChanged
            )
        }
        composable(Routes.DELETE_ACCOUNT) {
            DeleteAccountScreen(
                viewModel = viewModel(),
                onBack = { navController.popBackStack() },
                onOpenWallet = {
                    navController.navigate(Routes.WALLET) { launchSingleTop = true }
                },
                onDeleted = {
                    // Al terminar la sesión, el efecto de arriba lleva al inicio de sesión.
                    clearLocalData(context.applicationContext)
                    authViewModel.showAccountDeleted()
                }
            )
        }
        composable(Routes.IDENTITY_VERIFICATION) {
            IdentityVerificationScreen(
                viewModel = identityVerificationViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.QUICK_TASKS) {
            LaunchedEffect(Unit) { identityVerificationViewModel.loadUnlessVerified() }
            OpportunityMapScreen(
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onTaskSelected = { taskId ->
                    navController.navigate(Routes.taskDetails(taskId))
                },
                quickMode = true,
                onQuickClaimed = { jobId ->
                    marketplaceViewModel.clearQuickTaskFeedback()
                    navController.navigate(Routes.jobDetails(jobId)) {
                        popUpTo(Routes.QUICK_TASKS) { inclusive = true }
                    }
                },
                onOpenJob = { jobId -> navController.navigate(Routes.jobDetails(jobId)) },
                onVerifyIdentity = {
                    navController.navigate(Routes.IDENTITY_VERIFICATION)
                },
                isIdentityVerified = identityVerificationViewModel.uiState.status?.verificada
            )
        }
        composable(
            route = Routes.PUBLIC_PROFILE,
            arguments = listOf(
                navArgument(Routes.USERNAME_ARG) { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val username = backStackEntry.arguments
                ?.getString(Routes.USERNAME_ARG)
                .orEmpty()
            PublicProfileScreen(
                username = username,
                viewModel = publicProfileViewModel,
                safetyViewModel = peopleSafetyViewModel,
                currentUserId = session?.user?.id,
                onBack = { navController.popBackStack() },
                onSafetyChanged = onSafetyChanged
            )
        }
        composable(Routes.ADMIN) {
            val currentUser = session?.user
            if (currentUser?.roles?.contains("ADMIN") != true) {
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
                return@composable
            }
            AdminScreen(
                viewModel = marketplaceViewModel,
                refundsViewModel = viewModel(),
                withdrawalsViewModel = viewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.MY_PUBLICATIONS,
            arguments = listOf(
                navArgument(Routes.PUBLICATION_FILTER_ARG) { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val filter = backStackEntry.arguments
                ?.getString(Routes.PUBLICATION_FILTER_ARG)
                ?: "ALL"
            MyPublicationsScreen(
                initialFilter = filter,
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onTaskSelected = { taskId ->
                    navController.navigate(Routes.taskDetails(taskId))
                },
                onEditTask = { taskId ->
                    navController.navigate(Routes.editTask(taskId))
                },
                onReviewApplications = { taskId ->
                    navController.navigate(Routes.taskApplications(taskId))
                },
                onPublish = { navController.navigateBottom(Routes.POST) }
            )
        }
        composable(Routes.WALLET) {
            LifecycleResumeEffect(Unit) {
                marketplaceViewModel.refreshCheckoutPaymentOnReturn()
                onPauseOrDispose { }
            }
            LaunchedEffect(Unit) { identityVerificationViewModel.loadUnlessVerified() }
            WalletScreen(
                viewModel = marketplaceViewModel,
                withdrawalsViewModel = withdrawalsViewModel,
                identityViewModel = identityVerificationViewModel,
                onBack = { navController.popBackStack() },
                onOpenJob = { jobId ->
                    navController.navigate(Routes.jobDetails(jobId)) { launchSingleTop = true }
                },
                onWithdraw = { navController.openOnce(Routes.REQUEST_WITHDRAWAL) },
                onOpenPayoutAccount = { navController.openOnce(Routes.PAYOUT_ACCOUNT) },
                onOpenWithdrawals = { navController.openOnce(Routes.WITHDRAWALS) },
                onVerifyIdentity = { navController.openOnce(Routes.IDENTITY_VERIFICATION) }
            )
        }
        composable(Routes.REQUEST_WITHDRAWAL) {
            LaunchedEffect(Unit) { identityVerificationViewModel.loadUnlessVerified() }
            RequestWithdrawalScreen(
                walletViewModel = marketplaceViewModel,
                withdrawalsViewModel = withdrawalsViewModel,
                identityViewModel = identityVerificationViewModel,
                onBack = { navController.popBackStack() },
                // Con la ruta: si la persona ya salió, no cierra la pantalla en la que está.
                onRequested = {
                    navController.popBackStack(Routes.REQUEST_WITHDRAWAL, inclusive = true)
                },
                onOpenAccount = { navController.openOnce(Routes.PAYOUT_ACCOUNT) },
                onOpenWithdrawals = { navController.openOnce(Routes.WITHDRAWALS) },
                onVerifyIdentity = { navController.openOnce(Routes.IDENTITY_VERIFICATION) }
            )
        }
        composable(Routes.PAYOUT_ACCOUNT) {
            val currentUser = session?.user ?: return@composable
            PayoutAccountScreen(
                viewModel = withdrawalsViewModel,
                holderName = currentUser.fullName,
                onBack = { navController.popBackStack() },
                onSaved = {
                    navController.popBackStack(Routes.PAYOUT_ACCOUNT, inclusive = true)
                },
                onOpenWithdrawals = { navController.openOnce(Routes.WITHDRAWALS) }
            )
        }
        composable(Routes.WITHDRAWALS) {
            WithdrawalsScreen(
                viewModel = withdrawalsViewModel,
                onBack = { navController.popBackStack() },
                onWalletChanged = { marketplaceViewModel.loadWallet(force = true) }
            )
        }
        composable(Routes.ASSIGNED_JOBS) {
            AssignedJobsScreen(
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onJobSelected = { jobId ->
                    navController.navigate(Routes.jobDetails(jobId))
                }
            )
        }
        composable(
            route = Routes.JOB_DETAILS,
            arguments = listOf(
                navArgument(Routes.JOB_ID_ARG) { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val jobId = backStackEntry.arguments?.getInt(Routes.JOB_ID_ARG) ?: 0
            LifecycleResumeEffect(jobId) {
                marketplaceViewModel.refreshPaymentOnReturn(jobId)
                onPauseOrDispose { }
            }
            JobDetailScreen(
                jobId = jobId,
                viewModel = marketplaceViewModel,
                onBack = { navController.popBackStack() },
                onOpenProfile = { username ->
                    navController.navigate(Routes.publicProfile(username))
                }
            )
        }
        composable(
            route = Routes.APPLICATION_SENT,
            arguments = listOf(
                navArgument(Routes.TASK_ID_ARG) { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getInt(Routes.TASK_ID_ARG) ?: 0
            val state = marketplaceViewModel.uiState
            ApplicationSentScreen(
                application = state.myApplications
                    .filter { it.idTarea == taskId }
                    .maxByOrNull { it.numeroIntento },
                task = state.taskById(taskId),
                onViewOpportunity = { navController.popBackStack() },
                onExplore = {
                    navController.navigate(Routes.MARKETPLACE) {
                        popUpTo(Routes.MARKETPLACE) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}

/**
 * Deja solo el inicio de sesión. También olvida las pilas guardadas de las pestañas: si no,
 * la cuenta siguiente vuelve a las pantallas que dejó abiertas la anterior.
 */
private fun NavHostController.closePrivateScreens() {
    BOTTOM_ROUTES.forEach { clearBackStack(it) }
    navigate(Routes.LOGIN) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

// La aprobación llega por fuera de la app: hasta tenerla, se pregunta en cada entrada.
private fun IdentityVerificationViewModel.loadUnlessVerified() =
    load(force = uiState.status?.verificada != true)

/** Un doble toque no abre la pantalla dos veces. */
private fun NavHostController.openOnce(route: String) {
    navigate(route) { launchSingleTop = true }
}

private fun NavHostController.navigateBottom(route: String) {
    navigate(route) {
        popUpTo(Routes.MARKETPLACE) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
