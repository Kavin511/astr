package com.astroveda.app.data

import android.content.Context
import com.astroveda.app.BuildConfig
import com.astroveda.app.data.ask.AskClient
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.FirebaseAnalytics.ConsentStatus
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType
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
    /** Ask Pushya kill switch. */
    const val RC_ASK_ENABLED = "ask_enabled"
    /** Ask Pushya answers per day for free users. */
    const val RC_ASK_FREE_DAILY = "ask_free_daily"
    /** Ask Pushya answers per day for Premium users. */
    const val RC_ASK_PREMIUM_DAILY = "ask_premium_daily"
    /** Comma-separated Firebase UIDs that get Pushya Premium without a purchase (Play reviewer). */
    const val RC_PREMIUM_GRANT_UIDS = "premium_grant_uids"
    /** True puts the partner checklist on Match behind Premium. */
    const val RC_PARTNER_CHECKLIST_PREMIUM = "partner_checklist_premium"
    /** True puts the 10-porutham card on Match behind Premium. */
    const val RC_PORUTHAM_PREMIUM = "porutham_premium"
    /** True puts a best day's good hours in the planner behind Premium. */
    const val RC_GOOD_HOURS_PREMIUM = "good_hours_premium"
    /** True keeps every year of the life timeline but the current one (and every antardasha reading but the running one) behind Premium. */
    const val RC_TIMELINE_PREMIUM = "timeline_premium"

    /** Debug builds only: booleans here win over Remote Config, so a device suite can test both states. */
    private const val DEBUG_OVERRIDES = "rc_debug_overrides"

    /** Invoked after Remote Config values are activated. */
    var onConfigActivated: (() -> Unit)? = null

    private val defaults: Map<String, Any> = mapOf(
        // Fall back to the chat client's compiled-in model so Remote Config only
        // ever *overrides* it — the two never silently disagree.
        RC_GEMINI_MODEL to AskClient.DEFAULT_MODEL,
        RC_PAYWALL_ENABLED to true,
        RC_ASK_ENABLED to false,
        RC_ASK_FREE_DAILY to 3L,
        RC_ASK_PREMIUM_DAILY to 20L,
        RC_PREMIUM_GRANT_UIDS to "",
        RC_PARTNER_CHECKLIST_PREMIUM to false,
        RC_PORUTHAM_PREMIUM to false,
        RC_GOOD_HOURS_PREMIUM to false,
        RC_TIMELINE_PREMIUM to true,
    )

    private var appContext: Context? = null
    private var remoteConfigStarted: Boolean = false
    private val configured: Boolean
        get() = appContext?.let { FirebaseApp.getApps(it).isNotEmpty() } ?: false

    /**
     * Call once from `AstrApp.onCreate()` after the stores are initialised.
     * Applies the current analytics preference and starts Remote Config only
     * when first-run consent has already been granted — a fresh install waits
     * for [ensureRemoteConfigStarted] from the consent screen before any
     * network call to Firebase is made.
     */
    fun init(context: Context, consentGranted: Boolean, analyticsEnabled: Boolean) {
        appContext = context.applicationContext
        if (!configured) return
        applyConsent(consentGranted && analyticsEnabled)
        if (consentGranted) ensureRemoteConfigStarted()
    }

    /**
     * Enable or disable Analytics + Crashlytics collection, and Analytics
     * storage, to match the user's privacy consent. The advertising consent
     * types stay denied. Called from [init] at startup and from
     * [ConsentStore.grant] the moment consent is given. Safe to call before
     * Firebase is configured (no-op).
     */
    fun applyConsent(granted: Boolean) {
        val ctx = appContext ?: return
        if (!configured) return
        runCatching {
            FirebaseAnalytics.getInstance(ctx).run {
                setAnalyticsCollectionEnabled(granted)
                setConsent(
                    mapOf(
                        ConsentType.ANALYTICS_STORAGE to if (granted) ConsentStatus.GRANTED else ConsentStatus.DENIED,
                        ConsentType.AD_STORAGE to ConsentStatus.DENIED,
                        ConsentType.AD_USER_DATA to ConsentStatus.DENIED,
                        ConsentType.AD_PERSONALIZATION to ConsentStatus.DENIED,
                    )
                )
            }
            FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = granted
        }.onFailure { Log.w(TAG, "applyConsent failed", it) }
    }

    /**
     * Start the Remote Config fetch-and-activate exactly once per process.
     * Called from [init] when consent is already granted, and from
     * `AstrApp` the moment the user grants first-run consent — never before,
     * so a pre-consent install sends no Remote Config traffic.
     */
    fun ensureRemoteConfigStarted() {
        if (!configured || remoteConfigStarted) return
        remoteConfigStarted = true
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
        }.onFailure {
            remoteConfigStarted = false
            Log.w(TAG, "Remote Config init failed", it)
        }
    }

    /** Current Gemini model id, overridable via Remote Config. */
    fun geminiModel(): String =
        remoteString(RC_GEMINI_MODEL, defaults[RC_GEMINI_MODEL] as String)

    fun premiumGrantList(): String = remoteString(RC_PREMIUM_GRANT_UIDS, "")

    fun partnerChecklistPremium(): Boolean =
        remoteBoolean(RC_PARTNER_CHECKLIST_PREMIUM, defaults[RC_PARTNER_CHECKLIST_PREMIUM] as Boolean)

    fun poruthamPremium(): Boolean = remoteBoolean(RC_PORUTHAM_PREMIUM, defaults[RC_PORUTHAM_PREMIUM] as Boolean)

    fun timelinePremium(): Boolean = remoteBoolean(RC_TIMELINE_PREMIUM, defaults[RC_TIMELINE_PREMIUM] as Boolean)

    fun goodHoursPremium(): Boolean = remoteBoolean(RC_GOOD_HOURS_PREMIUM, defaults[RC_GOOD_HOURS_PREMIUM] as Boolean)

    fun askEnabled(): Boolean = remoteBoolean(RC_ASK_ENABLED, defaults[RC_ASK_ENABLED] as Boolean)

    fun askDailyLimit(premium: Boolean): Int =
        if (premium) remoteLong(RC_ASK_PREMIUM_DAILY, defaults[RC_ASK_PREMIUM_DAILY] as Long).toInt()
        else remoteLong(RC_ASK_FREE_DAILY, defaults[RC_ASK_FREE_DAILY] as Long).toInt()

    private fun remoteBoolean(key: String, fallback: Boolean): Boolean {
        if (BuildConfig.DEBUG) {
            appContext?.getSharedPreferences(DEBUG_OVERRIDES, Context.MODE_PRIVATE)
                ?.takeIf { it.contains(key) }
                ?.let { return it.getBoolean(key, fallback) }
        }
        if (!configured) return fallback
        return runCatching { FirebaseRemoteConfig.getInstance().getBoolean(key) }.getOrDefault(fallback)
    }

    private fun remoteLong(key: String, fallback: Long): Long {
        if (!configured) return fallback
        return runCatching { FirebaseRemoteConfig.getInstance().getLong(key) }.getOrDefault(fallback)
    }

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
