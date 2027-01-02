package com.astroveda.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor

/**
 * Purpose-based day scoring (muhurta) for a natal chart.
 *
 * A day is judged at sunrise: tithi, nakshatra, nitya yoga, karana and vara,
 * the Moon's sign, and the slow planets. Personal strength comes from Tara
 * bala (day nakshatra counted from the birth nakshatra) and Chandra bala (day
 * Moon sign counted from the natal Moon sign). Hard excludes block a day for
 * every purpose. Golden-tested against engine/export_timing_golden.py.
 */
enum class Purpose { GENERAL, CAREER, MARRIAGE, PROPERTY, VEHICLE, FINANCE }

enum class DayFlag {
    CHANDRASHTAMA, NAIDHANA_TARA, RIKTA_TITHI, AMAVASYA, BAD_YOGA, VISHTI,
    MERCURY_RETRO, MARS_RETRO, JUPITER_COMBUST, VENUS_COMBUST,
}

/** Sky facts at one day's sunrise. Indices follow [PanchangEngine]: vara 0 = Sunday, tithi 0..29, karanaType 0..10. */
data class DayFacts(
    val date: LocalDate,
    val sunrise: Instant,
    val sunset: Instant,
    val rahuKaal: TimeWindow,
    val vara: Int,
    val tithi: Int,
    val nakshatra: Int,
    val yoga: Int,
    val karanaType: Int,
    val moonSign: Int,
    val sunSign: Int,
    val jupiterSign: Int,
    val saturnSign: Int,
    val rahuSign: Int,
    val mercuryRetro: Boolean,
    val marsRetro: Boolean,
    val jupiterCombust: Boolean,
    val venusCombust: Boolean,
)

/** [scores] is null for a purpose when the day is [blocked]. */
data class MuhurtaDay(
    val facts: DayFacts,
    val tara: Int,
    val chandraBala: Int,
    val base: Int,
    val backdrop: Int,
    val blocked: Boolean,
    val flags: Set<DayFlag>,
    val scores: Map<Purpose, Int?>,
)

/** False on a blocked day, and when no purpose scores high enough to be listed. */
val MuhurtaDay.suitsNewStarts: Boolean get() = !blocked && Muhurta.goodFor(this).isNotEmpty()

/** On a day that does not suit new starts no segment reads as favourable; scores are unchanged. */
fun DayOutlook.heldFor(day: MuhurtaDay): DayOutlook =
    if (day.suitsNewStarts) this else copy(
        segments = segments.map {
            it.copy(band = if (it.band == Band.FAVOURABLE) Band.MIXED else it.band, newStarts = false)
        },
    )

/** Moon houses whose transit phrase encourages starting something. */
private val START_HOUSES = setOf(1, 3)

/** The transit phrase for the Moon's [house], or null if it would encourage a start on a day without [newStarts]. */
fun Phrases.transitLine(house: Int, newStarts: Boolean): String? =
    transitHouse.getOrNull(house - 1)?.takeIf { newStarts || house !in START_HOUSES }

object Muhurta {

    private const val VISHTI = 6
    private val TARA_SCORE = intArrayOf(-1, 2, -2, 2, -2, 2, -4, 2, 2)
    private val CHANDRA_SCORE = intArrayOf(0, 1, 0, 2, -1, 0, 2, 2, -5, 0, 2, 2, -2)
    private val BAD_YOGAS = setOf(0, 5, 8, 9, 12, 14, 16, 18, 26)
    private val HARSH_NAKSHATRAS = setOf(1, 2, 5, 8, 9, 10, 15, 17, 19, 24)

    /** Tamil solar months by the Sun's sidereal sign: Aadi = Karka, Purattasi = Kanya, Margazhi = Dhanu. */
    const val AADI = 3
    const val PURATTASI = 5
    const val MARGAZHI = 8

    private class Rule(val nakshatras: Set<Int>, val weekday: Map<Int, Int>)

    private val RULES = mapOf(
        Purpose.CAREER to Rule(setOf(0, 7, 12, 3, 11, 20, 25, 4, 13, 16, 26, 21, 22, 6, 14), mapOf(0 to 1, 1 to 1, 3 to 2, 4 to 2, 5 to 1)),
        Purpose.MARRIAGE to Rule(setOf(3, 4, 9, 11, 12, 14, 16, 18, 20, 25, 26), mapOf(1 to 1, 3 to 2, 4 to 2, 5 to 2, 0 to 1)),
        Purpose.PROPERTY to Rule(setOf(3, 4, 7, 11, 20, 25, 12, 13, 14, 16, 21, 22, 23, 26), mapOf(1 to 1, 3 to 1, 4 to 2, 5 to 2)),
        Purpose.VEHICLE to Rule(setOf(0, 4, 6, 7, 12, 13, 14, 16, 21, 22, 23, 26), mapOf(1 to 1, 3 to 1, 4 to 1, 5 to 2)),
        Purpose.FINANCE to Rule(setOf(0, 7, 12, 6, 14, 21, 22, 23, 3, 4, 13, 16, 26, 11, 20, 25), mapOf(3 to 2, 4 to 2, 5 to 1)),
        Purpose.GENERAL to Rule(emptySet(), emptyMap()),
    )

    fun tara(dayNakshatra: Int, birthNakshatra: Int): Int = Math.floorMod(dayNakshatra - birthNakshatra, 27) % 9

    fun facts(eph: Ephemeris, date: LocalDate, place: Place): DayFacts {
        val midnight = eph.julianDayUt(date.atStartOfDay(ZoneId.of(place.tz)).toInstant())
        val rise = eph.riseSet(midnight, Body.SUN, place.lat, place.lon, RiseSet.RISE)
            ?: throw IllegalStateException("The Sun does not rise at ${place.lat}, ${place.lon}")
        val set = eph.riseSet(rise, Body.SUN, place.lat, place.lon, RiseSet.SET)
            ?: throw IllegalStateException("The Sun does not set at ${place.lat}, ${place.lon}")
        fun lon(b: Body) = Derivation.norm360(eph.bodySidereal(rise, b).longitude)
        val sun = lon(Body.SUN)
        val moon = lon(Body.MOON)
        val elong = Derivation.norm360(moon - sun)
        val vara = date.dayOfWeek.value % 7
        val part = PanchangEngine.RAHU_KAAL_PART[vara]
        val eighth = (set - rise) / 8
        return DayFacts(
            date = date,
            sunrise = PanchangEngine.instant(rise),
            sunset = PanchangEngine.instant(set),
            rahuKaal = TimeWindow(PanchangEngine.instant(rise + (part - 1) * eighth), PanchangEngine.instant(rise + part * eighth)),
            vara = vara,
            tithi = floor(elong / 12.0).toInt() % 30,
            nakshatra = Derivation.nakshatraIndex(moon) % 27,
            yoga = Derivation.nakshatraIndex(Derivation.norm360(moon + sun)) % 27,
            karanaType = PanchangEngine.karanaType(floor(elong / 6.0).toInt() % 60),
            moonSign = Derivation.signIndex(moon),
            sunSign = Derivation.signIndex(sun),
            jupiterSign = Derivation.signIndex(lon(Body.JUPITER)),
            saturnSign = Derivation.signIndex(lon(Body.SATURN)),
            rahuSign = Derivation.signIndex(lon(Body.RAHU_MEAN)),
            mercuryRetro = eph.bodySidereal(rise, Body.MERCURY).speed < 0,
            marsRetro = eph.bodySidereal(rise, Body.MARS).speed < 0,
            jupiterCombust = TransitSearch.isCombust(eph, Body.JUPITER, rise),
            venusCombust = TransitSearch.isCombust(eph, Body.VENUS, rise),
        )
    }

    fun score(f: DayFacts, natalMoonSign: Int, birthNakshatra: Int): MuhurtaDay {
        val tara = tara(f.nakshatra, birthNakshatra)
        val chandra = Gochara.house(natalMoonSign, f.moonSign)
        val flags = mutableSetOf<DayFlag>()
        var base = TARA_SCORE[tara] + CHANDRA_SCORE[chandra]
        val rikta = f.tithi % 15 in setOf(3, 8, 13)
        if (rikta) { base -= 3; flags += DayFlag.RIKTA_TITHI }
        if (f.tithi == 29) { base -= 4; flags += DayFlag.AMAVASYA }
        if (f.tithi == 14) base += 1
        if (f.tithi in 25..28) base -= 1
        if (f.tithi < 15) base += 1
        if (f.yoga in BAD_YOGAS) { base -= 2; flags += DayFlag.BAD_YOGA }
        if (f.karanaType == VISHTI) { base -= 2; flags += DayFlag.VISHTI }
        if (f.nakshatra in HARSH_NAKSHATRAS) base -= 2
        if (f.vara == 2 || f.vara == 6) base -= 1
        if (chandra == 8) flags += DayFlag.CHANDRASHTAMA
        if (tara == 6) flags += DayFlag.NAIDHANA_TARA
        if (f.mercuryRetro) flags += DayFlag.MERCURY_RETRO
        if (f.marsRetro) flags += DayFlag.MARS_RETRO
        if (f.jupiterCombust) flags += DayFlag.JUPITER_COMBUST
        if (f.venusCombust) flags += DayFlag.VENUS_COMBUST
        val blocked = chandra == 8 || tara == 6 || f.tithi == 29 || rikta
        val backdrop = Gochara.backdrop(f.jupiterSign, f.saturnSign, f.rahuSign, natalMoonSign)
        val scores = Purpose.entries.associateWith { p ->
            if (blocked) null else purposeScore(p, f, base + backdrop)
        }
        return MuhurtaDay(f, tara, chandra, base, backdrop, blocked, flags, scores)
    }

    private fun purposeScore(p: Purpose, f: DayFacts, start: Int): Int {
        val rule = RULES.getValue(p)
        var s = start + (if (f.nakshatra in rule.nakshatras) 3 else 0) + (rule.weekday[f.vara] ?: 0)
        when (p) {
            Purpose.MARRIAGE -> {
                if (f.jupiterCombust || f.venusCombust) s -= 6
                if (f.sunSign in setOf(AADI, PURATTASI, MARGAZHI)) s -= 6
            }
            Purpose.PROPERTY -> {
                if (f.sunSign in setOf(AADI, PURATTASI, MARGAZHI)) s -= 4
                if (f.marsRetro) s -= 3
            }
            Purpose.VEHICLE -> {
                if (f.venusCombust) s -= 6
                if (f.marsRetro) s -= 3
                if (f.mercuryRetro) s -= 1
            }
            Purpose.CAREER, Purpose.FINANCE -> if (f.mercuryRetro) s -= 1
            Purpose.GENERAL -> Unit
        }
        return s
    }

    fun calendar(eph: Ephemeris, natal: Chart, place: Place, from: LocalDate, days: Int): List<MuhurtaDay> {
        val moon = natal.planet("Moon")
        return (0 until days).map { score(facts(eph, from.plusDays(it.toLong()), place), moon.signIndex, moon.nakshatraIndex) }
    }

    /** Purposes a day suits, best first: unblocked and scoring at least [threshold]. */
    fun goodFor(day: MuhurtaDay, threshold: Int = 6): List<Purpose> =
        day.scores.filter { (p, s) -> p != Purpose.GENERAL && s != null && s >= threshold }
            .entries.sortedByDescending { it.value }.map { it.key }
}
