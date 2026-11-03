package com.astroveda.core

import java.time.Instant

/** The four elements (tattva) in zodiac order from Aries: Aries fire, Taurus earth, Gemini air, Cancer water. */
enum class Element { FIRE, EARTH, AIR, WATER }

/** Sign modality in zodiac order from Aries: movable (chara), fixed (sthira), dual (dvisvabhava). */
enum class Modality { MOVABLE, FIXED, DUAL }

/**
 * The "this is you" facts of a natal chart for the cosmic-profile reveal.
 * Rashi, nakshatra, element, modality, gana and yoni are read from the Moon;
 * the ruling planet is the lagna lord; the lucky colour, number and day
 * belong to the Moon-sign lord. Language-free: the app names everything.
 */
data class CosmicProfile(
    val moonSignIndex: Int,
    val nakshatraIndex: Int,
    val nakshatra: String,
    val pada: Int,
    val nakshatraLord: String,
    val lagnaSignIndex: Int,
    val rulingPlanet: String,
    val element: Element,
    val modality: Modality,
    val gana: Gana,
    val yoni: Yoni,
    val lucky: Lucky,
    /** The Vimshottari maha dasha running at the given instant; null before birth. */
    val mahadasha: DashaPeriod?,
) {
    companion object {

        fun of(chart: Chart, now: Instant): CosmicProfile {
            val moon = chart.planet("Moon")
            val lagna = chart.ascendant.signIndex
            val rashiLord = ChartInsights.signLord(moon.signIndex)
            return CosmicProfile(
                moonSignIndex = moon.signIndex,
                nakshatraIndex = moon.nakshatraIndex,
                nakshatra = moon.nakshatra,
                pada = moon.pada,
                nakshatraLord = moon.nakshatraLord,
                lagnaSignIndex = lagna,
                rulingPlanet = ChartInsights.signLord(lagna),
                element = element(moon.signIndex),
                modality = modality(moon.signIndex),
                gana = NatalAttributes.gana(moon.nakshatraIndex),
                yoni = NatalAttributes.yoni(moon.nakshatraIndex),
                lucky = Lucky(
                    colourKey = LuckyRules.colourKey(rashiLord),
                    number = LuckyRules.number(rashiLord),
                    weekday = LuckyRules.weekday(rashiLord),
                ),
                mahadasha = VimshottariDasha.compute(chart, now).current?.maha,
            )
        }

        fun element(signIndex: Int): Element = Element.entries[signIndex % 4]

        fun modality(signIndex: Int): Modality = Modality.entries[signIndex % 3]
    }
}
