package com.astroveda.core

/**
 * Fixed Vedic definitions — 12 rashis, 27 nakshatras, graha metadata.
 * Ported verbatim from engine/kundli/constants.py. Not tunable config.
 */
object AstroConstants {

    val SIGNS = listOf(
        "Mesha", "Vrishabha", "Mithuna", "Karka", "Simha", "Kanya",
        "Tula", "Vrishchika", "Dhanu", "Makara", "Kumbha", "Meena",
    )

    val SIGNS_EN = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    const val NAKSHATRA_ARC = 360.0 / 27.0    // 13.333...
    const val PADA_ARC = NAKSHATRA_ARC / 4.0  // 3.333...

    val NAKSHATRAS = listOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra",
        "Punarvasu", "Pushya", "Ashlesha", "Magha", "Purva Phalguni",
        "Uttara Phalguni", "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha",
        "Jyeshtha", "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana",
        "Dhanishta", "Shatabhisha", "Purva Bhadrapada", "Uttara Bhadrapada",
        "Revati",
    )

    // Vimshottari lords, one per nakshatra, repeating every 9.
    val NAKSHATRA_LORDS = listOf(
        "Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn",
        "Mercury",
    )
}

/** Grahas the engine computes. RAHU_MEAN = mean lunar node; Ketu = Rahu + 180. */
enum class Body(val displayName: String) {
    SUN("Sun"),
    MOON("Moon"),
    MARS("Mars"),
    MERCURY("Mercury"),
    JUPITER("Jupiter"),
    VENUS("Venus"),
    SATURN("Saturn"),
    RAHU_MEAN("Rahu"),
}
