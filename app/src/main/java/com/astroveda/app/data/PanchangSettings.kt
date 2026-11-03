package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * The city the Today Panchang is computed for. Defaults to the birth place;
 * a city picked on the Today screen overrides it until reset. Compose-
 * observable and persisted in SharedPreferences; call [init] once at startup.
 */
object PanchangSettings {
    private const val PREFS = "panchang"
    private const val KEY_NAME = "name"
    private const val KEY_STATE = "state"
    private const val KEY_LAT = "lat"
    private const val KEY_LON = "lon"
    private const val KEY_TZ = "tz"

    private var prefs: SharedPreferences? = null
    private var chosenState by mutableStateOf<City?>(null)

    /** The city picked for the Panchang, or null when following the birth place. */
    val chosen: City? get() = chosenState

    /** Effective Panchang city: [chosen], else the birth place, else null (no profile yet). */
    val city: City?
        get() = chosenState ?: UserProfile.chart?.let { birthCity() }

    /** Pick a Panchang city; null resets to the birth place. */
    fun setCity(city: City?) {
        chosenState = city
        val editor = prefs?.edit() ?: return
        if (city == null) {
            editor.clear()
        } else {
            editor.putString(KEY_NAME, city.name)
                .putString(KEY_STATE, city.state)
                .putString(KEY_LAT, city.lat.toString())
                .putString(KEY_LON, city.lon.toString())
                .putString(KEY_TZ, city.tz)
        }
        editor.apply()
    }

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        val name = p.getString(KEY_NAME, null) ?: return
        val lat = p.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return
        val lon = p.getString(KEY_LON, null)?.toDoubleOrNull() ?: return
        chosenState = City(
            name = name,
            lat = lat,
            lon = lon,
            tz = p.getString(KEY_TZ, null) ?: "Asia/Kolkata",
            state = p.getString(KEY_STATE, null).orEmpty(),
        )
    }

    private fun birthCity(): City? {
        val b = UserProfile.birth ?: return null
        return City(
            name = UserProfile.cityLabel ?: String.format(Locale.ROOT, "%.4f, %.4f", b.lat, b.lon),
            lat = b.lat,
            lon = b.lon,
            tz = b.tz,
        )
    }
}
