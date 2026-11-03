package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Locks the chat gate so a flip is never silent: when CHAT_ENABLED is false
 * the Astrologers tab/landing must stay hidden, and v1 ships with it off.
 */
class ChatGateTest {

    @Test
    fun v1ShipsWithChatDisabled() {
        assertFalse("Chat must stay disabled for the v1 Play release", Features.CHAT_ENABLED)
    }

    @Test
    fun reauthRequiredCarriesPhoneNumber() {
        val e = ReauthRequired("+919876543210")
        assertEquals("+919876543210", e.phoneNumber)
    }

    @Test
    fun reauthRequiredAcceptsNullPhone() {
        val e = ReauthRequired(null)
        assertEquals(null, e.phoneNumber)
    }
}
