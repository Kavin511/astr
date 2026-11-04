package com.astroveda.app.ui.kundli

import com.astroveda.core.phrasesFor
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlin.math.floor

/** Engine planet, sign and nakshatra names in the language [langCode], from the astrocore phrase packs. */
class KundliNames(langCode: String) {

    private val phrases = phrasesFor(langCode)

    fun planet(name: String): String = phrases.planetName[name] ?: name

    fun sign(index: Int): String = phrases.signName[index]

    fun nakshatra(name: String): String = phrases.nakshatraName[name] ?: name
}

/** Fills `{key}` slots of a localized template. */
fun String.fill(vararg slots: Pair<String, Any>): String =
    slots.fold(this) { text, (key, value) -> text.replace("{$key}", value.toString()) }

/** Number and date formatting for Kundli tables in the app language's [Locale]. */
object KundliFormat {

    /** The formatting locale for app language [langCode], e.g. ta-IN, with Latin (ASCII) digits. */
    fun locale(langCode: String): Locale =
        Locale.Builder().setLanguage(langCode).setRegion("IN").setUnicodeLocaleKeyword("nu", "latn").build()

    fun integer(value: Int, locale: Locale): String = String.format(locale, "%d", value)

    fun decimal(value: Double, digits: Int, locale: Locale): String = String.format(locale, "%.${digits}f", value)

    /** Degrees within a sign as whole degrees and minutes, truncated: 19.99 -> 19°59′. */
    fun degreesMinutes(degrees: Double, locale: Locale): String {
        val minutes = floor(degrees * 60.0).toInt()
        return String.format(locale, "%d°%02d′", minutes / 60, minutes % 60)
    }

    /** The calendar date in [zone] of an ISO-8601 dasha boundary, e.g. "12 Mar 2031". */
    fun date(iso: String, zone: ZoneId, locale: Locale): String =
        OffsetDateTime.parse(iso).atZoneSameInstant(zone).format(localized(DateTimeFormatter.ofPattern("d MMM yyyy"), locale))

    /** [formatter] in [locale], writing the same digits as [decimal]. */
    fun localized(formatter: DateTimeFormatter, locale: Locale): DateTimeFormatter =
        formatter.withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))
}
