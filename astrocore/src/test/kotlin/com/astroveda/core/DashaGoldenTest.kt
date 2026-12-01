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
import java.time.OffsetDateTime
import kotlin.math.abs

/**
 * Validates the Kotlin Vimshottari Dasha against the golden vectors exported
 * from the Python reference engine. Feeds each golden birth's Moon longitude +
 * birth Julian Day (and the fixed "now") into [VimshottariDasha.compute] and
 * asserts the Maha Dasha lords, order, years, and birth balance reproduce the
 * reference exactly, with a small tolerance for computed dates.
 *
 * Proves the dasha port with no ephemeris required (same style as
 * DerivationGoldenTest).
 */
class DashaGoldenTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadGolden(name: String) =
        json.parseToJsonElement(
            javaClass.getResource("/golden/$name")!!.readText()
        )

    // Years compare very tightly (pure ratios). Dates come from float JD +
    // rounding on both sides, so allow ~2 seconds of slack.
    private val yearsTol = 1e-6
    private val dateTolMillis = 2_000L

    @Test
    fun dashaMatchesReference() {
        val births = loadGolden("dasha.json").jsonArray
        assertEquals("expected 7 golden births", 7, births.size)
        var checkedMaha = 0

        for (el in births) {
            val entry = el.jsonObject
            val name = entry["name"]!!.jsonPrimitive.content
            val moonLon = entry["moon_longitude"]!!.jsonPrimitive.double
            val birthJd = entry["birth_julian_day_ut"]!!.jsonPrimitive.double
            val now = OffsetDateTime.parse(entry["now"]!!.jsonPrimitive.content).toInstant()
            val expected = entry["result"]!!.jsonObject

            val computed = VimshottariDasha.compute(moonLon, birthJd, now)

            // --- Scalar birth facts ---
            assertEquals("$name nakshatra_index",
                expected["birth_nakshatra_index"]!!.jsonPrimitive.int,
                computed.birthNakshatraIndex)
            assertEquals("$name birth_nakshatra",
                expected["birth_nakshatra"]!!.jsonPrimitive.content,
                computed.birthNakshatra)
            assertEquals("$name starting_lord",
                expected["starting_lord"]!!.jsonPrimitive.content,
                computed.startingLord)
            assertEquals("$name balance_years",
                expected["balance_years"]!!.jsonPrimitive.double,
                computed.balanceYears, yearsTol)
            assertEquals("$name fraction_elapsed",
                expected["fraction_elapsed"]!!.jsonPrimitive.double,
                computed.fractionElapsed, yearsTol)

            // --- Maha Dasha timeline: lords, order, years, dates ---
            val expMaha = expected["maha_dashas"]!!.jsonArray
            assertEquals("$name maha count", expMaha.size, computed.mahaDashas.size)
            assertEquals("$name maha count is 9", 9, computed.mahaDashas.size)

            for (i in expMaha.indices) {
                val exp = expMaha[i].jsonObject
                val got = computed.mahaDashas[i]
                val where = "$name maha[$i]"
                assertEquals("$where lord",
                    exp["lord"]!!.jsonPrimitive.content, got.lord)
                assertEquals("$where years",
                    exp["years"]!!.jsonPrimitive.double, got.years, yearsTol)
                assertDateClose("$where start",
                    exp["start_date"]!!.jsonPrimitive.content, got.startDate)
                assertDateClose("$where end",
                    exp["end_date"]!!.jsonPrimitive.content, got.endDate)
                checkedMaha++
            }

            // Timeline must span the full 120-year cycle from the notional start.
            val totalYears = computed.mahaDashas.sumOf { it.years }
            val notionalTotal = computed.balanceYears +
                (120.0 - VimshottariDasha.YEARS.getValue(computed.startingLord))
            assertEquals("$name spans full cycle", notionalTotal, totalYears, 1e-6)
            assertTrue("$name covers >100 years", totalYears > 100.0)

            // --- Current Maha Dasha + Antar Dashas ---
            val expCurrent = expected["current"]!!.jsonObject
            val gotCurrent = computed.current!!
            val expCurMaha = expCurrent["maha"]!!.jsonObject
            assertEquals("$name current lord",
                expCurMaha["lord"]!!.jsonPrimitive.content, gotCurrent.maha.lord)

            val expAntar = expCurrent["antar_dashas"]!!.jsonArray
            assertEquals("$name antar count", expAntar.size, gotCurrent.antarDashas.size)
            for (i in expAntar.indices) {
                val exp = expAntar[i].jsonObject
                val got = gotCurrent.antarDashas[i]
                val where = "$name antar[$i]"
                assertEquals("$where lord",
                    exp["lord"]!!.jsonPrimitive.content, got.lord)
                assertEquals("$where years",
                    exp["years"]!!.jsonPrimitive.double, got.years, yearsTol)
                assertDateClose("$where start",
                    exp["start_date"]!!.jsonPrimitive.content, got.startDate)
                assertDateClose("$where end",
                    exp["end_date"]!!.jsonPrimitive.content, got.endDate)
            }
        }

        // 6 births * 9 maha dashas each.
        assertEquals(63, checkedMaha)
    }

    /** Compare two ISO-8601 instants (possibly "+00:00" vs "Z") within tolerance. */
    private fun assertDateClose(where: String, expectedIso: String, actualIso: String) {
        val expMs = OffsetDateTime.parse(expectedIso).toInstant().toEpochMilli()
        val actMs = OffsetDateTime.parse(actualIso).toInstant().toEpochMilli()
        assertTrue(
            "$where date mismatch: expected=$expectedIso actual=$actualIso " +
                "(${abs(expMs - actMs)}ms apart)",
            abs(expMs - actMs) <= dateTolMillis,
        )
    }
}
