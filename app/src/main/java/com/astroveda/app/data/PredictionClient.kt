package com.astroveda.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend

/**
 * AI Predictions via Firebase AI Logic (Gemini).
 *
 * Generates Vedic astrology forecasts for a given period (today / this month /
 * this year) by building a structured prompt from the natal chart summary, the
 * current Vimshottari dasha summary, and the active transit report, then calling
 * Gemini and collecting the full response.
 *
 * Mirrors [GeminiChatClient]: same Firebase initialisation pattern, same guard
 * against an unconfigured Firebase project, same log tag convention.
 *
 * SETUP: Firebase must be configured before real responses are returned. Without
 * google-services.json and Firebase AI Logic enabled, [predict] returns a
 * friendly placeholder message rather than crashing.
 */
class PredictionClient(private val modelName: String = DEFAULT_MODEL) {

    /**
     * Generate a forecast for [period].
     *
     * @param period         Which time window the forecast covers.
     * @param chartSummary   Compact natal chart description (from UserProfile.chartSummary()).
     * @param dashaSummary   Current Maha Dasha + Antar Dasha description.
     * @param transitSummary Active transit facts (Sade Sati phase + notable hits).
     * @return               A few short paragraphs of astrological forecast text.
     *                       Never returns null; on failure returns a user-visible error message.
     */
    suspend fun predict(
        period: PredictionPeriod,
        chartSummary: String,
        dashaSummary: String,
        transitSummary: String,
    ): String {
        val model = try {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(modelName)
        } catch (t: Throwable) {
            Log.e(TAG, "model init failed", t)
            return NOT_CONFIGURED_MESSAGE
        }

        val prompt = buildPrompt(period, chartSummary, dashaSummary, transitSummary)
        Log.i(TAG, "prediction request: period=${period.label}, prompt=${prompt.length} chars")

        return try {
            val response = model.generateContent(prompt)
            val text = response.text?.trim().orEmpty()
            if (text.isEmpty()) {
                Log.w(TAG, "Gemini returned empty text for period=${period.label}")
                "The astrologer had nothing to say right now — please try again shortly."
            } else {
                text
            }
        } catch (t: Throwable) {
            Log.e(TAG, "prediction failed", t)
            "Could not fetch your reading: ${t.message ?: "an unexpected error occurred."}. " +
                "Please check your connection and try again."
        }
    }

    private fun buildPrompt(
        period: PredictionPeriod,
        chartSummary: String,
        dashaSummary: String,
        transitSummary: String,
    ): String = buildString {
        append(systemInstruction(period))
        append(AstroSettings.languageInstruction())
        append("\n\n")

        append("NATAL CHART:\n")
        append(chartSummary.ifBlank { "(Chart details unavailable.)" })
        append("\n\n")

        append("CURRENT DASHA PERIODS:\n")
        append(dashaSummary.ifBlank { "(Dasha details unavailable.)" })
        append("\n\n")

        append("ACTIVE TRANSITS:\n")
        append(transitSummary.ifBlank { "(Transit details unavailable.)" })
        append("\n\n")

        append("Using the above Vedic factors, write the ${period.label.lowercase()} forecast now:")
    }

    private fun systemInstruction(period: PredictionPeriod): String = buildString {
        append("You are an AI Vedic astrology assistant in the Astr app — not a human astrologer. ")
        append("Be honest that you are an AI if asked directly. ")
        append("Your task: write a concise, warm, grounded Vedic forecast for '${period.label}' ")
        append("based on the natal chart, current Vimshottari dasha, and planetary transits provided. ")
        append("\n\n")
        append("Guidelines:\n")
        append("- Length: 2–4 short paragraphs, plain language, no bullet lists.\n")
        append("- Ground every statement in the provided dasha or transit factors — ")
        append("do not invent unrelated chart facts.\n")
        append("- Frame guidance as tendencies and timing, never certainties. ")
        append("(e.g. 'this period favours…' rather than 'you will…').\n")
        append("- Acknowledge Sade Sati if it is in RISING, PEAK, or SETTING phase.\n")
        append("- End with one practical, actionable suggestion aligned with the astrology.\n")
        append("- Do not give medical, legal, or financial advice beyond general astrological perspective.\n")
        append("- Keep the tone positive and constructive, even when transits are challenging.")
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-flash-latest"
        private const val TAG = "AstroPrediction"
        private const val NOT_CONFIGURED_MESSAGE =
            "AI readings aren't available yet — Firebase needs to be configured " +
            "(see FIREBASE_SETUP.md). Your dasha and transit factors are shown above."
    }
}

/**
 * The three forecast windows the Predictions screen offers.
 *
 * [label] is displayed on the period selector chip.
 */
enum class PredictionPeriod(val label: String) {
    TODAY("Today"),
    MONTH("This month"),
    YEAR("This year"),
}
