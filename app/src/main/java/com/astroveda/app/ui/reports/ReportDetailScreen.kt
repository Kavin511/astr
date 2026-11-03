package com.astroveda.app.ui.reports

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.app.audio.TtsReader
import com.astroveda.app.audio.rememberTtsReader
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.StreakStore
import com.astroveda.app.data.TransitProvider
import com.astroveda.app.data.UserProfile
import com.astroveda.core.Reading
import com.astroveda.core.Section
import com.astroveda.core.VedicInterpreter

// ---------------------------------------------------------------------------
// ViewModel state
// ---------------------------------------------------------------------------

/** UI state for a single reading topic fetch. */
sealed class ReadingState {
    object Loading : ReadingState()
    data class Ready(val reading: Reading) : ReadingState()
    data class Error(val message: String) : ReadingState()
}

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

/** Transit-sensitive topics whose reading depends on today's planetary positions. */
private fun ReadingTopic.needsTransit(): Boolean = when (this) {
    ReadingTopic.TODAY, ReadingTopic.WEEK, ReadingTopic.MONTH,
    ReadingTopic.YEAR, ReadingTopic.SADE_SATI -> true
    else -> false
}

/** Language code the interpreter's phrase packs are keyed by. */
private fun AstroSettings.Language.interpreterCode(): String = when (this) {
    AstroSettings.Language.ENGLISH -> "en"
    AstroSettings.Language.HINDI -> "hi"
    AstroSettings.Language.BENGALI -> "bn"
    AstroSettings.Language.TELUGU -> "te"
    AstroSettings.Language.MARATHI -> "mr"
    AstroSettings.Language.TAMIL -> "ta"
    AstroSettings.Language.GUJARATI -> "gu"
    AstroSettings.Language.KANNADA -> "kn"
    AstroSettings.Language.MALAYALAM -> "ml"
    AstroSettings.Language.PUNJABI -> "pa"
    AstroSettings.Language.ODIA -> "or"
}

/**
 * Produces the reading for a single [ReadingTopic] from the deterministic,
 * on-device [VedicInterpreter] — no network, no AI, no per-reading cost. The
 * same chart always yields the same reading. Transit-sensitive topics also read
 * today's planetary positions via [TransitProvider]. Keyed by [topic.id] via
 * [ReportDetailViewModelFactory] so each topic gets its own instance.
 */
class ReportDetailViewModel(private val topic: ReadingTopic) : ViewModel() {

    var state by mutableStateOf<ReadingState>(ReadingState.Loading)
        private set

    fun fetchIfNeeded() {
        if (state !is ReadingState.Loading) return
        val chart = UserProfile.chart ?: run {
            state = ReadingState.Error("Birth details are required to generate this reading.")
            return
        }
        // Reading today's horoscope is the streak-building event (retention hook).
        if (topic == ReadingTopic.TODAY) StreakStore.recordVisitToday()
        state = runCatching {
            val transit = if (topic.needsTransit()) {
                runCatching { TransitProvider.current() }.getOrNull()
            } else null
            // Current age from the saved birth date makes readings life-stage aware.
            val age = UserProfile.birth?.let { b ->
                runCatching {
                    java.time.Period.between(
                        java.time.LocalDate.of(b.year, b.month, b.day),
                        java.time.LocalDate.now(),
                    ).years
                }.getOrNull()?.takeIf { it in 0..120 }
            }
            VedicInterpreter.interpret(chart, topic.id, transit, age, AstroSettings.language.interpreterCode())
        }.fold(
            onSuccess = { ReadingState.Ready(it) },
            onFailure = {
                Log.e("ReportDetail", "interpret() failed for ${topic.id}", it)
                ReadingState.Error("This reading couldn't be prepared. Please try again.")
            },
        )
    }

    fun retry() {
        state = ReadingState.Loading
        fetchIfNeeded()
    }

    /** Recompute (refreshes dasha/transit-based topics; natal topics are unchanged). */
    fun regenerate() {
        state = ReadingState.Loading
        fetchIfNeeded()
    }
}

/** Factory that keys ViewModel instances by topic so each reading is cached independently. */
class ReportDetailViewModelFactory(private val topic: ReadingTopic) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ReportDetailViewModel(topic) as T
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

/**
 * Full-page reading for a single [ReadingTopic].
 *
 * Back navigation: callers supply [onBack]; the composable renders a
 * "← Back" [TextButton] at the top, matching the pattern used in
 * [SettingsScreen].
 *
 * Guard: if [UserProfile.chart] is null when the composable enters
 * composition the ViewModel surfaces a message asking the user to add birth
 * details rather than crashing.
 */
@Composable
fun ReportDetailScreen(
    topic: ReadingTopic,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ReportDetailViewModel = viewModel(
        key = topic.id,
        factory = ReportDetailViewModelFactory(topic),
    )

    // rememberTtsReader() creates one TtsReader per composition and shuts it
    // down automatically via DisposableEffect when this screen leaves.
    val tts = rememberTtsReader()

    // Trigger the fetch the first time this composable enters composition.
    LaunchedEffect(topic.id) { viewModel.fetchIfNeeded() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        com.astroveda.app.ui.BackButton(onBack = onBack)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = topic.title,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = topic.blurb,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ReadingContent(
            state = viewModel.state,
            tts = tts,
            topicTitle = topic.title,
            onRetry = { viewModel.retry() },
            onRegenerate = { viewModel.regenerate() },
        )

        ReadingDisclaimer()
    }
}

// ---------------------------------------------------------------------------
// Content composables
// ---------------------------------------------------------------------------

@Composable
private fun ReadingContent(
    state: ReadingState,
    tts: TtsReader,
    topicTitle: String,
    onRetry: () -> Unit,
    onRegenerate: () -> Unit,
) {
    when (state) {
        is ReadingState.Loading -> ReadingLoadingCard()
        is ReadingState.Ready   -> ReadingTextCard(
            reading = state.reading,
            tts = tts,
            topicTitle = topicTitle,
            onRegenerate = onRegenerate,
        )
        is ReadingState.Error   -> ReadingErrorCard(message = state.message, onRetry = onRetry)
    }
}

@Composable
private fun ReadingLoadingCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                strokeWidth = 3.dp,
            )
        }
    }
}

@Composable
private fun ReadingTextCard(
    reading: Reading,
    tts: TtsReader,
    topicTitle: String,
    onRegenerate: () -> Unit,
) {
    // Flattened plain text (incl. headings) drives TTS and the share card.
    val text = remember(reading) { reading.text() }

    var showShareSheet by remember { mutableStateOf(false) }
    if (showShareSheet) {
        com.astroveda.app.ui.share.ShareCardSheet(
            title = topicTitle,
            text = text,
            personName = UserProfile.birth?.name?.takeUnless { it == "Chart" },
            onDismiss = { showShareSheet = false },
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {

            // -- Action row: Listen · Share · Regenerate ----------------------
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ListenButton(tts = tts, text = text)
                IconButton(onClick = { showShareSheet = true }) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share reading",
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onRegenerate) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Regenerate reading",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Show a non-blocking warning when the device has no voice data for
            // the chosen language. The user must install it from device settings.
            if (!tts.available) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Audio isn't available for this language on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // -- Reading body: one labelled block per section -----------------
            reading.sections.forEachIndexed { index, section ->
                ReadingSection(section = section, isFirst = index == 0)
            }
        }
    }
}

/**
 * One labelled block of a reading — a heading (unless blank) followed by its
 * body paragraphs. Uses the system font so any Indian script renders (the brand
 * font is Latin-only).
 */
@Composable
private fun ReadingSection(section: Section, isFirst: Boolean) {
    if (section.heading.isNotBlank()) {
        Text(
            text = section.heading,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
            ),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(top = if (isFirst) 0.dp else 20.dp, bottom = 8.dp),
        )
    }
    section.paragraphs.forEachIndexed { index, paragraph ->
        Text(
            text = paragraph,
            style = MaterialTheme.typography.bodyLarge.copy(
                lineHeight = 28.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
            ),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(top = if (index == 0) 0.dp else 12.dp),
        )
    }
}

/**
 * A [FilledTonalButton] that toggles TTS playback for [text].
 *
 * - Shows "Listen" (volume icon) when idle.
 * - Shows "Stop" (stop icon) while the engine is speaking.
 * - Reads [AstroSettings.language] directly; because that property is backed
 *   by [androidx.compose.runtime.mutableStateOf] this composable recomposes
 *   whenever the user changes the language in Settings.
 */
@Composable
private fun ListenButton(tts: TtsReader, text: String) {
    val language = AstroSettings.language   // Compose-observable read
    val speaking = tts.isSpeaking

    FilledTonalButton(
        onClick = {
            if (speaking) tts.stop() else tts.speak(text, language)
        },
    ) {
        Icon(
            imageVector = if (speaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = if (speaking) "Stop audio" else "Listen to reading",
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (speaking) "Stop" else "Listen",
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun ReadingErrorCard(message: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        TextButton(onClick = onRetry) {
            Text("Try again", style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ---------------------------------------------------------------------------
// Disclaimer
// ---------------------------------------------------------------------------

@Composable
private fun ReadingDisclaimer() {
    Text(
        text = "For reflective guidance only — not certainties.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}
