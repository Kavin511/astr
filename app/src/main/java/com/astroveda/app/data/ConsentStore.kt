package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Persists and exposes the user's first-run data-processing consent as a
 * Compose-observable boolean. Mirrors the [AstroSettings] pattern: a single
 * SharedPreferences file, a backing [mutableStateOf], and an [init] call at
 * app startup.
 *
 * **Integration:**
 * 1. Call [init] once in `AstrApp.onCreate()` (same place [AstroSettings.init]
 *    is called).
 * 2. In the top-level UI (e.g. `MainNavigation` or `MainActivity`), branch on
 *    [hasConsented]:
 *    ```kotlin
 *    if (!ConsentStore.hasConsented) {
 *        ConsentScreen(onAgree = { /* navigation continues automatically */ })
 *    } else {
 *        // normal app nav graph
 *    }
 *    ```
 *
 * **Re-prompting on policy changes:** increment [CONSENT_VERSION]. When the
 * stored version is older than [CONSENT_VERSION] the flag is reset to `false`
 * and the consent screen is shown again on next launch.
 */
object ConsentStore {

    /**
     * Bump this integer whenever the privacy policy changes materially (new
     * data collected, new third-party processor, etc.). Users who consented
     * under an earlier version will be shown the consent screen again.
     */
    const val CONSENT_VERSION = 1

    private const val PREFS = "consent"
    private const val KEY_GRANTED = "granted"
    private const val KEY_VERSION = "version"
    private const val KEY_ANALYTICS = "analytics"

    private var prefs: SharedPreferences? = null

    private var consentState by mutableStateOf(false)
    private var analyticsState by mutableStateOf(false)

    /**
     * Optional hook fired when consent is granted, wired in `AstrApp` to toggle
     * Firebase Analytics/Crashlytics collection. Kept as a plain callback so
     * this store carries no Firebase dependency (keeps it unit-testable).
     */
    var onConsentChanged: ((Boolean) -> Unit)? = null

    /**
     * `true` once the user has tapped "Agree & continue" on [ConsentScreen]
     * for the current [CONSENT_VERSION]. Backed by [mutableStateOf] so any
     * composable that reads it will recompose automatically when it changes.
     */
    val hasConsented: Boolean
        get() = consentState

    /**
     * Whether the user allows Analytics + Crashlytics collection. Separate from
     * [hasConsented] (the 18+/data-processing acknowledgement) so a user can
     * stay in the app while opting out of telemetry. Defaults to the same
     * value as [hasConsented] on first run so existing consented installs keep
     * sending metrics unless the user explicitly turns the Settings switch off.
     */
    val analyticsEnabled: Boolean
        get() = analyticsState

    /**
     * Load the persisted consent flag. Call this once in `Application.onCreate`
     * before the first composition. Safe to call multiple times — subsequent
     * calls are no-ops (the prefs reference is already set).
     */
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p

        val storedVersion = p.getInt(KEY_VERSION, 0)
        val storedGranted = p.getBoolean(KEY_GRANTED, false)

        // Re-prompt the user if the policy has been updated since they last consented.
        consentState = storedGranted && storedVersion >= CONSENT_VERSION
        // Existing consented installs keep analytics on by default; the toggle
        // defaults to the current consent state so a fresh install opts in only
        // after the user accepts the first-run consent.
        analyticsState = p.getBoolean(KEY_ANALYTICS, consentState)
    }

    /**
     * Record that the user has agreed to the current version of the privacy
     * policy. Persists immediately so the consent survives process death.
     * Called by [com.astroveda.app.ui.consent.ConsentScreen] when the user
     * taps "Agree & continue".
     */
    fun grant() {
        consentState = true
        // First-run consent opts the user into telemetry by default; the
        // Settings switch is the opt-out.
        if (prefs?.contains(KEY_ANALYTICS) != true) analyticsState = true
        prefs?.edit()
            ?.putBoolean(KEY_GRANTED, true)
            ?.putInt(KEY_VERSION, CONSENT_VERSION)
            ?.putBoolean(KEY_ANALYTICS, analyticsState)
            ?.apply()
        onConsentChanged?.invoke(analyticsState)
    }

    /**
     * Toggle Analytics + Crashlytics collection without touching the primary
     * data-processing consent. Called from the Settings "Share usage & crash
     * reports" switch. Persists so the choice survives restarts.
     */
    fun setAnalyticsEnabled(enabled: Boolean) {
        analyticsState = enabled
        prefs?.edit()?.putBoolean(KEY_ANALYTICS, enabled)?.apply()
        onConsentChanged?.invoke(enabled)
    }
}
