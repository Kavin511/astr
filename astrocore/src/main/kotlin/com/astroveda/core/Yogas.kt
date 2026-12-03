package com.astroveda.core

/**
 * Deterministic detection of classical Jyotish yogas (planetary combinations)
 * from a [Chart]. Pure logic — no ephemeris, no time, no Android — so the same
 * chart always yields the same yogas and the whole object is JVM-unit-testable.
 *
 * Only well-defined, whole-sign-computable yogas are detected here; each maps to
 * a stable [Yoga.key] that the [VedicInterpreter] turns into localized prose via
 * the [Phrases] `yogaName` / `yogaDesc` maps.
 *
 * Rulerships come from [ChartInsights.signLord]; exaltation/own-sign tables are
 * the classical seven-planet scheme (nodes carry no dignity here).
 */
object Yogas {

    /** Exaltation sign index per planet; debilitation is the opposite sign. */
    internal val EXALT = mapOf(
        "Sun" to 0, "Moon" to 1, "Mars" to 9, "Mercury" to 5,
        "Jupiter" to 3, "Venus" to 11, "Saturn" to 6,
    )

    /** Own signs per planet (signIndex 0..11). */
    internal val OWN = mapOf(
        "Sun" to setOf(4), "Moon" to setOf(3), "Mars" to setOf(0, 7),
        "Mercury" to setOf(2, 5), "Jupiter" to setOf(8, 11),
        "Venus" to setOf(1, 6), "Saturn" to setOf(9, 10),
    )

    /** The Pancha Mahapurusha planet -> yoga-key mapping. */
    private val MAHAPURUSHA = mapOf(
        "Mars" to "ruchaka", "Mercury" to "bhadra", "Jupiter" to "hamsa",
        "Venus" to "malavya", "Saturn" to "sasa",
    )

    private val KENDRAS = setOf(1, 4, 7, 10)

    /** A detected yoga: a stable [key] plus the planets that form it. */
    data class Yoga(val key: String, val planets: List<String> = emptyList())

    private fun place(chart: Chart, name: String): Placement? =
        chart.planets.firstOrNull { it.name == name }

    /** Whole-sign house of [sign] counted from [fromSign] (1..12). */
    private fun houseFrom(fromSign: Int, sign: Int): Int =
        ((sign - fromSign + 12) % 12) + 1

    private fun debilSign(planet: String): Int? = EXALT[planet]?.let { (it + 6) % 12 }

    /**
     * True when [planet] is debilitated in [chart] but its weakness is cancelled
     * by a classical Neecha Bhanga rule (dispositor angular or exalted, or the
     * sign's exaltation-lord angular). Used both to flag the raja yoga and to
     * soften the dignity clause so a debilitated planet reads as "struggle then
     * rise" rather than flat weakness.
     */
    fun hasNeechaBhanga(chart: Chart, planet: String): Boolean {
        val pl = place(chart, planet) ?: return false
        val debil = debilSign(planet) ?: return false
        if (pl.signIndex != debil) return false

        val moon = place(chart, "Moon")
        fun angular(p: Placement?): Boolean {
            if (p == null) return false
            if (p.house in KENDRAS) return true
            return moon != null && houseFrom(moon.signIndex, p.signIndex) in KENDRAS
        }

        // Rule 1: the dispositor (lord of the debilitation sign) is angular.
        val dispositor = place(chart, ChartInsights.signLord(pl.signIndex))
        if (angular(dispositor)) return true
        // Rule 2: the dispositor is itself exalted.
        if (dispositor != null && EXALT[dispositor.name] == dispositor.signIndex) return true
        // Rule 3: the planet exalted in this sign is angular.
        val exaltLord = EXALT.entries.firstOrNull { it.value == pl.signIndex }?.key
        if (exaltLord != null && angular(place(chart, exaltLord))) return true
        return false
    }

    /** All yogas present in [chart], in display priority order. */
    fun detect(chart: Chart): List<Yoga> {
        val out = mutableListOf<Yoga>()

        // Pancha Mahapurusha: benefic/malefic in own or exaltation sign AND angular.
        for ((planet, key) in MAHAPURUSHA) {
            val pl = place(chart, planet) ?: continue
            val dignified = pl.signIndex == EXALT[planet] || pl.signIndex in (OWN[planet] ?: emptySet())
            if (dignified && pl.house in KENDRAS) out += Yoga(key, listOf(planet))
        }

        // Budha-Aditya: Sun and Mercury in the same sign (same whole-sign house).
        val sun = place(chart, "Sun"); val mercury = place(chart, "Mercury")
        if (sun != null && mercury != null && sun.house == mercury.house) {
            out += Yoga("budhaAditya", listOf("Sun", "Mercury"))
        }

        // Gaja Kesari: Jupiter in a kendra from the Moon.
        val moon = place(chart, "Moon"); val jupiter = place(chart, "Jupiter")
        if (moon != null && jupiter != null &&
            houseFrom(moon.signIndex, jupiter.signIndex) in KENDRAS
        ) {
            out += Yoga("gajaKesari", listOf("Jupiter", "Moon"))
        }

        // Chandra-Mangala: Moon conjunct Mars (same house).
        val mars = place(chart, "Mars")
        if (moon != null && mars != null && moon.house == mars.house) {
            out += Yoga("chandraMangala", listOf("Moon", "Mars"))
        }

        // Neecha Bhanga Raja Yoga: any cancelled debilitation.
        for (planet in EXALT.keys) {
            if (hasNeechaBhanga(chart, planet)) out += Yoga("neechaBhanga", listOf(planet))
        }

        // Kemadruma: Moon with no planet in the 2nd/12th from it and none angular
        // to it. Cancelled when a planet does sit angular to the Moon.
        if (moon != null) {
            val classical = chart.planets.filter { it.name in EXALT.keys && it.name != "Moon" }
            val flanked = classical.any {
                val h = houseFrom(moon.signIndex, it.signIndex); h == 2 || h == 12
            }
            val angular = classical.any { houseFrom(moon.signIndex, it.signIndex) in KENDRAS }
            if (!flanked) {
                out += Yoga(if (angular) "kemadrumaCancelled" else "kemadruma", listOf("Moon"))
            }
        }

        return out
    }
}
