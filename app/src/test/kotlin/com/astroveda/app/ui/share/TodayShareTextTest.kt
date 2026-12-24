package com.astroveda.app.ui.share

import com.astroveda.app.data.AstroSettings.Language
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayShareTextTest {

    private val link = "https://play.google.com/store/apps/details?id=com.devstudioworks.pushya"

    @Test
    fun normalDayListsTheValuesAndEndsWithThePlayLink() {
        val text = TodayShareText.format(
            date = "Friday · 1 November 2024",
            details = listOf(
                "Tithi · Krishna Paksha" to "Amavasya upto 18:17, then Pratipada",
                "Nakshatra" to "Swati",
                "Sunrise" to "06:33",
                "Sunset" to "18:05",
            ),
            vrats = emptyList(),
            footer = ShareText.forLanguage(Language.ENGLISH).todayShareFooter,
        )

        assertEquals(
            "Friday · 1 November 2024\n" +
                "Tithi · Krishna Paksha: Amavasya upto 18:17, then Pratipada\n" +
                "Nakshatra: Swati\n" +
                "Sunrise: 06:33\n" +
                "Sunset: 18:05\n" +
                "\n" +
                "From JeeveAstro: $link",
            text,
        )
    }

    @Test
    fun vratDayAddsTheObservanceNames() {
        val text = TodayShareText.format(
            date = "Sunday · 3 November 2024",
            details = listOf("Nakshatra" to "Anuradha"),
            vrats = listOf("Ekadashi", "Pradosh"),
            footer = ShareText.forLanguage(Language.ENGLISH).todayShareFooter,
        )

        assertEquals(
            "Sunday · 3 November 2024\nNakshatra: Anuradha\nEkadashi, Pradosh\n\nFrom JeeveAstro: $link",
            text,
        )
    }

    @Test
    fun missingFieldsAreLeftOut() {
        val text = TodayShareText.format(
            date = "Friday · 1 November 2024",
            details = listOf(
                "Tithi" to "",
                "Nakshatra" to null,
                "Sunrise" to "06:33",
            ),
            vrats = listOf(" "),
            footer = ShareText.forLanguage(Language.ENGLISH).todayShareFooter,
        )

        assertEquals("Friday · 1 November 2024\nSunrise: 06:33\n\nFrom JeeveAstro: $link", text)
    }

    @Test
    fun hindiUsesTheLocalizedFooterWithTheSameLink() {
        val text = TodayShareText.format(
            date = "शुक्रवार · 1 नवंबर 2024",
            details = listOf("नक्षत्र" to "स्वाति"),
            vrats = emptyList(),
            footer = ShareText.forLanguage(Language.HINDI).todayShareFooter,
        )

        assertEquals("शुक्रवार · 1 नवंबर 2024\nनक्षत्र: स्वाति\n\nJeeveAstro से: $link", text)
    }
}
