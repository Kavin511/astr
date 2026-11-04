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

class DailyOutlookTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val t0: Instant = Instant.parse("2026-11-03T01:00:00Z")

    private fun natal(moonLon: Double, ascLon: Double = 0.0): Chart {
        val ascSign = Derivation.signIndex(ascLon)
        val planets = LuckyRules.PLANETS.map { name ->
            Derivation.placement(name, if (name == "Moon") moonLon else 0.0, false, ascSign)
        }
        return Chart(
            input = BirthInput(2000, 1, 1, 0, 0, 0, "Asia/Kolkata", 0.0, 0.0),
            julianDayUt = 2451544.5,
            ayanamsa = 23.85,
            ascendant = Derivation.placement("Ascendant", ascLon, false, ascSign),
            planets = planets,
        )
    }

    private fun transit(moon: Double, jupiter: Double, saturn: Double, others: Double = 0.0): Map<String, Double> =
        LuckyRules.PLANETS.associateWith { others } + mapOf("Moon" to moon, "Jupiter" to jupiter, "Saturn" to saturn)

    @Test
    fun taraCountsFromTheBirthStar() {
        assertEquals(1, DailyOutlook.tara(0, 0))
        assertEquals(2, DailyOutlook.tara(0, 1))
        assertEquals(9, DailyOutlook.tara(0, 8))
        assertEquals(1, DailyOutlook.tara(0, 9))
        assertEquals(7, DailyOutlook.tara(0, 24))
        assertEquals(9, DailyOutlook.tara(5, 4))
        assertEquals(2, DailyOutlook.tara(26, 0))
    }

    @Test
    fun chandrashtamaScoresBelowAnEleventhHouseMoon() {
        val chart = natal(moonLon = 15.0)
        val jupiterGood = 45.0
        val saturnClear = 165.0
        val eighth = DailyOutlook.score(chart, transit(211.0, jupiterGood, saturnClear), 1, null, null, t0)
        val eleventh = DailyOutlook.score(chart, transit(325.0, jupiterGood, saturnClear), 1, null, null, t0)

        assertEquals(8, eighth.moonHouse)
        assertEquals(11, eleventh.moonHouse)
        assertEquals(6, eighth.factors.single { it.kind == DayFactorKind.TARABALA }.tara)
        assertEquals(6, eleventh.factors.single { it.kind == DayFactorKind.TARABALA }.tara)
        assertEquals(57, eighth.score)
        assertEquals(90, eleventh.score)
        assertTrue(eighth.score < eleventh.score)
        assertEquals(Band.MIXED, eighth.band)
        assertEquals(Band.FAVOURABLE, eleventh.band)
        assertEquals(DayFactorKind.TARABALA, eighth.why.kind)
        assertEquals(DayFactorKind.CHANDRABALA, eleventh.why.kind)
        assertEquals(11, eleventh.why.house)
    }

    @Test
    fun whyPullsTheSameWayAsTheTotal() {
        val chart = natal(moonLon = 15.0)
        val s = DailyOutlook.score(chart, transit(211.0, 75.0, 15.0), 2, "Saturn", "Rahu", t0)
        assertTrue(s.score < 55)
        assertTrue(s.why.points < 0)
        assertEquals(s.factors.minOf { it.points }, s.why.points)
        assertEquals(SadeSatiPhase.PEAK, s.factors.single { it.kind == DayFactorKind.SADE_SATI }.sadeSati)
    }

    @Test
    fun scoreStaysWithinTenToNinetyFive() {
        var rawMin = Int.MAX_VALUE
        var rawMax = Int.MIN_VALUE
        val dashas = listOf("Jupiter" to "Jupiter", "Saturn" to "Rahu")
        for (natalMoon in listOf(15.0, 100.0, 250.0)) {
            val chart = natal(natalMoon)
            for (pada in 0 until 108) for (jupiter in 0 until 12) for (saturn in 0 until 12) {
                val t = transit(pada * 10.0 / 3.0 + 1.0, jupiter * 30.0 + 15.0, saturn * 30.0 + 15.0)
                for (vara in 0..6) for ((maha, antar) in dashas) {
                    val s = DailyOutlook.score(chart, t, vara, maha, antar, t0)
                    val raw = 55 + s.factors.sumOf { it.points }
                    rawMin = minOf(rawMin, raw)
                    rawMax = maxOf(rawMax, raw)
                    assertEquals(raw.coerceIn(10, 95), s.score)
                    assertTrue(s.score in 10..95)
                    assertEquals(Band.of(s.score), s.band)
                }
            }
        }
        assertTrue("clamp at 10 never exercised: $rawMin", rawMin < 10)
        assertTrue("clamp at 95 never exercised: $rawMax", rawMax > 95)
    }

    @Test
    fun luckyColourSwitchesToTheLagnaLordOnAnEnemyDay() {
        val leoMoonAriesLagna = natal(moonLon = 125.0, ascLon = 10.0)
        val saturday = panchang(vara = 6, nakshatra = 14)
        val monday = panchang(vara = 1, nakshatra = 14)

        val enemyDay = DailyOutlook.lucky(leoMoonAriesLagna, saturday)
        assertEquals("Mars", enemyDay.colourPlanet)
        assertEquals("red", enemyDay.colourKey)
        val friendDay = DailyOutlook.lucky(leoMoonAriesLagna, monday)
        assertEquals("Moon", friendDay.colourPlanet)
        assertEquals("white", friendDay.colourKey)
        assertEquals("Rahu", friendDay.numberPlanet)
        assertEquals(4, friendDay.number)
    }

    @Test
    fun luckyHoraSkipsHorasThatTouchInauspiciousTimes() {
        val sunday = panchang(vara = 0, nakshatra = 0)
        val horas = DailyOutlook.horas(sunday)
        assertEquals(24, horas.size)
        assertEquals(listOf("Sun", "Venus", "Mercury", "Moon", "Saturn", "Jupiter", "Mars"), horas.take(7).map { it.lord })
        assertEquals(sunday.sunset, horas[12].window.start)
        assertEquals(sunday.nextSunrise, horas[23].window.end)

        val next = DAY.plusDays(1)
        val leoLagna = DailyOutlook.lucky(natal(moonLon = 15.0, ascLon = 125.0), sunday)
        assertEquals(
            listOf(
                Hora("Sun", TimeWindow(ist(DAY, "06:00"), ist(DAY, "07:00"))),
                Hora("Sun", TimeWindow(ist(DAY, "20:00"), ist(DAY, "21:00"))),
                Hora("Sun", TimeWindow(ist(next, "03:00"), ist(next, "04:00"))),
            ),
            leoLagna.horas,
        )
        assertEquals(leoLagna.horas[0], leoLagna.horaAfter(ist(DAY, "05:00")))
        assertEquals(leoLagna.horas[0], leoLagna.horaAfter(ist(DAY, "06:30")))
        assertEquals(leoLagna.horas[1], leoLagna.horaAfter(ist(DAY, "10:00")))
        assertNull(leoLagna.horaAfter(ist(next, "04:00")))

        val ariesLagna = DailyOutlook.lucky(natal(moonLon = 15.0, ascLon = 10.0), sunday)
        assertEquals(Hora("Mars", TimeWindow(ist(DAY, "19:00"), ist(DAY, "20:00"))), ariesLagna.horas.first())
        assertEquals(7, ariesLagna.number)
    }

    @Test
    fun nextShiftNeedsTenPoints() {
        fun seg(at: String, score: Int) = DayScore(
            ist(DAY, at), score, Band.of(score), 1, emptyList(), DayFactor(DayFactorKind.CHANDRABALA, 0),
        )
        val lucky = DailyLucky("red", "Mars", 9, "Mars", emptyList())
        val outlook = DayOutlook("Sun", listOf(seg("06:00", 60), seg("10:00", 66), seg("15:00", 48)), lucky)

        assertEquals(60, outlook.at(ist(DAY, "03:00")).score)
        assertEquals(66, outlook.at(ist(DAY, "12:00")).score)
        assertEquals(ist(DAY, "15:00"), outlook.nextShift(ist(DAY, "07:00"))?.from)
        assertEquals(ist(DAY, "15:00"), outlook.nextShift(ist(DAY, "11:00"))?.from)
        assertNull(outlook.nextShift(ist(DAY, "16:00")))
    }

    @Test
    fun goldenDiwaliDayForDelhi1990Chart() {
        val eph = SwissEphemeris()
        val chart = KundliEngine(eph).computeChart(BirthInput(1990, 1, 1, 12, 0, 0, "Asia/Kolkata", 28.6139, 77.209))
        val p = PanchangEngine.compute(eph, LocalDate.of(2024, 11, 1), Place(28.6139, 77.209))
        val o = DailyOutlook.compute(eph, chart, p)

        assertEquals("Venus", o.varaLord)
        assertEquals(2, o.segments.size)
        val dawn = o.segments[0]
        assertEquals(p.sunrise, dawn.from)
        assertEquals(listOf(2, 10, 5, -3, -3, -2, -5), dawn.factors.map { it.points })
        assertEquals(59, dawn.score)
        assertEquals(Band.MIXED, dawn.band)
        assertEquals(9, dawn.moonHouse)
        assertEquals(DayFactor(DayFactorKind.TARABALA, 10, tara = 2), dawn.why)
        assertEquals(
            DayFactor(DayFactorKind.VARA_LORD, 5, planet = "Venus", relation = Relation.FRIEND),
            dawn.factors.single { it.kind == DayFactorKind.VARA_LORD },
        )
        assertEquals(
            DayFactor(DayFactorKind.MAHADASHA, -3, planet = "Saturn", house = 1),
            dawn.factors.single { it.kind == DayFactorKind.MAHADASHA },
        )
        assertEquals(SadeSatiPhase.PEAK, dawn.factors.single { it.kind == DayFactorKind.SADE_SATI }.sadeSati)

        val swatiEnds = o.segments[1]
        assertTrue(Duration.between(p.nakshatras[0].end, swatiEnds.from).abs() < Duration.ofMinutes(1))
        assertEquals(39, swatiEnds.score)
        assertEquals(Band.CAREFUL, swatiEnds.band)
        assertEquals(DayFactor(DayFactorKind.TARABALA, -10, tara = 3), swatiEnds.why)
        assertEquals(swatiEnds, o.nextShift(ist(LocalDate.of(2024, 11, 1), "20:00")))

        assertEquals(DailyLucky("pink", "Venus", 4, "Rahu", o.lucky.horas), o.lucky)
        assertEquals(listOf("Jupiter", "Jupiter"), o.lucky.horas.map { it.lord })
        val diwali = LocalDate.of(2024, 11, 1)
        assertTrue(Duration.between(ist(diwali, "16:40:48"), o.lucky.horas[0].window.start).abs() < Duration.ofMinutes(1))
        val evening = o.lucky.horaAfter(ist(diwali, "20:00"))!!
        assertTrue(Duration.between(ist(diwali.plusDays(1), "00:04:54"), evening.window.start).abs() < Duration.ofMinutes(1))
    }

    private fun ist(date: LocalDate, time: String): Instant = LocalDateTime.parse("${date}T$time").atZone(ist).toInstant()

    private fun panchang(vara: Int, nakshatra: Int): Panchang {
        fun w(a: String, b: String) = TimeWindow(ist(DAY, a), ist(DAY, b))
        val sunrise = ist(DAY, "06:00")
        val nextSunrise = ist(DAY.plusDays(1), "06:00")
        val span = Span(nakshatra, sunrise, nextSunrise)
        return Panchang(
            date = DAY, place = Place(13.0, 80.0),
            sunrise = sunrise, sunset = ist(DAY, "18:00"), nextSunrise = nextSunrise,
            moonrise = null, moonset = null, vara = vara,
            tithis = listOf(span), nakshatras = listOf(span), yogas = listOf(span), karanas = listOf(span),
            rahuKaal = w("16:30", "18:00"), yamaganda = w("12:00", "13:30"), gulika = w("15:00", "16:30"),
            abhijit = w("11:36", "12:24"), brahmaMuhurta = w("04:24", "05:12"),
        )
    }

    private companion object {
        val DAY: LocalDate = LocalDate.of(2026, 11, 1)
    }
}
