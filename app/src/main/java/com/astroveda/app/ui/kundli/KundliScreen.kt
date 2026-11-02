package com.astroveda.app.ui.kundli

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.core.BirthInput
import com.astroveda.core.Chart
import com.astroveda.core.DashaPeriod
import com.astroveda.core.Placement
import com.astroveda.core.VimshottariDasha
import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingGroup
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.ui.birth.BirthEntry
import com.astroveda.app.ui.birth.rememberBirthEntryState
import com.astroveda.app.ui.chart.VedicChart
import com.astroveda.app.ui.reports.ReportDetailScreen
import java.time.Instant

class KundliViewModel : ViewModel() {
    // Seed from the saved kundli so returning users see their chart on this tab
    // without re-casting (the birth form stays available to cast a new one).
    var chart by mutableStateOf(com.astroveda.app.data.UserProfile.chart)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun cast(birth: BirthInput, cityLabel: String? = null) {
        try {
            val c = Astro.engine(com.astroveda.app.data.AstroSettings.chartConfig()).computeChart(birth)
            chart = c
            com.astroveda.app.data.UserProfile.set(birth, c, cityLabel)  // ground chat + persist
            error = null
        } catch (e: Exception) {
            chart = null
            error = e.message ?: "Failed to cast chart"
        }
    }
}

@Composable
fun KundliScreen(
    modifier: Modifier = Modifier,
    viewModel: KundliViewModel = viewModel { KundliViewModel() },
    onOpenPremium: () -> Unit = {},
) {
    // Seed the form from the saved chart so "Edit birth details" opens with the
    // existing name/date/time/place pre-filled (blank on first run).
    val state = rememberBirthEntryState(
        seed = com.astroveda.app.data.UserProfile.birth,
        cityLabel = com.astroveda.app.data.UserProfile.cityLabel,
    )
    val chart = viewModel.chart
    var showForm by remember { mutableStateOf(chart == null) }
    var openReading by remember { mutableStateOf<ReadingTopic?>(null) }

    // A prediction was tapped — hand off to the full reading detail (which owns
    // its own generation, caching, audio and share), then return here on back.
    openReading?.let { topic ->
        BackHandler { openReading = null }
        ReportDetailScreen(topic = topic, onBack = { openReading = null }, modifier = modifier)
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
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(s.kundliTitle, style = MaterialTheme.typography.headlineMedium)
            Text(
                s.kundliSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (chart != null && !showForm) {
            // -- Result: basics hero + tabbed detail ------------------------
            TextButton(onClick = { showForm = true }) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.editBirthDetails)
            }
            BasicsCard(chart)
            val isPremium by PremiumStore.isPremium.collectAsState()
            KundliTabs(chart, onOpenReading = { topic ->
                if (topic.isPremium && !isPremium) onOpenPremium() else openReading = topic
            })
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
            viewModel.error?.let { ErrorCard(it) }
            if (chart != null) {
                com.astroveda.app.ui.BackButton(onBack = { showForm = false })
            }
        }
    }
}

// -- Basics (hero) ---------------------------------------------------------

@Composable
private fun BasicsCard(chart: Chart) {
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
            Text(com.astroveda.app.ui.strings().yourBasics, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicItem("Ascendant (Lagna)", asc.signEn, Modifier.weight(1f))
                BasicItem("Moon sign (Rashi)", moon?.signEn ?: "—", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicItem("Birth star (Nakshatra)", moon?.nakshatra ?: "—", Modifier.weight(1f))
                BasicItem("Sun sign", sun?.signEn ?: "—", Modifier.weight(1f))
            }
            dashaLord?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Current period", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "$it Mahadasha",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun BasicItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

// -- Tabbed detail ---------------------------------------------------------

private enum class KundliTab(val label: String) {
    PREDICTIONS("Predictions"), CHART("Chart"), PLANETS("Planets"), DASHA("Dasha"), VARGAS("Divisional")
}

@Composable
private fun KundliTabs(chart: Chart, onOpenReading: (ReadingTopic) -> Unit) {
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
        KundliTab.CHART -> ChartTabCard(chart)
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        topics.forEach { topic ->
            val locked = topic.isPremium && !isPremium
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
                    if (locked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Premium — tap to unlock",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open ${topic.title} prediction",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartTabCard(chart: Chart) {
    var showShare by remember { mutableStateOf(false) }
    if (showShare) {
        com.astroveda.app.ui.share.ChartShareSheet(
            chart = chart,
            personName = com.astroveda.app.data.UserProfile.birth?.name?.takeUnless { it == "Chart" },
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
                "Lagna: ${asc.signEn} ${"%.1f".format(asc.degreesInSign)}° · ${asc.nakshatra} pada ${asc.pada}",
                style = MaterialTheme.typography.bodyMedium,
            )
            VedicChart(chart = chart, style = AstroSettings.chartStyle, modifier = Modifier.fillMaxWidth())
            Text(
                "Ayanamsa ${"%.4f".format(chart.ayanamsa)}° (${AstroSettings.ayanamsa.label})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { showShare = true }, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share chart")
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
            Text("Planets", style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun PlanetTable(planets: List<Placement>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PlanetHeader()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        planets.forEach { PlanetRow(it) }
    }
}

@Composable
private fun PlanetHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = PlanetRowArrangement,
    ) {
        HeaderCell("Graha", WEIGHT_GRAHA)
        HeaderCell("Sign", WEIGHT_SIGN)
        HeaderCell("Deg", WEIGHT_DEG, TextAlign.End)
        HeaderCell("House", WEIGHT_HOUSE, TextAlign.End)
        HeaderCell("Nakshatra", WEIGHT_NAKSHATRA)
        HeaderCell("Pada", WEIGHT_PADA, TextAlign.End)
    }
}

@Composable
private fun PlanetRow(p: Placement) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = PlanetRowArrangement,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BodyCell(
            text = p.name,
            weight = WEIGHT_GRAHA,
            trailing = if (p.retrograde) "(R)" else null,
        )
        BodyCell(p.signEn, WEIGHT_SIGN)
        BodyCell("%.1f".format(p.degreesInSign), WEIGHT_DEG, align = TextAlign.End)
        BodyCell(p.house.toString(), WEIGHT_HOUSE, align = TextAlign.End)
        BodyCell(p.nakshatra, WEIGHT_NAKSHATRA)
        BodyCell(p.pada.toString(), WEIGHT_PADA, align = TextAlign.End)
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
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
    )
}

@Composable
private fun RowScope.BodyCell(
    text: String,
    weight: Float,
    align: TextAlign = TextAlign.Start,
    trailing: String? = null,
) {
    val label = if (trailing != null) "$text $trailing" else text
    Text(
        text = label,
        modifier = Modifier.weight(weight),
        style = MaterialTheme.typography.bodySmall,
        textAlign = align,
    )
}

// -- Dasha card ------------------------------------------------------------

@Composable
private fun DashaCard(chart: Chart) {
    val dasha = remember(chart) { VimshottariDasha.compute(chart, Instant.now()) }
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
            Text("Vimshottari Dasha", style = MaterialTheme.typography.titleMedium)

            dasha.current?.let { cur -> CurrentDashaBadge(cur.maha) }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DashaTimelineHeader()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                dasha.mahaDashas.forEach { p ->
                    DashaTimelineRow(p, highlighted = p.lord == currentLord)
                }
            }
        }
    }
}

@Composable
private fun CurrentDashaBadge(maha: DashaPeriod) {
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
                    "Current Maha Dasha",
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    "${maha.lord} · ${"%.1f".format(maha.years)} yrs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${isoDate(maha.startDate)} → ${isoDate(maha.endDate)}",
                    style = MaterialTheme.typography.bodySmall,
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = DashaRowArrangement,
    ) {
        HeaderCell("Lord", DASHA_WEIGHT_LORD)
        HeaderCell("Period", DASHA_WEIGHT_PERIOD)
        HeaderCell("Yrs", DASHA_WEIGHT_YEARS, TextAlign.End)
    }
}

@Composable
private fun DashaTimelineRow(period: DashaPeriod, highlighted: Boolean) {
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
            text = period.lord,
            modifier = Modifier.weight(DASHA_WEIGHT_LORD),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = weight,
            color = fg,
        )
        Text(
            text = "${isoDate(period.startDate)} → ${isoDate(period.endDate)}",
            modifier = Modifier.weight(DASHA_WEIGHT_PERIOD),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = weight,
            color = fg,
        )
        Text(
            text = "%.1f".format(period.years),
            modifier = Modifier.weight(DASHA_WEIGHT_YEARS),
            style = MaterialTheme.typography.bodySmall,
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
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

// -- Helpers ---------------------------------------------------------------

private fun isoDate(iso: String): String = iso.take(10)
