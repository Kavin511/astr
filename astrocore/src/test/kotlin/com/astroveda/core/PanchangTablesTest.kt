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
import kotlin.math.floor

/**
 * Panchang tables and day-division rules on a synthetic sky: the Sun rises
 * at 06:00 and sets at 18:00 IST every day, and the Sun and Moon move at
 * constant speeds from given longitudes at 06:00 IST on [DAY].
 */
class PanchangTablesTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val place = Place(13.0, 80.0)

    private class LinearSky(
        private val jd0: Double,
        private val sun0: Double,
        private val sunRate: Double,
        private val moon0: Double,
        private val moonRate: Double,
    ) : Ephemeris {
        override fun julianDayUt(birth: BirthInput): Double = error("unused")
        override fun ayanamsa(jdUt: Double): Double = 24.0
        override fun ascendantSidereal(jdUt: Double, lat: Double, lon: Double): Double = error("unused")

        override fun bodySidereal(jdUt: Double, body: Body): BodyPosition = when (body) {
            Body.SUN -> BodyPosition(Derivation.norm360(sun0 + sunRate * (jdUt - jd0)), sunRate)
            Body.MOON -> BodyPosition(Derivation.norm360(moon0 + moonRate * (jdUt - jd0)), moonRate)
            else -> BodyPosition(0.0, 0.0)
        }

        override fun riseSet(
            jdUtFrom: Double,
            body: Body,
            lat: Double,
            lon: Double,
            event: RiseSet,
            mode: RiseSetMode,
        ): Double? {
            val offset = when {
                body == Body.SUN && event == RiseSet.RISE -> 0.5 / 24
                body == Body.SUN -> 12.5 / 24
                body == Body.MOON && event == RiseSet.RISE -> 15.5 / 24
                else -> return null
            }
            val t = floor(jdUtFrom - 0.5) + 0.5 + offset
            return if (t < jdUtFrom) t + 1.0 else t
        }

        override fun nextEclipse(jdUtFrom: Double, kind: EclipseKind, lat: Double, lon: Double): Eclipse = error("unused")
    }

    private fun ist(date: LocalDate, time: String): Instant =
        LocalDateTime.parse("${date}T$time").atZone(ist).toInstant()

    private fun sky(sun0: Double, elongation: Double, elongationRate: Double): LinearSky {
        val jd0 = ist(DAY, "06:00").toEpochMilli() / 86_400_000.0 + 2440587.5
        return LinearSky(jd0, sun0, 1.0, sun0 + elongation, 1.0 + elongationRate)
    }

    private fun assertAbout(label: String, expected: Instant, actual: Instant?) {
        val diff = Duration.between(expected, actual!!).abs()
        assertTrue("$label: expected $expected, got $actual", diff <= Duration.ofSeconds(2))
    }

    @Test
    fun rahuYamagandaGulikaFollowTheWeekdayTables() {
        val rahu = listOf("16:30", "07:30", "15:00", "12:00", "13:30", "10:30", "09:00")
        val yamaganda = listOf("12:00", "10:30", "09:00", "07:30", "06:00", "15:00", "13:30")
        val gulika = listOf("15:00", "13:30", "12:00", "10:30", "09:00", "07:30", "06:00")
        val eph = sky(100.0, 30.0, 12.0)
        for (k in 0L until 7L) {
            val date = SUNDAY.plusDays(k)
            val p = PanchangEngine.compute(eph, date, place)
            val v = k.toInt()
            assertEquals(v, p.vara)
            assertAbout("sunrise $date", ist(date, "06:00"), p.sunrise)
            assertAbout("sunset $date", ist(date, "18:00"), p.sunset)
            assertAbout("Rahu kaal $date", ist(date, rahu[v]), p.rahuKaal.start)
            assertEquals(Duration.ofMinutes(90), Duration.between(p.rahuKaal.start, p.rahuKaal.end))
            assertAbout("Yamaganda $date", ist(date, yamaganda[v]), p.yamaganda.start)
            assertAbout("Gulika $date", ist(date, gulika[v]), p.gulika.start)
            assertAbout("Brahma muhurta $date", ist(date, "04:24"), p.brahmaMuhurta.start)
            assertAbout("Brahma muhurta end $date", ist(date, "05:12"), p.brahmaMuhurta.end)
            if (v == 3) {
                assertNull("no Abhijit on Wednesday", p.abhijit)
            } else {
                assertAbout("Abhijit $date", ist(date, "11:36"), p.abhijit!!.start)
                assertAbout("Abhijit end $date", ist(date, "12:24"), p.abhijit!!.end)
            }
            assertAbout("moonrise $date", ist(date, "21:00"), p.moonrise)
            assertNull(p.moonset)
        }
    }

    @Test
    fun karanaTypesCycleWithFourFixedKaranas() {
        assertEquals(10, PanchangEngine.karanaType(0))
        assertEquals(0, PanchangEngine.karanaType(1))
        assertEquals(6, PanchangEngine.karanaType(7))
        assertEquals(0, PanchangEngine.karanaType(8))
        assertEquals(6, PanchangEngine.karanaType(56))
        assertEquals(7, PanchangEngine.karanaType(57))
        assertEquals(8, PanchangEngine.karanaType(58))
        assertEquals(9, PanchangEngine.karanaType(59))
        val counts = (0 until 60).groupingBy(PanchangEngine::karanaType).eachCount()
        assertEquals((0..6).associateWith { 8 } + (7..10).associateWith { 1 }, counts)
    }

    @Test
    fun karanasAcrossNewMoon() {
        val p = PanchangEngine.compute(sky(100.0, 357.5, 15.0), DAY, place)
        assertEquals(listOf(29, 0, 1), p.tithis.map { it.index })
        assertEquals(Paksha.KRISHNA, p.paksha)
        assertEquals(listOf(59, 0, 1, 2), p.karanas.map { it.index })
        assertEquals(listOf(9, 10, 0, 1), p.karanas.map { PanchangEngine.karanaType(it.index) })
        assertAbout("Naga ends", ist(DAY, "10:00"), p.karanas[0].end)
        assertAbout("Kimstughna ends", ist(DAY, "19:36"), p.karanas[1].end)
        assertAbout("Bava ends", ist(DAY.plusDays(1), "05:12"), p.karanas[2].end)
    }

    @Test
    fun kshayaTithiAppearsInsideTheDayAndGetsItsObservance() {
        val eph = sky(119.8, 119.5, 15.0)
        val p = PanchangEngine.compute(eph, DAY, place)
        assertEquals(listOf(9, 10, 11), p.tithis.map { it.index })
        assertAbout("Dashami starts", ist(DAY.minusDays(1), "11:36"), p.tithis[0].start)
        assertAbout("Dashami ends", ist(DAY, "06:48"), p.tithis[0].end)
        assertAbout("Ekadashi ends", ist(DAY.plusDays(1), "02:00"), p.tithis[1].end)
        assertAbout("Dwadashi ends", ist(DAY.plusDays(1), "21:12"), p.tithis[2].end)
        assertEquals(listOf(17, 18, 19), p.nakshatras.map { it.index })
        assertAbout("Jyeshtha ends", ist(DAY, "07:03"), p.nakshatras[0].end)
        assertAbout("Mula ends", ist(DAY.plusDays(1), "03:03"), p.nakshatras[1].end)

        assertEquals(
            listOf(
                ObservanceDay(DAY, Observance.EKADASHI, tithi = 10),
                ObservanceDay(DAY, Observance.SANKRANTI, signIndex = 4),
            ),
            PanchangEngine.observances(eph, DAY, 1, place),
        )
    }

    @Test
    fun vriddhiTithiIsObservedOnItsFirstDayOnly() {
        val eph = sky(100.0, 120.9, 11.0)
        assertEquals(listOf(10), PanchangEngine.compute(eph, DAY, place).tithis.map { it.index })
        assertEquals(listOf(10, 11), PanchangEngine.compute(eph, DAY.plusDays(1), place).tithis.map { it.index })
        assertEquals(
            listOf(ObservanceDay(DAY, Observance.EKADASHI, tithi = 10)),
            PanchangEngine.observances(eph, DAY, 2, place),
        )
    }

    @Test
    fun ekadashiNeedsAnArunodayaFreeOfDashami() {
        val eph = sky(100.0, 120.5, 11.0)
        assertEquals(listOf(10), PanchangEngine.compute(eph, DAY, place).tithis.map { it.index })
        assertEquals(
            listOf(ObservanceDay(DAY.plusDays(1), Observance.EKADASHI, tithi = 10)),
            PanchangEngine.observances(eph, DAY, 2, place),
        )
    }

    @Test
    fun pradoshFollowsTheTithiAtDusk() {
        val eph = sky(100.0, 141.0, 12.0)
        assertEquals(listOf(11, 12), PanchangEngine.compute(eph, DAY, place).tithis.map { it.index })
        assertEquals(
            listOf(ObservanceDay(DAY, Observance.PRADOSH, tithi = 12)),
            PanchangEngine.observances(eph, DAY, 1, place),
        )
    }

    @Test
    fun pakshaSplitsAtPurnima() {
        assertEquals(Paksha.SHUKLA, PanchangEngine.paksha(0))
        assertEquals(Paksha.SHUKLA, PanchangEngine.paksha(14))
        assertEquals(Paksha.KRISHNA, PanchangEngine.paksha(15))
        assertEquals(Paksha.KRISHNA, PanchangEngine.paksha(29))
    }

    private companion object {
        val SUNDAY: LocalDate = LocalDate.of(2026, 11, 1)
        val DAY: LocalDate = LocalDate.of(2026, 11, 2)
    }
}
