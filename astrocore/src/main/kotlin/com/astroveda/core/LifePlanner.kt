package com.astroveda.core

import java.time.LocalDate
import java.time.ZoneId

/**
 * Goal timing for the Life Planner: for a goal, the stretches of the next
 * years that favour it (from the slow planets) and the best days inside them
 * (from [Muhurta]), plus stretches to go easy.
 *
 * A window is STRONG when Jupiter and Saturn both reach the goal's house or
 * its lord ([DoubleTransit]) and the transit backdrop from the Moon is
 * supportive; GOOD when either holds strongly; CAUTION when the backdrop is
 * clearly weak. Marriage also needs Guru balam; a home needs Saturn clear of
 * the 4th and 8th from the Moon.
 */
enum class GoalKind(val purpose: Purpose?, val house: Int?) {
    JOB_SWITCH(Purpose.CAREER, 10),
    MARRIAGE(Purpose.MARRIAGE, 7),
    PROPERTY(Purpose.PROPERTY, 4),
    VEHICLE(Purpose.VEHICLE, 4),
    INVESTMENT(Purpose.FINANCE, 11),
    BUSINESS(Purpose.FINANCE, 10),
    CUSTOM(null, null),
}

enum class Tier { STRONG, GOOD, CAUTION }

data class GoalWindow(val window: TimeWindow, val tier: Tier, val bestDays: List<MuhurtaDay>)

data class GoalPlan(val kind: GoalKind, val windows: List<GoalWindow>)

object LifePlanner {

    const val MIN_DAY_SCORE = 6

    fun tier(kind: GoalKind, span: SkySpan, natal: Chart): Tier? {
        val house = kind.house ?: return null
        val moon = natal.planet("Moon").signIndex
        val dt = DoubleTransit.active(span, natal, house)
        val backdrop = Gochara.backdrop(span.jupiterSign, span.saturnSign, span.rahuSign, moon)
        val saturn = Gochara.saturnPhase(span.saturnSign, moon)
        val blocked = when (kind) {
            GoalKind.MARRIAGE -> !Gochara.guruBalam(span, moon)
            GoalKind.PROPERTY -> saturn == SaturnPhase.ARDHASHTAMA || saturn == SaturnPhase.ASHTAMA
            else -> false
        }
        return when {
            backdrop <= -2 && !dt -> Tier.CAUTION
            blocked -> if (backdrop < 0) Tier.CAUTION else null
            dt && backdrop >= 2 -> Tier.STRONG
            (dt && backdrop >= 0) || backdrop >= 3 -> Tier.GOOD
            else -> null
        }
    }

    /** Whether a scored day suits [kind] beyond its purpose score. */
    fun dayFits(kind: GoalKind, day: MuhurtaDay): Boolean {
        val f = day.facts
        return when (kind) {
            GoalKind.MARRIAGE -> !f.jupiterCombust && !f.venusCombust && f.sunSign !in setOf(Muhurta.AADI, Muhurta.PURATTASI, Muhurta.MARGAZHI)
            GoalKind.PROPERTY -> !f.marsRetro && f.sunSign !in setOf(Muhurta.AADI, Muhurta.PURATTASI, Muhurta.MARGAZHI)
            GoalKind.VEHICLE -> !f.venusCombust && !f.marsRetro && !f.mercuryRetro
            GoalKind.JOB_SWITCH, GoalKind.INVESTMENT, GoalKind.BUSINESS -> !f.mercuryRetro
            GoalKind.CUSTOM -> true
        }
    }

    /**
     * The plan for [kind] over [days] days from [from]. [scores] may be passed in
     * when several goals share one calendar (see [Muhurta.calendar]).
     */
    fun plan(
        eph: Ephemeris,
        natal: Chart,
        place: Place,
        kind: GoalKind,
        from: LocalDate,
        days: Int,
        bestDaysPerWindow: Int = 4,
        spans: List<SkySpan>? = null,
        scores: List<MuhurtaDay>? = null,
    ): GoalPlan {
        val purpose = kind.purpose ?: return GoalPlan(kind, emptyList())
        val zone = ZoneId.of(place.tz)
        val range = TimeWindow(from.atStartOfDay(zone).toInstant(), from.plusDays(days.toLong()).atStartOfDay(zone).toInstant())
        val sky = spans ?: SlowSky.spans(eph, range)
        val merged = ArrayList<Pair<TimeWindow, Tier>>()
        for (sp in sky) {
            val t = tier(kind, sp, natal) ?: continue
            val last = merged.lastOrNull()
            if (last != null && last.second == t && last.first.end == sp.window.start) {
                merged[merged.size - 1] = TimeWindow(last.first.start, sp.window.end) to t
            } else {
                merged += sp.window to t
            }
        }
        val calendar = scores ?: run {
            val moon = natal.planet("Moon")
            val open = merged.filter { it.second != Tier.CAUTION }.map { it.first }
            (0 until days).map { from.plusDays(it.toLong()) }
                .filter { d -> open.any { d.atTime(12, 0).atZone(zone).toInstant() in it } }
                .map { Muhurta.score(Muhurta.facts(eph, it, place), moon.signIndex, moon.nakshatraIndex) }
        }
        return GoalPlan(kind, merged.map { (w, t) ->
            val best = if (t == Tier.CAUTION) emptyList() else calendar
                .filter { d -> d.facts.sunrise in w && dayFits(kind, d) && (d.scores[purpose] ?: Int.MIN_VALUE) >= MIN_DAY_SCORE }
                .sortedByDescending { it.scores.getValue(purpose) }
                .take(bestDaysPerWindow)
                .sortedBy { it.facts.date }
            GoalWindow(w, t, best)
        })
    }
}
