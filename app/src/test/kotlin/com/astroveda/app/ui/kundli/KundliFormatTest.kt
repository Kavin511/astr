package com.astroveda.app.ui.kundli

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/** Kundli tables format engine values and fill templates deterministically. */
class KundliFormatTest {

    private val en = Locale.ENGLISH

    @Test
    fun degreesAndMinutesTruncateRatherThanRoundUpIntoTheNextSign() {
        assertEquals("0°00′", KundliFormat.degreesMinutes(0.0, en))
        assertEquals("12°30′", KundliFormat.degreesMinutes(12.5, en))
        assertEquals("5°07′", KundliFormat.degreesMinutes(5.1234, en))
        assertEquals("29°59′", KundliFormat.degreesMinutes(29.99999, en))
    }

    @Test
    fun dashaDatesShowTheCalendarDateWhereThePersonWasBorn() {
        assertEquals("12 Mar 2031", KundliFormat.date("2031-03-12T06:30Z", ZoneOffset.UTC, en))
        assertEquals("4 Nov 2000", KundliFormat.date("2000-11-04T19:42Z", ZoneOffset.UTC, en))
        assertEquals("5 Nov 2000", KundliFormat.date("2000-11-04T19:42Z", ZoneId.of("Asia/Kolkata"), en))
    }

    @Test
    fun decimalsAndIntegersFollowTheGivenPrecision() {
        assertEquals("23.8543", KundliFormat.decimal(23.85432, 4, en))
        assertEquals("0.4", KundliFormat.decimal(0.36, 1, en))
        assertEquals("12", KundliFormat.integer(12, en))
    }

    @Test
    fun localeIsTheAppLanguageInIndia() {
        val ta = KundliFormat.locale("ta")
        assertEquals("ta", ta.language)
        assertEquals("IN", ta.country)
    }

    @Test
    fun fillReplacesEverySlotAndLeavesOtherTextAlone() {
        assertEquals("Sun Mahadasha", "{planet} Mahadasha".fill("planet" to "Sun"))
        assertEquals("Page 2 of 7", "Page {n} of {total}".fill("n" to 2, "total" to 7))
        assertEquals("{unknown} stays", "{unknown} stays".fill("planet" to "Sun"))
    }

    @Test
    fun namesComeFromTheLanguagePhrasePack() {
        val hi = KundliNames("hi")
        assertEquals("सूर्य", hi.planet("Sun"))
        assertEquals("तुला", hi.sign(6))
        assertEquals("अश्विनी", hi.nakshatra("Ashwini"))

        val en = KundliNames("en")
        assertEquals("Sun", en.planet("Sun"))
        assertEquals("Libra", en.sign(6))
        assertEquals("Purva Ashadha", en.nakshatra("Purva Ashadha"))
    }
}
