package com.astroveda.app.ui.kundli

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.chart.ChartGlyphText
import com.astroveda.app.ui.kundli.pdf.KundliPdfText
import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.core.Ayanamsa
import com.astroveda.core.LuckyRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Kundli screen, chart glyph and PDF tables are complete and usable in all 11 languages. */
class KundliStringsCompletenessTest {

    @Test
    fun everyKundliTableIsTranslatedInEveryLanguage() {
        L10nAssert.assertComplete(KundliText, KundliPdfText, ChartGlyphText)
    }

    @Test
    fun everyLanguageHasOneDistinctGlyphPerPlanet() {
        Language.entries.forEach { lang ->
            val glyphs = ChartGlyphText.forLanguage(lang)
            val perPlanet = LuckyRules.PLANETS.map { glyphs.planets[it] }
            assertFalse("${lang.code} misses a planet: $perPlanet", null in perPlanet)
            assertEquals("${lang.code} repeats a glyph: $perPlanet", perPlanet.size, perPlanet.toSet().size)
            assertFalse("${lang.code} lagna tag clashes with a planet", glyphs.lagna in perPlanet)
        }
    }

    @Test
    fun houseTagShowsTheHouseNumberInEveryLanguage() {
        Language.entries.forEach { lang ->
            val tag = ChartGlyphText.forLanguage(lang).house(11)
            assertTrue("${lang.code}: $tag", tag.contains("11") && !tag.contains("{"))
        }
    }

    @Test
    fun everyAyanamsaHasALocalizedName() {
        Language.entries.forEach { lang ->
            Ayanamsa.entries.forEach { ayanamsa ->
                assertNotNull("${lang.code}/${ayanamsa.name}", KundliText.forLanguage(lang).ayanamsaNames[ayanamsa.name])
            }
        }
    }
}
