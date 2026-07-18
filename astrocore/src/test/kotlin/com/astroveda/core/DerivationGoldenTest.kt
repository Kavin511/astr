package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Validates the Kotlin Vedic derivation against the golden vectors exported from
 * the Python reference engine. Feeds the golden sidereal longitudes into
 * [Derivation.placement] and asserts every discrete field (sign, nakshatra,
 * pada, house) is reproduced exactly.
 *
 * This proves the port of the derivation layer with no ephemeris required.
 */
class DerivationGoldenTest {

    private fun loadGolden(name: String) =
        Json.parseToJsonElement(
            javaClass.getResource("/golden/$name")!!.readText()
        )

    @Test
    fun derivationMatchesReference() {
        val charts = loadGolden("charts.json").jsonArray
        var checked = 0

        for (chartEl in charts) {
            val chart = chartEl.jsonObject
            val asc = chart["ascendant"]!!.jsonObject
            val ascSign = asc["sign_index"]!!.jsonPrimitive.int

            // Ascendant itself
            assertPlacement("Ascendant", asc, ascSign).also { checked++ }

            // Every planet
            for (pEl in chart["planets"]!!.jsonArray) {
                val p = pEl.jsonObject
                assertPlacement(p["name"]!!.jsonPrimitive.content, p, ascSign)
                checked++
            }
        }
        // 6 charts * (1 asc + 9 grahas) = 60 placements
        assertEquals(60, checked)
    }

    private fun assertPlacement(name: String, golden: kotlinx.serialization.json.JsonObject, ascSign: Int) {
        val lon = golden["longitude"]!!.jsonPrimitive.double
        val retro = golden["retrograde"]!!.jsonPrimitive.boolean
        val computed = Derivation.placement(name, lon, retro, ascSign)

        val where = "$name (lon=$lon)"
        assertEquals("$where sign_index", golden["sign_index"]!!.jsonPrimitive.int, computed.signIndex)
        assertEquals("$where sign", golden["sign"]!!.jsonPrimitive.content, computed.sign)
        assertEquals("$where nakshatra_index", golden["nakshatra_index"]!!.jsonPrimitive.int, computed.nakshatraIndex)
        assertEquals("$where nakshatra", golden["nakshatra"]!!.jsonPrimitive.content, computed.nakshatra)
        assertEquals("$where pada", golden["pada"]!!.jsonPrimitive.int, computed.pada)
        assertEquals("$where house", golden["house"]!!.jsonPrimitive.int, computed.house)
        assertEquals("$where nakshatra_lord", golden["nakshatra_lord"]!!.jsonPrimitive.content, computed.nakshatraLord)
    }
}
