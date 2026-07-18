package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Validates the Kotlin D9 (Navamsa) and D10 (Dasamsa) sign-index formulas against
 * golden vectors exported by the Python reference engine (engine/kundli/varga.py).
 *
 * Golden files:
 *   astrocore/src/test/resources/golden/varga_d9.json   — D9 vectors
 *   astrocore/src/test/resources/golden/varga_d10.json  — D10 vectors
 *
 * Each vector is:
 *   { "longitude": <double>, "expected_sign_index": <int> }
 *
 * The Python reference independently implements the classical Parasari rules;
 * agreement between Python and Kotlin proves the port is correct.
 *
 * Classical rules (sign-index guide: 0=Aries … 11=Pisces):
 *   D9  — element class of source sign:
 *         movable (s%3==0): start = s
 *         fixed   (s%3==1): start = (s+8)%12
 *         dual    (s%3==2): start = (s+4)%12
 *         navamsaSign = (start + floor(degInSign / (30/9))) % 12
 *   D10 — parity of source sign (0-based index):
 *         odd-sign  (s%2==0): start = s
 *         even-sign (s%2==1): start = (s+8)%12
 *         dasamsaSign = (start + floor(degInSign / 3)) % 12
 */
class VargaGoldenTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadGolden(name: String): kotlinx.serialization.json.JsonElement =
        json.parseToJsonElement(
            javaClass.getResource("/golden/$name")!!.readText()
        )

    // -----------------------------------------------------------------------
    // D9 Navamsa
    // -----------------------------------------------------------------------

    @Test
    fun navamsaMatchesReference() {
        val vectors = loadGolden("varga_d9.json").jsonArray
        var checked = 0

        for (el in vectors) {
            val obj = el.jsonObject
            val lon = obj["longitude"]!!.jsonPrimitive.double
            val expected = obj["expected_sign_index"]!!.jsonPrimitive.int

            val actual = Varga.navamsaSignIndex(lon)
            assertEquals(
                "D9 navamsaSignIndex mismatch at longitude=$lon: expected=$expected actual=$actual",
                expected,
                actual,
            )
            checked++
        }

        // Guard against a silently empty golden file.
        assert(checked >= 50) { "Expected ≥50 D9 golden vectors, got $checked" }
    }

    // -----------------------------------------------------------------------
    // D10 Dasamsa
    // -----------------------------------------------------------------------

    @Test
    fun dasamsaMatchesReference() {
        val vectors = loadGolden("varga_d10.json").jsonArray
        var checked = 0

        for (el in vectors) {
            val obj = el.jsonObject
            val lon = obj["longitude"]!!.jsonPrimitive.double
            val expected = obj["expected_sign_index"]!!.jsonPrimitive.int

            val actual = Varga.dasamsaSignIndex(lon)
            assertEquals(
                "D10 dasamsaSignIndex mismatch at longitude=$lon: expected=$expected actual=$actual",
                expected,
                actual,
            )
            checked++
        }

        assert(checked >= 50) { "Expected ≥50 D10 golden vectors, got $checked" }
    }
}
