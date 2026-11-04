package com.astroveda.app.data

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.astroveda.core.Ayanamsa
import com.astroveda.core.BirthInput
import com.astroveda.core.ChartConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.dataStore by preferencesDataStore("astr_profile")

/**
 * Persists the user's birth details to DataStore and restores them on launch.
 * The chart is recomputed from the birth details via [Astro], in the ayanamsa
 * it was cast with, so stored state always matches the current engine.
 */
object ProfileStore {
    private val K_YEAR = intPreferencesKey("year")
    private val K_MONTH = intPreferencesKey("month")
    private val K_DAY = intPreferencesKey("day")
    private val K_HOUR = intPreferencesKey("hour")
    private val K_MIN = intPreferencesKey("minute")
    private val K_SEC = intPreferencesKey("second")
    private val K_TZ = stringPreferencesKey("tz")
    private val K_LAT = doublePreferencesKey("lat")
    private val K_LON = doublePreferencesKey("lon")
    private val K_NAME = stringPreferencesKey("name")
    private val K_CITY = stringPreferencesKey("city")  // display label for edit repopulation
    private val K_AYANAMSA = stringPreferencesKey("ayanamsa")

    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _restored = MutableStateFlow(false)

    /**
     * True once the launch-time restore has finished (with or without a saved
     * profile). Until then [UserProfile.chart] may still be null for a user who
     * has one, so screens show a loading state instead of onboarding.
     */
    val restored: StateFlow<Boolean> = _restored.asStateFlow()

    /** Call once from Application.onCreate — kicks off async restore. */
    fun init(context: Context) {
        appContext = context.applicationContext
        scope.launch {
            try {
                restore()
            } finally {
                _restored.value = true
            }
        }
    }

    fun persist(birth: BirthInput, config: ChartConfig, cityLabel: String? = null) {
        if (!::appContext.isInitialized) return
        scope.launch {
            appContext.dataStore.edit { p ->
                p[K_YEAR] = birth.year
                p[K_MONTH] = birth.month
                p[K_DAY] = birth.day
                p[K_HOUR] = birth.hour
                p[K_MIN] = birth.minute
                p[K_SEC] = birth.second
                p[K_TZ] = birth.tz
                p[K_LAT] = birth.lat
                p[K_LON] = birth.lon
                p[K_NAME] = birth.name
                p[K_AYANAMSA] = config.ayanamsa.name
                if (cityLabel != null) p[K_CITY] = cityLabel else p.remove(K_CITY)
            }
        }
    }

    /**
     * Wipe the persisted birth details. Called by account deletion so the on-disk
     * copy in DataStore is removed even after the in-memory [UserProfile] is
     * cleared. Fire-and-forget on the IO scope; safe if [init] was never called.
     */
    fun clear() {
        if (!::appContext.isInitialized) return
        scope.launch {
            appContext.dataStore.edit { it.clear() }
        }
    }

    /**
     * Like [clear] but suspends until the on-disk wipe is committed. Used by
     * account deletion so we never report success while birth details could
     * still be flushed to disk if the process is killed.
     */
    suspend fun clearAndAwait() {
        if (!::appContext.isInitialized) return
        appContext.dataStore.edit { it.clear() }
    }

    private suspend fun restore() {
        val p = appContext.dataStore.data.first()
        val year = p[K_YEAR] ?: return  // nothing saved yet
        val birth = BirthInput(
            year = year,
            month = p[K_MONTH] ?: return,
            day = p[K_DAY] ?: return,
            hour = p[K_HOUR] ?: return,
            minute = p[K_MIN] ?: return,
            second = p[K_SEC] ?: 0,
            tz = p[K_TZ] ?: return,
            lat = p[K_LAT] ?: return,
            lon = p[K_LON] ?: return,
            name = p[K_NAME] ?: "",
        )
        val config = p[K_AYANAMSA]?.let { runCatching { ChartConfig(ayanamsa = Ayanamsa.valueOf(it)) }.getOrNull() }
            ?: AstroSettings.chartConfig().also { fallback ->
                runCatching { appContext.dataStore.edit { it[K_AYANAMSA] = fallback.ayanamsa.name } }
            }
        runCatching {
            val chart = Astro.engine(config).computeChart(birth)
            UserProfile.restore(birth, chart, config, p[K_CITY])
        }
    }
}
