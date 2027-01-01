package com.astroveda.app.ui.reveal

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.core.AstroConstants
import com.astroveda.core.ChartInsights
import com.astroveda.core.CosmicProfile
import com.astroveda.core.DashaPeriod
import com.astroveda.core.Element
import com.astroveda.core.Gana
import com.astroveda.core.Lucky
import com.astroveda.core.LuckyRules
import com.astroveda.core.Modality
import com.astroveda.core.NatalAttributes
import com.astroveda.core.Yoni
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealContentTest {

    /** Moon in Cancer, Pushya pada 3; Scorpio lagna; Ketu maha dasha to July 2033. */
    private val pushya = CosmicProfile(
        moonSignIndex = 3,
        nakshatraIndex = 7,
        nakshatra = "Pushya",
        pada = 3,
        nakshatraLord = "Saturn",
        lagnaSignIndex = 7,
        rulingPlanet = "Mars",
        element = Element.WATER,
        modality = Modality.MOVABLE,
        gana = Gana.DEVA,
        yoni = Yoni.SHEEP,
        lucky = Lucky("white", 2, 1),
        mahadasha = DashaPeriod("Ketu", "2026-07-02T15:00Z", "2033-07-02T09:00Z", 7.0),
    )

    private fun RevealContent.texts(): List<String> = listOfNotNull(
        archetype, rashi, rashiTrait, nakshatra, nakshatraDetail, nakshatraTrait, lagna, lagnaTrait,
        rulingPlanet, element, elementLine, modality, modalityLine, gana, ganaLine, yoni,
        luckyColour, luckyNumber, luckyDay, mahadasha?.planet, mahadasha?.until, mahadasha?.theme,
    )

    @Test
    fun revealTablesAreCompleteInEveryLanguage() {
        L10nAssert.assertComplete(RevealText)
    }

    @Test
    fun englishProfile() {
        val c = RevealContent.of(pushya, Language.ENGLISH)
        assertEquals("The Nurturer", c.archetype)
        assertEquals("Cancer", c.rashi)
        assertEquals("Sensitive, nurturing and intuitive", c.rashiTrait)
        assertEquals("Pushya", c.nakshatra)
        assertEquals("Pada 3 · ruled by Saturn", c.nakshatraDetail)
        assertTrue(c.nakshatraTrait, c.nakshatraTrait.startsWith("Nourishing, steady and dutiful"))
        assertEquals("Scorpio", c.lagna)
        assertEquals("Intense, determined and perceptive", c.lagnaTrait)
        assertEquals("Mars", c.rulingPlanet)
        assertEquals("Water (Jala)", c.element)
        assertEquals("Movable (Chara)", c.modality)
        assertEquals("Deva (divine)", c.gana)
        assertEquals("Sheep", c.yoni)
        assertEquals("white", c.luckyColourKey)
        assertEquals("White", c.luckyColour)
        assertEquals("2", c.luckyNumber)
        assertEquals("Monday", c.luckyDay)
        assertEquals(
            RevealContent.Mahadasha("Ketu", "until July 2033", "Letting go, inner growth and spiritual turning points"),
            c.mahadasha,
        )
    }

    @Test
    fun tamilProfileUsesNativeNames() {
        val c = RevealContent.of(pushya, Language.TAMIL)
        assertEquals("அன்பான பாதுகாவலர்", c.archetype)
        assertEquals("கடகம்", c.rashi)
        assertEquals("பூசம்", c.nakshatra)
        assertEquals("பாதம் 3 · அதிபதி சனி", c.nakshatraDetail)
        assertEquals("விருச்சிகம்", c.lagna)
        assertEquals("செவ்வாய்", c.rulingPlanet)
        assertEquals("வெள்ளை", c.luckyColour)
        assertEquals("திங்கள்", c.luckyDay)
        val dasha = c.mahadasha!!
        assertEquals("கேது", dasha.planet)
        assertTrue(dasha.until, dasha.until.endsWith("2033 வரை"))
        assertFalse(dasha.until, dasha.until.contains("July"))
    }

    @Test
    fun everyChartRendersFullyInEveryLanguage() {
        for (lang in Language.entries) {
            for (sign in 0..11) {
                for (nak in 0..26) {
                    val lord = ChartInsights.signLord(sign)
                    val profile = pushya.copy(
                        moonSignIndex = sign,
                        nakshatraIndex = nak,
                        nakshatra = AstroConstants.NAKSHATRAS[nak],
                        nakshatraLord = AstroConstants.NAKSHATRA_LORDS[nak % 9],
                        lagnaSignIndex = (sign + nak) % 12,
                        rulingPlanet = ChartInsights.signLord((sign + nak) % 12),
                        element = CosmicProfile.element(sign),
                        modality = CosmicProfile.modality(sign),
                        gana = NatalAttributes.gana(nak),
                        yoni = NatalAttributes.yoni(nak),
                        lucky = Lucky(LuckyRules.colourKey(lord), LuckyRules.number(lord), LuckyRules.weekday(lord)),
                        mahadasha = pushya.mahadasha!!.copy(lord = LuckyRules.PLANETS[nak % 9]),
                    )
                    val c = RevealContent.of(profile, lang)
                    val where = "${lang.code} sign=$sign nak=$nak"
                    c.texts().forEach { text ->
                        assertTrue("$where blank field", text.isNotBlank())
                        assertFalse("$where unfilled slot in \"$text\"", text.contains('{') || text.contains('}'))
                    }
                    if (lang != Language.ENGLISH) {
                        assertFalse("$where nakshatra not localized", c.nakshatra == profile.nakshatra)
                    }
                }
            }
        }
    }

    @Test
    fun shareTextCarriesProfileAndPlayLink() {
        val t = RevealText.forLanguage(Language.ENGLISH)
        val text = RevealContent.of(pushya, Language.ENGLISH).shareText(t)
        assertTrue(text, text.startsWith("✨ My cosmic profile: The Nurturer\n"))
        assertTrue(text, text.contains("Moon sign (Rashi): Cancer\n"))
        assertTrue(text, text.contains("Birth star (Nakshatra): Pushya (Pada 3 · ruled by Saturn)\n"))
        assertTrue(text, text.contains("Lucky for you, for life: White · 2 · Monday\n"))
        assertTrue(text, text.contains("Current Mahadasha: Ketu (until July 2033)\n"))
        assertTrue(text, text.endsWith("Made with JeeveAstro — $PLAY_LINK"))
    }

    @Test
    fun noMahadashaLineBeforeBirth() {
        val c = RevealContent.of(pushya.copy(mahadasha = null), Language.HINDI)
        assertNull(c.mahadasha)
        val t = RevealText.forLanguage(Language.HINDI)
        assertFalse(c.shareText(t).contains(t.mahadasha))
        assertTrue(c.shareText(t).endsWith(PLAY_LINK))
    }
}
