package com.astroveda.app.data.ask

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.ZoneId

/** Stored allowance state: answers used on [epochDay], and the latest clock reading seen. */
data class AllowanceState(val epochDay: Long, val used: Int, val lastSeenMillis: Long)

/**
 * Pure daily-allowance rules. The day comes from the later of the clock and the last time
 * seen, so setting the phone's date back does not refill the allowance.
 */
internal object AllowanceLogic {

    fun effectiveDay(state: AllowanceState, nowMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(maxOf(nowMillis, state.lastSeenMillis)).atZone(zone).toLocalDate().toEpochDay()

    fun usedToday(state: AllowanceState, nowMillis: Long, zone: ZoneId): Int =
        if (effectiveDay(state, nowMillis, zone) == state.epochDay) state.used else 0

    fun remaining(state: AllowanceState, nowMillis: Long, zone: ZoneId, limit: Int): Int =
        (limit - usedToday(state, nowMillis, zone)).coerceAtLeast(0)

    /** State after one answer arrived at [nowMillis]. */
    fun recordAnswer(state: AllowanceState, nowMillis: Long, zone: ZoneId): AllowanceState {
        val day = effectiveDay(state, nowMillis, zone)
        val used = if (day == state.epochDay) state.used + 1 else 1
        return AllowanceState(day, used, maxOf(nowMillis, state.lastSeenMillis))
    }
}

/** Device-local daily answer count. Only answers that arrive are counted. */
object AskAllowance {
    private const val PREFS = "ask_allowance"
    private const val KEY_DAY = "day"
    private const val KEY_USED = "used"
    private const val KEY_SEEN = "seen"

    private var prefs: SharedPreferences? = null
    private var state = AllowanceState(Long.MIN_VALUE, 0, 0L)

    /** Bumps on every change so Compose readers recompose. */
    var version by mutableIntStateOf(0)
        private set

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        state = AllowanceState(p.getLong(KEY_DAY, Long.MIN_VALUE), p.getInt(KEY_USED, 0), p.getLong(KEY_SEEN, 0L))
    }

    fun remaining(limit: Int, nowMillis: Long = System.currentTimeMillis()): Int =
        AllowanceLogic.remaining(state, nowMillis, ZoneId.systemDefault(), limit)

    fun recordAnswer(nowMillis: Long = System.currentTimeMillis()) {
        state = AllowanceLogic.recordAnswer(state, nowMillis, ZoneId.systemDefault())
        prefs?.edit()
            ?.putLong(KEY_DAY, state.epochDay)
            ?.putInt(KEY_USED, state.used)
            ?.putLong(KEY_SEEN, state.lastSeenMillis)
            ?.apply()
        version++
    }
}
