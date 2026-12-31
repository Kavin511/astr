package com.astroveda.wearlink

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Data Layer paths and the capability the watch app advertises. */
object WearLink {
    const val DATA_PATH = "/jeeveastro/today"
    const val REQUEST_PATH = "/jeeveastro/request"
    const val WATCH_CAPABILITY = "jeeveastro_watch_app"
    const val KEY_PAYLOAD = "payload"
    const val DAYS = 9

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(today: WatchToday): ByteArray = json.encodeToString(WatchToday.serializer(), today).encodeToByteArray()

    fun decode(bytes: ByteArray): WatchToday? =
        runCatching { json.decodeFromString(WatchToday.serializer(), bytes.decodeToString()) }.getOrNull()
}

/**
 * What the phone sends the watch: yesterday, today and the following days for the
 * Panchang [city] in [zone], already worded in the app language the user
 * chose on the phone. Times are epoch milliseconds.
 */
@Serializable
data class WatchToday(
    val zone: String,
    val city: String,
    val labels: WatchLabels,
    val days: List<WatchDay>,
) {
    /** The day in force at [now]: its civil date in [zone], as the phone's Today screen picks it. */
    fun dayAt(now: Instant): WatchDay? {
        val date = now.atZone(ZoneId.of(zone)).toLocalDate().toString()
        return days.firstOrNull { it.date == date }
    }

    /** The tithi in force at [now], from whichever day lists it; null when no sent day covers [now]. */
    fun tithiAt(now: Instant): WatchTerm? = days.flatMap { it.tithis }.termAt(now)

    fun nakshatraAt(now: Instant): WatchTerm? = days.flatMap { it.nakshatras }.termAt(now)

    private fun List<WatchTerm>.termAt(now: Instant): WatchTerm? {
        val ms = now.toEpochMilli()
        return firstOrNull { ms >= it.start && ms < it.end }
    }

    /** When what [dayAt] shows next changes: a score segment, a term ending, Rahu kaal starting or ending, or midnight. */
    fun nextChange(now: Instant): Instant {
        val z = ZoneId.of(zone)
        val midnight = now.atZone(z).toLocalDate().plusDays(1).atStartOfDay(z).toInstant()
        val day = dayAt(now) ?: return midnight
        val ms = now.toEpochMilli()
        val moments = day.scores.map { it.from } +
            day.tithis.map { it.end } + day.nakshatras.map { it.end } +
            listOf(day.rahuStart, day.rahuEnd)
        return moments.filter { it > ms }.minOrNull()?.let(Instant::ofEpochMilli)?.coerceAtMost(midnight) ?: midnight
    }
}

@Serializable
data class WatchLabels(
    val yourDay: String,
    val panchang: String,
    val tithi: String,
    val nakshatra: String,
    val rahuKaal: String,
)

/** One civil [date] (ISO yyyy-MM-dd) and its [title] as the phone words it. */
@Serializable
data class WatchDay(
    val date: String,
    val title: String,
    val scores: List<WatchScore>,
    val tithis: List<WatchTerm>,
    val nakshatras: List<WatchTerm>,
    val rahuKaal: String,
    val rahuStart: Long,
    val rahuEnd: Long,
) {
    fun localDate(): LocalDate = LocalDate.parse(date)

    /** The score in force at [now]; the first one before it starts. */
    fun scoreAt(now: Instant): WatchScore {
        val ms = now.toEpochMilli()
        return scores.lastOrNull { it.from <= ms } ?: scores.first()
    }

    fun tithisFrom(now: Instant): List<WatchTerm> = tithis.from(now)

    fun nakshatrasFrom(now: Instant): List<WatchTerm> = nakshatras.from(now)

    fun rahuKaalNow(now: Instant): Boolean = now.toEpochMilli() in rahuStart until rahuEnd

    private fun List<WatchTerm>.from(now: Instant): List<WatchTerm> {
        val ms = now.toEpochMilli()
        return dropWhile { it.end <= ms }.ifEmpty { listOf(last()) }
    }
}

/** A score from [from]: [band] is FAVOURABLE, MIXED or CAREFUL; [bandName] and [why] are worded for the user. */
@Serializable
data class WatchScore(
    val from: Long,
    val score: Int,
    val band: String,
    val bandName: String,
    val why: String,
)

/** A tithi or nakshatra in force from [start] until [end]; [upto] is "upto 18:17", or empty when it runs past the next sunrise. */
@Serializable
data class WatchTerm(
    val name: String,
    val end: Long,
    val upto: String,
    val start: Long = 0,
) {
    val line: String get() = if (upto.isEmpty()) name else "$name $upto"
}
