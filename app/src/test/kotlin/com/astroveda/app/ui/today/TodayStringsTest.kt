package com.astroveda.app.ui.today

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.core.AreaScore
import com.astroveda.core.Band
import com.astroveda.core.DayFactor
import com.astroveda.core.DayFactorKind
import com.astroveda.core.DayScore
import com.astroveda.core.LifeArea
import com.astroveda.core.LuckyRules
import com.astroveda.core.Observance
import com.astroveda.core.ObservanceDay
import com.astroveda.core.Relation
import com.astroveda.core.SadeSatiPhase
import com.astroveda.core.Span
import com.astroveda.core.phrasesFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class TodayStringsTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val en = TodayText.en
    private val hi = TodayText.forLanguage(Language.HINDI)

    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(ist).toInstant()

    @Test
    fun everyLanguageTranslatesEveryTodayString() {
        L10nAssert.assertComplete(TodayText)
    }

    @Test
    fun nameTablesMatchTheEngine() {
        for (lang in Language.entries) {
            val t = TodayText.forLanguage(lang)
            assertEquals(lang.code, 7, t.varaNames.size)
            assertEquals(lang.code, 16, t.tithiNames.size)
            assertEquals(lang.code, 27, t.yogaNames.size)
            assertEquals(lang.code, 11, t.karanaNames.size)
            assertEquals(lang.code, 9, t.taraNames.size)
            assertEquals(lang.code, 12, t.sankrantiNames.size)
            assertEquals(lang.code, 6, t.dayDos.size)
            assertEquals(lang.code, 6, t.dayDonts.size)
            assertEquals(lang.code, Observance.entries.toSet() - Observance.SANKRANTI, t.observanceNames.keys)
        }
    }

    @Test
    fun tithiAndKaranaNamesFollowTheEngineIndices() {
        assertEquals("Pratipada", en.tithiName(0))
        assertEquals("Ekadashi", en.tithiName(10))
        assertEquals("Purnima", en.tithiName(14))
        assertEquals("Pratipada", en.tithiName(15))
        assertEquals("Ekadashi", en.tithiName(25))
        assertEquals("Chaturdashi", en.tithiName(28))
        assertEquals("Amavasya", en.tithiName(29))
        assertEquals("अमावस्या", hi.tithiName(29))

        assertEquals("Kimstughna", en.karanaName(0))
        assertEquals("Bava", en.karanaName(1))
        assertEquals("Vishti (Bhadra)", en.karanaName(7))
        assertEquals("Shakuni", en.karanaName(57))
        assertEquals("Chatushpada", en.karanaName(58))
        assertEquals("Naga", en.karanaName(59))
    }

    @Test
    fun dosAndDontsFollowTheTithiGroup() {
        val groups = mapOf(0 to 0, 6 to 1, 12 to 2, 3 to 3, 23 to 3, 14 to 4, 24 to 4, 15 to 0, 29 to 5)
        for ((tithi, group) in groups) {
            assertEquals("tithi $tithi", "Do: ${en.dayDos[group]}", en.dayDo(tithi))
            assertEquals("tithi $tithi", "Don't: ${en.dayDonts[group]}", en.dayDont(tithi))
        }
        assertEquals("Don't: start anything new or make big commitments.", en.dayDont(18))
        assertEquals("न करें: नए उपक्रम की शुरुआत।", hi.dayDont(29))
    }

    @Test
    fun spanLineGivesEndTimesInsideTheDayOnly() {
        val fmt = TimeFormat(Locale("en", "IN"), ist, true, LocalDate.of(2024, 11, 1))
        val spans = listOf(
            Span(29, at("2024-10-31T15:53:21"), at("2024-11-01T18:16:58")),
            Span(0, at("2024-11-01T18:16:58"), at("2024-11-02T20:22:22")),
        )
        val nextSunrise = at("2024-11-02T06:33:47")
        assertEquals("Amavasya upto 18:17, then Pratipada", en.spanLine(spans, nextSunrise, en::tithiName, fmt::time))
        assertEquals("अमावस्या 18:17 तक, फिर प्रतिपदा", hi.spanLine(spans, nextSunrise, hi::tithiName, fmt::time))

        val swati = listOf(
            Span(14, at("2024-11-01T00:44:39"), at("2024-11-02T03:31:02")),
            Span(15, at("2024-11-02T03:31:02"), at("2024-11-03T05:58:27")),
        )
        val p = phrasesFor("en")
        assertEquals("Swati upto 03:31, 2 Nov, then Vishakha", en.spanLine(swati, nextSunrise, p::nakshatra, fmt::time))
    }

    @Test
    fun timesRoundToTheMinuteAndCarryTheirDate() {
        val fmt = TimeFormat(Locale("en", "IN"), ist, true, LocalDate.of(2024, 11, 1))
        assertEquals("10:42", fmt.time(at("2024-11-01T10:41:40")))
        assertEquals("10:41", fmt.time(at("2024-11-01T10:41:29")))
        assertEquals("04:50 – 05:41", fmt.range(com.astroveda.core.TimeWindow(at("2024-11-01T04:49:33"), at("2024-11-01T05:41:19"))))
        assertEquals("06:34, 2 Nov", fmt.time(at("2024-11-02T06:33:47")))
    }

    @Test
    fun whyLinesFillEveryPlaceholderInEveryLanguage() {
        val factors = buildList {
            for (h in 1..12) add(DayFactor(DayFactorKind.CHANDRABALA, 1, planet = "Moon", house = h))
            for (tara in 1..9) {
                add(DayFactor(DayFactorKind.TARABALA, 10, tara = tara))
                add(DayFactor(DayFactorKind.TARABALA, -10, tara = tara))
            }
            for (planet in LuckyRules.PLANETS) {
                for (points in listOf(5, -3)) {
                    add(DayFactor(DayFactorKind.MAHADASHA, points, planet = planet, house = 3))
                    add(DayFactor(DayFactorKind.ANTARDASHA, points, planet = planet, house = 3))
                }
            }
            for (v in listOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn")) {
                add(DayFactor(DayFactorKind.VARA_LORD, 5, planet = v, relation = Relation.FRIEND))
                add(DayFactor(DayFactorKind.VARA_LORD, -5, planet = v, relation = Relation.ENEMY))
            }
            for (h in 1..12) add(DayFactor(DayFactorKind.JUPITER, if (h in setOf(2, 5, 7, 9, 11)) 5 else -2, planet = "Jupiter", house = h))
            for (phase in listOf(SadeSatiPhase.RISING, SadeSatiPhase.PEAK, SadeSatiPhase.SETTING)) {
                add(DayFactor(DayFactorKind.SADE_SATI, -3, planet = "Saturn", sadeSati = phase))
            }
        }
        for (lang in Language.entries) {
            val t = TodayText.forLanguage(lang)
            val p = phrasesFor(lang.code)
            for (f in factors) {
                val line = t.why(f, p, "Mars")
                assertFalse("${lang.code} $f -> $line", line.contains('{') || line.isBlank())
            }
            val score = DayScore(Instant.EPOCH, 60, Band.MIXED, 11, emptyList(), factors.first())
            assertFalse(lang.code, t.tip(score, p).contains('{'))
            for (planet in LuckyRules.PLANETS) assertFalse(lang.code, t.remedy(planet, p).contains('{'))
        }
    }

    @Test
    fun englishCopyReadsAsIntended() {
        val p = phrasesFor("en")
        assertEquals(
            "The Moon moves through your 11th house from your Moon sign — gains, friendships and aspirations.",
            en.why(DayFactor(DayFactorKind.CHANDRABALA, 15, planet = "Moon", house = 11), p, "Mars"),
        )
        assertEquals(en.whyChandrashtama, en.why(DayFactor(DayFactorKind.CHANDRABALA, -18, planet = "Moon", house = 8), p, "Mars"))
        assertEquals(
            "Today's star is Vadha tara from your birth star — move carefully.",
            en.why(DayFactor(DayFactorKind.TARABALA, -15, tara = 7), p, "Mars"),
        )
        assertEquals(
            "Mars rules today and also rules your Moon sign.",
            en.why(DayFactor(DayFactorKind.VARA_LORD, 5, planet = "Mars", relation = Relation.FRIEND), p, "Mars"),
        )
        assertEquals(
            "Mercury rules today and is at odds with your Moon-sign lord, Mars — stay measured.",
            en.why(DayFactor(DayFactorKind.VARA_LORD, -5, planet = "Mercury", relation = Relation.ENEMY), p, "Mars"),
        )
        val score = DayScore(Instant.EPOCH, 52, Band.MIXED, 11, emptyList(), DayFactor(DayFactorKind.CHANDRABALA, 15))
        assertEquals(
            "Pace yourself and pick your moments. Gains, friendships and goals move forward; network and aim higher.",
            en.tip(score, p),
        )
        assertEquals("Today's remedy: greet the sunrise, and honour your father figures.", en.remedy("Sun", p))
    }

    @Test
    fun theDayScoreBecomesTheReadingsOverallScoreWithTheCardsReason() {
        val p = phrasesFor("ta")
        val ta = TodayText.forLanguage(Language.TAMIL)
        val why = DayFactor(DayFactorKind.TARABALA, -15, tara = 7)
        val score = DayScore(Instant.EPOCH, 38, Band.CAREFUL, 8, listOf(why), why)
        assertEquals(AreaScore(LifeArea.OVERALL, 38, Band.CAREFUL, ta.why(why, p, "Saturn")), ta.overall(score, p, "Saturn"))
    }

    @Test
    fun observanceNamesIncludeTheSankrantiSign() {
        val d = LocalDate.of(2025, 1, 14)
        assertEquals("Makara Sankranti", en.observanceName(ObservanceDay(d, Observance.SANKRANTI, signIndex = 9)))
        assertEquals("मकर संक्रांति", hi.observanceName(ObservanceDay(d, Observance.SANKRANTI, signIndex = 9)))
        assertEquals("Ekadashi", en.observanceName(ObservanceDay(d, Observance.EKADASHI, tithi = 25)))
        assertEquals(
            "சங்கடஹர சதுர்த்தி",
            TodayText.forLanguage(Language.TAMIL).observanceName(ObservanceDay(d, Observance.SANKASHTI_CHATURTHI, tithi = 18)),
        )
    }
}
