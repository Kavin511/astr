package com.astroveda.app.data

import com.astroveda.core.Chart
import com.astroveda.core.ChartInsights
import com.astroveda.core.VimshottariDasha
import java.time.Instant

/**
 * Debug-only fallback content generator.
 *
 * When Firebase AI Logic is not yet reachable (e.g. the App Check debug token
 * isn't registered), debug builds fall back to this so the entire readings/chat
 * UX — layout, TTS, language switching, caching, share — can be exercised on a
 * device without a live Gemini backend. It is NEVER used in release builds
 * (callers gate on [BuildConfig.DEBUG]); real users always get real AI prose.
 *
 * The text is genuinely grounded in the user's chart (it is built from the same
 * [ChartInsights] factors the real prompt uses), so it is representative enough
 * to judge look-and-feel, length, and readability.
 */
object MockAstroContent {

    /** A plausible, chart-grounded reading for [topic]. */
    fun reading(topic: ReadingTopic, chart: Chart): String {
        val asc = chart.ascendant.signEn
        val moon = chart.planets.firstOrNull { it.name == "Moon" }
        val moonSign = moon?.signEn ?: asc
        val nakshatra = moon?.nakshatra ?: chart.ascendant.nakshatra
        val dashaLord = runCatching {
            VimshottariDasha.compute(chart, Instant.now()).current?.maha?.lord
        }.getOrNull()

        val opener = when (topic.group) {
            ReadingGroup.HOROSCOPE -> "With $asc rising and the Moon in $moonSign, this is a time to move " +
                "with intention rather than haste."
            ReadingGroup.LIFE -> "Your $asc ascendant, coloured by ${article(moonSign)} $moonSign Moon " +
                "in $nakshatra, shapes how you meet this part of life."
            ReadingGroup.HIGHLIGHTS -> "Here is what this pattern means for you, in plain language, " +
                "grounded in your own chart."
        }

        val middle = buildString {
            append(topicBody(topic, asc, moonSign))
            if (dashaLord != null) {
                append(" You are currently in your $dashaLord period, which gently ")
                append(dashaFlavour(dashaLord))
                append(" the themes above.")
            }
        }

        val close = "Take one small, practical step today that honours this — the stars incline, " +
            "they do not compel."

        return listOf(opener, middle, close).joinToString("\n\n")
    }

    /** A short, plausible chat reply. [hasChart] tailors whether we lean on the chart. */
    fun chatReply(userMessage: String, hasChart: Boolean): String {
        val lead = if (hasChart) {
            "Looking at your chart, "
        } else {
            "Thanks for sharing that — "
        }
        return lead + "here's how I'd see it: the energy around your question favours patience and " +
            "an honest look at what you truly want. Focus on what's in your control this week, and " +
            "let the rest unfold gently. (Preview reply — the live AI astrologer connects once " +
            "Firebase is set up.)"
    }

    private fun topicBody(topic: ReadingTopic, asc: String, moonSign: String): String = when (topic) {
        ReadingTopic.TODAY -> "Today favours steady, considered action over impulse. Conversations may " +
            "open a door if you listen more than you speak."
        ReadingTopic.WEEK -> "This week rewards follow-through on something you have been putting off. " +
            "Mid-week brings a small but meaningful shift in momentum."
        ReadingTopic.MONTH -> "This month asks you to consolidate rather than expand. Tend to what you " +
            "have built; the ground you secure now supports later growth."
        ReadingTopic.YEAR -> "The year ahead carries themes of maturation and quiet strengthening. " +
            "Progress is real even when it is not loud."
        ReadingTopic.PERSONALITY -> "You tend to lead with a blend of $asc drive and $moonSign feeling — " +
            "capable of both resolve and warmth, though you may feel the pull between them."
        ReadingTopic.CAREER -> "Your working life is favoured when you pair ambition with patience. " +
            "You do best where your effort is visible and your judgement is trusted."
        ReadingTopic.LOVE -> "In love you seek both security and genuine understanding. You give deeply " +
            "when you feel safe, and you flourish with a partner who values steadiness."
        ReadingTopic.MARRIAGE -> "Partnership tends to bring balance to your life. Timing favours " +
            "commitments made thoughtfully rather than under pressure."
        ReadingTopic.WEALTH -> "Your relationship with money rewards discipline over speculation. " +
            "Wealth tends to build gradually through consistent, grounded choices."
        ReadingTopic.HEALTH -> "Your vitality responds well to rhythm — regular rest, movement, and meals. " +
            "Attend gently to stress before it settles in the body."
        ReadingTopic.FAMILY -> "Home and roots are a source of strength for you. Bonds deepen when you " +
            "show up consistently rather than grandly."
        ReadingTopic.EDUCATION -> "You learn best when curiosity leads. Your mind favours depth over " +
            "speed, and steady study serves you better than cramming."
        ReadingTopic.REMEDIES -> "Simple, sincere practices suit you: a few minutes of quiet each " +
            "morning, gratitude, and small acts of generosity to steady challenging energies."
        ReadingTopic.DASHA -> "Your current planetary chapter sets the backdrop for everything else — " +
            "it colours which efforts flow easily and which meet friction."
        ReadingTopic.SADE_SATI -> "Saturn's long transit, where relevant, is a teacher rather than a " +
            "punishment — it asks for maturity and rewards honest, patient work."
        ReadingTopic.MANGAL_DOSHA -> "Mars in your chart lends drive and courage. Where it creates " +
            "friction in relationships, awareness and patience soften it considerably."
    }

    private fun article(word: String): String =
        if (word.firstOrNull()?.lowercaseChar() in setOf('a', 'e', 'i', 'o', 'u')) "an" else "a"

    private fun dashaFlavour(lord: String): String = when (lord) {
        "Sun" -> "strengthens"
        "Moon" -> "softens"
        "Mars" -> "energises"
        "Mercury" -> "sharpens"
        "Jupiter" -> "expands"
        "Venus" -> "sweetens"
        "Saturn" -> "steadies and tests"
        "Rahu" -> "amplifies"
        "Ketu" -> "loosens your grip on"
        else -> "shapes"
    }
}
