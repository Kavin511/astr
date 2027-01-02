package com.astroveda.core

import java.time.Instant
import java.time.OffsetDateTime
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

enum class DayFactorKind { CHANDRABALA, TARABALA, VARA_LORD, MAHADASHA, ANTARDASHA, JUPITER, SADE_SATI }

/**
 * One contribution to the day score. [house] is counted from the natal Moon
 * sign (1..12); [tara] is 1 (Janma) .. 9 (Param Mitra); [relation] is how the
 * natal Moon-sign lord regards the day's lord ([planet]).
 */
data class DayFactor(
    val kind: DayFactorKind,
    val points: Int,
    val planet: String? = null,
    val house: Int? = null,
    val tara: Int? = null,
    val relation: Relation? = null,
    val sadeSati: SadeSatiPhase? = null,
)

/**
 * The day score in force from [from]: [score] in 10..95, the transit Moon's
 * [moonHouse] from the natal Moon, every factor, and [why], the strongest
 * factor pulling the same way as the total.
 */
data class DayScore(
    val from: Instant,
    val score: Int,
    val band: Band,
    val moonHouse: Int,
    val factors: List<DayFactor>,
    val why: DayFactor,
    val newStarts: Boolean = true,
)

data class Hora(val lord: String, val window: TimeWindow)

/**
 * Today's lucky colour (ruled by [colourPlanet]) and number (ruled by
 * [numberPlanet]), plus [horas]: the lagna lord's horas of the day that
 * touch no Rahu kaal, Yamaganda or Gulika, in order.
 */
data class DailyLucky(
    val colourKey: String,
    val colourPlanet: String,
    val number: Int,
    val numberPlanet: String,
    val horas: List<Hora>,
) {
    /** The first lucky hora not yet over at [t]. */
    fun horaAfter(t: Instant): Hora? = horas.firstOrNull { t.isBefore(it.window.end) }
}

/**
 * A personal outlook for one Panchang day. [segments] start at sunrise and
 * again at each Moon sign or nakshatra change before the next sunrise.
 */
data class DayOutlook(val varaLord: String, val segments: List<DayScore>, val lucky: DailyLucky) {

    /** The score in force at [t] (the sunrise score before sunrise). */
    fun at(t: Instant): DayScore = segments.lastOrNull { !t.isBefore(it.from) } ?: segments.first()

    /** The first later segment whose score differs from the one at [t] by [DailyOutlook.SHIFT_POINTS] or more. */
    fun nextShift(t: Instant): DayScore? {
        val current = at(t).score
        return segments.firstOrNull { it.from.isAfter(t) && abs(it.score - current) >= DailyOutlook.SHIFT_POINTS }
    }
}

/**
 * Personal day score from transits to the natal Moon:
 * `clamp(55 + Chandrabala + Tarabala + vara lord + dasha + antardasha + Jupiter + Sade Sati, 10, 95)`.
 * Pass an ephemeris with the chart's own ayanamsa so transit and natal
 * positions share one zodiac.
 */
object DailyOutlook {

    const val SHIFT_POINTS = 10

    /** Chandrabala by the transit Moon's house (1..12) from the natal Moon. */
    val CHANDRABALA_POINTS = listOf(10, 0, 12, -6, 0, 12, 10, -18, 2, 12, 15, -8)

    /** Tarabala by tara 1..9 (Janma, Sampat, Vipat, Kshema, Pratyari, Sadhaka, Vadha, Mitra, Param Mitra). */
    val TARABALA_POINTS = listOf(-4, 10, -10, 8, -10, 10, -15, 8, 12)

    /** Classical favourable transit houses from the natal Moon. */
    val GOOD_TRANSIT_HOUSES: Map<String, Set<Int>> = mapOf(
        "Sun" to setOf(3, 6, 10, 11),
        "Moon" to setOf(1, 3, 6, 7, 10, 11),
        "Mars" to setOf(3, 6, 11),
        "Mercury" to setOf(2, 4, 6, 8, 10, 11),
        "Jupiter" to setOf(2, 5, 7, 9, 11),
        "Venus" to setOf(1, 2, 3, 4, 5, 8, 9, 11, 12),
        "Saturn" to setOf(3, 6, 11),
        "Rahu" to setOf(3, 6, 11),
        "Ketu" to setOf(3, 6, 11),
    )

    private const val ONE_MINUTE = 1.0 / 1440.0

    /** Tara (1..9) of [transitNakshatra] counted from [natalNakshatra]. */
    fun tara(natalNakshatra: Int, transitNakshatra: Int): Int =
        Math.floorMod(transitNakshatra - natalNakshatra, 27) % 9 + 1

    /**
     * Scores one moment. [transit] maps planet names ("Sun" … "Ketu") to
     * sidereal longitudes; [vara] is the weekday (0 = Sunday); a null dasha
     * lord drops that factor.
     */
    fun score(
        natal: Chart,
        transit: Map<String, Double>,
        vara: Int,
        mahaLord: String?,
        antarLord: String?,
        from: Instant,
    ): DayScore {
        val natalMoon = natal.planet("Moon")
        fun house(planet: String) = Transits.houseFromMoon(
            Transits.signIndexOf(Derivation.norm360(transit.getValue(planet))),
            natalMoon.signIndex,
        )
        fun dasha(kind: DayFactorKind, lord: String, good: Int, bad: Int): DayFactor {
            val h = house(lord)
            return DayFactor(kind, if (h in GOOD_TRANSIT_HOUSES.getValue(lord)) good else bad, planet = lord, house = h)
        }

        val moonHouse = house("Moon")
        val tara = tara(natalMoon.nakshatraIndex, Derivation.nakshatraIndex(Derivation.norm360(transit.getValue("Moon"))))
        val varaLord = LuckyRules.varaLord(vara)
        val relation = PlanetRelations.relation(ChartInsights.signLord(natalMoon.signIndex), varaLord)
        val jupiterHouse = house("Jupiter")
        val phase = when (house("Saturn")) {
            12 -> SadeSatiPhase.RISING
            1 -> SadeSatiPhase.PEAK
            2 -> SadeSatiPhase.SETTING
            else -> SadeSatiPhase.NONE
        }

        val factors = buildList {
            add(DayFactor(DayFactorKind.CHANDRABALA, CHANDRABALA_POINTS[moonHouse - 1], planet = "Moon", house = moonHouse))
            add(DayFactor(DayFactorKind.TARABALA, TARABALA_POINTS[tara - 1], tara = tara))
            val varaPoints = when (relation) {
                Relation.FRIEND -> 5
                Relation.NEUTRAL -> 0
                Relation.ENEMY -> -5
            }
            add(DayFactor(DayFactorKind.VARA_LORD, varaPoints, planet = varaLord, relation = relation))
            mahaLord?.let { add(dasha(DayFactorKind.MAHADASHA, it, 5, -3)) }
            antarLord?.let { add(dasha(DayFactorKind.ANTARDASHA, it, 3, -3)) }
            val jupiterPoints = if (jupiterHouse in GOOD_TRANSIT_HOUSES.getValue("Jupiter")) 5 else -2
            add(DayFactor(DayFactorKind.JUPITER, jupiterPoints, planet = "Jupiter", house = jupiterHouse))
            val sadeSatiPoints = when (phase) {
                SadeSatiPhase.PEAK -> -5
                SadeSatiPhase.RISING, SadeSatiPhase.SETTING -> -3
                SadeSatiPhase.NONE -> 0
            }
            add(DayFactor(DayFactorKind.SADE_SATI, sadeSatiPoints, planet = "Saturn", sadeSati = phase))
        }

        val total = factors.sumOf { it.points }
        val score = (55 + total).coerceIn(10, 95)
        val why = (
            if (total >= 0) factors.filter { it.points > 0 }.maxByOrNull { it.points }
            else factors.filter { it.points < 0 }.minByOrNull { it.points }
        ) ?: factors.first()
        return DayScore(from, score, Band.of(score), moonHouse, factors, why)
    }

    fun compute(eph: Ephemeris, natal: Chart, panchang: Panchang): DayOutlook {
        val sunrise = eph.julianDayUt(panchang.sunrise)
        val nextSunrise = eph.julianDayUt(panchang.nextSunrise)
        val current = runCatching { VimshottariDasha.compute(natal, panchang.sunrise).current }.getOrNull()
        val antar = current?.antarDashas?.firstOrNull {
            !panchang.sunrise.isBefore(OffsetDateTime.parse(it.startDate).toInstant()) &&
                panchang.sunrise.isBefore(OffsetDateTime.parse(it.endDate).toInstant())
        }

        val moon: (Double) -> Double = { Derivation.norm360(eph.bodySidereal(it, Body.MOON).longitude) }
        val changes = (moonCrossings(moon, AstroConstants.NAKSHATRA_ARC, sunrise, nextSunrise) +
            moonCrossings(moon, 30.0, sunrise, nextSunrise)).sorted()
        val starts = mutableListOf(sunrise)
        changes.forEach { if (it - starts.last() > ONE_MINUTE) starts += it }

        val segments = starts.mapIndexed { i, jd ->
            score(
                natal,
                transitAt(eph, if (i == 0) jd else jd + ONE_MINUTE),
                panchang.vara,
                current?.maha?.lord,
                antar?.lord,
                PanchangEngine.instant(jd),
            )
        }
        return DayOutlook(LuckyRules.varaLord(panchang.vara), segments, lucky(natal, panchang))
    }

    /** Lucky colour, number and horas for [natal] on the day of [panchang]. */
    fun lucky(natal: Chart, panchang: Panchang): DailyLucky {
        val varaLord = LuckyRules.varaLord(panchang.vara)
        val moonSignLord = ChartInsights.signLord(natal.planet("Moon").signIndex)
        val lagnaLord = ChartInsights.signLord(natal.ascendant.signIndex)
        val colourPlanet =
            if (PlanetRelations.relation(moonSignLord, varaLord) == Relation.ENEMY) lagnaLord else varaLord
        val numberPlanet = AstroConstants.NAKSHATRA_LORDS[panchang.nakshatras.first().index % 9]
        val avoid = listOf(panchang.rahuKaal, panchang.yamaganda, panchang.gulika)
        return DailyLucky(
            colourKey = LuckyRules.colourKey(colourPlanet),
            colourPlanet = colourPlanet,
            number = LuckyRules.number(numberPlanet),
            numberPlanet = numberPlanet,
            horas = horas(panchang).filter { h -> h.lord == lagnaLord && avoid.none { it.overlaps(h.window) } },
        )
    }

    /** The 24 horas from sunrise: 12 equal parts of the day, then 12 of the night. */
    internal fun horas(panchang: Panchang): List<Hora> {
        val rise = panchang.sunrise.toEpochMilli().toDouble()
        val set = panchang.sunset.toEpochMilli().toDouble()
        val next = panchang.nextSunrise.toEpochMilli().toDouble()
        fun at(ms: Double) = Instant.ofEpochMilli(ms.roundToLong())
        return List(24) { i ->
            val (base, length, k) =
                if (i < 12) Triple(rise, (set - rise) / 12, i) else Triple(set, (next - set) / 12, i - 12)
            Hora(LuckyRules.horaLord(panchang.vara, i), TimeWindow(at(base + k * length), at(base + (k + 1) * length)))
        }
    }

    private fun moonCrossings(moon: (Double) -> Double, arc: Double, from: Double, until: Double): List<Double> {
        val count = Math.round(360.0 / arc).toInt()
        var index = floor(moon(from) / arc).toInt() % count
        var t = from
        val out = ArrayList<Double>(2)
        while (true) {
            index = (index + 1) % count
            t = AngleSearch.after(moon, index * arc, t)
            if (t >= until) return out
            out += t
        }
    }

    private fun transitAt(eph: Ephemeris, jd: Double): Map<String, Double> = buildMap {
        for (body in Body.entries) put(body.displayName, eph.bodySidereal(jd, body).longitude)
        put("Ketu", Derivation.norm360(getValue("Rahu") + 180.0))
    }
}
