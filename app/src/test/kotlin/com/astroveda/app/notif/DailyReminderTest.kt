package com.astroveda.app.notif

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

/** The daily-reminder next-fire delay computation. */
class DailyReminderTest {

    @Test
    fun laterToday() {
        val now = LocalDateTime.of(2026, 1, 1, 8, 0)
        assertEquals(Duration.ofHours(1).toMillis(), nextReminderDelayMillis(now, 9, 0))
    }

    @Test
    fun alreadyPassedRollsToTomorrow() {
        val now = LocalDateTime.of(2026, 1, 1, 8, 0)
        // 7:00 today has passed -> 23h until 7:00 tomorrow.
        assertEquals(Duration.ofHours(23).toMillis(), nextReminderDelayMillis(now, 7, 0))
    }

    @Test
    fun exactlyNowRollsToTomorrow() {
        val now = LocalDateTime.of(2026, 1, 1, 9, 0)
        // Not strictly after now -> next day.
        assertEquals(Duration.ofDays(1).toMillis(), nextReminderDelayMillis(now, 9, 0))
    }
}
