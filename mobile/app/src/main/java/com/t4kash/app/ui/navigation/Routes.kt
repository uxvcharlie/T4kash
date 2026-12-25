package com.t4kash.app.ui.navigation

import android.net.Uri

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val VERIFY_EMAIL_ARG = "email"
    const val VERIFY_EMAIL = "verify-email?email={$VERIFY_EMAIL_ARG}"
    const val LOGIN_VERIFICATION_ARG = "email"
    const val LOGIN_VERIFICATION =
        "login-verification?email={$LOGIN_VERIFICATION_ARG}"
    const val FORGOT_PASSWORD = "forgot-password"
    const val RESET_PASSWORD_ARG = "email"
    const val RESET_PASSWORD = "reset-password?email={$RESET_PASSWORD_ARG}"
    const val MARKETPLACE = "marketplace"
    const val OPPORTUNITY_MAP = "opportunity-map"
    const val QUICK_TASKS = "quick-tasks"
    const val NETWORK = "network"
    const val POST = "post"
    const val POST_ID_ARG = "postId"
    const val NETWORK_POST = "network/post/{$POST_ID_ARG}"
    const val CHAT = "chat"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val SETTINGS = "profile/settings"
    const val BLOCKED_PEOPLE = "profile/settings/blocked"
    const val DELETE_ACCOUNT = "profile/settings/delete-account"
    const val IDENTITY_VERIFICATION = "profile/identity-verification"
    const val WALLET = "wallet"
    const val PAYOUT_ACCOUNT = "wallet/payout-account"
    const val WITHDRAWALS = "wallet/withdrawals"
    const val REQUEST_WITHDRAWAL = "wallet/withdrawals/new"
    const val ASSIGNED_JOBS = "profile/jobs"
    const val ADMIN = "profile/admin"
    const val USERNAME_ARG = "username"
    const val PUBLIC_PROFILE = "profile/public/{$USERNAME_ARG}"

    const val TASK_ID_ARG = "taskId"
    const val JOB_ID_ARG = "jobId"
    const val PUBLICATION_FILTER_ARG = "filter"
    const val TASK_DETAILS = "opportunity/{$TASK_ID_ARG}"
    const val TASK_EDIT = "opportunity/{$TASK_ID_ARG}/edit"
    const val OPPORTUNITY_MAP_TASK = "opportunity-map/{$TASK_ID_ARG}"
    const val TASK_APPLICATIONS = "opportunity/{$TASK_ID_ARG}/applications"
    const val APPLICATION_SENT = "opportunity/{$TASK_ID_ARG}/application-sent"
    const val MY_PUBLICATIONS = "profile/publications/{$PUBLICATION_FILTER_ARG}"
    const val JOB_DETAILS = "profile/jobs/{$JOB_ID_ARG}"
    const val CONVERSATION_ID_ARG = "conversationId"
    const val CONVERSATION = "chat/{$CONVERSATION_ID_ARG}"

    fun taskDetails(taskId: Int): String = "opportunity/$taskId"
    fun editTask(taskId: Int): String = "opportunity/$taskId/edit"
    fun opportunityMap(taskId: Int): String = "opportunity-map/$taskId"
    fun taskApplications(taskId: Int): String = "opportunity/$taskId/applications"
    fun applicationSent(taskId: Int): String = "opportunity/$taskId/application-sent"
    fun myPublications(filter: String = "ALL"): String = "profile/publications/$filter"
    fun jobDetails(jobId: Int): String = "profile/jobs/$jobId"
    fun conversation(conversationId: Int): String =
        "chat/$conversationId"
    fun networkPost(postId: Int): String = "network/post/$postId"
    fun publicProfile(username: String): String =
        "profile/public/${Uri.encode(username)}"
    fun verifyEmail(email: String = ""): String {
        return "verify-email?email=${Uri.encode(email)}"
    }

    fun loginVerification(email: String): String {
        return "login-verification?email=${Uri.encode(email)}"
    }

    fun resetPassword(email: String): String {
        return "reset-password?email=${Uri.encode(email)}"
    }
}

/** Pantallas que se pueden ver sin haber iniciado sesión. */
private val PUBLIC_ROUTES = setOf(
    Routes.SPLASH,
    Routes.LOGIN,
    Routes.LOGIN_VERIFICATION,
    Routes.REGISTER,
    Routes.VERIFY_EMAIL,
    Routes.FORGOT_PASSWORD,
    Routes.RESET_PASSWORD
)

/** Pestañas de la barra inferior: Navigation guarda la pila de cada una al cambiar. */
internal val BOTTOM_ROUTES = listOf(
    Routes.MARKETPLACE,
    Routes.NETWORK,
    Routes.POST,
    Routes.CHAT,
    Routes.PROFILE
)

/** [route] es la ruta declarada en el grafo; `null` si todavía no hay ninguna. */
internal fun requiresSession(route: String?): Boolean =
    route != null && route !in PUBLIC_ROUTES
