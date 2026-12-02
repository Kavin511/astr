package com.astroveda.core

/**
 * Casts a Vedic natal chart (rashi / D1) using an [Ephemeris] for the astronomy
 * and [Derivation] for the Vedic fields. Ported from engine/kundli/engine.py
 * `compute_chart`.
 *
 * Trust-critical config (Lahiri ayanamsa, sidereal, mean node) lives in the
 * Ephemeris implementation — this orchestration only applies conventions that
 * are structural: Ketu = Rahu + 180, whole-sign houses from the lagna.
 */
class KundliEngine(private val ephemeris: Ephemeris) {

    fun birthTimeEdges(chart: Chart): List<BirthTimeEdge> = BirthTime.edges(ephemeris, chart)

    fun computeChart(birth: BirthInput): Chart {
        val jd = ephemeris.julianDayUt(birth)

        val ascLon = Derivation.norm360(ephemeris.ascendantSidereal(jd, birth.lat, birth.lon))
        val ascSign = Derivation.signIndex(ascLon)
        val ascendant = Derivation.placement("Ascendant", ascLon, false, ascSign)

        val planets = mutableListOf<Placement>()
        for (body in Body.entries) {
            val pos = ephemeris.bodySidereal(jd, body)
            if (body == Body.RAHU_MEAN) {
                // Mean node: Rahu is the node; Ketu is opposite. Both retrograde.
                planets += Derivation.placement("Rahu", pos.longitude, true, ascSign)
                planets += Derivation.placement("Ketu", pos.longitude + 180.0, true, ascSign)
            } else {
                planets += Derivation.placement(
                    body.displayName, pos.longitude, pos.speed < 0, ascSign,
                )
            }
        }

        return Chart(
            input = birth,
            julianDayUt = jd,
            ayanamsa = ephemeris.ayanamsa(jd),
            ascendant = ascendant,
            planets = planets,
        )
    }
}
