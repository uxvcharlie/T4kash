package com.t4kash.app.ui.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStateTest {
    private val state = SessionState()

    @Test
    fun severalUnauthorizedResponses_expireTheSessionOnlyOnce() {
        state.start(session(userId = 1, token = "a"))

        val results = List(4) { state.expire("a") }

        assertEquals(listOf(true, false, false, false), results)
        assertNull(state.session.value)
        assertTrue(state.consumeExpiration())
        assertFalse(state.consumeExpiration())
    }

    @Test
    fun lateUnauthorizedResponseOfThePreviousAccount_doesNotCloseTheNewOne() {
        state.start(session(userId = 1, token = "a"))
        state.end()
        state.start(session(userId = 2, token = "b"))

        assertFalse(state.expire("a"))
        assertEquals("b", state.session.value?.token)
        assertFalse(state.consumeExpiration())
    }

    @Test
    fun closingTheSessionByHand_isNotAnExpiration() {
        state.start(session(userId = 1, token = "a"))
        state.end()

        assertNull(state.session.value)
        assertFalse(state.consumeExpiration())
    }

    @Test
    fun newSession_forgetsThePreviousExpiration() {
        state.start(session(userId = 1, token = "a"))
        state.expire("a")
        state.start(session(userId = 1, token = "b"))

        assertFalse(state.consumeExpiration())
    }

    @Test
    fun lateProfileOfThePreviousAccount_doesNotReplaceTheCurrentUser() {
        state.start(session(userId = 2, token = "b"))

        assertNull(state.update(user(1)))
        assertEquals(2, state.session.value?.user?.id)
    }

    @Test
    fun profileOfTheCurrentAccount_isUpdatedKeepingTheToken() {
        state.start(session(userId = 2, token = "b"))

        state.update(user(2).copy(username = "nuevo"))

        assertEquals("nuevo", state.session.value?.user?.username)
        assertEquals("b", state.session.value?.token)
    }

    private fun session(userId: Int, token: String) = AuthSession(token, "", user(userId))

    private fun user(id: Int) = SessionUser(
        id = id,
        username = "usuario$id",
        firstName = "Ana",
        lastName = "López",
        email = "ana@uni.edu.ni",
        universityName = null,
        careerName = null,
        accountStatus = "ACTIVO",
        roles = emptySet()
    )
}
