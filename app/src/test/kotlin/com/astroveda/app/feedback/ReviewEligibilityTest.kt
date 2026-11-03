package com.astroveda.app.feedback

import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewEligibilityTest {

    private val now = 1_800_000_000_000L
    private val day = TimeUnit.DAYS.toMillis(1)

    private fun eligible(
        streakDays: Int = 3,
        launches: Int = 2,
        lastAskedAtMillis: Long = ReviewEligibility.NEVER,
        nowMillis: Long = now,
        preview: Boolean = false,
    ) = ReviewEligibility.isEligible(streakDays, launches, lastAskedAtMillis, nowMillis, preview)

    @Test
    fun aThreeDayStreakAfterTheFirstLaunchIsEligibleWhenNeverAsked() {
        assertTrue(eligible())
        assertTrue(eligible(streakDays = 40, launches = 300))
    }

    @Test
    fun aStreakShorterThanThreeDaysIsNot() {
        assertFalse(eligible(streakDays = 0))
        assertFalse(eligible(streakDays = 2))
    }

    @Test
    fun theFirstLaunchNeverAsks() {
        assertFalse(eligible(launches = 1))
        assertFalse(eligible(launches = 0))
    }

    @Test
    fun aPreviewReadingNeverAsks() {
        assertFalse(eligible(preview = true))
    }

    @Test
    fun asksAtMostOncePerNinetyDays() {
        assertFalse(eligible(lastAskedAtMillis = now))
        assertFalse(eligible(lastAskedAtMillis = now - 89 * day))
        assertFalse(eligible(lastAskedAtMillis = now - 90 * day + 1))
        assertTrue(eligible(lastAskedAtMillis = now - 90 * day))
        assertTrue(eligible(lastAskedAtMillis = now - 400 * day))
    }

    @Test
    fun aClockThatMovedBackwardsDoesNotAsk() {
        assertFalse(eligible(lastAskedAtMillis = now + day))
    }
}
