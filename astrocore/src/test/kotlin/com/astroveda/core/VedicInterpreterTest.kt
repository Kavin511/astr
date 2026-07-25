package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The interpreter must be deterministic (same chart -> same natal reading) and
 * produce real, chart-specific, non-empty prose for every topic.
 */
class VedicInterpreterTest {

    // A fixed reference chart (Bengaluru, 1990-01-01 06:30 IST) via the engine.
    private val chart: Chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(
            year = 1990, month = 1, day = 1, hour = 6, minute = 30, second = 0,
            tz = "Asia/Kolkata", lat = 12.9716, lon = 77.5946, name = "Test",
        ),
    )

    private val natalTopics = listOf(
        "personality", "career", "love", "marriage", "wealth",
        "health", "family", "education", "remedies", "mangal_dosha",
    )

    @Test
    fun everyTopicProducesNonEmptyReading() {
        val allTopics = natalTopics + listOf("dasha", "sade_sati", "today", "week", "month", "year")
        for (t in allTopics) {
            val r = VedicInterpreter.interpret(chart, t)
            assertTrue("title blank for $t", r.title.isNotBlank())
            assertTrue("no paragraphs for $t", r.paragraphs.isNotEmpty())
            assertTrue("reading too short for $t", r.text().length > 80)
        }
    }

    @Test
    fun natalReadingsAreDeterministic() {
        for (t in natalTopics) {
            val a = VedicInterpreter.interpret(chart, t).text()
            val b = VedicInterpreter.interpret(chart, t).text()
            assertEquals("non-deterministic reading for $t", a, b)
        }
    }

    @Test
    fun readingsAreChartSpecific() {
        val ascSign = AstroConstants.SIGNS_EN[chart.ascendant.signIndex]
        val personality = VedicInterpreter.interpret(chart, "personality").text()
        assertTrue("personality should reference ascendant $ascSign", personality.contains(ascSign))
    }

    @Test
    fun mangalDoshaMatchesMarsHouse() {
        val mars = chart.planets.first { it.name == "Mars" }
        val text = VedicInterpreter.interpret(chart, "mangal_dosha").text()
        val doshaHouses = setOf(1, 2, 4, 7, 8, 12)
        if (mars.house in doshaHouses) {
            assertTrue("should report dosha present for Mars in house ${mars.house}", text.contains("present"))
        } else {
            assertTrue("should report dosha absent for Mars in house ${mars.house}", text.contains("not present"))
        }
    }
}
