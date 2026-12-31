package com.astroveda.app.data

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Birth places outside India: found by name, with the IANA zone that gives the right historical offset. */
class WorldCitiesTest {

    private fun find(query: String): City =
        WorldCities.search(query.lowercase().split(" ")).first { it.name.equals(query, ignoreCase = true) }

    private fun offsetSeconds(city: City, local: LocalDateTime): Int =
        ZoneId.of(city.tz).rules.getOffset(local).totalSeconds

    @Test
    fun theDiasporaCitiesAreFound() {
        for (name in listOf("Dubai", "Singapore", "London", "Houston", "Kuala Lumpur")) {
            assertEquals(name, find(name).name)
        }
    }

    @Test
    fun aCountryNameFindsItsCities() {
        assertTrue(WorldCities.search(listOf("qatar")).any { it.name == "Doha" })
    }

    @Test
    fun dubaiIsUtcPlusFourAllYear() {
        val dubai = find("Dubai")
        assertEquals(4 * 3600, offsetSeconds(dubai, LocalDateTime.of(2020, 1, 15, 10, 0)))
        assertEquals(4 * 3600, offsetSeconds(dubai, LocalDateTime.of(2020, 7, 15, 10, 0)))
    }

    @Test
    fun londonUsesBstInSummerAndGmtInWinter() {
        val london = find("London")
        assertEquals(3600, offsetSeconds(london, LocalDateTime.of(2019, 7, 10, 9, 30)))
        assertEquals(0, offsetSeconds(london, LocalDateTime.of(2019, 1, 10, 9, 30)))
    }

    @Test
    fun singaporeAndKualaLumpurAreUtcPlusEightToday() {
        assertEquals(8 * 3600, offsetSeconds(find("Singapore"), LocalDateTime.of(2015, 6, 1, 12, 0)))
        assertEquals(8 * 3600, offsetSeconds(find("Kuala Lumpur"), LocalDateTime.of(2015, 6, 1, 12, 0)))
    }

    @Test
    fun houstonFollowsUsCentralTime() {
        val houston = find("Houston")
        assertEquals(-5 * 3600, offsetSeconds(houston, LocalDateTime.of(2018, 7, 4, 8, 0)))
        assertEquals(-6 * 3600, offsetSeconds(houston, LocalDateTime.of(2018, 12, 4, 8, 0)))
    }

    @Test
    fun everyCityHasAValidZone() {
        val all = listOf("a", "e", "o", "i", "u").flatMap { WorldCities.search(listOf(it)) }.distinct()
        assertTrue(all.isNotEmpty())
        all.forEach { ZoneId.of(it.tz) }
    }
}
