package com.astroveda.app.ui.l10n

import com.astroveda.app.data.AstroSettings.Language
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFormatTest {

    private val date = LocalDate.of(2026, 11, 4)
    private val evening = LocalTime.of(18, 5)

    @Test
    fun localeIsTheAppLanguageInIndia() {
        for (lang in Language.entries) {
            val locale = AppFormat.locale(lang)
            assertEquals(lang.code, locale.language)
            assertEquals("IN", locale.country)
        }
    }

    @Test
    fun englishDatesAndTimes() {
        assertEquals("4 Nov 2026", AppFormat.date(date, Language.ENGLISH))
        assertEquals("18:05", AppFormat.time(evening, is24Hour = true, Language.ENGLISH))
        assertEquals("6:05 PM", AppFormat.time(evening, is24Hour = false, Language.ENGLISH).uppercase())
    }

    @Test
    fun monthNamesFollowTheAppLanguageWithAsciiDigits() {
        for (lang in Language.entries - Language.ENGLISH) {
            val text = AppFormat.date(date, lang)
            assertNotEquals(lang.name, "4 Nov 2026", text)
            assertTrue("${lang.name}: $text", text.startsWith("4 ") && text.endsWith(" 2026"))
            assertEquals(lang.name, "18:05", AppFormat.time(evening, is24Hour = true, lang))
            assertTrue(lang.name, AppFormat.time(evening, is24Hour = false, lang).startsWith("6:05"))
        }
    }

    @Test
    fun decimalsUseAsciiDigitsAndAPoint() {
        assertEquals("29.5", AppFormat.decimal(29.5, 1))
        assertEquals("36", AppFormat.decimal(36.0, 0))
        assertEquals("0.5", AppFormat.decimal(0.5, 1))
    }
}
