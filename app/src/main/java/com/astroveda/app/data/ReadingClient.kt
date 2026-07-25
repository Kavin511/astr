package com.astroveda.app.data

import android.util.Log
import com.astroveda.app.BuildConfig
import com.astroveda.core.Chart
import com.astroveda.core.ChartInsights
import com.astroveda.core.VimshottariDasha
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Thrown when a reading cannot be produced (model not configured, network error,
 * empty response). Carries a user-safe [message] so the UI can show it directly
 * and offer "Try again". Debug builds fall back to [MockAstroContent] instead of
 * throwing, so the full UX is testable without a live backend.
 */
class ReadingUnavailable(message: String, cause: Throwable? = null) : Exception(message, cause)

// ─────────────────────────────────────────────────────────────────────────────
// Topic catalogue
// ─────────────────────────────────────────────────────────────────────────────

/** High-level grouping shown in the readings catalogue UI. */
enum class ReadingGroup {
    HOROSCOPE,
    LIFE,
    HIGHLIGHTS,
}

/**
 * Every reading topic available in AstroVeda.
 *
 * @param id     Stable identifier passed to [ChartInsights.factorsFor].
 * @param title  Short label shown on cards and the catalogue screen.
 * @param blurb  One-sentence teaser shown beneath the title.
 * @param group  UI grouping — Horoscope, Life, or Highlights.
 */
enum class ReadingTopic(
    val id: String,
    val title: String,
    val blurb: String,
    val group: ReadingGroup,
) {
    // -- Horoscope group ------------------------------------------------------

    TODAY(
        id = "today",
        title = "Today",
        blurb = "What the stars have in store for you right now.",
        group = ReadingGroup.HOROSCOPE,
    ),
    WEEK(
        id = "week",
        title = "This Week",
        blurb = "Themes, opportunities, and advice for the days ahead.",
        group = ReadingGroup.HOROSCOPE,
    ),
    MONTH(
        id = "month",
        title = "This Month",
        blurb = "The bigger picture — energy, focus areas, and timing this month.",
        group = ReadingGroup.HOROSCOPE,
    ),
    YEAR(
        id = "year",
        title = "This Year",
        blurb = "Your annual cosmic overview — growth areas and key turning points.",
        group = ReadingGroup.HOROSCOPE,
    ),

    // -- Life group -----------------------------------------------------------

    PERSONALITY(
        id = "personality",
        title = "Personality",
        blurb = "Discover your natural strengths, temperament, and inner drives.",
        group = ReadingGroup.LIFE,
    ),
    CAREER(
        id = "career",
        title = "Career",
        blurb = "Your professional path, ambitions, and best strategies for success.",
        group = ReadingGroup.LIFE,
    ),
    LOVE(
        id = "love",
        title = "Love",
        blurb = "Romantic tendencies, emotional patterns, and relationship energy.",
        group = ReadingGroup.LIFE,
    ),
    MARRIAGE(
        id = "marriage",
        title = "Marriage",
        blurb = "Partnership potential, timing indicators, and marital harmony.",
        group = ReadingGroup.LIFE,
    ),
    WEALTH(
        id = "wealth",
        title = "Wealth",
        blurb = "Your relationship with money, abundance patterns, and financial timing.",
        group = ReadingGroup.LIFE,
    ),
    HEALTH(
        id = "health",
        title = "Health",
        blurb = "Vitality, areas needing care, and supportive lifestyle rhythms.",
        group = ReadingGroup.LIFE,
    ),
    FAMILY(
        id = "family",
        title = "Family",
        blurb = "Home life, bonds with loved ones, and your roots.",
        group = ReadingGroup.LIFE,
    ),
    EDUCATION(
        id = "education",
        title = "Education",
        blurb = "Learning style, intellectual gifts, and academic or creative potential.",
        group = ReadingGroup.LIFE,
    ),
    REMEDIES(
        id = "remedies",
        title = "Remedies",
        blurb = "Practical Vedic suggestions to balance challenging planetary energies.",
        group = ReadingGroup.LIFE,
    ),

    // -- Highlights group -----------------------------------------------------

    DASHA(
        id = "dasha",
        title = "Dasha Period",
        blurb = "Your current planetary chapter and what it means for your life journey.",
        group = ReadingGroup.HIGHLIGHTS,
    ),
    SADE_SATI(
        id = "sade_sati",
        title = "Sade Sati",
        blurb = "Saturn's 7.5-year transit and how to navigate its transformative energy.",
        group = ReadingGroup.HIGHLIGHTS,
    ),
    MANGAL_DOSHA(
        id = "mangal_dosha",
        title = "Mangal Dosha",
        blurb = "Mars placement in your chart and what it means for relationships and drive.",
        group = ReadingGroup.HIGHLIGHTS,
    ),
}

// ─────────────────────────────────────────────────────────────────────────────
// ReadingClient
// ─────────────────────────────────────────────────────────────────────────────

/**
 * AI reading generator for the consumer-facing AstroVeda readings engine.
 *
 * Produces warm, plain-language Vedic astrology readings for any [ReadingTopic],
 * grounded in the user's natal [Chart]. The reading is generated by Gemini via
 * Firebase AI Logic; chart-specific factors are extracted by [ChartInsights] and
 * embedded verbatim in the prompt so the model cannot hallucinate chart details.
 *
 * SETUP: Firebase must be configured (google-services.json + Firebase AI Logic
 * enabled) before real readings are returned. In release builds [generate]
 * throws [ReadingUnavailable] on any failure so the UI can offer "Try again";
 * in debug builds it falls back to [MockAstroContent] so the UX is testable
 * without a live backend.
 *
 * Topics that include dasha/transit factors in the prompt:
 *   - All HOROSCOPE topics (TODAY, WEEK, MONTH, YEAR): dasha + transit factors.
 *   - DASHA: full dasha timeline breakdown.
 *   - SADE_SATI: dasha + note that transiting Saturn position drives the phase.
 *   - MANGAL_DOSHA: natal Mars position + dasha for timing context.
 *   - All LIFE topics: current Maha and Antar Dasha lord appended by ChartInsights.
 */
class ReadingClient(private val modelName: String = DEFAULT_MODEL) {

    /**
     * Generate a consumer-friendly Vedic reading for [topic] grounded in [chart].
     *
     * The reading is always returned as a non-null String. On any failure (model
     * not configured, network error, empty response) a user-visible error message
     * is returned instead of throwing.
     *
     * @param topic  The reading topic to generate.
     * @param chart  The user's natal Vedic chart.
     * @return       A few short, plain-language paragraphs. Never null.
     */
    suspend fun generate(topic: ReadingTopic, chart: Chart): String {
        val model = try {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(modelName)
        } catch (t: Throwable) {
            Log.e(TAG, "model init failed", t)
            if (BuildConfig.DEBUG) return MockAstroContent.reading(topic, chart)
            throw ReadingUnavailable(
                "AI readings aren't available yet. Please try again shortly.", t,
            )
        }

        val prompt = buildPrompt(topic, chart)
        Log.i(TAG, "reading request: topic=${topic.id}, prompt=${prompt.length} chars")

        val text = try {
            model.generateContent(prompt).text?.trim().orEmpty()
        } catch (t: Throwable) {
            Log.e(TAG, "reading generation failed for topic=${topic.id}", t)
            if (BuildConfig.DEBUG) return MockAstroContent.reading(topic, chart)
            throw ReadingUnavailable(
                "Could not fetch your ${topic.title.lowercase()} reading. " +
                    "Please check your connection and try again.", t,
            )
        }

        if (text.isEmpty()) {
            Log.w(TAG, "Gemini returned empty text for topic=${topic.id}")
            if (BuildConfig.DEBUG) return MockAstroContent.reading(topic, chart)
            throw ReadingUnavailable(
                "Your reading couldn't be prepared right now — please try again.",
            )
        }
        return text
    }

    // -------------------------------------------------------------------------
    // Prompt construction
    // -------------------------------------------------------------------------

    private fun buildPrompt(topic: ReadingTopic, chart: Chart): String = buildString {
        append(systemInstruction(topic))
        append(AstroSettings.languageInstruction())
        append("\n\n")

        append("NATAL CHART SUMMARY:\n")
        append(chartSummaryFor(chart))
        append("\n\n")

        append("ASTROLOGICAL FACTORS FOR THIS READING:\n")
        append(ChartInsights.factorsFor(chart, topic.id))
        append("\n")

        // Horoscope topics are time-sensitive: anchor them to today's actual date
        // so "Today", "This Week", etc. read differently across the calendar and
        // don't collapse into one generic dasha-only outlook.
        if (topic.group == ReadingGroup.HOROSCOPE) {
            val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
            val dayName = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            val month = today.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            append("CURRENT DATE: $dayName, ${today.dayOfMonth} $month ${today.year}.\n")
            append("Write specifically for this ${horoscopePeriod(topic)}, not a generic outlook.\n")
        }

        // Horoscope and dosha-period topics also receive dasha / transit context.
        if (topic.needsDashaTransitContext()) {
            appendDashaContext(chart)
            append("\n")
        }

        append("Using only the chart factors listed above, write the ${topic.title.lowercase()} reading now:")
    }

    private fun systemInstruction(topic: ReadingTopic): String = buildString {
        append("You are an AI Vedic astrology assistant in the AstroVeda app — not a human astrologer. ")
        append("Be honest that you are an AI if asked directly. ")
        append("Your task: write a warm, clear, and grounded Vedic reading for '${topic.title}' ")
        append("based exactly on the natal chart factors provided — do not invent additional chart details.\n\n")

        append("Guidelines:\n")
        append("- Length: 2–4 short paragraphs. Write in plain, conversational prose — no bullet lists, ")
        append("no markdown headers, no technical jargon.\n")
        append("- Translate every astrological concept into everyday language. ")
        append("Assume the reader knows nothing about astrology.\n")
        append("- Frame all guidance as tendencies and possibilities, never certainties. ")
        append("Use phrases like 'this tends to favour…', 'you may find…', 'there is energy for…'.\n")
        append("- Be specific to the chart factors provided. ")
        append("Ground every statement in the signs, houses, or planetary placements listed.\n")
        append("- Keep the tone warm, encouraging, and constructive even when factors are challenging. ")
        append("Acknowledge difficulty honestly without being fatalistic.\n")
        append("- End with one practical, positive suggestion that fits the astrology.\n")
        append("- Do not give medical, legal, or financial advice beyond a broad astrological perspective.\n")

        if (topic.group == ReadingGroup.HIGHLIGHTS) {
            append("- For this topic (${topic.title}), explain clearly what the astrological concept means ")
            append("in plain language before interpreting it for this person's chart.\n")
        }
    }

    /**
     * Compact chart description derived from the [Chart] object directly — no
     * dependency on [UserProfile] so [ReadingClient] is usable wherever a [Chart]
     * is available.
     */
    private fun chartSummaryFor(chart: Chart): String = buildString {
        val moon = chart.planets.firstOrNull { it.name == "Moon" }
        val sun = chart.planets.firstOrNull { it.name == "Sun" }
        append("Ascendant: ${chart.ascendant.signEn}, ${chart.ascendant.nakshatra} nakshatra.\n")
        if (moon != null) append("Moon: ${moon.signEn} (${moon.nakshatra} nakshatra). ")
        if (sun != null) append("Sun: ${sun.signEn}.")
        append("\nPlanet placements (sign, house):\n")
        chart.planets.forEach { p ->
            append("- ${p.name}: ${p.signEn}, house ${p.house}")
            if (p.retrograde) append(" (retrograde)")
            append("\n")
        }
    }

    /**
     * Appends the current Maha and Antar Dasha context, plus a note about what
     * dasha lords typically indicate. Used for horoscope and highlights topics.
     */
    private fun StringBuilder.appendDashaContext(chart: Chart) {
        val dasha = runCatching {
            VimshottariDasha.compute(chart, Instant.now())
        }.getOrNull() ?: return

        val current = dasha.current ?: return

        append("CURRENT VIMSHOTTARI DASHA PERIOD:\n")
        append("Maha Dasha: ${current.maha.lord}")
        append(" (running from ${current.maha.startDate.take(10)} to ${current.maha.endDate.take(10)})\n")

        val now = Instant.now()
        val activeAntar = current.antarDashas.firstOrNull { antar ->
            runCatching {
                val start = java.time.OffsetDateTime.parse(antar.startDate).toInstant()
                val end = java.time.OffsetDateTime.parse(antar.endDate).toInstant()
                !now.isBefore(start) && now.isBefore(end)
            }.getOrDefault(false)
        }
        if (activeAntar != null) {
            append("Antar Dasha: ${activeAntar.lord}")
            append(" (ends ${activeAntar.endDate.take(10)})\n")
        }
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-flash-latest"
        private const val TAG = "AstroReading"
    }
}

/** Human phrase for the horoscope window, used in the date-anchored prompt. */
private fun horoscopePeriod(topic: ReadingTopic): String = when (topic) {
    ReadingTopic.TODAY -> "day"
    ReadingTopic.WEEK -> "week"
    ReadingTopic.MONTH -> "month"
    ReadingTopic.YEAR -> "year"
    else -> "period"
}

// ─────────────────────────────────────────────────────────────────────────────
// Topic helpers
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Returns true when the prompt for this topic should include the current
 * Vimshottari Dasha and transit context block in addition to the natal
 * chart factors.
 *
 * Topics that use dasha/transit factors:
 *   - All HOROSCOPE topics: time-sensitive readings require dasha + transit.
 *   - DASHA: the entire reading IS about the dasha period.
 *   - SADE_SATI: driven by transiting Saturn + dasha timing.
 *   - MANGAL_DOSHA: natal but dasha adds timing nuance for relationship phases.
 */
fun ReadingTopic.needsDashaTransitContext(): Boolean = when (this) {
    ReadingTopic.TODAY,
    ReadingTopic.WEEK,
    ReadingTopic.MONTH,
    ReadingTopic.YEAR,
    ReadingTopic.DASHA,
    ReadingTopic.SADE_SATI,
    ReadingTopic.MANGAL_DOSHA -> true
    else -> false
}
