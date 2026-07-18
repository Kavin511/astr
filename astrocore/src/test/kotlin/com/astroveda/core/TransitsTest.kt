package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [Transits] — pure arithmetic, no ephemeris.
 *
 * All tests use a fabricated natal Chart (Moon in Aries, signIndex=0) so that
 * the expected house-from-Moon values are easy to reason about: a transit in
 * Aries -> house 1, Taurus -> house 2, Pisces -> house 12, etc.
 *
 * The test helper [makeChart] mirrors the pattern in NorthIndianChart.kt's
 * sampleChart(), using a minimal Placement construction.
 */
class TransitsTest {

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** Build a minimal [Placement]; unused fields default to inert values. */
    private fun makePlacement(
        name: String,
        signIndex: Int,
        longitude: Double = signIndex * 30.0 + 5.0,
        retrograde: Boolean = false,
    ): Placement = Placement(
        name = name,
        longitude = longitude,
        signIndex = signIndex,
        sign = AstroConstants.SIGNS[signIndex],
        signEn = AstroConstants.SIGNS_EN[signIndex],
        degreesInSign = longitude - signIndex * 30.0,
        nakshatraIndex = 0,
        nakshatra = "-",
        pada = 1,
        nakshatraLord = "-",
        retrograde = retrograde,
        house = signIndex + 1,  // placeholder; not used by Transits
    )

    /**
     * Build a minimal [Chart] with the ascendant in Aries (signIndex 0) and
     * Moon at [moonSignIndex]. The planets list includes at minimum a Moon
     * placement; callers can omit extra planets since Transits only reads Moon.
     */
    private fun makeChart(moonSignIndex: Int): Chart {
        val input = BirthInput(
            year = 1990, month = 1, day = 1, hour = 6, minute = 0, second = 0,
            tz = "UTC", lat = 0.0, lon = 0.0, name = "Test",
        )
        val asc = makePlacement("Ascendant", signIndex = 0)
        val moon = makePlacement("Moon", signIndex = moonSignIndex)
        val sun  = makePlacement("Sun",  signIndex = 3)  // Cancer, irrelevant to test
        val planets = listOf(sun, moon)
        return Chart(
            input = input,
            julianDayUt = 0.0,
            ayanamsa = 23.85,
            ascendant = asc,
            planets = planets,
        )
    }

    // -------------------------------------------------------------------------
    // signIndexOf
    // -------------------------------------------------------------------------

    @Test
    fun `signIndexOf returns 0 for 0 degrees`() {
        assertEquals(0, Transits.signIndexOf(0.0))
    }

    @Test
    fun `signIndexOf returns 0 for 29 degrees`() {
        assertEquals(0, Transits.signIndexOf(29.99))
    }

    @Test
    fun `signIndexOf returns 1 for 30 degrees`() {
        assertEquals(1, Transits.signIndexOf(30.0))
    }

    @Test
    fun `signIndexOf returns 11 for Pisces`() {
        assertEquals(11, Transits.signIndexOf(345.0))  // 11 * 30 + 15
    }

    // -------------------------------------------------------------------------
    // houseFromMoon
    // -------------------------------------------------------------------------

    @Test
    fun `houseFromMoon same sign is house 1`() {
        assertEquals(1, Transits.houseFromMoon(transitSignIndex = 0, moonSignIndex = 0))
    }

    @Test
    fun `houseFromMoon next sign is house 2`() {
        assertEquals(2, Transits.houseFromMoon(transitSignIndex = 1, moonSignIndex = 0))
    }

    @Test
    fun `houseFromMoon previous sign wraps to house 12`() {
        // Pisces (11) is the 12th sign from Aries (0)
        assertEquals(12, Transits.houseFromMoon(transitSignIndex = 11, moonSignIndex = 0))
    }

    @Test
    fun `houseFromMoon works across the wrap boundary`() {
        // Moon in Pisces (11); Saturn in Aquarius (10) -> house 12
        assertEquals(12, Transits.houseFromMoon(transitSignIndex = 10, moonSignIndex = 11))
        // Moon in Pisces (11); Saturn in Pisces (11) -> house 1
        assertEquals(1, Transits.houseFromMoon(transitSignIndex = 11, moonSignIndex = 11))
        // Moon in Pisces (11); Saturn in Aries (0) -> house 2
        assertEquals(2, Transits.houseFromMoon(transitSignIndex = 0, moonSignIndex = 11))
    }

    // -------------------------------------------------------------------------
    // Sade Sati — natal Moon in Aries (signIndex 0)
    // -------------------------------------------------------------------------

    /** Saturn in Pisces (signIndex 11) -> 12th from Moon -> RISING */
    @Test
    fun `sadeSati RISING when Saturn is in 12th from Moon`() {
        val chart = makeChart(moonSignIndex = 0)   // Moon in Aries
        val saturnLongitude = 11 * 30.0 + 10.0    // Pisces
        val result = Transits.report(chart, mapOf("Saturn" to saturnLongitude))

        assertEquals(SadeSatiPhase.RISING, result.sadeSati)
        assertTrue("Note should mention Rising", result.sadeSatiNote.contains("Rising", ignoreCase = true))
    }

    /** Saturn in Aries (signIndex 0) -> 1st from Moon -> PEAK */
    @Test
    fun `sadeSati PEAK when Saturn is in 1st from Moon`() {
        val chart = makeChart(moonSignIndex = 0)   // Moon in Aries
        val saturnLongitude = 0 * 30.0 + 15.0     // Aries
        val result = Transits.report(chart, mapOf("Saturn" to saturnLongitude))

        assertEquals(SadeSatiPhase.PEAK, result.sadeSati)
        assertTrue("Note should mention Peak", result.sadeSatiNote.contains("Peak", ignoreCase = true))
    }

    /** Saturn in Taurus (signIndex 1) -> 2nd from Moon -> SETTING */
    @Test
    fun `sadeSati SETTING when Saturn is in 2nd from Moon`() {
        val chart = makeChart(moonSignIndex = 0)   // Moon in Aries
        val saturnLongitude = 1 * 30.0 + 5.0      // Taurus
        val result = Transits.report(chart, mapOf("Saturn" to saturnLongitude))

        assertEquals(SadeSatiPhase.SETTING, result.sadeSati)
        assertTrue("Note should mention Setting", result.sadeSatiNote.contains("Setting", ignoreCase = true))
    }

    /** Saturn in Gemini (signIndex 2) -> 3rd from Moon -> NONE */
    @Test
    fun `sadeSati NONE when Saturn is outside Sade Sati range`() {
        val chart = makeChart(moonSignIndex = 0)   // Moon in Aries
        val saturnLongitude = 2 * 30.0 + 10.0     // Gemini
        val result = Transits.report(chart, mapOf("Saturn" to saturnLongitude))

        assertEquals(SadeSatiPhase.NONE, result.sadeSati)
        assertTrue("Note should be empty for NONE", result.sadeSatiNote.isEmpty())
    }

    // -------------------------------------------------------------------------
    // Sade Sati with a different natal Moon sign (Leo, signIndex 4)
    // -------------------------------------------------------------------------

    /** Saturn in Cancer (3) = 12th from Leo (4) -> RISING */
    @Test
    fun `sadeSati RISING for Moon in Leo and Saturn in Cancer`() {
        val chart = makeChart(moonSignIndex = 4)   // Moon in Leo
        val saturnLongitude = 3 * 30.0 + 20.0     // Cancer
        val result = Transits.report(chart, mapOf("Saturn" to saturnLongitude))
        assertEquals(SadeSatiPhase.RISING, result.sadeSati)
    }

    /** Saturn in Leo (4) = 1st from Leo (4) -> PEAK */
    @Test
    fun `sadeSati PEAK for Moon in Leo and Saturn in Leo`() {
        val chart = makeChart(moonSignIndex = 4)
        val saturnLongitude = 4 * 30.0 + 5.0      // Leo
        val result = Transits.report(chart, mapOf("Saturn" to saturnLongitude))
        assertEquals(SadeSatiPhase.PEAK, result.sadeSati)
    }

    /** Saturn in Virgo (5) = 2nd from Leo (4) -> SETTING */
    @Test
    fun `sadeSati SETTING for Moon in Leo and Saturn in Virgo`() {
        val chart = makeChart(moonSignIndex = 4)
        val saturnLongitude = 5 * 30.0 + 8.0      // Virgo
        val result = Transits.report(chart, mapOf("Saturn" to saturnLongitude))
        assertEquals(SadeSatiPhase.SETTING, result.sadeSati)
    }

    // -------------------------------------------------------------------------
    // TransitHits
    // -------------------------------------------------------------------------

    @Test
    fun `report includes Saturn hit with correct sign name`() {
        val chart = makeChart(moonSignIndex = 0)
        val result = Transits.report(chart, mapOf("Saturn" to (1 * 30.0 + 5.0)))  // Taurus
        val saturnHit = result.hits.find { it.planet == "Saturn" }
        assertTrue("Saturn hit should be present", saturnHit != null)
        assertEquals("Taurus", saturnHit!!.transitSign)
    }

    @Test
    fun `report includes Jupiter hit when Jupiter longitude is provided`() {
        val chart = makeChart(moonSignIndex = 0)   // Moon in Aries
        // Jupiter in Leo (signIndex 4) -> house 5 from Moon in Aries
        val result = Transits.report(chart, mapOf(
            "Saturn" to (2 * 30.0 + 10.0),         // Gemini, house 3
            "Jupiter" to (4 * 30.0 + 20.0),         // Leo, house 5
        ))
        val jupiterHit = result.hits.find { it.planet == "Jupiter" }
        assertTrue("Jupiter hit should be present", jupiterHit != null)
        assertEquals(5, jupiterHit!!.houseFromMoon)
        assertEquals("Leo", jupiterHit.transitSign)
        assertTrue("Note should mention 5th", jupiterHit.note.contains("5th", ignoreCase = true))
    }

    @Test
    fun `report produces no Jupiter hit when Jupiter longitude is absent`() {
        val chart = makeChart(moonSignIndex = 0)
        val result = Transits.report(chart, mapOf("Saturn" to (6 * 30.0 + 0.0)))
        val jupiterHit = result.hits.find { it.planet == "Jupiter" }
        assertTrue("No Jupiter hit when longitude not provided", jupiterHit == null)
    }

    @Test
    fun `report with empty transit map returns NONE and no hits except possibly absent Saturn`() {
        val chart = makeChart(moonSignIndex = 0)
        val result = Transits.report(chart, emptyMap())
        assertEquals(SadeSatiPhase.NONE, result.sadeSati)
        assertTrue(result.sadeSatiNote.isEmpty())
        assertTrue(result.hits.isEmpty())
    }

    // -------------------------------------------------------------------------
    // Sign name correctness
    // -------------------------------------------------------------------------

    @Test
    fun `transit sign names use English names from SIGNS_EN`() {
        val chart = makeChart(moonSignIndex = 0)
        // Saturn in Scorpio (signIndex 7)
        val result = Transits.report(chart, mapOf("Saturn" to (7 * 30.0 + 12.0)))
        val saturnHit = result.hits.find { it.planet == "Saturn" }!!
        assertEquals("Scorpio", saturnHit.transitSign)
    }
}
