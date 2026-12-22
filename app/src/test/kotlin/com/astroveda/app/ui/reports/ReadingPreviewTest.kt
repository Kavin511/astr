package com.astroveda.app.ui.reports

import com.astroveda.app.data.ReadingAccess
import com.astroveda.app.data.ReadingTopic
import com.astroveda.core.LifeArea
import com.astroveda.core.Reading
import com.astroveda.core.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Free users of premium topics see, hear and share only the free sections. */
class ReadingPreviewTest {

    private val reading = Reading(
        title = "This Week",
        sections = listOf(
            Section("Overview", listOf("Free overview."), LifeArea.OVERALL, 65, "Moon in the 7th."),
            Section("Love", listOf("Premium love text."), LifeArea.LOVE, 48, "Mars rules the 5th."),
            Section("Guidance", listOf("Premium guidance.")),
        ),
    )

    private fun freeCount(topic: ReadingTopic, premium: Boolean) = ReadingAccess.freeSectionCount(topic, premium)

    @Test
    fun aPreviewShowsOnlyTheFirstTwoSections() {
        val count = ReadingAccess.FREE_PREVIEW_SECTIONS
        assertEquals(listOf("Overview", "Love"), ReadingPreview.freeSections(reading, count).map { it.heading })
        assertEquals(listOf("Guidance"), ReadingPreview.lockedSections(reading, count).map { it.heading })
    }

    @Test
    fun listenAndShareTextLeavesOutTheLockedSections() {
        val text = ReadingPreview.visibleText(reading, ReadingAccess.FREE_PREVIEW_SECTIONS)
        assertFalse(text.contains("Premium guidance"))
        assertTrue(text.startsWith("Overview\n\nFree overview."))
    }

    @Test
    fun premiumUsersAndFreeUsersGetTheWholeReading() {
        for (count in listOf(freeCount(ReadingTopic.MONTH, premium = true), freeCount(ReadingTopic.MONTH, premium = false), freeCount(ReadingTopic.TODAY, premium = false))) {
            assertEquals(reading.sections, ReadingPreview.freeSections(reading, count))
            assertTrue(ReadingPreview.lockedSections(reading, count).isEmpty())
            assertEquals(reading.text(), ReadingPreview.visibleText(reading, count))
        }
    }

    @Test
    fun aReadingNoLongerThanTheFreePartHasNothingLocked() {
        val short = reading.copy(sections = reading.sections.take(1))
        assertTrue(ReadingPreview.lockedSections(short, ReadingAccess.FREE_PREVIEW_SECTIONS).isEmpty())
        assertEquals(short.text(), ReadingPreview.visibleText(short, ReadingAccess.FREE_PREVIEW_SECTIONS))
    }
}
