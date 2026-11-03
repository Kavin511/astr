package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Published Drik Panchang day pages (drikpanchang.com, read 2026-11-03) at
 * the GeoNames coordinates Drik uses. Drik prints times truncated to the
 * minute, so each check allows 2 minutes either way.
 */
class PanchangDrikFixturesTest {

    private val eph = SwissEphemeris()
    private val ist = ZoneId.of("Asia/Kolkata")
    private val tolerance = Duration.ofMinutes(2)

    private val delhi = Place(28.65195, 77.23149)
    private val chennai = Place(13.08784, 80.27847)
    private val mumbai = Place(19.07283, 72.88261)
    private val kolkata = Place(22.56263, 88.36304)

    private fun at(date: String, time: String): Instant =
        LocalDateTime.parse("${date}T$time").atZone(ist).toInstant()

    private fun assertNear(label: String, expected: Instant, actual: Instant?) {
        val diff = Duration.between(expected, actual!!).abs()
        assertTrue("$label: Drik $expected, got $actual", diff <= tolerance)
    }

    private fun assertWindow(label: String, date: String, start: String, end: String, actual: TimeWindow?) {
        assertNear("$label start", at(date, start), actual!!.start)
        assertNear("$label end", at(date, end), actual.end)
    }

    @Test
    fun newMoonEclipse2024Chennai() {
        val d = "2024-04-08"
        val p = PanchangEngine.compute(eph, LocalDate.parse(d), chennai)
        assertEquals(1, p.vara)
        assertNear("sunrise", at(d, "06:00"), p.sunrise)
        assertNear("sunset", at(d, "18:21"), p.sunset)
        assertNull("no moonrise", p.moonrise)
        assertNear("moonset", at(d, "17:59"), p.moonset)

        assertEquals(listOf(29, 0), p.tithis.map { it.index })
        assertNear("Amavasya ends", at(d, "23:50"), p.tithis[0].end)
        assertEquals(Paksha.KRISHNA, p.paksha)
        assertEquals(listOf(25, 26), p.nakshatras.map { it.index })
        assertNear("Uttara Bhadrapada ends", at(d, "10:12"), p.nakshatras[0].end)
        assertEquals(listOf(25, 26), p.yogas.map { it.index })
        assertNear("Indra ends", at(d, "18:14"), p.yogas[0].end)
        assertEquals(listOf(8, 9, 10), p.karanas.map { PanchangEngine.karanaType(it.index) })
        assertNear("Chatushpada ends", at(d, "13:34"), p.karanas[0].end)
        assertNear("Naga ends", at(d, "23:50"), p.karanas[1].end)

        assertWindow("Rahu kaal", d, "07:33", "09:06", p.rahuKaal)
        assertWindow("Yamaganda", d, "10:38", "12:11", p.yamaganda)
        assertWindow("Gulika", d, "13:43", "15:16", p.gulika)
        assertWindow("Abhijit", d, "11:46", "12:35", p.abhijit)
        assertWindow("Brahma muhurta", d, "04:27", "05:14", p.brahmaMuhurta)
    }

    @Test
    fun fullMoonEclipse2025Mumbai() {
        val d = "2025-09-07"
        val p = PanchangEngine.compute(eph, LocalDate.parse(d), mumbai)
        assertEquals(0, p.vara)
        assertNear("sunrise", at(d, "06:25"), p.sunrise)
        assertNear("sunset", at(d, "18:48"), p.sunset)
        assertNear("moonrise", at(d, "18:42"), p.moonrise)
        assertNull("no moonset", p.moonset)

        assertEquals(14, p.tithis[0].index)
        assertNear("Purnima ends", at(d, "23:38"), p.tithis[0].end)
        assertEquals(Paksha.SHUKLA, p.paksha)
        assertEquals(23, p.nakshatras[0].index)
        assertNear("Shatabhisha ends", at(d, "21:41"), p.nakshatras[0].end)
        assertEquals(listOf(6, 7), p.yogas.map { it.index })
        assertNear("Sukarma ends", at(d, "09:23"), p.yogas[0].end)
        assertEquals(listOf(6, 0, 1), p.karanas.map { PanchangEngine.karanaType(it.index) })
        assertNear("Vishti ends", at(d, "12:43"), p.karanas[0].end)
        assertNear("Bava ends", at(d, "23:38"), p.karanas[1].end)

        assertWindow("Rahu kaal", d, "17:15", "18:48", p.rahuKaal)
        assertWindow("Yamaganda", d, "12:36", "14:09", p.yamaganda)
        assertWindow("Gulika", d, "15:42", "17:15", p.gulika)
        assertWindow("Abhijit", d, "12:12", "13:01", p.abhijit)
        assertWindow("Brahma muhurta", d, "04:52", "05:38", p.brahmaMuhurta)
    }

    @Test
    fun diwali2024Delhi() {
        val d = "2024-11-01"
        val p = PanchangEngine.compute(eph, LocalDate.parse(d), delhi)
        assertEquals(5, p.vara)
        assertNear("sunrise", at(d, "06:33"), p.sunrise)
        assertNear("sunset", at(d, "17:36"), p.sunset)
        assertNull("no moonrise", p.moonrise)
        assertNear("moonset", at(d, "17:16"), p.moonset)

        assertEquals(29, p.tithis[0].index)
        assertNear("Amavasya starts", at("2024-10-31", "15:52"), p.tithis[0].start)
        assertNear("Amavasya ends", at(d, "18:16"), p.tithis[0].end)
        assertEquals(14, p.nakshatras[0].index)
        assertNear("Swati ends", at("2024-11-02", "03:31"), p.nakshatras[0].end)
        assertEquals(1, p.yogas[0].index)
        assertNear("Priti ends", at(d, "10:41"), p.yogas[0].end)
        assertEquals(listOf(9, 10), p.karanas.map { PanchangEngine.karanaType(it.index) })
        assertNear("Naga ends", at(d, "18:16"), p.karanas[0].end)

        assertWindow("Rahu kaal", d, "10:42", "12:04", p.rahuKaal)
        assertWindow("Yamaganda", d, "14:50", "16:13", p.yamaganda)
        assertWindow("Gulika", d, "07:56", "09:19", p.gulika)
        assertWindow("Abhijit", d, "11:42", "12:27", p.abhijit)
        assertWindow("Brahma muhurta", d, "04:50", "05:41", p.brahmaMuhurta)
    }

    @Test
    fun makaraSankranti2025Kolkata() {
        val d = "2025-01-14"
        val p = PanchangEngine.compute(eph, LocalDate.parse(d), kolkata)
        assertEquals(2, p.vara)
        assertNear("sunrise", at(d, "06:19"), p.sunrise)
        assertNear("sunset", at(d, "17:13"), p.sunset)
        assertNear("moonrise", at(d, "17:42"), p.moonrise)
        assertNear("moonset", at(d, "06:36"), p.moonset)

        assertEquals(15, p.tithis[0].index)
        assertNear("Pratipada ends", at("2025-01-15", "03:21"), p.tithis[0].end)
        assertEquals(listOf(6, 7), p.nakshatras.map { it.index })
        assertNear("Punarvasu ends", at(d, "10:17"), p.nakshatras[0].end)
        assertEquals(0, p.yogas[0].index)
        assertNear("Vishkambha ends", at("2025-01-15", "02:59"), p.yogas[0].end)
        assertEquals(listOf(1, 2, 3), p.karanas.map { PanchangEngine.karanaType(it.index) })
        assertNear("Balava ends", at(d, "15:34"), p.karanas[0].end)
        assertNear("Kaulava ends", at("2025-01-15", "03:21"), p.karanas[1].end)

        assertWindow("Rahu kaal", d, "14:29", "15:51", p.rahuKaal)
        assertWindow("Yamaganda", d, "09:02", "10:24", p.yamaganda)
        assertWindow("Gulika", d, "11:46", "13:07", p.gulika)
        assertWindow("Abhijit", d, "11:24", "12:08", p.abhijit)
        assertWindow("Brahma muhurta", d, "04:34", "05:26", p.brahmaMuhurta)

        val sankranti = PanchangEngine.observances(eph, LocalDate.parse("2025-01-10"), 10, kolkata)
            .filter { it.observance == Observance.SANKRANTI }
        assertEquals(listOf(ObservanceDay(LocalDate.parse(d), Observance.SANKRANTI, signIndex = 9)), sankranti)
    }
}
