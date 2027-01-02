package com.astroveda.app.ui.ask

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import com.astroveda.app.ui.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.app.BuildConfig
import com.astroveda.app.LegalLinks
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.FirebaseServices
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.ask.AskAllowance
import com.astroveda.app.data.ask.AskCatalog
import com.astroveda.app.data.ask.AskEntry
import com.astroveda.app.data.ask.AskFailure
import com.astroveda.app.data.ask.AskStore
import com.astroveda.app.data.ask.AskTopic

/**
 * Ask Pushya: pick a chart-built question and read an AI answer. Users never type, so no
 * personal text reaches the model. Gated by the one-time 18+ consent and a daily allowance.
 */
@Composable
fun AskScreen(
    onOpenKundli: () -> Unit,
    onOpenPremium: (source: String) -> Unit,
    initialTopic: AskTopic? = null,
    onConsumeInitialTopic: () -> Unit = {},
    vm: AskViewModel = viewModel(),
) {
    val t = AskText.current()
    val chart = UserProfile.chart
    val premium by PremiumStore.isPremium.collectAsState()
    val limit = FirebaseServices.askDailyLimit(premium)
    @Suppress("UNUSED_VARIABLE") val tick = AskAllowance.version
    val remaining = AskAllowance.remaining(limit)
    var topic by rememberSaveable { mutableStateOf(initialTopic ?: AskTopic.DAY) }
    var reporting by rememberSaveable { mutableStateOf<Long?>(null) }
    val context = LocalContext.current

    LaunchedEffect(Unit) { Analytics.log(Analytics.Event.ASK_OPEN, mapOf("source" to (initialTopic?.name?.lowercase() ?: "tab"))) }
    LaunchedEffect(initialTopic) {
        initialTopic?.let {
            topic = it
            onConsumeInitialTopic()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t.title, style = MaterialTheme.typography.headlineMedium)
                Text(t.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when {
            chart == null -> item {
                InfoCard(t.needChart) { Button(onClick = onOpenKundli) { Text(t.createKundli) } }
            }
            !AskStore.consented -> item {
                InfoCard(t.consentBody, title = t.consentTitle) {
                    Button(onClick = { AskStore.grantConsent() }) { Text(t.consentConfirm) }
                }
            }
            else -> {
                item {
                    Text(
                        text = if (premium) t.leftPremium.replace("{n}", "$remaining")
                        else t.leftFree.replace("{n}", "$remaining").replace("{total}", "$limit"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AskTopic.entries) { tp ->
                            FilterChip(selected = tp == topic, onClick = { topic = tp }, label = { Text(t.topics.getValue(tp)) })
                        }
                    }
                }
                if (remaining <= 0) {
                    item {
                        LaunchedEffect(Unit) { Analytics.log(Analytics.Event.ASK_LIMIT_HIT, mapOf("premium" to premium)) }
                        if (premium) InfoCard(t.premiumLimit) {}
                        else InfoCard(t.limitBody, title = t.limitTitle) {
                            Button(onClick = { onOpenPremium("ask") }) { Text(t.limitCta) }
                        }
                    }
                } else {
                    items(AskCatalog.forTopic(topic), key = { it.id }) { q ->
                        OutlinedCard(
                            onClick = { vm.ask(q, limit, premium) },
                            enabled = !vm.busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(t.questions.getValue(q.id), modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                vm.pending?.let { p ->
                    item(key = "pending") {
                        AnswerCard(question = t.questions.getValue(p.question.id)) {
                            when {
                                p.failure != null -> {
                                    Text(failureText(t, p.failure), color = MaterialTheme.colorScheme.error)
                                    TextButton(onClick = { vm.dismissFailure(); vm.ask(p.question, limit, premium) }) { Text(t.retry) }
                                }
                                p.text.isEmpty() -> {
                                    Text(t.thinking, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                                else -> Text(p.text, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                items(AskStore.entries, key = { it.askedAt }) { e ->
                    AnswerCard(question = t.questions[e.questionId] ?: "") {
                        Text(e.answer, style = MaterialTheme.typography.bodyLarge)
                        AnswerActions(
                            entry = e,
                            t = t,
                            onCopy = { copy(context, e.answer) },
                            onReport = { reporting = e.askedAt },
                        )
                    }
                }
                if (AskStore.entries.isNotEmpty()) {
                    item { TextButton(onClick = { AskStore.clear() }) { Text(t.clear) } }
                }
            }
        }
        item {
            Text(t.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    reporting?.let { at ->
        val entry = AskStore.entries.firstOrNull { it.askedAt == at }
        AlertDialog(
            onDismissRequest = { reporting = null },
            title = { Text(t.reportTitle) },
            text = {
                Column {
                    listOf("wrong" to t.reasonWrong, "harmful" to t.reasonHarmful, "other" to t.reasonOther).forEach { (code, label) ->
                        TextButton(onClick = {
                            entry?.let { report(context, it, code) }
                            reporting = null
                        }) { Text(label) }
                    }
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun InfoCard(body: String, title: String? = null, action: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            Text(body, style = MaterialTheme.typography.bodyMedium)
            action()
        }
    }
}

@Composable
private fun AnswerCard(question: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(question, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            content()
        }
    }
}

@Composable
private fun AnswerActions(entry: AskEntry, t: AskStrings, onCopy: () -> Unit, onReport: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { rate(entry, if (entry.rating == 1) 0 else 1) }) {
            Icon(if (entry.rating == 1) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp, contentDescription = t.helpful)
        }
        IconButton(onClick = { rate(entry, if (entry.rating == -1) 0 else -1) }) {
            Icon(if (entry.rating == -1) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown, contentDescription = t.notHelpful)
        }
        IconButton(onClick = onCopy) { Icon(Icons.Outlined.ContentCopy, contentDescription = t.copy) }
        IconButton(onClick = onReport) { Icon(Icons.Outlined.Flag, contentDescription = t.report) }
    }
}

private fun rate(entry: AskEntry, rating: Int) {
    AskStore.rate(entry.askedAt, rating)
    if (rating != 0) Analytics.log(Analytics.Event.ASK_RATE, mapOf("question" to entry.questionId, "rating" to rating))
}

private fun failureText(t: AskStrings, f: AskFailure): String = when (f) {
    AskFailure.BUSY -> t.busy
    AskFailure.OFFLINE -> t.offline
    AskFailure.BLOCKED -> t.blocked
    AskFailure.UNAVAILABLE -> t.unavailable
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText("JeeveAstro", text))
}

/** Emails the answer text and a reason code to support; no birth details are included. */
private fun report(context: Context, entry: AskEntry, reason: String) {
    Analytics.log(Analytics.Event.ASK_REPORT, mapOf("question" to entry.questionId, "reason" to reason))
    val body = "Reason: $reason\nQuestion: ${entry.questionId}\nApp: ${BuildConfig.VERSION_NAME}\n\nAnswer:\n${entry.answer}"
    val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", LegalLinks.SUPPORT_EMAIL, null))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(LegalLinks.SUPPORT_EMAIL))
        .putExtra(Intent.EXTRA_SUBJECT, "JeeveAstro: Ask answer report")
        .putExtra(Intent.EXTRA_TEXT, body)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        copy(context, "${LegalLinks.SUPPORT_EMAIL}\n$body")
    }
}
