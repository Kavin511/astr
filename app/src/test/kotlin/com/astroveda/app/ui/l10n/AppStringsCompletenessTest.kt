package com.astroveda.app.ui.l10n

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.basicsHeading
import com.astroveda.app.ui.forLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every [com.astroveda.app.ui.AppStrings] field is translated in all 11 languages. */
class AppStringsCompletenessTest {

    @Test
    fun everyLanguageTranslatesEveryAppString() {
        val table = Localized(
            forLanguage(Language.ENGLISH),
            Language.entries.filter { it != Language.ENGLISH }.associateWith(::forLanguage),
        )
        L10nAssert.assertComplete(table)
    }

    @Test
    fun basicsHeadingNamesTheViewedPerson() {
        assertEquals("Priya's basics", forLanguage(Language.ENGLISH).basicsHeading("Priya"))
        Language.entries.forEach {
            val s = forLanguage(it)
            assertEquals(s.yourBasics, s.basicsHeading(null))
            assertTrue(s.basicsHeading("Priya").contains("Priya"))
        }
    }
}
