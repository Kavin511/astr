package com.astroveda.app.audio

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.astroveda.app.data.AstroSettings
import java.util.Locale

// ---------------------------------------------------------------------------
// Composable helper
// ---------------------------------------------------------------------------

/**
 * Creates a [TtsReader] bound to the current [LocalContext] and disposes it
 * (via [TtsReader.shutdown]) when the composition leaves.
 *
 * Usage:
 * ```kotlin
 * val tts = rememberTtsReader()
 * ```
 *
 * The returned instance is stable across recompositions as long as the
 * composable stays in the tree.
 */
@Composable
fun rememberTtsReader(): TtsReader {
    val context = LocalContext.current
    val tts = remember { TtsReader(context) }
    DisposableEffect(Unit) {
        onDispose { tts.shutdown() }
    }
    return tts
}

// ---------------------------------------------------------------------------
// TtsReader
// ---------------------------------------------------------------------------

/**
 * A Compose-observable wrapper around [android.speech.tts.TextToSpeech].
 *
 * All public state ([isSpeaking], [available]) is backed by
 * [androidx.compose.runtime.mutableStateOf] so composables that read these
 * properties automatically recompose when they change.
 *
 * TTS is initialised lazily on the first [speak] call — construction is cheap
 * and defers any permission/engine init until actually needed.
 *
 * **Device caveat:** Android's on-device TTS engine (typically Google Text-to-Speech)
 * may not have voice data installed for every Indian language. If [available] is
 * `false` after calling [speak], the user needs to open
 * Settings → Accessibility → Text-to-speech output → Google Text-to-Speech →
 * Install voice data, and install the relevant language pack.
 *
 * @param context Application or Activity context; only [Context.getApplicationContext]
 *   is retained internally so there is no Activity context leak.
 */
class TtsReader(context: Context) {

    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * `true` while the TTS engine is currently speaking. Updated on the main
     * thread via [UtteranceProgressListener] callbacks, so it is safe to read
     * directly in Compose.
     */
    var isSpeaking: Boolean by mutableStateOf(false)
        private set

    /**
     * `false` when the device's TTS engine has no installed voice for the
     * language most recently passed to [speak]. When `false` the caller should
     * surface a message directing the user to install voice data.
     */
    var available: Boolean by mutableStateOf(true)
        private set

    private var tts: TextToSpeech? = null

    /** Set to true once [TextToSpeech.OnInitListener] fires with SUCCESS. */
    private var engineReady = false

    /**
     * Text and locale queued while the engine is still initialising — played
     * back immediately once the engine is ready.
     */
    private var pendingSpeech: Pair<String, Locale>? = null

    /**
     * Utterance id of the LAST chunk enqueued for the current [speak] call.
     * The progress listener uses this to decide when the queue is truly drained
     * — [isSpeaking] flips to `false` only when `onDone(utteranceId)` matches
     * this id, so multi-chunk readings (>[MAX_CHUNK] characters) don't briefly
     * flip the Listen/Stop button between chunks. `null` means "no speech in
     * flight" (either nothing has been enqueued yet, or the final chunk has
     * finished / errored / been stopped).
     */
    private var lastUtteranceId: String? = null

    // -- Locale map -----------------------------------------------------------

    private fun localeFor(language: AstroSettings.Language): Locale = when (language) {
        AstroSettings.Language.ENGLISH   -> Locale("en", "IN")
        AstroSettings.Language.HINDI     -> Locale("hi", "IN")
        AstroSettings.Language.BENGALI   -> Locale("bn", "IN")
        AstroSettings.Language.TELUGU    -> Locale("te", "IN")
        AstroSettings.Language.MARATHI   -> Locale("mr", "IN")
        AstroSettings.Language.TAMIL     -> Locale("ta", "IN")
        AstroSettings.Language.GUJARATI  -> Locale("gu", "IN")
        AstroSettings.Language.KANNADA   -> Locale("kn", "IN")
        AstroSettings.Language.MALAYALAM -> Locale("ml", "IN")
        AstroSettings.Language.PUNJABI   -> Locale("pa", "IN")
        AstroSettings.Language.ODIA      -> Locale("or", "IN")
    }

    // -- Public API -----------------------------------------------------------

    /**
     * Speaks [text] aloud in the locale for [language].
     *
     * - If the TTS engine is not yet initialised it is started now; speech is
     *   queued and begins as soon as the engine is ready.
     * - Long texts are split on sentence boundaries before being queued because
     *   Android's TTS implementation has a hard limit of ~4000 characters per
     *   utterance.
     * - If the device has no voice data for [language], [available] is set to
     *   `false` and the call returns without producing any audio.
     */
    fun speak(text: String, language: AstroSettings.Language) {
        val locale = localeFor(language)
        if (tts == null) {
            initEngine(text, locale)
            return
        }
        if (!engineReady) {
            pendingSpeech = text to locale
            return
        }
        speakNow(text, locale)
    }

    /**
     * Stops playback immediately. [isSpeaking] is set to `false` synchronously.
     */
    fun stop() {
        tts?.stop()
        // Clear the tracked final id — TTS.stop() drains the queue without
        // firing onDone for pending utterances, so nothing else will clear it.
        lastUtteranceId = null
        isSpeaking = false
    }

    /**
     * Releases the underlying TTS engine. Must be called when the consumer
     * leaves the screen (handled automatically by [rememberTtsReader]).
     */
    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        lastUtteranceId = null
        isSpeaking = false
    }

    // -- Internal helpers -----------------------------------------------------

    private fun initEngine(initialText: String, locale: Locale) {
        pendingSpeech = initialText to locale
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engineReady = true
                tts?.setOnUtteranceProgressListener(progressListener)
                pendingSpeech?.let { (text, loc) ->
                    pendingSpeech = null
                    mainHandler.post { speakNow(text, loc) }
                }
            } else {
                Log.w(TAG, "TTS engine init failed with status $status")
                mainHandler.post { available = false }
            }
        }
    }

    /**
     * Sets the engine language and enqueues the text, chunking if necessary.
     * Must only be called after the engine is ready.
     *
     * Each call gets a fresh batch id (a monotonically-increasing counter) so
     * utterance ids from a previous [speak] can never be mistaken for the
     * current batch's final id — which is what powers the flicker-free
     * "listening until the last chunk finishes" behaviour in [progressListener].
     */
    private fun speakNow(text: String, locale: Locale) {
        val engine = tts ?: return

        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "TTS: no voice data for $locale (result=$result)")
            available = false
            return
        }
        available = true

        val chunks = splitIntoChunks(text)
        if (chunks.isEmpty()) return

        val batch = ++batchSeq
        // Only the FINAL chunk's onDone should flip isSpeaking back to false;
        // record its id now so the listener can compare.
        val finalId = "astr_chunk_${batch}_${chunks.lastIndex}"
        lastUtteranceId = finalId

        chunks.forEachIndexed { index, chunk ->
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = "astr_chunk_${batch}_$index"
            val params = Bundle()
            engine.speak(chunk, queueMode, params, utteranceId)
        }
    }

    /** Monotonic counter used to namespace utterance ids per [speak] call. */
    private var batchSeq: Int = 0

    /**
     * Splits [text] into chunks no longer than [MAX_CHUNK] characters, always
     * breaking on sentence boundaries (period, question mark, exclamation mark,
     * or newline) to keep prosody natural. If no boundary is found within the
     * window the chunk is split at the last word boundary (space).
     */
    private fun splitIntoChunks(text: String, maxChunk: Int = MAX_CHUNK): List<String> {
        if (text.length <= maxChunk) return listOf(text)

        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            val end = (start + maxChunk).coerceAtMost(text.length)
            if (end == text.length) {
                chunks += text.substring(start)
                break
            }
            // Find the last sentence boundary within the window.
            val window = text.substring(start, end)
            val sentenceBreak = window.indexOfLast { it == '.' || it == '?' || it == '!' || it == '\n' }
            val splitAt = when {
                sentenceBreak != -1 -> sentenceBreak + 1       // include the punctuation
                else -> window.lastIndexOf(' ').takeIf { it > 0 } ?: end - start
            }
            chunks += window.substring(0, splitAt).trim()
            start += splitAt
        }
        return chunks.filter { it.isNotBlank() }
    }

    // -- UtteranceProgressListener --------------------------------------------

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            mainHandler.post { isSpeaking = true }
        }

        override fun onDone(utteranceId: String?) {
            // Only flip isSpeaking → false when the LAST enqueued utterance of
            // the current batch drains. onDone fires per-chunk, so clearing on
            // every event caused the Listen/Stop button to flicker between
            // chunks on long readings (>MAX_CHUNK characters).
            mainHandler.post {
                if (utteranceId != null && utteranceId == lastUtteranceId) {
                    lastUtteranceId = null
                    isSpeaking = false
                }
            }
        }

        @Deprecated("Required by UtteranceProgressListener contract")
        override fun onError(utteranceId: String?) {
            Log.e(TAG, "TTS utterance error for $utteranceId")
            // On error we can't count on subsequent chunks producing onDone —
            // abandon the batch so the button reflects reality.
            mainHandler.post {
                lastUtteranceId = null
                isSpeaking = false
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            Log.e(TAG, "TTS utterance error for $utteranceId, code=$errorCode")
            mainHandler.post {
                lastUtteranceId = null
                isSpeaking = false
            }
        }
    }

    // -- Constants ------------------------------------------------------------

    private companion object {
        const val TAG = "TtsReader"

        /**
         * Android's TTS hard limit is ~4000 bytes; we use a slightly smaller
         * character budget to stay safely under it for multi-byte scripts (e.g.
         * Devanagari characters can be 3 bytes each in UTF-8).
         */
        const val MAX_CHUNK = 1000
    }
}
