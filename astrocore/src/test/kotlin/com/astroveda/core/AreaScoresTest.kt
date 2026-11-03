package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The N + D + T area score: component limits, classical factors and why-line choice. */
class AreaScoresTest {

    private val dayWeights = mapOf(
        "Moon" to 6, "Sun" to 1, "Mars" to 1, "Mercury" to 1, "Jupiter" to 1,
        "Venus" to 1, "Saturn" to 1, "Rahu" to 1, "Ketu" to 1,
    )

    private fun place(name: String, sign: Int, ascSign: Int): Placement {
        val lon = sign * 30.0 + 15.0
        val nak = (lon / AstroConstants.NAKSHATRA_ARC).toInt()
        return Placement(
            name, lon, sign, AstroConstants.SIGNS[sign], AstroConstants.SIGNS_EN[sign], 15.0,
            nak, AstroConstants.NAKSHATRAS[nak], 1, AstroConstants.NAKSHATRA_LORDS[nak % 9], false,
            Transits.houseFromMoon(sign, ascSign),
        )
    }

    /** A whole-sign chart with [ascSign] rising and each named planet in the given sign. */
    private fun chartOf(ascSign: Int, vararg planets: Pair<String, Int>) = Chart(
        BirthInput(2000, 1, 1, 0, 0, 0, "UTC", 0.0, 0.0),
        2451544.5, 23.85,
        place("Ascendant", ascSign, ascSign),
        planets.map { (name, sign) -> place(name, sign, ascSign) },
    )

    private fun factor(scored: ScoredArea, kind: FactorKind, planet: String) =
        scored.factors.single { it.kind == kind && it.planet == planet }

    @Test
    fun scoreIsFiftyPlusPartsClampedToFiveAndNinetyFive() {
        assertEquals(50, ScoredArea(LifeArea.LOVE, 0, 0, 0, emptyList()).score)
        assertEquals(72, ScoredArea(LifeArea.LOVE, 12, 8, 2, emptyList()).score)
        assertEquals(95, ScoredArea(LifeArea.LOVE, 20, 15, 15, emptyList()).score)
        assertEquals(5, ScoredArea(LifeArea.LOVE, -20, -15, -15, emptyList()).score)
    }

    @Test
    fun partsStayWithinTheirLimitsAndEveryBandIsReachable() {
        val rnd = Random(1990)
        val planets = LuckyRules.PLANETS
        val periods = listOf(dayWeights, mapOf("Jupiter" to 6, "Saturn" to 6, "Rahu" to 1, "Ketu" to 1), mapOf("Jupiter" to 4, "Saturn" to 4))
        val bands = LifeArea.entries.associateWith { mutableSetOf<Band>() }
        repeat(1500) {
            val chart = chartOf(rnd.nextInt(12), *planets.map { it to rnd.nextInt(12) }.toTypedArray())
            val transit = planets.associateWith { rnd.nextInt(12) }
            val maha = planets.random(rnd)
            val antar = planets.random(rnd)
            for (area in LifeArea.entries) {
                val s = AreaScorer.score(chart, area, maha, antar, transit, periods.random(rnd))
                assertTrue("natal ${s.natal}", s.natal in -AreaScorer.NATAL_LIMIT..AreaScorer.NATAL_LIMIT)
                assertTrue("dasha ${s.dasha}", s.dasha in -AreaScorer.DASHA_LIMIT..AreaScorer.DASHA_LIMIT)
                assertTrue("transit ${s.transit}", s.transit in -AreaScorer.TRANSIT_LIMIT..AreaScorer.TRANSIT_LIMIT)
                assertTrue("score ${s.score}", s.score in 5..95)
                bands.getValue(area) += Band.of(s.score)
            }
        }
        for ((area, seen) in bands) assertEquals("bands reached for $area", Band.entries.toSet(), seen)
    }

    @Test
    fun exaltedLagnaLordInAKendraIsAStrongNatalPromise() {
        // Aries rising, Mars exalted in Capricorn (10th house).
        val chart = chartOf(0, "Mars" to 9, "Moon" to 3)
        val s = AreaScorer.score(chart, LifeArea.OVERALL, null, null, emptyMap(), emptyMap())
        assertEquals(Factor(FactorKind.LORD_STRONG, "Mars", 1, 8), factor(s, FactorKind.LORD_STRONG, "Mars"))
        assertEquals(Factor(FactorKind.LORD_WELL_PLACED, "Mars", 1, 4), factor(s, FactorKind.LORD_WELL_PLACED, "Mars"))
        assertEquals(Factor(FactorKind.LORD_STRONG, "Mars", 1, 8), s.reason)
    }

    @Test
    fun debilitationCountsLessWhenNeechaBhangaCancelsIt() {
        // Leo rising, Sun debilitated in Libra; Moon in Aries, Venus and Saturn not angular.
        val plain = chartOf(4, "Sun" to 6, "Moon" to 0, "Venus" to 2, "Saturn" to 5)
        val plainScore = AreaScorer.score(plain, LifeArea.OVERALL, null, null, emptyMap(), emptyMap())
        assertEquals(-8, factor(plainScore, FactorKind.LORD_WEAK, "Sun").weight)
        assertEquals(-3, factor(plainScore, FactorKind.MALEFIC_ASPECT, "Sun").weight)
        assertEquals(-11, plainScore.natal)
        assertEquals(39, plainScore.score)
        assertEquals(FactorKind.LORD_WEAK, plainScore.reason?.kind)

        // Venus (the dispositor) in Scorpio is a kendra from the lagna: Neecha Bhanga.
        val cancelled = chartOf(4, "Sun" to 6, "Moon" to 0, "Venus" to 7, "Saturn" to 5)
        val cancelledScore = AreaScorer.score(cancelled, LifeArea.OVERALL, null, null, emptyMap(), emptyMap())
        assertEquals(-2, factor(cancelledScore, FactorKind.LORD_WEAK, "Sun").weight)
        assertTrue(cancelledScore.score > plainScore.score)
    }

    @Test
    fun dashaLordsOfTheAreaLiftItAndADusthanaMahaLordWeighsOnIt() {
        // Leo rising: Venus rules the 10th (Taurus); Rahu sits in the 8th (Pisces), Jupiter in the 5th.
        val chart = chartOf(4, "Moon" to 0, "Venus" to 2, "Mercury" to 5, "Rahu" to 11, "Jupiter" to 8)
        fun dasha(maha: String?, antar: String?) =
            AreaScorer.score(chart, LifeArea.CAREER, maha, antar, emptyMap(), emptyMap()).dasha
        assertEquals(8, dasha("Venus", null))
        assertEquals(13, dasha("Venus", "Mercury"))
        assertEquals(0, dasha("Jupiter", "Jupiter"))
        assertEquals(-4, dasha("Rahu", null))
        assertEquals(1, dasha("Rahu", "Mercury"))
        assertEquals(0, dasha(null, null))
    }

    @Test
    fun chandrashtamaScoresBelowAnEleventhHouseMoon() {
        // Natal Moon in Aries; the transiting Moon drives the day.
        val chart = chartOf(0, "Moon" to 0)
        fun day(moonSign: Int, area: LifeArea) =
            AreaScorer.score(chart, area, null, null, mapOf("Moon" to moonSign), dayWeights)
        val eighth = day(7, LifeArea.OVERALL)
        val eleventh = day(10, LifeArea.OVERALL)
        assertEquals(Factor(FactorKind.TRANSIT_HARD, "Moon", 8, -6), eighth.factors.single { it.planet == "Moon" && it.kind == FactorKind.TRANSIT_HARD })
        assertEquals(-6, eighth.transit)
        assertEquals(6, eleventh.transit)
        assertTrue(eighth.score < eleventh.score)
        // The 11th is a money house, so a driving Moon there activates it.
        assertEquals(8, day(10, LifeArea.MONEY).transit)
    }

    @Test
    fun onlyDriversActivateTheAreaHouses() {
        val chart = chartOf(0, "Moon" to 0)
        val background = AreaScorer.score(chart, LifeArea.MONEY, null, null, mapOf("Moon" to 10), mapOf("Moon" to 1))
        assertEquals(1, background.transit)
        val unknownSign = AreaScorer.score(chart, LifeArea.MONEY, null, null, emptyMap(), dayWeights)
        assertEquals(0, unknownSign.transit)
    }

    @Test
    fun reasonFollowsTheScoreDirectionThenWeightThenKindOrder() {
        val factors = listOf(
            Factor(FactorKind.LORD_WELL_PLACED, "Jupiter", 1, 4),
            Factor(FactorKind.TRANSIT_GOOD, "Moon", 11, 4),
            Factor(FactorKind.LORD_WEAK, "Sun", 9, -8),
        )
        val rising = ScoredArea(LifeArea.OVERALL, 2, 0, 0, factors)
        assertEquals(FactorKind.TRANSIT_GOOD, rising.reason?.kind)
        assertEquals(listOf(FactorKind.TRANSIT_GOOD, FactorKind.LORD_WELL_PLACED), rising.reasons.map { it.kind })

        val falling = ScoredArea(LifeArea.OVERALL, -4, 0, 0, factors)
        assertEquals(FactorKind.LORD_WEAK, falling.reason?.kind)
        assertEquals(listOf(FactorKind.LORD_WEAK), falling.reasons.map { it.kind })

        val clampedUp = ScoredArea(LifeArea.OVERALL, 0, 0, 0, listOf(Factor(FactorKind.LORD_WEAK, "Sun", 1, -8)))
        assertTrue(clampedUp.reasons.isEmpty())
        assertEquals(FactorKind.LORD_WEAK, clampedUp.reason?.kind)

        assertEquals(null, ScoredArea(LifeArea.OVERALL, 0, 0, 0, emptyList()).reason)
    }
}
