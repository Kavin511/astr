package com.astroveda.core

import kotlin.math.abs

/**
 * What a score [Factor] is about. Each kind has one why-line template in
 * [ScorePhrases.why]; the declaration order breaks ties between equally
 * weighted factors, timely (transit, dasha) before natal.
 */
enum class FactorKind {
    TRANSIT_GOOD, TRANSIT_HARD,
    DASHA_SUPPORT, ANTAR_SUPPORT, DASHA_DUSTHANA,
    LORD_STRONG, LORD_WEAK, LORD_WELL_PLACED, LORD_DUSTHANA,
    BENEFIC_ASPECT, MALEFIC_ASPECT,
    KARAKA_STRONG, KARAKA_WEAK,
}

/**
 * One signed contribution to an area score. [house] is the ruled or aspected
 * natal house for lord and aspect kinds, the house from the natal Moon for
 * transits, and null for karaka and dasha kinds.
 */
internal data class Factor(val kind: FactorKind, val planet: String, val house: Int?, val weight: Int)

/** An area score split into natal promise, dasha and transit parts. */
internal data class ScoredArea(
    val area: LifeArea,
    val natal: Int,
    val dasha: Int,
    val transit: Int,
    val factors: List<Factor>,
) {
    val score: Int get() = (50 + natal + dasha + transit).coerceIn(5, 95)

    /**
     * Why-line candidates, best first: factors pulling the score the way it
     * went, then the rest, each by descending |weight| and then [FactorKind] order.
     */
    val reasons: List<Factor>
        get() {
            val ranked = factors.sortedWith(
                compareByDescending<Factor> { abs(it.weight) }.thenBy { it.kind.ordinal },
            )
            val rising = score >= 50
            val (with, against) = ranked.partition { if (rising) it.weight > 0 else it.weight < 0 }
            return with + against
        }

    val reason: Factor? get() = reasons.firstOrNull()
}

/**
 * Life-area score = clamp(50 + N + D + T, 5, 95), where N is the natal promise
 * of the area's houses and karakas (±20), D the running Vimshottari dasha
 * (±15) and T the transits counted from the natal Moon (±15), each planet
 * weighted by the caller.
 */
internal object AreaScorer {

    private class Spec(val houses: List<Int>, val karakas: List<String>)

    private val SPECS = mapOf(
        LifeArea.OVERALL to Spec(listOf(1, 9), listOf("Moon")),
        LifeArea.LOVE to Spec(listOf(5, 7), listOf("Venus", "Moon")),
        LifeArea.CAREER to Spec(listOf(10), listOf("Sun", "Saturn", "Mercury")),
        LifeArea.HEALTH to Spec(listOf(1, 6), listOf("Sun", "Mars")),
        LifeArea.MONEY to Spec(listOf(2, 11), listOf("Jupiter", "Venus")),
    )

    private val KENDRA_TRIKONA = setOf(1, 4, 5, 7, 9, 10)
    private val DUSTHANA = setOf(6, 8, 12)

    /** Houses from the natal Moon where each planet's transit is classically good (gochara). */
    private val GOOD_TRANSIT = mapOf(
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

    const val NATAL_LIMIT = 20
    const val DASHA_LIMIT = 15
    const val TRANSIT_LIMIT = 15

    /**
     * Scores [area]. [maha]/[antar] are the running dasha lords (null when
     * unknown), [transitSigns] maps planet names to transit sign indices and
     * [weights] gives each counted transit planet's weight; a planet weighted
     * above 1 is a driver of the period and also scores ±2 when it transits
     * one of the area's houses.
     */
    fun score(
        chart: Chart,
        area: LifeArea,
        maha: String?,
        antar: String?,
        transitSigns: Map<String, Int>,
        weights: Map<String, Int>,
    ): ScoredArea {
        val spec = SPECS.getValue(area)
        val promise = spec.houses.filter { it !in DUSTHANA }
        val natal = natalFactors(chart, promise, spec.karakas)
        val significators = promise.map { ChartInsights.houseLord(chart, it) }.toSet() + spec.karakas
        val dasha = dashaFactors(chart, significators, maha, antar)
        val transit = transitFactors(chart, spec.houses, transitSigns, weights)
        return ScoredArea(
            area = area,
            natal = natal.sumOf { it.weight }.coerceIn(-NATAL_LIMIT, NATAL_LIMIT),
            dasha = dasha.sumOf { it.weight }.coerceIn(-DASHA_LIMIT, DASHA_LIMIT),
            transit = transit.sumOf { it.weight }.coerceIn(-TRANSIT_LIMIT, TRANSIT_LIMIT),
            factors = natal + dasha + transit,
        )
    }

    private fun placement(chart: Chart, name: String): Placement? = chart.planets.firstOrNull { it.name == name }

    /** Signed dignity of [planet] in [chart]: exalted +8, own sign +6, debilitated -8 (-2 when cancelled). */
    private fun dignity(chart: Chart, planet: String, signIndex: Int): Int = when {
        VedicInterpreter.isExalted(planet, signIndex) -> 8
        VedicInterpreter.isOwnSign(planet, signIndex) -> 6
        VedicInterpreter.isDebilitated(planet, signIndex) -> if (Yogas.hasNeechaBhanga(chart, planet)) -2 else -8
        else -> 0
    }

    private fun natalFactors(chart: Chart, houses: List<Int>, karakas: List<String>): List<Factor> {
        val out = mutableListOf<Factor>()
        for (house in houses) {
            val lord = ChartInsights.houseLord(chart, house)
            placement(chart, lord)?.let { pl ->
                val d = dignity(chart, lord, pl.signIndex)
                if (d > 0) out += Factor(FactorKind.LORD_STRONG, lord, house, d)
                if (d < 0) out += Factor(FactorKind.LORD_WEAK, lord, house, d)
                when (pl.house) {
                    in KENDRA_TRIKONA -> out += Factor(FactorKind.LORD_WELL_PLACED, lord, house, 4)
                    in DUSTHANA -> out += Factor(FactorKind.LORD_DUSTHANA, lord, house, -5)
                }
            }
            val aspects = Aspects.toHouse(chart, house)
            aspects.filter { it.benefic }.take(2)
                .forEach { out += Factor(FactorKind.BENEFIC_ASPECT, it.planet, house, 3) }
            aspects.filterNot { it.benefic }.take(2)
                .forEach { out += Factor(FactorKind.MALEFIC_ASPECT, it.planet, house, -3) }
        }
        for (karaka in karakas) {
            val pl = placement(chart, karaka) ?: continue
            val d = dignity(chart, karaka, pl.signIndex)
            if (d > 0) out += Factor(FactorKind.KARAKA_STRONG, karaka, null, 4)
            if (d == -8) out += Factor(FactorKind.KARAKA_WEAK, karaka, null, -4)
        }
        return out
    }

    private fun dashaFactors(chart: Chart, significators: Set<String>, maha: String?, antar: String?): List<Factor> {
        val out = mutableListOf<Factor>()
        if (maha != null && maha in significators) out += Factor(FactorKind.DASHA_SUPPORT, maha, null, 8)
        if (antar != null && antar in significators) out += Factor(FactorKind.ANTAR_SUPPORT, antar, null, 5)
        if (maha != null && placement(chart, maha)?.house in DUSTHANA) {
            out += Factor(FactorKind.DASHA_DUSTHANA, maha, null, -4)
        }
        return out
    }

    private fun transitFactors(
        chart: Chart,
        areaHouses: List<Int>,
        transitSigns: Map<String, Int>,
        weights: Map<String, Int>,
    ): List<Factor> {
        val moon = placement(chart, "Moon") ?: return emptyList()
        val out = mutableListOf<Factor>()
        for ((planet, w) in weights) {
            val sign = transitSigns[planet] ?: continue
            if (w <= 0) continue
            val house = Transits.houseFromMoon(sign, moon.signIndex)
            val good = house in GOOD_TRANSIT.getValue(planet)
            val activation = if (w > 1 && house in areaHouses) 2 else 0
            val weight = if (good) w + activation else -(w + activation)
            out += Factor(if (good) FactorKind.TRANSIT_GOOD else FactorKind.TRANSIT_HARD, planet, house, weight)
        }
        return out
    }
}
