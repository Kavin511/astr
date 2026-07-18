package com.astroveda.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.astroveda.core.Ayanamsa
import com.astroveda.core.ChartConfig

/**
 * App-wide, Compose-observable user preferences for how charts are calculated
 * and drawn. In-memory for v1 (charts re-cast on demand); persistence can be
 * added later via [ProfileStore]. Read by the Kundli, Predictions and Settings
 * screens; written by Settings.
 */
object AstroSettings {

    /** Visual layout of the chart — same data, different regional convention. */
    enum class ChartStyle(val label: String) {
        NORTH("North Indian"),
        SOUTH("South Indian"),
        EAST("East Indian"),
    }

    /** Ayanamsa (sidereal zero-point). Changing it re-casts with a new config. */
    var ayanamsa by mutableStateOf(Ayanamsa.LAHIRI)

    /** Preferred chart rendering style. */
    var chartStyle by mutableStateOf(ChartStyle.NORTH)

    /** Calculation config derived from the current settings. */
    fun chartConfig(): ChartConfig = ChartConfig(ayanamsa = ayanamsa)
}
