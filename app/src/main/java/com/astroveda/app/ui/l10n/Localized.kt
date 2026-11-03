package com.astroveda.app.ui.l10n

import androidx.compose.runtime.Composable
import com.astroveda.app.data.AstroSettings

/**
 * A per-feature string table: [en] holds the English defaults and [byLang]
 * one complete instance per other language. Feature screens own an
 * `XxxStrings` data class plus a `Localized` instance of it and read it with
 * [current], which recomposes when the user switches language.
 */
class Localized<T>(val en: T, val byLang: Map<AstroSettings.Language, T>) {

    fun forLanguage(lang: AstroSettings.Language): T =
        if (lang == AstroSettings.Language.ENGLISH) en else byLang[lang] ?: en

    @Composable
    fun current(): T = forLanguage(AstroSettings.language)
}
