package com.astroveda.app.ui.share

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.match.PoruthamText
import org.junit.Assert.assertEquals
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
