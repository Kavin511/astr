package com.astroveda.core

import kotlin.math.floor

/**
 * Pure Vedic derivation: sidereal longitude -> sign / nakshatra / pada / house.
 *
 * This is the deterministic arithmetic layer. It has NO dependency on an
 * ephemeris, so it is fully unit-testable against the golden longitudes exported
 * from the Python reference. Ported from engine/kundli/engine.py `_placement`.
 */
object Derivation {

    fun norm360(deg: Double): Double {
        val d = deg % 360.0
        return if (d < 0) d + 360.0 else d
    }

    fun signIndex(longitude: Double): Int = floor(longitude / 30.0).toInt()

    fun nakshatraIndex(longitude: Double): Int =
        floor(longitude / AstroConstants.NAKSHATRA_ARC).toInt()

    fun pada(longitude: Double): Int {
        val within = longitude % AstroConstants.NAKSHATRA_ARC
        return floor(within / AstroConstants.PADA_ARC).toInt() + 1
    }

    /**
     * Build a [Placement] from a sidereal longitude.
     * @param ascSignIndex the ascendant's sign index, for whole-sign house calc.
     */
    fun placement(
        name: String,
        longitude: Double,
        retrograde: Boolean,
        ascSignIndex: Int,
    ): Placement {
        val lon = norm360(longitude)
        val si = signIndex(lon)
        val ni = nakshatraIndex(lon)
        val house = ((si - ascSignIndex) % 12 + 12) % 12 + 1
        return Placement(
            name = name,
            longitude = lon,
            signIndex = si,
            sign = AstroConstants.SIGNS[si],
            signEn = AstroConstants.SIGNS_EN[si],
            degreesInSign = lon - si * 30.0,
            nakshatraIndex = ni,
            nakshatra = AstroConstants.NAKSHATRAS[ni],
            pada = pada(lon),
            nakshatraLord = AstroConstants.NAKSHATRA_LORDS[ni % 9],
            retrograde = retrograde,
            house = house,
        )
    }
}
