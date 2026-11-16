package com.astroveda.app.data.ask

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** One answered question. [rating] is 1 (helpful), -1 (not helpful) or 0 (unrated). */
data class AskEntry(val askedAt: Long, val questionId: String, val answer: String, val rating: Int = 0)

/**
 * Answers and the one-time consent, kept on the phone only. Newest answer first, at most
 * [MAX_ENTRIES]. Compose-observable.
 */
object AskStore {
    const val MAX_ENTRIES = 50
    private const val PREFS = "ask"
    private const val KEY_ENTRIES = "entries"
    private const val KEY_CONSENT = "consent_v1"

    private var prefs: SharedPreferences? = null

    var entries by mutableStateOf<List<AskEntry>>(emptyList())
        private set

    var consented by mutableStateOf(false)
        private set

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        consented = p.getBoolean(KEY_CONSENT, false)
        entries = runCatching { decode(p.getString(KEY_ENTRIES, null)) }.getOrDefault(emptyList())
    }

    fun grantConsent() {
        consented = true
        prefs?.edit()?.putBoolean(KEY_CONSENT, true)?.apply()
    }

    fun add(entry: AskEntry) = save((listOf(entry) + entries).take(MAX_ENTRIES))

    fun rate(askedAt: Long, rating: Int) =
        save(entries.map { if (it.askedAt == askedAt) it.copy(rating = rating) else it })

    fun clear() = save(emptyList())

    /** Removes answers and consent; used when the account or app data is reset. */
    fun reset() {
        entries = emptyList()
        consented = false
        prefs?.edit()?.clear()?.apply()
    }

    private fun save(list: List<AskEntry>) {
        entries = list
        prefs?.edit()?.putString(KEY_ENTRIES, encode(list))?.apply()
    }

    private fun encode(list: List<AskEntry>): String = JSONArray().apply {
        list.forEach {
            put(JSONObject().put("t", it.askedAt).put("q", it.questionId).put("a", it.answer).put("r", it.rating))
        }
    }.toString()

    private fun decode(json: String?): List<AskEntry> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = JSONArray(json)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            AskEntry(o.getLong("t"), o.getString("q"), o.getString("a"), o.optInt("r", 0))
        }
    }
}
