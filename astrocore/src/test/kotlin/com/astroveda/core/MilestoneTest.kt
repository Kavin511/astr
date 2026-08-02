package com.astroveda.core

import org.junit.Assert.assertTrue
import org.junit.Test

/** Age-milestone brackets, incl. the Jupiter-return ±1yr window (regression). */
class MilestoneTest {

    private val chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(2000, 11, 5, 1, 12, 0, "Asia/Kolkata", 11.272750, 77.410740, "Ref"),
    )

    private fun personalityAt(age: Int) = VedicInterpreter.interpret(chart, "personality", ageYears = age).text()

    @Test
    fun jupiterReturnFiresTheYearAfterEachReturn() {
        // age % 12 == 1 (e.g. 13, 25, 37) is inside the Jupiter-return window.
        for (age in listOf(13, 25, 37)) {
            assertTrue("Jupiter return expected at age $age", personalityAt(age).contains("Jupiter return"))
        }
    }

    @Test
    fun saturnReturnTakesPrecedenceInItsWindow() {
        assertTrue("Saturn return expected at 29", personalityAt(29).contains("Saturn return"))
    }
}
