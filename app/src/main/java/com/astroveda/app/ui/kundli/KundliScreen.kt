package com.astroveda.app.ui.kundli

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.astroveda.app.ui.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.core.Ayanamsa
import com.astroveda.core.BirthInput
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.BirthTimeEdge
import com.astroveda.core.EdgeKind
import com.astroveda.core.DashaPeriod
import com.astroveda.core.Placement
import com.astroveda.core.VimshottariDasha
import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingAccess
import com.astroveda.app.data.ReadingGroup
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.Viewing
import com.astroveda.app.ui.PremiumPreviewChip
import com.astroveda.app.ui.basicsHeading
import com.astroveda.app.ui.birth.BirthEntry
import com.astroveda.app.ui.birth.rememberBirthEntryState
import com.astroveda.app.ui.chart.ChartGlyphText
import com.astroveda.app.ui.chart.VedicChart
import com.astroveda.app.ui.kundli.pdf.KundliPdfSheet
import com.astroveda.app.ui.reports.ReportDetailScreen
import com.astroveda.app.ui.settings.SettingsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import kotlin.math.floor

class KundliViewModel : ViewModel() {
    var castFailed by mutableStateOf(false)
        private set

    fun cast(birth: BirthInput, cityLabel: String? = null) {
        try {
            val config = com.astroveda.app.data.AstroSettings.chartConfig()
            val c = Astro.engine(config).computeChart(birth)
            com.astroveda.app.data.UserProfile.set(birth, c, config, cityLabel)
            castFailed = false
        } catch (e: Exception) {
            Log.e("KundliViewModel", "computeChart failed", e)
            castFailed = true
        }
    }
}

@Composable
fun KundliScreen(
    modifier: Modifier = Modifier,
    viewModel: KundliViewModel = viewModel { KundliViewModel() },
    onOpenPremium: () -> Unit = {},
    onEditPerson: (String) -> Unit = {},
) {
    val viewingId = Viewing.personId
    val chart = if (viewingId != null) Viewing.chart else com.astroveda.app.data.UserProfile.chart
    val chartConfig = (if (viewingId != null) Viewing.config else com.astroveda.app.data.UserProfile.chartConfig)
        ?: com.astroveda.app.data.UserProfile.chartConfig
    val state = rememberBirthEntryState(
        seed = com.astroveda.app.data.UserProfile.birth,
        cityLabel = com.astroveda.app.data.UserProfile.cityLabel,
    )
    var showForm by remember { mutableStateOf(chart == null && viewingId == null) }
    var openReading by rememberSaveable { mutableStateOf<ReadingTopic?>(null) }
    var showPdf by rememberSaveable { mutableStateOf(false) }

    // A prediction was tapped — hand off to the full reading detail (which owns
    // its own generation, caching, audio and share), then return here on back.
    openReading?.let { topic ->
        BackHandler { openReading = null }
        ReportDetailScreen(
            topic = topic,
            onBack = { openReading = null },
            modifier = modifier,
            onOpenPremium = onOpenPremium,
        )
        return
    }

    // With a chart already cast, system back leaves the edit form rather than
    // exiting; on first run (no chart) the form is the only content, so let back
    // fall through to the tab-level handler.
    BackHandler(enabled = showForm && chart != null) { showForm = false }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val s = com.astroveda.app.ui.strings()
        val k = KundliText.current()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(s.kundliTitle, style = scriptSafe(MaterialTheme.typography.headlineMedium))
            Text(
                s.kundliSubtitle,
                style = scriptSafe(MaterialTheme.typography.bodySmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (chart != null && !showForm) {
            // -- Viewing chip (only when viewing someone else) --------------
            if (viewingId != null) {
                ViewingChip(name = Viewing.name ?: "", onBackToMe = { Viewing.backToMe() })
            }
            // -- Result: basics hero + tabbed detail ------------------------
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = {
                    if (viewingId != null) onEditPerson(viewingId) else showForm = true
                }) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.editBirthDetails, style = scriptSafe(MaterialTheme.typography.labelLarge))
                }
                TextButton(onClick = { showPdf = true }) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(k.downloadPdf, style = scriptSafe(MaterialTheme.typography.labelLarge))
                }
            }
            if (showPdf) {
                KundliPdfSheet(
                    chart = chart,
                    ayanamsa = chartConfig.ayanamsa,
                    cityLabel = if (viewingId != null) Viewing.cityLabel else null,
                    onDismiss = { showPdf = false },
                )
            }
            BasicsCard(chart, Viewing.name)
            BirthTimeNote(chart, chartConfig, Viewing.name)
            KundliTabs(chart, chartConfig.ayanamsa, onOpenReading = { topic -> openReading = topic })
        } else {
            // -- Birth-details form -----------------------------------------
            BirthEntry(state = state, title = s.birthDetails)

            val birth = state.toBirthInput()
            Button(
                onClick = { birth?.let { viewModel.cast(it, state.city?.label); showForm = false } },
                enabled = birth != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(s.castKundli, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (viewModel.castFailed) ErrorCard(k.castFailed)
            if (chart != null) {
                com.astroveda.app.ui.BackButton(onBack = { showForm = false })
            }
        }
    }
}

// -- Basics (hero) ---------------------------------------------------------

@Composable
private fun BasicsCard(chart: Chart, personName: String?) {
    val k = KundliText.current()
    val names = rememberKundliNames()
    val moon = remember(chart) { runCatching { chart.planet("Moon") }.getOrNull() }
    val sun = remember(chart) { runCatching { chart.planet("Sun") }.getOrNull() }
    val asc = chart.ascendant
    val dashaLord = remember(chart) {
        runCatching { VimshottariDasha.compute(chart, Instant.now()).current?.maha?.lord }.getOrNull()
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(com.astroveda.app.ui.strings().basicsHeading(personName), style = scriptSafe(MaterialTheme.typography.titleMedium))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicItem(k.ascendant, names.sign(asc.signIndex), Modifier.weight(1f))
                BasicItem(k.moonSign, moon?.let { names.sign(it.signIndex) } ?: "—", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicItem(k.birthStar, moon?.let { names.nakshatra(it.nakshatra) } ?: "—", Modifier.weight(1f))
                BasicItem(k.sunSign, sun?.let { names.sign(it.signIndex) } ?: "—", Modifier.weight(1f))
            }
            dashaLord?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(k.currentPeriod, style = scriptSafe(MaterialTheme.typography.bodyMedium))
                    Text(
                        k.mahadasha.fill("planet" to names.planet(it)),
                        style = scriptSafe(MaterialTheme.typography.titleSmall),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun BasicItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = scriptSafe(MaterialTheme.typography.labelSmall), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = scriptSafe(MaterialTheme.typography.titleMedium), fontWeight = FontWeight.SemiBold)
    }
}

// -- Tabbed detail ---------------------------------------------------------

private enum class KundliTab(val label: String) {
    PREDICTIONS("Predictions"), CHART("Chart"), PLANETS("Planets"), DASHA("Dasha"), VARGAS("Divisional")
}

@Composable
private fun KundliTabs(chart: Chart, ayanamsa: Ayanamsa, onOpenReading: (ReadingTopic) -> Unit) {
    val s = com.astroveda.app.ui.strings()
    // Predictions lead — most consumers want the interpretation first; the raw
    // chart, planets, dasha and vargas follow for those who want the detail.
    var tab by remember { mutableStateOf(KundliTab.PREDICTIONS) }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        KundliTab.entries.forEach { t ->
            val tabLabel = when (t) {
                KundliTab.PREDICTIONS -> s.tabPredictions
                KundliTab.CHART -> s.tabChart
                KundliTab.PLANETS -> s.tabPlanets
                KundliTab.DASHA -> s.tabDasha
                KundliTab.VARGAS -> s.tabDivisional
            }
            FilterChip(
                selected = tab == t,
                onClick = { tab = t },
                label = { Text(tabLabel) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
    when (tab) {
        KundliTab.PREDICTIONS -> PredictionsTab(onOpenReading)
        KundliTab.CHART -> ChartTabCard(chart, ayanamsa)
        KundliTab.PLANETS -> PlanetsCard(chart)
        KundliTab.DASHA -> DashaCard(chart)
        KundliTab.VARGAS -> VargaSection(chart)
    }
}

// -- Predictions tab -------------------------------------------------------
//
// Surfaces the interpretive readings for THIS chart directly on the Kundli
// page. Each card opens the full reading (personality, career, love, etc.),
// grounded in the chart above. Horoscopes stay on the Readings tab; here we
// show the life-long "Your life" predictions and chart highlights.

@Composable
private fun PredictionsTab(onOpenReading: (ReadingTopic) -> Unit) {
    val s = com.astroveda.app.ui.strings()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PredictionGroup(
            label = s.lifePredictions,
            topics = ReadingTopic.entries.filter { it.group == ReadingGroup.LIFE },
            onOpenReading = onOpenReading,
        )
        PredictionGroup(
            label = s.chartHighlights,
            topics = ReadingTopic.entries.filter { it.group == ReadingGroup.HIGHLIGHTS },
            onOpenReading = onOpenReading,
        )
    }
}

@Composable
private fun PredictionGroup(
    label: String,
    topics: List<ReadingTopic>,
    onOpenReading: (ReadingTopic) -> Unit,
) {
    val isPremium by PremiumStore.isPremium.collectAsState()
    val k = KundliText.current()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        topics.forEach { topic ->
            val preview = ReadingAccess.isPreview(topic, isPremium)
            Card(
                onClick = { onOpenReading(topic) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(topic.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            topic.blurb,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (preview) {
                        PremiumPreviewChip()
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = k.openPrediction.fill("topic" to topic.title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartTabCard(chart: Chart, ayanamsa: Ayanamsa) {
    val k = KundliText.current()
    val names = rememberKundliNames()
    val locale = rememberKundliLocale()
    var showShare by remember { mutableStateOf(false) }
    if (showShare) {
        val personName = Viewing.name
            ?: com.astroveda.app.data.UserProfile.birth?.name?.takeUnless { it == "Chart" }
        com.astroveda.app.ui.share.ChartShareSheet(
            chart = chart,
            personName = personName,
            onDismiss = { showShare = false },
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val asc = chart.ascendant
            Text(
                k.lagnaLine.fill(
                    "sign" to names.sign(asc.signIndex),
                    "degree" to KundliFormat.decimal(asc.degreesInSign, 1, locale),
                    "nakshatra" to names.nakshatra(asc.nakshatra),
                    "pada" to KundliFormat.integer(asc.pada, locale),
                ),
                style = scriptSafe(MaterialTheme.typography.bodyMedium),
            )
            val t = SettingsText.current()
            Text(t.chartStyleTitle, style = scriptSafe(MaterialTheme.typography.labelLarge))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AstroSettings.ChartStyle.entries.forEach { option ->
                    FilterChip(
                        selected = AstroSettings.chartStyle == option,
                        onClick = { AstroSettings.chartStyle = option },
                        label = { Text(t.chartStyleNames.getValue(option), style = scriptSafe(MaterialTheme.typography.labelLarge)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
            VedicChart(chart = chart, style = AstroSettings.chartStyle, modifier = Modifier.fillMaxWidth())
            Text(
                k.ayanamsaLine.fill(
                    "value" to KundliFormat.decimal(chart.ayanamsa, 4, locale),
                    "name" to (k.ayanamsaNames[ayanamsa.name] ?: ayanamsa.label),
                ),
                style = scriptSafe(MaterialTheme.typography.labelSmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { showShare = true }, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(k.shareChart, style = scriptSafe(MaterialTheme.typography.labelLarge))
            }
        }
    }
}

@Composable
private fun PlanetsCard(chart: Chart) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(com.astroveda.app.ui.strings().tabPlanets, style = scriptSafe(MaterialTheme.typography.titleMedium))
            PlanetTable(planets = chart.planets)
        }
    }
}

// -- Planet table ----------------------------------------------------------
//
// The table is a Row-with-weighted-Cells layout. Column spacing is enforced by
// Arrangement.spacedBy(12.dp) on every Row (header + each planet row), so the
// numeric House column can never visually touch the Nakshatra column even when
// Nakshatra names are long (e.g. "Purva Ashadha").

private val PlanetRowArrangement = Arrangement.spacedBy(12.dp)

// Weights sum to 6.6 — kept in one place so header and rows stay in lock-step.
private const val WEIGHT_GRAHA = 1.5f
private const val WEIGHT_SIGN = 1.3f
private const val WEIGHT_DEG = 0.9f
private const val WEIGHT_HOUSE = 0.7f
private const val WEIGHT_NAKSHATRA = 1.7f
private const val WEIGHT_PADA = 0.5f
private val PlanetWeights =
    listOf(WEIGHT_GRAHA, WEIGHT_SIGN, WEIGHT_DEG, WEIGHT_HOUSE, WEIGHT_NAKSHATRA, WEIGHT_PADA)

internal fun planetColumnWidths(headers: List<Float>, weights: List<Float>, available: Float): List<Float> {
    val shares = weights.map { it / weights.sum() * available }
    val short = headers.indices.map { (headers[it] - shares[it]).coerceAtLeast(0f) }.sum()
    val spare = headers.indices.map { (shares[it] - headers[it]).coerceAtLeast(0f) }.sum()
    if (short == 0f) return shares
    if (short >= spare) return headers
    return headers.indices.map {
        if (headers[it] >= shares[it]) headers[it] else shares[it] - (shares[it] - headers[it]) * short / spare
    }
}

@Composable
private fun PlanetTable(planets: List<Placement>) {
    val k = KundliText.current()
    val headers = listOf(k.colGraha, k.colSign, k.colDeg, k.colHouse, k.colNakshatra, k.colPada)
    val headerStyle = scriptSafe(MaterialTheme.typography.labelSmall)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints {
        val widths = with(LocalDensity.current) {
            planetColumnWidths(
                headers.map { measurer.measure(it, headerStyle, softWrap = false).size.width + 1f },
                PlanetWeights,
                constraints.maxWidth - 12.dp.toPx() * (headers.size - 1),
            ).map { floor(it).toDp() }
        }
        Column(
            modifier = Modifier.horizontalScroll(rememberScrollState()).width(IntrinsicSize.Max),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlanetHeader(headers, widths)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            planets.forEach { PlanetRow(it, widths) }
        }
    }
}

@Composable
private fun PlanetHeader(headers: List<String>, widths: List<Dp>) {
    Row(horizontalArrangement = PlanetRowArrangement) {
        headers.forEachIndexed { i, text ->
            Text(
                text = text,
                modifier = Modifier.width(widths[i]),
                style = scriptSafe(MaterialTheme.typography.labelSmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = if (i == 2 || i == 3 || i == 5) TextAlign.End else TextAlign.Start,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun PlanetRow(p: Placement, widths: List<Dp>) {
    val names = rememberKundliNames()
    val locale = rememberKundliLocale()
    val glyphs = ChartGlyphText.current()
    Row(
        horizontalArrangement = PlanetRowArrangement,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BodyCell(
            text = names.planet(p.name),
            width = widths[0],
            trailing = if (p.retrograde) glyphs.retro else null,
        )
        BodyCell(names.sign(p.signIndex), widths[1])
        BodyCell(KundliFormat.decimal(p.degreesInSign, 1, locale), widths[2], align = TextAlign.End)
        BodyCell(KundliFormat.integer(p.house, locale), widths[3], align = TextAlign.End)
        BodyCell(names.nakshatra(p.nakshatra), widths[4])
        BodyCell(KundliFormat.integer(p.pada, locale), widths[5], align = TextAlign.End)
    }
}

@Composable
private fun RowScope.HeaderCell(
    text: String,
    weight: Float,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = scriptSafe(MaterialTheme.typography.labelSmall),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
    )
}

@Composable
private fun BodyCell(
    text: String,
    width: Dp,
    align: TextAlign = TextAlign.Start,
    trailing: String? = null,
) {
    val label = if (trailing != null) "$text $trailing" else text
    Text(
        text = label,
        modifier = Modifier.width(width),
        style = scriptSafe(MaterialTheme.typography.bodySmall),
        textAlign = align,
    )
}

// -- Dasha card ------------------------------------------------------------

@Composable
private fun DashaCard(chart: Chart) {
    val dasha = remember(chart) { VimshottariDasha.compute(chart, Instant.now()) }
    val zone = remember(chart) { ZoneId.of(chart.input.tz) }
    val currentLord = dasha.current?.maha?.lord

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(KundliText.current().vimshottari, style = scriptSafe(MaterialTheme.typography.titleMedium))

            dasha.current?.let { cur -> CurrentDashaBadge(cur.maha, zone) }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DashaTimelineHeader()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                dasha.mahaDashas.forEach { p ->
                    DashaTimelineRow(p, zone, highlighted = p.lord == currentLord)
                }
            }
        }
    }
}

@Composable
private fun CurrentDashaBadge(maha: DashaPeriod, zone: ZoneId) {
    val k = KundliText.current()
    val names = rememberKundliNames()
    val locale = rememberKundliLocale()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    k.currentMaha,
                    style = scriptSafe(MaterialTheme.typography.labelSmall),
                )
                Text(
                    "${names.planet(maha.lord)} · ${k.years.fill("years" to KundliFormat.decimal(maha.years, 1, locale))}",
                    style = scriptSafe(MaterialTheme.typography.titleMedium),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${KundliFormat.date(maha.startDate, zone, locale)} → ${KundliFormat.date(maha.endDate, zone, locale)}",
                    style = scriptSafe(MaterialTheme.typography.bodySmall),
                )
            }
        }
    }
}

private val DashaRowArrangement = Arrangement.spacedBy(12.dp)

// Weights sum to 4.2 — dasha rows share their own scale.
private const val DASHA_WEIGHT_LORD = 1f
private const val DASHA_WEIGHT_PERIOD = 2.4f
private const val DASHA_WEIGHT_YEARS = 0.8f

@Composable
private fun DashaTimelineHeader() {
    val k = KundliText.current()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = DashaRowArrangement,
    ) {
        HeaderCell(k.colLord, DASHA_WEIGHT_LORD)
        HeaderCell(k.colPeriod, DASHA_WEIGHT_PERIOD)
        HeaderCell(k.colYrs, DASHA_WEIGHT_YEARS, TextAlign.End)
    }
}

@Composable
private fun DashaTimelineRow(period: DashaPeriod, zone: ZoneId, highlighted: Boolean) {
    val names = rememberKundliNames()
    val locale = rememberKundliLocale()
    val bg = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else LocalContentColor.current
    val weight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = DashaRowArrangement,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = names.planet(period.lord),
            modifier = Modifier.weight(DASHA_WEIGHT_LORD),
            style = scriptSafe(MaterialTheme.typography.bodySmall),
            fontWeight = weight,
            color = fg,
        )
        Text(
            text = "${KundliFormat.date(period.startDate, zone, locale)} → ${KundliFormat.date(period.endDate, zone, locale)}",
            modifier = Modifier.weight(DASHA_WEIGHT_PERIOD),
            style = scriptSafe(MaterialTheme.typography.bodySmall),
            fontWeight = weight,
            color = fg,
        )
        Text(
            text = KundliFormat.decimal(period.years, 1, locale),
            modifier = Modifier.weight(DASHA_WEIGHT_YEARS),
            style = scriptSafe(MaterialTheme.typography.bodySmall),
            fontWeight = weight,
            color = fg,
            textAlign = TextAlign.End,
        )
    }
}

// -- Error card ------------------------------------------------------------

@Composable
private fun ErrorCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            style = scriptSafe(MaterialTheme.typography.bodySmall),
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun BirthTimeNote(chart: Chart, config: ChartConfig, personName: String?) {
    val edges by produceState(emptyList<BirthTimeEdge>(), chart, config) {
        value = try {
            withContext(Dispatchers.Default) { Astro.engine(config).birthTimeEdges(chart) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }
    if (edges.isEmpty()) return
    val b = BirthTimeText.current().forPerson(personName)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(b.title, style = scriptSafe(MaterialTheme.typography.titleSmall), fontWeight = FontWeight.SemiBold)
            for (e in edges) {
                val line = when (e.kind) {
                    EdgeKind.LAGNA -> if (e.earlier) b.lagnaEarlier else b.lagnaLater
                    EdgeKind.MOON_NAKSHATRA -> if (e.earlier) b.moonEarlier else b.moonLater
                }
                Text(line.replace("{m}", e.minutes.toString()), style = scriptSafe(MaterialTheme.typography.bodyMedium))
            }
            Text(b.footer, style = scriptSafe(MaterialTheme.typography.bodySmall), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ViewingChip(name: String, onBackToMe: () -> Unit) {
    val t = com.astroveda.app.ui.profile.PeopleText.current()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                t.viewing.replace("{name}", name),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onBackToMe) { Text(t.backToMe) }
        }
    }
}
