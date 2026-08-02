package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The daily-reading streak transition rules. */
class StreakLogicTest {

    private val today = 20_000L  // arbitrary epoch-day

    @Test
    fun firstEverVisitStartsAtOne() {
        assertEquals(1, StreakLogic.onVisit(StreakLogic.UNSET, 0, today))
    }

    @Test
    fun consecutiveDayIncrements() {
        assertEquals(6, StreakLogic.onVisit(today - 1, 5, today))
    }

    @Test
    fun sameDayIsUnchanged() {
        assertEquals(5, StreakLogic.onVisit(today, 5, today))
    }

    @Test
    fun gapResetsToOne() {
        assertEquals(1, StreakLogic.onVisit(today - 2, 5, today))
        assertEquals(1, StreakLogic.onVisit(today - 10, 42, today))
    }

    @Test
    fun lapseDetection() {
        assertFalse("today is not lapsed", StreakLogic.hasLapsed(today, today))
        assertFalse("yesterday is not lapsed", StreakLogic.hasLapsed(today - 1, today))
        assertTrue("two days ago has lapsed", StreakLogic.hasLapsed(today - 2, today))
        assertFalse("unset never lapses", StreakLogic.hasLapsed(StreakLogic.UNSET, today))
    }
}
