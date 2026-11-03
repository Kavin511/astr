package com.astroveda.app.ui.today

import com.astroveda.app.data.City
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.DailyOutlook
import com.astroveda.core.DayOutlook
import com.astroveda.core.Ephemeris
import com.astroveda.core.ObservanceDay
import com.astroveda.core.Panchang
import com.astroveda.core.PanchangEngine
import com.astroveda.core.Place
import com.astroveda.core.SwissEphemeris
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal data class TodayData(
    val panchang: Panchang,
    val outlook: DayOutlook,
    val observances: List<ObservanceDay>,
)

/**
 * Computes the Today content off the main thread and keeps the latest result,
 * so returning to the tab is instant; a new date, city, chart or ayanamsa
 * computes afresh. The Panchang is always Lahiri; the day score uses the
 * chart's own ayanamsa.
 */
internal object TodayRepository {
    const val OBSERVANCE_DAYS = 30

    private data class Key(val date: LocalDate, val place: Place, val chart: Chart, val config: ChartConfig)

    private val lahiri = ChartConfig()
    private val ephemerides = HashMap<ChartConfig, Ephemeris>()
    private var latest: Pair<Key, TodayData>? = null

    private fun key(date: LocalDate, city: City, chart: Chart, config: ChartConfig) =
        Key(date, Place(city.lat, city.lon, city.tz), chart, config)

    @Synchronized
    fun cached(date: LocalDate, city: City, chart: Chart, config: ChartConfig): TodayData? =
        latest?.takeIf { it.first == key(date, city, chart, config) }?.second

    suspend fun load(date: LocalDate, city: City, chart: Chart, config: ChartConfig): TodayData =
        cached(date, city, chart, config) ?: withContext(Dispatchers.Default) {
            val key = key(date, city, chart, config)
            val panchang = PanchangEngine.compute(ephemeris(lahiri), date, key.place)
            TodayData(
                panchang = panchang,
                outlook = DailyOutlook.compute(ephemeris(config), chart, panchang),
                observances = PanchangEngine.observances(ephemeris(lahiri), date, OBSERVANCE_DAYS, key.place),
            ).also { store(key, it) }
        }

    @Synchronized
    private fun store(key: Key, data: TodayData) {
        latest = key to data
    }

    @Synchronized
    private fun ephemeris(config: ChartConfig): Ephemeris = ephemerides.getOrPut(config) { SwissEphemeris(config) }
}
