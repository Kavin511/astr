package com.astroveda.app.ui.match

import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.core.Porutham
import com.astroveda.core.PoruthamGrade
import com.astroveda.core.Rajju
import org.junit.Assert.assertEquals
import org.junit.Test

class PoruthamStringsTest {

    @Test
    fun everyLanguageIsComplete() {
        L10nAssert.assertComplete(PoruthamText)
    }

    @Test
    fun listsFollowTheEnums() {
        for (s in listOf(PoruthamText.en) + PoruthamText.byLang.values) {
            assertEquals(Porutham.entries.size, s.names.size)
            assertEquals(PoruthamGrade.entries.size, s.grades.size)
            assertEquals(Rajju.entries.size, s.rajjus.size)
        }
    }
}
