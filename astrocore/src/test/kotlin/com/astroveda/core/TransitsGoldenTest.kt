package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Validates the Kotlin [Transits] engine against golden vectors exported by
 * the Python reference engine (engine/kundli/transits.py).
 *
 * Golden file: astrocore/src/test/resources/golden/transits.json
 *
 * Each vector has the shape:
 * ```json
 * {
 *   "label": "moon=Aries saturn=Pisces",
 *   "natal_moon_sign_index": 0,
 *   "transit_longitudes": {"Saturn": 345.0},
 *   "result": {
 *     "natal_moon_sign_index": 0,
 *     "sade_sati": "RISING",
 *     "sade_sati_note": "Sade Sati Rising ...",
 *     "hits": [
 *       {"planet": "Saturn", "transit_sign": "Pisces", "house_from_moon": 12, "note": "..."}
 *     ]
 *   }
 * }
 * ```
 *
 * The Python reference independently implements the same classical rules; agreement
 * proves the Kotlin port is correct.
 *
 * Classical rules validated:
 *   - signIndexOf(lon):       floor(lon / 30) clamped to [0, 11]
 *   - houseFromMoon(t, m):    ((t - m + 12) % 12) + 1
 *   - Sade Sati phase:        house 12 → RISING, 1 → PEAK, 2 → SETTING, else NONE
 *   - TransitHit ordering:    Saturn first (if present), then Jupiter
 */
class TransitsGoldenTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadGolden(name: String): kotlinx.serialization.json.JsonElement =
        json.parseToJsonElement(
            javaClass.getResource("/golden/$name")!!.readText()
        )

    @Test
    fun transitsMatchReference() {
        val cases = loadGolden("transits.json").jsonArray
        var checked = 0

        for (el in cases) {
            val obj = el.jsonObject
            val label = obj["label"]!!.jsonPrimitive.content
            val moonSignIndex = obj["natal_moon_sign_index"]!!.jsonPrimitive.int
            val expected = obj["result"]!!.jsonObject

            // Build the transit longitude map for this case
            val transitLonMap: Map<String, Double> =
                obj["transit_longitudes"]!!.jsonObject
                    .mapValues { (_, v) -> v.jsonPrimitive.double }

            // Build a minimal natal Chart with the correct Moon sign index
            val chart = buildChart(moonSignIndex)

            val got = Transits.report(chart, transitLonMap)

            // --- Sade Sati phase ---
            val expectedPhaseStr = expected["sade_sati"]!!.jsonPrimitive.content
            val expectedPhase = SadeSatiPhase.valueOf(expectedPhaseStr)
            assertEquals("$label — sade_sati phase", expectedPhase, got.sadeSati)

            // --- Sade Sati note ---
            val expectedNote = expected["sade_sati_note"]!!.jsonPrimitive.content
            assertEquals("$label — sade_sati_note", expectedNote, got.sadeSatiNote)

            // --- TransitHit list ---
            val expectedHits = expected["hits"]!!.jsonArray
            assertEquals("$label — hits count", expectedHits.size, got.hits.size)

            for (i in expectedHits.indices) {
                val expHit = expectedHits[i].jsonObject
                val gotHit = got.hits[i]
                val where = "$label hit[$i]"

                assertEquals("$where planet",
                    expHit["planet"]!!.jsonPrimitive.content, gotHit.planet)
                assertEquals("$where transit_sign",
                    expHit["transit_sign"]!!.jsonPrimitive.content, gotHit.transitSign)
                assertEquals("$where house_from_moon",
                    expHit["house_from_moon"]!!.jsonPrimitive.int, gotHit.houseFromMoon)
                assertEquals("$where note",
                    expHit["note"]!!.jsonPrimitive.content, gotHit.note)
            }

            checked++
        }

        // Guard against silently empty golden file
        assertTrue("Expected ≥144 transit golden cases, got $checked", checked >= 144)
    }

    // -----------------------------------------------------------------------
    // Fixture helpers
    // -----------------------------------------------------------------------

    /**
     * Build a minimal [Chart] with Moon at [moonSignIndex] and the ascendant in
     * Aries (index 0). Mirrors the helper in [TransitsTest].
     */
    private fun buildChart(moonSignIndex: Int): Chart {
        val input = BirthInput(
            year = 1990, month = 1, day = 1, hour = 0, minute = 0, second = 0,
            tz = "UTC", lat = 0.0, lon = 0.0, name = "GoldenTest",
        )
        val asc = makePlacement("Ascendant", signIndex = 0)
        val moon = makePlacement("Moon", signIndex = moonSignIndex)
        return Chart(
            input = input,
            julianDayUt = 0.0,
            ayanamsa = 23.85,
            ascendant = asc,
            planets = listOf(moon),
        )
    }

    private fun makePlacement(
        name: String,
        signIndex: Int,
        longitude: Double = signIndex * 30.0 + 15.0,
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
        house = signIndex + 1,
    )
}
