package com.astroveda.app.ui.planner

import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.Ephemeris
import com.astroveda.core.GoalKind
import com.astroveda.core.GoalPlan
import com.astroveda.core.LifePlanner
import com.astroveda.core.Place
import com.astroveda.core.SwissEphemeris
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Computes goal plans off the main thread and keeps them per chart, ayanamsa, place, goal and start date. */
internal object PlannerRepository {
    const val DAYS = 5 * 365

    private data class Key(val chart: Chart, val config: ChartConfig, val place: Place, val kind: GoalKind, val from: LocalDate)

    private val plans = HashMap<Key, GoalPlan>()
    private val ephemerides = HashMap<ChartConfig, Ephemeris>()

    @Synchronized
    fun cached(chart: Chart, config: ChartConfig, place: Place, kind: GoalKind, from: LocalDate): GoalPlan? =
        plans[Key(chart, config, place, kind, from)]

    suspend fun load(chart: Chart, config: ChartConfig, place: Place, kind: GoalKind, from: LocalDate): GoalPlan =
        cached(chart, config, place, kind, from) ?: withContext(Dispatchers.Default) {
            LifePlanner.plan(ephemeris(config), chart, place, kind, from, DAYS)
                .also { synchronized(this@PlannerRepository) { plans[Key(chart, config, place, kind, from)] = it } }
        }

    @Synchronized
    private fun ephemeris(config: ChartConfig): Ephemeris = ephemerides.getOrPut(config) { SwissEphemeris(config) }
}
