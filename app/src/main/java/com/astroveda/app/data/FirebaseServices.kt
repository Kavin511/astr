package com.astroveda.app.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

/**
 * Single entry point for the "supporting" Firebase services — Analytics,
 * Crashlytics, Remote Config, and Cloud Firestore. Kept separate from
 * [AuthManager] (Auth) and the App Check wiring in `AstrApp`.
 *
 * Two invariants:
 *  1. **No-op until Firebase is configured.** Every accessor is guarded on
 *     [FirebaseApp] being present, so the app still runs before
 *     `google-services.json` is dropped in (mirrors the App Check guard).
 *  2. **Collection is off until consent.** Analytics + Crashlytics default to
 *     disabled via manifest meta-data; [applyConsent] flips them on only after
 *     the user accepts the first-run privacy consent, and back off if revoked.
 *     This keeps the app aligned with its consent gate and Play Data Safety.
 */
object FirebaseServices {

    private const val TAG = "FirebaseServices"

    // --- Remote Config keys (server-tunable without an app update) -----------
    /** Gemini model id used by the chat client. */
    const val RC_GEMINI_MODEL = "gemini_model"
    /** Master kill-switch for the paywall / metering. */
    const val RC_PAYWALL_ENABLED = "paywall_enabled"
    /** Free minutes granted to new users before metering kicks in. */
    const val RC_FREE_MINUTES = "free_minutes"
    /** Comma-separated Firebase UIDs that get Pushya Premium without a purchase (Play reviewer). */
    const val RC_PREMIUM_GRANT_UIDS = "premium_grant_uids"

    /** Invoked after Remote Config values are activated. */
    var onConfigActivated: (() -> Unit)? = null

    private val defaults: Map<String, Any> = mapOf(
        // Fall back to the chat client's compiled-in model so Remote Config only
        // ever *overrides* it — the two never silently disagree.
        RC_GEMINI_MODEL to GeminiChatClient.DEFAULT_MODEL,
        RC_PAYWALL_ENABLED to true,
        RC_FREE_MINUTES to 5L,
        RC_PREMIUM_GRANT_UIDS to "",
    )

    private var appContext: Context? = null
    private val configured: Boolean
        get() = appContext?.let { FirebaseApp.getApps(it).isNotEmpty() } ?: false

    /**
     * Call once from `AstrApp.onCreate()` after the stores are initialised.
     * Applies the current consent state and seeds Remote Config.
     */
    fun init(context: Context, consentGranted: Boolean) {
        appContext = context.applicationContext
        if (!configured) return
        applyConsent(consentGranted)
        initRemoteConfig()
    }

    /**
     * Enable or disable Analytics + Crashlytics collection to match the user's
     * privacy consent. Called from [init] at startup and from
     * [ConsentStore.grant] the moment consent is given. Safe to call before
     * Firebase is configured (no-op).
     */
    fun applyConsent(granted: Boolean) {
        val ctx = appContext ?: return
        if (!configured) return
        runCatching {
            FirebaseAnalytics.getInstance(ctx).setAnalyticsCollectionEnabled(granted)
            FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = granted
        }.onFailure { Log.w(TAG, "applyConsent failed", it) }
    }

    /** Fetch-and-activate Remote Config with local defaults as the fallback. */
    private fun initRemoteConfig() {
        runCatching {
            val rc = FirebaseRemoteConfig.getInstance()
            rc.setConfigSettingsAsync(
                FirebaseRemoteConfigSettings.Builder()
                    // Poll at most hourly in production to respect quotas.
                    .setMinimumFetchIntervalInSeconds(3600)
                    .build()
            )
            rc.setDefaultsAsync(defaults)
            rc.fetchAndActivate().addOnCompleteListener { onConfigActivated?.invoke() }
        }.onFailure { Log.w(TAG, "Remote Config init failed", it) }
    }

    /** Current Gemini model id, overridable via Remote Config. */
    fun geminiModel(): String =
        remoteString(RC_GEMINI_MODEL, defaults[RC_GEMINI_MODEL] as String)

    fun premiumGrantList(): String = remoteString(RC_PREMIUM_GRANT_UIDS, "")

    private fun remoteString(key: String, fallback: String): String {
        if (!configured) return fallback
        return runCatching {
            FirebaseRemoteConfig.getInstance().getString(key).ifEmpty { fallback }
        }.getOrDefault(fallback)
    }

    /**
     * Cloud Firestore handle (e.g. server-authoritative wallet / cross-device
     * profile sync). Returns null until Firebase is configured, so callers must
     * null-check. Security rules restrict each user to their own `/users/{uid}`.
     */
    fun firestore(): FirebaseFirestore? =
        if (configured) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null
}
