package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class BirthTimeTest {

    private val eph = SwissEphemeris()
    private val engine = KundliEngine(eph)
    private val place = Place(13.0827, 80.2707)
    private val zone = ZoneId.of("Asia/Kolkata")

    private fun chartAt(jd: Double): Chart {
        val t = PanchangEngine.instant(jd).atZone(zone)
        return engine.computeChart(BirthInput(t.year, t.monthValue, t.dayOfMonth, t.hour, t.minute, t.second, "Asia/Kolkata", place.lat, place.lon))
    }

    private val day = eph.julianDayUt(java.time.LocalDate.of(2001, 3, 10).atStartOfDay(zone).toInstant())

    @Test
    fun lagnaThreeMinutesAfterAChangeIsFlaggedAsEarlier() {
        val change = MuhurtaHours.lagnaChanges(eph, day, day + 1, place)[2].first
        val edges = engine.birthTimeEdges(chartAt(change + 3.2 / 1440))
        val lagna = edges.single { it.kind == EdgeKind.LAGNA }
        assertTrue(lagna.earlier)
        assertEquals(4, lagna.minutes)
    }

    @Test
    fun lagnaMidSignIsNotFlagged() {
        val c = MuhurtaHours.lagnaChanges(eph, day, day + 1, place)
        val mid = (c[2].first + c[3].first) / 2
        assertTrue(engine.birthTimeEdges(chartAt(mid)).none { it.kind == EdgeKind.LAGNA })
    }

    @Test
    fun moonJustBeforeANakshatraChangeIsFlaggedAsLater() {
        val arc = 360.0 / 27
        fun star(jd: Double) = (Derivation.norm360(eph.bodySidereal(jd, Body.MOON).longitude) / arc).toInt()
        var lo = day
        var hi = day + 1.2
        while (star(hi) == star(lo)) hi += 0.5
        while (hi - lo > 1.0 / 86400) { val m = (lo + hi) / 2; if (star(m) == star(lo)) lo = m else hi = m }
        val edge = engine.birthTimeEdges(chartAt(hi - 12.5 / 1440)).single { it.kind == EdgeKind.MOON_NAKSHATRA }
        assertEquals(false, edge.earlier)
        assertTrue("${edge.minutes}", edge.minutes in 12..14)
    }
}
