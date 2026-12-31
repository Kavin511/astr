package com.astroveda.wear

import com.astroveda.wearlink.WatchToday
import java.time.Instant

/** What the tile shows at a moment: null fields mean the phone has not sent data covering today. */
internal data class TodayView(
    val score: Int,
    val band: String,
    val bandName: String,
    val why: String,
    val tithi: String,
    val nakshatra: String,
    val rahuKaalLabel: String,
    val rahuKaal: String,
    val rahuKaalNow: Boolean,
)

internal fun todayView(today: WatchToday?, now: Instant): TodayView? {
    val day = today?.dayAt(now) ?: return null
    val score = day.scoreAt(now)
    val l = today.labels
    return TodayView(
        score = score.score,
        band = score.band,
        bandName = score.bandName,
        why = score.why,
        tithi = "${l.tithi}: ${(today.tithiAt(now) ?: day.tithisFrom(now).first()).name}",
        nakshatra = "${l.nakshatra}: ${(today.nakshatraAt(now) ?: day.nakshatrasFrom(now).first()).name}",
        rahuKaalLabel = l.rahuKaal,
        rahuKaal = day.rahuKaal,
        rahuKaalNow = day.rahuKaalNow(now),
    )
}

internal fun bandColor(band: String): Int = when (band) {
    "FAVOURABLE" -> 0xFF81C995.toInt()
    "CAREFUL" -> 0xFFF28B82.toInt()
    else -> 0xFFF6C453.toInt()
}
