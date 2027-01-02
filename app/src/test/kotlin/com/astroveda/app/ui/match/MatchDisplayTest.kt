package com.astroveda.app.ui.match

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.core.GunaMilan
import com.astroveda.core.MangalResult
import com.astroveda.core.MatchBand
import com.astroveda.core.phrasesFor
import org.junit.Assert.assertEquals
import org.junit.Test

/** Guna Milan results read in the app language, built from the engine's structured facts. */
class MatchDisplayTest {

    // Golden match 1 (engine/golden/matches.json): total 29.5, neither manglik.
    private val golden = GunaMilan.compute(10, 22, 9, 8, 18, 10)

    private fun details(lang: Language): Map<String, String> {
        val t = MatchText.forLanguage(lang)
        val phrases = phrasesFor(lang.code)
        return golden.kootas.associate { it.name to MatchDisplay.detail(it.facts, t, phrases) }
    }

    @Test
    fun englishDetailsNameTheThingsCompared() {
        assertEquals(
            mapOf(
                "Varna" to "Shudra / Kshatriya",
                "Vashya" to "Manava / Manava",
                "Tara" to "Auspicious one way",
                "Yoni" to "Lion / Dog",
                "Graha Maitri" to "Saturn (neutral) / Jupiter (neutral)",
                "Gana" to "Rakshasa / Rakshasa",
                "Bhakoot" to "Compatible (11/3)",
                "Nadi" to "Madhya / Aadi",
            ),
            details(Language.ENGLISH),
        )
    }

    @Test
    fun hindiDetailsUseJyotishTermsAndLocalizedPlanets() {
        assertEquals(
            mapOf(
                "Varna" to "शूद्र / क्षत्रिय",
                "Vashya" to "मानव / मानव",
                "Tara" to "एक ओर से शुभ",
                "Yoni" to "सिंह / श्वान",
                "Graha Maitri" to "शनि (सम) / गुरु (सम)",
                "Gana" to "राक्षस / राक्षस",
                "Bhakoot" to "अनुकूल (11/3)",
                "Nadi" to "मध्य / आदि",
            ),
            details(Language.HINDI),
        )
        val t = MatchText.forLanguage(Language.HINDI)
        assertEquals(
            listOf("वर्ण", "वश्य", "तारा", "योनि", "ग्रह मैत्री", "गण", "भकूट", "नाड़ी"),
            golden.kootas.map { MatchDisplay.kootaName(it, t) },
        )
        assertEquals("अच्छा (25–31)", t.bands.getValue(golden.band))
    }

    @Test
    fun doshasAreSpelledOutInTamil() {
        val t = MatchText.forLanguage(Language.TAMIL)
        val phrases = phrasesFor("ta")
        val sameNadi = GunaMilan.compute(0, 0, 1, 0, 5, 1).kootas.first { it.name == "Nadi" }
        assertEquals("ஆதி / ஆதி — நாடி தோஷம்", MatchDisplay.detail(sameNadi.facts, t, phrases))
        val sixEight = GunaMilan.compute(1, 2, 3, 6, 13, 12).kootas.first { it.name == "Bhakoot" }
        assertEquals("தோஷம் (6/8)", MatchDisplay.detail(sixEight.facts, t, phrases))
    }

    @Test
    fun englishMangalVerdictsAndBandsMirrorTheEngine() {
        val t = MatchText.en
        for (groom in listOf(1, 3)) for (bride in listOf(7, 9)) {
            val m = GunaMilan.compute(0, 0, groom, 0, 9, bride)
            if (m.mangal.groomManglik == m.mangal.brideManglik) {
                assertEquals(m.mangal.verdict, MatchDisplay.mangalVerdict(m.mangal, t))
            }
        }
        assertEquals(
            "Groom manglik, partner not — dosha present.",
            MatchDisplay.mangalVerdict(MangalResult(true, false, 1, 1, ""), t),
        )
        assertEquals(
            "Bride manglik, partner not — dosha present.",
            MatchDisplay.mangalVerdict(MangalResult(false, true, 1, 1, ""), t),
        )
        val seen = mutableSetOf<MatchBand>()
        for (gSign in 0..11) for (bSign in 0..11) for (gNak in 0..26 step 2) {
            val m = GunaMilan.compute(gSign, gNak, 1, bSign, (gNak * 7) % 27, 1)
            assertEquals(m.verdict, t.bands.getValue(m.band))
            seen += m.band
        }
        assertEquals(MatchBand.entries.toSet(), seen)
    }

    @Test
    fun unknownBirthTimeIsNotedAndMakesManglikApproximate() {
        for (lang in Language.entries) {
            val t = MatchText.forLanguage(lang)
            assertEquals(lang.name, emptyList<String>(), MatchDisplay.timeNotes(false, false, t))
            assertEquals(lang.name, 1, MatchDisplay.timeNotes(false, true, t).size)
            assertEquals(lang.name, 2, MatchDisplay.timeNotes(true, true, t).toSet().size)
            assertEquals(lang.name, t.notManglik, MatchDisplay.manglikLabel(false, false, t))
            assertEquals(lang.name, "${t.notManglik} (${t.approximate})", MatchDisplay.manglikLabel(false, true, t))
        }
        val te = MatchText.forLanguage(Language.TELUGU)
        assertEquals("కుజ దోషం లేదు (అంచనా)", MatchDisplay.manglikLabel(false, true, te))
        assertEquals(
            "వధువు: జనన సమయం తెలియదు — మధ్యాహ్నం 12 గంటలుగా తీసుకున్నాం. లగ్నం, భావాలు, కుజ దోషం అంచనాగా మాత్రమే ఉంటాయి.",
            MatchDisplay.timeNotes(false, true, te).single(),
        )
    }

    @Test
    fun eachMangalCaseHasItsOwnLocalizedVerdict() {
        for (lang in Language.entries) {
            val t = MatchText.forLanguage(lang)
            val verdicts = listOf(true to true, false to false, true to false, false to true)
                .map { (g, b) -> MatchDisplay.mangalVerdict(MangalResult(g, b, 1, 1, ""), t) }
            assertEquals(lang.name, 4, verdicts.toSet().size)
        }
    }
}
