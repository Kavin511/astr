package com.astroveda.app.feedback

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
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
import kotlinx.coroutines.launch

/** When the Play in-app review may be requested. */
internal object ReviewEligibility {
    const val MIN_STREAK_DAYS = 3
    const val MIN_DAYS_BETWEEN_ASKS = 90L
    const val NEVER = Long.MIN_VALUE

    /**
     * Right after a full (not preview) reading, for a user on a streak of at
     * least [MIN_STREAK_DAYS] days, outside their first app launch, and at
     * most once per [MIN_DAYS_BETWEEN_ASKS] days.
     */
    fun isEligible(
        streakDays: Int,
        launches: Int,
        lastAskedAtMillis: Long,
        nowMillis: Long,
        preview: Boolean,
    ): Boolean =
        streakDays >= MIN_STREAK_DAYS &&
            launches > 1 &&
            !preview &&
            (lastAskedAtMillis == NEVER ||
                nowMillis - lastAskedAtMillis >= TimeUnit.DAYS.toMillis(MIN_DAYS_BETWEEN_ASKS))
}

/** Asks Google Play for its in-app review sheet at a [ValueMoments] reading view. */
object ReviewPrompt : ValueMoments.Listener {
    private const val TAG = "ReviewPrompt"
    private const val PREFS = "review_prompt"
    private const val KEY_LAST_ASKED = "last_asked_at"
    private const val KEY_LAUNCHES = "launches"

    private var prefs: SharedPreferences? = null
    private var launches = 0

    /** Call once from Application.onCreate; counts this launch and starts listening. */
    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        launches = p.getInt(KEY_LAUNCHES, 0) + 1
        p.edit().putInt(KEY_LAUNCHES, launches).apply()
        ValueMoments.addListener(this)
    }

    override fun onReadingViewed(activity: Activity, topicId: String) {
        val p = prefs ?: return
        val owner = activity as? LifecycleOwner ?: return
        val topic = ReadingTopic.entries.firstOrNull { it.id == topicId } ?: return
        val now = System.currentTimeMillis()
        val eligible = ReviewEligibility.isEligible(
            streakDays = StreakStore.current,
            launches = launches,
            lastAskedAtMillis = p.getLong(KEY_LAST_ASKED, ReviewEligibility.NEVER),
            nowMillis = now,
            preview = ReadingAccess.isPreview(topic, PremiumStore.isPremium.value),
        )
        if (!eligible) return
        p.edit().putLong(KEY_LAST_ASKED, now).apply()
        Analytics.log(Analytics.Event.REVIEW_PROMPT)
        val manager = ReviewManagerFactory.create(activity)
        owner.lifecycleScope.launch {
            runCatching { manager.launchReview(activity, manager.requestReview()) }
                .onFailure { Log.w(TAG, "in-app review unavailable", it) }
        }
    }
}
