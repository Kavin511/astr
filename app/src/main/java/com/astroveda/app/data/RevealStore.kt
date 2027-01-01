package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Drives the one-time cosmic-profile reveal. [pending] asks the UI to show the
 * reveal overlay now; [shown] is persisted so it never auto-repeats. Both are
 * StateFlows, so they may be written from any thread (the Readings onboarding
 * saves the profile on a background dispatcher). Call [init] once at startup.
 */
object RevealStore {
    private const val PREFS = "reveal"
    private const val KEY_SHOWN = "shown"
    private const val KEY_OFFER_SHOWN = "offer_shown"

    private var prefs: SharedPreferences? = null

    private val _shown = MutableStateFlow(false)
    val shown: StateFlow<Boolean> = _shown.asStateFlow()

    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    /** Whether the one-time Premium offer after the first reveal was already shown. */
    var offerShown: Boolean = false
        private set

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _shown.value = p.getBoolean(KEY_SHOWN, false)
        offerShown = p.getBoolean(KEY_OFFER_SHOWN, false)
    }

    fun markOfferShown() {
        offerShown = true
        prefs?.edit()?.putBoolean(KEY_OFFER_SHOWN, true)?.apply()
    }

    /** Called by [UserProfile.set]: queue the reveal unless it was already shown. */
    fun markPendingIfFirst() {
        if (!_shown.value) _pending.value = true
    }

    /** Queue the reveal on request (e.g. the Today card for users upgrading from 1.0). */
    fun requestReveal() {
        _pending.value = true
    }

    /** The reveal was seen and closed: never auto-show it again. */
    fun markShown() {
        _shown.value = true
        _pending.value = false
        prefs?.edit()?.putBoolean(KEY_SHOWN, true)?.apply()
    }
}
