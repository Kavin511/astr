package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Every topic opens; only premium topics read by free users are cut to a preview. */
class ReadingAccessTest {

    @Test
    fun premiumUsersSeeEverySectionOfEveryTopic() {
        ReadingTopic.entries.forEach { topic ->
            assertNull(topic.id, ReadingAccess.freeSectionCount(topic, isPremium = true))
            assertFalse(topic.id, ReadingAccess.isPreview(topic, isPremium = true))
        }
    }

    @Test
    fun freeTopicsAreNeverCut() {
        listOf(ReadingTopic.TODAY, ReadingTopic.WEEK, ReadingTopic.PERSONALITY).forEach { topic ->
            assertNull(topic.id, ReadingAccess.freeSectionCount(topic, isPremium = false))
            assertFalse(topic.id, ReadingAccess.isPreview(topic, isPremium = false))
        }
    }

    @Test
    fun premiumTopicsPreviewTheirFirstSectionsForFreeUsers() {
        val free = setOf(ReadingTopic.TODAY, ReadingTopic.WEEK, ReadingTopic.PERSONALITY)
        val short = setOf(ReadingTopic.REMEDIES, ReadingTopic.DASHA, ReadingTopic.SADE_SATI, ReadingTopic.MANGAL_DOSHA)
        val previewed = ReadingTopic.entries.filter { ReadingAccess.isPreview(it, isPremium = false) }
        assertEquals(ReadingTopic.entries - free, previewed)
        previewed.forEach { topic ->
            val expected = if (topic in short) 1 else 2
            assertEquals(topic.id, expected, ReadingAccess.freeSectionCount(topic, isPremium = false))
        }
    }
}
