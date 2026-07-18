package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the classical D9 (Navamsa) and D10 (Dasamsa) sign formulas
 * and for [Varga.divisional] chart projection.
 *
 * Sign-index reminders (0-based):
 *   0 Aries, 1 Taurus, 2 Gemini, 3 Cancer, 4 Leo, 5 Virgo,
 *   6 Libra, 7 Scorpio, 8 Sagittarius, 9 Capricorn, 10 Aquarius, 11 Pisces
 *
 * Element classes:
 *   movable (chara)  = Aries, Cancer, Libra, Capricorn        (s % 3 == 0)
 *   fixed   (sthira) = Taurus, Leo, Scorpio, Aquarius         (s % 3 == 1)
 *   dual    (dvisva) = Gemini, Virgo, Sagittarius, Pisces     (s % 3 == 2)
 */
class VargaTest {

    // ---------------------------------------------------------------
    // Navamsa (D9) — sign-only formula
    // ---------------------------------------------------------------

    @Test
    fun `navamsa Aries 0deg is Aries`() {
        // Movable → start from same sign. Part 0 → Aries.
        assertEquals(0, Varga.navamsaSignIndex(0.0))
    }

    @Test
    fun `navamsa Aries just past 3deg20 is Taurus`() {
        // Navamsa arc = 30/9 = 3.3333... Just over that is part 1.
        // Movable → start Aries, +1 → Taurus.
        assertEquals(1, Varga.navamsaSignIndex(3.34))
    }

    @Test
    fun `navamsa Taurus 0deg is Capricorn`() {
        // Fixed → start from 9th sign. Taurus (1) + 8 = 9 = Capricorn. Part 0.
        val lonTaurus0 = 30.0
        assertEquals(9, Varga.navamsaSignIndex(lonTaurus0))
    }

    @Test
    fun `navamsa Gemini 0deg is Libra`() {
        // Dual → start from 5th sign. Gemini (2) + 4 = 6 = Libra. Part 0.
        val lonGemini0 = 60.0
        assertEquals(6, Varga.navamsaSignIndex(lonGemini0))
    }

    @Test
    fun `navamsa Cancer 0deg is Cancer`() {
        // Cancer (index 3) is movable → start same. Part 0 → Cancer.
        val lonCancer0 = 90.0
        assertEquals(3, Varga.navamsaSignIndex(lonCancer0))
    }

    @Test
    fun `navamsa last part of Aries is Sagittarius`() {
        // 8th navamsa (part 8) of Aries = start(Aries) + 8 = Sagittarius (8).
        // 8 * (30/9) = 26.666..., pick 29.999 well inside part 8.
        assertEquals(8, Varga.navamsaSignIndex(29.9999))
    }

    @Test
    fun `navamsa handles longitude wraparound`() {
        // 360.0 must normalize to 0.0 → Aries.
        assertEquals(0, Varga.navamsaSignIndex(360.0))
        // Negative wraps.
        assertEquals(0, Varga.navamsaSignIndex(-360.0))
    }

    // ---------------------------------------------------------------
    // Dasamsa (D10) — sign-only formula
    // ---------------------------------------------------------------

    @Test
    fun `dasamsa Aries 0deg is Aries`() {
        // Odd sign (index 0, even) → start same. Part 0.
        assertEquals(0, Varga.dasamsaSignIndex(0.0))
    }

    @Test
    fun `dasamsa Taurus 0deg is Capricorn`() {
        // Even sign → start 9th. Taurus (1) + 8 = 9 = Capricorn. Part 0.
        val lonTaurus0 = 30.0
        assertEquals(9, Varga.dasamsaSignIndex(lonTaurus0))
    }

    @Test
    fun `dasamsa Aries just past 3deg is Taurus`() {
        // Dasamsa arc = 3.0. Just over 3.0 → part 1. Odd sign starts self.
        // Aries + 1 = Taurus.
        assertEquals(1, Varga.dasamsaSignIndex(3.01))
    }

    @Test
    fun `dasamsa Gemini part 0 is Gemini`() {
        // Odd sign (Gemini idx 2) → start self.
        assertEquals(2, Varga.dasamsaSignIndex(60.0))
    }

    @Test
    fun `dasamsa Cancer part 0 is Pisces`() {
        // Even sign (Cancer idx 3) → start 9th = (3+8)%12 = 11 = Pisces.
        assertEquals(11, Varga.dasamsaSignIndex(90.0))
    }

    @Test
    fun `dasamsa last part of Aries is Capricorn`() {
        // Part 9 (last), starting Aries → Aries + 9 = Capricorn (9).
        assertEquals(9, Varga.dasamsaSignIndex(29.9999))
    }

    // ---------------------------------------------------------------
    // divisional(chart, 1) is a no-op
    // ---------------------------------------------------------------

    @Test
    fun `divisional D1 returns the source chart unchanged`() {
        val src = fabricateChart()
        val d1 = Varga.divisional(src, 1)
        // Reference-equal by contract — this makes the guarantee explicit.
        assertTrue(
            "divisional(_, 1) must return the source chart reference-unchanged",
            d1 === src,
        )
    }

    // ---------------------------------------------------------------
    // divisional(chart, 9) — sign propagation is correct
    // ---------------------------------------------------------------

    @Test
    fun `divisional D9 remaps ascendant and planets by navamsa rule`() {
        val src = fabricateChart()
        val d9 = Varga.divisional(src, 9)

        // Ascendant: source longitude 0.0 (Aries movable, part 0) → Aries.
        assertEquals(0, d9.ascendant.signIndex)

        // Sun in source at 30.0 (Taurus 0°, fixed) → 9th from Taurus = Capricorn (9).
        val sun = d9.planets.first { it.name == "Sun" }
        assertEquals(9, sun.signIndex)

        // Moon in source at 60.0 (Gemini 0°, dual) → 5th from Gemini = Libra (6).
        val moon = d9.planets.first { it.name == "Moon" }
        assertEquals(6, moon.signIndex)

        // House field must be recomputed relative to the varga lagna, not the D1 one.
        // D9 lagna is Aries (0); ascendant house is 1 by definition.
        assertEquals(1, d9.ascendant.house)
        // Sun in Capricorn (9) with lagna Aries (0) → house 10.
        assertEquals(10, sun.house)
        // Moon in Libra (6) with lagna Aries (0) → house 7.
        assertEquals(7, moon.house)
    }

    // ---------------------------------------------------------------
    // divisional(chart, 10) — sign propagation is correct
    // ---------------------------------------------------------------

    @Test
    fun `divisional D10 remaps ascendant and planets by dasamsa rule`() {
        val src = fabricateChart()
        val d10 = Varga.divisional(src, 10)

        // Ascendant lon 0.0 (Aries odd) → Aries.
        assertEquals(0, d10.ascendant.signIndex)

        // Sun at Taurus 0° (even) → 9th from Taurus = Capricorn (9).
        val sun = d10.planets.first { it.name == "Sun" }
        assertEquals(9, sun.signIndex)

        // Moon at Gemini 0° (odd) → same sign = Gemini (2).
        val moon = d10.planets.first { it.name == "Moon" }
        assertEquals(2, moon.signIndex)
    }

    // ---------------------------------------------------------------
    // divisional preserves retrograde flag + planet identity
    // ---------------------------------------------------------------

    @Test
    fun `divisional preserves planet names and retrograde flags`() {
        val src = fabricateChart()
        val d9 = Varga.divisional(src, 9)

        assertEquals(src.planets.map { it.name }, d9.planets.map { it.name })
        for (i in src.planets.indices) {
            assertEquals(
                "retrograde flag preserved for ${src.planets[i].name}",
                src.planets[i].retrograde,
                d9.planets[i].retrograde,
            )
        }
    }

    @Test
    fun `divisional preserves input julianDay and ayanamsa`() {
        val src = fabricateChart()
        val d9 = Varga.divisional(src, 9)
        assertEquals(src.input, d9.input)
        assertEquals(src.julianDayUt, d9.julianDayUt, 0.0)
        assertEquals(src.ayanamsa, d9.ayanamsa, 0.0)
    }

    // ---------------------------------------------------------------
    // Placement details: synthesized longitude places bodies at mid-sign
    // ---------------------------------------------------------------

    @Test
    fun `divisional synthesizes mid-sign longitude for varga placements`() {
        val src = fabricateChart()
        val d9 = Varga.divisional(src, 9)
        // 15.0 within-sign is the documented placeholder.
        assertEquals(15.0, d9.ascendant.degreesInSign, 1e-9)
        for (p in d9.planets) {
            assertEquals(15.0, p.degreesInSign, 1e-9)
        }
    }

    // ---------------------------------------------------------------
    // Sanity: D9 differs from D1 for a chart that isn't degenerate
    // ---------------------------------------------------------------

    @Test
    fun `D9 typically differs from D1 for non-movable-part-zero bodies`() {
        val src = fabricateChart()
        val d9 = Varga.divisional(src, 9)
        // At least one planet should be in a different sign in D9 vs. D1
        // (Sun goes Taurus→Capricorn per the case above).
        val anyDifferent = src.planets.zip(d9.planets).any { (a, b) ->
            a.signIndex != b.signIndex
        }
        assertTrue("Expected D9 to remap at least one planet's sign", anyDifferent)
        // Also confirm the ayanamsa carried through (not zeroed).
        assertNotEquals(0.0, d9.ayanamsa, 0.0)
    }

    @Test
    fun `unsupported division throws`() {
        val src = fabricateChart()
        try {
            Varga.divisional(src, 7)
            throw AssertionError("Expected IllegalArgumentException for division=7")
        } catch (_: IllegalArgumentException) {
            // ok
        }
    }

    // ---------------------------------------------------------------
    // Fixture: a tiny fabricated D1 chart with hand-picked longitudes
    // so the varga expectations above are exact.
    // ---------------------------------------------------------------

    private fun fabricateChart(): Chart {
        val input = BirthInput(
            year = 1990, month = 1, day = 1, hour = 0, minute = 0, second = 0,
            tz = "Asia/Kolkata", lat = 0.0, lon = 0.0, name = "Test",
        )
        val asc = Derivation.placement(
            name = "Ascendant",
            longitude = 0.0,        // Aries 0°
            retrograde = false,
            ascSignIndex = 0,
        )
        val planets = listOf(
            Derivation.placement("Sun", 30.0, retrograde = false, ascSignIndex = 0),      // Taurus 0
            Derivation.placement("Moon", 60.0, retrograde = false, ascSignIndex = 0),     // Gemini 0
            Derivation.placement("Mars", 91.5, retrograde = false, ascSignIndex = 0),     // Cancer 1.5
            Derivation.placement("Mercury", 120.7, retrograde = false, ascSignIndex = 0), // Leo 0.7
            Derivation.placement("Jupiter", 150.0, retrograde = true, ascSignIndex = 0),  // Virgo 0
            Derivation.placement("Venus", 200.0, retrograde = false, ascSignIndex = 0),   // Scorpio 20
            Derivation.placement("Saturn", 260.0, retrograde = true, ascSignIndex = 0),   // Sagittarius 20
            Derivation.placement("Rahu", 300.0, retrograde = true, ascSignIndex = 0),     // Capricorn 30 => actually Aquarius 0 after norm; use 300 = Cap 30 boundary
            Derivation.placement("Ketu", 120.0, retrograde = true, ascSignIndex = 0),     // Leo 0
        )
        return Chart(
            input = input,
            julianDayUt = 2447892.5,
            ayanamsa = 23.85,
            ascendant = asc,
            planets = planets,
        )
    }
}
