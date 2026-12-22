package com.astroveda.app.ui.share

import com.astroveda.app.ui.today.TimeFormat
import com.astroveda.app.ui.today.TodayText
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

class PanchangShareContentTest {

    private val ist = ZoneId.of("Asia/Kolkata")

    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(ist).toInstant()

    private fun window(start: String, end: String) = TimeWindow(at(start), at(end))

    @Test
    fun imageCarriesTheDateCityAndPanchang() {
        val date = LocalDate.of(2024, 11, 1)
        val start = at("2024-11-01T00:00:00")
        val end = at("2024-11-03T00:00:00")
        val panchang = Panchang(
            date = date,
            place = Place(19.076, 72.8777, "Asia/Kolkata"),
            sunrise = at("2024-11-01T06:33:00"),
            sunset = at("2024-11-01T18:05:00"),
            nextSunrise = at("2024-11-02T06:34:00"),
            moonrise = null,
            moonset = null,
            vara = 5,
            tithis = listOf(
                Span(29, start, at("2024-11-01T18:16:58")),
                Span(0, at("2024-11-01T18:16:58"), end),
            ),
            nakshatras = listOf(Span(14, start, end)),
            yogas = listOf(Span(1, start, end)),
            karanas = listOf(Span(1, start, end)),
            rahuKaal = window("2024-11-01T10:53:00", "2024-11-01T12:19:00"),
            yamaganda = window("2024-11-01T15:12:00", "2024-11-01T16:38:00"),
            gulika = window("2024-11-01T07:59:00", "2024-11-01T09:26:00"),
            abhijit = null,
            brahmaMuhurta = window("2024-11-01T04:55:00", "2024-11-01T05:44:00"),
        )
        val locale = Locale("en", "IN")

        val content = panchangShareContent(
            TodayText.en, panchang, "Mumbai, Maharashtra", locale,
            TimeFormat(locale, ist, true, date), phrasesFor("en"),
        )

        assertEquals("Panchang", content.title)
        assertEquals("Friday · 1 November 2024", content.date)
        assertEquals("Mumbai, Maharashtra", content.city)
        assertEquals(
            listOf(
                "Sunrise" to "06:33",
                "Sunset" to "18:05",
                "Tithi · Krishna Paksha" to "Amavasya upto 18:17, then Pratipada",
                "Nakshatra" to "Swati",
                "Yoga" to "Priti",
                "Karana" to "Bava",
                "Rahu kaal" to "10:53 – 12:19",
            ),
            content.rows,
        )
    }
}
