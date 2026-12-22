package com.astroveda.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Every topic opens in full for everyone (Kavin, 22 Dec 2026: readings are free, Premium is depth). */
class ReadingAccessTest {

    @Test
    fun premiumUsersSeeEverySectionOfEveryTopic() {
        ReadingTopic.entries.forEach { topic ->
            assertNull(topic.id, ReadingAccess.freeSectionCount(topic, isPremium = true))
            assertFalse(topic.id, ReadingAccess.isPreview(topic, isPremium = true))
        }
    }

    @Test
    fun freeUsersSeeEverySectionOfEveryTopic() {
        ReadingTopic.entries.forEach { topic ->
            assertNull(topic.id, ReadingAccess.freeSectionCount(topic, isPremium = false))
            assertFalse(topic.id, ReadingAccess.isPreview(topic, isPremium = false))
        }
    }
}
