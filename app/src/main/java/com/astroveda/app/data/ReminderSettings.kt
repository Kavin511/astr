package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * User preferences for the daily-horoscope reminder: whether it's on and at what
 * local time. Compose-observable (same pattern as [AstroSettings] / [Wallet]) so
 * the Settings UI reflects changes live. Backed by SharedPreferences; call [init]
 * once at startup (see AstrApp). Callers should re-apply the WorkManager schedule
 * (DailyReminder.apply) after any change.
 */
object ReminderSettings {
    private const val PREFS = "reminder"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_PERMISSION_ASKED = "permission_asked"

    private const val DEFAULT_HOUR = 9
    private const val DEFAULT_MINUTE = 0

    private var prefs: SharedPreferences? = null
    private var enabledState by mutableStateOf(true)
    private var hourState by mutableStateOf(DEFAULT_HOUR)
    private var minuteState by mutableStateOf(DEFAULT_MINUTE)
    private var permissionAskedState by mutableStateOf(false)

    /** Whether the daily reminder is on. */
    var enabled: Boolean
        get() = enabledState
        set(value) {
            enabledState = value
            prefs?.edit()?.putBoolean(KEY_ENABLED, value)?.apply()
        }

    /** Reminder hour (0..23) in the device's local time. */
    val hour: Int get() = hourState

    /** Reminder minute (0..59). */
    val minute: Int get() = minuteState

    /** Whether the POST_NOTIFICATIONS runtime prompt has ever been shown. */
    var permissionAsked: Boolean
        get() = permissionAskedState
        set(value) {
            permissionAskedState = value
            prefs?.edit()?.putBoolean(KEY_PERMISSION_ASKED, value)?.apply()
        }

    /** Set the reminder time together (persisted atomically). */
    fun setTime(hour: Int, minute: Int) {
        hourState = hour.coerceIn(0, 23)
        minuteState = minute.coerceIn(0, 59)
        prefs?.edit()
            ?.putInt(KEY_HOUR, hourState)
            ?.putInt(KEY_MINUTE, minuteState)
            ?.apply()
    }

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        enabledState = p.getBoolean(KEY_ENABLED, true)
        hourState = p.getInt(KEY_HOUR, DEFAULT_HOUR)
        minuteState = p.getInt(KEY_MINUTE, DEFAULT_MINUTE)
        permissionAskedState = p.getBoolean(KEY_PERMISSION_ASKED, false)
    }
}
