package com.astroveda.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.astroveda.core.Ayanamsa
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig

/**
 * The chart Kundli, Readings, PDF and Match render on this tab.
 *
 * `personId == null` means "me": the four screens fall back to [UserProfile]
 * (chart, chartConfig, givenName, cityLabel), so Today, Planner, Timeline, Ask,
 * notifications, Panchang and reveal — which always show the user — are
 * unaffected by the viewed person. Kept in memory only; the app opens on "me"
 * every launch, so a stale view never survives a restart.
 */
object Viewing {

    /** The id of the saved person being viewed, or null while viewing me. */
    var personId by mutableStateOf<String?>(null)
        private set

    /** The chart for the viewed person, or null while viewing me. */
    var chart by mutableStateOf<Chart?>(null)
        private set

    var config by mutableStateOf<ChartConfig?>(null)
        private set

    /** Display name of the viewed person; null while viewing me. */
    var name by mutableStateOf<String?>(null)
        private set

    var cityLabel by mutableStateOf<String?>(null)
        private set

    /** Switch to a saved person; later reads of [chart] see this straight away. */
    fun setPerson(personId: String, chart: Chart, config: ChartConfig, name: String?, cityLabel: String?) {
        this.personId = personId
        this.chart = chart
        this.config = config
        this.name = name
        this.cityLabel = cityLabel
    }

    /** Return to me: the four screens fall back to [UserProfile]. */
    fun backToMe() {
        personId = null
        chart = null
        config = null
        name = null
        cityLabel = null
    }

    /**
     * Compute [person]'s chart with their stored ayanamsa (falls back to the
     * current one) and switch the view to them. Synchronous — the engine is
     * CPU-bound, and the caller already runs it off the main thread when
     * casting for a form save; call it from a background dispatcher.
     */
    fun switchTo(person: Person) {
        val ayanamsa = runCatching { Ayanamsa.valueOf(person.ayanamsa) }.getOrNull() ?: AstroSettings.chartConfig().ayanamsa
        val cfg = ChartConfig(ayanamsa = ayanamsa)
        val chart = Astro.engine(cfg).computeChart(person.birth.toBirthInput())
        setPerson(
            personId = person.id,
            chart = chart,
            config = cfg,
            name = person.birth.name.trim().takeUnless { it.isEmpty() || it == "Chart" }
                ?: person.relation,
            cityLabel = person.cityLabel,
        )
    }
}
