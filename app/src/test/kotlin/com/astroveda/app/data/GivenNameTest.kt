package com.astroveda.app.data

import com.astroveda.app.notif.ReminderText
import com.astroveda.app.notif.reminderTitle
import com.astroveda.core.BirthInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The user's given name, without the "Chart" placeholder that a blank name is saved as. */
class GivenNameTest {

    private fun birth(name: String) = BirthInput(1990, 5, 17, 6, 30, 0, "Asia/Kolkata", 13.0827, 80.2707, name)

    @Test
    fun aTypedNameIsKeptTrimmed() {
        assertEquals("Asha", birth("Asha").givenName())
        assertEquals("Asha Rao", birth("  Asha Rao ").givenName())
        assertEquals("Chartwell", birth("Chartwell").givenName())
    }

    @Test
    fun theBlankNamePlaceholderIsNoName() {
        assertNull(birth("Chart").givenName())
        assertNull(birth(" Chart ").givenName())
        assertNull(birth("").givenName())
        assertNull(birth("   ").givenName())
    }

    @Test
    fun theReminderForAnUnnamedProfileDoesNotGreetChart() {
        val en = ReminderText.forLanguage(AstroSettings.Language.ENGLISH)
        assertEquals("Your horoscope is ready ☀️", reminderTitle(en, birth("Chart").givenName(), 9))
        assertEquals("Good morning, Asha ☀️", reminderTitle(en, birth("Asha").givenName(), 9))
    }
}
