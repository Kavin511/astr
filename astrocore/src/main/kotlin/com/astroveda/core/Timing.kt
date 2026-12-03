package com.astroveda.core

import java.time.Instant
import java.time.OffsetDateTime
import kotlin.math.abs

/**
 * Future-transit timing: sign ingresses and stations that follow retrograde
 * re-entry, combustion and retrograde windows, exact crossings of natal
 * degrees, and the slow-planet sky (Jupiter, Saturn, Rahu) as spans of
 * constant signs. Golden-tested against engine/export_timing_golden.py.
 *
 * Searches sample every [STEP_DAYS] and bisect each change to one minute.
 */
data class SignIngress(val body: Body, val at: Instant, val fromSign: Int, val toSign: Int, val retrograde: Boolean)

/** A slow planet back in the sign it had left, between a retrograde ingress and its next ingress. */
data class StepBack(val body: Body, val sign: Int, val window: TimeWindow)

enum class StationKind { RETROGRADE, DIRECT }

data class Station(val body: Body, val at: Instant, val kind: StationKind, val signIndex: Int)

object TransitSearch {

    const val STEP_DAYS = 1.0
    private const val STEP_BACK_MARGIN_DAYS = 400L
    private const val MINUTE = 1.0 / 1440.0

    /** Combustion orbs (degrees from the Sun): direct, retrograde. */
    val COMBUST_ORB = mapOf(
        Body.MOON to (12.0 to 12.0),
        Body.MARS to (17.0 to 17.0),
        Body.MERCURY to (14.0 to 12.0),
        Body.JUPITER to (11.0 to 11.0),
        Body.VENUS to (10.0 to 8.0),
        Body.SATURN to (15.0 to 15.0),
    )

    private fun jd(eph: Ephemeris, t: Instant) = eph.julianDayUt(t)

    private fun <T> changes(from: Double, to: Double, value: (Double) -> T): List<Triple<Double, T, T>> {
        val out = ArrayList<Triple<Double, T, T>>()
        var t = from
        var v = value(t)
        while (t < to) {
            val next = minOf(t + STEP_DAYS, to)
            val nv = value(next)
            if (nv != v) {
                var lo = t
                var hi = next
                while (hi - lo > MINUTE) {
                    val mid = (lo + hi) / 2
                    if (value(mid) == v) lo = mid else hi = mid
                }
                out += Triple(hi, v, value(hi))
            }
            t = next
            v = nv
        }
        return out
    }

    fun ingresses(eph: Ephemeris, body: Body, range: TimeWindow): List<SignIngress> =
        changes(jd(eph, range.start), jd(eph, range.end)) { Derivation.signIndex(Derivation.norm360(eph.bodySidereal(it, body).longitude)) }
            .map { (t, a, b) -> SignIngress(body, PanchangEngine.instant(t), a, b, eph.bodySidereal(t, body).speed < 0) }

    /** Step-backs overlapping [range], with their full start and end even when these fall outside it. */
    fun stepBacks(eph: Ephemeris, body: Body, range: TimeWindow): List<StepBack> {
        val margin = java.time.Duration.ofDays(STEP_BACK_MARGIN_DAYS)
        val all = ingresses(eph, body, TimeWindow(range.start.minus(margin), range.end.plus(margin)))
        return all.zipWithNext().filter { (g, _) -> g.retrograde }
            .map { (g, next) -> StepBack(body, g.toSign, TimeWindow(g.at, next.at)) }
            .filter { it.window.overlaps(range) }
    }

    /** Retrograde and direct stations. The mean node is always retrograde, so it has none. */
    fun stations(eph: Ephemeris, body: Body, range: TimeWindow): List<Station> {
        require(body != Body.RAHU_MEAN && body != Body.SUN && body != Body.MOON) { "${body.displayName} has no stations" }
        return changes(jd(eph, range.start), jd(eph, range.end)) { eph.bodySidereal(it, body).speed < 0 }
            .map { (t, _, retro) ->
                Station(body, PanchangEngine.instant(t), if (retro) StationKind.RETROGRADE else StationKind.DIRECT,
                    Derivation.signIndex(Derivation.norm360(eph.bodySidereal(t, body).longitude)))
            }
    }

    /** Stretches of [range] where [test] holds at the sampled instants (edges bisected). */
    fun windows(eph: Ephemeris, range: TimeWindow, test: (Double) -> Boolean): List<TimeWindow> {
        val from = jd(eph, range.start)
        val out = ArrayList<TimeWindow>()
        var open: Instant? = if (test(from)) range.start else null
        for ((t, _, on) in changes(from, jd(eph, range.end), test)) {
            if (on) open = PanchangEngine.instant(t)
            else open?.let { out += TimeWindow(it, PanchangEngine.instant(t)); open = null }
        }
        open?.let { out += TimeWindow(it, range.end) }
        return out
    }

    fun retrogradeWindows(eph: Ephemeris, body: Body, range: TimeWindow): List<TimeWindow> =
        windows(eph, range) { eph.bodySidereal(it, body).speed < 0 }

    fun isCombust(eph: Ephemeris, body: Body, jdUt: Double): Boolean {
        val (direct, retro) = COMBUST_ORB.getValue(body)
        val p = eph.bodySidereal(jdUt, body)
        val sun = eph.bodySidereal(jdUt, Body.SUN).longitude
        return separation(p.longitude, sun) < if (p.speed < 0) retro else direct
    }

    fun combustWindows(eph: Ephemeris, body: Body, range: TimeWindow): List<TimeWindow> =
        windows(eph, range) { isCombust(eph, body, it) }

    /** Instants when [body] reaches [longitude] (sidereal), in either direction. */
    fun crossings(eph: Ephemeris, body: Body, longitude: Double, range: TimeWindow): List<Instant> {
        fun diff(t: Double) = Derivation.norm360(eph.bodySidereal(t, body).longitude - longitude + 180.0) - 180.0
        return changes(jd(eph, range.start), jd(eph, range.end)) { diff(it) >= 0 }
            .filter { (t, _, _) -> abs(diff(t)) < 1.0 }
            .map { (t, _, _) -> PanchangEngine.instant(t) }
    }

    fun separation(a: Double, b: Double): Double = abs(Derivation.norm360(a - b + 180.0) - 180.0)

    /** Solar and lunar eclipses with maxima inside [range], in time order. */
    fun eclipses(eph: Ephemeris, range: TimeWindow, place: Place): List<Eclipse> {
        val end = jd(eph, range.end)
        return EclipseKind.entries.flatMap { kind ->
            generateSequence(eph.nextEclipse(jd(eph, range.start), kind, place.lat, place.lon)) {
                eph.nextEclipse(it.maximumJdUt + 20.0, kind, place.lat, place.lon)
            }.takeWhile { it.maximumJdUt < end }.toList()
        }.sortedBy { it.maximumJdUt }
    }
}

/** Jupiter, Saturn and Rahu signs held constant over [window]. Ketu is always opposite Rahu. */
data class SkySpan(val window: TimeWindow, val jupiterSign: Int, val saturnSign: Int, val rahuSign: Int) {
    val ketuSign: Int get() = (rahuSign + 6) % 12
}

enum class SaturnPhase { NONE, SADE_SATI_RISING, SADE_SATI_PEAK, SADE_SATI_SETTING, ARDHASHTAMA, ASHTAMA }

object SlowSky {

    fun spans(eph: Ephemeris, range: TimeWindow): List<SkySpan> {
        fun sign(t: Instant, b: Body) = Derivation.signIndex(Derivation.norm360(eph.bodySidereal(eph.julianDayUt(t), b).longitude))
        val events = listOf(Body.JUPITER, Body.SATURN, Body.RAHU_MEAN)
            .flatMap { TransitSearch.ingresses(eph, it, range) }
            .sortedBy { it.at }
        var j = sign(range.start, Body.JUPITER)
        var s = sign(range.start, Body.SATURN)
        var r = sign(range.start, Body.RAHU_MEAN)
        var start = range.start
        val out = ArrayList<SkySpan>()
        for (e in events) {
            if (e.at.isAfter(start)) out += SkySpan(TimeWindow(start, e.at), j, s, r)
            when (e.body) {
                Body.JUPITER -> j = e.toSign
                Body.SATURN -> s = e.toSign
                else -> r = e.toSign
            }
            start = e.at
        }
        out += SkySpan(TimeWindow(start, range.end), j, s, r)
        return out
    }

    /** Joins consecutive spans where [test] holds into windows. */
    fun where(spans: List<SkySpan>, test: (SkySpan) -> Boolean): List<TimeWindow> {
        val out = ArrayList<TimeWindow>()
        for (sp in spans.filter(test)) {
            val last = out.lastOrNull()
            if (last != null && last.end == sp.window.start) out[out.size - 1] = TimeWindow(last.start, sp.window.end)
            else out += sp.window
        }
        return out
    }
}

/** Classical transit (gochara) judgements counted from a reference sign, usually the natal Moon. */
object Gochara {

    val GOOD_JUPITER = setOf(2, 5, 7, 9, 11)
    val GOOD_SATURN = setOf(3, 6, 11)
    val GOOD_RAHU = setOf(3, 6, 11)

    fun house(fromSign: Int, toSign: Int): Int = Math.floorMod(toSign - fromSign, 12) + 1

    fun guruBalam(span: SkySpan, moonSign: Int): Boolean = house(moonSign, span.jupiterSign) in GOOD_JUPITER

    fun saturnPhase(saturnSign: Int, moonSign: Int): SaturnPhase = when (house(moonSign, saturnSign)) {
        12 -> SaturnPhase.SADE_SATI_RISING
        1 -> SaturnPhase.SADE_SATI_PEAK
        2 -> SaturnPhase.SADE_SATI_SETTING
        4 -> SaturnPhase.ARDHASHTAMA
        8 -> SaturnPhase.ASHTAMA
        else -> SaturnPhase.NONE
    }

    /** Slow-planet backdrop for a day or period: positive supports action, negative counsels caution. */
    fun backdrop(jupiterSign: Int, saturnSign: Int, rahuSign: Int, moonSign: Int): Int {
        val j = house(moonSign, jupiterSign)
        val s = house(moonSign, saturnSign)
        val r = house(moonSign, rahuSign)
        return (if (j in GOOD_JUPITER) 2 else if (j == 8 || j == 12) -1 else 0) +
            (if (s in GOOD_SATURN) 2 else if (s in setOf(4, 8, 12, 1, 2)) -2 else if (s == 5) -1 else 0) +
            (if (r in GOOD_RAHU) 1 else if (r == 1) -1 else 0)
    }
}

/** Jupiter and Saturn both occupying or aspecting a house (or that house's lord) at once. */
object DoubleTransit {

    private val JUPITER_REACH = setOf(1, 5, 7, 9)
    private val SATURN_REACH = setOf(1, 3, 7, 10)

    fun touches(planetSign: Int, target: Int, reach: Set<Int>): Boolean = Gochara.house(planetSign, target) in reach

    fun active(span: SkySpan, natal: Chart, house: Int): Boolean {
        val houseSign = ChartInsights.houseSign(natal, house)
        val lordSign = natal.planet(ChartInsights.signLord(houseSign)).signIndex
        fun reaches(sign: Int, reach: Set<Int>) = touches(sign, houseSign, reach) || touches(sign, lordSign, reach)
        return reaches(span.jupiterSign, JUPITER_REACH) && reaches(span.saturnSign, SATURN_REACH)
    }

    fun windows(spans: List<SkySpan>, natal: Chart, house: Int): List<TimeWindow> =
        SlowSky.where(spans) { active(it, natal, house) }
}

/** One Vimshottari period at [level] (1 maha, 2 antar, 3 pratyantar); [lords] runs from the maha down. */
data class DashaNode(val level: Int, val lords: List<String>, val window: TimeWindow)

object DashaTimeline {

    private fun window(p: DashaPeriod) =
        TimeWindow(OffsetDateTime.parse(p.startDate).toInstant(), OffsetDateTime.parse(p.endDate).toInstant())

    /** Birth to the end of the last maha. */
    fun life(dasha: Dasha): TimeWindow =
        TimeWindow(window(dasha.mahaDashas.first()).start, window(dasha.mahaDashas.last()).end)

    /**
     * Every period down to [depth] that overlaps [range], parents before children.
     * The birth maha is divided as the full maha that began before birth, then cut at birth.
     */
    fun within(dasha: Dasha, range: TimeWindow, depth: Int = 3): List<DashaNode> {
        require(depth in 1..3) { "depth must be 1..3" }
        val birth = OffsetDateTime.parse(dasha.mahaDashas.first().startDate).toInstant()
        val out = ArrayList<DashaNode>()
        fun walk(p: DashaPeriod, lords: List<String>, level: Int) {
            val full = window(p)
            if (!full.end.isAfter(birth)) return
            val w = TimeWindow(maxOf(full.start, birth), full.end)
            if (!w.overlaps(range)) return
            out += DashaNode(level, lords, w)
            if (level < depth) VimshottariDasha.subPeriods(p).forEach { walk(it, lords + it.lord, level + 1) }
        }
        dasha.mahaDashas.forEachIndexed { i, maha ->
            val p = if (i > 0) maha else {
                val fullYears = VimshottariDasha.YEARS.getValue(maha.lord)
                val elapsedMillis = Math.round((fullYears - maha.years) * VimshottariDasha.DAYS_PER_YEAR * VimshottariDasha.MILLIS_PER_DAY)
                maha.copy(startDate = birth.minusMillis(elapsedMillis).toString(), years = fullYears)
            }
            walk(p, listOf(p.lord), 1)
        }
        return out
    }
}
