package com.astroveda.app.ui.timeline

import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.core.MonthView
import com.astroveda.core.SaturnPhase
import com.astroveda.core.TimelineArea
import com.astroveda.core.YearView
import com.astroveda.core.phrasesFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class TimelineStringsTest {

    @Test
    fun everyLanguageIsComplete() {
        L10nAssert.assertComplete(TimelineText)
    }

    @Test
    fun previewTakesThePeriods() {
        for (s in listOf(TimelineText.en) + TimelineText.byLang.values) {
            assertTrue(s.preview.contains("{periods}"))
        }
    }

    @Test
    fun everyToneHasItsOwnShapeAndItsOwnNameInTheKey() {
        assertEquals(5, (-2..2).map(::toneShape).toSet().size)
        for (s in listOf(TimelineText.en) + TimelineText.byLang.values) {
            assertEquals(5, s.tones.toSet().size)
        }
    }

    @Test
    fun onlyTheCurrentYearStaysOpen() {
        assertFalse(isYearLocked(true, 2026, 2026))
        assertTrue(isYearLocked(true, 2027, 2026))
        assertFalse(isYearLocked(false, 2027, 2026))
    }

    @Test
    fun lockedPreviewShowsLordsAndTransitsOnly() {
        val p = phrasesFor("en")
        val t = TimelineText.en
        val tones = TimelineArea.entries.associateWith { 2 }
        fun month(m: Int, lords: List<String>) = MonthView(YearMonth.of(2030, m), lords, 3, 5, 1, SaturnPhase.NONE, tones)
        val view = YearView(2030, listOf(month(1, listOf("Jupiter", "Saturn")), month(2, listOf("Jupiter", "Saturn")), month(3, listOf("Jupiter", "Mercury"))))
        val lines = lockedPreview(t, p, view)
        assertEquals(2, lines.size)
        val saturn = p.planetName["Saturn"] ?: "Saturn"
        val mercury = p.planetName["Mercury"] ?: "Mercury"
        assertTrue(lines[0].contains(saturn) && lines[0].contains(mercury))
        assertEquals(t.transits.replace("{j}", p.ordHouse[2]).replace("{s}", p.ordHouse[4]), lines[1])
        assertTrue(lines.none { line -> t.tones.any { line.contains(it) } })
    }

    @Test
    fun listsFollowTheEnums() {
        for (s in listOf(TimelineText.en) + TimelineText.byLang.values) {
            assertEquals(TimelineArea.entries.size, s.areas.size)
            assertEquals(5, s.tones.size)
            assertEquals(SaturnPhase.entries.size - 1, s.phases.size)
        }
    }
}
