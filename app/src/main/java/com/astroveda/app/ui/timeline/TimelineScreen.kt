package com.astroveda.app.ui.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.FirebaseServices
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.ui.BackButton
import com.astroveda.core.AntarFacts
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.DashaTimeline
import com.astroveda.core.Dignity
import com.astroveda.core.EclipseKind
import com.astroveda.core.MonthView
import com.astroveda.core.Phrases
import com.astroveda.core.Place
import com.astroveda.core.Relation
import com.astroveda.core.SaturnPhase
import com.astroveda.core.TimeWindow
import com.astroveda.core.TimelineArea
import com.astroveda.core.TimelineEvent
import com.astroveda.core.YearView
import com.astroveda.core.phrasesFor
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val LIFESPAN_YEARS = 80

@Composable
fun TimelineScreen(onBack: () -> Unit, onOpenPremium: (String, Int?) -> Unit) {
    val t = TimelineText.current()
    val chart = UserProfile.chart
    val config = UserProfile.chartConfig
    val city = PanchangSettings.city
    var tree by rememberSaveable { mutableStateOf(false) }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val titleBar: @Composable () -> Unit = {
        BackButton(onBack = onBack)
        Text(t.title, style = MaterialTheme.typography.headlineMedium)
    }
    val header: @Composable () -> Unit = {
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (compactHeight) titleBar()
            Text(t.intro, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (chart != null && city != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !tree, onClick = { tree = false }, label = { Text(t.calendar) })
                    FilterChip(selected = tree, onClick = { tree = true }, label = { Text(t.dashaTree) })
                }
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        if (!compactHeight) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { titleBar() }
        }
        if (chart == null || city == null) {
            header()
            Text(t.needChart, style = MaterialTheme.typography.bodyLarge)
            return@Column
        }
        val place = Place(city.lat, city.lon, city.tz)
        val isPremium by PremiumStore.isPremium.collectAsState()
        val gated = FirebaseServices.timelinePremium() && !isPremium
        val unlock = { onOpenPremium("timeline", null) }
        val unlockYear = { year: Int -> onOpenPremium("timeline", year) }
        if (tree) DashaTree(t, chart, config, place, gated, unlock, header) else Calendar(t, chart, config, place, gated, unlockYear, header)
    }
}

private class Fmt(locale: Locale, val zone: ZoneId) {
    val month = DateTimeFormatter.ofPattern("MMM", locale)
    val monthYear = DateTimeFormatter.ofPattern("MMM yyyy", locale)
    val day = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    fun day(i: Instant): String = day.format(i.atZone(zone))
    fun range(w: TimeWindow) = "${day(w.start)} – ${day(w.end)}"
}

@Composable
private fun rememberFmt(place: Place): Fmt {
    val lang = AstroSettings.language
    return remember(lang, place.tz) { Fmt(Locale(lang.code, "IN"), ZoneId.of(place.tz)) }
}

@Composable
private fun Calendar(t: TimelineStrings, chart: Chart, config: ChartConfig, place: Place, gated: Boolean, onUnlock: (Int) -> Unit, header: @Composable () -> Unit) {
    val zone = ZoneId.of(place.tz)
    val birthYear = chart.input.year
    val thisYear = LocalDate.now(zone).year
    val years = (birthYear..birthYear + LIFESPAN_YEARS).toList()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (thisYear - birthYear).coerceIn(0, years.lastIndex) + 1)
    var open by rememberSaveable { mutableStateOf(listOf(thisYear)) }
    val phrases = phrasesFor(AstroSettings.language.code)
    val fmt = rememberFmt(place)
    LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { header() }
        items(years, key = { it }) { year ->
            val locked = isYearLocked(gated, year, thisYear)
            YearCard(t, phrases, fmt, chart, config, place, year, year - birthYear, year == thisYear, year in open, locked, { onUnlock(year) }) {
                open = if (year in open) open - year else open + year
            }
        }
        item { Text(t.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp)) }
    }
}

@Composable
private fun YearCard(
    t: TimelineStrings,
    p: Phrases,
    fmt: Fmt,
    chart: Chart,
    config: ChartConfig,
    place: Place,
    year: Int,
    age: Int,
    current: Boolean,
    expanded: Boolean,
    locked: Boolean,
    onUnlock: () -> Unit,
    onToggle: () -> Unit,
) {
    val view by produceState(TimelineRepository.cachedYear(chart, config, year, place), chart, config, year, locked && !expanded) {
        if (value == null && !(locked && !expanded)) value = runCatching { TimelineRepository.year(chart, config, year, place) }
            .getOrElse { if (it is CancellationException) throw it else null }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "$year · ${t.age.replace("{n}", age.toString())}" + if (current) " · ${t.thisYear}" else "",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    view?.let { v ->
                        Text(
                            v.antars.joinToString(" → ") { (m, a) -> "${planet(p, m)}–${planet(p, a)}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (locked) Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                if (!locked) view?.let { ToneDots(it.tones) }
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            }
            if (!expanded) return@Column
            if (locked) {
                view?.let { v ->
                    val lines = lockedPreview(t, p, v)
                    Text(lines[0], style = MaterialTheme.typography.bodyMedium)
                    lines.getOrNull(1)?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedButton(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) { Text(t.unlock) }
                return@Column
            }
            val v = view ?: run {
                Text(t.loading, style = MaterialTheme.typography.bodySmall)
                return@Column
            }
            AreaLegend(t)
            ToneKey(t)
            val events by produceState<List<TimelineEvent>?>(null, chart, config, year) {
                value = runCatching { TimelineRepository.events(chart, config, year, place) }
                    .getOrElse { if (it is CancellationException) throw it else emptyList() }
            }
            var openMonth by rememberSaveable(year) { mutableStateOf(-1) }
            for (m in v.months) {
                MonthRow(t, p, fmt, m, events.orEmpty().filter { YearMonth.from(it.at.atZone(fmt.zone)) == m.month },
                    chart, config, openMonth == m.month.monthValue) {
                    openMonth = if (openMonth == m.month.monthValue) -1 else m.month.monthValue
                }
            }
        }
    }
}

@Composable
private fun MonthRow(
    t: TimelineStrings,
    p: Phrases,
    fmt: Fmt,
    m: MonthView,
    events: List<TimelineEvent>,
    chart: Chart,
    config: ChartConfig,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val monthWidth = 52.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(fmt.month.format(m.month), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.width(monthWidth))
        Column(Modifier.weight(1f)) {
            Text(m.lords.joinToString("–") { planet(p, it) }, style = MaterialTheme.typography.bodySmall)
            if (m.saturnPhase != SaturnPhase.NONE) {
                Text(t.phases[m.saturnPhase.ordinal - 1], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
        ToneDots(m.tones)
    }
    if (!expanded) return
    Column(Modifier.padding(start = monthWidth, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            t.transits.replace("{j}", p.ordHouse[m.jupiterHouse - 1]).replace("{s}", p.ordHouse[m.saturnHouse - 1]),
            style = MaterialTheme.typography.bodySmall,
        )
        TimelineArea.entries.forEach { a ->
            Text("${t.areas[a.ordinal]}: ${t.tones[m.tones.getValue(a) + 2]}", style = MaterialTheme.typography.bodySmall, color = toneColor(m.tones.getValue(a)))
        }
        Text(t.events, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
        if (events.isEmpty()) Text(t.noEvents, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        events.forEach { Text("${fmt.day(it.at)} · ${eventText(t, p, fmt, it)}", style = MaterialTheme.typography.bodySmall) }
        var read by rememberSaveable(m.month.toString()) { mutableStateOf(false) }
        OutlinedButton(onClick = { read = !read }) { Text(t.readMore) }
        if (read) AntarReading(t, p, fmt, chart, config, m.lords[0], m.lords[1], null)
    }
}

private fun eventText(t: TimelineStrings, p: Phrases, fmt: Fmt, e: TimelineEvent): String = when (e) {
    is TimelineEvent.Ingress -> (if (e.retrograde) t.stepsBack else t.enters)
        .replace("{planet}", p.planetName[e.body.displayName] ?: e.body.displayName).replace("{sign}", p.signName[e.sign])
    is TimelineEvent.Eclipse -> (if (e.kind == EclipseKind.SOLAR) t.solarEclipse else t.lunarEclipse) + if (e.visible) " (${t.visible})" else ""
    is TimelineEvent.Retrograde -> t.mercuryRetro.replace("{date}", fmt.day(e.until))
    is TimelineEvent.PeriodStart -> t.periodBegins.replace("{period}", e.lords.joinToString("–") { planet(p, it) })
}

@Composable
private fun DashaTree(t: TimelineStrings, chart: Chart, config: ChartConfig, place: Place, gated: Boolean, onUnlock: () -> Unit, header: @Composable () -> Unit) {
    val p = phrasesFor(AstroSettings.language.code)
    val fmt = rememberFmt(place)
    val dasha = remember(chart) { TimelineRepository.dasha(chart) }
    val life = remember(dasha) { DashaTimeline.life(dasha) }
    val mahas = remember(dasha) { DashaTimeline.within(dasha, life, 1) }
    val now = Instant.now()
    var openMaha by rememberSaveable { mutableStateOf(mahas.indexOfFirst { now in it.window }) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { header() }
        items(mahas.size) { i ->
            val maha = mahas[i]
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(
                containerColor = if (now in maha.window) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            )) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { openMaha = if (openMaha == i) -1 else i }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(planet(p, maha.lords[0]), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(fmt.range(maha.window), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(if (openMaha == i) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                    }
                    if (openMaha != i) return@Column
                    val antars = remember(maha) { DashaTimeline.within(dasha, maha.window, 2).filter { it.level == 2 && it.lords[0] == maha.lords[0] && it.window.overlaps(maha.window) } }
                    var openAntar by rememberSaveable(i) { mutableStateOf(antars.indexOfFirst { now in it.window }) }
                    antars.forEachIndexed { j, a ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth().clickable { openAntar = if (openAntar == j) -1 else j }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${planet(p, a.lords[0])}–${planet(p, a.lords[1])}", style = MaterialTheme.typography.bodyLarge, fontWeight = if (now in a.window) FontWeight.SemiBold else FontWeight.Normal)
                                Text(fmt.range(a.window), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(if (openAntar == j) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                        }
                        if (openAntar == j) {
                            if (gated && now !in a.window) {
                                OutlinedButton(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) { Text(t.unlock) }
                            } else {
                                AntarReading(t, p, fmt, chart, config, a.lords[0], a.lords[1], a.window)
                                Pratyantars(t, p, fmt, chart, config, dasha, a.window, a.lords)
                            }
                        }
                    }
                }
            }
        }
        item { Text(t.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp)) }
    }
}

@Composable
private fun Pratyantars(t: TimelineStrings, p: Phrases, fmt: Fmt, chart: Chart, config: ChartConfig, dasha: com.astroveda.core.Dasha, window: TimeWindow, lords: List<String>) {
    val subs = remember(window, lords) { DashaTimeline.within(dasha, window, 3).filter { it.level == 3 && it.lords.take(2) == lords } }
    Column(Modifier.padding(start = 8.dp, top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        subs.forEach { s ->
            val f by produceState<AntarFacts?>(null, s) {
                value = runCatching { TimelineRepository.antar(chart, config, s.lords[1], s.lords[2], s.window) }
                    .getOrElse { if (it is CancellationException) throw it else null }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${planet(p, s.lords[2])} · ${fmt.day(s.window.start)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                f?.let { Text(t.tones[it.verdict + 2], style = MaterialTheme.typography.labelMedium, color = toneColor(it.verdict)) }
            }
        }
    }
}

/** The antardasha's reading; [window] null means "the antar in force in this month", looked up from the dasha. */
@Composable
private fun AntarReading(t: TimelineStrings, p: Phrases, fmt: Fmt, chart: Chart, config: ChartConfig, maha: String, antar: String, window: TimeWindow?) {
    val dasha = remember(chart) { TimelineRepository.dasha(chart) }
    val w = window ?: remember(maha, antar) {
        val now = Instant.now()
        DashaTimeline.within(dasha, DashaTimeline.life(dasha), 2)
            .filter { it.level == 2 && it.lords == listOf(maha, antar) }
            .minByOrNull { kotlin.math.abs(it.window.start.epochSecond - now.epochSecond) }!!.window
    }
    val place = remember(fmt.zone) { PanchangSettings.city?.let { Place(it.lat, it.lon, it.tz) } }
    val facts by produceState<AntarFacts?>(null, maha, antar, w) {
        value = runCatching { TimelineRepository.antar(chart, config, maha, antar, w) }.getOrElse { if (it is CancellationException) throw it else null }
    }
    val months by produceState<List<MonthView>?>(null, w, place) {
        if (place == null) return@produceState
        val first = w.start.atZone(fmt.zone).year
        val last = w.end.atZone(fmt.zone).year
        value = runCatching {
            (first..last).flatMap { TimelineRepository.year(chart, config, it, place).months }
                .filter { m -> m.month.atDay(15).atStartOfDay(fmt.zone).toInstant() in w }
        }.getOrElse { if (it is CancellationException) throw it else emptyList() }
    }
    val f = facts ?: return
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${planet(p, maha)}–${planet(p, antar)} · ${fmt.range(w)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            antarLines(t, p, f).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            months?.let { ms ->
                val scored = ms.map { it to it.tones.values.sum() }
                val best = scored.filter { it.second >= 3 }.sortedByDescending { it.second }.take(3).map { it.first }.sortedBy { it.month }
                val easy = scored.filter { it.second <= -3 }.sortedBy { it.second }.take(3).map { it.first }.sortedBy { it.month }
                if (best.isNotEmpty()) Text(t.best.replace("{months}", best.joinToString(", ") { fmt.monthYear.format(it.month) }), style = MaterialTheme.typography.bodyMedium, color = toneColor(2))
                if (easy.isNotEmpty()) Text(t.easy.replace("{months}", easy.joinToString(", ") { fmt.monthYear.format(it.month) }), style = MaterialTheme.typography.bodyMedium, color = toneColor(-2))
            }
        }
    }
}

internal fun antarLines(t: TimelineStrings, p: Phrases, f: AntarFacts): List<String> {
    val a = planet(p, f.antar)
    val m = planet(p, f.maha)
    fun fill(s: String) = s.replace("{antar}", a).replace("{maha}", m)
    val out = mutableListOf(listOf(t.verdictM2, t.verdictM1, t.verdict0, t.verdict1, t.verdict2)[f.verdict + 2])
    if (f.antar != f.maha) {
        val angle = when (f.fromMaha) {
            6, 8, 12 -> t.angleHard
            1, 4, 5, 7, 9, 10, 11 -> t.angleGood
            else -> t.angleEffort
        }
        out += fill(angle).replace("{ord}", p.ordHouse[f.fromMaha - 1])
        when (f.relation) {
            Relation.FRIEND -> out += fill(t.friends)
            Relation.ENEMY -> out += fill(t.enemies)
            Relation.NEUTRAL -> Unit
        }
    }
    out += fill(t.sitsIn).replace("{ord}", p.ordHouse[f.house - 1]).replace("{area}", p.houseArea[f.house] ?: "")
    when (f.dignity) {
        Dignity.EXALTED -> out += fill(t.exalted)
        Dignity.OWN -> out += fill(t.own)
        Dignity.DEBILITATED -> out += fill(t.debilitated)
        Dignity.NEUTRAL -> Unit
    }
    if (f.combust) out += fill(t.combust)
    if (f.areas.isNotEmpty()) out += t.focus.replace("{areas}", f.areas.joinToString(", ") { t.areas[it.ordinal] })
    return out
}

private fun planet(p: Phrases, name: String) = p.planetName[name] ?: name

internal fun isYearLocked(gated: Boolean, year: Int, thisYear: Int): Boolean = gated && year != thisYear

internal fun lockedPreview(t: TimelineStrings, p: Phrases, v: YearView): List<String> {
    val out = mutableListOf(t.preview.replace("{periods}", v.antars.joinToString(", ") { (m, a) -> "${planet(p, m)}–${planet(p, a)}" }))
    v.months.firstOrNull()?.let { m ->
        out += t.transits.replace("{j}", p.ordHouse[m.jupiterHouse - 1]).replace("{s}", p.ordHouse[m.saturnHouse - 1])
    }
    return out
}

private fun toneColor(tone: Int): Color = when (tone) {
    2 -> Color(0xFF2E7D32)
    1 -> Color(0xFF66BB6A)
    0 -> Color(0xFF9E9E9E)
    -1 -> Color(0xFFF9A825)
    else -> Color(0xFFC62828)
}

internal enum class ToneShape { UP, UP_HOLLOW, ROUND, DOWN_HOLLOW, DOWN }

internal fun toneShape(tone: Int): ToneShape = when {
    tone >= 2 -> ToneShape.UP
    tone == 1 -> ToneShape.UP_HOLLOW
    tone == 0 -> ToneShape.ROUND
    tone == -1 -> ToneShape.DOWN_HOLLOW
    else -> ToneShape.DOWN
}

@Composable
private fun ToneMark(tone: Int) {
    val color = toneColor(tone)
    val shape = toneShape(tone)
    Canvas(Modifier.size(10.dp)) {
        if (shape == ToneShape.ROUND) {
            drawCircle(color)
            return@Canvas
        }
        val line = 2.dp.toPx()
        val hollow = shape == ToneShape.UP_HOLLOW || shape == ToneShape.DOWN_HOLLOW
        val inset = if (hollow) line / 2 else 0f
        val up = shape == ToneShape.UP || shape == ToneShape.UP_HOLLOW
        val base = if (up) size.height - inset else inset
        val tip = if (up) inset else size.height - inset
        val path = Path().apply {
            moveTo(inset, base)
            lineTo(size.width - inset, base)
            lineTo(size.width / 2, tip)
            close()
        }
        drawPath(path, color, style = if (hollow) Stroke(line) else Fill)
    }
}

@Composable
private fun ToneDots(tones: Map<TimelineArea, Int>) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 6.dp)) {
        TimelineArea.entries.forEach { a -> ToneMark(tones.getValue(a)) }
    }
}

@Composable
private fun ToneKey(t: TimelineStrings) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        (2 downTo -2).forEach { tone ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToneMark(tone)
                Spacer(Modifier.width(4.dp))
                Text(t.tones[tone + 2], style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun AreaLegend(t: TimelineStrings) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TimelineArea.entries.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(Modifier.width(4.dp))
                Text("${a.ordinal + 1}. ${t.areas[a.ordinal]}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
