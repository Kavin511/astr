package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoruthamStarOnlyTest {

    private val engine = KundliEngine(SwissEphemeris(ChartConfig()))

    private fun chart(year: Int, month: Int, day: Int, hour: Int) =
        engine.computeChart(BirthInput(year, month, day, hour, 0, 0, "Asia/Kolkata", 13.08, 80.27, "T"))

    @Test
    fun moonSignOfAChartIsOneOfTheSignsOfItsStar() {
        for (year in 1980..2005) {
            val moon = chart(year, 1 + year % 12, 1 + year % 27, year % 24).planet("Moon")
            assertTrue(moon.signIndex in PoruthamMatch.signsOf(moon.nakshatraIndex))
        }
    }

    @Test
    fun everyStarHasOneOrTwoSignsAndTheyCoverAllTwelve() {
        for (n in 0 until 27) {
            assertTrue(PoruthamMatch.signsOf(n).size in 1..2)
        }
        assertEquals(listOf(0), PoruthamMatch.signsOf(0))
        assertEquals(listOf(0, 1), PoruthamMatch.signsOf(2))
        assertEquals(listOf(11), PoruthamMatch.signsOf(26))
        assertEquals((0 until 12).toList(), (0 until 27).flatMap { PoruthamMatch.signsOf(it) }.distinct().sorted())
    }
}
