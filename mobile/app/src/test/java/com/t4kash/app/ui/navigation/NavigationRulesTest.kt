package com.t4kash.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRulesTest {

    @Test
    fun notification_opensTheScreenOfItsReference() {
        assertEquals("opportunity/7", notificationRoute("TAREA", 7))
        assertEquals("opportunity/7", notificationRoute("POSTULACION", 7))
        assertEquals("profile/jobs/9", notificationRoute("TRABAJO", 9))
        assertEquals("profile/jobs/9", notificationRoute("PAGO", 9))
        assertEquals("chat/3", notificationRoute("CHAT", 3))
        assertEquals("network/post/5", notificationRoute("RED", 5))
    }

    @Test
    fun accountNotifications_doNotNeedReference() {
        assertEquals(Routes.IDENTITY_VERIFICATION, notificationRoute("VERIFICACION", null))
        assertEquals(Routes.PROFILE, notificationRoute("CUENTA", null))
        assertEquals(Routes.NETWORK, notificationRoute("RED", null))
        assertEquals(Routes.WALLET, notificationRoute("PAGO", null))
    }

    @Test
    fun notificationWithoutUsableData_doesNotNavigate() {
        assertNull(notificationRoute(null, 7))
        assertNull(notificationRoute("OTRO", 7))
        assertNull(notificationRoute("TRABAJO", null))
        assertNull(notificationRoute("CHAT", 0))
    }

    @Test
    fun notificationType_ignoresCase() {
        assertEquals("profile/jobs/9", notificationRoute(" trabajo ", 9))
    }

    @Test
    fun privateRoutes_requireSession() {
        listOf(
            Routes.MARKETPLACE,
            Routes.WALLET,
            Routes.PAYOUT_ACCOUNT,
            Routes.WITHDRAWALS,
            Routes.REQUEST_WITHDRAWAL,
            Routes.JOB_DETAILS,
            Routes.CONVERSATION,
            Routes.NETWORK_POST,
            Routes.PROFILE
        ).forEach { assertTrue(it, requiresSession(it)) }
    }

    @Test
    fun accessRoutes_doNotRequireSession() {
        listOf(
            null,
            Routes.SPLASH,
            Routes.LOGIN,
            Routes.LOGIN_VERIFICATION,
            Routes.REGISTER,
            Routes.VERIFY_EMAIL,
            Routes.FORGOT_PASSWORD,
            Routes.RESET_PASSWORD
        ).forEach { assertFalse(it.toString(), requiresSession(it)) }
    }
}
