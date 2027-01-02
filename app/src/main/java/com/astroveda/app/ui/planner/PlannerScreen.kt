package com.astroveda.app.ui.planner

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.astroveda.app.ui.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.astroveda.app.ui.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.FirebaseServices
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.planner.GoalEntity
import com.astroveda.app.data.planner.PlannerStore
import com.astroveda.app.data.planner.StepEntity
import com.astroveda.app.ui.BackButton
import com.astroveda.app.ui.today.TimeFormat
import com.astroveda.core.Body
import com.astroveda.core.GoalKind
import com.astroveda.core.GoalPlan
import com.astroveda.core.HourQuality
import com.astroveda.core.HourSlot
import com.astroveda.core.Purpose
import com.astroveda.core.MuhurtaDay
import com.astroveda.core.Place
import com.astroveda.core.StepBack
import com.astroveda.core.phrasesFor
import com.astroveda.core.Tier
import com.astroveda.core.TimeWindow
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Free users get one goal and the first [FREE_DAYS] best days of it. */
private const val FREE_DAYS = 2

@Composable
fun PlannerScreen(onBack: () -> Unit, onOpenPremium: (String) -> Unit) {
    val t = PlannerText.current()
    val goals by PlannerStore.dao.goals().collectAsState(initial = null)
    val steps by PlannerStore.dao.steps().collectAsState(initial = emptyList())
    val isPremium by PremiumStore.isPremium.collectAsState()
    var adding by rememberSaveable { mutableStateOf(false) }
    val chart = UserProfile.chart
    val city = PanchangSettings.city

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BackButton(onBack = onBack)
        Text(t.title, style = MaterialTheme.typography.headlineMedium)
        Text(t.intro, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (chart == null || city == null) {
            Text(t.needChart, style = MaterialTheme.typography.bodyLarge)
            return@Column
        }
        val place = Place(city.lat, city.lon, city.tz)
        val list = goals ?: return@Column
        list.forEachIndexed { i, goal ->
            val kind = runCatching { GoalKind.valueOf(goal.kind) }.getOrDefault(GoalKind.CUSTOM)
            GoalCard(t, goal, kind, steps.filter { it.goalId == goal.id }, place, isPremium || i == 0, isPremium) {
                Analytics.log(Analytics.Event.PLANNER_PAYWALL_VIEW, mapOf("goal_type" to kind.name.lowercase()))
                onOpenPremium("planner")
            }
        }
        ConflictHint(t, list, place)
        val canAdd = isPremium || list.isEmpty()
        if (!canAdd) Text(t.oneFreeGoal, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = {
                if (canAdd) adding = true else {
                    Analytics.log(Analytics.Event.PLANNER_PAYWALL_VIEW, mapOf("goal_type" to "add"))
                    onOpenPremium("planner")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(t.addGoal) }
        if (list.any { it.kind != GoalKind.CUSTOM.name }) DifferCard(t, place)
        Text(t.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (adding) AddGoalDialog(t, onDismiss = { adding = false }) { kind, title ->
        PlannerStore.add(kind, title, t.steps[kind.ordinal])
        Analytics.log(Analytics.Event.GOAL_ADD, mapOf("goal_type" to kind.name.lowercase()))
        adding = false
    }
}

@Composable
private fun GoalCard(
    t: PlannerStrings,
    goal: GoalEntity,
    kind: GoalKind,
    steps: List<StepEntity>,
    place: Place,
    unlocked: Boolean,
    isPremium: Boolean,
    onPaywall: () -> Unit,
) {
    var open by rememberSaveable(goal.id) { mutableStateOf(!goal.done) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = goal.done, onCheckedChange = {
                    PlannerStore.update(goal.copy(done = it))
                    if (it) Analytics.log(Analytics.Event.GOAL_DONE, mapOf("goal_type" to kind.name.lowercase()))
                })
                Text(
                    goal.title ?: t.goalNames[kind.ordinal],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).clickable { open = !open },
                )
            }
            if (!open) return@Column
            if (!unlocked) {
                OutlinedButton(onClick = onPaywall, modifier = Modifier.fillMaxWidth()) { Text(t.unlockMore) }
                return@Column
            }
            if (kind == GoalKind.CUSTOM) {
                Text(t.noTiming, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Windows(t, kind, place, isPremium, onPaywall)
            }
            HorizontalDivider()
            Checklist(t, goal, steps)
            TextButton(onClick = { PlannerStore.remove(goal) }) { Text(t.remove) }
        }
    }
}

@Composable
private fun Windows(t: PlannerStrings, kind: GoalKind, place: Place, isPremium: Boolean, onPaywall: () -> Unit) {
    val chart = UserProfile.chart ?: return
    val config = UserProfile.chartConfig
    val zone = remember(place.tz) { ZoneId.of(place.tz) }
    val today = remember(zone) { LocalDate.now(zone) }
    val plan by produceState<GoalPlan?>(PlannerRepository.cached(chart, config, place, kind, today), chart, config, place, kind, today) {
        value = try {
            PlannerRepository.load(chart, config, place, kind, today)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val p = plan ?: run {
        Text(t.loading, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val lang = AstroSettings.language
    val locale = remember(lang) { Locale(lang.code, "IN") }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val range = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }
    var shownDays = 0
    for (w in p.windows) {
        val color = tierColor(w.tier)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f), contentColor = color) {
                    Text(
                        when (w.tier) { Tier.STRONG -> t.tierStrong; Tier.GOOD -> t.tierGood; Tier.CAUTION -> t.tierCaution },
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                Text(
                    "${range.format(w.window.start.atZone(zone))} – ${range.format(w.window.end.atZone(zone))}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            when {
                w.tier == Tier.CAUTION -> Text(t.cautionLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                w.bestDays.isEmpty() -> Text(t.noDays, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> for (d in w.bestDays) {
                    if (!isPremium && shownDays >= FREE_DAYS) break
                    shownDays++
                    DayRow(t, kind, d, TimeFormat(locale, zone, is24Hour, d.facts.date), locale, place, isPremium, onPaywall)
                }
            }
        }
    }
    if (!isPremium && p.windows.sumOf { it.bestDays.size } > FREE_DAYS) {
        OutlinedButton(onClick = onPaywall, modifier = Modifier.fillMaxWidth()) { Text(t.unlockMore) }
    }
}

@Composable
private fun DayRow(
    t: PlannerStrings,
    kind: GoalKind,
    day: MuhurtaDay,
    fmt: TimeFormat,
    locale: Locale,
    place: Place,
    isPremium: Boolean,
    onPaywall: () -> Unit,
) {
    val context = LocalContext.current
    val title = t.goalNames[kind.ordinal]
    val date = remember(locale) { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", locale) }
    var expanded by rememberSaveable(day.facts.date.toString()) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable { expanded = !expanded }) {
            Text(date.format(day.facts.date), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(t.avoidTime.replace("{time}", fmt.range(day.facts.rahuKaal)), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = {
            val start = day.facts.sunrise.toEpochMilli()
            val intent = Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, title)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, day.facts.sunset.toEpochMilli())
            try {
                context.startActivity(intent)
                Analytics.log(Analytics.Event.BEST_DAY_EXPORT, mapOf("goal_type" to kind.name.lowercase(), "target" to "calendar"))
            } catch (_: ActivityNotFoundException) {
            }
        }) { Icon(Icons.Filled.EventAvailable, contentDescription = t.addToCalendar) }
    }
    if (expanded) kind.purpose?.let {
        if (FirebaseServices.goodHoursPremium() && !isPremium) {
            OutlinedButton(onClick = onPaywall, modifier = Modifier.fillMaxWidth()) { Text(t.hoursUnlock) }
        } else {
            GoodHours(t, it, day, fmt, place)
        }
    }
}

@Composable
private fun GoodHours(t: PlannerStrings, purpose: Purpose, day: MuhurtaDay, fmt: TimeFormat, place: Place) {
    val chart = UserProfile.chart ?: return
    val config = UserProfile.chartConfig
    val slots by produceState<List<HourSlot>?>(null, chart, config, place, purpose, day.facts) {
        value = try {
            PlannerRepository.hours(chart, config, place, purpose, day.facts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val list = slots ?: return
    val good = list.filter { it.quality == HourQuality.BEST || it.quality == HourQuality.GOOD }
        .fold(mutableListOf<Pair<TimeWindow, HourQuality>>()) { acc, s ->
            val last = acc.lastOrNull()
            if (last != null && last.second == s.quality && last.first.end == s.window.start) {
                acc[acc.lastIndex] = TimeWindow(last.first.start, s.window.end) to s.quality
            } else {
                acc += s.window to s.quality
            }
            acc
        }
    Column(Modifier.padding(start = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(t.goodHours, style = MaterialTheme.typography.labelLarge)
        if (good.isEmpty()) {
            Text(t.noHours, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        for ((window, quality) in good) {
            val best = quality == HourQuality.BEST
            Text(
                "${fmt.range(window)} · ${if (best) t.hourBest else t.hourGood}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (best) FontWeight.SemiBold else FontWeight.Normal,
                color = if (best) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun Checklist(t: PlannerStrings, goal: GoalEntity, steps: List<StepEntity>) {
    var text by rememberSaveable(goal.id) { mutableStateOf("") }
    Text(t.checklist, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    for (s in steps) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = s.done, onCheckedChange = { PlannerStore.update(s.copy(done = it)) })
            Text(s.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { PlannerStore.remove(s) }) { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp)) }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = text, onValueChange = { text = it.take(140) }, placeholder = { Text(t.addStep) },
            singleLine = true, modifier = Modifier.weight(1f))
        TextButton(enabled = text.isNotBlank(), onClick = {
            PlannerStore.addStep(goal.id, text.trim())
            text = ""
        }) { Text(t.add) }
    }
}

@Composable
private fun AddGoalDialog(t: PlannerStrings, onDismiss: () -> Unit, onAdd: (GoalKind, String?) -> Unit) {
    var kind by rememberSaveable { mutableStateOf(GoalKind.JOB_SWITCH) }
    var title by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t.addGoal) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (k in GoalKind.entries) {
                    Row(Modifier.fillMaxWidth().clickable { kind = k }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = kind == k, onClick = { kind = k })
                        Text(t.goalNames[k.ordinal], style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (kind == GoalKind.CUSTOM) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, placeholder = { Text(t.customHint) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(enabled = kind != GoalKind.CUSTOM || title.isNotBlank(), onClick = {
                onAdd(kind, if (kind == GoalKind.CUSTOM) title.trim() else null)
            }) { Text(t.add) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.cancel) } },
    )
}

@Composable
private fun tierColor(tier: Tier): Color = when (tier) {
    Tier.STRONG -> Color(0xFF2E7D32)
    Tier.GOOD -> MaterialTheme.colorScheme.onPrimaryContainer
    Tier.CAUTION -> MaterialTheme.colorScheme.error
}

@Composable
private fun DifferCard(t: PlannerStrings, place: Place) {
    var open by rememberSaveable { mutableStateOf(false) }
    val config = UserProfile.chartConfig
    val zone = remember(place.tz) { ZoneId.of(place.tz) }
    val today = remember(zone) { LocalDate.now(zone) }
    val lang = AstroSettings.language
    val phrases = remember(lang) { phrasesFor(lang.code) }
    val locale = remember(lang) { Locale(lang.code, "IN") }
    val range = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
                Text(t.differTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            }
            if (!open) return@Column
            val backs by produceState<List<StepBack>?>(null, config, place, today) {
                value = try {
                    PlannerRepository.stepBacks(config, place, today)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
            Text(t.differStepBack, style = MaterialTheme.typography.bodyMedium)
            backs?.forEach { b ->
                val planet = phrases.planetName[if (b.body == Body.SATURN) "Saturn" else "Jupiter"] ?: b.body.name
                Text(
                    "$planet ↩ ${phrases.signName[b.sign]}: ${range.format(b.window.start.atZone(zone))} – ${range.format(b.window.end.atZone(zone))}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(t.differSystem, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ConflictHint(t: PlannerStrings, goals: List<GoalEntity>, place: Place) {
    val chart = UserProfile.chart ?: return
    val config = UserProfile.chartConfig
    val zone = remember(place.tz) { ZoneId.of(place.tz) }
    val today = remember(zone) { LocalDate.now(zone) }
    val timed = goals.filter { !it.done }.mapNotNull { g ->
        runCatching { GoalKind.valueOf(g.kind) }.getOrNull()?.takeIf { it.purpose != null }?.let { g to it }
    }
    if (timed.size < 2) return
    val plans by produceState<Map<Long, GoalPlan>?>(null, timed, chart, config, place, today) {
        value = try {
            timed.associate { (g, k) -> g.id to PlannerRepository.load(chart, config, place, k, today) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val loaded = plans ?: return
    fun open(id: Long) = loaded.getValue(id).windows.filter { it.tier != Tier.CAUTION }
    val firstYear = timed.associate { (g, _) -> g.id to open(g.id).firstOrNull()?.window?.start?.atZone(zone)?.year }
    val clash = timed.filter { (g, _) -> firstYear[g.id] != null }.groupBy { (g, _) -> firstYear[g.id] }
        .maxByOrNull { it.value.size }?.takeIf { it.value.size >= 2 } ?: return
    val year = clash.key ?: return
    fun name(g: GoalEntity, k: GoalKind) = g.title ?: t.goalNames[k.ordinal]
    val locale = remember(AstroSettings.language) { Locale(AstroSettings.language.code, "IN") }
    val month = remember(locale) { DateTimeFormatter.ofPattern("MMM yyyy", locale) }
    val wait = clash.value.mapNotNull { (g, k) ->
        open(g.id).firstOrNull { it.window.start.atZone(zone).year > year }?.let { Triple(g, k, it.window.start) }
    }.minByOrNull { it.third }
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t.conflictTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                t.conflictLine.replace("{goals}", clash.value.joinToString(", ") { (g, k) -> name(g, k) }).replace("{year}", year.toString()),
                style = MaterialTheme.typography.bodyMedium,
            )
            wait?.let { (g, k, at) ->
                Text(
                    t.conflictWait.replace("{goal}", name(g, k)).replace("{when}", month.format(at.atZone(zone))),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
