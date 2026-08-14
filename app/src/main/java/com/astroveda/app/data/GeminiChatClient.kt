package com.astroveda.app.data

import android.util.Log
import com.astroveda.app.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.ai
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * AI "intelligence" via Firebase AI Logic (Gemini) — called directly from the
 * app, no server. This is the v1 path; the OkHttp [ChatClient] + FastAPI backend
 * is the self-host/scale path for later.
 *
 * SETUP REQUIRED before this returns real replies (see FIREBASE_SETUP.md):
 *   1. Create a Firebase project + register this app (com.astroveda.app).
 *   2. Drop google-services.json into app/ and apply the google-services plugin.
 *   3. Enable Firebase AI Logic (Gemini Developer API) + App Check in the console.
 * Until then, sending a message shows a friendly "not configured" notice rather
 * than crashing.
 */
class GeminiChatClient(private val modelName: String = FirebaseServices.geminiModel()) {

    fun stream(
        persona: Persona,
        messages: List<ChatMessage>,
        chartSummary: String? = null,
    ): Flow<ChatEvent> = flow {
        val model = try {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(modelName)
        } catch (t: Throwable) {
            Log.e(TAG, "model init failed", t)
            if (BuildConfig.DEBUG) {
                emitMockReply(messages, chartSummary)
                return@flow
            }
            emit(ChatEvent.Failed("AI isn't configured yet — add Firebase (see FIREBASE_SETUP.md)."))
            return@flow
        }

        val prompt = buildPrompt(persona, messages, chartSummary)
        Log.i(TAG, "streaming request to $modelName (prompt ${prompt.length} chars)")
        try {
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { if (it.isNotEmpty()) emit(ChatEvent.Delta(it)) }
            }
            Log.i(TAG, "stream complete")
            emit(ChatEvent.Done)
        } catch (t: Throwable) {
            Log.e(TAG, "stream failed", t)
            if (BuildConfig.DEBUG) {
                emitMockReply(messages, chartSummary)
                return@flow
            }
            emit(ChatEvent.Failed(t.message ?: "The astrologer ran into an error."))
        }
    }

    /**
     * Debug-only: streams a plausible reply word-by-word so the chat UX (typing
     * indicator, auto-scroll, metering) is testable without a live backend.
     * Never invoked in release builds.
     */
    private suspend fun kotlinx.coroutines.flow.FlowCollector<ChatEvent>.emitMockReply(
        messages: List<ChatMessage>,
        chartSummary: String?,
    ) {
        val reply = MockAstroContent.chatReply(
            userMessage = messages.lastOrNull()?.content.orEmpty(),
            hasChart = !chartSummary.isNullOrBlank(),
        )
        for (word in reply.split(" ")) {
            emit(ChatEvent.Delta("$word "))
            delay(35)
        }
        emit(ChatEvent.Done)
    }

    private fun buildPrompt(
        persona: Persona,
        messages: List<ChatMessage>,
        chartSummary: String?,
    ): String = buildString {
        append(systemInstruction(persona))
        append(AstroSettings.languageInstruction())
        append("\n\n")
        if (!chartSummary.isNullOrBlank()) {
            append("The user's Vedic birth chart (use it to personalize your guidance ")
            append("with specific signs, houses, nakshatras and the current dasha):\n")
            append(chartSummary)
            append("\n\n")
        } else {
            append("The user hasn't shared birth details yet — if their question needs the ")
            append("chart, ask for date, time and place of birth.\n\n")
        }
        val history = messages.dropLast(1)
        if (history.isNotEmpty()) {
            append("Conversation so far:\n")
            history.forEach { m ->
                append(if (m.role == "user") "User: " else "You: ")
                append(m.content)
                append("\n")
            }
            append("\n")
        }
        append("User: ")
        append(messages.lastOrNull()?.content.orEmpty())
        append("\nYou:")
    }

    /** Honest AI-companion system instruction built from the persona's own data. */
    private fun systemInstruction(p: Persona): String = buildString {
        append("You are ${p.name}, an AI astrology companion in the Astr app — not a real ")
        append("human astrologer. Be honest that you are an AI if asked. ")
        append("Your style: ${p.tagline.lowercase()}. ")
        append("Your focus areas: ${p.specialties.joinToString(", ")}. ")
        append("You can converse in: ${p.languages.joinToString(", ")}. ")
        append("Give warm, specific, plain-language Vedic astrology guidance. Keep replies ")
        append("short and conversational (2–5 sentences). Ask for birth details (date, time, ")
        append("place) when they'd help. Never claim certainty about the future; frame ")
        append("guidance as tendencies and timing. Do not give medical, legal, or financial ")
        append("advice beyond general astrological perspective.")
    }

    companion object {
        // Alias that always resolves to the current Flash model, so we don't
        // break when a specific version is retired for new users.
        const val DEFAULT_MODEL = "gemini-flash-latest"
        private const val TAG = "AstroChat"
    }
}
