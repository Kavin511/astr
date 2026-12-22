package com.astroveda.app.ui.profile

import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Test

/** The People / saved charts strings are translated in every supported language. */
class PeopleStringsCompletenessTest {

    @Test
    fun everyLanguageTranslatesEveryPeopleString() {
        L10nAssert.assertComplete(PeopleText)
    }
}
