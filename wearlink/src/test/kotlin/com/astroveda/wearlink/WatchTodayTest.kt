package com.astroveda.wearlink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class WatchTodayTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, h: Int, m: Int = 0): Instant =
        ZonedDateTime.of(2026, 12, 1, h, m, 0, 0, zone).plusDays(day - 1L).toInstant()
    private fun ms(day: Int, h: Int, m: Int = 0) = at(day, h, m).toEpochMilli()

    private fun day(d: Int) = WatchDay(
        date = "2026-12-%02d".format(d),
        title = "Day $d",
        scores = listOf(
            WatchScore(ms(d, 7), 60, "MIXED", "Mixed", "why A"),
            WatchScore(ms(d, 15), 80, "FAVOURABLE", "Favourable", "why B"),
        ),
        tithis = listOf(WatchTerm("Dashami $d", ms(d, 11), "upto 11:00", ms(d - 1, 9)), WatchTerm("Ekadashi $d", ms(d + 1, 9), "", ms(d, 11))),
        nakshatras = listOf(WatchTerm("Rohini $d", ms(d + 1, 8), "", ms(d, 8))),
        rahuKaal = "13:30 – 15:00",
        rahuStart = ms(d, 13, 30),
        rahuEnd = ms(d, 15),
    )

    private val today = WatchToday(
        zone = zone.id,
        city = "Chennai",
        labels = WatchLabels("Your day", "Panchang", "Tithi", "Nakshatra", "Rahu kaal"),
        days = listOf(day(30), day(31)),
    )

    @Test fun roundTrips() {
        assertEquals(today, WearLink.decode(WearLink.encode(today)))
    }

    @Test fun badBytesDecodeToNull() {
        assertNull(WearLink.decode("not json".encodeToByteArray()))
    }

    @Test fun picksTheCivilDateInTheCityZone() {
        assertEquals("2026-12-31", today.dayAt(at(31, 0, 5))?.date)
        assertEquals("2026-12-30", today.dayAt(at(30, 23, 59))?.date)
        assertNull(today.dayAt(at(29, 12)))
    }

    @Test fun noDayOnceTheDataRunsOut() {
        assertNull(today.dayAt(ZonedDateTime.of(2027, 1, 1, 0, 1, 0, 0, zone).toInstant()))
    }

    @Test fun scoreInForceAndFirstBeforeSunrise() {
        val d = today.days[1]
        assertEquals(60, d.scoreAt(at(31, 5)).score)
        assertEquals(60, d.scoreAt(at(31, 14, 59)).score)
        assertEquals(80, d.scoreAt(at(31, 15)).score)
    }

    @Test fun termsDropThoseAlreadyOver() {
        val d = today.days[1]
        assertEquals(listOf("Dashami 31 upto 11:00", "Ekadashi 31"), d.tithisFrom(at(31, 10)).map { it.line })
        assertEquals(listOf("Ekadashi 31"), d.tithisFrom(at(31, 11)).map { it.line })
        assertEquals(listOf("Ekadashi 31"), d.tithisFrom(ZonedDateTime.of(2027, 1, 1, 10, 0, 0, 0, zone).toInstant()).map { it.line })
    }

    @Test fun termInForceComesFromWhicheverDayListsIt() {
        assertEquals("Ekadashi 30", today.tithiAt(at(31, 5))?.name)
        assertEquals("Dashami 31", today.tithiAt(at(31, 10))?.name)
        assertEquals("Rohini 30", today.nakshatraAt(at(31, 7))?.name)
        assertEquals("Rohini 31", today.nakshatraAt(at(31, 9))?.name)
        assertNull(today.tithiAt(at(28, 12)))
    }

    @Test fun rahuKaalWindowIsHalfOpen() {
        val d = today.days[1]
        assertFalse(d.rahuKaalNow(at(31, 13, 29)))
        assertTrue(d.rahuKaalNow(at(31, 13, 30)))
        assertFalse(d.rahuKaalNow(at(31, 15)))
    }

    @Test fun nextChangeIsTheEarliestLaterMoment() {
        assertEquals(at(31, 7), today.nextChange(at(31, 6)))
        assertEquals(at(31, 11), today.nextChange(at(31, 7)))
        assertEquals(at(31, 13, 30), today.nextChange(at(31, 12)))
        assertEquals(at(31, 15), today.nextChange(at(31, 14)))
        assertEquals(ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, zone).toInstant(), today.nextChange(at(31, 16)))
    }

    @Test fun nextChangeIsMidnightWithoutData() {
        assertEquals(ZonedDateTime.of(2026, 12, 30, 0, 0, 0, 0, zone).toInstant(), today.nextChange(at(29, 12)))
    }
}
