package com.astroveda.app.notif

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** When the trial-ending reminder fires: 48 hours before the first charge, never in the past. */
class TrialReminderTest {

    private val now = Instant.parse("2026-11-03T04:30:00Z")

    @Test
    fun sevenDayTrialRemindsAfterFiveDays() {
        assertEquals(Duration.ofDays(5), trialReminderDelay(now, now.plus(Duration.ofDays(7))))
    }

    @Test
    fun threeDayTrialRemindsAfterOneDay() {
        assertEquals(Duration.ofDays(1), trialReminderDelay(now, now.plus(Duration.ofDays(3))))
    }

    @Test
    fun reminderMomentAlreadyReachedOrPassedIsSkipped() {
        assertNull(trialReminderDelay(now, now.plus(Duration.ofHours(48))))
        assertNull(trialReminderDelay(now, now.plus(Duration.ofHours(47))))
        assertNull(trialReminderDelay(now, now.minus(Duration.ofDays(1))))
    }
}
