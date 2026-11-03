package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Validates [PanchangEngine] against vectors from the independent Python
 * implementation (engine/export_panchang_golden.py, pyswisseph 2.10).
 * Term indices and observances must match exactly; every time within 2 minutes.
 */
class PanchangGoldenTest {

    private val golden = Json.parseToJsonElement(javaClass.getResource("/golden/panchang.json")!!.readText()).jsonObject
    private val eph = SwissEphemeris()
    private val tolerance = Duration.ofMinutes(2)

    private fun assertNear(label: String, expected: Instant, actual: Instant) {
        val diff = Duration.between(expected, actual).abs()
        assertTrue("$label: expected $expected, got $actual (off by ${diff.seconds}s)", diff <= tolerance)
    }

    private fun instantOrNull(e: JsonElement?): Instant? =
        if (e == null || e is JsonNull) null else Instant.parse(e.jsonPrimitive.content)

    private fun assertWindow(label: String, expected: JsonElement?, actual: TimeWindow?) {
        if (expected == null || expected is JsonNull) {
            assertNull(label, actual)
            return
        }
        val o = expected.jsonObject
        assertNear("$label start", Instant.parse(o.getValue("start").jsonPrimitive.content), actual!!.start)
        assertNear("$label end", Instant.parse(o.getValue("end").jsonPrimitive.content), actual.end)
    }

    private fun assertSpans(label: String, expected: JsonElement, actual: List<Span>) {
        val e = expected.jsonArray.map { it.jsonObject }
        assertEquals("$label indices", e.map { it.getValue("index").jsonPrimitive.int }, actual.map { it.index })
        e.zip(actual).forEach { (x, y) ->
            assertNear("$label[${y.index}] start", Instant.parse(x.getValue("start").jsonPrimitive.content), y.start)
            assertNear("$label[${y.index}] end", Instant.parse(x.getValue("end").jsonPrimitive.content), y.end)
        }
    }

    private fun place(o: JsonObject) = Place(
        o.getValue("lat").jsonPrimitive.double,
        o.getValue("lon").jsonPrimitive.double,
        o.getValue("tz").jsonPrimitive.content,
    )

    @Test
    fun daysMatchReference() {
        val days = golden.getValue("days").jsonArray
        assertTrue(days.size >= 20)
        for (el in days) {
            val o = el.jsonObject
            val label = o.getValue("label").jsonPrimitive.content
            val p = PanchangEngine.compute(eph, LocalDate.parse(o.getValue("date").jsonPrimitive.content), place(o))

            assertEquals("$label vara", o.getValue("vara").jsonPrimitive.int, p.vara)
            assertNear("$label sunrise", instantOrNull(o["sunrise"])!!, p.sunrise)
            assertNear("$label sunset", instantOrNull(o["sunset"])!!, p.sunset)
            assertNear("$label next sunrise", instantOrNull(o["next_sunrise"])!!, p.nextSunrise)
            for ((key, actual) in listOf("moonrise" to p.moonrise, "moonset" to p.moonset)) {
                val expected = instantOrNull(o[key])
                if (expected == null) assertNull("$label $key", actual) else assertNear("$label $key", expected, actual!!)
            }
            assertSpans("$label tithi", o.getValue("tithis"), p.tithis)
            assertSpans("$label nakshatra", o.getValue("nakshatras"), p.nakshatras)
            assertSpans("$label yoga", o.getValue("yogas"), p.yogas)
            assertSpans("$label karana", o.getValue("karanas"), p.karanas)
            assertWindow("$label rahu kaal", o["rahu_kaal"], p.rahuKaal)
            assertWindow("$label yamaganda", o["yamaganda"], p.yamaganda)
            assertWindow("$label gulika", o["gulika"], p.gulika)
            assertWindow("$label abhijit", o["abhijit"], p.abhijit)
            assertWindow("$label brahma muhurta", o["brahma_muhurta"], p.brahmaMuhurta)
        }
    }

    @Test
    fun spansCoverTheWholeDay() {
        for (el in golden.getValue("days").jsonArray) {
            val o = el.jsonObject
            val p = PanchangEngine.compute(eph, LocalDate.parse(o.getValue("date").jsonPrimitive.content), place(o))
            for (spans in listOf(p.tithis, p.nakshatras, p.yogas, p.karanas)) {
                assertTrue(!spans.first().start.isAfter(p.sunrise))
                assertTrue(!spans.last().end.isBefore(p.nextSunrise))
                spans.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start) }
            }
        }
    }

    @Test
    fun observancesMatchReference() {
        for (el in golden.getValue("observances").jsonArray) {
            val o = el.jsonObject
            val label = o.getValue("label").jsonPrimitive.content
            val actual = PanchangEngine.observances(
                eph,
                LocalDate.parse(o.getValue("from").jsonPrimitive.content),
                o.getValue("days").jsonPrimitive.int,
                place(o),
            )
            val expected = o.getValue("observances").jsonArray.map {
                val x = it.jsonObject
                ObservanceDay(
                    date = LocalDate.parse(x.getValue("date").jsonPrimitive.content),
                    observance = Observance.valueOf(x.getValue("kind").jsonPrimitive.content),
                    tithi = x.getValue("tithi").jsonPrimitive.intOrNull,
                    signIndex = x.getValue("sign").jsonPrimitive.intOrNull,
                )
            }
            assertTrue("$label is empty", expected.isNotEmpty())
            assertEquals(label, expected, actual)
        }
    }
}
