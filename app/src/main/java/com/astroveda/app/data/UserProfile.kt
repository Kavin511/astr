package com.astroveda.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.astroveda.core.BirthInput
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig

/**
 * App-wide holder for the user's current kundli, so the chat can be grounded in
 * it. [chart] is Compose-observable (UI reacts when it loads/changes).
 *
 * Persistence: the source of truth is the [BirthInput]; it's saved to DataStore
 * via [ProfileStore] and the chart is recomputed on launch (see AstrApp).
 */
object UserProfile {
    var chart by mutableStateOf<Chart?>(null)
        private set

    /** The calculation config [chart] was cast with; transits compared with it use the same. */
    var chartConfig by mutableStateOf(ChartConfig())
        private set
    var birth: BirthInput? = null
        private set

    /**
     * Human-readable birth place (e.g. "Chennai, Tamil Nadu"). The engine only
     * needs lat/lon/tz, so this is kept alongside purely to repopulate the city
     * field when the user edits their birth details. Null for legacy/unknown.
     */
    var cityLabel: String? = null
        private set

    /** Set the current chart, persist the birth details and queue the first-time reveal. */
    fun set(birth: BirthInput, chart: Chart, config: ChartConfig, cityLabel: String? = null) {
        this.birth = birth
        this.chartConfig = config
        this.chart = chart
        this.cityLabel = cityLabel
        ProfileStore.persist(birth, config, cityLabel)
        RevealStore.markPendingIfFirst()
    }

    /** Restore path (from DataStore) — updates memory without re-persisting. */
    internal fun restore(birth: BirthInput, chart: Chart, config: ChartConfig, cityLabel: String? = null) {
        this.birth = birth
        this.chartConfig = config
        this.chart = chart
        this.cityLabel = cityLabel
    }

    /**
     * Forget the current chart and birth details. Used by account deletion —
     * the in-memory state is dropped here and the persisted copy in DataStore
     * is cleared via [ProfileStore.clear].
     */
    fun clear() {
        this.birth = null
        this.chart = null
        this.chartConfig = ChartConfig()
        this.cityLabel = null
    }

    /** The name typed at birth entry, or null when none was given. */
    val givenName: String? get() = birth?.givenName()
}

/** [BirthInput.name] without the "Chart" placeholder saved for a blank name; null when none was given. */
fun BirthInput.givenName(): String? = name.trim().takeUnless { it.isEmpty() || it == "Chart" }
