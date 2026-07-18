package com.astroveda.core

/**
 * Transit analysis — purely arithmetic, no ephemeris.
 *
 * Callers supply the current sidereal transit longitudes (a Map<String, Double>
 * keyed by planet display name, e.g. "Saturn" -> 325.4). The natal [Chart]
 * provides the Moon's sign index, which is the reference point for all classical
 * Vedic transit interpretations (Chandra Kendra / house-from-Moon).
 *
 * Sade Sati: Saturn traversing the 12th, 1st, and 2nd signs from the natal
 * Moon sign. This is the most widely watched Saturn transit in Jyotish; the
 * three phases (Rising, Peak, Setting) each span roughly 2.5 years.
 *
 * Notable hits: Jupiter and Saturn transiting key houses from the natal Moon
 * attract brief, human-readable notes suitable for a predictions card.
 */

/** One notable planet-transit fact relative to the natal Moon sign. */
data class TransitHit(
    val planet: String,
    val transitSign: String,
    val houseFromMoon: Int,   // 1..12 whole-sign, relative to natal Moon sign
    val note: String,
)

/**
 * Sade Sati phase determined by Saturn's current transit sign relative to the
 * natal Moon sign.
 *
 * - RISING  : Saturn is in the 12th sign from natal Moon (approaching the Moon)
 * - PEAK    : Saturn is in the 1st sign (same as natal Moon — most intense)
 * - SETTING : Saturn is in the 2nd sign from natal Moon (departing)
 * - NONE    : Saturn is elsewhere
 */
enum class SadeSatiPhase { NONE, RISING, PEAK, SETTING }

/**
 * Aggregated transit picture for one moment.
 *
 * @param sadeSati      Phase of Sade Sati, or [SadeSatiPhase.NONE].
 * @param sadeSatiNote  Human-readable note (empty string when [sadeSati] is NONE).
 * @param hits          Notable transit hits for Jupiter and Saturn.
 */
data class TransitReport(
    val sadeSati: SadeSatiPhase,
    val sadeSatiNote: String,
    val hits: List<TransitHit>,
)

object Transits {

    /**
     * Produce a [TransitReport] from a natal chart and current transit longitudes.
     *
     * @param natal              The user's natal chart (only Moon's signIndex is used
     *                           for house-from-Moon calculations).
     * @param transitLongitudes  Map of planet name -> sidereal ecliptic longitude
     *                           (0..360). Keys should include at least "Saturn" and
     *                           "Jupiter" for meaningful output. Unknown keys are
     *                           ignored; missing keys produce no hits.
     */
    fun report(natal: Chart, transitLongitudes: Map<String, Double>): TransitReport {
        val moonSignIndex = natal.planet("Moon").signIndex  // 0..11

        val hits = mutableListOf<TransitHit>()

        // --- Saturn ---
        val saturnLon = transitLongitudes["Saturn"]
        val sadeSati: SadeSatiPhase
        val sadeSatiNote: String
        if (saturnLon != null) {
            val saturnSignIndex = signIndexOf(saturnLon)
            val saturnHouse = houseFromMoon(saturnSignIndex, moonSignIndex)
            val saturnSign = AstroConstants.SIGNS_EN[saturnSignIndex]

            sadeSati = when (saturnHouse) {
                12 -> SadeSatiPhase.RISING
                1  -> SadeSatiPhase.PEAK
                2  -> SadeSatiPhase.SETTING
                else -> SadeSatiPhase.NONE
            }

            sadeSatiNote = when (sadeSati) {
                SadeSatiPhase.RISING  ->
                    "Sade Sati Rising — Saturn transiting $saturnSign, your 12th from Moon. " +
                    "A period calling for patience and inner preparation."
                SadeSatiPhase.PEAK   ->
                    "Sade Sati Peak — Saturn transiting $saturnSign, your 1st from Moon. " +
                    "The most intense phase; discipline and perseverance are key."
                SadeSatiPhase.SETTING ->
                    "Sade Sati Setting — Saturn transiting $saturnSign, your 2nd from Moon. " +
                    "Relief is near; consolidate gains and watch speech/finances."
                SadeSatiPhase.NONE    -> ""
            }

            // Always include a Saturn transit hit for context in the predictions card.
            val saturnNote = saturnTransitNote(saturnHouse, saturnSign)
            hits.add(TransitHit("Saturn", saturnSign, saturnHouse, saturnNote))
        } else {
            sadeSati = SadeSatiPhase.NONE
            sadeSatiNote = ""
        }

        // --- Jupiter ---
        val jupiterLon = transitLongitudes["Jupiter"]
        if (jupiterLon != null) {
            val jupiterSignIndex = signIndexOf(jupiterLon)
            val jupiterHouse = houseFromMoon(jupiterSignIndex, moonSignIndex)
            val jupiterSign = AstroConstants.SIGNS_EN[jupiterSignIndex]
            val jupiterNote = jupiterTransitNote(jupiterHouse, jupiterSign)
            hits.add(TransitHit("Jupiter", jupiterSign, jupiterHouse, jupiterNote))
        }

        return TransitReport(
            sadeSati = sadeSati,
            sadeSatiNote = sadeSatiNote,
            hits = hits,
        )
    }

    // -- Internal helpers ---------------------------------------------------

    /** Convert a sidereal ecliptic longitude (0..360) to a sign index (0..11). */
    internal fun signIndexOf(longitude: Double): Int =
        (longitude / 30.0).toInt().coerceIn(0, 11)

    /**
     * Whole-sign house number (1..12) of [transitSignIndex] measured from
     * [moonSignIndex].
     *
     * Formula: ((transitSignIndex - moonSignIndex + 12) mod 12) + 1
     * This gives 1 when the transit sign equals the Moon's sign (same sign),
     * 2 for the next sign, and so on through 12.
     */
    internal fun houseFromMoon(transitSignIndex: Int, moonSignIndex: Int): Int =
        ((transitSignIndex - moonSignIndex + 12) % 12) + 1

    private fun saturnTransitNote(house: Int, sign: String): String = when (house) {
        1  -> "Saturn transiting $sign, your 1st from Moon — restructuring of self and identity."
        2  -> "Saturn transiting $sign, your 2nd from Moon — review spending and communication."
        3  -> "Saturn in your 3rd from Moon — sustained effort on skills and short journeys."
        4  -> "Saturn in your 4th from Moon — domestic responsibilities and property matters."
        5  -> "Saturn in your 5th from Moon — disciplined approach to children and creativity."
        6  -> "Saturn in your 6th from Moon — excellent for health routines and defeating obstacles."
        7  -> "Saturn in your 7th from Moon — seriousness in partnerships and business dealings."
        8  -> "Saturn in your 8th from Moon — transformation; handle joint finances carefully."
        9  -> "Saturn in your 9th from Moon — testing of beliefs, travel plans may be delayed."
        10 -> "Saturn in your 10th from Moon — hard work brings lasting career advancement."
        11 -> "Saturn in your 11th from Moon — slow but steady gains through networks."
        12 -> "Saturn transiting $sign, your 12th from Moon — retreat, spiritual focus, hidden costs."
        else -> "Saturn transiting $sign."
    }

    private fun jupiterTransitNote(house: Int, sign: String): String = when (house) {
        1  -> "Jupiter transiting $sign, your 1st from Moon — a year of personal growth and optimism."
        2  -> "Jupiter in your 2nd from Moon — financial expansion and family blessings."
        3  -> "Jupiter in your 3rd from Moon — opportunities through siblings and short travel."
        4  -> "Jupiter in your 4th from Moon — home comforts improve; spiritual foundation strengthened."
        5  -> "Jupiter transiting your 5th from Moon — creative peak; favourable for children and romance."
        6  -> "Jupiter in your 6th from Moon — health and service matters; watch overconfidence."
        7  -> "Jupiter in your 7th from Moon — expansion through partnerships; good for marriage."
        8  -> "Jupiter in your 8th from Moon — gains through legacy, inheritance, or research."
        9  -> "Jupiter in your 9th from Moon — highly auspicious; philosophy, higher study, and travel."
        10 -> "Jupiter in your 10th from Moon — career growth and recognition; act on ambitions."
        11 -> "Jupiter transiting your 11th from Moon — peak period for gains, friendships, and goals."
        12 -> "Jupiter in your 12th from Moon — spiritual retreat; overseas opportunities possible."
        else -> "Jupiter transiting $sign."
    }
}
