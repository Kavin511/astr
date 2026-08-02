package com.astroveda.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Graha drishti on the reference chart (Leo lagna; Saturn in the 10th, Venus in
 * the 4th). Saturn's 10th-house special aspect must reach the 7th; Venus's 7th
 * aspect must reach the 10th.
 */
class AspectsTest {

    private val chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(2000, 11, 5, 1, 12, 0, "Asia/Kolkata", 11.272750, 77.410740, "Ref"),
    )

    @Test
    fun saturnTenthAspectReachesSeventh() {
        val on7 = Aspects.toHouse(chart, 7).map { it.planet }
        assertTrue("Saturn (in 10th) aspects the 7th", on7.contains("Saturn"))
    }

    @Test
    fun venusSeventhAspectReachesTenth() {
        val on10 = Aspects.toHouse(chart, 10)
        assertTrue("Venus (in 4th) aspects the 10th", on10.any { it.planet == "Venus" && it.benefic })
    }

    @Test
    fun nodesAreNotCountedAsAspecting() {
        (1..12).forEach { h ->
            val names = Aspects.toHouse(chart, h).map { it.planet }
            assertFalse("Rahu should not aspect house $h", names.contains("Rahu"))
            assertFalse("Ketu should not aspect house $h", names.contains("Ketu"))
        }
    }

    @Test
    fun marriageReadingReflectsAspect() {
        val text = VedicInterpreter.interpret(chart, "marriage").text()
        assertTrue("marriage should mention drishti/aspect", text.contains("aspect") || text.contains("drishti"))
    }
}
