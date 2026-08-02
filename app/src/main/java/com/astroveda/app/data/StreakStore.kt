package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/**
 * Pure streak-transition logic, separated from Android/prefs plumbing so it is
 * unit-testable on the JVM.
 */
internal object StreakLogic {
    const val UNSET = Long.MIN_VALUE

    /** New streak value after a visit on [today], given the prior state. */
    fun onVisit(lastEpochDay: Long, current: Int, today: Long): Int = when {
        lastEpochDay == today -> current            // already counted today
        lastEpochDay == today - 1 -> current + 1     // consecutive day
        else -> 1                                    // gap or first ever
    }

    /** True when a stored streak has lapsed (last read before yesterday). */
    fun hasLapsed(lastEpochDay: Long, today: Long): Boolean =
        lastEpochDay != UNSET && lastEpochDay < today - 1
}

/**
 * Tracks the user's daily-horoscope reading streak — the core retention hook.
 * A "visit" is recorded when today's horoscope is opened. Reading on consecutive
 * calendar days grows the streak; a skipped day resets it to 1 on the next read.
 *
 * Compose-observable (same pattern as [AstroSettings] / [Wallet]) so the Home
 * card reflects changes instantly. Backed by SharedPreferences; [init] once at
 * startup (see AstrApp).
 */
object StreakStore {
    private const val PREFS = "streak"
    private const val KEY_CURRENT = "current"
    private const val KEY_BEST = "best"
    private const val KEY_LAST = "last_epoch_day"

    private var prefs: SharedPreferences? = null
    private var currentState by mutableStateOf(0)
    private var bestState by mutableStateOf(0)
    private var lastEpochDay = Long.MIN_VALUE

    /** Current consecutive-day streak (0 if today isn't read and yesterday lapsed). */
    val current: Int get() = currentState

    /** Best streak ever reached. */
    val best: Int get() = bestState

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        lastEpochDay = p.getLong(KEY_LAST, StreakLogic.UNSET)
        currentState = p.getInt(KEY_CURRENT, 0)
        bestState = p.getInt(KEY_BEST, 0)
        // If the last read was before yesterday, the streak has lapsed — show 0
        // until the user reads again today (the stored value is left intact so
        // [recordVisitToday] can still tell yesterday from earlier).
        if (StreakLogic.hasLapsed(lastEpochDay, LocalDate.now().toEpochDay())) {
            currentState = 0
        }
    }

    /**
     * Record that today's horoscope was opened. Idempotent within a calendar day.
     * Consecutive day → streak + 1; a gap → streak resets to 1.
     */
    fun recordVisitToday() {
        val p = prefs ?: return
        val today = LocalDate.now().toEpochDay()
        if (lastEpochDay == today) return  // already counted today
        currentState = StreakLogic.onVisit(lastEpochDay, currentState, today)
        lastEpochDay = today
        if (currentState > bestState) bestState = currentState
        p.edit()
            .putInt(KEY_CURRENT, currentState)
            .putInt(KEY_BEST, bestState)
            .putLong(KEY_LAST, lastEpochDay)
            .apply()
    }
}
