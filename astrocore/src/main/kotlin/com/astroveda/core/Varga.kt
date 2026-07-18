package com.astroveda.core

import kotlin.math.floor

/**
 * Divisional (Varga) chart computation.
 *
 * Implements the classical Parasari D9 (Navamsa) and D10 (Dasamsa) rules and
 * synthesizes a full [Chart] whose ascendant + planets carry the divisional
 * sign so existing renderers (NorthIndianChart, planet tables) can display
 * the varga directly.
 *
 * # D9 — Navamsa
 * Each 30° rashi is split into 9 parts of 3°20' each. The starting sign of
 * the navamsa count depends on the source sign's element (chara/sthira/dvi):
 *  - Movable (Aries, Cancer, Libra, Capricorn)   → start = same sign
 *  - Fixed   (Taurus, Leo,  Scorpio, Aquarius)   → start = 9th sign (s + 8)
 *  - Dual    (Gemini, Virgo, Sag,     Pisces)    → start = 5th sign (s + 4)
 * navamsaSign = (start + part) mod 12
 *
 * # D10 — Dasamsa
 * Each 30° rashi is split into 10 parts of 3° each. Starting sign depends on
 * the source sign's parity:
 *  - Odd  signs (Aries, Gemini, Leo, Libra, Sag, Aquarius — s even)  → start = same sign
 *  - Even signs (Taurus, Cancer, Virgo, Scorpio, Cap, Pisces — s odd) → start = 9th sign (s + 8)
 * dasamsaSign = (start + part) mod 12
 *
 * # Longitude synthesis
 * A divisional chart primarily cares about the SIGN each body falls into; the
 * exact position within the divisional sign has no classical significance for
 * D1-style whole-sign house rendering. To produce a [Chart] compatible with
 * [Derivation.placement] and downstream tables we synthesize
 *     syntheticLongitude = divisionalSignIndex * 30 + 15
 * i.e. a mid-sign placeholder. Nakshatra/pada fields on a varga Placement are
 * therefore derived from this placeholder and should be interpreted with care —
 * varga nakshatra is not classically meaningful. The signIndex / house fields
 * ARE meaningful and are what the North-Indian chart renders.
 */
object Varga {

    /** Element classes used by the navamsa start-sign rule. */
    private const val MOVABLE = 0   // chara:      s % 3 == 0
    private const val FIXED = 1     // sthira:     s % 3 == 1
    private const val DUAL = 2      // dvisvabhava: s % 3 == 2

    /**
     * Sign index (0..11) of the navamsa the given sidereal [longitude] falls into.
     * Longitude is normalized into [0,360) before computation.
     */
    fun navamsaSignIndex(longitude: Double): Int {
        val lon = Derivation.norm360(longitude)
        val s = Derivation.signIndex(lon)
        val degInSign = lon - s * 30.0
        val part = floor(degInSign / (30.0 / 9.0)).toInt().coerceIn(0, 8)
        val start = when (s % 3) {
            MOVABLE -> s
            FIXED -> (s + 8) % 12
            else /* DUAL */ -> (s + 4) % 12
        }
        return (start + part) % 12
    }

    /**
     * Sign index (0..11) of the dasamsa the given sidereal [longitude] falls into.
     * Longitude is normalized into [0,360) before computation.
     */
    fun dasamsaSignIndex(longitude: Double): Int {
        val lon = Derivation.norm360(longitude)
        val s = Derivation.signIndex(lon)
        val degInSign = lon - s * 30.0
        val part = floor(degInSign / (30.0 / 10.0)).toInt().coerceIn(0, 9)
        // Odd signs (1st, 3rd, ... = index 0,2,4,...) start from themselves;
        // even signs start from the 9th from themselves.
        val start = if (s % 2 == 0) s else (s + 8) % 12
        return (start + part) % 12
    }

    /**
     * Compute the divisional chart of the given [division] from a natal [chart].
     *
     * Supported divisions: 1 (returns [chart] unchanged), 9 (Navamsa), 10 (Dasamsa).
     * Any other value throws [IllegalArgumentException].
     *
     * The resulting Chart re-uses the input, julianDayUt and ayanamsa of the
     * source; its ascendant + planets carry the divisional sign (see class doc
     * for how longitudes are synthesized). Planet .name and .retrograde are
     * preserved from the source chart.
     */
    fun divisional(chart: Chart, division: Int): Chart {
        return when (division) {
            1 -> chart
            9 -> project(chart, ::navamsaSignIndex)
            10 -> project(chart, ::dasamsaSignIndex)
            else -> throw IllegalArgumentException(
                "Unsupported varga division=$division (only 1, 9, 10 are implemented)"
            )
        }
    }

    /**
     * Project every placement of [chart] into the divisional sign given by
     * [signFn] and re-run [Derivation.placement] so the returned Chart has
     * fully populated Placement fields (sign, nakshatra, house, ...).
     */
    private fun project(chart: Chart, signFn: (Double) -> Int): Chart {
        val vargaAscSign = signFn(chart.ascendant.longitude)
        val vargaAscLon = vargaAscSign * 30.0 + 15.0

        val ascendant = Derivation.placement(
            name = chart.ascendant.name,
            longitude = vargaAscLon,
            retrograde = chart.ascendant.retrograde,
            ascSignIndex = vargaAscSign,
        )

        val planets = chart.planets.map { p ->
            val si = signFn(p.longitude)
            val syntheticLon = si * 30.0 + 15.0
            Derivation.placement(
                name = p.name,
                longitude = syntheticLon,
                retrograde = p.retrograde,
                ascSignIndex = vargaAscSign,
            )
        }

        return Chart(
            input = chart.input,
            julianDayUt = chart.julianDayUt,
            ayanamsa = chart.ayanamsa,
            ascendant = ascendant,
            planets = planets,
        )
    }
}
