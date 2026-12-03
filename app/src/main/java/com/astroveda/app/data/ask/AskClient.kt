package com.astroveda.app.data.ask

import android.util.Log
import com.astroveda.app.BuildConfig
import com.astroveda.app.data.FirebaseServices
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.ThinkingConfig
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.IOException

/** Streaming result of one Ask request. */
sealed interface AskEvent {
    data class Delta(val text: String) : AskEvent
    data object Done : AskEvent
    data class Failed(val reason: AskFailure) : AskEvent
}

/** Why an answer didn't arrive; each maps to a friendly message, never raw error text. */
enum class AskFailure { BUSY, OFFLINE, BLOCKED, UNAVAILABLE }

/** Sends one question with its chart facts to Gemini through Firebase AI Logic. */
class AskClient(private val modelName: String = FirebaseServices.geminiModel()) {

    /** Debug builds answer from a local mock unless [liveInDebug] is set. */
    fun stream(userTurn: String): Flow<AskEvent> =
        if (BuildConfig.DEBUG && !liveInDebug) mock() else live(userTurn)

    private fun live(userTurn: String): Flow<AskEvent> = flow {
        val app = runCatching { FirebaseApp.getInstance() }.getOrNull()
        if (app == null) {
            emit(AskEvent.Failed(AskFailure.UNAVAILABLE)); return@flow
        }
        try {
            val model = Firebase.ai(app, GenerativeBackend.googleAI(), useLimitedUseAppCheckTokens = true)
                .generativeModel(
                    modelName = modelName,
                    generationConfig = GENERATION,
                    safetySettings = SAFETY,
                    systemInstruction = content { text(AskPrompt.SYSTEM) },
                )
            var any = false
            model.generateContentStream(userTurn).collect { chunk ->
                chunk.text?.takeIf { it.isNotEmpty() }?.let { any = true; emit(AskEvent.Delta(it)) }
            }
            emit(if (any) AskEvent.Done else AskEvent.Failed(AskFailure.BLOCKED))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "ask failed: ${t.javaClass.simpleName}")
            if (BuildConfig.DEBUG) Log.w(TAG, "ask failure detail", t)
            emit(AskEvent.Failed(failureOf(t)))
        }
    }

    private fun mock(): Flow<AskEvent> = flow {
        val reply = "Your chart shows a steady period ahead. The running dasha favours patient work " +
            "and learning, so small daily efforts add up. This is a test answer from the debug build."
        reply.split(" ").forEach { emit(AskEvent.Delta("$it ")); delay(25) }
        emit(AskEvent.Done)
    }

    companion object {
        /** Pinned Flash-Lite model: the highest free-tier limits. Remote Config can override it. */
        const val DEFAULT_MODEL = "gemini-2.5-flash-lite"
        private const val TAG = "AskClient"

        /** Set to make a debug build call Gemini for real (live test on the test phone). */
        @Volatile var liveInDebug: Boolean = false

        private val GENERATION: GenerationConfig = GenerationConfig.Builder().apply {
            temperature = 0.6f
            maxOutputTokens = 400
            thinkingConfig = ThinkingConfig.Builder().apply { thinkingBudget = 0 }.build()
        }.build()

        private val SAFETY: List<SafetySetting> = listOf(
            HarmCategory.HARASSMENT,
            HarmCategory.HATE_SPEECH,
            HarmCategory.SEXUALLY_EXPLICIT,
            HarmCategory.DANGEROUS_CONTENT,
        ).map { SafetySetting(it, HarmBlockThreshold.MEDIUM_AND_ABOVE) }

        internal fun failureOf(t: Throwable): AskFailure = when (t) {
            is QuotaExceededException -> AskFailure.BUSY
            is PromptBlockedException, is ContentBlockedException, is ResponseStoppedException -> AskFailure.BLOCKED
            is IOException -> AskFailure.OFFLINE
            else -> if (t.cause is IOException) AskFailure.OFFLINE else AskFailure.UNAVAILABLE
        }
    }
}
