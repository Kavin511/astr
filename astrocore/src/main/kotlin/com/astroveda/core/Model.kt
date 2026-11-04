package com.astroveda.core

/**
 * Domain model for the on-device Vedic astrology engine.
 *
 * Ported from the validated Python reference (engine/). Field names mirror the
 * reference so golden-vector tests can compare directly.
 */

/** Local wall-clock birth time at [tz], plus geographic coordinates. */
data class BirthInput(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int,
    val tz: String,       // IANA zone, e.g. "Asia/Kolkata"
    val lat: Double,      // decimal degrees, north +
    val lon: Double,      // decimal degrees, east +
    val name: String = "",
)

/** A body (or the ascendant) placed in the sidereal zodiac. */
data class Placement(
    val name: String,
    val longitude: Double,       // sidereal ecliptic longitude 0..360
    val signIndex: Int,          // 0..11
    val sign: String,            // rashi (Sanskrit)
    val signEn: String,
    val degreesInSign: Double,   // 0..30
    val nakshatraIndex: Int,     // 0..26
    val nakshatra: String,
    val pada: Int,               // 1..4
    val nakshatraLord: String,
    val retrograde: Boolean,
    val house: Int,              // 1..12 whole-sign, relative to lagna
)

/** A full natal chart (rashi / D1). */
data class Chart(
    val input: BirthInput,
    val julianDayUt: Double,
    val ayanamsa: Double,
    val ascendant: Placement,
    val planets: List<Placement>,
) {
    fun planet(name: String): Placement = planets.first { it.name == name }
}

/** One of the eight kootas of Guna Milan. */
data class KootaResult(
    val name: String,
    val score: Double,
    val max: Double,
    val detail: String,
    val facts: KootaFacts,
)

/** Mangal Dosha (Manglik) outcome for a pair. */
data class MangalResult(
    val groomManglik: Boolean,
    val brideManglik: Boolean,
    val groomMarsHouse: Int,
    val brideMarsHouse: Int,
    val verdict: String,
)

/** Full Guna Milan result. */
data class MatchResult(
    val total: Double,
    val maximum: Double,
    val kootas: List<KootaResult>,
    val mangal: MangalResult,
    val verdict: String,
    val band: MatchBand,
)
