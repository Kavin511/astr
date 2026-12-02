package com.astroveda.core

import java.time.Instant

enum class HourQuality { BEST, GOOD, OKAY, AVOID }

enum class HourFlag { RAHU_KAAL, YAMAGANDA, GULIKA, ASHTAMA_LAGNA, ABHIJIT, LAGNA_SUITS }

/** A stretch of daylight with one rising sign ([lagna]) and one set of [flags]. */
data class HourSlot(val window: TimeWindow, val lagna: Int, val quality: HourQuality, val flags: Set<HourFlag>)

/**
 * Hours of one day for a [Purpose], sunrise to sunset. A slot is split wherever the rising sign changes or
 * Rahu kaal, Yamaganda, Gulika or Abhijit begins or ends. Lagna that is 8th from the natal Moon or natal
 * lagna, and the three kaals, are avoided; a lagna of the purpose's kind (fixed for property, movable for
 * vehicles…) is good, and best inside Abhijit.
 */
object MuhurtaHours {

    private val MOVABLE = setOf(0, 3, 6, 9)
    private val FIXED = setOf(1, 4, 7, 10)
    private val BENEFIC_RULED = setOf(1, 2, 3, 5, 6, 8, 11)

    val LAGNAS: Map<Purpose, Set<Int>> = mapOf(
        Purpose.GENERAL to BENEFIC_RULED,
        Purpose.CAREER to FIXED,
        Purpose.MARRIAGE to setOf(2, 5, 6),
        Purpose.PROPERTY to FIXED,
        Purpose.VEHICLE to MOVABLE,
        Purpose.FINANCE to FIXED,
    )

    private const val STEP_DAYS = 10.0 / 1440
    private const val SECOND = 1.0 / 86400
    private const val WEDNESDAY = 3

    /** Rising-sign changes between [fromJd] and [toJd], each found to within a second. */
    fun lagnaChanges(eph: Ephemeris, fromJd: Double, toJd: Double, place: Place): List<Pair<Double, Int>> {
        fun sign(jd: Double) = Derivation.signIndex(eph.ascendantSidereal(jd, place.lat, place.lon))
        val out = mutableListOf<Pair<Double, Int>>()
        var t = fromJd
        var s = sign(t)
        while (t < toJd) {
            val next = minOf(t + STEP_DAYS, toJd)
            val ns = sign(next)
            if (ns != s) {
                var lo = t
                var hi = next
                while (hi - lo > SECOND) {
                    val mid = (lo + hi) / 2
                    if (sign(mid) == s) lo = mid else hi = mid
                }
                out += hi to ns
                s = ns
            }
            t = next
        }
        return out
    }

    fun hours(eph: Ephemeris, day: DayFacts, place: Place, purpose: Purpose, natalMoonSign: Int, natalLagna: Int): List<HourSlot> {
        val rise = eph.julianDayUt(day.sunrise)
        val set = eph.julianDayUt(day.sunset)
        val eighth = (set - rise) / 8
        fun part(p: Int) = rise + (p - 1) * eighth to rise + p * eighth
        val kaals = mapOf(
            HourFlag.RAHU_KAAL to part(PanchangEngine.RAHU_KAAL_PART[day.vara]),
            HourFlag.YAMAGANDA to part(PanchangEngine.YAMAGANDA_PART[day.vara]),
            HourFlag.GULIKA to part(PanchangEngine.GULIKA_PART[day.vara]),
        ).let {
            if (day.vara == WEDNESDAY) it
            else it + (HourFlag.ABHIJIT to (rise + 7 * (set - rise) / 15 to rise + 8 * (set - rise) / 15))
        }
        val changes = lagnaChanges(eph, rise, set, place)
        val cuts = (listOf(rise, set) + changes.map { it.first } + kaals.values.flatMap { listOf(it.first, it.second) })
            .filter { it in rise..set }.sorted().distinct()
        val ashtama = setOf((natalMoonSign + 7) % 12, (natalLagna + 7) % 12)
        val suits = LAGNAS.getValue(purpose)
        return cuts.zipWithNext().filter { (a, b) -> b - a > 30 * SECOND }.map { (a, b) ->
            val mid = (a + b) / 2
            val lagna = Derivation.signIndex(eph.ascendantSidereal(mid, place.lat, place.lon))
            val flags = kaals.filterValues { (s, e) -> mid >= s && mid < e }.keys.toMutableSet()
            if (lagna in ashtama) flags += HourFlag.ASHTAMA_LAGNA
            if (lagna in suits) flags += HourFlag.LAGNA_SUITS
            val quality = when {
                flags.any { it in AVOID } -> HourQuality.AVOID
                HourFlag.LAGNA_SUITS in flags && HourFlag.ABHIJIT in flags -> HourQuality.BEST
                HourFlag.LAGNA_SUITS in flags || HourFlag.ABHIJIT in flags -> HourQuality.GOOD
                else -> HourQuality.OKAY
            }
            HourSlot(TimeWindow(instant(a), instant(b)), lagna, quality, flags)
        }
    }

    private val AVOID = setOf(HourFlag.RAHU_KAAL, HourFlag.YAMAGANDA, HourFlag.GULIKA, HourFlag.ASHTAMA_LAGNA)

    private fun instant(jd: Double): Instant = PanchangEngine.instant(jd)
}
