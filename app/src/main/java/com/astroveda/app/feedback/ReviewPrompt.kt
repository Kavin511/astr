package com.astroveda.app.feedback

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingAccess
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.StreakStore
import com.astroveda.app.data.ValueMoments
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** When the Play in-app review may be requested. */
internal object ReviewEligibility {
    const val MIN_STREAK_DAYS = 3
    const val MIN_DAYS_BETWEEN_ASKS = 90L
    const val MIN_DAYS_BETWEEN_PDF_ASKS = 30L
    const val NEVER = Long.MIN_VALUE

    /**
     * Right after a Kundli PDF is saved or shared, at most once per
     * [MIN_DAYS_BETWEEN_PDF_ASKS] days since the last ask of any kind, and never
     * in a session where the paywall was dismissed or an error shown.
     */
    fun isEligibleAfterPdf(
        lastAskedAtMillis: Long,
        nowMillis: Long,
        paywallDismissedThisSession: Boolean,
        errorThisSession: Boolean,
    ): Boolean =
        !paywallDismissedThisSession &&
            !errorThisSession &&
            (lastAskedAtMillis == NEVER ||
                nowMillis - lastAskedAtMillis >= TimeUnit.DAYS.toMillis(MIN_DAYS_BETWEEN_PDF_ASKS))

    /**
     * Right after a full (not preview) reading, for a user on a streak of at
     * least [MIN_STREAK_DAYS] days who has read in more than one app session
     * ([readingSessions]), at most once per [MIN_DAYS_BETWEEN_ASKS] days, and
     * never in a session where the paywall was dismissed or an error shown.
     */
    fun isEligible(
        streakDays: Int,
        readingSessions: Int,
        lastAskedAtMillis: Long,
        nowMillis: Long,
        preview: Boolean,
        paywallDismissedThisSession: Boolean,
        errorThisSession: Boolean,
    ): Boolean =
        streakDays >= MIN_STREAK_DAYS &&
            readingSessions > 1 &&
            !preview &&
            !paywallDismissedThisSession &&
            !errorThisSession &&
            (lastAskedAtMillis == NEVER ||
                nowMillis - lastAskedAtMillis >= TimeUnit.DAYS.toMillis(MIN_DAYS_BETWEEN_ASKS))
}

/** Asks Google Play for its in-app review sheet at a [ValueMoments] reading view or Kundli PDF. */
object ReviewPrompt : ValueMoments.Listener {
    private const val TAG = "ReviewPrompt"
    private const val PREFS = "review_prompt"
    private const val KEY_LAST_ASKED = "last_asked_at"
    private const val KEY_READING_SESSIONS = "reading_sessions"

    private var prefs: SharedPreferences? = null
    private var sessionCounted = false
    private var paywallDismissed = false
    private var errorShown = false
    private var request: Job? = null

    /** Call once from Application.onCreate. */
    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        ValueMoments.addListener(this)
    }

    override fun onReadingViewed(activity: Activity, topicId: String) {
        val p = prefs ?: return
        val owner = activity as? LifecycleOwner ?: return
        val topic = ReadingTopic.entries.firstOrNull { it.id == topicId } ?: return
        if (!sessionCounted) {
            sessionCounted = true
            p.edit().putInt(KEY_READING_SESSIONS, p.getInt(KEY_READING_SESSIONS, 0) + 1).apply()
        }
        if (request?.isActive == true) return
        val now = System.currentTimeMillis()
        val eligible = ReviewEligibility.isEligible(
            streakDays = StreakStore.current,
            readingSessions = p.getInt(KEY_READING_SESSIONS, 0),
            lastAskedAtMillis = p.getLong(KEY_LAST_ASKED, ReviewEligibility.NEVER),
            nowMillis = now,
            preview = ReadingAccess.isPreview(topic, PremiumStore.isPremium.value),
            paywallDismissedThisSession = paywallDismissed,
            errorThisSession = errorShown,
        )
        if (!eligible) return
        request = owner.lifecycleScope.launch { ask(activity, p, now) }
    }

    override fun onKundliPdfDelivered(activity: Activity, shared: Boolean) {
        val p = prefs ?: return
        val owner = activity as? LifecycleOwner ?: return
        if (request?.isActive == true) return
        val now = System.currentTimeMillis()
        val eligible = ReviewEligibility.isEligibleAfterPdf(
            lastAskedAtMillis = p.getLong(KEY_LAST_ASKED, ReviewEligibility.NEVER),
            nowMillis = now,
            paywallDismissedThisSession = paywallDismissed,
            errorThisSession = errorShown,
        )
        if (!eligible) return
        request = owner.lifecycleScope.launch {
            if (shared) owner.lifecycle.awaitPauseAndResume()
            ask(activity, p, now)
        }
    }

    private suspend fun ask(activity: Activity, p: SharedPreferences, now: Long) {
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            val info = manager.requestReview()
            p.edit().putLong(KEY_LAST_ASKED, now).apply()
            Analytics.log(Analytics.Event.REVIEW_PROMPT)
            manager.launchReview(activity, info)
        }.onFailure { Log.w(TAG, "in-app review unavailable", it) }
    }

    /** Suspends until the user has left for another screen, such as the share sheet, and come back. */
    private suspend fun Lifecycle.awaitPauseAndResume() = suspendCancellableCoroutine<Unit> { continuation ->
        var paused = false
        val observer = object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                if (event == Lifecycle.Event.ON_PAUSE) {
                    paused = true
                } else if (event == Lifecycle.Event.ON_RESUME && paused) {
                    removeObserver(this)
                    continuation.resume(Unit)
                }
            }
        }
        addObserver(observer)
        continuation.invokeOnCancellation { removeObserver(observer) }
    }

    override fun onPaywallDismissed() {
        paywallDismissed = true
    }

    override fun onErrorShown() {
        errorShown = true
    }
}
