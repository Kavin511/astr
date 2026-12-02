package com.astroveda.app.ui.match

import com.astroveda.app.data.planner.CriterionSection
import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadinessStringsTest {

    @Test
    fun everyLanguageIsComplete() {
        L10nAssert.assertComplete(ReadinessText)
    }

    @Test
    fun sectionsAndSuggestionsFollowTheEnum() {
        for (s in listOf(ReadinessText.en) + ReadinessText.byLang.values) {
            assertEquals(CriterionSection.entries.size, s.sections.size)
            assertEquals(CriterionSection.entries.size, s.suggestions.size)
        }
    }
}
