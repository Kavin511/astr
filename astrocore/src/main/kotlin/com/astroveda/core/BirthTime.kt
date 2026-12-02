package com.astroveda.core

enum class EdgeKind { LAGNA, MOON_NAKSHATRA }

/** Moving the birth time [minutes] [earlier] (or later) puts the [kind] in the next sign or star. */
data class BirthTimeEdge(val kind: EdgeKind, val minutes: Int, val earlier: Boolean)

/**
 * Where a small birth-time error would change the chart: the lagna within [LAGNA_MINUTES] of a sign change,
 * or the Moon within [MOON_MINUTES] of a nakshatra change (which changes the birth star and the whole dasha
 * sequence). Minutes are rounded up, so "about 4 minutes" never understates how close it is.
 */
object BirthTime {

    const val LAGNA_MINUTES = 10
    const val MOON_MINUTES = 30
    private const val MINUTE = 1.0 / 1440

    fun edges(eph: Ephemeris, chart: Chart): List<BirthTimeEdge> {
        val jd = chart.julianDayUt
        val lat = chart.input.lat
        val lon = chart.input.lon
        val sign = chart.ascendant.signIndex
        val out = mutableListOf<BirthTimeEdge>()

        fun lagnaShift(dir: Int): Int? = (1..LAGNA_MINUTES).firstOrNull {
            Derivation.signIndex(eph.ascendantSidereal(jd + dir * it * MINUTE, lat, lon)) != sign
        }
        listOfNotNull(lagnaShift(-1)?.let { it to true }, lagnaShift(1)?.let { it to false })
            .minByOrNull { it.first }
            ?.let { (m, earlier) -> out += BirthTimeEdge(EdgeKind.LAGNA, m, earlier) }

        val moon = eph.bodySidereal(jd, Body.MOON)
        val arc = 360.0 / 27
        val into = Derivation.norm360(moon.longitude) % arc
        val before = into / moon.speed * 1440
        val after = (arc - into) / moon.speed * 1440
        val (mins, earlier) = if (before < after) before to true else after to false
        if (mins <= MOON_MINUTES) out += BirthTimeEdge(EdgeKind.MOON_NAKSHATRA, maxOf(1, kotlin.math.ceil(mins).toInt()), earlier)
        return out
    }
}
