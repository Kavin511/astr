package com.astroveda.app.ui.reveal

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.core.CosmicProfile
import com.astroveda.core.LuckyRules
import com.astroveda.core.phrasesFor
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Play Store listing linked from every shared profile. */
internal const val PLAY_LINK = "https://play.google.com/store/apps/details?id=com.devstudioworks.pushya"

/**
 * A [CosmicProfile] rendered as display text in one language: names and
 * traits from the astrocore phrase pack, everything else from [RevealText].
 */
data class RevealContent(
    val archetype: String,
    val rashi: String,
    val rashiTrait: String,
    val nakshatra: String,
    val nakshatraDetail: String,
    val nakshatraTrait: String,
    val lagna: String,
    val lagnaTrait: String,
    val rulingPlanet: String,
    val element: String,
    val elementLine: String,
    val modality: String,
    val modalityLine: String,
    val gana: String,
    val ganaLine: String,
    val yoni: String,
    val luckyColourKey: String,
    val luckyColour: String,
    val luckyNumber: String,
    val luckyDay: String,
    val mahadasha: Mahadasha?,
) {
    data class Mahadasha(val planet: String, val until: String, val theme: String)

    /** The whole profile as plain text, for sharing without the image. */
    fun shareText(t: RevealStrings): String = buildString {
        append("✨ ${t.cardHeading}: $archetype\n\n")
        append("${t.moonSign}: $rashi\n")
        append("${t.birthStar}: $nakshatra ($nakshatraDetail)\n")
        append("${t.ascendant}: $lagna\n")
        append("${t.rulingPlanet}: $rulingPlanet\n")
        append("${t.element}: $element · ${t.nature}: $modality\n")
        append("${t.gana}: $gana · ${t.yoni}: $yoni\n")
        append("${t.luckyTitle}: $luckyColour · $luckyNumber · $luckyDay\n")
        mahadasha?.let { append("${t.mahadasha}: ${it.planet} (${it.until})\n") }
        append("\n${t.madeWith} — $PLAY_LINK")
    }

    companion object {

        fun of(profile: CosmicProfile, lang: Language): RevealContent {
            val t = RevealText.forLanguage(lang)
            val p = phrasesFor(lang.code)
            val locale = Locale(lang.code, "IN")
            fun planet(name: String) = p.planetName[name] ?: name
            fun sentence(s: String) = s.replaceFirstChar { it.titlecase(locale) }
            val dasha = profile.mahadasha?.let { period ->
                val end = OffsetDateTime.parse(period.endDate)
                Mahadasha(
                    planet = planet(period.lord),
                    until = t.until.replace(
                        "{date}", end.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)),
                    ),
                    theme = sentence(p.dashaTheme[period.lord].orEmpty()),
                )
            }
            return RevealContent(
                archetype = t.archetypes[profile.moonSignIndex],
                rashi = p.signName[profile.moonSignIndex],
                rashiTrait = sentence(p.signTrait[profile.moonSignIndex]),
                nakshatra = p.nakshatraName[profile.nakshatra] ?: profile.nakshatra,
                nakshatraDetail = t.padaLord
                    .replace("{pada}", profile.pada.toString())
                    .replace("{lord}", planet(profile.nakshatraLord)),
                nakshatraTrait = sentence(p.nakshatraTrait[profile.nakshatra].orEmpty()),
                lagna = p.signName[profile.lagnaSignIndex],
                lagnaTrait = sentence(p.signTrait[profile.lagnaSignIndex]),
                rulingPlanet = planet(profile.rulingPlanet),
                element = t.elementNames.getValue(profile.element),
                elementLine = t.elementLines.getValue(profile.element),
                modality = t.modalityNames.getValue(profile.modality),
                modalityLine = t.modalityLines.getValue(profile.modality),
                gana = t.ganaNames.getValue(profile.gana),
                ganaLine = t.ganaLines.getValue(profile.gana),
                yoni = t.yoniNames.getValue(profile.yoni),
                luckyColourKey = profile.lucky.colourKey,
                luckyColour = LuckyRules.colourName(profile.lucky.colourKey, lang.code),
                luckyNumber = profile.lucky.number.toString(),
                luckyDay = t.weekdays[profile.lucky.weekday],
                mahadasha = dasha,
            )
        }
    }
}
