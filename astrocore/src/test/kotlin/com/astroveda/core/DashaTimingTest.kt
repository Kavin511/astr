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
        val maha = VimshottariDasha.compute(chart).mahaDashas[1]
        val antars = VimshottariDasha.antarsOf(maha)
        assertEquals("nine bhuktis per maha", 9, antars.size)
        assertEquals("first bhukti is the maha lord", maha.lord, antars.first().lord)
        val sum = antars.sumOf { it.years }
        assertEquals("bhuktis sum to the maha length", maha.years, sum, 1e-6)
    }

    @Test
    fun birthMahaBhuktisAreCutAtBirth() {
        val maha = VimshottariDasha.compute(moonLongitude = 6.6667, birthInstant = java.time.Instant.parse("2024-01-01T00:00:00Z")).mahaDashas.first()
        val antars = VimshottariDasha.antarsOf(maha)
        assertEquals("Ketu", maha.lord)
        assertEquals("born into Ketu-Rahu", "Rahu", antars.first().lord)
        assertEquals("starts at birth", maha.startDate, antars.first().startDate)
        assertEquals("ends with the maha", maha.endDate, antars.last().endDate)
        assertEquals("bhuktis sum to the balance", maha.years, antars.sumOf { it.years }, 1e-6)
    }

    @Test
    fun timedTopicsNameAPeakSubWindow() {
        for (topic in listOf("career", "marriage", "wealth")) {
            val text = VedicInterpreter.interpret(chart, topic, ageYears = 25).text()
            assertTrue("$topic should name a peak sub-period", text.contains("sub-period"))
        }
    }
}
