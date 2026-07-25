package com.astroveda.app.data

import com.astroveda.core.BirthInput
import com.astroveda.core.VedicInterpreter
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Computes the current planetary transit positions on-device (via the same Swiss
 * Ephemeris engine used for natal charts), for the transit-sensitive readings
 * (horoscopes, Sade Sati).
 *
 * Planet sign placements are geocentric and effectively location-independent, so
 * a reference location is fine; the ayanamsa is taken from the user's settings so
 * transit signs are measured on the same zodiac as their natal chart.
 */
object TransitProvider {

    fun current(): VedicInterpreter.TransitContext {
        val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
        val birth = BirthInput(
            year = now.year, month = now.monthValue, day = now.dayOfMonth,
            hour = now.hour, minute = now.minute, second = 0,
            tz = "Asia/Kolkata", lat = 0.0, lon = 0.0, name = "transit",
        )
        val chart = Astro.engine(AstroSettings.chartConfig()).computeChart(birth)
        fun signOf(name: String) = chart.planets.firstOrNull { it.name == name }?.signIndex ?: 0
        return VedicInterpreter.TransitContext(
            saturnSignIndex = signOf("Saturn"),
            jupiterSignIndex = signOf("Jupiter"),
            sunSignIndex = signOf("Sun"),
            moonSignIndex = signOf("Moon"),
        )
    }
}
