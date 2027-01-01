package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Scored readings are a pure function of chart, transit, language and `now`:
 * pinned golden scores, horoscope structure, distinct period drivers and fully
 * filled templates in every language.
 */
class ReadingScoresTest {

    // Bengaluru, 1990-01-01 06:30 IST: Sagittarius rising, Moon in Aquarius.
    private val chart: Chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(1990, 1, 1, 6, 30, 0, "Asia/Kolkata", 12.9716, 77.5946, "Test"),
    )

    // Saturn-Saturn dasha is running on this date.
    private val now: Instant = Instant.parse("2026-11-03T03:30:00Z")

    // Sidereal (Lahiri) transit signs for 2026-11-03 09:00 IST.
    private val transit = VedicInterpreter.TransitContext(
        saturnSignIndex = 11, jupiterSignIndex = 4, sunSignIndex = 6, moonSignIndex = 4,
        marsSignIndex = 3, mercurySignIndex = 6, venusSignIndex = 6, rahuSignIndex = 10,
    )

    private val horoscopes = listOf("today", "week", "month", "year")
    private val allTopics = horoscopes + listOf(
        "personality", "career", "love", "marriage", "wealth", "health", "family",
        "education", "remedies", "dasha", "mangal_dosha", "sade_sati",
    )
    private val languages = listOf("en", "hi", "bn", "te", "mr", "ta", "gu", "kn", "ml", "pa", "or")

    private fun read(topic: String, lang: String = "en", at: Instant = now, tc: VedicInterpreter.TransitContext? = transit) =
        VedicInterpreter.interpret(chart, topic, tc, 36, lang, at)

    private fun scoresOf(topic: String) = read(topic).scores.map { it.area to it.score }

    @Test
    fun horoscopeScoresArePinned() {
        val areas = LifeArea.entries
        assertEquals(areas.zip(listOf(68, 51, 64, 65, 74)), scoresOf("today"))
        assertEquals(areas.zip(listOf(65, 48, 61, 62, 71)), scoresOf("week"))
        assertEquals(areas.zip(listOf(56, 39, 54, 57, 64)), scoresOf("month"))
        assertEquals(areas.zip(listOf(62, 45, 58, 59, 66)), scoresOf("year"))
    }

    @Test
    fun todayTakesTheGivenDayScoreAsItsOverallScore() {
        val bandLines = scorePhrasesFor("en").bandLine.getValue(LifeArea.OVERALL)
        val computed = read("today")
        assertEquals(Band.MIXED, Band.of(computed.scores.first().score))
        for ((score, band) in listOf(88 to Band.FAVOURABLE, 30 to Band.CAREFUL)) {
            val day = AreaScore(LifeArea.OVERALL, score, why = "Moon transits your 11th — gains and friends")
            val r = VedicInterpreter.interpret(chart, "today", transit, 36, "en", now, day)
            assertEquals(day, r.scores.first())
            val overview = r.sections.first { it.area == LifeArea.OVERALL }
            assertEquals(score, overview.score)
            assertEquals(day.why, overview.why)
            assertTrue(overview.paragraphs.contains(bandLines.getValue(band)))
            assertFalse(overview.paragraphs.contains(bandLines.getValue(Band.MIXED)))
            assertEquals(computed.scores.drop(1), r.scores.drop(1))
            if (band == Band.FAVOURABLE) assertEquals(computed.sections.drop(1), r.sections.drop(1))
        }
    }

    @Test
    fun overallIsNotFavourableWhenNoAreaIs() {
        val bandLines = scorePhrasesFor("en").bandLine.getValue(LifeArea.OVERALL)
        val day = AreaScore(LifeArea.OVERALL, 88, why = "Moon transits your 11th — gains and friends")
        val seen = mutableSetOf<Band>()
        for (moon in 0..11) {
            val tc = transit.copy(moonSignIndex = moon)
            val r = VedicInterpreter.interpret(chart, "today", tc, 36, "en", now, day)
            val expected = if (r.scores.drop(1).any { it.band == Band.FAVOURABLE }) Band.FAVOURABLE else Band.MIXED
            assertEquals(88, r.scores.first().score)
            assertEquals(expected, r.scores.first().band)
            assertTrue(r.sections.first().paragraphs.contains(bandLines.getValue(expected)))
            seen += expected
        }
        assertEquals(setOf(Band.FAVOURABLE, Band.MIXED), seen)
    }

    @Test
    fun onlyTodayTakesTheDayScore() {
        val day = AreaScore(LifeArea.OVERALL, 88, why = "Moon transits your 11th — gains and friends")
        for (t in allTopics - "today") {
            assertEquals(t, read(t), VedicInterpreter.interpret(chart, t, transit, 36, "en", now, day))
        }
    }

    @Test
    fun lifeTopicHeaderScoresArePinned() {
        assertEquals(listOf(LifeArea.CAREER to 60), scoresOf("career"))
        assertEquals(listOf(LifeArea.LOVE to 47), scoresOf("love"))
        assertEquals(listOf(LifeArea.LOVE to 47), scoresOf("marriage"))
        assertEquals(listOf(LifeArea.MONEY to 68), scoresOf("wealth"))
        assertEquals(listOf(LifeArea.HEALTH to 61), scoresOf("health"))
        assertEquals(listOf(LifeArea.OVERALL to 64), scoresOf("personality"))
        for (t in listOf("family", "education", "remedies", "dasha", "mangal_dosha", "sade_sati")) {
            assertTrue("$t has no area score", read(t).scores.isEmpty())
        }
    }

    @Test
    fun todaysWhyLinesArePinnedAndDistinct() {
        val whys = read("today").scores.map { it.why }
        assertEquals(
            listOf(
                "Transiting Moon is in your 7th house from the Moon, which supports this area.",
                "Mars, ruler of your 5th house, is strong in your birth chart (exalted or in its own sign).",
                "Your Saturn Mahadasha is running, and it directly activates this area.",
                "Jupiter, ruler of your 1st house, sits in an angle or trine (kendra or trikona) of your birth chart — a supportive position.",
                "The Saturn sub-period (antardasha) now running gives this area extra support.",
            ),
            whys,
        )
    }

    @Test
    fun whyLinesNeverArgueAgainstTheirBand() {
        val supportive = setOf(
            FactorKind.TRANSIT_GOOD, FactorKind.DASHA_SUPPORT, FactorKind.ANTAR_SUPPORT, FactorKind.LORD_STRONG,
            FactorKind.LORD_WELL_PLACED, FactorKind.BENEFIC_ASPECT, FactorKind.KARAKA_STRONG,
        )
        val patterns = EN_SCORE_PHRASES.why.mapValues { (_, template) ->
            Regex(Regex.escape(template).replace("{planet}", "\\E.+\\Q").replace("{ord}", "\\E.+\\Q"))
        }
        fun kindOf(why: String) = patterns.entries.firstOrNull { it.value.matches(why) }?.key
        var checked = 0
        for (moon in 0..11) for (saturn in 0..11 step 3) for (jupiter in 0..11 step 4) {
            val tc = transit.copy(moonSignIndex = moon, saturnSignIndex = saturn, jupiterSignIndex = jupiter)
            for (t in horoscopes) for (s in read(t, tc = tc).scores) {
                val kind = kindOf(s.why) ?: continue
                val agrees = if (s.score >= 50) kind in supportive else kind !in supportive
                assertTrue("$t ${s.area} ${s.score} explained by $kind: ${s.why}", agrees)
                checked++
            }
        }
        assertTrue(checked > 500)
    }

    @Test
    fun sameInputsGiveTheSameReading() {
        for (t in allTopics) assertEquals("reading for $t", read(t), read(t))
    }

    @Test
    fun theInstantSelectsTheDashaInsteadOfTheClock() {
        val later = Instant.parse("2045-06-01T00:00:00Z")
        assertNotEquals(read("dasha").text(), read("dasha", at = later).text())
        assertNotEquals(read("career").scores, read("career", at = later).scores)
        assertEquals(ChartInsights.factorsFor(chart, "dasha", now), ChartInsights.factorsFor(chart, "dasha", now))
        assertNotEquals(ChartInsights.factorsFor(chart, "career", now), ChartInsights.factorsFor(chart, "career", later))
    }

    @Test
    fun horoscopesHaveScoredLifeAreaSectionsAndNatalLucky() {
        val lagnaLord = ChartInsights.signLord(chart.ascendant.signIndex)
        for (t in horoscopes) {
            val r = read(t)
            assertEquals(
                "$t headings",
                listOf("Overview", "Love & Relationships", "Career & Work", "Health & Energy", "Money & Finances", "Guidance"),
                r.sections.map { it.heading },
            )
            assertEquals(LifeArea.entries, r.sections.take(5).map { it.area })
            r.sections.take(5).zip(r.scores).forEach { (section, score) ->
                assertEquals(score.score, section.score)
                assertEquals(score.why, section.why)
            }
            val guidance = r.sections.last()
            assertNull(guidance.area)
            assertNull(guidance.score)
            assertEquals(
                Lucky(LuckyRules.colourKey(lagnaLord), LuckyRules.number(lagnaLord), LuckyRules.weekday(lagnaLord)),
                r.lucky,
            )
        }
        assertEquals(Lucky("yellow", 3, 4), read("today").lucky)
        assertNull(read("career").lucky)
    }

    @Test
    fun eachPeriodIsDrivenByItsOwnPlanets() {
        fun overview(t: String) = read(t).sections.first().paragraphs.joinToString(" ")
        assertTrue(overview("today").contains("transiting Moon"))
        assertFalse(overview("today").contains("Mercury"))
        assertTrue(overview("week").contains("transiting Moon"))
        assertTrue(overview("week").contains("Transiting Mercury"))
        assertTrue(overview("week").contains("Transiting Venus"))
        assertTrue(overview("month").contains("transiting Sun"))
        assertTrue(overview("year").contains("transiting Jupiter"))
        assertTrue(overview("year").contains("Transiting Saturn"))
        assertNotEquals(read("today").text(), read("week").text())
        assertNotEquals(read("today").scores, read("week").scores)
    }

    @Test
    fun yearGuidanceNamesTheSadeSatiPhase() {
        // Saturn in Pisces is the 2nd from an Aquarius Moon: the setting phase.
        assertTrue(read("year").sections.last().paragraphs.any { it.contains("the setting (final) phase") })
        val peak = transit.copy(saturnSignIndex = 10)
        assertTrue(read("year", tc = peak).sections.last().paragraphs.any { it.contains("the peak phase") })
        val outside = transit.copy(saturnSignIndex = 0)
        assertFalse(read("year", tc = outside).text().contains("which places you in"))
        assertFalse(read("today").text().contains("which places you in"))
    }

    @Test
    fun withoutTransitsHoroscopesStillScoreFromNatalAndDasha() {
        val r = read("today", tc = null)
        assertEquals(6, r.sections.size)
        assertEquals(5, r.scores.size)
        r.scores.forEach { assertTrue(it.score in 5..95) }
        assertTrue(r.text().contains("Aquarius Moon"))
    }

    @Test
    fun everyLanguageFillsEveryTemplate() {
        val problems = mutableListOf<String>()
        for (lang in languages) for (t in allTopics) for (tc in listOf(transit, null)) {
            val r = read(t, lang, tc = tc)
            val texts = listOf(r.title, r.text()) + r.sections.mapNotNull { it.why } + r.scores.map { it.why }
            if (texts.any { '{' in it || '}' in it }) problems += "$lang/$t/${tc != null}: unfilled placeholder"
            if (r.scores.any { it.why.isBlank() }) problems += "$lang/$t: blank why"
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun localizedReadingsKeepTheSameScores() {
        val en = read("week").scores.map { it.area to it.score }
        for (lang in languages) {
            val r = read("week", lang)
            assertEquals(lang, en, r.scores.map { it.area to it.score })
            assertNotNull(r.lucky)
        }
    }
}
