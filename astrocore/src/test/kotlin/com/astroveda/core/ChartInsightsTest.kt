package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [ChartInsights].
 *
 * All tests use a synthetic chart built directly from [Placement] constructors —
 * no ephemeris, no file I/O. The fabricated chart has:
 *
 *   Ascendant: Aries (signIndex = 0)  →  lord: Mars
 *   Sun:       Leo   (signIndex = 4,  house 5)
 *   Moon:      Libra (signIndex = 6,  house 7)
 *   Mars:      Scorpio (signIndex = 7, house 8)
 *   Mercury:   Virgo (signIndex = 5,  house 6)
 *   Jupiter:   Sagittarius (signIndex = 8, house 9)
 *   Venus:     Taurus (signIndex = 1, house 2)
 *   Saturn:    Capricorn (signIndex = 9, house 10)
 *   Rahu:      Gemini (signIndex = 2, house 3)
 *
 * Whole-sign houses are trivially derivable from ascendant + planet signIndex.
 * Moon longitude is chosen to start the Ketu Maha Dasha (nakshatra 0 = Ashwini).
 */
class ChartInsightsTest {

    // -------------------------------------------------------------------------
    // Fabricated chart
    // -------------------------------------------------------------------------

    private fun makePlacement(
        name: String,
        longitude: Double,
        signIndex: Int,
        signEn: String,
        house: Int,
        nakshatraIndex: Int = 0,
        nakshatra: String = "Ashwini",
        nakshatraLord: String = "Ketu",
        retrograde: Boolean = false,
    ) = Placement(
        name = name,
        longitude = longitude,
        signIndex = signIndex,
        sign = AstroConstants.SIGNS[signIndex],
        signEn = signEn,
        degreesInSign = longitude % 30.0,
        nakshatraIndex = nakshatraIndex,
        nakshatra = nakshatra,
        pada = 1,
        nakshatraLord = nakshatraLord,
        retrograde = retrograde,
        house = house,
    )

    private val ascendant = makePlacement(
        name = "Ascendant",
        longitude = 5.0,         // Aries 5°
        signIndex = 0,
        signEn = "Aries",
        house = 1,
        nakshatraIndex = 0,
        nakshatra = "Ashwini",
        nakshatraLord = "Ketu",
    )

    private val planets = listOf(
        makePlacement("Sun",     longitude = 124.0, signIndex = 4,  signEn = "Leo",         house = 5),
        makePlacement("Moon",    longitude = 186.5, signIndex = 6,  signEn = "Libra",        house = 7,
                      nakshatraIndex = 14, nakshatra = "Swati", nakshatraLord = "Rahu"),
        makePlacement("Mars",    longitude = 217.0, signIndex = 7,  signEn = "Scorpio",      house = 8),
        makePlacement("Mercury", longitude = 155.0, signIndex = 5,  signEn = "Virgo",        house = 6),
        makePlacement("Jupiter", longitude = 248.0, signIndex = 8,  signEn = "Sagittarius",  house = 9),
        makePlacement("Venus",   longitude = 34.0,  signIndex = 1,  signEn = "Taurus",       house = 2),
        makePlacement("Saturn",  longitude = 274.0, signIndex = 9,  signEn = "Capricorn",    house = 10),
        makePlacement("Rahu",    longitude = 62.0,  signIndex = 2,  signEn = "Gemini",       house = 3),
    )

    private val chart = Chart(
        input = BirthInput(
            year = 1990, month = 6, day = 15,
            hour = 8, minute = 30, second = 0,
            tz = "Asia/Kolkata",
            lat = 13.08, lon = 80.27,
            name = "Test",
        ),
        julianDayUt = 2448057.0,
        ayanamsa = 23.6,
        ascendant = ascendant,
        planets = planets,
    )

    // -------------------------------------------------------------------------
    // signLord
    // -------------------------------------------------------------------------

    @Test
    fun signLord_knownSigns_returnCorrectLords() {
        assertEquals("Mars",    ChartInsights.signLord(0))   // Aries
        assertEquals("Venus",   ChartInsights.signLord(1))   // Taurus
        assertEquals("Mercury", ChartInsights.signLord(2))   // Gemini
        assertEquals("Moon",    ChartInsights.signLord(3))   // Cancer
        assertEquals("Sun",     ChartInsights.signLord(4))   // Leo
        assertEquals("Mercury", ChartInsights.signLord(5))   // Virgo
        assertEquals("Venus",   ChartInsights.signLord(6))   // Libra
        assertEquals("Mars",    ChartInsights.signLord(7))   // Scorpio
        assertEquals("Jupiter", ChartInsights.signLord(8))   // Sagittarius
        assertEquals("Saturn",  ChartInsights.signLord(9))   // Capricorn
        assertEquals("Saturn",  ChartInsights.signLord(10))  // Aquarius
        assertEquals("Jupiter", ChartInsights.signLord(11))  // Pisces
    }

    @Test(expected = IllegalArgumentException::class)
    fun signLord_outOfRange_throws() {
        ChartInsights.signLord(12)
    }

    // -------------------------------------------------------------------------
    // houseSign — whole-sign formula + wraparound
    // -------------------------------------------------------------------------

    @Test
    fun houseSign_house1_returnsAscendantSign() {
        // Ascendant is Aries (0); house 1 must return 0.
        assertEquals(0, ChartInsights.houseSign(chart, 1))
    }

    @Test
    fun houseSign_house10_returnsSaturnSign() {
        // Aries ascendant: house 10 = (0 + 9) % 12 = 9 = Capricorn.
        assertEquals(9, ChartInsights.houseSign(chart, 10))
    }

    @Test
    fun houseSign_wraparound_house12() {
        // House 12 = (0 + 11) % 12 = 11 = Pisces.
        assertEquals(11, ChartInsights.houseSign(chart, 12))
    }

    @Test
    fun houseSign_wraparound_beyondHouse12() {
        // House 13 should wrap the same as house 1 (index 0).
        assertEquals(ChartInsights.houseSign(chart, 1), ChartInsights.houseSign(chart, 13))
    }

    @Test
    fun houseSign_pisc_ascendant_wrapsCorrectly() {
        // Fabricate a Pisces-ascendant chart (signIndex = 11).
        val piscAsc = ascendant.copy(signIndex = 11, sign = "Meena", signEn = "Pisces")
        val piscChart = chart.copy(ascendant = piscAsc)

        // House 2 = (11 + 1) % 12 = 0 = Aries.
        assertEquals(0, ChartInsights.houseSign(piscChart, 2))
        // House 12 = (11 + 11) % 12 = 10 = Aquarius.
        assertEquals(10, ChartInsights.houseSign(piscChart, 12))
    }

    // -------------------------------------------------------------------------
    // houseLord
    // -------------------------------------------------------------------------

    @Test
    fun houseLord_house1_returnsMars() {
        // Aries ascendant → house 1 sign = Aries → lord = Mars.
        assertEquals("Mars", ChartInsights.houseLord(chart, 1))
    }

    @Test
    fun houseLord_house10_returnsSaturn() {
        // Aries ascendant → house 10 = Capricorn → lord = Saturn.
        assertEquals("Saturn", ChartInsights.houseLord(chart, 10))
    }

    @Test
    fun houseLord_house7_returnsVenus() {
        // Aries ascendant → house 7 = Libra (signIndex 6) → lord = Venus.
        assertEquals("Venus", ChartInsights.houseLord(chart, 7))
    }

    // -------------------------------------------------------------------------
    // planetsInHouse
    // -------------------------------------------------------------------------

    @Test
    fun planetsInHouse_house7_returnsMoon() {
        val result = ChartInsights.planetsInHouse(chart, 7)
        assertEquals(1, result.size)
        assertEquals("Moon", result.first().name)
    }

    @Test
    fun planetsInHouse_emptyHouse_returnsEmptyList() {
        // House 4 has no planets in our fabricated chart.
        assertTrue(ChartInsights.planetsInHouse(chart, 4).isEmpty())
    }

    @Test
    fun planetsInHouse_house10_returnsSaturn() {
        val result = ChartInsights.planetsInHouse(chart, 10)
        assertEquals(1, result.size)
        assertEquals("Saturn", result.first().name)
    }

    // -------------------------------------------------------------------------
    // factorsFor — topic-specific non-empty checks
    // -------------------------------------------------------------------------

    @Test
    fun factorsFor_career_containsCareerKeywords() {
        val result = ChartInsights.factorsFor(chart, "career")
        assertNotNull(result)
        assertTrue("should mention house 10", result.contains("House 10"))
        assertTrue("should mention Saturn", result.contains("Saturn"))
        assertFalse("should not be blank", result.isBlank())
    }

    @Test
    fun factorsFor_love_containsLoveKeywords() {
        val result = ChartInsights.factorsFor(chart, "love")
        assertTrue(result.contains("House 5"))
        assertTrue(result.contains("Venus"))
        assertTrue(result.contains("Moon"))
    }

    @Test
    fun factorsFor_marriage_containsMarriageKeywords() {
        val result = ChartInsights.factorsFor(chart, "marriage")
        assertTrue(result.contains("House 7"))
        assertTrue(result.contains("Mars"))
        assertTrue(result.contains("Jupiter"))
    }

    @Test
    fun factorsFor_health_containsHealthKeywords() {
        val result = ChartInsights.factorsFor(chart, "health")
        assertTrue(result.contains("House 1"))
        assertTrue(result.contains("House 6"))
    }

    @Test
    fun factorsFor_wealth_containsWealthKeywords() {
        val result = ChartInsights.factorsFor(chart, "wealth")
        assertTrue(result.contains("House 2"))
        assertTrue(result.contains("House 11"))
        assertTrue(result.contains("Jupiter"))
    }

    @Test
    fun factorsFor_family_containsFamilyKeywords() {
        val result = ChartInsights.factorsFor(chart, "family")
        assertTrue(result.contains("House 2"))
        assertTrue(result.contains("House 4"))
    }

    @Test
    fun factorsFor_education_containsEducationKeywords() {
        val result = ChartInsights.factorsFor(chart, "education")
        assertTrue(result.contains("Mercury"))
        assertTrue(result.contains("Jupiter"))
    }

    @Test
    fun factorsFor_personality_containsPersonalityKeywords() {
        val result = ChartInsights.factorsFor(chart, "personality")
        assertTrue(result.contains("Aries"))
        assertTrue(result.contains("Moon"))
        assertTrue(result.contains("Sun"))
    }

    @Test
    fun factorsFor_today_containsHoroscopeKeywords() {
        val result = ChartInsights.factorsFor(chart, "today")
        assertTrue(result.contains("HOROSCOPE"))
        assertFalse(result.isBlank())
    }

    @Test
    fun factorsFor_week_isNonEmpty() {
        assertFalse(ChartInsights.factorsFor(chart, "week").isBlank())
    }

    @Test
    fun factorsFor_month_isNonEmpty() {
        assertFalse(ChartInsights.factorsFor(chart, "month").isBlank())
    }

    @Test
    fun factorsFor_year_isNonEmpty() {
        assertFalse(ChartInsights.factorsFor(chart, "year").isBlank())
    }

    @Test
    fun factorsFor_dasha_containsDashaKeywords() {
        val result = ChartInsights.factorsFor(chart, "dasha")
        assertTrue("should mention Maha Dasha", result.contains("Maha Dasha") || result.contains("DASHA"))
        assertFalse(result.isBlank())
    }

    @Test
    fun factorsFor_sadeSati_containsRelevantKeywords() {
        val result = ChartInsights.factorsFor(chart, "sade_sati")
        assertTrue(result.contains("Moon") || result.contains("Sade Sati") || result.contains("SADE SATI"))
        assertFalse(result.isBlank())
    }

    @Test
    fun factorsFor_mangalDosha_containsMars() {
        val result = ChartInsights.factorsFor(chart, "mangal_dosha")
        assertTrue(result.contains("Mars"))
        // Mars is in house 8 in our chart → Mangal Dosha should be true.
        assertTrue(result.contains("true"))
        assertFalse(result.isBlank())
    }

    @Test
    fun factorsFor_unknownTopic_returnsGeneralSummary() {
        val result = ChartInsights.factorsFor(chart, "unknown_topic_xyz")
        assertTrue(result.contains("Ascendant") || result.contains("GENERAL"))
        assertFalse(result.isBlank())
    }

    @Test
    fun factorsFor_caseInsensitive_career() {
        // Topic matching must be case-insensitive.
        val lower = ChartInsights.factorsFor(chart, "career")
        val upper = ChartInsights.factorsFor(chart, "CAREER")
        assertEquals(lower, upper)
    }

    // -------------------------------------------------------------------------
    // Mangal Dosha — check the house-based flag explicitly
    // -------------------------------------------------------------------------

    @Test
    fun mangalDosha_marsInHouse8_detected() {
        // Our fabricated chart has Mars in house 8, which is a Mangal Dosha house.
        val result = ChartInsights.factorsFor(chart, "mangal_dosha")
        assertTrue("Mangal Dosha should be detected for Mars in house 8",
            result.contains("true"))
    }

    @Test
    fun mangalDosha_marsInSafeHouse_notDetected() {
        // Mars in house 3 should NOT trigger Mangal Dosha.
        val safeMars = planets.first { it.name == "Mars" }.copy(house = 3)
        val safeChart = chart.copy(planets = planets.map { if (it.name == "Mars") safeMars else it })
        val result = ChartInsights.factorsFor(safeChart, "mangal_dosha")
        assertTrue("Mangal Dosha should NOT be detected for Mars in house 3",
            result.contains("false"))
    }
}
