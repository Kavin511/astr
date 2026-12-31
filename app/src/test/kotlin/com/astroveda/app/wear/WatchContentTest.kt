package com.astroveda.app.wear

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.data.City
import com.astroveda.app.ui.today.TodayText
import com.astroveda.app.ui.today.why
import com.astroveda.core.BirthInput
import com.astroveda.core.ChartConfig
import com.astroveda.core.ChartInsights
import com.astroveda.core.KundliEngine
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.phrasesFor
import com.astroveda.wearlink.WearLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class WatchContentTest {
    private val chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(
            year = 2000, month = 11, day = 5, hour = 1, minute = 12, second = 0,
            tz = "Asia/Kolkata", lat = 11.272750, lon = 77.410740, name = "Asha",
        ),
    )
    private val city = City("Chennai", 13.0827, 80.2707, state = "Tamil Nadu")
    private val start = LocalDate.of(2026, 12, 31)
    private val days = computeDays(chart, ChartConfig(), city, start)

    @Test fun coversYesterdayTodayAndTheNextSevenDays() {
        val w = watchToday(Language.ENGLISH, true, city, chart, days)
        assertEquals(WearLink.DAYS, w.days.size)
        assertEquals((0L until 9L).map { start.plusDays(it).toString() }, w.days.map { it.date })
        assertEquals("Asia/Kolkata", w.zone)
        assertEquals("Chennai", w.city)
    }

    @Test fun scoresAndReasonsAreTheTodayScreens() {
        val w = watchToday(Language.ENGLISH, true, city, chart, days)
        val t = TodayText.forLanguage(Language.ENGLISH)
        val lord = ChartInsights.signLord(chart.planet("Moon").signIndex)
        days.zip(w.days).forEach { (computed, sent) ->
            val outlook = computed.second
            assertEquals(outlook.segments.map { it.score }, sent.scores.map { it.score })
            assertEquals(outlook.segments.map { it.from.toEpochMilli() }, sent.scores.map { it.from })
            assertEquals(outlook.segments.map { t.why(it.why, phrasesFor("en"), lord) }, sent.scores.map { it.why })
            val noon = computed.first.sunrise.plusSeconds(6 * 3600)
            assertEquals(outlook.at(noon).score, sent.scoreAt(noon).score)
        }
    }

    @Test fun rahuKaalAndTermsCarryTheirTimes() {
        val w = watchToday(Language.ENGLISH, true, city, chart, days)
        val (p, _) = days[0]
        val d = w.days[0]
        assertEquals(p.rahuKaal.start.toEpochMilli(), d.rahuStart)
        assertEquals(p.rahuKaal.end.toEpochMilli(), d.rahuEnd)
        assertTrue(d.rahuKaal, Regex("""\d\d:\d\d – \d\d:\d\d""").matches(d.rahuKaal))
        assertEquals(p.tithis.size, d.tithis.size)
        d.tithis.zip(p.tithis).forEach { (sent, span) ->
            assertEquals(span.end.isBefore(p.nextSunrise), sent.upto.startsWith("upto "))
        }
    }

    @Test fun wordedInTheChosenLanguage() {
        val w = watchToday(Language.HINDI, false, city, chart, days)
        val hi = TodayText.forLanguage(Language.HINDI)
        assertEquals(hi.rahuKaal, w.labels.rahuKaal)
        assertEquals(hi.dayScoreTitle, w.labels.yourDay)
        assertTrue(w.days[0].title, w.days[0].title.startsWith(hi.varaNames[start.dayOfWeek.value % 7]))
        assertTrue(w.days.all { d -> d.scores.all { it.bandName in listOf(hi.bandFavourable, hi.bandMixed, hi.bandCareful) } })
    }

    @Test fun survivesTheTrip() {
        val w = watchToday(Language.TAMIL, true, city, chart, days)
        assertEquals(w, WearLink.decode(WearLink.encode(w)))
        assertTrue(WearLink.encode(w).size < 100_000)
        assertEquals(w.days[0], w.dayAt(Instant.parse("2026-12-31T06:30:00Z")))
        val beforeSunrise = days[1].first.sunrise.minusSeconds(60)
        val inForce = days.flatMap { it.first.tithis }.first { !beforeSunrise.isBefore(it.start) && beforeSunrise.isBefore(it.end) }
        assertEquals(inForce.end.toEpochMilli(), w.tithiAt(beforeSunrise)?.end)
    }
}
