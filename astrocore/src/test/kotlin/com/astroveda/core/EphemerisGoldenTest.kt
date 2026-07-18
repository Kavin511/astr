package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.min

/**
 * End-to-end validation of the on-device engine: cast each golden birth through
 * [KundliEngine] + [SwissEphemeris] (Moshier) and confirm it reproduces the
 * Python reference — sidereal longitudes within tolerance, and every discrete
 * field (sign / nakshatra / pada) exactly.
 *
 * Tolerance absorbs Moshier-vs-Swieph position differences and the mean-vs-true
 * ayanamsa nutation term (~14"). This is the proof the on-device engine is real.
 */
class EphemerisGoldenTest {

    private val LON_TOL = 0.05  // degrees (~3 arcmin) — generous for Moshier + nutation

    private val engine = KundliEngine(SwissEphemeris())

    private fun circDiff(a: Double, b: Double): Double {
        val d = abs(a - b) % 360.0
        return min(d, 360.0 - d)
    }

    @Test
    fun onDeviceEngineMatchesReference() {
        val charts = Json.parseToJsonElement(
            javaClass.getResource("/golden/charts.json")!!.readText()
        ).jsonArray

        var maxDelta = 0.0
        for (chartEl in charts) {
            val g = chartEl.jsonObject
            val input = g["input"]!!.jsonObject
            val (y, mo, d) = input["date"]!!.jsonPrimitive.content.split("-").map { it.toInt() }
            val (h, mi, s) = input["time"]!!.jsonPrimitive.content.split(":").map { it.toInt() }

            val birth = BirthInput(
                year = y, month = mo, day = d, hour = h, minute = mi, second = s,
                tz = input["tz"]!!.jsonPrimitive.content,
                lat = input["lat"]!!.jsonPrimitive.double,
                lon = input["lon"]!!.jsonPrimitive.double,
                name = input["name"]!!.jsonPrimitive.content,
            )
            val chart = engine.computeChart(birth)
            val label = birth.name

            // Ascendant
            maxDelta = maxOf(maxDelta, assertBody(label, g["ascendant"]!!.jsonObject, chart.ascendant))
            // Planets
            val byName = chart.planets.associateBy { it.name }
            for (pEl in g["planets"]!!.jsonArray) {
                val gp = pEl.jsonObject
                val name = gp["name"]!!.jsonPrimitive.content
                maxDelta = maxOf(maxDelta, assertBody(label, gp, byName.getValue(name)))
            }
        }
        println("EphemerisGoldenTest: max longitude delta = %.5f deg".format(maxDelta))
    }

    /** Returns the longitude delta so the suite can report the worst case. */
    private fun assertBody(chartLabel: String, golden: kotlinx.serialization.json.JsonObject, got: Placement): Double {
        val name = golden["name"]!!.jsonPrimitive.content
        val where = "$chartLabel / $name"
        val delta = circDiff(golden["longitude"]!!.jsonPrimitive.double, got.longitude)
        assertTrue("$where longitude off by $delta deg (tol $LON_TOL)", delta <= LON_TOL)
        assertEquals("$where sign_index", golden["sign_index"]!!.jsonPrimitive.int, got.signIndex)
        assertEquals("$where nakshatra_index", golden["nakshatra_index"]!!.jsonPrimitive.int, got.nakshatraIndex)
        assertEquals("$where pada", golden["pada"]!!.jsonPrimitive.int, got.pada)
        assertEquals("$where house", golden["house"]!!.jsonPrimitive.int, got.house)
        return delta
    }
}
