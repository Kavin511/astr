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
    fun indianLanguageTimesCarryNoLatinAmPm() {
        val morning = LocalTime.of(2, 0)
        for (lang in Language.entries - Language.ENGLISH) {
            for (time in listOf(morning, evening)) {
                val text = AppFormat.time(time, is24Hour = false, lang)
                assertTrue("${lang.name}: $text", text.none { it in 'a'..'z' || it in 'A'..'Z' })
            }
        }
        assertEquals("2:00 पूर्वाह्न", AppFormat.time(morning, is24Hour = false, Language.HINDI))
        assertEquals("6:05 अपराह्न", AppFormat.time(evening, is24Hour = false, Language.HINDI))
    }

    @Test
    fun dayHalvesAreNativeWordsWithoutLatinLetters() {
        assertEquals("पूर्वाह्न" to "अपराह्न", AppFormat.dayHalves(Language.HINDI))
        for (lang in Language.entries - Language.ENGLISH) {
            val halves = AppFormat.dayHalves(lang)
            if (halves == null) continue
            for (word in listOf(halves.first, halves.second)) {
                assertTrue("${lang.name}: $word", word.none { it in 'a'..'z' || it in 'A'..'Z' })
            }
        }
    }

    @Test
    fun decimalsUseAsciiDigitsAndAPoint() {
        assertEquals("29.5", AppFormat.decimal(29.5, 1))
        assertEquals("36", AppFormat.decimal(36.0, 0))
        assertEquals("0.5", AppFormat.decimal(0.5, 1))
    }
}
