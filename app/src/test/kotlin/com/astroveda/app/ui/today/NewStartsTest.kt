package com.astroveda.app.ui.today

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.core.Band
import com.astroveda.core.BirthInput
import com.astroveda.core.ChartConfig
import com.astroveda.core.DailyLucky
import com.astroveda.core.DayFacts
import com.astroveda.core.DayFactor
import com.astroveda.core.DayFactorKind
import com.astroveda.core.DayOutlook
import com.astroveda.core.DayScore
import com.astroveda.core.KundliEngine
import com.astroveda.core.LifeArea
import com.astroveda.core.Muhurta
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.TimeWindow
import com.astroveda.core.VedicInterpreter
import com.astroveda.core.heldFor
import com.astroveda.core.phrasesFor
import com.astroveda.core.scorePhrasesFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class NewStartsTest {

    private val chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(1990, 1, 1, 6, 30, 0, "Asia/Kolkata", 12.9716, 77.5946, "Test"),
    )

    private fun day(tithi: Int) = Muhurta.score(
        DayFacts(
            date = LocalDate.of(2027, 1, 2), sunrise = Instant.EPOCH, sunset = Instant.EPOCH,
            rahuKaal = TimeWindow(Instant.EPOCH, Instant.EPOCH), vara = 3, tithi = tithi, nakshatra = 3, yoga = 1,
            karanaType = 1, moonSign = 2, sunSign = 0, jupiterSign = 4, saturnSign = 2, rahuSign = 2,
            mercuryRetro = false, marsRetro = false, jupiterCombust = false, venusCombust = false,
        ),
        natalMoonSign = 0,
        birthNakshatra = 0,
    )

    private val blocked = day(29)
    private val suitable = day(1)

    private fun outlook(moonHouse: Int) = DayOutlook(
        "Mercury",
        listOf(DayScore(Instant.EPOCH, 80, Band.FAVOURABLE, moonHouse, emptyList(), DayFactor(DayFactorKind.TARABALA, 10, tara = 2))),
        DailyLucky("green", "Mercury", 5, "Mercury", emptyList()),
    )

    @Test
    fun aBlockedDayRecommendsNoStartOnTheCardOrInTheSummary() {
        assertTrue(blocked.blocked)
        val natalMoon = chart.planet("Moon").signIndex
        for (lang in Language.entries) {
            val t = TodayText.forLanguage(lang)
            val p = phrasesFor(lang.code)
            val bandLines = scorePhrasesFor(lang.code).bandLine.getValue(LifeArea.OVERALL)
            assertEquals(lang.code, t.today, t.goodForHeading(blocked))
            for (house in listOf(1, 3)) {
                val score = outlook(house).heldFor(blocked).at(Instant.EPOCH)
                assertEquals(lang.code, 80, score.score)
                assertEquals(lang.code, Band.MIXED, score.band)
                assertEquals(lang.code, t.tipMixed, t.tip(score, p))

                val transit = VedicInterpreter.TransitContext(
                    saturnSignIndex = 11, jupiterSignIndex = 4, sunSignIndex = 6,
                    moonSignIndex = (natalMoon + house - 1) % 12,
                )
                val overview = VedicInterpreter.interpret(
                    chart, "today", transit, 36, lang.code, Instant.parse("2027-01-02T03:30:00Z"),
                    t.overall(score, p, "Mars"), score.newStarts,
                ).sections.first().paragraphs
                assertTrue(lang.code, bandLines.getValue(Band.MIXED) in overview)
                assertFalse(lang.code, bandLines.getValue(Band.FAVOURABLE) in overview)
                assertFalse(lang.code, p.transitHouse[house - 1] in overview)
            }
        }
    }

    @Test
    fun aSuitableDayKeepsThePositiveTitleAndAdvice() {
        assertFalse(suitable.blocked)
        for (lang in Language.entries) {
            val t = TodayText.forLanguage(lang)
            val p = phrasesFor(lang.code)
            assertEquals(lang.code, t.goodForTitle, t.goodForHeading(suitable))
            val score = outlook(1).heldFor(suitable).at(Instant.EPOCH)
            assertEquals(lang.code, Band.FAVOURABLE, score.band)
            assertEquals(lang.code, "${t.tipFavourable} ${p.transitHouse[0]}", t.tip(score, p))
        }
    }
}
