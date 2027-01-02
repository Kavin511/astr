package com.astroveda.app.wear

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.data.City
import com.astroveda.app.ui.today.TimeFormat
import com.astroveda.app.ui.today.TodayText
import com.astroveda.app.ui.today.bandName
import com.astroveda.app.ui.today.fill
import com.astroveda.app.ui.today.nakshatra
import com.astroveda.app.ui.today.tithiName
import com.astroveda.app.ui.today.why
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.ChartInsights
import com.astroveda.core.DailyOutlook
import com.astroveda.core.DayOutlook
import com.astroveda.core.Muhurta
import com.astroveda.core.Panchang
import com.astroveda.core.PanchangEngine
import com.astroveda.core.Place
import com.astroveda.core.Span
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.heldFor
import com.astroveda.core.phrasesFor
import com.astroveda.wearlink.WatchDay
import com.astroveda.wearlink.WatchLabels
import com.astroveda.wearlink.WatchScore
import com.astroveda.wearlink.WatchTerm
import com.astroveda.wearlink.WatchToday
import com.astroveda.wearlink.WearLink
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The Today screen's day score and Panchang for [days] days from [from], as the Today screen computes them. */
internal fun computeDays(chart: Chart, config: ChartConfig, city: City, from: LocalDate, days: Int = WearLink.DAYS): List<Pair<Panchang, DayOutlook>> {
    val place = Place(city.lat, city.lon, city.tz)
    val lahiri = SwissEphemeris(ChartConfig())
    val own = if (config == ChartConfig()) lahiri else SwissEphemeris(config)
    return (0 until days).map { i ->
        val panchang = PanchangEngine.compute(lahiri, from.plusDays(i.toLong()), place)
        val moon = chart.planet("Moon")
        val muhurta = Muhurta.score(Muhurta.facts(own, panchang.date, place), moon.signIndex, moon.nakshatraIndex)
        panchang to DailyOutlook.compute(own, chart, panchang).heldFor(muhurta)
    }
}

/** [days] worded in [lang] the way the Today screen words them. */
internal fun watchToday(
    lang: Language,
    is24Hour: Boolean,
    city: City,
    chart: Chart,
    days: List<Pair<Panchang, DayOutlook>>,
): WatchToday {
    val t = TodayText.forLanguage(lang)
    val phrases = phrasesFor(lang.code)
    val locale = Locale(lang.code, "IN")
    val zone = ZoneId.of(city.tz)
    val moonSignLord = ChartInsights.signLord(chart.planet("Moon").signIndex)
    val dayMonth = DateTimeFormatter.ofPattern("d MMM", locale)
    return WatchToday(
        zone = city.tz,
        city = city.name,
        labels = WatchLabels(t.dayScoreTitle, t.panchangTitle, t.tithi, t.nakshatra, t.rahuKaal),
        days = days.map { (p, outlook) ->
            val fmt = TimeFormat(locale, zone, is24Hour, p.date)
            fun term(span: Span, name: String) = WatchTerm(
                name = name,
                end = span.end.toEpochMilli(),
                upto = if (span.end.isBefore(p.nextSunrise)) t.upto.fill("time" to fmt.time(span.end)) else "",
                start = span.start.toEpochMilli(),
            )
            WatchDay(
                date = p.date.toString(),
                title = "${t.varaNames[p.date.dayOfWeek.value % 7]} · ${dayMonth.format(p.date)}",
                scores = outlook.segments.map {
                    WatchScore(it.from.toEpochMilli(), it.score, it.band.name, t.bandName(it.band), t.why(it.why, phrases, moonSignLord))
                },
                tithis = p.tithis.map { term(it, t.tithiName(it.index)) },
                nakshatras = p.nakshatras.map { term(it, phrases.nakshatra(it.index)) },
                rahuKaal = fmt.range(p.rahuKaal),
                rahuStart = p.rahuKaal.start.toEpochMilli(),
                rahuEnd = p.rahuKaal.end.toEpochMilli(),
            )
        },
    )
}
