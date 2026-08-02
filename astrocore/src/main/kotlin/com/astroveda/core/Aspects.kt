package com.astroveda.core

/**
 * Classical graha drishti (planetary full aspects), computed on whole-sign
 * houses. Every planet aspects the 7th house from itself; Mars additionally
 * aspects the 4th and 8th, Jupiter the 5th and 9th, Saturn the 3rd and 10th.
 *
 * Pure and deterministic. The lunar nodes are omitted (their aspects vary by
 * tradition), keeping this to the classical seven grahas.
 */
object Aspects {

    /** Extra aspect distances (in houses) beyond the universal 7th. */
    private val SPECIAL = mapOf(
        "Mars" to listOf(4, 8),
        "Jupiter" to listOf(5, 9),
        "Saturn" to listOf(3, 10),
    )

    private val BENEFICS = setOf("Jupiter", "Venus", "Mercury", "Moon")

    /** A planet aspecting a house, with its natural benefic/malefic nature. */
    data class Aspect(val planet: String, val benefic: Boolean)

    private val SEVEN = setOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn")

    /** Houses (1..12) that [planet] in [fromHouse] aspects. */
    private fun aspectedHouses(planet: String, fromHouse: Int): Set<Int> {
        val distances = listOf(7) + (SPECIAL[planet] ?: emptyList())
        return distances.map { ((fromHouse - 1 + it - 1) % 12) + 1 }.toSet()
    }

    /** Planets casting a full aspect onto [house] (1..12) in [chart]. */
    fun toHouse(chart: Chart, house: Int): List<Aspect> =
        chart.planets
            .filter { it.name in SEVEN }
            .filter { house in aspectedHouses(it.name, it.house) }
            .map { Aspect(it.name, it.name in BENEFICS) }
}
