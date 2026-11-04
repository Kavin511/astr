package com.astroveda.app.ui.reports

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.app.ui.l10n.Localized
import com.astroveda.core.scorePhrasesFor
import org.junit.Test

/** The reading screens' UI strings and the engine's score phrases are translated in all 11 languages. */
class ReadingStringsCompletenessTest {

    @Test
    fun everyLanguageTranslatesEveryReadingString() {
        L10nAssert.assertComplete(ReadingText)
    }

    @Test
    fun everyLanguageTranslatesEveryScorePhrase() {
        val table = Localized(
            scorePhrasesFor(Language.ENGLISH.code),
            Language.entries.filter { it != Language.ENGLISH }.associateWith { scorePhrasesFor(it.code) },
        )
        L10nAssert.assertComplete(table)
    }
}
