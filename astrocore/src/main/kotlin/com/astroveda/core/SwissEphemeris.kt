package com.astroveda.core

import de.thmac.swisseph.DblObj
import de.thmac.swisseph.SweConst
import de.thmac.swisseph.SweDate
import de.thmac.swisseph.SwissEph
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * Swiss Ephemeris backend for [Ephemeris], using the pure-Java port
 * (de.thmac.swisseph) with the Moshier analytical ephemeris — no data files, so
 * it runs fully on-device.
 *
 * ====================================================================
 * TRUST-CRITICAL CONFIG — the on-device mirror of engine/kundli/engine.py.
 *   Ayanamsa : Lahiri by default (SE_SIDM_LAHIRI); selectable via [ChartConfig]
 *   Zodiac   : sidereal (SEFLG_SIDEREAL)
 *   Node     : mean node (SE_MEAN_NODE) for Rahu; Ketu derived upstream
 *   Houses   : whole-sign ('W')
 *   Source   : Moshier (SEFLG_MOSEPH) — arcsecond-accurate, self-contained
 *   ΔT       : Swiss Ephemeris 2.10 table ([DeltaT]); the port's own forecast
 *              runs 8 s fast by 2024 and 46 s by 2050
 * ====================================================================
 *
 * The default (no-arg) constructor keeps the exact golden-validated setup.
 *
 * [SwissEph] keeps mutable calculation state, so every call into it runs under
 * one process-wide lock ([locked]); instances are safe to share across threads.
 */
class SwissEphemeris(private val config: ChartConfig = ChartConfig()) : Ephemeris {

    private val swe = SwissEph().apply { swe_set_sid_mode(sidMode(config.ayanamsa)) }

    private val calcFlags =
        SweConst.SEFLG_SIDEREAL or SweConst.SEFLG_SPEED or SweConst.SEFLG_MOSEPH

    private val houseCode: Int = when (config.houseSystem) {
        HouseSystem.WHOLE_SIGN -> 'W'.code
    }

    private fun ipl(body: Body): Int = when (body) {
        Body.SUN -> SweConst.SE_SUN
        Body.MOON -> SweConst.SE_MOON
        Body.MARS -> SweConst.SE_MARS
        Body.MERCURY -> SweConst.SE_MERCURY
        Body.JUPITER -> SweConst.SE_JUPITER
        Body.VENUS -> SweConst.SE_VENUS
        Body.SATURN -> SweConst.SE_SATURN
        Body.RAHU_MEAN -> SweConst.SE_MEAN_NODE
    }

    override fun julianDayUt(birth: BirthInput): Double {
        // Local wall-clock -> UTC (applies historical DST via the tz database).
        val utc = ZonedDateTime
            .of(birth.year, birth.month, birth.day, birth.hour, birth.minute, birth.second, 0,
                ZoneId.of(birth.tz))
            .withZoneSameInstant(ZoneOffset.UTC)
        val hourDecimal = utc.hour + utc.minute / 60.0 + utc.second / 3600.0
        return SweDate.getJulDay(utc.year, utc.monthValue, utc.dayOfMonth, hourDecimal, SweDate.SE_GREG_CAL)
    }

    override fun ayanamsa(jdUt: Double): Double = locked { swe_get_ayanamsa(tt(jdUt)) }

    override fun ascendantSidereal(jdUt: Double, lat: Double, lon: Double): Double {
        // 37 = documented max cusp array size (Gauquelin sectors); this port
        // indexes past 13 even for simpler systems, so allocate the safe max.
        val cusps = DoubleArray(37)
        val ascmc = DoubleArray(10)
        val rc = locked {
            swe_houses(jdUt, SweConst.SEFLG_SIDEREAL, lat, lon, houseCode, cusps, ascmc)
        }
        require(rc >= 0) { "swe_houses failed for jd=$jdUt lat=$lat lon=$lon" }
        return ascmc[SweConst.SE_ASC]  // SE_ASC == 0
    }

    override fun bodySidereal(jdUt: Double, body: Body): BodyPosition {
        val xx = DoubleArray(6)
        val serr = StringBuffer()
        val rc = locked { swe_calc(tt(jdUt), ipl(body), calcFlags, xx, serr) }
        require(rc >= 0) { "swe_calc failed for ${body.displayName}: $serr" }
        return BodyPosition(longitude = xx[0], speed = xx[3])
    }

    override fun riseSet(
        jdUtFrom: Double,
        body: Body,
        lat: Double,
        lon: Double,
        event: RiseSet,
        mode: RiseSetMode,
    ): Double? {
        val eventFlag = when (event) {
            RiseSet.RISE -> SweConst.SE_CALC_RISE
            RiseSet.SET -> SweConst.SE_CALC_SET
        }
        val modeFlags = when (mode) {
            RiseSetMode.UPPER_LIMB_REFRACTED -> 0
            RiseSetMode.CENTRE_UNREFRACTED -> SweConst.SE_BIT_DISC_CENTER or SweConst.SE_BIT_NO_REFRACTION
        }
        val tret = DblObj()
        val serr = StringBuffer()
        val rc = locked {
            swe_rise_trans(
                jdUtFrom, ipl(body), null, SweConst.SEFLG_MOSEPH, eventFlag or modeFlags,
                doubleArrayOf(lon, lat, 0.0), 0.0, 0.0, tret, serr,
            )
        }
        require(rc != SweConst.ERR) { "swe_rise_trans failed for ${body.displayName}: $serr" }
        return if (rc == 0) tret.`val` else null
    }

    override fun nextEclipse(jdUtFrom: Double, kind: EclipseKind, lat: Double, lon: Double): Eclipse {
        val tret = DoubleArray(10)
        val serr = StringBuffer()
        val flag = SweConst.SEFLG_MOSEPH
        val geo = doubleArrayOf(lon, lat, 0.0)
        return locked {
            val rc = when (kind) {
                EclipseKind.SOLAR -> swe_sol_eclipse_when_glob(jdUtFrom, flag, 0, tret, 0, serr)
                EclipseKind.LUNAR -> swe_lun_eclipse_when(jdUtFrom, flag, 0, tret, 0, serr)
            }
            require(rc != SweConst.ERR) { "eclipse search failed: $serr" }
            val max = tret[0] + SweDate.getDeltaT(tret[0]) - (DeltaT.days(tret[0]) ?: SweDate.getDeltaT(tret[0]))
            val local = DoubleArray(10)
            val attr = DoubleArray(20)
            val lrc = when (kind) {
                EclipseKind.SOLAR -> swe_sol_eclipse_when_loc(max - 1.0, flag, geo, local, attr, 0, serr)
                EclipseKind.LUNAR -> swe_lun_eclipse_when_loc(max - 1.0, flag, geo, local, attr, 0, serr)
            }
            require(lrc != SweConst.ERR) { "local eclipse search failed: $serr" }
            val type = when {
                rc and SweConst.SE_ECL_TOTAL != 0 -> EclipseType.TOTAL
                rc and SweConst.SE_ECL_ANNULAR_TOTAL != 0 -> EclipseType.HYBRID
                rc and SweConst.SE_ECL_ANNULAR != 0 -> EclipseType.ANNULAR
                rc and SweConst.SE_ECL_PARTIAL != 0 -> EclipseType.PARTIAL
                else -> EclipseType.PENUMBRAL
            }
            Eclipse(kind, max, type, kotlin.math.abs(local[0] - max) < 1.0)
        }
    }

    private fun tt(jdUt: Double): Double = jdUt + (DeltaT.days(jdUt) ?: SweDate.getDeltaT(jdUt))

    private inline fun <T> locked(block: SwissEph.() -> T): T = synchronized(LOCK) { swe.block() }

    private companion object {
        val LOCK = Any()

        fun sidMode(a: Ayanamsa): Int = when (a) {
            Ayanamsa.LAHIRI -> SweConst.SE_SIDM_LAHIRI
            Ayanamsa.RAMAN -> SweConst.SE_SIDM_RAMAN
            Ayanamsa.KP -> SweConst.SE_SIDM_KRISHNAMURTI
        }
    }
}
