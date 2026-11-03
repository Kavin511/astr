package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LuckyRulesTest {

    private val langs = listOf("en", "hi", "bn", "te", "mr", "ta", "gu", "kn", "ml", "pa", "or")

    @Test
    fun chaldeanNumbers() {
        val expected = mapOf(
            "Sun" to 1, "Moon" to 2, "Jupiter" to 3, "Rahu" to 4, "Mercury" to 5,
            "Venus" to 6, "Ketu" to 7, "Saturn" to 8, "Mars" to 9,
        )
        expected.forEach { (planet, n) -> assertEquals(planet, n, LuckyRules.number(planet)) }
        assertEquals((1..9).toSet(), LuckyRules.PLANETS.map(LuckyRules::number).toSet())
    }

    @Test
    fun weekdayRulershipStartsWithSundayAsZero() {
        assertEquals(
            listOf(0, 1, 2, 3, 4, 5, 6),
            listOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn").map(LuckyRules::weekday),
        )
        assertEquals(6, LuckyRules.weekday("Rahu"))
        assertEquals(2, LuckyRules.weekday("Ketu"))
        (0..6).forEach { assertEquals(it, LuckyRules.weekday(LuckyRules.varaLord(it))) }
    }

    @Test
    fun planetColours() {
        val expected = mapOf(
            "Sun" to "orange", "Moon" to "white", "Mars" to "red", "Mercury" to "green",
            "Jupiter" to "yellow", "Venus" to "pink", "Saturn" to "dark_blue",
            "Rahu" to "grey", "Ketu" to "brown",
        )
        expected.forEach { (planet, key) -> assertEquals(planet, key, LuckyRules.colourKey(planet)) }
        assertEquals(LuckyRules.COLOUR_KEYS.toSet(), LuckyRules.PLANETS.map(LuckyRules::colourKey).toSet())
    }

    @Test
    fun sundayHorasFollowChaldeanOrder() {
        assertEquals(
            listOf("Sun", "Venus", "Mercury", "Moon", "Saturn", "Jupiter", "Mars", "Sun"),
            (0..7).map { LuckyRules.horaLord(0, it) },
        )
    }

    @Test
    fun twentyFifthHoraIsTheNextVaraLord() {
        for (day in 0..6) {
            assertEquals(LuckyRules.varaLord(day), LuckyRules.horaLord(day, 0))
            assertEquals(LuckyRules.varaLord(day + 1), LuckyRules.horaLord(day, 24))
        }
    }

    @Test
    fun negativeHoraIndexIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { LuckyRules.horaLord(0, -1) }
    }

    @Test
    fun everyColourIsNamedDistinctlyInEveryLanguage() {
        for (lang in langs) {
            val names = LuckyRules.COLOUR_KEYS.map { LuckyRules.colourName(it, lang) }
            assertTrue("$lang has a blank colour name", names.none { it.isBlank() })
            assertEquals("$lang repeats a colour name", names.size, names.toSet().size)
            if (lang != "en") {
                LuckyRules.COLOUR_KEYS.forEach { key ->
                    assertNotEquals("$lang/$key is English", LuckyRules.colourName(key, "en"), LuckyRules.colourName(key, lang))
                }
            }
        }
    }

    @Test
    fun colourNameSpotChecksAndFallback() {
        assertEquals("Dark blue", LuckyRules.colourName("dark_blue", "en"))
        assertEquals("लाल", LuckyRules.colourName("red", "hi"))
        assertEquals("மஞ்சள்", LuckyRules.colourName("yellow", "ta"))
        assertEquals("Grey", LuckyRules.colourName("grey", "fr"))
        assertEquals("ಹಸಿರು", LuckyRules.colourName("green", "KN"))
        assertThrows(IllegalArgumentException::class.java) { LuckyRules.colourName("violet", "en") }
    }

    @Test
    fun swatchesAreOpaqueAndDistinct() {
        val argb = LuckyRules.COLOUR_KEYS.map(LuckyRules::colourArgb)
        assertTrue(argb.all { (it ushr 24) == 0xFFL })
        assertEquals(argb.size, argb.toSet().size)
    }
}
