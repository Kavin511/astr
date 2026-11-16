package com.astroveda.app.data.ask

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AllowanceLogicTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 11, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val fresh = AllowanceState(Long.MIN_VALUE, 0, 0L)

    @Test
    fun freshInstallHasTheFullAllowance() {
        assertEquals(3, AllowanceLogic.remaining(fresh, at(16, 9), zone, 3))
    }

    @Test
    fun answersCountDownWithinADayAndRefillTheNextDay() {
        var s = fresh
        repeat(3) { s = AllowanceLogic.recordAnswer(s, at(16, 9 + it), zone) }
        assertEquals(0, AllowanceLogic.remaining(s, at(16, 23), zone, 3))
        assertEquals(3, AllowanceLogic.remaining(s, at(17, 0), zone, 3))
        s = AllowanceLogic.recordAnswer(s, at(17, 8), zone)
        assertEquals(2, AllowanceLogic.remaining(s, at(17, 9), zone, 3))
    }

    @Test
    fun settingTheClockBackDoesNotRefill() {
        var s = fresh
        repeat(3) { s = AllowanceLogic.recordAnswer(s, at(16, 20), zone) }
        assertEquals(0, AllowanceLogic.remaining(s, at(15, 10), zone, 3))
        s = AllowanceLogic.recordAnswer(s, at(14, 10), zone)
        assertEquals(4, s.used)
        assertEquals(0, AllowanceLogic.remaining(s, at(16, 21), zone, 3))
    }

    @Test
    fun aLowerLimitNeverGoesNegative() {
        var s = fresh
        repeat(5) { s = AllowanceLogic.recordAnswer(s, at(16, 9), zone) }
        assertEquals(0, AllowanceLogic.remaining(s, at(16, 10), zone, 3))
    }
}
