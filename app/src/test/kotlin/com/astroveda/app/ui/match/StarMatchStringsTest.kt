package com.astroveda.app.ui.match

import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Test

class StarMatchStringsTest {

    @Test
    fun everyLanguageIsComplete() {
        L10nAssert.assertComplete(StarMatchText)
    }
}
