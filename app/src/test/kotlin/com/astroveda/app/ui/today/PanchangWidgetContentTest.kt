package com.astroveda.app.ui.today

import com.astroveda.core.Panchang
import com.astroveda.core.Place
import com.astroveda.core.Span
import com.astroveda.core.TimeWindow
import com.astroveda.core.phrasesFor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class PanchangWidgetContentTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val date = LocalDate.of(2024, 11, 1)
    private val locale = Locale("en", "IN")

    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(ist).toInstant()

    private fun window(start: String, end: String) = TimeWindow(at(start), at(end))

    private val panchang = Panchang(
        date = date,
        place = Place(19.076, 72.8777, "Asia/Kolkata"),
        sunrise = at("2024-11-01T06:33:00"),
        sunset = at("2024-11-01T18:05:00"),
        nextSunrise = at("2024-11-02T06:34:00"),
        moonrise = null,
        moonset = null,
        vara = 5,
        tithis = listOf(
            Span(29, at("2024-10-31T15:00:00"), at("2024-11-01T18:16:58")),
            Span(0, at("2024-11-01T18:16:58"), at("2024-11-02T20:00:00")),
        ),
        nakshatras = listOf(
            Span(14, at("2024-10-31T20:00:00"), at("2024-11-01T12:00:00")),
            Span(15, at("2024-11-01T12:00:00"), at("2024-11-02T10:00:00")),
        ),
        yogas = listOf(Span(1, at("2024-11-01T00:00:00"), at("2024-11-03T00:00:00"))),
        karanas = listOf(Span(1, at("2024-11-01T00:00:00"), at("2024-11-03T00:00:00"))),
        rahuKaal = window("2024-11-01T10:53:00", "2024-11-01T12:19:00"),
        yamaganda = window("2024-11-01T15:12:00", "2024-11-01T16:38:00"),
        gulika = window("2024-11-01T07:59:00", "2024-11-01T09:26:00"),
        abhijit = null,
        brahmaMuhurta = window("2024-11-01T04:55:00", "2024-11-01T05:44:00"),
    )

    private fun content(now: String) = panchangWidgetContent(
        TodayText.en, panchang, at(now), phrasesFor("en"), TimeFormat(locale, ist, true, date),
    )

    @Test
    fun showsTheTithiAndNakshatraInForceMorning() {
        val c = content("2024-11-01T09:00:00")

        assertEquals("Panchang", c.title)
        assertEquals("Tithi · Krishna Paksha", c.tithiLabel)
        assertEquals("Amavasya upto 18:17, then Pratipada", c.tithi)
        assertEquals("Nakshatra", c.nakshatraLabel)
        assertEquals("Swati upto 12:00, then Vishakha", c.nakshatra)
    }

    @Test
    fun staysTrueRightAfterATermEnds() {
        val before = content("2024-11-01T11:59:00")
        assertEquals("Swati upto 12:00, then Vishakha", before.nakshatra)

        val after = content("2024-11-01T12:01:00")
        assertEquals("Vishakha", after.nakshatra)
        assertEquals("Amavasya upto 18:17, then Pratipada", after.tithi)

        val tithiAfter = content("2024-11-01T18:18:00")
        assertEquals("Tithi · Shukla Paksha", tithiAfter.tithiLabel)
        assertEquals("Pratipada", tithiAfter.tithi)
    }

    @Test
    fun showsTheLaterTermsOnceTheEarlierOnesEnd() {
        val c = content("2024-11-01T19:00:00")

        assertEquals("Tithi · Shukla Paksha", c.tithiLabel)
        assertEquals("Pratipada", c.tithi)
        assertEquals("Vishakha", c.nakshatra)
    }
}
