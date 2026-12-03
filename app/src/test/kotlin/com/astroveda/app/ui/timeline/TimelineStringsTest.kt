package com.astroveda.app.ui.timeline

import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.core.SaturnPhase
import com.astroveda.core.TimelineArea
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineStringsTest {

    @Test
    fun everyLanguageIsComplete() {
        L10nAssert.assertComplete(TimelineText)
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
