package com.astroveda.app.ui.predictions

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.Astro
import com.astroveda.app.data.PredictionClient
import com.astroveda.app.data.PredictionPeriod
import com.astroveda.app.data.UserProfile
import com.astroveda.core.BirthInput
import com.astroveda.core.Chart
import com.astroveda.core.DashaPeriod
import com.astroveda.core.SadeSatiPhase
import com.astroveda.core.Transits
import com.astroveda.core.TransitReport
import com.astroveda.core.VimshottariDasha
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// ---------------------------------------------------------------------------
// ViewModel state types
// ---------------------------------------------------------------------------

/** UI state for a single prediction period. */
sealed class PredictionState {
    object Idle : PredictionState()
    object Loading : PredictionState()
    data class Ready(val text: String) : PredictionState()
    data class Error(val message: String) : PredictionState()
}

/** Computed dasha + transit snapshot, calculated off the main thread. */
data class AstroFactors(
    val mahaDasha: DashaPeriod,
    val antarDasha: DashaPeriod?,
    val transitReport: TransitReport,
)

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

class PredictionsViewModel : ViewModel() {

    /** Currently selected forecast window. */
    var selectedPeriod by mutableStateOf(PredictionPeriod.TODAY)
        private set

    /** Astrological factors snapshot (null while first load is in progress). */
    var factors by mutableStateOf<AstroFactors?>(null)
        private set

    /**
     * Per-period AI reading cache. Prevents a refetch when the user toggles
     * between chips; cleared on [refresh].
     */
    private val cache = mutableStateMapOf<PredictionPeriod, PredictionState>()

    /** State for the currently selected period, exposed to the composable. */
    val currentState: PredictionState get() = cache[selectedPeriod] ?: PredictionState.Idle

    private val client = PredictionClient()

    init {
        refreshFactors()
    }

    fun selectPeriod(period: PredictionPeriod) {
        if (selectedPeriod == period) return
        selectedPeriod = period
        if (cache[period] == null || cache[period] is PredictionState.Error) {
            fetchPrediction(period)
        }
    }

    /** Clears cache and recomputes everything — used by a future pull-to-refresh. */
    fun refresh() {
        cache.clear()
        factors = null
        refreshFactors()
    }

    /**
     * Computes transit + dasha factors off the main thread, then triggers the
     * AI fetch for the currently selected period.
     */
    private fun refreshFactors() {
        val chart = UserProfile.chart ?: return
        viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                computeFactors(chart)
            }
            factors = computed
            fetchPrediction(selectedPeriod)
        }
    }

    /**
     * Fetches an AI prediction for [period], writing into [cache].
     * Guards against duplicate concurrent requests via the Loading state check.
     */
    fun fetchPrediction(period: PredictionPeriod) {
        val chart = UserProfile.chart ?: return
        if (cache[period] is PredictionState.Loading) return

        cache[period] = PredictionState.Loading
        viewModelScope.launch {
            // Ensure factors are available (may have been cleared by refresh).
            val f = factors ?: withContext(Dispatchers.Default) {
                computeFactors(chart)
            }.also { factors = it }

            val chartSummary = UserProfile.chartSummary() ?: ""
            val dashaSummary = buildDashaSummary(f)
            val transitSummary = buildTransitSummary(f)

            val result = runCatching {
                client.predict(period, chartSummary, dashaSummary, transitSummary)
            }

            cache[period] = result.fold(
                onSuccess = { PredictionState.Ready(it) },
                onFailure = {
                    Log.e("Predictions", "predict() threw", it)
                    PredictionState.Error(it.message ?: "An unexpected error occurred.")
                },
            )
        }
    }

    // -- Private computation helpers ----------------------------------------

    /**
     * Derives the current dasha periods and transit report from [chart].
     * Runs on [Dispatchers.Default] — never call from the main thread.
     */
    private fun computeFactors(chart: Chart): AstroFactors {
        val now = Instant.now()

        // Vimshottari dasha
        val dasha = VimshottariDasha.compute(chart, now)
        val mahaDasha = dasha.current?.maha ?: dasha.mahaDashas.first()
        val antarDasha = dasha.current?.antarDashas?.find { period ->
            val start = OffsetDateTime.parse(period.startDate).toInstant()
            val end   = OffsetDateTime.parse(period.endDate).toInstant()
            !now.isBefore(start) && now.isBefore(end)
        }

        // Current-moment transits: cast a transit chart at the present UTC
        // instant using the natal coordinates, then extract planet longitudes.
        val transitReport = runCatching {
            val nowUtc = LocalDateTime.now(ZoneOffset.UTC)
            val nowBirth = BirthInput(
                year   = nowUtc.year,
                month  = nowUtc.monthValue,
                day    = nowUtc.dayOfMonth,
                hour   = nowUtc.hour,
                minute = nowUtc.minute,
                second = nowUtc.second,
                tz     = "UTC",
                lat    = chart.input.lat,
                lon    = chart.input.lon,
                name   = "Transit",
            )
            val transitChart = Astro.engine(AstroSettings.chartConfig()).computeChart(nowBirth)
            val longitudes = transitChart.planets.associate { it.name to it.longitude }
            Transits.report(chart, longitudes)
        }.getOrElse { t ->
            Log.e("Predictions", "transit computation failed", t)
            TransitReport(sadeSati = SadeSatiPhase.NONE, sadeSatiNote = "", hits = emptyList())
        }

        return AstroFactors(
            mahaDasha    = mahaDasha,
            antarDasha   = antarDasha,
            transitReport = transitReport,
        )
    }

    private fun buildDashaSummary(f: AstroFactors): String = buildString {
        val mahaEnd = runCatching {
            OffsetDateTime.parse(f.mahaDasha.endDate)
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        }.getOrElse { f.mahaDasha.endDate.take(10) }
        append("Maha Dasha: ${f.mahaDasha.lord} (until $mahaEnd).")
        f.antarDasha?.let { antar ->
            val antarEnd = runCatching {
                OffsetDateTime.parse(antar.endDate)
                    .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            }.getOrElse { antar.endDate.take(10) }
            append("\nAntar Dasha: ${antar.lord} (until $antarEnd).")
        }
    }.trim()

    private fun buildTransitSummary(f: AstroFactors): String = buildString {
        val report = f.transitReport
        if (report.sadeSati != SadeSatiPhase.NONE) {
            append("Sade Sati ${report.sadeSati.name.lowercase().replaceFirstChar { it.uppercase() }} phase.\n")
            append(report.sadeSatiNote)
            append("\n\n")
        }
        report.hits.forEach { hit ->
            append("${hit.planet} in ${hit.transitSign} (house ${hit.houseFromMoon} from Moon): ")
            append("${hit.note}\n")
        }
    }.trim()
}

// ---------------------------------------------------------------------------
// Screen entry-point
// ---------------------------------------------------------------------------

@Composable
fun PredictionsScreen(
    modifier: Modifier = Modifier,
    viewModel: PredictionsViewModel = viewModel { PredictionsViewModel() },
) {
    val chart = UserProfile.chart

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader()

        if (chart == null) {
            EmptyState()
        } else {
            PeriodSelector(
                selected = viewModel.selectedPeriod,
                onSelect = { viewModel.selectPeriod(it) },
            )

            viewModel.factors?.let { AstroFactorsCard(factors = it) }

            AiReadingCard(
                period = viewModel.selectedPeriod,
                state  = viewModel.currentState,
                onRetry = { viewModel.fetchPrediction(viewModel.selectedPeriod) },
            )

            AiDisclaimer()
        }
    }
}

// ---------------------------------------------------------------------------
// Screen header
// ---------------------------------------------------------------------------

@Composable
private fun ScreenHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Predictions", style = MaterialTheme.typography.headlineMedium)
        Text(
            "AI-generated forecasts grounded in your Vedic chart.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Empty state (no kundli cast yet)
// ---------------------------------------------------------------------------

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Cast your kundli in the Kundli tab to see predictions.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Period selector chips
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodSelector(
    selected: PredictionPeriod,
    onSelect: (PredictionPeriod) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement   = Arrangement.spacedBy(8.dp),
    ) {
        PredictionPeriod.entries.forEach { period ->
            FilterChip(
                selected = selected == period,
                onClick  = { onSelect(period) },
                label    = {
                    Text(period.label, style = MaterialTheme.typography.labelLarge)
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor     = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Astrological factors card
// ---------------------------------------------------------------------------

@Composable
private fun AstroFactorsCard(factors: AstroFactors) {
    Card(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(16.dp),
        colors    = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Your Astrological Factors",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Dasha
            FactorSection(title = "Vimshottari Dasha") {
                FactorRow(label = "Maha Dasha",  value = factors.mahaDasha.lord)
                factors.antarDasha?.let { antar ->
                    FactorRow(label = "Antar Dasha", value = antar.lord)
                }
            }

            // Sade Sati — only shown when active
            val sadeSati = factors.transitReport.sadeSati
            if (sadeSati != SadeSatiPhase.NONE) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FactorSection(title = "Sade Sati") {
                    val phaseLabel = when (sadeSati) {
                        SadeSatiPhase.RISING  -> "Rising phase"
                        SadeSatiPhase.PEAK    -> "Peak phase"
                        SadeSatiPhase.SETTING -> "Setting phase"
                        SadeSatiPhase.NONE    -> ""
                    }
                    FactorRow(label = "Phase", value = phaseLabel)
                    val note = factors.transitReport.sadeSatiNote
                    if (note.isNotEmpty()) {
                        Text(
                            note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Notable transit hits
            val hits = factors.transitReport.hits
            if (hits.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FactorSection(title = "Notable Transits") {
                    hits.forEach { hit ->
                        FactorRow(
                            label = "${hit.planet} in ${hit.transitSign}",
                            value = "House ${hit.houseFromMoon} from Moon",
                        )
                        Text(
                            hit.note,
                            style  = MaterialTheme.typography.bodySmall,
                            color  = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FactorSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style      = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color      = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
private fun FactorRow(label: String, value: String) {
    Row(
        modifier             = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style    = MaterialTheme.typography.bodyMedium,
            color    = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style      = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color      = MaterialTheme.colorScheme.onSurface,
        )
    }
}

// ---------------------------------------------------------------------------
// AI reading card
// ---------------------------------------------------------------------------

@Composable
private fun AiReadingCard(
    period: PredictionPeriod,
    state: PredictionState,
    onRetry: () -> Unit,
) {
    ElevatedCard(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(16.dp),
        colors    = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${period.label} Reading",
                    style      = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color      = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier   = Modifier.weight(1f),
                )
                AiBadge()
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
            )

            when (state) {
                // Idle triggers a fetch automatically via LaunchedEffect.
                is PredictionState.Idle -> {
                    LoadingContent()
                    LaunchedEffect(period) { onRetry() }
                }
                is PredictionState.Loading -> LoadingContent()
                is PredictionState.Ready   -> ReadingContent(text = state.text)
                is PredictionState.Error   -> ErrorContent(message = state.message, onRetry = onRetry)
            }
        }
    }
}

@Composable
private fun ReadingContent(text: String) {
    Text(
        text  = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

@Composable
private fun LoadingContent() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier    = Modifier.size(32.dp),
            color       = MaterialTheme.colorScheme.onSecondaryContainer,
            strokeWidth = 3.dp,
        )
    }
}

@Composable
private fun ErrorContent(message: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color  = MaterialTheme.colorScheme.errorContainer,
            shape  = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text     = message,
                color    = MaterialTheme.colorScheme.onErrorContainer,
                style    = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        TextButton(onClick = onRetry) {
            Text("Retry", style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ---------------------------------------------------------------------------
// Shared small composables
// ---------------------------------------------------------------------------

/**
 * Small "AI" badge matching the style used in [ChatScreen].
 * Placed next to the reading card's title to set honest AI expectations.
 */
@Composable
private fun AiBadge() {
    val badgeColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f)
    Box(
        modifier = Modifier
            .wrapContentSize()
            .clip(RoundedCornerShape(4.dp))
            .background(badgeColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            "AI",
            style      = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color      = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun AiDisclaimer() {
    Text(
        text      = "Predictions are AI-generated based on Vedic astrology factors and are " +
                    "for reflective guidance only — not certainties.",
        style     = MaterialTheme.typography.labelSmall,
        color     = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier  = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    )
    Spacer(Modifier.height(8.dp))
}
