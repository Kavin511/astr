package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StepBackTest {

    private val eph = SwissEphemeris()
    private fun at(d: String) = LocalDate.parse(d).atStartOfDay().toInstant(ZoneOffset.UTC)

    @Test
    fun saturnStepsBackIntoMeenaFromLate2027() {
        val s = TransitSearch.stepBacks(eph, Body.SATURN, TimeWindow(at("2026-12-01"), at("2031-12-01")))
        val meena = s.single { it.sign == 11 }
        assertTrue(meena.window.start in TimeWindow(at("2027-09-01"), at("2027-11-30")))
        assertTrue(meena.window.end in TimeWindow(at("2028-01-15"), at("2028-03-31")))
    }

    @Test
    fun aStepBackUnderWayAtTheStartKeepsItsRealDates() {
        val s = TransitSearch.stepBacks(eph, Body.SATURN, TimeWindow(at("2027-12-01"), at("2028-01-01")))
        val meena = s.single()
        assertTrue(meena.window.start.isBefore(at("2027-12-01")))
        assertTrue(meena.window.end.isAfter(at("2028-01-01")))
    }

    @Test
    fun everyStepBackIsAnIntervalBetweenIngresses() {
        val range = TimeWindow(at("2026-12-01"), at("2031-12-01"))
        val all = TransitSearch.ingresses(eph, Body.JUPITER, range)
        val back = TransitSearch.stepBacks(eph, Body.JUPITER, range)
        assertEquals(all.count { it.retrograde }, back.size)
        back.forEach { assertTrue(it.window.start.isBefore(it.window.end)) }
    }
}
