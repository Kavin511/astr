package com.astroveda.app.data

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Funnel analytics. [log] is a no-op unless Firebase is configured, the user
 * has given first-run consent and the analytics switch is on. Params must
 * never carry PII, birth data or free text — only the enum-like values listed
 * per event in the 1.1 plan (§9).
 */
object Analytics {

    object Event {
        const val ONBOARDING_COMPLETE = "onboarding_complete"
        const val TODAY_VIEW = "today_view"
        const val REVEAL_VIEW = "reveal_view"
        const val REVEAL_SHARE = "reveal_share"
        const val READING_OPEN = "reading_open"
        const val PAYWALL_VIEW = "paywall_view"
        const val PLAN_SELECT = "plan_select"
        const val PURCHASE_RESULT = "purchase_result"
        const val PDF_EXPORT = "pdf_export"
        const val SHARE_CARD = "share_card"
        const val SHARE_TODAY = "share_today"
        const val REVIEW_PROMPT = "review_prompt"
        const val FEEDBACK_OPEN = "feedback_open"
        const val ASK_OPEN = "ask_open"
        const val ASK_ANSWER = "ask_answer"
        const val ASK_LIMIT_HIT = "ask_limit_hit"
        const val ASK_RATE = "ask_rate"
        const val ASK_REPORT = "ask_report"
        const val GOAL_ADD = "goal_add"
        const val GOAL_DONE = "goal_done"
        const val BEST_DAY_EXPORT = "best_day_export"
        const val PLANNER_PAYWALL_VIEW = "planner_paywall_view"
    }

    private const val TAG = "Analytics"

    private var appContext: Context? = null

    /** Call once from Application.onCreate. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** Log [event] with String, Boolean or numeric [params]. */
    fun log(event: String, params: Map<String, Any> = emptyMap()) {
        val ctx = appContext ?: return
        if (!ConsentStore.hasConsented || !ConsentStore.analyticsEnabled) return
        if (FirebaseApp.getApps(ctx).isEmpty()) return
        val bundle = Bundle()
        params.forEach { (key, value) ->
            when (value) {
                is Int -> bundle.putLong(key, value.toLong())
                is Long -> bundle.putLong(key, value)
                is Float -> bundle.putDouble(key, value.toDouble())
                is Double -> bundle.putDouble(key, value)
                else -> bundle.putString(key, value.toString())
            }
        }
        runCatching { FirebaseAnalytics.getInstance(ctx).logEvent(event, bundle) }
            .onFailure { Log.w(TAG, "logEvent($event) failed", it) }
    }
}
