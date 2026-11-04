package com.astroveda.app.ui.settings

import com.astroveda.app.ui.settings.ReminderToggle.Action
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderToggleTest {

    private fun on(
        allowed: Boolean = false,
        needsRuntime: Boolean = true,
        asked: Boolean = false,
        rationale: Boolean = false,
    ) = ReminderToggle.onToggle(true, allowed, needsRuntime, asked, rationale)

    @Test
    fun turningOffAlwaysDisables() {
        for (allowed in listOf(true, false)) for (asked in listOf(true, false)) {
            assertEquals(Action.DISABLE, ReminderToggle.onToggle(false, allowed, true, asked, false))
        }
    }

    @Test
    fun turningOnWithNotificationsAllowedJustEnables() {
        assertEquals(Action.ENABLE, on(allowed = true, needsRuntime = false))
    }

    @Test
    fun firstAskShowsTheSystemDialog() {
        assertEquals(Action.REQUEST_PERMISSION, on(asked = false))
    }

    @Test
    fun aSingleEarlierDenialStillAsksAgain() {
        assertEquals(Action.REQUEST_PERMISSION, on(asked = true, rationale = true))
    }

    @Test
    fun aPermanentDenialOpensNotificationSettings() {
        assertEquals(Action.OPEN_SETTINGS, on(asked = true, rationale = false))
    }

    @Test
    fun notificationsBlockedWithoutARuntimePermissionOpenSettings() {
        assertEquals(Action.OPEN_SETTINGS, on(needsRuntime = false))
    }
}
