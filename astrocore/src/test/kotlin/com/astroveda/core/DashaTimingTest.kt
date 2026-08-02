package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Peak antardasha sub-windows must appear in timed topics and stay in-range. */
class DashaTimingTest {

    private val chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(2000, 11, 5, 1, 12, 0, "Asia/Kolkata", 11.272750, 77.410740, "Ref"),
    )

    @Test
    fun antarsOfCoversFullMaha() {
        val maha = VimshottariDasha.compute(chart).mahaDashas.first()
        val antars = VimshottariDasha.antarsOf(maha)
        assertEquals("nine bhuktis per maha", 9, antars.size)
        assertEquals("first bhukti is the maha lord", maha.lord, antars.first().lord)
        val sum = antars.sumOf { it.years }
        assertEquals("bhuktis sum to the maha length", maha.years, sum, 1e-6)
    }

    @Test
    fun timedTopicsNameAPeakSubWindow() {
        for (topic in listOf("career", "marriage", "wealth")) {
            val text = VedicInterpreter.interpret(chart, topic, ageYears = 25).text()
            assertTrue("$topic should name a peak sub-period", text.contains("sub-period"))
        }
    }
}
