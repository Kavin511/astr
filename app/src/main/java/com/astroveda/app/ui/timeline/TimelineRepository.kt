package com.astroveda.app.ui.timeline

import com.astroveda.core.AntarFacts
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.Dasha
import com.astroveda.core.Ephemeris
import com.astroveda.core.LifeTimeline
import com.astroveda.core.Place
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.TimeWindow
import com.astroveda.core.TimelineEvent
import com.astroveda.core.VimshottariDasha
import com.astroveda.core.YearView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** Computes timeline years, their events and antardasha facts off the main thread, cached per chart and ayanamsa. */
internal object TimelineRepository {

    private data class YearKey(val chart: Chart, val config: ChartConfig, val year: Int, val tz: String)
    private data class AntarKey(val chart: Chart, val config: ChartConfig, val maha: String, val antar: String, val window: TimeWindow)

    private val years = HashMap<YearKey, YearView>()
    private val events = HashMap<YearKey, List<TimelineEvent>>()
    private val antars = HashMap<AntarKey, AntarFacts>()
    private val dashas = HashMap<Chart, Dasha>()
    private val ephemerides = HashMap<ChartConfig, Ephemeris>()

    @Synchronized
    private fun ephemeris(config: ChartConfig): Ephemeris = ephemerides.getOrPut(config) { SwissEphemeris(config) }

    @Synchronized
    fun dasha(chart: Chart): Dasha = dashas.getOrPut(chart) { VimshottariDasha.compute(chart, null) }

    @Synchronized
    fun cachedYear(chart: Chart, config: ChartConfig, year: Int, place: Place): YearView? = years[YearKey(chart, config, year, place.tz)]

    suspend fun year(chart: Chart, config: ChartConfig, year: Int, place: Place): YearView {
        val key = YearKey(chart, config, year, place.tz)
        synchronized(this) { years[key] }?.let { return it }
        return withContext(Dispatchers.Default) {
            LifeTimeline.year(ephemeris(config), chart, dasha(chart), year, ZoneId.of(place.tz))
                .also { synchronized(this@TimelineRepository) { years[key] = it } }
        }
    }

    suspend fun events(chart: Chart, config: ChartConfig, year: Int, place: Place): List<TimelineEvent> {
        val key = YearKey(chart, config, year, place.tz)
        synchronized(this) { events[key] }?.let { return it }
        return withContext(Dispatchers.Default) {
            LifeTimeline.events(ephemeris(config), dasha(chart), year, place)
                .also { synchronized(this@TimelineRepository) { events[key] = it } }
        }
    }

    suspend fun antar(chart: Chart, config: ChartConfig, maha: String, antar: String, window: TimeWindow): AntarFacts {
        val key = AntarKey(chart, config, maha, antar, window)
        synchronized(this) { antars[key] }?.let { return it }
        return withContext(Dispatchers.Default) {
            LifeTimeline.antar(ephemeris(config), chart, maha, antar, window)
                .also { synchronized(this@TimelineRepository) { antars[key] = it } }
        }
    }
}
