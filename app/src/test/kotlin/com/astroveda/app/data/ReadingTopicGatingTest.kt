package com.astroveda.app.data

import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Topic gating table — the single source of truth consumed by every reading
 * surface (Home card, Readings tab, Kundli Predictions tab, deep-link).
 * Kavin, 22 Dec 2026: every reading is free in full; Premium sells depth
 * (life timeline, planner). Flipping a topic back to premium must flip this test.
 */
class ReadingTopicGatingTest {

    @Test
    fun everyTopicIsFree() {
        ReadingTopic.entries.forEach { assertFalse("${it.id} should be free", it.isPremium) }
    }
}
