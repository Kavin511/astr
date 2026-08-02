package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [Yogas] detection must be deterministic and match hand-verified expectations
 * for a known chart. Reference: 5 Nov 2000, 01:12 IST, 11.27275N 77.41074E —
 * Leo lagna, Sun debilitated in Libra with Venus angular (Neecha Bhanga),
 * Sun+Mercury in Libra (Budha-Aditya).
 */
class YogasTest {

    private val chart: Chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(
            year = 2000, month = 11, day = 5, hour = 1, minute = 12, second = 0,
            tz = "Asia/Kolkata", lat = 11.272750, lon = 77.410740, name = "Ref",
        ),
    )

    private fun keys() = Yogas.detect(chart).map { it.key }

    @Test
    fun detectionIsDeterministic() {
        assertEquals(Yogas.detect(chart).map { it.key }, Yogas.detect(chart).map { it.key })
    }

    @Test
    fun budhaAdityaWhenSunAndMercuryShareSign() {
        val sun = chart.planet("Sun"); val mercury = chart.planet("Mercury")
        assertEquals("test-chart precondition", sun.signIndex, mercury.signIndex)
        assertTrue("Budha-Aditya expected", keys().contains("budhaAditya"))
    }

    @Test
    fun neechaBhangaCancelsDebilitatedSun() {
        // Sun debilitated in Libra; dispositor Venus in a kendra (4th) cancels it.
        assertTrue("Sun should be in Libra (debilitation)", chart.planet("Sun").signIndex == 6)
        assertTrue("Neecha Bhanga expected for Sun", Yogas.hasNeechaBhanga(chart, "Sun"))
        assertTrue("neechaBhanga yoga expected", keys().contains("neechaBhanga"))
    }

    @Test
    fun gajaKesariAbsentWhenJupiterNotAngularToMoon() {
        // Jupiter is 5th from the Moon in this chart — not a kendra.
        assertFalse("Gaja Kesari should be absent", keys().contains("gajaKesari"))
    }

    @Test
    fun personalityReadingSurfacesYogas() {
        val text = VedicInterpreter.interpret(chart, "personality").text()
        assertTrue("personality should mention a yoga", text.contains("Yoga"))
    }
}
