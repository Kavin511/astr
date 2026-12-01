package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * [LifePlanner] on the reference chart (Simha lagna, Makara Moon, Dhanishta),
 * whose 2027–2031 windows were checked by hand against pyswisseph 2.10.
 */
class LifePlannerTest {

    private val eph = SwissEphemeris()
    private val chart = KundliEngine(eph).computeChart(
        BirthInput(2000, 11, 5, 1, 12, 0, "Asia/Kolkata", 11.272750, 77.410740, "Ref"),
    )
    private val place = Place(11.272750, 77.410740)
    private val from = LocalDate.of(2026, 12, 1)
    private val days = 365 * 5
    private val zone = ZoneId.of(place.tz)
    private val calendar = Muhurta.calendar(eph, chart, place, from, days)
    private val spans = SlowSky.spans(eph, TimeWindow(from.atStartOfDay(zone).toInstant(), from.plusDays(days.toLong()).atStartOfDay(zone).toInstant()))

    private fun plan(kind: GoalKind) = LifePlanner.plan(eph, chart, place, kind, from, days, spans = spans, scores = calendar)

    private fun tierOn(p: GoalPlan, date: String): Tier? {
        val t = LocalDate.parse(date).atTime(12, 0).atZone(zone).toInstant()
        return p.windows.firstOrNull { t in it.window }?.tier
    }

    @Test
    fun marriageWindowsFollowGuruBalamAndSaturnStepBack() {
        val p = plan(GoalKind.MARRIAGE)
        assertEquals("Thai 2028: Saturn back in Meena, Jupiter 9th", Tier.STRONG, tierOn(p, "2028-01-20"))
        assertFalse("Jupiter 8th from the Moon in Aug 2027", tierOn(p, "2027-08-01") in setOf(Tier.STRONG, Tier.GOOD))
    }

    @Test
    fun homeAvoidsSaturnFourthFromMoon() {
        val p = plan(GoalKind.PROPERTY)
        assertFalse("Saturn in Mesha, 4th from Makara", tierOn(p, "2028-06-01") in setOf(Tier.STRONG, Tier.GOOD))
        assertTrue("Apr–Jun 2027 is open", tierOn(p, "2027-05-01") in setOf(Tier.STRONG, Tier.GOOD))
    }

    @Test
    fun bestDaysAreUnblockedFittingAndInsideTheirWindow() {
        for (kind in GoalKind.entries.filter { it.purpose != null }) {
            val p = plan(kind)
            assertTrue("$kind has a strong or good window", p.windows.any { it.tier != Tier.CAUTION })
            for (w in p.windows) {
                if (w.tier == Tier.CAUTION) assertTrue(w.bestDays.isEmpty())
                assertEquals(w.bestDays.sortedBy { it.facts.date }, w.bestDays)
                for (d in w.bestDays) {
                    assertTrue(d.facts.sunrise in w.window)
                    assertFalse(d.blocked)
                    assertTrue(LifePlanner.dayFits(kind, d))
                    assertTrue(d.scores.getValue(kind.purpose!!)!! >= LifePlanner.MIN_DAY_SCORE)
                }
            }
            for ((a, b) in p.windows.zipWithNext()) assertFalse("$kind windows overlap", a.window.overlaps(b.window))
        }
    }

    @Test
    fun lazyScoringMatchesTheSharedCalendar() {
        for (kind in listOf(GoalKind.MARRIAGE, GoalKind.JOB_SWITCH)) {
            val shared = plan(kind)
            val lazy = LifePlanner.plan(eph, chart, place, kind, from, days, spans = spans)
            assertEquals(shared.windows.map { it.window to it.bestDays.map { d -> d.facts.date } },
                lazy.windows.map { it.window to it.bestDays.map { d -> d.facts.date } })
        }
    }

    @Test
    fun customGoalsHaveNoTiming() {
        assertTrue(plan(GoalKind.CUSTOM).windows.isEmpty())
    }
}
