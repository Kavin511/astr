package com.astroveda.app.data

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit

/**
 * Base URL of the chat backend (see /backend, a FastAPI + Claude proxy).
 *
 * For the connected PHYSICAL device, run the backend on the host and bridge it:
 *   adb reverse tcp:8000 tcp:8000
 * then the device reaches it at http://localhost:8000.
 * For an EMULATOR, use http://10.0.2.2:8000 instead.
 */
object ChatConfig {
    var baseUrl: String = "http://localhost:8000"
}

/** A chat turn. */
data class ChatMessage(val role: String, val content: String)

/** Events streamed from the backend's SSE /chat endpoint. */
sealed interface ChatEvent {
    data class Delta(val text: String) : ChatEvent
    data object Done : ChatEvent
    data class Failed(val message: String) : ChatEvent
}

/** Streams an AI-astrologer reply from the backend as a cold [Flow]. */
class ChatClient(private val baseUrl: String = ChatConfig.baseUrl) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)  // SSE stays open
        .build()

    fun stream(
        personaId: String,
        messages: List<ChatMessage>,
        free: Boolean = true,
    ): Flow<ChatEvent> = callbackFlow {
        val payload = buildJsonObject {
            put("persona_id", personaId)
            put("free", free)
            putJsonObject("birth_chart") { /* empty for now; TODO: send saved chart */ }
            putJsonArray("messages") {
                messages.forEach { m ->
                    addJsonObject {
                        put("role", m.role)
                        put("content", m.content)
                    }
                }
            }
        }
        val body = Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), payload)
            .toRequestBody("application/json".toMediaType())

        val request = Request.Builder().url("$baseUrl/chat").post(body).build()

        val listener = object : EventSourceListener() {
            override fun onEvent(es: EventSource, id: String?, type: String?, data: String) {
                when (type) {
                    "delta" -> {
                        val text = runCatching {
                            Json.parseToJsonElement(data).jsonObject["text"]?.jsonPrimitive?.content
                        }.getOrNull()
                        if (text != null) trySend(ChatEvent.Delta(text))
                    }
                    "done" -> { trySend(ChatEvent.Done); close() }
                    "error" -> {
                        val msg = runCatching {
                            Json.parseToJsonElement(data).jsonObject["message"]?.jsonPrimitive?.content
                        }.getOrNull() ?: "The astrologer ran into an error."
                        trySend(ChatEvent.Failed(msg)); close()
                    }
                    // "meta" and any others: ignore
                }
            }

            override fun onClosed(es: EventSource) { close() }

            override fun onFailure(es: EventSource, t: Throwable?, response: Response?) {
                val msg = t?.message ?: response?.message ?: "Couldn't reach the astrologer."
                trySend(ChatEvent.Failed(msg)); close()
            }
        }

        val es = EventSources.createFactory(client).newEventSource(request, listener)
        awaitClose { es.cancel() }
    }
}
