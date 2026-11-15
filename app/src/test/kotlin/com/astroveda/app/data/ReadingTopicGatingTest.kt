package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Topic gating table — the single source of truth consumed by every reading
 * surface (Home card, Readings tab, Kundli Predictions tab, deep-link).
 * Locks this in so we can't silently flip a free topic to premium (or vice
 * versa) without also flipping the test.
 */
class ReadingTopicGatingTest {

    @Test
    fun onlyTodayWeekAndPersonalityAreFree() {
        val free = ReadingTopic.entries.filter { !it.isPremium }.toSet()
        assertEquals(setOf(ReadingTopic.TODAY, ReadingTopic.WEEK, ReadingTopic.PERSONALITY), free)
    }

    @Test
    fun todayIsFree() {
        assertFalse(ReadingTopic.TODAY.isPremium)
    }

    @Test
    fun personalityIsFree() {
        assertFalse(ReadingTopic.PERSONALITY.isPremium)
    }

    @Test
    fun everyOtherTopicIsPremium() {
        val premium = ReadingTopic.entries
            .filter { it != ReadingTopic.TODAY && it != ReadingTopic.WEEK && it != ReadingTopic.PERSONALITY }
        premium.forEach { topic ->
            assertTrue("${topic.id} should be premium", topic.isPremium)
        }
    }

    @Test
    fun selectedPremiumTopicsExplicitlyCovered() {
        val expected = listOf(
            ReadingTopic.MONTH, ReadingTopic.YEAR,
            ReadingTopic.CAREER, ReadingTopic.LOVE, ReadingTopic.MARRIAGE,
            ReadingTopic.WEALTH, ReadingTopic.HEALTH, ReadingTopic.FAMILY,
            ReadingTopic.EDUCATION, ReadingTopic.REMEDIES,
            ReadingTopic.DASHA, ReadingTopic.SADE_SATI, ReadingTopic.MANGAL_DOSHA,
        )
        expected.forEach { assertTrue("${it.id} premium", it.isPremium) }
    }
}
