package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs

/**
 * Validates [TransitSearch], [SlowSky], [Gochara], [DoubleTransit], [DashaTimeline]
 * and [Muhurta] against engine/export_timing_golden.py (pyswisseph 2.10,
 * Moshier, Lahiri): an independent implementation of the same rules.
 *
 * Golden file: astrocore/src/test/resources/golden/timing.json
 */
class TimingGoldenTest {

    private val golden = Json.parseToJsonElement(javaClass.getResource("/golden/timing.json")!!.readText()).jsonObject
    private val eph = SwissEphemeris()
    private val range = golden.getValue("range").jsonArray.let { TimeWindow(at(it[0]), at(it[1])) }

    private fun at(e: kotlinx.serialization.json.JsonElement) = Instant.parse(e.jsonPrimitive.content)
    private fun str(o: JsonObject, k: String) = o.getValue(k).jsonPrimitive.content
    private fun int(o: JsonObject, k: String) = o.getValue(k).jsonPrimitive.int
    private fun bool(o: JsonObject, k: String) = o.getValue(k).jsonPrimitive.boolean

    private fun near(expected: Instant, actual: Instant, tolerance: Duration, what: String) =
        assertTrue("$what: expected $expected, got $actual", abs(Duration.between(expected, actual).toMillis()) <= tolerance.toMillis())

    private fun windowsMatch(expected: JsonArray, actual: List<TimeWindow>, tolerance: Duration, what: String) {
        assertEquals("$what count", expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) ->
            near(at(e.jsonArray[0]), a.start, tolerance, "$what start")
            near(at(e.jsonArray[1]), a.end, tolerance, "$what end")
        }
    }

    @Test
    fun ingressesMatchReference() {
        val expected = golden.getValue("ingresses").jsonArray.map { it.jsonObject }
        val actual = listOf(Body.JUPITER, Body.SATURN, Body.RAHU_MEAN).flatMap { TransitSearch.ingresses(eph, it, range) }
        assertEquals(expected.size, actual.size)
        for (e in expected) {
            val a = actual.single { it.body.name == str(e, "body") && abs(Duration.between(at(e.getValue("at")), it.at).toHours()) < 24 }
            near(at(e.getValue("at")), a.at, Duration.ofMinutes(10), "${a.body} ingress")
            assertEquals(int(e, "from_sign"), a.fromSign)
            assertEquals(int(e, "to_sign"), a.toSign)
            assertEquals(bool(e, "retrograde"), a.retrograde)
        }
    }

    @Test
    fun stationsAndWindowsMatchReference() {
        val stations = golden.getValue("stations").jsonArray.map { it.jsonObject }
        for (body in listOf(Body.JUPITER, Body.SATURN, Body.MERCURY, Body.VENUS, Body.MARS)) {
            val expected = stations.filter { str(it, "body") == body.name }
            val actual = TransitSearch.stations(eph, body, range)
            assertEquals("$body stations", expected.size, actual.size)
            expected.zip(actual).forEach { (e, a) ->
                near(at(e.getValue("at")), a.at, Duration.ofHours(3), "$body station")
                assertEquals(str(e, "kind"), a.kind.name)
            }
            windowsMatch(golden.getValue("retrograde").jsonObject.getValue(body.name).jsonArray,
                TransitSearch.retrogradeWindows(eph, body, range), Duration.ofHours(3), "$body retrograde")
        }
        for (body in listOf(Body.JUPITER, Body.VENUS, Body.MERCURY)) {
            windowsMatch(golden.getValue("combust").jsonObject.getValue(body.name).jsonArray,
                TransitSearch.combustWindows(eph, body, range), Duration.ofMinutes(30), "$body combust")
        }
    }

    @Test
    fun eclipsesMatchReference() {
        val p = golden.getValue("eclipse_place").jsonObject
        val place = Place(p.getValue("lat").jsonPrimitive.double, p.getValue("lon").jsonPrimitive.double, str(p, "tz"))
        val expected = golden.getValue("eclipses").jsonArray.map { it.jsonObject }
        val actual = TransitSearch.eclipses(eph, range, place)
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) ->
            assertEquals(str(e, "kind"), a.kind.name)
            near(at(e.getValue("max")), PanchangEngine.instant(a.maximumJdUt), Duration.ofMinutes(1), "${a.kind} maximum")
            assertEquals("${str(e, "max")} type", str(e, "type"), a.type.name)
            assertEquals("${str(e, "max")} visible", bool(e, "visible"), a.visible)
        }
    }

    @Test
    fun chartsMatchReference() {
        val spans = SlowSky.spans(eph, range)
        val expectedSpans = golden.getValue("sky_spans").jsonArray.map { it.jsonObject }
        assertEquals(expectedSpans.size, spans.size)
        expectedSpans.zip(spans).forEach { (e, a) ->
            assertEquals(int(e, "j"), a.jupiterSign)
            assertEquals(int(e, "s"), a.saturnSign)
            assertEquals(int(e, "r"), a.rahuSign)
            near(at(e.getValue("end")), a.window.end, Duration.ofMinutes(10), "span end")
        }
        var days = 0
        var dayMismatches = 0
        for (c in golden.getValue("charts").jsonArray.map { it.jsonObject }) {
            val b = c.getValue("birth").jsonObject
            val chart = KundliEngine(eph).computeChart(BirthInput(int(b, "y"), int(b, "mo"), int(b, "d"), int(b, "h"), int(b, "mi"), 0,
                str(b, "tz"), b.getValue("lat").jsonPrimitive.double, b.getValue("lon").jsonPrimitive.double))
            val label = str(c, "label")
            assertEquals(label, int(c, "lagna_sign"), chart.ascendant.signIndex)
            c.getValue("planet_signs").jsonObject.forEach { (n, s) -> assertEquals("$label $n", s.jsonPrimitive.int, chart.planet(n).signIndex) }
            val moon = chart.planet("Moon")
            assertEquals(int(c, "birth_nakshatra"), moon.nakshatraIndex)

            c.getValue("backdrop").jsonArray.zip(spans).forEach { (e, sp) ->
                assertEquals("$label backdrop", e.jsonPrimitive.int, Gochara.backdrop(sp.jupiterSign, sp.saturnSign, sp.rahuSign, moon.signIndex))
            }
            c.getValue("double_transit").jsonObject.forEach { (h, w) ->
                windowsMatch(w.jsonArray, DoubleTransit.windows(spans, chart, h.toInt()), Duration.ofMinutes(10), "$label double transit $h")
            }
            val crossings = c.getValue("crossings").jsonObject
            for ((key, body, target) in listOf(Triple("SATURN>Saturn", Body.SATURN, "Saturn"), Triple("SATURN>Jupiter", Body.SATURN, "Jupiter"), Triple("JUPITER>Moon", Body.JUPITER, "Moon"))) {
                val expected = crossings.getValue(key).jsonArray
                val actual = TransitSearch.crossings(eph, body, chart.planet(target).longitude, range)
                assertEquals("$label $key", expected.size, actual.size)
                expected.zip(actual).forEach { (e, a) -> near(at(e), a, Duration.ofMinutes(30), "$label $key") }
            }
            val nodes = DashaTimeline.within(VimshottariDasha.compute(chart), range)
            val expectedNodes = c.getValue("dasha").jsonArray.map { it.jsonObject }
            assertEquals("$label dasha nodes", expectedNodes.size, nodes.size)
            expectedNodes.zip(nodes).forEach { (e, a) ->
                assertEquals(int(e, "level"), a.level)
                assertEquals(e.getValue("lords").jsonArray.map { it.jsonPrimitive.content }, a.lords)
                near(at(e.getValue("start")), a.window.start, Duration.ofHours(1), "$label dasha start")
                near(at(e.getValue("end")), a.window.end, Duration.ofHours(1), "$label dasha end")
            }

            val p = c.getValue("place").jsonObject
            val place = Place(p.getValue("lat").jsonPrimitive.double, p.getValue("lon").jsonPrimitive.double, str(p, "tz"))
            for (d in c.getValue("days").jsonArray.map { it.jsonObject }) {
                days++
                val f = Muhurta.facts(eph, LocalDate.parse(str(d, "date")), place)
                near(at(d.getValue("sunrise")), f.sunrise, Duration.ofMinutes(2), "$label sunrise")
                val s = Muhurta.score(f, moon.signIndex, moon.nakshatraIndex)
                val same = int(d, "tithi") == f.tithi && int(d, "nakshatra") == f.nakshatra && int(d, "yoga") == f.yoga &&
                    int(d, "karana_type") == f.karanaType && int(d, "moon_sign") == f.moonSign && int(d, "vara") == f.vara &&
                    bool(d, "mercury_retro") == f.mercuryRetro && bool(d, "venus_combust") == f.venusCombust &&
                    bool(d, "jupiter_combust") == f.jupiterCombust && bool(d, "mars_retro") == f.marsRetro
                if (!same) { dayMismatches++; continue }
                assertEquals("$label ${str(d, "date")} tara", int(d, "tara"), s.tara)
                assertEquals("$label ${str(d, "date")} chandra", int(d, "chandra_bala"), s.chandraBala)
                assertEquals("$label ${str(d, "date")} base", int(d, "base"), s.base)
                assertEquals("$label ${str(d, "date")} backdrop", int(d, "backdrop"), s.backdrop)
                assertEquals("$label ${str(d, "date")} blocked", bool(d, "blocked"), s.blocked)
                d.getValue("scores").jsonObject.forEach { (purpose, v) ->
                    val expected = if (v is JsonNull) null else v.jsonPrimitive.int
                    assertEquals("$label ${str(d, "date")} $purpose", expected, s.scores.getValue(Purpose.valueOf(purpose)))
                }
            }
        }
        assertTrue("checked $days days", days >= 1000)
        assertTrue("$dayMismatches of $days days differ at sunrise (boundary cases)", dayMismatches <= days / 200)
    }
}
