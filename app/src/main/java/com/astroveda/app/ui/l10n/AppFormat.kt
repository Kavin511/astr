package com.astroveda.app.ui.l10n

import com.astroveda.app.data.AstroSettings.Language
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

/** Dates and times worded in the app language (month names, AM/PM), with ASCII digits. */
object AppFormat {

    fun locale(lang: Language): Locale = Locale.Builder().setLanguage(lang.code).setRegion("IN").build()

    fun date(date: LocalDate, lang: Language): String =
        date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale(lang)))

    private val dayHalves = mapOf(
        "hi" to ("पूर्वाह्न" to "अपराह्न"),
        "bn" to ("পূর্বাহ্ণ" to "অপরাহ্ণ"),
        "te" to ("పూర్వాహ్నం" to "అపరాహ్నం"),
        "mr" to ("म.पू." to "म.उ."),
        "ta" to ("முற்பகல்" to "பிற்பகல்"),
        "gu" to ("પૂર્વ મધ્યાહ્ન" to "ઉત્તર મધ્યાહ્ન"),
        "kn" to ("ಪೂರ್ವಾಹ್ನ" to "ಅಪರಾಹ್ನ"),
        "ml" to ("പൂർവാഹ്നം" to "അപരാഹ്നം"),
        "pa" to ("ਪੂ.ਦੁ." to "ਬਾ.ਦੁ."),
        "or" to ("ପୂର୍ବାହ୍ନ" to "ଅପରାହ୍ନ"),
    )

    fun dayHalves(lang: Language): Pair<String, String>? = dayHalves[lang.code]

    fun clock(locale: Locale, is24Hour: Boolean): DateTimeFormatter {
        if (is24Hour) return DateTimeFormatter.ofPattern("HH:mm", locale)
        val halves = dayHalves[locale.language] ?: return DateTimeFormatter.ofPattern("h:mm a", locale)
        return DateTimeFormatterBuilder()
            .appendPattern("h:mm ")
            .appendText(ChronoField.AMPM_OF_DAY, mapOf(0L to halves.first, 1L to halves.second))
            .toFormatter(locale)
    }

    fun time(time: LocalTime, is24Hour: Boolean, lang: Language): String =
        time.format(clock(locale(lang), is24Hour))

    fun decimal(value: Double, places: Int): String = String.format(Locale.ROOT, "%.${places}f", value)
}
