package com.astroveda.app.ui.planner

import com.astroveda.core.Body
import com.astroveda.core.Chart
import com.astroveda.core.DayFacts
import com.astroveda.core.HourSlot
import com.astroveda.core.MuhurtaHours
import com.astroveda.core.Purpose
import com.astroveda.core.ChartConfig
import com.astroveda.core.Ephemeris
import com.astroveda.core.GoalKind
import com.astroveda.core.GoalPlan
import com.astroveda.core.LifePlanner
import com.astroveda.core.Place
import com.astroveda.core.StepBack
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.TimeWindow
import com.astroveda.core.TransitSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** Computes goal plans off the main thread and keeps them per chart, ayanamsa, place, goal and start date. */
internal object PlannerRepository {
    const val DAYS = 5 * 365

    private data class Key(val chart: Chart, val config: ChartConfig, val place: Place, val kind: GoalKind, val from: LocalDate)

    private val plans = HashMap<Key, GoalPlan>()
    private val ephemerides = HashMap<ChartConfig, Ephemeris>()
    private val stepBacks = HashMap<Triple<ChartConfig, String, LocalDate>, List<StepBack>>()

    suspend fun stepBacks(config: ChartConfig, place: Place, from: LocalDate): List<StepBack> =
        synchronized(this) { stepBacks[Triple(config, place.tz, from)] } ?: withContext(Dispatchers.Default) {
            val zone = ZoneId.of(place.tz)
            val range = TimeWindow(from.atStartOfDay(zone).toInstant(), from.plusDays(DAYS.toLong()).atStartOfDay(zone).toInstant())
            listOf(Body.SATURN, Body.JUPITER).flatMap { TransitSearch.stepBacks(ephemeris(config), it, range) }
                .sortedBy { it.window.start }
                .also { synchronized(this@PlannerRepository) { stepBacks[Triple(config, place.tz, from)] = it } }
        }

    @Synchronized
    fun cached(chart: Chart, config: ChartConfig, place: Place, kind: GoalKind, from: LocalDate): GoalPlan? =
        plans[Key(chart, config, place, kind, from)]

    suspend fun load(chart: Chart, config: ChartConfig, place: Place, kind: GoalKind, from: LocalDate): GoalPlan =
        cached(chart, config, place, kind, from) ?: withContext(Dispatchers.Default) {
            LifePlanner.plan(ephemeris(config), chart, place, kind, from, DAYS)
                .also { synchronized(this@PlannerRepository) { plans[Key(chart, config, place, kind, from)] = it } }
        }

    suspend fun hours(chart: Chart, config: ChartConfig, place: Place, purpose: Purpose, day: DayFacts): List<HourSlot> =
        withContext(Dispatchers.Default) {
            MuhurtaHours.hours(ephemeris(config), day, place, purpose, chart.planet("Moon").signIndex, chart.ascendant.signIndex)
        }

    @Synchronized
    private fun ephemeris(config: ChartConfig): Ephemeris = ephemerides.getOrPut(config) { SwissEphemeris(config) }
}
