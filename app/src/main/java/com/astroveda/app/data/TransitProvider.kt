package com.astroveda.app.data

import com.astroveda.core.BirthInput
import com.astroveda.core.ChartConfig
import com.astroveda.core.VedicInterpreter
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Computes the current planetary transit positions on-device (via the same Swiss
 * Ephemeris engine used for natal charts), for the transit-sensitive readings
 * (horoscopes, Sade Sati).
 *
 * Planet sign placements are geocentric and effectively location-independent, so
 * a reference location is fine; pass the [ChartConfig] the natal chart was cast
 * with so transit signs are measured on the same zodiac.
 */
object TransitProvider {

    fun current(config: ChartConfig, now: Instant = Instant.now()): VedicInterpreter.TransitContext {
        val at = ZonedDateTime.ofInstant(now, ZoneId.of("Asia/Kolkata"))
        val birth = BirthInput(
            year = at.year, month = at.monthValue, day = at.dayOfMonth,
            hour = at.hour, minute = at.minute, second = 0,
            tz = "Asia/Kolkata", lat = 0.0, lon = 0.0, name = "transit",
        )
        val chart = Astro.engine(config).computeChart(birth)
        fun signOrNull(name: String) = chart.planets.firstOrNull { it.name == name }?.signIndex
        fun signOf(name: String) = chart.planet(name).signIndex
        return VedicInterpreter.TransitContext(
            saturnSignIndex = signOf("Saturn"),
            jupiterSignIndex = signOf("Jupiter"),
            sunSignIndex = signOf("Sun"),
            moonSignIndex = signOf("Moon"),
            marsSignIndex = signOrNull("Mars"),
            mercurySignIndex = signOrNull("Mercury"),
            venusSignIndex = signOrNull("Venus"),
            rahuSignIndex = signOrNull("Rahu"),
        )
    }
}
