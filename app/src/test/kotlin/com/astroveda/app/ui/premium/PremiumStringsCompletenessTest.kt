package com.astroveda.app.ui.premium

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every paywall and trial-reminder string is translated in all 11 languages. */
class PremiumStringsCompletenessTest {

    @Test
    fun everyLanguageTranslatesEveryPremiumString() {
        L10nAssert.assertComplete(PremiumText, allowlist = setOf("JeeveAstro Premium"))
    }

    @Test
    fun everyLanguageListsTheSameFeatures() {
        for (lang in Language.entries) {
            assertEquals(lang.name, PremiumText.en.features.size, PremiumText.forLanguage(lang).features.size)
        }
    }
}
