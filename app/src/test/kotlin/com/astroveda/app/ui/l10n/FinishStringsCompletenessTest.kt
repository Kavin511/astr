package com.astroveda.app.ui.l10n

import com.astroveda.app.data.ErrorText
import com.astroveda.app.data.ReadingTopicText
import com.astroveda.app.ui.auth.AuthText
import com.astroveda.app.ui.birth.BirthText
import com.astroveda.app.ui.consent.ConsentText
import com.astroveda.app.ui.language.LanguageText
import com.astroveda.app.ui.match.MatchText
import com.astroveda.app.ui.profile.ProfileText
import com.astroveda.app.ui.settings.SettingsText
import com.astroveda.app.ui.share.ShareText
import org.junit.Test

/**
 * Every Profile, Auth, Consent, Settings, Match, birth-entry, reading-topic,
 * share, language and error string is translated in all 11 languages: no
 * blank or still-English leaf (brand names aside), the same placeholders as
 * English, and no suffix glued to a placeholder.
 */
class FinishStringsCompletenessTest {

    @Test
    fun everyFinishTableIsCompleteInEveryLanguage() {
        L10nAssert.assertComplete(
            ErrorText,
            AuthText,
            ProfileText,
            ConsentText,
            SettingsText,
            MatchText,
            BirthText,
            ShareText,
            LanguageText,
            ReadingTopicText,
            allowlist = setOf("JeeveAstro Premium"),
        )
    }
}
