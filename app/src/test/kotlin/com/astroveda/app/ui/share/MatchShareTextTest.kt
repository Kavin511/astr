package com.astroveda.app.ui.share

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.match.MatchText
import com.astroveda.app.ui.match.PoruthamText
import com.astroveda.core.MangalResult
import com.astroveda.core.MatchBand
import com.astroveda.core.MatchResult
import com.astroveda.core.Porutham
import com.astroveda.core.PoruthamGrade
import com.astroveda.core.PoruthamResult
import com.astroveda.core.Rajju
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MatchShareTextTest {

    private val link = "https://play.google.com/store/apps/details?id=com.devstudioworks.pushya"

    @Test
    fun summaryListsTheLinesAndEndsWithThePlayLink() {
        val text = MatchShareText.format(
            title = "Marriage Matching",
            lines = listOf(
                "28.5 / 36 gunas · Good (25–31)",
                "Neither manglik — no dosha.",
                MatchShareText.poruthamLine(PoruthamText.forLanguage(Language.ENGLISH), matches = 8, partials = 0),
            ),
            footer = ShareText.forLanguage(Language.ENGLISH).todayShareFooter,
        )

        assertEquals(
            "Marriage Matching\n" +
                "28.5 / 36 gunas · Good (25–31)\n" +
                "Neither manglik — no dosha.\n" +
                "Tamil porutham (10): 8 of 10 match\n" +
                "\n" +
                "From JeeveAstro: $link",
            text,
        )
    }

    @Test
    fun poruthamLineNamesTheScoreAndAddsThePartialMatches() {
        val line = MatchShareText.poruthamLine(PoruthamText.forLanguage(Language.ENGLISH), matches = 8, partials = 1)

        assertEquals("Tamil porutham (10): 8 of 10 match · 1 partly", line)
    }

    private val result = MatchResult(
        total = 28.5,
        maximum = 36.0,
        kootas = emptyList(),
        mangal = MangalResult(false, false, 1, 1, ""),
        verdict = "",
        band = MatchBand.GOOD,
    )

    private val porutham = PoruthamResult(
        grades = Porutham.entries.associateWith {
            when (it) {
                Porutham.GANA -> PoruthamGrade.PARTIAL
                Porutham.YONI -> PoruthamGrade.NO
                else -> PoruthamGrade.MATCH
            }
        },
        brideRajju = Rajju.PADA,
        groomRajju = Rajju.KATI,
    )

    @Test
    fun cardShowsTheScoresAndATickOrCrossForEachPoruthamInEnglish() {
        val card = MatchShareText.card(
            title = "Marriage Matching",
            t = MatchText.forLanguage(Language.ENGLISH),
            p = PoruthamText.forLanguage(Language.ENGLISH),
            m = result,
            porutham = porutham,
        )

        assertEquals("Groom & Bride", card.sides)
        assertEquals("28.5 / 36 gunas", card.guna)
        assertEquals("Tamil porutham (10): 8 of 10 match · 1 partly", card.poruthamCount)
        assertEquals(10, card.poruthamRows.size)
        assertEquals("Dina" to "✓ Match", card.poruthamRows[0])
        assertEquals("Gana" to "~ Partly", card.poruthamRows[1])
        assertEquals("Yoni" to "✗ No", card.poruthamRows[4])
    }

    @Test
    fun cardIsInTheChosenLanguageForTamilAndHindi() {
        listOf(Language.TAMIL, Language.HINDI).forEach { lang ->
            val t = MatchText.forLanguage(lang)
            val p = PoruthamText.forLanguage(lang)
            val card = MatchShareText.card("title", t, p, result, porutham)

            assertEquals(lang.name, "${t.groom} & ${t.bride}", card.sides)
            assertEquals(lang.name, t.bands.getValue(MatchBand.GOOD), card.verdict)
            assertEquals(lang.name, p.names, card.poruthamRows.map { it.first })
            assertEquals(lang.name, MatchShareText.poruthamLine(p, 8, 1), card.poruthamCount)
            assertNotEquals(lang.name, "Groom & Bride", card.sides)
            assertNotEquals(lang.name, "Dina", card.poruthamRows[0].first)
        }
    }

    @Test
    fun cardCarriesNoBirthDetailsAndLeavesOutPoruthamsWhenThereAreNone() {
        val card = MatchShareText.card(
            "Marriage Matching",
            MatchText.forLanguage(Language.ENGLISH),
            PoruthamText.forLanguage(Language.ENGLISH),
            result,
            porutham = null,
        )

        assertNull(card.poruthamCount)
        assertEquals(emptyList<Pair<String, String>>(), card.poruthamRows)
        assertEquals("Marriage Matching", card.title)
    }

    @Test
    fun blankLinesAreLeftOut() {
        val text = MatchShareText.format(
            title = "Marriage Matching",
            lines = listOf("20 / 36 gunas", " ", ""),
            footer = ShareText.forLanguage(Language.ENGLISH).todayShareFooter,
        )

        assertEquals("Marriage Matching\n20 / 36 gunas\n\nFrom JeeveAstro: $link", text)
    }
}
