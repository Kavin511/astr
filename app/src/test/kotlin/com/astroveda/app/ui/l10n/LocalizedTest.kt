package com.astroveda.app.ui.l10n

import com.astroveda.app.data.AstroSettings.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalizedTest {

    data class Labels(val name: String)

    data class Sample(
        val title: String = "Today",
        val greeting: String = "Namaste, {name}",
        val brand: String = "Pushya",
        val tithis: List<String> = listOf("Pratipada", "Dwitiya"),
        val labels: Map<String, String> = mapOf("sunrise" to "Sunrise"),
        val nested: Labels = Labels("Moon"),
        val count: Int = 0,
    )

    private val hindi = Sample(
        title = "आज",
        greeting = "नमस्ते, {name}",
        brand = "Pushya",
        tithis = listOf("प्रतिपदा", "द्वितीया"),
        labels = mapOf("sunrise" to "सूर्योदय"),
        nested = Labels("चंद्र"),
    )

    private fun completeTable(override: Pair<Language, Sample>? = null): Localized<Sample> {
        val byLang = Language.entries.filter { it != Language.ENGLISH }.associateWith { hindi }.toMutableMap()
        override?.let { byLang[it.first] = it.second }
        return Localized(Sample(), byLang)
    }

    private fun failures(table: Localized<Sample>, allowlist: Set<String> = setOf("Pushya")): String =
        assertThrows(AssertionError::class.java) { L10nAssert.assertComplete(table, allowlist = allowlist) }.message!!

    @Test
    fun forLanguagePicksTheLanguageAndFallsBackToEnglish() {
        val table = Localized(Sample(), mapOf(Language.TAMIL to Sample(title = "இன்று")))
        assertEquals("இன்று", table.forLanguage(Language.TAMIL).title)
        assertEquals("Today", table.forLanguage(Language.ENGLISH).title)
        assertEquals("Today", table.forLanguage(Language.HINDI).title)
    }

    @Test
    fun completeTablePasses() {
        L10nAssert.assertComplete(completeTable(), allowlist = setOf("Pushya"))
    }

    @Test
    fun brandMustBeAllowlistedByValueOrPath() {
        assertTrue(failures(completeTable(), allowlist = emptySet()).contains("brand is still English"))
        L10nAssert.assertComplete(completeTable(), allowlist = setOf("brand"))
    }

    @Test
    fun missingLanguageFails() {
        val byLang = completeTable().byLang - Language.ODIA
        assertTrue(failures(Localized(Sample(), byLang)).contains("Sample: no table for or"))
    }

    @Test
    fun untranslatedLeavesAreReportedWithTheirPath() {
        val msg = failures(completeTable(Language.TAMIL to hindi.copy(
            tithis = listOf("பிரதமை", "Dwitiya"),
            labels = mapOf("sunrise" to "Sunrise"),
            nested = Labels("Moon"),
        )))
        assertTrue(msg, msg.contains("Sample/ta:tithis[1] is still English"))
        assertTrue(msg, msg.contains("Sample/ta:labels[sunrise] is still English"))
        assertTrue(msg, msg.contains("Sample/ta:nested.name is still English"))
        assertTrue(msg, msg.startsWith("3 localization problem(s)"))
    }

    @Test
    fun placeholderMismatchFails() {
        val msg = failures(completeTable(Language.TELUGU to hindi.copy(greeting = "నమస్తే, {naam}")))
        assertTrue(msg, msg.contains("Sample/te:greeting placeholders"))
    }

    @Test
    fun suffixGluedToPlaceholderFails() {
        val msg = failures(completeTable(Language.TAMIL to hindi.copy(greeting = "வணக்கம், {name}க்கு")))
        assertTrue(msg, msg.contains("Sample/ta:greeting attaches a suffix"))
    }

    @Test
    fun listAndMapShapesMustMatchEnglish() {
        val msg = failures(completeTable(Language.MARATHI to hindi.copy(
            tithis = listOf("प्रतिपदा"),
            labels = mapOf("sunset" to "सूर्यास्त"),
        )))
        assertTrue(msg, msg.contains("Sample/mr:tithis has 1 entries, English has 2"))
        assertTrue(msg, msg.contains("Sample/mr:labels keys [sunset] differ from English [sunrise]"))
    }
}
