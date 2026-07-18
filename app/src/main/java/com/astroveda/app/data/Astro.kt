package com.astroveda.app.data

import com.astroveda.core.ChartConfig
import com.astroveda.core.KundliEngine
import com.astroveda.core.SwissEphemeris

/**
 * Shared on-device engine instances, one per [ChartConfig] (ayanamsa/house
 * system). Swiss Ephemeris backends are stateless across calls, so instances
 * are cached and reused app-wide.
 */
object Astro {
    private val engines = HashMap<ChartConfig, KundliEngine>()

    /** Engine for a given calculation config (default = Lahiri / whole-sign). */
    @Synchronized
    fun engine(config: ChartConfig = ChartConfig()): KundliEngine =
        engines.getOrPut(config) { KundliEngine(SwissEphemeris(config)) }

    /** Default engine, kept for callers that don't select a system. */
    val engine: KundliEngine get() = engine(ChartConfig())
}
