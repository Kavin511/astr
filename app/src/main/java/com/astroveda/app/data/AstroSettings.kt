package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.astroveda.core.Ayanamsa
import com.astroveda.core.ChartConfig

/**
 * App-wide, Compose-observable user preferences for how charts are calculated
 * and drawn. Persisted with SharedPreferences so selections survive restarts;
 * reads happen through Compose state so the UI recomposes on change. Read by the
 * Kundli, Predictions and Settings screens; written by Settings.
 *
 * Call [init] once at app startup (see AstrApp).
 */
object AstroSettings {

    /** Visual layout of the chart — same data, different regional convention. */
    enum class ChartStyle(val label: String) {
        NORTH("North Indian"),
        SOUTH("South Indian"),
        EAST("East Indian"),
    }

    private const val PREFS = "astro_settings"
    private const val KEY_AYANAMSA = "ayanamsa"
    private const val KEY_STYLE = "chart_style"

    private var prefs: SharedPreferences? = null

    private var ayanamsaState by mutableStateOf(Ayanamsa.LAHIRI)
    private var chartStyleState by mutableStateOf(ChartStyle.NORTH)

    /** Ayanamsa (sidereal zero-point). Changing it re-casts with a new config. */
    var ayanamsa: Ayanamsa
        get() = ayanamsaState
        set(value) {
            ayanamsaState = value
            prefs?.edit()?.putString(KEY_AYANAMSA, value.name)?.apply()
        }

    /** Preferred chart rendering style. */
    var chartStyle: ChartStyle
        get() = chartStyleState
        set(value) {
            chartStyleState = value
            prefs?.edit()?.putString(KEY_STYLE, value.name)?.apply()
        }

    /** Load saved preferences. Safe to call once at startup. */
    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        p.getString(KEY_AYANAMSA, null)?.let { runCatching { ayanamsaState = Ayanamsa.valueOf(it) } }
        p.getString(KEY_STYLE, null)?.let { runCatching { chartStyleState = ChartStyle.valueOf(it) } }
    }

    /** Calculation config derived from the current settings. */
    fun chartConfig(): ChartConfig = ChartConfig(ayanamsa = ayanamsa)
}
