package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * One cached SwissEphemeris is shared app-wide; concurrent casts must match
 * serial ones. Longitudes are compared to 1e-9° because SwissEph caches
 * intermediate terms, so the last few ulps depend on call order.
 */
class SwissEphemerisConcurrencyTest {

    private val tol = 1e-9

    private fun assertSameChart(expected: Chart, actual: Chart) {
        val label = expected.input.toString()
        assertEquals(label, expected.julianDayUt, actual.julianDayUt, 0.0)
        assertEquals(label, expected.ayanamsa, actual.ayanamsa, tol)
        val e = listOf(expected.ascendant) + expected.planets
        val a = listOf(actual.ascendant) + actual.planets
        assertEquals(label, e.map { it.name }, a.map { it.name })
        e.zip(a).forEach { (x, y) ->
            assertEquals("$label ${x.name}", x.longitude, y.longitude, tol)
            assertEquals(
                "$label ${x.name}",
                x.copy(longitude = 0.0, degreesInSign = 0.0),
                y.copy(longitude = 0.0, degreesInSign = 0.0),
            )
        }
    }

    @Test
    fun concurrentChartsMatchSerialResults() {
        val engine = KundliEngine(SwissEphemeris())
        val births = (0 until 48).map { i ->
            BirthInput(
                year = 1940 + i, month = 1 + i % 12, day = 1 + i % 28,
                hour = i % 24, minute = (i * 7) % 60, second = 0,
                tz = "Asia/Kolkata", lat = 8.0 + i % 29, lon = 68.0 + i % 29,
            )
        }
        val serial = births.map(engine::computeChart)

        val pool = Executors.newFixedThreadPool(8)
        try {
            repeat(3) {
                val futures = births.map { b -> pool.submit(Callable { engine.computeChart(b) }) }
                serial.zip(futures).forEach { (s, f) -> assertSameChart(s, f.get(60, TimeUnit.SECONDS)) }
            }
        } finally {
            pool.shutdownNow()
        }
    }
}
