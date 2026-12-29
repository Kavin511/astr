package com.astroveda.app.data

import android.app.Activity
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Moments when the user just got value from the app, or just hit a setback.
 * Screens report them; features that should only interrupt at the right
 * moment (the in-app review prompt, the notification soft-ask) listen. Report
 * on the main thread.
 */
object ValueMoments {

    interface Listener {
        fun onReadingViewed(activity: Activity, topicId: String) {}
        fun onRevealCompleted(activity: Activity) {}
        fun onKundliPdfDelivered(activity: Activity, shared: Boolean) {}
        fun onPaywallDismissed() {}
        fun onErrorShown() {}
    }

    private val listeners = CopyOnWriteArrayList<Listener>()

    fun addListener(listener: Listener) {
        listeners.addIfAbsent(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    /** A reading ([ReadingTopic.id]) finished loading and is on screen. */
    fun readingViewed(activity: Activity, topicId: String) {
        listeners.forEach { it.onReadingViewed(activity, topicId) }
    }

    /** The cosmic-profile reveal was completed. */
    fun revealCompleted(activity: Activity) {
        listeners.forEach { it.onRevealCompleted(activity) }
    }

    /** The Kundli PDF was saved, or handed to the share sheet when [shared]. */
    fun kundliPdfDelivered(activity: Activity, shared: Boolean) {
        listeners.forEach { it.onKundliPdfDelivered(activity, shared) }
    }

    /** The paywall closed while the user is still not premium. */
    fun paywallDismissed() {
        listeners.forEach { it.onPaywallDismissed() }
    }

    /** An error message was shown to the user. */
    fun errorShown() {
        listeners.forEach { it.onErrorShown() }
    }
}
