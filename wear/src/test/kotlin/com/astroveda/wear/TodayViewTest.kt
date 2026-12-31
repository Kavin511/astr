package com.astroveda.wear

import com.astroveda.wearlink.WatchDay
import com.astroveda.wearlink.WatchLabels
import com.astroveda.wearlink.WatchScore
import com.astroveda.wearlink.WatchTerm
import com.astroveda.wearlink.WatchToday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TodayViewTest {
    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()

    private val today = WatchToday(
        zone = "Asia/Kolkata",
        city = "Chennai",
        labels = WatchLabels("Your day", "Panchang", "Tithi", "Nakshatra", "Rahu kaal"),
        days = listOf(
            WatchDay(
                date = "2026-12-31",
                title = "Thursday · 31 Dec",
                scores = listOf(
                    WatchScore(ms("2026-12-31T00:45:00Z"), 48, "MIXED", "Mixed", "A slower day."),
                    WatchScore(ms("2026-12-31T09:00:00Z"), 74, "FAVOURABLE", "Favourable", "The Moon helps."),
                ),
                tithis = listOf(
                    WatchTerm("Dwadashi", ms("2026-12-31T06:00:00Z"), "upto 11:30"),
                    WatchTerm("Trayodashi", ms("2027-01-01T03:00:00Z"), ""),
                ),
                nakshatras = listOf(WatchTerm("Rohini", ms("2027-01-01T02:00:00Z"), "")),
                rahuKaal = "13:30 – 15:00",
                rahuStart = ms("2026-12-31T08:00:00Z"),
                rahuEnd = ms("2026-12-31T09:30:00Z"),
            ),
        ),
    )

    @Test fun nothingWithoutData() {
        assertNull(todayView(null, Instant.parse("2026-12-31T06:00:00Z")))
        assertNull(todayView(today, Instant.parse("2027-01-01T06:00:00Z")))
    }

    @Test fun morning() {
        val v = todayView(today, Instant.parse("2026-12-31T04:00:00Z"))!!
        assertEquals(48, v.score)
        assertEquals("Mixed", v.bandName)
        assertEquals("Tithi: Dwadashi", v.tithi)
        assertEquals("Nakshatra: Rohini", v.nakshatra)
        assertEquals("Rahu kaal", v.rahuKaalLabel)
        assertEquals("13:30 – 15:00", v.rahuKaal)
        assertFalse(v.rahuKaalNow)
    }

    @Test fun duringRahuKaalAndAfterTheShift() {
        val during = todayView(today, Instant.parse("2026-12-31T08:30:00Z"))!!
        assertTrue(during.rahuKaalNow)
        assertEquals(48, during.score)
        assertEquals("Tithi: Trayodashi", during.tithi)
        val after = todayView(today, Instant.parse("2026-12-31T09:10:00Z"))!!
        assertEquals(74, after.score)
        assertEquals("FAVOURABLE", after.band)
    }
}
