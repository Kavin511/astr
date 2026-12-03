package com.astroveda.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class TimelineArea(val houses: Set<Int>) {
    CAREER(setOf(10, 6, 11)),
    LOVE(setOf(7, 5)),
    MONEY(setOf(2, 11)),
    HEALTH(setOf(1, 6, 8)),
}

enum class Dignity { EXALTED, OWN, DEBILITATED, NEUTRAL }

/** The sky and periods at the middle of one month. Tones run -2 (go easy) .. +2 (strong). */
data class MonthView(
    val month: YearMonth,
    val lords: List<String>,
    val jupiterHouse: Int,
    val saturnHouse: Int,
    val rahuHouse: Int,
    val saturnPhase: SaturnPhase,
    val tones: Map<TimelineArea, Int>,
)

data class YearView(val year: Int, val months: List<MonthView>) {
    /** Mean tone of the year per area, rounded toward zero. */
    val tones: Map<TimelineArea, Int>
        get() = TimelineArea.entries.associateWith { a -> months.sumOf { it.tones.getValue(a) } / months.size }

    /** Distinct (maha, antar) pairs in force during the year, in order. */
    val antars: List<Pair<String, String>>
        get() = months.map { it.lords[0] to it.lords[1] }.distinct()
}

sealed interface TimelineEvent {
    val at: java.time.Instant
    data class Ingress(val body: Body, override val at: java.time.Instant, val sign: Int, val retrograde: Boolean) : TimelineEvent
    data class Eclipse(override val at: java.time.Instant, val kind: EclipseKind, val visible: Boolean) : TimelineEvent
    data class Retrograde(val body: Body, override val at: java.time.Instant, val until: java.time.Instant) : TimelineEvent
    data class PeriodStart(val level: Int, val lords: List<String>, override val at: java.time.Instant) : TimelineEvent
}

/**
 * What one antardasha brings: where its lord sits counted from the maha lord ([fromMaha]), their natural
 * friendship, its house and lordships from the lagna, dignity and combustion. [verdict] runs -2..+2.
 */
data class AntarFacts(
    val maha: String,
    val antar: String,
    val window: TimeWindow,
    val fromMaha: Int,
    val relation: Relation,
    val house: Int,
    val owns: List<Int>,
    val dignity: Dignity,
    val combust: Boolean,
    val retrograde: Boolean,
    val verdict: Int,
    val areas: List<TimelineArea>,
)

/**
 * Year-by-year and month-by-month reading of a life: Vimshottari periods to pratyantar, slow-planet transits
 * counted from the natal Moon, Sade Sati, and per-area tones from both. Months are read on the 15th at noon.
 */
object LifeTimeline {

    private val KENDRA_TRIKONA = setOf(1, 4, 5, 7, 9, 10)
    private val DUSTHANA = setOf(6, 8, 12)

    /** Houses from the lagna that [lord] rules; the nodes rule none. */
    fun owns(chart: Chart, lord: String): List<Int> =
        (1..12).filter { ChartInsights.houseLord(chart, it) == lord }

    /** Houses a period lord speaks for: the ones it rules and the one it sits in; a node speaks through its dispositor. */
    private fun signifies(chart: Chart, lord: String): Set<Int> {
        val p = chart.planet(lord)
        val ruled = if (lord == "Rahu" || lord == "Ketu") owns(chart, ChartInsights.signLord(p.signIndex)) else owns(chart, lord)
        return (ruled + p.house).toSet()
    }

    fun dignity(planet: Placement): Dignity {
        val ex = Yogas.EXALT[planet.name] ?: return Dignity.NEUTRAL
        return when (planet.signIndex) {
            ex -> Dignity.EXALTED
            (ex + 6) % 12 -> Dignity.DEBILITATED
            in Yogas.OWN[planet.name].orEmpty() -> Dignity.OWN
            else -> Dignity.NEUTRAL
        }
    }

    fun tone(area: TimelineArea, chart: Chart, lords: List<String>, jupiter: Int, saturn: Int): Int {
        val moon = chart.planet("Moon").signIndex
        val jh = Gochara.house(moon, jupiter)
        val sh = Gochara.house(moon, saturn)
        val sig = lords.take(2).filter { it.isNotEmpty() }.flatMap { signifies(chart, it) }.toSet()
        var t = if (area == TimelineArea.HEALTH) {
            (if (1 in sig) 1 else 0) - (if (sig.any { it in DUSTHANA }) 1 else 0)
        } else {
            if (sig.any { it in area.houses }) 1 else 0
        }
        val mainSign = ChartInsights.houseSign(chart, area.houses.first())
        val jupiterOnArea = Gochara.house(jupiter, mainSign) in setOf(1, 5, 7, 9)
        when (area) {
            TimelineArea.HEALTH -> {
                if (jh in setOf(1, 5, 9)) t += 1
                if (sh in setOf(1, 8) || Gochara.saturnPhase(saturn, moon) == SaturnPhase.SADE_SATI_PEAK) t -= 1
            }
            else -> {
                if (jh in Gochara.GOOD_JUPITER || jupiterOnArea) t += 1 else if (jh in setOf(8, 12)) t -= 1
                if (sh in Gochara.GOOD_SATURN) t += 1
                if (sh in setOf(4, 8, 12)) t -= 1
                if (area == TimelineArea.LOVE && saturn == mainSign) t -= 1
            }
        }
        return t.coerceIn(-2, 2)
    }

    fun year(eph: Ephemeris, chart: Chart, dasha: Dasha, year: Int, zone: ZoneId): YearView {
        val moon = chart.planet("Moon").signIndex
        val months = (1..12).map { m ->
            val ym = YearMonth.of(year, m)
            val at = ym.atDay(15).atTime(12, 0).atZone(zone).toInstant()
            val jd = eph.julianDayUt(at)
            fun sign(b: Body) = Derivation.signIndex(Derivation.norm360(eph.bodySidereal(jd, b).longitude))
            val j = sign(Body.JUPITER)
            val s = sign(Body.SATURN)
            val r = sign(Body.RAHU_MEAN)
            val lords = DashaTimeline.within(dasha, TimeWindow(at, at.plusSeconds(1)), 3)
                .filter { it.level == 3 }.firstOrNull()?.lords
                ?: listOf("", "", "")
            MonthView(
                month = ym,
                lords = lords,
                jupiterHouse = Gochara.house(moon, j),
                saturnHouse = Gochara.house(moon, s),
                rahuHouse = Gochara.house(moon, r),
                saturnPhase = Gochara.saturnPhase(s, moon),
                tones = TimelineArea.entries.associateWith { tone(it, chart, lords, j, s) },
            )
        }
        return YearView(year, months)
    }

    /** Dated events of one calendar year, in order. */
    fun events(eph: Ephemeris, dasha: Dasha, year: Int, place: Place): List<TimelineEvent> {
        val zone = ZoneId.of(place.tz)
        val range = TimeWindow(LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant(), LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant())
        val out = mutableListOf<TimelineEvent>()
        for (b in listOf(Body.JUPITER, Body.SATURN, Body.RAHU_MEAN)) {
            TransitSearch.ingresses(eph, b, range).forEach { out += TimelineEvent.Ingress(b, it.at, it.toSign, it.retrograde) }
        }
        TransitSearch.retrogradeWindows(eph, Body.MERCURY, range).filter { it.start in range }
            .forEach { out += TimelineEvent.Retrograde(Body.MERCURY, it.start, it.end) }
        TransitSearch.eclipses(eph, range, place).forEach {
            out += TimelineEvent.Eclipse(PanchangEngine.instant(it.maximumJdUt), it.kind, it.visible)
        }
        DashaTimeline.within(dasha, range, 2).filter { it.level == 2 && it.window.start in range }
            .forEach { out += TimelineEvent.PeriodStart(2, it.lords, it.window.start) }
        return out.sortedBy { it.at }
    }

    fun antar(eph: Ephemeris, chart: Chart, maha: String, antar: String, window: TimeWindow): AntarFacts {
        val m = chart.planet(maha)
        val a = chart.planet(antar)
        val fromMaha = Gochara.house(m.signIndex, a.signIndex)
        fun ruler(lord: String) = if (lord == "Rahu" || lord == "Ketu") ChartInsights.signLord(chart.planet(lord).signIndex) else lord
        val relation = if (ruler(antar) == ruler(maha)) Relation.FRIEND else PlanetRelations.relation(ruler(antar), ruler(maha))
        val dignity = dignity(a)
        val body = Body.entries.firstOrNull { it.displayName == antar }
        val combust = body != null && body in TransitSearch.COMBUST_ORB && TransitSearch.isCombust(eph, body, chart.julianDayUt)
        var v = 0
        if (fromMaha in DUSTHANA) v -= 2 else if (fromMaha in KENDRA_TRIKONA || fromMaha == 11) v += 1
        v += when (relation) { Relation.FRIEND -> 1; Relation.ENEMY -> -1; Relation.NEUTRAL -> 0 }
        v += when (dignity) { Dignity.EXALTED, Dignity.OWN -> 1; Dignity.DEBILITATED -> -1; Dignity.NEUTRAL -> 0 }
        if (combust) v -= 1
        if (a.house in DUSTHANA) v -= 1 else if (a.house in KENDRA_TRIKONA) v += 1
        val sig = signifies(chart, antar)
        val areas = TimelineArea.entries.filter { area ->
            if (area == TimelineArea.HEALTH) sig.any { it in DUSTHANA } || 1 in sig else sig.any { it in area.houses }
        }
        return AntarFacts(
            maha = maha, antar = antar, window = window, fromMaha = fromMaha, relation = relation,
            house = a.house, owns = if (antar == "Rahu" || antar == "Ketu") emptyList() else owns(chart, antar),
            dignity = dignity, combust = combust, retrograde = a.retrograde,
            verdict = v.coerceIn(-2, 2), areas = areas,
        )
    }
}
