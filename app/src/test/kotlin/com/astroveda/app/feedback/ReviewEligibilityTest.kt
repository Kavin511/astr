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
        readingSessions: Int = 2,
        lastAskedAtMillis: Long = ReviewEligibility.NEVER,
        nowMillis: Long = now,
        preview: Boolean = false,
        paywallDismissed: Boolean = false,
        error: Boolean = false,
    ) = ReviewEligibility.isEligible(
        streakDays, readingSessions, lastAskedAtMillis, nowMillis, preview, paywallDismissed, error,
    )

    @Test
    fun aThreeDayStreakAfterTheFirstReadingSessionIsEligibleWhenNeverAsked() {
        assertTrue(eligible())
        assertTrue(eligible(streakDays = 40, readingSessions = 300))
    }

    @Test
    fun aStreakShorterThanThreeDaysIsNot() {
        assertFalse(eligible(streakDays = 0))
        assertFalse(eligible(streakDays = 2))
    }

    @Test
    fun theFirstReadingSessionNeverAsks() {
        assertFalse(eligible(readingSessions = 1))
        assertFalse(eligible(readingSessions = 0))
    }

    @Test
    fun aPreviewReadingNeverAsks() {
        assertFalse(eligible(preview = true))
    }

    @Test
    fun aSessionWithADismissedPaywallNeverAsks() {
        assertFalse(eligible(paywallDismissed = true))
        assertFalse(eligible(streakDays = 40, readingSessions = 300, paywallDismissed = true))
    }

    @Test
    fun aSessionThatShowedAnErrorNeverAsks() {
        assertFalse(eligible(error = true))
        assertFalse(eligible(streakDays = 40, readingSessions = 300, error = true))
        assertFalse(eligible(paywallDismissed = true, error = true))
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

    private fun eligibleAfterPdf(
        lastAskedAtMillis: Long = ReviewEligibility.NEVER,
        paywallDismissed: Boolean = false,
        error: Boolean = false,
    ) = ReviewEligibility.isEligibleAfterPdf(lastAskedAtMillis, now, paywallDismissed, error)

    @Test
    fun aDeliveredPdfAsksAtMostOncePerThirtyDays() {
        assertTrue(eligibleAfterPdf())
        assertFalse(eligibleAfterPdf(lastAskedAtMillis = now))
        assertFalse(eligibleAfterPdf(lastAskedAtMillis = now - 30 * day + 1))
        assertTrue(eligibleAfterPdf(lastAskedAtMillis = now - 30 * day))
        assertFalse(eligibleAfterPdf(lastAskedAtMillis = now + day))
    }

    @Test
    fun aDeliveredPdfNeverAsksAfterADismissedPaywallOrAnError() {
        assertFalse(eligibleAfterPdf(paywallDismissed = true))
        assertFalse(eligibleAfterPdf(error = true))
    }
}
