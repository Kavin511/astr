package com.astroveda.core

import java.time.Instant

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

    /** Julian Day in UT for an instant (JD 2440587.5 = the Unix epoch). */
    fun julianDayUt(instant: Instant): Double =
        instant.toEpochMilli() / VimshottariDasha.MILLIS_PER_DAY + 2440587.5

    /**
     * Julian Day (UT) of the first rise or set of [body] at or after [jdUtFrom]
     * at sea level, or null when the body does not rise or set (circumpolar).
     * [mode] picks the point of the disc that touches the horizon.
     */
    fun riseSet(
        jdUtFrom: Double,
        body: Body,
        lat: Double,
        lon: Double,
        event: RiseSet,
        mode: RiseSetMode = RiseSetMode.UPPER_LIMB_REFRACTED,
    ): Double?

    /** The first eclipse of [kind] whose maximum falls after [jdUtFrom], and whether it is visible at the place. */
    fun nextEclipse(jdUtFrom: Double, kind: EclipseKind, lat: Double, lon: Double): Eclipse
}

enum class EclipseKind { SOLAR, LUNAR }

enum class EclipseType { TOTAL, ANNULAR, HYBRID, PARTIAL, PENUMBRAL }

/** [maximumJdUt] is the global maximum; [visible] is true when any phase can be seen from the place. */
data class Eclipse(val kind: EclipseKind, val maximumJdUt: Double, val type: EclipseType, val visible: Boolean)

enum class RiseSet { RISE, SET }

/**
 * Horizon convention for [Ephemeris.riseSet]: the disc's upper limb with
 * standard atmospheric refraction (civil sunrise), or the disc centre on the
 * geometric horizon (Drik Panchang's moonrise and moonset).
 */
enum class RiseSetMode { UPPER_LIMB_REFRACTED, CENTRE_UNREFRACTED }

/** Sidereal longitude (deg) and speed (deg/day; negative = retrograde). */
data class BodyPosition(val longitude: Double, val speed: Double)
