package com.astroveda.app.ui.reports

import com.astroveda.app.data.ask.AskTopic
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.app.audio.TtsReader
import com.astroveda.app.audio.rememberTtsReader
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingAccess
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.StreakStore
import com.astroveda.app.data.TransitProvider
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.ValueMoments
import com.astroveda.app.data.Viewing
import com.astroveda.app.data.toBirthInput
import com.astroveda.app.ui.today.TodayRepository
import com.astroveda.app.ui.today.TodayText
import com.astroveda.app.ui.today.overall
import com.astroveda.core.AreaScore
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.ChartInsights
import com.astroveda.core.DailyLucky
import com.astroveda.core.Reading
import com.astroveda.core.VedicInterpreter
import com.astroveda.core.phrasesFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// ---------------------------------------------------------------------------
// ViewModel state
// ---------------------------------------------------------------------------

/** UI state for a single reading topic fetch. */
sealed class ReadingState {
    object Loading : ReadingState()
    /** [dayLucky] is set for Today only: the Today home's lucky elements of the day. */
    data class Ready(val reading: Reading, val dayLucky: DailyLucky? = null) : ReadingState()
    /** [missingChart] when there are no birth details yet, else the interpreter failed. */
    data class Error(val missingChart: Boolean) : ReadingState()
}

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

/** Topics whose reading or header score reads today's planetary positions. */
private fun ReadingTopic.needsTransit(): Boolean = when (this) {
    ReadingTopic.FAMILY, ReadingTopic.EDUCATION, ReadingTopic.REMEDIES,
    ReadingTopic.DASHA, ReadingTopic.MANGAL_DOSHA -> false
    else -> true
}

/**
 * Produces the reading for a single [ReadingTopic] from the deterministic,
 * on-device [VedicInterpreter] — no network, no AI, no per-reading cost. The
 * same chart always yields the same reading. Transit-sensitive topics read
 * today's planetary positions from [TransitProvider] for the same instant the
 * dasha is read at, and Today's overall score is the Today home's day score
 * ([TodayRepository]) for that instant. Keyed by [topic.id] via
 * [ReportDetailViewModelFactory] so each topic gets its own instance.
 */
class ReportDetailViewModel(private val topic: ReadingTopic) : ViewModel() {

    var state by mutableStateOf<ReadingState>(ReadingState.Loading)
        private set

    /**
     * What the current [state] was computed for: language, chart, for transit
     * topics the day, and for Today the start of the Today card's current score segment.
     */
    private data class Basis(
        val language: AstroSettings.Language,
        val chart: Chart?,
        val day: LocalDate?,
        val segment: Instant? = null,
    )

    private var basis: Basis? = null
    private var job: Job? = null

    /**
     * Computes the reading unless one already exists for the current app
     * language and chart and, for transit topics, for today.
     */
    fun fetchIfNeeded() {
        val lang = AstroSettings.language
        val viewingId = Viewing.personId
        val current = if (viewingId != null) Viewing.chart else UserProfile.chart
        // Reading today's horoscope is the streak-building event (retention hook).
        // Only count the user's own readings — a chart they open for someone else
        // isn't their daily habit.
        if (topic == ReadingTopic.TODAY && current != null && viewingId == null) StreakStore.recordVisitToday()
        val config = (if (viewingId != null) Viewing.config else UserProfile.chartConfig)
            ?: UserProfile.chartConfig
        val next = Basis(
            lang,
            current,
            LocalDate.now().takeIf { topic.needsTransit() },
            current?.takeIf { topic == ReadingTopic.TODAY }?.let { todaySegment(it, config, Instant.now()) },
        )
        if (state !is ReadingState.Loading && next == basis) return
        basis = next
        job?.cancel()
        val chart = current ?: run {
            state = ReadingState.Error(missingChart = true)
            return
        }
        state = ReadingState.Loading
        job = viewModelScope.launch {
            val now = Instant.now()
            val today = if (topic == ReadingTopic.TODAY) todayOutlook(chart, config, now, lang) else null
            val dayScore = today?.first
            if (dayScore != null && basis == next) basis = next.copy(segment = todaySegment(chart, config, now))
            state = runCatching {
                val transit = if (topic.needsTransit()) {
                    runCatching { TransitProvider.current(config, now) }.getOrNull()
                } else null
                // Current age from the viewed person's (or the user's own) birth
                // date makes readings life-stage aware.
                val birthForAge = if (viewingId != null) {
                    com.astroveda.app.data.PeopleStore.get(viewingId)?.birth?.toBirthInput()
                } else UserProfile.birth
                val age = birthForAge?.let { b ->
                    runCatching {
                        java.time.Period.between(
                            java.time.LocalDate.of(b.year, b.month, b.day),
                            java.time.LocalDate.now(),
                        ).years
                    }.getOrNull()?.takeIf { it in 0..120 }
                }
                VedicInterpreter.interpret(chart, topic.id, transit, age, lang.code, now, dayScore, today?.third ?: true)
            }.fold(
                onSuccess = { ReadingState.Ready(it, today?.second) },
                onFailure = {
                    Log.e("ReportDetail", "interpret() failed for ${topic.id}", it)
                    ValueMoments.errorShown()
                    ReadingState.Error(missingChart = false)
                },
            )
        }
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

/** When the Today card's score segment at [now] began, or null when that day isn't loaded yet. */
private fun todaySegment(chart: Chart, config: ChartConfig, now: Instant): Instant? {
    val city = PanchangSettings.city ?: return null
    val date = now.atZone(ZoneId.of(city.tz)).toLocalDate()
    return TodayRepository.cached(date, city, chart, config)?.outlook?.at(now)?.from
}

/**
 * The Today home's day score at [now], lucky elements and whether the day suits
 * new starts for the Panchang city, or null when they can't be computed.
 */
private suspend fun todayOutlook(
    chart: Chart,
    config: ChartConfig,
    now: Instant,
    lang: AstroSettings.Language,
): Triple<AreaScore, DailyLucky, Boolean>? {
    val city = PanchangSettings.city ?: return null
    return try {
        val outlook = TodayRepository.load(now.atZone(ZoneId.of(city.tz)).toLocalDate(), city, chart, config).outlook
        val current = outlook.at(now)
        val score = TodayText.forLanguage(lang).overall(
            current,
            phrasesFor(lang.code),
            ChartInsights.signLord(chart.planet("Moon").signIndex),
        )
        Triple(score, outlook.lucky, current.newStarts)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("ReportDetail", "day score unavailable", e)
        null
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
 * [SettingsScreen]. [onOpenPremium] opens the paywall overlay.
 *
 * A premium topic opened by a free user is a preview: the score header and the
 * first [ReadingAccess.freeSectionCount] sections in full, the rest locked
 * behind an unlock card; Listen and Share use the free part only.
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
    onOpenPremium: () -> Unit = {},
    onAsk: ((AskTopic) -> Unit)? = null,
) {
    val viewModel: ReportDetailViewModel = viewModel(
        key = topic.id,
        factory = ReportDetailViewModelFactory(topic),
    )

    // rememberTtsReader() creates one TtsReader per composition and shuts it
    // down automatically via DisposableEffect when this screen leaves.
    val tts = rememberTtsReader()
    val t = ReadingText.current()
    val isPremium by PremiumStore.isPremium.collectAsState()
    val upgradeHint by PremiumStore.upgradeHint.collectAsState()
    val freeCount = ReadingAccess.freeSectionCount(topic, isPremium)
    val activity = LocalActivity.current
    val language = AstroSettings.language

    // Fetch on first composition, on every resume and when the app language changes.
    LifecycleResumeEffect(topic.id, language) {
        viewModel.fetchIfNeeded()
        onPauseOrDispose { }
    }

    val ready = viewModel.state is ReadingState.Ready
    var reported by rememberSaveable(topic.id) { mutableStateOf(false) }
    LaunchedEffect(topic.id, ready) {
        if (!ready || reported) return@LaunchedEffect
        reported = true
        Analytics.log(
            Analytics.Event.READING_OPEN,
            mapOf("topic" to topic.id, "preview" to (freeCount != null)),
        )
        activity?.let { ValueMoments.readingViewed(it, topic.id) }
    }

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

        when (val state = viewModel.state) {
            is ReadingState.Loading -> ReadingLoadingCard()
            is ReadingState.Ready -> ReadingBody(
                reading = state.reading,
                dayLucky = state.dayLucky,
                freeCount = freeCount,
                tts = tts,
                t = t,
                topicTitle = topic.title,
                upgradeHint = upgradeHint,
                onRegenerate = { viewModel.regenerate() },
                onOpenPremium = onOpenPremium,
            )
            is ReadingState.Error -> ReadingErrorCard(
                message = if (state.missingChart) t.needsBirthDetails else t.readingFailed,
                t = t,
                onRetry = { viewModel.retry() },
            )
        }

        val askTopic = topic.askTopic()
        if (onAsk != null && askTopic != null && viewModel.state is ReadingState.Ready) {
            androidx.compose.material3.OutlinedButton(onClick = { onAsk(askTopic) }, modifier = Modifier.fillMaxWidth()) {
                Text(com.astroveda.app.ui.ask.AskText.current().askAboutThis)
            }
        }

        ReadingDisclaimer(t)
    }
}

/** The Ask topic matching a reading, or null where no Ask questions fit it. */
private fun ReadingTopic.askTopic(): AskTopic? = when (this) {
    ReadingTopic.TODAY -> AskTopic.DAY
    ReadingTopic.CAREER -> AskTopic.CAREER
    ReadingTopic.WEALTH -> AskTopic.MONEY
    ReadingTopic.LOVE -> AskTopic.LOVE
    ReadingTopic.MARRIAGE -> AskTopic.MARRIAGE
    ReadingTopic.FAMILY -> AskTopic.FAMILY
    ReadingTopic.EDUCATION -> AskTopic.STUDIES
    ReadingTopic.DASHA -> AskTopic.DASHA
    ReadingTopic.SADE_SATI -> AskTopic.PLANETS
    ReadingTopic.PERSONALITY -> AskTopic.SELF
    ReadingTopic.HEALTH -> AskTopic.WELLBEING
    else -> null
}

// ---------------------------------------------------------------------------
// Content composables
// ---------------------------------------------------------------------------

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

/**
 * Actions, score header, lucky row and section cards of a ready reading.
 * [freeCount] (from [ReadingAccess.freeSectionCount]) splits the sections into
 * the visible part and the locked preview tail.
 */
@Composable
private fun ReadingBody(
    reading: Reading,
    dayLucky: DailyLucky?,
    freeCount: Int?,
    tts: TtsReader,
    t: ReadingStrings,
    topicTitle: String,
    upgradeHint: String?,
    onRegenerate: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    val langCode = AstroSettings.language.code
    val format = remember(langCode) { ReadingFormat(langCode) }
    val text = remember(reading, freeCount) { ReadingPreview.visibleText(reading, freeCount) }
    val locked = ReadingPreview.lockedSections(reading, freeCount)
    val headerArea = reading.scores.firstOrNull()?.area

    var showShareSheet by remember { mutableStateOf(false) }
    if (showShareSheet) {
        com.astroveda.app.ui.share.ShareCardSheet(
            title = topicTitle,
            text = text,
            personName = Viewing.name ?: UserProfile.birth?.name?.takeUnless { it == "Chart" },
            onDismiss = { showShareSheet = false },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // -- Action row: Listen · Share · Regenerate --------------------------
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ListenButton(tts = tts, text = text, t = t)
            IconButton(onClick = { showShareSheet = true }) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = t.shareDescription,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onRegenerate) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = t.regenerateDescription,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Show a non-blocking warning when the device has no voice data for
        // the chosen language. The user must install it from device settings.
        if (!tts.available) {
            Text(
                text = t.audioUnavailable,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Default),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (reading.scores.isNotEmpty()) ScoreHeader(reading.scores, t, format)
        LuckyElements.of(reading.lucky, dayLucky, t.luckyTitle, TodayText.current().luckyTitle)
            ?.let { LuckyRow(it, t, format, langCode) }

        ReadingPreview.freeSections(reading, freeCount).forEach { section ->
            SectionCard(section, t, format, showScore = section.area != null && section.area != headerArea)
        }

        if (locked.isNotEmpty()) {
            LockedSections(locked, t, format)
            UnlockCard(t, upgradeHint, onOpenPremium)
        }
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
private fun ListenButton(tts: TtsReader, text: String, t: ReadingStrings) {
    val language = AstroSettings.language   // Compose-observable read
    val speaking = tts.isSpeaking

    FilledTonalButton(
        onClick = {
            if (speaking) tts.stop() else tts.speak(text, language)
        },
    ) {
        Icon(
            imageVector = if (speaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = if (speaking) t.stopDescription else t.listenDescription,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (speaking) t.stop else t.listen,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Default),
        )
    }
}

@Composable
private fun ReadingErrorCard(message: String, t: ReadingStrings, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Default),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        TextButton(onClick = onRetry) {
            Text(t.tryAgain, style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Default))
        }
    }
}

// ---------------------------------------------------------------------------
// Disclaimer
// ---------------------------------------------------------------------------

@Composable
private fun ReadingDisclaimer(t: ReadingStrings) {
    Text(
        text = t.disclaimer,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Default),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}
