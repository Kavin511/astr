package com.astroveda.app.ui.today

import com.astroveda.core.Panchang
import com.astroveda.core.PanchangEngine
import com.astroveda.core.Phrases
import com.astroveda.core.Span
import java.time.Instant

/** What the home-screen Panchang widget shows: the Tithi and Nakshatra in force at a moment. */
internal data class PanchangWidgetContent(
    val title: String,
    val tithiLabel: String,
    val tithi: String,
    val nakshatraLabel: String,
    val nakshatra: String,
)

private fun List<Span>.from(now: Instant): List<Span> =
    dropWhile { !it.end.isAfter(now) }.ifEmpty { listOf(last()) }

internal fun panchangWidgetContent(
    t: TodayStrings,
    p: Panchang,
    now: Instant,
    phrases: Phrases,
    fmt: TimeFormat,
): PanchangWidgetContent {
    val tithis = p.tithis.from(now)
    val nakshatras = p.nakshatras.from(now)
    return PanchangWidgetContent(
        title = t.panchangTitle,
        tithiLabel = "${t.tithi} · ${t.pakshaName(PanchangEngine.paksha(tithis.first().index))}",
        tithi = t.spanLine(tithis, p.nextSunrise, t::tithiName, fmt::time),
        nakshatraLabel = t.nakshatra,
        nakshatra = t.spanLine(nakshatras, p.nextSunrise, phrases::nakshatra, fmt::time),
    )
}
