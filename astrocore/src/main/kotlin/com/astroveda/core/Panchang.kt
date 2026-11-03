package com.astroveda.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor
import kotlin.math.max

/** Where a Panchang is computed: decimal degrees (north/east positive) and an IANA zone. */
data class Place(val lat: Double, val lon: Double, val tz: String = "Asia/Kolkata")

/** A half-open stretch of time [start, end). */
data class TimeWindow(val start: Instant, val end: Instant) {
    operator fun contains(t: Instant): Boolean = !t.isBefore(start) && t.isBefore(end)

    fun overlaps(other: TimeWindow): Boolean = start.isBefore(other.end) && other.start.isBefore(end)
}

/** One Panchang term (tithi, nakshatra, yoga or karana) by [index], in force over [start, end). */
data class Span(val index: Int, val start: Instant, val end: Instant)

enum class Paksha { SHUKLA, KRISHNA }

/**
 * The Panchang of one civil [date] at a [place], for the Hindu day running
 * from [sunrise] to [nextSunrise]. Each term list holds every term in force
 * at some point of that day with its true start and end, so a skipped
 * (kshaya) term shows up as an extra entry and a repeated (vriddhi) one simply
 * runs past [nextSunrise]. Indices: tithi 0..29 (0..14 Shukla Pratipada to
 * Purnima, 15..29 Krishna Pratipada to Amavasya), nakshatra and yoga 0..26,
 * karana 0..59 (see [PanchangEngine.karanaType]); [vara] 0 = Sunday.
 */
data class Panchang(
    val date: LocalDate,
    val place: Place,
    val sunrise: Instant,
    val sunset: Instant,
    val nextSunrise: Instant,
    val moonrise: Instant?,
    val moonset: Instant?,
    val vara: Int,
    val tithis: List<Span>,
    val nakshatras: List<Span>,
    val yogas: List<Span>,
    val karanas: List<Span>,
    val rahuKaal: TimeWindow,
    val yamaganda: TimeWindow,
    val gulika: TimeWindow,
    val abhijit: TimeWindow?,
    val brahmaMuhurta: TimeWindow,
) {
    val paksha: Paksha get() = PanchangEngine.paksha(tithis.first().index)
}

enum class Observance {
    EKADASHI, PURNIMA, AMAVASYA, PRADOSH, SANKASHTI_CHATURTHI, MASIK_SHIVARATRI, SANKRANTI,
}

/** An observance on [date]: [tithi] for the tithi vrats, [signIndex] (the sign entered) for Sankranti. */
data class ObservanceDay(
    val date: LocalDate,
    val observance: Observance,
    val tithi: Int? = null,
    val signIndex: Int? = null,
)

/**
 * Drik-style Panchang from an [Ephemeris]. Pass a Lahiri ephemeris: the
 * Panchang is a public calendar, so it ignores the user's chart ayanamsa.
 *
 * Sunrise and sunset use the Sun's upper limb with refraction; moonrise and
 * moonset the Moon's disc centre on the geometric horizon, and are reported
 * only when they fall inside the Hindu day. Term ends are found by bisection
 * to one second on the (always increasing) Sun/Moon angles.
 */
object PanchangEngine {

    /** Eighth of daylight (1..8) holding Rahu kaal, Yamaganda and Gulika, by weekday (0 = Sunday). */
    val RAHU_KAAL_PART = listOf(8, 2, 7, 5, 6, 4, 3)
    val YAMAGANDA_PART = listOf(5, 4, 3, 2, 1, 7, 6)
    val GULIKA_PART = listOf(7, 6, 5, 4, 3, 2, 1)

    private const val WEDNESDAY = 3

    private val OBSERVANCE_BY_TITHI = mapOf(
        10 to Observance.EKADASHI, 25 to Observance.EKADASHI,
        14 to Observance.PURNIMA,
        29 to Observance.AMAVASYA,
        12 to Observance.PRADOSH, 27 to Observance.PRADOSH,
        18 to Observance.SANKASHTI_CHATURTHI,
        28 to Observance.MASIK_SHIVARATRI,
    )

    fun paksha(tithi: Int): Paksha = if (tithi < 15) Paksha.SHUKLA else Paksha.KRISHNA

    /**
     * Karana name index for karana [k] (0..59): 0 Bava, 1 Balava, 2 Kaulava,
     * 3 Taitila, 4 Garaja, 5 Vanija, 6 Vishti, 7 Shakuni, 8 Chatushpada,
     * 9 Naga, 10 Kimstughna. The four fixed karanas sit at k = 57, 58, 59, 0.
     */
    fun karanaType(k: Int): Int = when (k) {
        0 -> 10
        57 -> 7
        58 -> 8
        59 -> 9
        else -> (k - 1) % 7
    }

    fun compute(eph: Ephemeris, date: LocalDate, place: Place): Panchang {
        val sunrise = sunrise(eph, date, place)
        val sunset = sun(eph, sunrise, place, RiseSet.SET)
        val nextSunrise = sun(eph, sunset, place, RiseSet.RISE)
        val prevSunset = sun(eph, sunrise - 1.0, place, RiseSet.SET)
        val vara = date.dayOfWeek.value % 7
        val day = sunset - sunrise
        val night = sunrise - prevSunset

        fun moon(event: RiseSet): Instant? =
            eph.riseSet(sunrise, Body.MOON, place.lat, place.lon, event, RiseSetMode.CENTRE_UNREFRACTED)
                ?.takeIf { it < nextSunrise }
                ?.let(::instant)

        fun eighth(part: Int) =
            window(sunrise + (part - 1) * day / 8, sunrise + part * day / 8)

        val terms = Terms(eph)
        return Panchang(
            date = date,
            place = place,
            sunrise = instant(sunrise),
            sunset = instant(sunset),
            nextSunrise = instant(nextSunrise),
            moonrise = moon(RiseSet.RISE),
            moonset = moon(RiseSet.SET),
            vara = vara,
            tithis = spans(terms.tithi, sunrise, nextSunrise),
            nakshatras = spans(terms.nakshatra, sunrise, nextSunrise),
            yogas = spans(terms.yoga, sunrise, nextSunrise),
            karanas = spans(terms.karana, sunrise, nextSunrise),
            rahuKaal = eighth(RAHU_KAAL_PART[vara]),
            yamaganda = eighth(YAMAGANDA_PART[vara]),
            gulika = eighth(GULIKA_PART[vara]),
            abhijit = if (vara == WEDNESDAY) null else window(sunrise + 7 * day / 15, sunrise + 8 * day / 15),
            brahmaMuhurta = window(sunrise - 2 * night / 15, sunrise - night / 15),
        )
    }

    /**
     * Tithi vrats and Sankrantis over [days] civil days from [from]. A tithi
     * vrat falls on the day whose sunrise tithi it is (only the first day of a
     * vriddhi tithi), or on the day a kshaya tithi starts and ends; Sankranti
     * falls on the civil day the Sun enters a new sidereal sign.
     */
    fun observances(eph: Ephemeris, from: LocalDate, days: Int, place: Place): List<ObservanceDay> {
        val terms = Terms(eph)
        val tithi = (-1..days).associate { k ->
            val d = from.plusDays(k.toLong())
            d to terms.tithi.index(sunrise(eph, d, place))
        }
        val zone = ZoneId.of(place.tz)
        fun sunSignAtMidnight(d: LocalDate): Int =
            Derivation.signIndex(Derivation.norm360(
                eph.bodySidereal(eph.julianDayUt(d.atStartOfDay(zone).toInstant()), Body.SUN).longitude,
            ))

        val out = ArrayList<ObservanceDay>()
        var signToday = sunSignAtMidnight(from)
        for (k in 0 until days) {
            val d = from.plusDays(k.toLong())
            val found = ArrayList<ObservanceDay>(2)
            val t = tithi.getValue(d)
            if (t != tithi.getValue(d.minusDays(1))) {
                OBSERVANCE_BY_TITHI[t]?.let { found += ObservanceDay(d, it, tithi = t) }
            }
            if (Math.floorMod(tithi.getValue(d.plusDays(1)) - t, 30) == 2) {
                val skipped = (t + 1) % 30
                OBSERVANCE_BY_TITHI[skipped]?.let { found += ObservanceDay(d, it, tithi = skipped) }
            }
            val signNext = sunSignAtMidnight(d.plusDays(1))
            if (signNext != signToday) found += ObservanceDay(d, Observance.SANKRANTI, signIndex = signNext)
            signToday = signNext
            out += found.sortedBy { it.observance.ordinal }
        }
        return out
    }

    private fun sunrise(eph: Ephemeris, date: LocalDate, place: Place): Double {
        val midnight = eph.julianDayUt(date.atStartOfDay(ZoneId.of(place.tz)).toInstant())
        return sun(eph, midnight, place, RiseSet.RISE)
    }

    private fun sun(eph: Ephemeris, from: Double, place: Place, event: RiseSet): Double =
        eph.riseSet(from, Body.SUN, place.lat, place.lon, event)
            ?: throw IllegalStateException("The Sun does not ${event.name.lowercase()} at ${place.lat}, ${place.lon}")

    private fun spans(term: Term, sunrise: Double, nextSunrise: Double): List<Span> {
        var index = term.index(sunrise)
        var start = AngleSearch.before(term.angle, index * term.arc, sunrise)
        val out = ArrayList<Span>(3)
        while (true) {
            val end = AngleSearch.after(term.angle, ((index + 1) % term.count) * term.arc, max(start, sunrise))
            out += Span(index, instant(start), instant(end))
            if (end >= nextSunrise) return out
            index = (index + 1) % term.count
            start = end
        }
    }

    private fun window(start: Double, end: Double) = TimeWindow(instant(start), instant(end))

    internal fun instant(jd: Double): Instant = VimshottariDasha.julianDayToInstant(jd)

    internal class Term(val count: Int, val arc: Double, val angle: (Double) -> Double) {
        fun index(jd: Double): Int = floor(angle(jd) / arc).toInt() % count
    }

    private class Terms(private val eph: Ephemeris) {
        private fun sun(jd: Double) = eph.bodySidereal(jd, Body.SUN).longitude
        private fun moon(jd: Double) = eph.bodySidereal(jd, Body.MOON).longitude
        private fun elongation(jd: Double) = Derivation.norm360(moon(jd) - sun(jd))

        val tithi = Term(30, 12.0, ::elongation)
        val nakshatra = Term(27, AstroConstants.NAKSHATRA_ARC) { Derivation.norm360(moon(it)) }
        val yoga = Term(27, AstroConstants.NAKSHATRA_ARC) { Derivation.norm360(moon(it) + sun(it)) }
        val karana = Term(60, 6.0, ::elongation)
    }
}

/**
 * Finds when an increasing angle (degrees, wrapping at 360) crosses a
 * boundary: steps a quarter day to bracket the crossing, then bisects to one
 * second. Returns the first time found at or past the boundary.
 */
internal object AngleSearch {
    private const val STEP = 0.25
    private const val MAX_STEPS = 40
    private const val ONE_SECOND = 1.0 / 86_400.0

    private fun past(angle: Double, boundary: Double): Boolean =
        Derivation.norm360(angle - boundary + 180.0) - 180.0 >= 0

    fun after(angle: (Double) -> Double, boundary: Double, from: Double): Double {
        var lo = from
        var hi = from + STEP
        var steps = 0
        while (!past(angle(hi), boundary)) {
            check(++steps < MAX_STEPS) { "No crossing of $boundary° after JD $from" }
            lo = hi
            hi += STEP
        }
        return bisect(angle, boundary, lo, hi)
    }

    fun before(angle: (Double) -> Double, boundary: Double, from: Double): Double {
        var hi = from
        var lo = from - STEP
        var steps = 0
        while (past(angle(lo), boundary)) {
            check(++steps < MAX_STEPS) { "No crossing of $boundary° before JD $from" }
            hi = lo
            lo -= STEP
        }
        return bisect(angle, boundary, lo, hi)
    }

    private fun bisect(angle: (Double) -> Double, boundary: Double, low: Double, high: Double): Double {
        var lo = low
        var hi = high
        while (hi - lo > ONE_SECOND) {
            val mid = (lo + hi) / 2
            if (past(angle(mid), boundary)) hi = mid else lo = mid
        }
        return hi
    }
}
