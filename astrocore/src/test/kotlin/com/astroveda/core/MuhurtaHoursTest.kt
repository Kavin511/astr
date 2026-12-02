package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class MuhurtaHoursTest {

    private val eph = SwissEphemeris()
    private val place = Place(9.9252, 78.1198)

    @Test
    fun lagnaChangesMatchReference() {
        val rows = Json.parseToJsonElement(javaClass.getResource("/golden/lagna.json")!!.readText()).jsonArray
        var compared = 0
        for (r in rows) {
            val o = r.jsonObject
            val p = o["place"]!!.jsonObject
            val at = Place(p["lat"]!!.jsonPrimitive.double, p["lon"]!!.jsonPrimitive.double)
            val got = MuhurtaHours.lagnaChanges(eph, o["from"]!!.jsonPrimitive.double, o["to"]!!.jsonPrimitive.double, at)
            val want = o["changes"]!!.jsonArray.map { it.jsonObject["jd"]!!.jsonPrimitive.double to it.jsonObject["sign"]!!.jsonPrimitive.int }
            assertEquals("change count at ${p["label"]}", want.size, got.size)
            for ((g, w) in got.zip(want)) {
                assertEquals(w.second, g.second)
                assertTrue("${p["label"]}: ${(g.first - w.first) * 86400} s", abs(g.first - w.first) * 86400 < 10)
                compared++
            }
        }
        assertEquals(108, compared)
    }

    private fun slots(date: LocalDate, purpose: Purpose, moon: Int = 0, lagna: Int = 0): Pair<DayFacts, List<HourSlot>> {
        val f = Muhurta.facts(eph, date, place)
        return f to MuhurtaHours.hours(eph, f, place, purpose, moon, lagna)
    }

    @Test
    fun slotsCoverDaylightWithoutGaps() {
        val (f, s) = slots(LocalDate.of(2027, 1, 21), Purpose.PROPERTY)
        assertEquals(f.sunrise, s.first().window.start)
        assertEquals(f.sunset, s.last().window.end)
        s.zipWithNext().forEach { (a, b) -> assertEquals(a.window.end, b.window.start) }
    }

    @Test
    fun kaalsAreAvoidedAndRahuKaalMatchesTheDay() {
        val (f, s) = slots(LocalDate.of(2027, 1, 22), Purpose.GENERAL)
        val rahu = s.filter { HourFlag.RAHU_KAAL in it.flags }
        assertTrue(abs(f.rahuKaal.start.toEpochMilli() - rahu.first().window.start.toEpochMilli()) < 1000)
        assertTrue(abs(f.rahuKaal.end.toEpochMilli() - rahu.last().window.end.toEpochMilli()) < 1000)
        s.filter { it.flags.any { f -> f in setOf(HourFlag.RAHU_KAAL, HourFlag.YAMAGANDA, HourFlag.GULIKA) } }
            .forEach { assertEquals(HourQuality.AVOID, it.quality) }
    }

    @Test
    fun abhijitIsBestOnlyWithASuitingLagnaAndNeverOnWednesday() {
        val (_, wed) = slots(LocalDate.of(2027, 1, 20), Purpose.GENERAL)
        assertFalse(wed.any { HourFlag.ABHIJIT in it.flags })
        val (_, thu) = slots(LocalDate.of(2027, 1, 21), Purpose.GENERAL, moon = 6, lagna = 6)
        val abhijit = thu.filter { HourFlag.ABHIJIT in it.flags }
        assertTrue(abhijit.isNotEmpty())
        abhijit.forEach {
            val want = if (it.lagna in MuhurtaHours.LAGNAS.getValue(Purpose.GENERAL)) HourQuality.BEST else HourQuality.GOOD
            if (it.quality != HourQuality.AVOID) assertEquals(want, it.quality)
        }
    }

    @Test
    fun lagnaEighthFromTheMoonIsAvoided() {
        val (_, s) = slots(LocalDate.of(2027, 1, 21), Purpose.PROPERTY, moon = 9, lagna = 4)
        val ashtama = s.filter { it.lagna == 4 || it.lagna == 11 }
        assertTrue(ashtama.isNotEmpty())
        ashtama.forEach { assertEquals(HourQuality.AVOID, it.quality) }
    }
}
