package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** [LifeTimeline] on the reference chart (Simha lagna, Makara Moon, Dhanishta). */
class LifeTimelineTest {

    private val eph = SwissEphemeris()
    private val chart = KundliEngine(eph).computeChart(
        BirthInput(2000, 11, 5, 1, 12, 0, "Asia/Kolkata", 11.272750, 77.410740, "Ref"),
    )
    private val place = Place(11.272750, 77.410740)
    private val zone = ZoneId.of(place.tz)
    private val dasha = VimshottariDasha.compute(chart, null)

    @Test
    fun monthsCarryThePratyantarInForceOnThe15th() {
        val y = LifeTimeline.year(eph, chart, dasha, 2028, zone)
        assertEquals(12, y.months.size)
        y.months.forEach { m ->
            val at = m.month.atDay(15).atTime(12, 0).atZone(zone).toInstant()
            val want = DashaTimeline.within(dasha, TimeWindow(at, at.plusSeconds(1)), 3).first { it.level == 3 }.lords
            assertEquals(m.month.toString(), want, m.lords)
        }
    }

    @Test
    fun thai2028IsWarmerForLoveThanAugust2027() {
        val jan28 = LifeTimeline.year(eph, chart, dasha, 2028, zone).months.first { it.month == YearMonth.of(2028, 1) }
        val aug27 = LifeTimeline.year(eph, chart, dasha, 2027, zone).months.first { it.month == YearMonth.of(2027, 8) }
        assertEquals("Saturn back in Meena, 3rd from Makara", 3, jan28.saturnHouse)
        assertEquals("Jupiter 8th from the Moon", 8, aug27.jupiterHouse)
        assertTrue("${jan28.tones} vs ${aug27.tones}", jan28.tones.getValue(TimelineArea.LOVE) > aug27.tones.getValue(TimelineArea.LOVE))
    }

    @Test
    fun events2027HaveSaturnsStepBackAndMercuryRetrogrades() {
        val ev = LifeTimeline.events(eph, dasha, 2027, place)
        val saturn = ev.filterIsInstance<TimelineEvent.Ingress>().filter { it.body == Body.SATURN }
        assertTrue(saturn.any { it.sign == 11 && it.retrograde })
        assertTrue(saturn.any { it.sign == 0 && !it.retrograde })
        assertTrue(ev.filterIsInstance<TimelineEvent.Retrograde>().size in 2..4)
        assertTrue(ev.zipWithNext().all { (a, b) -> !a.at.isAfter(b.at) })
    }

    @Test
    fun antarOfItsOwnMahaIsFriendlyAndInTheFirstFromIt() {
        val f = LifeTimeline.antar(eph, chart, "Saturn", "Saturn", TimeWindow(LocalDate.of(2020, 1, 1).atStartOfDay(zone).toInstant(), LocalDate.of(2023, 1, 1).atStartOfDay(zone).toInstant()))
        assertEquals(1, f.fromMaha)
        assertEquals(Relation.FRIEND, f.relation)
        assertEquals(LifeTimeline.owns(chart, "Saturn"), f.owns)
        assertTrue(f.verdict in -2..2)
    }

    @Test
    fun antarSixEightOrTwelveFromTheMahaLordIsMarkedDown() {
        val lords = listOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn", "Rahu", "Ketu")
        val w = TimeWindow(LocalDate.of(2030, 1, 1).atStartOfDay(zone).toInstant(), LocalDate.of(2031, 1, 1).atStartOfDay(zone).toInstant())
        for (m in lords) for (a in lords) {
            val f = LifeTimeline.antar(eph, chart, m, a, w)
            if (f.fromMaha in setOf(6, 8, 12) && f.relation != Relation.FRIEND) assertTrue("$m/$a ${f.verdict}", f.verdict <= 0)
        }
    }

    @Test
    fun lifeRunsFromBirthToTheLastMaha() {
        val life = DashaTimeline.life(dasha)
        assertEquals(DashaTimeline.within(dasha, life, 1).first().window.start, life.start)
        assertTrue(life.end.isAfter(life.start.plusSeconds(100L * 365 * 86400)))
    }

    @Test
    fun dignityFollowsTheExaltationTable() {
        fun p(name: String, sign: Int) = chart.planet(name).copy(signIndex = sign)
        assertEquals(Dignity.EXALTED, LifeTimeline.dignity(p("Jupiter", 3)))
        assertEquals(Dignity.DEBILITATED, LifeTimeline.dignity(p("Jupiter", 9)))
        assertEquals(Dignity.OWN, LifeTimeline.dignity(p("Saturn", 10)))
        assertEquals(Dignity.NEUTRAL, LifeTimeline.dignity(p("Rahu", 2)))
    }
}
