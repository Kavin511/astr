package com.astroveda.app.ui.today

import com.astroveda.app.data.City
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.DailyOutlook
import com.astroveda.core.DayOutlook
import com.astroveda.core.Ephemeris
import com.astroveda.core.Muhurta
import com.astroveda.core.MuhurtaDay
import com.astroveda.core.ObservanceDay
import com.astroveda.core.Panchang
import com.astroveda.core.PanchangEngine
import com.astroveda.core.Place
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.heldFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal data class TodayData(
    val panchang: Panchang,
    val outlook: DayOutlook,
    val observances: List<ObservanceDay>,
    val muhurta: MuhurtaDay,
)

/**
 * Computes the Today content off the main thread and keeps the latest
 * results: the Panchang and observances per (date, place), the personal
 * outlook additionally per chart and ayanamsa. The Panchang is always
 * Lahiri; the day score uses the chart's own ayanamsa.
 */
internal object TodayRepository {
    const val OBSERVANCE_DAYS = 30

    private data class DayKey(val date: LocalDate, val place: Place)
    private data class Key(val day: DayKey, val chart: Chart, val config: ChartConfig)
    private class Calendar(val panchang: Panchang, val observances: List<ObservanceDay>)

    private val lahiri = ChartConfig()
    private val ephemerides = HashMap<ChartConfig, Ephemeris>()
    private var calendar: Pair<DayKey, Calendar>? = null
    private var latest: Pair<Key, TodayData>? = null

    private fun key(date: LocalDate, city: City, chart: Chart, config: ChartConfig) =
        Key(DayKey(date, Place(city.lat, city.lon, city.tz)), chart, config)

    @Synchronized
    fun cached(date: LocalDate, city: City, chart: Chart, config: ChartConfig): TodayData? =
        latest?.takeIf { it.first == key(date, city, chart, config) }?.second

    suspend fun load(date: LocalDate, city: City, chart: Chart, config: ChartConfig): TodayData =
        cached(date, city, chart, config) ?: withContext(Dispatchers.Default) {
            val key = key(date, city, chart, config)
            val cal = calendar(key.day)
            val muhurta = chart.planet("Moon").let { moon ->
                Muhurta.score(Muhurta.facts(ephemeris(config), date, key.day.place), moon.signIndex, moon.nakshatraIndex)
            }
            TodayData(
                panchang = cal.panchang,
                outlook = DailyOutlook.compute(ephemeris(config), chart, cal.panchang).heldFor(muhurta),
                observances = cal.observances,
                muhurta = muhurta,
            ).also { store(key, it) }
        }

    private fun calendar(day: DayKey): Calendar =
        synchronized(this) { calendar?.takeIf { it.first == day }?.second }
            ?: Calendar(
                PanchangEngine.compute(ephemeris(lahiri), day.date, day.place),
                PanchangEngine.observances(ephemeris(lahiri), day.date, OBSERVANCE_DAYS, day.place),
            ).also { synchronized(this) { calendar = day to it } }

    @Synchronized
    private fun store(key: Key, data: TodayData) {
        latest = key to data
    }

    @Synchronized
    private fun ephemeris(config: ChartConfig): Ephemeris = ephemerides.getOrPut(config) { SwissEphemeris(config) }
}
