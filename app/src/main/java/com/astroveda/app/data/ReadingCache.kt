package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import com.astroveda.core.Chart
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.IsoFields

/**
 * Persistent, read-through cache for generated AI readings.
 *
 * Why: each [ReadingClient.generate] call is a paid Gemini request that takes a
 * few seconds. Without persistence, every time a user opens a topic — or rotates
 * the screen, or changes theme — the app re-hits the model, burning money and
 * making the app feel slow. This cache stores the finished reading text keyed by
 * the four things that actually change its content:
 *
 *   topic · chart · time-bucket · language
 *
 * - **topic**  — different reading each topic.
 * - **chart**  — a fingerprint of the natal chart, so re-entering birth details
 *   (or switching ayanamsa, which re-casts) invalidates stale readings.
 * - **time-bucket** — horoscopes are time-sensitive: "Today" is keyed by date,
 *   "This Week" by ISO week, "This Month" by month, "This Year" by year. Life
 *   and highlight topics are natal (bucket = "natal") so they never expire.
 * - **language** — a Hindi reading must not be served to a user now on Tamil.
 *
 * Backed by [SharedPreferences]; readings are a few KB each. Initialised once
 * from [com.astroveda.app.AstrApp].
 */
object ReadingCache {

    private const val PREFS = "reading_cache"
    private val IST: ZoneId = ZoneId.of("Asia/Kolkata")

    @Volatile private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    /** Composite cache key for a reading. */
    fun key(topic: ReadingTopic, chart: Chart, language: AstroSettings.Language): String {
        val fp = Integer.toHexString(chart.contentFingerprint())
        return "${topic.id}|$fp|${dateBucket(topic)}|${language.name}"
    }

    /** Returns the cached reading text, or null if absent. */
    fun get(key: String): String? = prefs?.getString(key, null)

    fun put(key: String, text: String) {
        prefs?.edit()?.putString(key, text)?.apply()
    }

    fun remove(key: String) {
        prefs?.edit()?.remove(key)?.apply()
    }

    fun clear() {
        prefs?.edit()?.clear()?.apply()
    }

    /**
     * The time window a topic's content is valid for. Horoscope topics refresh on
     * their natural cadence; everything else is natal and never expires.
     */
    private fun dateBucket(topic: ReadingTopic): String {
        val today = LocalDate.now(IST)
        return when (topic) {
            ReadingTopic.TODAY -> today.toString()                       // 2026-07-24
            ReadingTopic.WEEK -> "${today.get(IsoFields.WEEK_BASED_YEAR)}-W" +
                today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)             // 2026-W30
            ReadingTopic.MONTH -> "${today.year}-${today.monthValue}"    // 2026-7
            ReadingTopic.YEAR -> today.year.toString()                   // 2026
            else -> "natal"
        }
    }
}

/**
 * A stable content fingerprint for a chart: ascendant + each planet's sign and
 * house + ayanamsa. Deterministic across process restarts (unlike a general
 * object identity) so a persisted cache entry keeps matching the same chart.
 */
private fun Chart.contentFingerprint(): Int {
    var h = ascendant.signIndex
    h = 31 * h + ascendant.nakshatraIndex
    for (p in planets.sortedBy { it.name }) {
        h = 31 * h + p.name.hashCode()
        h = 31 * h + p.signIndex
        h = 31 * h + p.house
    }
    h = 31 * h + (ayanamsa * 1000).toInt()
    return h
}
