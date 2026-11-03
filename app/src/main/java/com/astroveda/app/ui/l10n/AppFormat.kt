package com.astroveda.app.ui.l10n

import com.astroveda.app.data.AstroSettings.Language
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Dates and times worded in the app language (month names, AM/PM), with ASCII digits. */
object AppFormat {

    fun locale(lang: Language): Locale = Locale.Builder().setLanguage(lang.code).setRegion("IN").build()

    fun date(date: LocalDate, lang: Language): String =
        date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale(lang)))

    fun time(time: LocalTime, is24Hour: Boolean, lang: Language): String =
        time.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale(lang)))

    fun decimal(value: Double, places: Int): String = String.format(Locale.ROOT, "%.${places}f", value)
}
