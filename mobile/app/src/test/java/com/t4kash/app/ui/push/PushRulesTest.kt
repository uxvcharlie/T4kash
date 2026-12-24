package com.t4kash.app.ui.push

import com.t4kash.app.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PushRulesTest {
    @Test
    fun push_opensTheScreenOfItsReference() {
        assertEquals("chat/7", pushRoute("CHAT", "7"))
        assertEquals("profile/jobs/9", pushRoute("PAGO", " 9 "))
        assertEquals("network/post/5", pushRoute("RED", "5"))
        assertEquals(Routes.NETWORK, pushRoute("RED", null))
    }

    @Test
    fun pushWithUnusableData_opensTheAppAndNothingElse() {
        assertNull(pushRoute(null, null))
        assertNull(pushRoute("CHAT", null))
        assertNull(pushRoute("CHAT", "siete"))
        assertNull(pushRoute("CHAT", "-1"))
        assertNull(pushRoute("PROMOCION", "3"))
    }

    @Test
    fun navigation_waitsForTheSplashAndNeedsASession() {
        assertEquals(PushNavigation.WAIT, pushNavigation(true, null))
        assertEquals(PushNavigation.WAIT, pushNavigation(true, Routes.SPLASH))
        assertEquals(PushNavigation.OPEN, pushNavigation(true, Routes.MARKETPLACE))
        assertEquals(PushNavigation.DROP, pushNavigation(false, Routes.LOGIN))
        assertEquals(PushNavigation.DROP, pushNavigation(false, Routes.SPLASH))
    }

    @Test
    fun permission_isAskedOnlyWhenAndroidWouldShowTheQuestion() {
        assertEquals(NotificationAccess.CAN_ASK, access())
        assertEquals(NotificationAccess.CAN_ASK, access(wasAsked = true, canAskAgain = true))
        assertEquals(NotificationAccess.BLOCKED, access(wasAsked = true))
        assertEquals(NotificationAccess.BLOCKED, access(sdk = 30))
        assertEquals(NotificationAccess.ENABLED, access(isEnabled = true))
        assertEquals(NotificationAccess.UNAVAILABLE, access(isAvailable = false, isEnabled = true))
    }

    private fun access(
        isAvailable: Boolean = true,
        isEnabled: Boolean = false,
        sdk: Int = 34,
        wasAsked: Boolean = false,
        canAskAgain: Boolean = false
    ) = notificationAccess(isAvailable, isEnabled, sdk, wasAsked, canAskAgain)
}
