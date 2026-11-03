package com.astroveda.app.notif

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The localized daily-reminder copy and its time-of-day greeting. */
class ReminderStringsTest {

    private val en = ReminderText.forLanguage(Language.ENGLISH)

    @Test
    fun reminderTablesAreCompleteInEveryLanguage() {
        L10nAssert.assertComplete(ReminderText)
    }

    @Test
    fun greetingBandsCoverTheWholeDay() {
        val expected = mapOf(
            0 to ReminderGreeting.ANYTIME, 3 to ReminderGreeting.ANYTIME,
            4 to ReminderGreeting.MORNING, 9 to ReminderGreeting.MORNING, 11 to ReminderGreeting.MORNING,
            12 to ReminderGreeting.AFTERNOON, 16 to ReminderGreeting.AFTERNOON,
            17 to ReminderGreeting.EVENING, 21 to ReminderGreeting.EVENING,
            22 to ReminderGreeting.ANYTIME, 23 to ReminderGreeting.ANYTIME,
        )
        expected.forEach { (hour, greeting) -> assertEquals("hour $hour", greeting, ReminderGreeting.forHour(hour)) }
    }

    @Test
    fun titleGreetsByNameForTheHour() {
        assertEquals("Good morning, Asha ☀️", reminderTitle(en, "Asha", 9))
        assertEquals("Good afternoon, Asha 🌤️", reminderTitle(en, " Asha ", 14))
        assertEquals("Good evening, Asha 🌙", reminderTitle(en, "Asha", 19))
        assertEquals("Namaste, Asha 🌙", reminderTitle(en, "Asha", 23))
    }

    @Test
    fun titleWithoutANameSkipsTheGreeting() {
        assertEquals("Your horoscope is ready ☀️", reminderTitle(en, null, 9))
        assertEquals("Your horoscope is ready 🌙", reminderTitle(en, "  ", 20))
    }

    @Test
    fun everyLanguageFillsTheNameAtEveryHour() {
        for (lang in Language.entries) {
            val s = ReminderText.forLanguage(lang)
            for (hour in 0..23) {
                val title = reminderTitle(s, "Asha", hour)
                assertTrue("${lang.code} $hour: $title", title.contains("Asha"))
                assertFalse("${lang.code} $hour: $title", title.contains('{'))
            }
        }
        assertEquals("மாலை வணக்கம், Asha 🌙", reminderTitle(ReminderText.forLanguage(Language.TAMIL), "Asha", 18))
    }
}
