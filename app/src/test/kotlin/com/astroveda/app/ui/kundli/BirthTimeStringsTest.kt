package com.astroveda.app.ui.kundli

import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Test

class BirthTimeStringsTest {

    @Test
    fun everyLanguageIsComplete() {
        L10nAssert.assertComplete(BirthTimeText)
    }
}
