package com.astroveda.app.data

/**
 * Debug-only fallback for the AI **chat** when Firebase AI Logic is not reachable
 * (e.g. the App Check debug token isn't registered). Lets the chat UX — streaming,
 * typing indicator, auto-scroll, metering — be exercised on a device without a
 * live Gemini backend. NEVER used in release builds (callers gate on
 * [BuildConfig.DEBUG]).
 *
 * Readings/predictions do NOT use this — they come from the deterministic
 * on-device [com.astroveda.core.VedicInterpreter].
 */
object MockAstroContent {

    /** A short, plausible chat reply. [hasChart] tailors whether we lean on the chart. */
    fun chatReply(userMessage: String, hasChart: Boolean): String {
        val lead = if (hasChart) "Looking at your chart, " else "Thanks for sharing that — "
        return lead + "here's how I'd see it: the energy around your question favours patience and " +
            "an honest look at what you truly want. Focus on what's in your control this week, and " +
            "let the rest unfold gently. (Preview reply — the live AI astrologer connects once " +
            "Firebase is set up.)"
    }
}
