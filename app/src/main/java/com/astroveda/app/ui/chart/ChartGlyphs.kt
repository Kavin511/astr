package com.astroveda.app.ui.chart

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.Localized

/**
 * The short labels drawn inside every chart style: a graha glyph per engine
 * planet name, the lagna tag, the retrograde marker and the South Indian house
 * tag (`{n}` = house number).
 */
data class ChartGlyphs(
    val planets: Map<String, String> = mapOf(
        "Sun" to "Su", "Moon" to "Mo", "Mars" to "Ma", "Mercury" to "Me", "Jupiter" to "Ju",
        "Venus" to "Ve", "Saturn" to "Sa", "Rahu" to "Ra", "Ketu" to "Ke",
    ),
    val lagna: String = "La",
    val retro: String = "(R)",
    val houseTag: String = "H{n}",
) {
    fun planet(name: String): String = planets[name] ?: name.take(2)

    fun house(number: Int): String = houseTag.replace("{n}", number.toString())
}

val ChartGlyphText = Localized(
    ChartGlyphs(),
    mapOf(
        Language.HINDI to ChartGlyphs(
            planets = mapOf(
                "Sun" to "सू", "Moon" to "चं", "Mars" to "मं", "Mercury" to "बु", "Jupiter" to "गु",
                "Venus" to "शु", "Saturn" to "श", "Rahu" to "रा", "Ketu" to "के",
            ),
            lagna = "लग्न",
            retro = "(व)",
            houseTag = "भाव {n}",
        ),
        Language.BENGALI to ChartGlyphs(
            planets = mapOf(
                "Sun" to "র", "Moon" to "চ", "Mars" to "ম", "Mercury" to "বু", "Jupiter" to "বৃ",
                "Venus" to "শু", "Saturn" to "শ", "Rahu" to "রা", "Ketu" to "কে",
            ),
            lagna = "লগ্ন",
            retro = "(ব)",
            houseTag = "ভাব {n}",
        ),
        Language.TELUGU to ChartGlyphs(
            planets = mapOf(
                "Sun" to "సూ", "Moon" to "చం", "Mars" to "కు", "Mercury" to "బు", "Jupiter" to "గు",
                "Venus" to "శు", "Saturn" to "శ", "Rahu" to "రా", "Ketu" to "కే",
            ),
            lagna = "లగ్నం",
            retro = "(వ)",
            houseTag = "భావం {n}",
        ),
        Language.MARATHI to ChartGlyphs(
            planets = mapOf(
                "Sun" to "र", "Moon" to "चं", "Mars" to "मं", "Mercury" to "बु", "Jupiter" to "गु",
                "Venus" to "शु", "Saturn" to "श", "Rahu" to "रा", "Ketu" to "के",
            ),
            lagna = "लग्न",
            retro = "(व)",
            houseTag = "स्थान {n}",
        ),
        Language.TAMIL to ChartGlyphs(
            planets = mapOf(
                "Sun" to "சூரி", "Moon" to "சந்", "Mars" to "செவ்", "Mercury" to "புத", "Jupiter" to "குரு",
                "Venus" to "சுக்", "Saturn" to "சனி", "Rahu" to "ராகு", "Ketu" to "கேது",
            ),
            lagna = "லக்",
            retro = "(வ)",
            houseTag = "பாவம் {n}",
        ),
        Language.GUJARATI to ChartGlyphs(
            planets = mapOf(
                "Sun" to "સૂ", "Moon" to "ચં", "Mars" to "મં", "Mercury" to "બુ", "Jupiter" to "ગુ",
                "Venus" to "શુ", "Saturn" to "શ", "Rahu" to "રા", "Ketu" to "કે",
            ),
            lagna = "લગ્ન",
            retro = "(વ)",
            houseTag = "ભાવ {n}",
        ),
        Language.KANNADA to ChartGlyphs(
            planets = mapOf(
                "Sun" to "ರ", "Moon" to "ಚಂ", "Mars" to "ಕು", "Mercury" to "ಬು", "Jupiter" to "ಗು",
                "Venus" to "ಶು", "Saturn" to "ಶ", "Rahu" to "ರಾ", "Ketu" to "ಕೇ",
            ),
            lagna = "ಲಗ್ನ",
            retro = "(ವ)",
            houseTag = "ಭಾವ {n}",
        ),
        Language.MALAYALAM to ChartGlyphs(
            planets = mapOf(
                "Sun" to "ര", "Moon" to "ച", "Mars" to "കു", "Mercury" to "ബു", "Jupiter" to "ഗു",
                "Venus" to "ശു", "Saturn" to "മ", "Rahu" to "രാ", "Ketu" to "കേ",
            ),
            lagna = "ല",
            retro = "(വ)",
            houseTag = "ഭാവം {n}",
        ),
        Language.PUNJABI to ChartGlyphs(
            planets = mapOf(
                "Sun" to "ਸੂ", "Moon" to "ਚੰ", "Mars" to "ਮੰ", "Mercury" to "ਬੁ", "Jupiter" to "ਗੁ",
                "Venus" to "ਸ਼ੁ", "Saturn" to "ਸ਼", "Rahu" to "ਰਾ", "Ketu" to "ਕੇ",
            ),
            lagna = "ਲਗਨ",
            retro = "(ਵ)",
            houseTag = "ਭਾਵ {n}",
        ),
        Language.ODIA to ChartGlyphs(
            planets = mapOf(
                "Sun" to "ସୂ", "Moon" to "ଚ", "Mars" to "ମ", "Mercury" to "ବୁ", "Jupiter" to "ଗୁ",
                "Venus" to "ଶୁ", "Saturn" to "ଶ", "Rahu" to "ରା", "Ketu" to "କେ",
            ),
            lagna = "ଲଗ୍ନ",
            retro = "(ବ)",
            houseTag = "ଭାବ {n}",
        ),
    ),
)
