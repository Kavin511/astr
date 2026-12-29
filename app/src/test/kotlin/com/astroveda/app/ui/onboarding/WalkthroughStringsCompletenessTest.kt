package com.astroveda.app.ui.onboarding

import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Test

/** The first-run walkthrough strings are translated in every supported language. */
class WalkthroughStringsCompletenessTest {

    @Test
    fun everyLanguageTranslatesEveryWalkthroughString() {
        L10nAssert.assertComplete(WalkthroughText)
    }
}
