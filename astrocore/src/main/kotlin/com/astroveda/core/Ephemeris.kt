package com.astroveda.core

/**
 * The astronomy seam.
 *
 * Everything above this interface (derivation, matchmaking) is pure and tested
 * against golden vectors. The implementation — a Swiss Ephemeris backend
 * configured for Lahiri ayanamsa + sidereal + mean node — is a separate slice.
 * Splitting it here keeps the trust-critical config in one place and lets the
 * Vedic logic be validated independently of the ephemeris.
 *
 * All longitudes returned are SIDEREAL (ayanamsa already applied), degrees 0..360.
 */
interface Ephemeris {
    /** Julian Day in UT for the birth (handles local -> UT incl. historical DST). */
    fun julianDayUt(birth: BirthInput): Double

    /** Ayanamsa (degrees) applied at [jdUt] — for display/audit. */
    fun ayanamsa(jdUt: Double): Double

    /** Sidereal longitude of the ascendant (lagna) at [jdUt] for the place. */
    fun ascendantSidereal(jdUt: Double, lat: Double, lon: Double): Double

    /** Sidereal position + daily speed of a body. speed < 0 => retrograde. */
    fun bodySidereal(jdUt: Double, body: Body): BodyPosition
}

/** Sidereal longitude (deg) and speed (deg/day; negative = retrograde). */
data class BodyPosition(val longitude: Double, val speed: Double)
