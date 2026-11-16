package com.astroveda.app.ui.ask

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.TransitProvider
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.ask.AskAllowance
import com.astroveda.app.data.ask.AskClient
import com.astroveda.app.data.ask.AskContext
import com.astroveda.app.data.ask.AskEntry
import com.astroveda.app.data.ask.AskEvent
import com.astroveda.app.data.ask.AskFacts
import com.astroveda.app.data.ask.AskFailure
import com.astroveda.app.data.ask.AskPrompt
import com.astroveda.app.data.ask.AskQuestion
import com.astroveda.app.data.ask.AskStore
import com.astroveda.core.VedicInterpreter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

/** The question being answered right now: its streamed text so far, or why it failed. */
data class PendingAnswer(val question: AskQuestion, val text: String = "", val failure: AskFailure? = null)

class AskViewModel : ViewModel() {

    var pending by mutableStateOf<PendingAnswer?>(null)
        private set

    private var job: Job? = null

    val busy: Boolean get() = pending?.let { it.failure == null } == true

    /** Asks [question] when an answer is still allowed today under [limit]. */
    fun ask(question: AskQuestion, limit: Int, premium: Boolean) {
        if (busy) return
        if (AskAllowance.remaining(limit) <= 0) return
        val chart = UserProfile.chart ?: return
        pending = PendingAnswer(question)
        val started = System.currentTimeMillis()
        job = viewModelScope.launch {
            val userTurn = withContext(Dispatchers.Default) {
                val now = Instant.now()
                val transit = runCatching { TransitProvider.current(UserProfile.chartConfig, now) }.getOrNull()
                fun scores(topic: String) = runCatching {
                    VedicInterpreter.interpret(chart, topic, transit, null, "en", now).scores
                }.getOrDefault(emptyList())
                val ctx = AskContext(chart, now, transit, scores("today"), scores("month"))
                AskPrompt.userTurn(
                    EN_QUESTIONS.getValue(question.id),
                    AskFacts.build(ctx, question),
                    AstroSettings.languageInstruction(),
                )
            }
            val text = StringBuilder()
            AskClient().stream(userTurn).collect { ev ->
                when (ev) {
                    is AskEvent.Delta -> {
                        text.append(ev.text)
                        pending = PendingAnswer(question, text.toString())
                    }
                    AskEvent.Done -> {
                        AskStore.add(AskEntry(System.currentTimeMillis(), question.id, text.toString().trim()))
                        AskAllowance.recordAnswer()
                        log(question, "ok", premium, started)
                        pending = null
                    }
                    is AskEvent.Failed -> {
                        log(question, ev.reason.name.lowercase(), premium, started)
                        pending = PendingAnswer(question, failure = ev.reason)
                    }
                }
            }
        }
    }

    fun dismissFailure() {
        if (pending?.failure != null) pending = null
    }

    private fun log(q: AskQuestion, result: String, premium: Boolean, started: Long) =
        Analytics.log(
            Analytics.Event.ASK_ANSWER,
            mapOf(
                "topic" to q.topic.name.lowercase(),
                "question" to q.id,
                "result" to result,
                "premium" to premium,
                "ms" to (System.currentTimeMillis() - started),
            ),
        )

    override fun onCleared() {
        job?.cancel()
    }
}
