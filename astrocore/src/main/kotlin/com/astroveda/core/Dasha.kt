package com.astroveda.core

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.math.floor

/**
 * Vimshottari Dasha — the 120-year planetary period timeline.
 *
 * On-device Kotlin port of engine/kundli/dasha.py. Vimshottari divides a
 * 120-year cycle among the 9 grahas in a fixed order with fixed durations. The
 * Maha Dasha running at birth (and how much of it remains) is fixed entirely by
 * the MOON's position within its nakshatra, so this whole module is pure
 * arithmetic on the Moon's sidereal longitude + the birth instant — NO
 * ephemeris. That keeps it golden-testable against the Python reference.
 *
 * Conventions (must match the reference):
 *   - Year length: 365.25 days (Julian year).
 *   - Dates computed forward from the birth instant, expressed in UTC ISO-8601.
 */

/** A single period (Maha or Antar) on the timeline. */
data class DashaPeriod(
    val lord: String,
    val startDate: String,   // ISO-8601 UTC, e.g. "1990-01-01T06:30:00Z"
    val endDate: String,
    val years: Double,       // length of this period in years
)

/** Current Maha Dasha (with its first-level Antar Dashas) at a given "now". */
data class CurrentDasha(
    val maha: DashaPeriod,
    val antarDashas: List<DashaPeriod>,
)

/** Full Vimshottari result for one birth. */
data class Dasha(
    val moonLongitude: Double,
    val birthNakshatraIndex: Int,
    val birthNakshatra: String,
    val startingLord: String,
    val balanceYears: Double,       // remaining years of the first Maha Dasha at birth
    val fractionElapsed: Double,    // how far through the birth nakshatra the Moon is
    val mahaDashas: List<DashaPeriod>,
    val current: CurrentDasha?,     // running Maha Dasha at "now", if a "now" was given
)

object VimshottariDasha {

    /** Cycle order and each lord's Maha Dasha length in years; total = 120. */
    val SEQUENCE = listOf(
        "Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn",
        "Mercury",
    )
    val YEARS = mapOf(
        "Ketu" to 7.0, "Venus" to 20.0, "Sun" to 6.0, "Moon" to 10.0,
        "Mars" to 7.0, "Rahu" to 18.0, "Jupiter" to 16.0, "Saturn" to 19.0,
        "Mercury" to 17.0,
    )
    const val TOTAL_YEARS = 120.0
    const val DAYS_PER_YEAR = 365.25
    const val MILLIS_PER_DAY = 86_400_000.0

    /** JD 2440587.5 (UT) == 1970-01-01T00:00:00Z (the Unix epoch). */
    private const val JD_UNIX_EPOCH = 2440587.5

    /** Convert a Julian Day (UT) to an epoch-millisecond instant. */
    fun julianDayToInstant(jdUt: Double): Instant {
        val millis = (jdUt - JD_UNIX_EPOCH) * MILLIS_PER_DAY
        return Instant.ofEpochMilli(Math.round(millis))
    }

    private fun addYears(instant: Instant, years: Double): Instant {
        val millis = years * DAYS_PER_YEAR * MILLIS_PER_DAY
        return instant.plusMillis(Math.round(millis))
    }

    private fun iso(instant: Instant): String =
        OffsetDateTime.ofInstant(instant, ZoneOffset.UTC).toString()

    /** The 9-lord order starting at [lord] and wrapping around. */
    private fun sequenceFrom(lord: String): List<String> {
        val start = SEQUENCE.indexOf(lord)
        return List(9) { SEQUENCE[(start + it) % 9] }
    }

    /**
     * First-level Antar (Bhukti) sub-periods within a Maha Dasha.
     * Each Antar length = mahaYears * (antarLordYears / 120). The sub-sequence
     * starts with the Maha lord itself, then follows the cycle order.
     */
    private fun antarDashas(
        mahaLord: String,
        mahaStart: Instant,
        mahaYears: Double,
    ): List<DashaPeriod> {
        val periods = ArrayList<DashaPeriod>(9)
        var cursor = mahaStart
        for (antarLord in sequenceFrom(mahaLord)) {
            val yrs = mahaYears * YEARS.getValue(antarLord) / TOTAL_YEARS
            val end = addYears(cursor, yrs)
            periods.add(DashaPeriod(antarLord, iso(cursor), iso(end), yrs))
            cursor = end
        }
        return periods
    }

    /**
     * Antar (Bhukti) sub-periods for a given Maha [period] — including future
     * mahas, whose antars aren't precomputed on [Dasha.current]. Used to name a
     * peak sub-window within a supportive maha.
     *
     * The birth maha (shorter than its lord's full years) is divided as the
     * full maha that began before birth, then cut at birth.
     */
    fun antarsOf(period: DashaPeriod): List<DashaPeriod> {
        val start = OffsetDateTime.parse(period.startDate).toInstant()
        val full = YEARS.getValue(period.lord)
        if (period.years >= full - 1e-9) return antarDashas(period.lord, start, period.years)
        return antarDashas(period.lord, addYears(start, period.years - full), full)
            .filter { OffsetDateTime.parse(it.endDate).toInstant().isAfter(start) }
            .map { a ->
                val aStart = OffsetDateTime.parse(a.startDate).toInstant()
                if (!aStart.isBefore(start)) a else {
                    val end = OffsetDateTime.parse(a.endDate).toInstant()
                    a.copy(startDate = iso(start), years = (end.toEpochMilli() - start.toEpochMilli()) / (DAYS_PER_YEAR * MILLIS_PER_DAY))
                }
            }
    }

    /** Sub-periods of any [period] split by the fixed proportions, with no birth cut. */
    internal fun subPeriods(period: DashaPeriod): List<DashaPeriod> =
        antarDashas(period.lord, OffsetDateTime.parse(period.startDate).toInstant(), period.years)

    /**
     * Convenience: compute from a Chart's Moon placement + birth Julian Day.
     * @param now epoch instant selecting the current running dasha; null skips it.
     */
    fun compute(chart: Chart, now: Instant? = null): Dasha {
        val moon = chart.planet("Moon")
        return compute(
            moonLongitude = moon.longitude,
            birthInstant = julianDayToInstant(chart.julianDayUt),
            now = now,
        )
    }

    /** Convenience overload taking the birth as a Julian Day (UT). */
    fun compute(moonLongitude: Double, birthJulianDayUt: Double, now: Instant? = null): Dasha =
        compute(moonLongitude, julianDayToInstant(birthJulianDayUt), now)

    /**
     * Pure core: Vimshottari dasha from the Moon's sidereal longitude + birth
     * instant. Mirrors compute_dasha_from_moon in the Python reference.
     */
    fun compute(moonLongitude: Double, birthInstant: Instant, now: Instant? = null): Dasha {
        val nakIndex = floor(moonLongitude / AstroConstants.NAKSHATRA_ARC).toInt()
        val startingLord = AstroConstants.NAKSHATRA_LORDS[nakIndex % 9]

        val within = moonLongitude % AstroConstants.NAKSHATRA_ARC
        val fractionElapsed = within / AstroConstants.NAKSHATRA_ARC
        val balanceYears = YEARS.getValue(startingLord) * (1.0 - fractionElapsed)

        val seq = sequenceFrom(startingLord)
        val maha = ArrayList<DashaPeriod>(9)

        // First (partial) Maha Dasha: the balance of the starting lord.
        var cursor = birthInstant
        var end = addYears(cursor, balanceYears)
        maha.add(DashaPeriod(startingLord, iso(cursor), iso(end), balanceYears))
        cursor = end

        // Remaining lords with full durations, completing the 120-year cycle.
        for (i in 1 until 9) {
            val lord = seq[i]
            val yrs = YEARS.getValue(lord)
            end = addYears(cursor, yrs)
            maha.add(DashaPeriod(lord, iso(cursor), iso(end), yrs))
            cursor = end
        }

        // Optionally locate the current Maha Dasha + its Antar Dashas.
        var current: CurrentDasha? = null
        if (now != null) {
            for (period in maha) {
                val start = OffsetDateTime.parse(period.startDate).toInstant()
                val periodEnd = OffsetDateTime.parse(period.endDate).toInstant()
                if (!now.isBefore(start) && now.isBefore(periodEnd)) {
                    current = CurrentDasha(
                        maha = period,
                        antarDashas = antarsOf(period),
                    )
                    break
                }
            }
        }

        return Dasha(
            moonLongitude = moonLongitude,
            birthNakshatraIndex = nakIndex,
            birthNakshatra = AstroConstants.NAKSHATRAS[nakIndex],
            startingLord = startingLord,
            balanceYears = balanceYears,
            fractionElapsed = fractionElapsed,
            mahaDashas = maha,
            current = current,
        )
    }
}
