package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * [CosmicProfile] on a synthetic chart (no ephemeris) whose answers are known
 * from the classical tables:
 *
 *   Moon:      Cancer 10° (lon 100°) → Pushya pada 3, lord Saturn, Deva gana,
 *              Sheep yoni, water, movable
 *   Ascendant: Scorpio 20° (lon 230°) → Jyeshtha (Rakshasa, Deer), lord Mars
 *              → red / 9 / Tuesday
 *   Birth:     JD 2451545.0 = 2000-01-01T12:00Z. The Moon is exactly half-way
 *              through Pushya, so Saturn's balance is 9.5 years: Saturn to
 *              2009-07-02, Mercury to 2026-07-02, Ketu to 2033-07-02.
 */
class CosmicProfileTest {

    private fun placement(name: String, longitude: Double, nakshatraIndex: Int, pada: Int = 1): Placement {
        val sign = (longitude / 30).toInt()
        return Placement(
            name = name,
            longitude = longitude,
            signIndex = sign,
            sign = AstroConstants.SIGNS[sign],
            signEn = AstroConstants.SIGNS_EN[sign],
            degreesInSign = longitude % 30,
            nakshatraIndex = nakshatraIndex,
            nakshatra = AstroConstants.NAKSHATRAS[nakshatraIndex],
            pada = pada,
            nakshatraLord = AstroConstants.NAKSHATRA_LORDS[nakshatraIndex % 9],
            retrograde = false,
            house = 1,
        )
    }

    private fun chart(
        moonLongitude: Double,
        moonNakshatra: Int,
        moonPada: Int = 1,
        ascendantLongitude: Double = 230.0,
    ) = Chart(
        input = BirthInput(2000, 1, 1, 17, 30, 0, "Asia/Kolkata", 13.08, 80.27, "Test"),
        julianDayUt = 2451545.0,
        ayanamsa = 23.85,
        ascendant = placement(
            "Ascendant",
            ascendantLongitude,
            nakshatraIndex = (ascendantLongitude / AstroConstants.NAKSHATRA_ARC).toInt(),
        ),
        planets = listOf(placement("Moon", moonLongitude, moonNakshatra, moonPada)),
    )

    private val pushyaChart = chart(moonLongitude = 100.0, moonNakshatra = 7, moonPada = 3)
    private val now = Instant.parse("2026-11-03T06:00:00Z")

    @Test
    fun readsRashiAndNakshatraFromTheMoon() {
        val p = CosmicProfile.of(pushyaChart, now)
        assertEquals(3, p.moonSignIndex)
        assertEquals(7, p.nakshatraIndex)
        assertEquals("Pushya", p.nakshatra)
        assertEquals(3, p.pada)
        assertEquals("Saturn", p.nakshatraLord)
    }

    @Test
    fun rulingPlanetIsTheLagnaLord() {
        val p = CosmicProfile.of(pushyaChart, now)
        assertEquals(7, p.lagnaSignIndex)
        assertEquals("Mars", p.rulingPlanet)
    }

    @Test
    fun temperamentFollowsTheMoonNotTheLagna() {
        val p = CosmicProfile.of(pushyaChart, now)
        assertEquals(Gana.DEVA, p.gana)
        assertEquals(Yoni.SHEEP, p.yoni)
        assertEquals(Element.WATER, p.element)
        assertEquals(Modality.MOVABLE, p.modality)
        assertNotEquals(NatalAttributes.gana(pushyaChart.ascendant.nakshatraIndex), p.gana)
        assertNotEquals(NatalAttributes.yoni(pushyaChart.ascendant.nakshatraIndex), p.yoni)
    }

    @Test
    fun elementAndModalityMatchTheClassicalSignTable() {
        val expected = listOf(
            Element.FIRE to Modality.MOVABLE,   // Aries
            Element.EARTH to Modality.FIXED,    // Taurus
            Element.AIR to Modality.DUAL,       // Gemini
            Element.WATER to Modality.MOVABLE,  // Cancer
            Element.FIRE to Modality.FIXED,     // Leo
            Element.EARTH to Modality.DUAL,     // Virgo
            Element.AIR to Modality.MOVABLE,    // Libra
            Element.WATER to Modality.FIXED,    // Scorpio
            Element.FIRE to Modality.DUAL,      // Sagittarius
            Element.EARTH to Modality.MOVABLE,  // Capricorn
            Element.AIR to Modality.FIXED,      // Aquarius
            Element.WATER to Modality.DUAL,     // Pisces
        )
        expected.forEachIndexed { sign, (element, modality) ->
            val name = AstroConstants.SIGNS_EN[sign]
            assertEquals(name, element, CosmicProfile.element(sign))
            assertEquals(name, modality, CosmicProfile.modality(sign))
        }
    }

    @Test
    fun luckyColourNumberAndDayBelongToTheLagnaLord() {
        val mars = Lucky("red", 9, 2)
        val venus = Lucky("pink", 6, 5)
        val mercury = Lucky("green", 5, 3)
        val jupiter = Lucky("yellow", 3, 4)
        val saturn = Lucky("dark_blue", 8, 6)
        val expected = listOf(
            mars, venus, mercury, Lucky("white", 2, 1), Lucky("orange", 1, 0), mercury,
            venus, mars, jupiter, saturn, saturn, jupiter,
        )
        expected.forEachIndexed { sign, lucky ->
            val p = CosmicProfile.of(chart(100.0, 7, ascendantLongitude = sign * 30.0 + 15.0), now)
            assertEquals(AstroConstants.SIGNS_EN[sign], lucky, p.lucky)
        }
        assertEquals(Lucky("red", 9, 2), CosmicProfile.of(pushyaChart, now).lucky)
    }

    @Test
    fun mahadashaIsTheOneRunningNow() {
        val ketu = CosmicProfile.of(pushyaChart, now).mahadasha!!
        assertEquals("Ketu", ketu.lord)
        assertTrue(ketu.startDate, ketu.startDate.startsWith("2026-07-02"))
        assertTrue(ketu.endDate, ketu.endDate.startsWith("2033-07-02"))

        val mercury = CosmicProfile.of(pushyaChart, Instant.parse("2020-01-01T00:00:00Z")).mahadasha!!
        assertEquals("Mercury", mercury.lord)
        assertTrue(mercury.endDate, mercury.endDate.startsWith("2026-07-02"))
    }

    @Test
    fun noMahadashaBeforeBirth() {
        assertNull(CosmicProfile.of(pushyaChart, Instant.parse("1999-12-31T00:00:00Z")).mahadasha)
    }

    @Test
    fun realChartAgreesWithItsMoonPlacement() {
        val real = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
            BirthInput(2000, 11, 5, 1, 12, 0, "Asia/Kolkata", 11.272750, 77.410740, "Ref"),
        )
        val moon = real.planet("Moon")
        val p = CosmicProfile.of(real, now)
        assertEquals(moon.signIndex, p.moonSignIndex)
        assertEquals(moon.nakshatraIndex, p.nakshatraIndex)
        assertEquals(moon.pada, p.pada)
        assertEquals(ChartInsights.signLord(real.ascendant.signIndex), p.rulingPlanet)
        assertEquals(VedicInterpreter.interpret(real, "today", now = now).lucky, p.lucky)
        assertEquals(
            VimshottariDasha.compute(real, now).current!!.maha.lord,
            p.mahadasha!!.lord,
        )
    }
}
