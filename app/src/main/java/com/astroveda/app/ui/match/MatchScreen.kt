package com.astroveda.app.ui.match

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import com.astroveda.app.data.FirebaseServices
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.planner.CriterionSection
import com.astroveda.app.data.planner.PlannerStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.astroveda.core.GunaMilan
import com.astroveda.core.KootaResult
import com.astroveda.core.MangalResult
import com.astroveda.core.MatchResult
import com.astroveda.core.Porutham
import com.astroveda.core.PoruthamMatch
import com.astroveda.core.PoruthamResult
import com.astroveda.core.phrasesFor
import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.ui.birth.BirthEntry
import com.astroveda.app.ui.birth.rememberBirthEntryState
import com.astroveda.app.ui.l10n.AppFormat

class MatchViewModel : ViewModel() {
    var result by mutableStateOf<MatchResult?>(null)
        private set
    var failed by mutableStateOf(false)
        private set
    var porutham by mutableStateOf<PoruthamResult?>(null)
        private set

    fun match(groom: BirthInput, bride: BirthInput) {
        try {
            // Honour the user's chosen ayanamsa (from Settings) instead of the
            // default Lahiri config — matches the Kundli path in KundliViewModel.
            val engine = Astro.engine(AstroSettings.chartConfig())
            val g = engine.computeChart(groom)
            val b = engine.computeChart(bride)
            result = GunaMilan.computeMatch(g, b)
            porutham = PoruthamMatch.computeMatch(g, b)
            failed = false
        } catch (e: Exception) {
            Log.w("MatchViewModel", "match failed", e)
            result = null
            porutham = null
            failed = true
        }
    }
}

@Composable
fun MatchScreen(
    modifier: Modifier = Modifier,
    viewModel: MatchViewModel = viewModel { MatchViewModel() },
    onOpenPremium: (String) -> Unit = {},
) {
    val groomState = rememberBirthEntryState()
    val brideState = rememberBirthEntryState()
    val s = com.astroveda.app.ui.strings()
    val t = MatchText.current()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Screen header — mirrors HomeScreen tone.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(s.matchTitle, style = MaterialTheme.typography.headlineMedium)
            Text(
                t.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PartnerChecklist { onOpenPremium("partner_checklist") }

        // Birth details section — BirthEntry itself renders a titled Card,
        // so we only add a section label for grouping and let the two cards
        // stack with the parent's 16.dp arrangement.
        Text(
            s.birthDetails,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BirthEntry(state = groomState, title = t.groom)
        BirthEntry(state = brideState, title = t.bride)

        val groom = groomState.toBirthInput()
        val bride = brideState.toBirthInput()
        Button(
            onClick = { if (groom != null && bride != null) viewModel.match(groom, bride) },
            enabled = groom != null && bride != null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text(
                t.checkCompatibility,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (viewModel.failed) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Text(
                    text = t.matchFailed,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        viewModel.result?.let { ResultCard(it, t) }
        viewModel.porutham?.let { PoruthamCard(it) { onOpenPremium("porutham") } }
    }
}

@Composable
private fun ResultCard(m: MatchResult, t: MatchStrings) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScoreHeadline(total = m.total, maximum = m.maximum, verdict = t.bands.getValue(m.band), t = t)

            HorizontalDivider()

            KootaBreakdown(kootas = m.kootas, t = t)

            HorizontalDivider()

            MangalSection(mangal = m.mangal, t = t)
        }
    }
}

/**
 * Big, glanceable score. Number is [headlineLarge] with amber weight; the
 * "/ 36 gunas" trailer is muted so the eye lands on the numerator. Below the
 * headline sits a linear proportion bar against `surfaceVariant`.
 */
@Composable
private fun ScoreHeadline(total: Double, maximum: Double, verdict: String, t: MatchStrings) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = AppFormat.decimal(total, 1),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = t.outOf.replace("{max}", AppFormat.decimal(maximum, 0)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        ScoreBar(total = total, maximum = maximum)

        Text(
            text = verdict,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Amber proportion bar. Clamps to [0,1] defensively; no animation to stay cheap. */
@Composable
private fun ScoreBar(total: Double, maximum: Double) {
    val fraction = if (maximum > 0.0) (total / maximum).coerceIn(0.0, 1.0).toFloat() else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

/**
 * Eight-koota table with three clearly separated columns: name (weight 1.4),
 * score chip-styled cell (weight 1.0, end-aligned), detail (weight 2.2).
 * A 12.dp `Spacer` sits between every column so text can never touch, and
 * the score is bolded to anchor scanning down the middle column.
 */
@Composable
private fun KootaBreakdown(kootas: List<KootaResult>, t: MatchStrings) {
    val phrases = phrasesFor(AstroSettings.language.code)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            t.breakdown,
            style = MaterialTheme.typography.titleMedium,
        )

        KootaHeaderRow(t)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        kootas.forEach { k ->
            KootaRow(
                name = MatchDisplay.kootaName(k, t),
                score = "${AppFormat.decimal(k.score, 1)}/${AppFormat.decimal(k.max, 0)}",
                detail = MatchDisplay.detail(k.facts, t, phrases),
            )
        }
    }
}

@Composable
private fun KootaHeaderRow(t: MatchStrings) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            t.colKoota,
            modifier = Modifier.weight(1.4f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            t.colScore,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            t.colDetail,
            modifier = Modifier.weight(2.2f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun KootaRow(name: String, score: String, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            name,
            modifier = Modifier.weight(1.4f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            score,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            detail,
            modifier = Modifier.weight(2.2f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Mangal Dosha panel. Each side gets a labelled row (Groom / Bride) with the
 * verdict bolded on the right and Mars house muted below; the overall verdict
 * closes out the section.
 */
@Composable
private fun MangalSection(mangal: MangalResult, t: MatchStrings) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t.mangalDosha, style = MaterialTheme.typography.titleMedium)

        MangalRow(
            who = t.groom,
            manglik = mangal.groomManglik,
            marsHouse = mangal.groomMarsHouse,
            t = t,
        )
        MangalRow(
            who = t.bride,
            manglik = mangal.brideManglik,
            marsHouse = mangal.brideMarsHouse,
            t = t,
        )

        Text(
            MatchDisplay.mangalVerdict(mangal, t),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MangalRow(who: String, manglik: Boolean, marsHouse: Int, t: MatchStrings) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            who,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (manglik) t.manglik else t.notManglik,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = t.marsInHouse.replace("{house}", marsHouse.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PoruthamCard(r: PoruthamResult, onOpenPremium: () -> Unit) {
    val p = PoruthamText.current()
    val isPremium by PremiumStore.isPremium.collectAsState()
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(p.title, style = MaterialTheme.typography.titleMedium)
            if (FirebaseServices.poruthamPremium() && !isPremium) {
                OutlinedButton(onClick = onOpenPremium, modifier = Modifier.fillMaxWidth()) { Text(p.unlock) }
                return@Column
            }
            val count = p.count.replace("{n}", r.matches.toString()) +
                (if (r.partials > 0) " · " + p.partly.replace("{n}", r.partials.toString()) else "")
            Text(count, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                if (r.blocked) p.blocked else p.clear,
                style = MaterialTheme.typography.bodyMedium,
                color = if (r.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider()
            Porutham.entries.forEach { k ->
                val grade = r.grades.getValue(k)
                val detail = if (k == Porutham.RAJJU) "${p.rajjus[r.groomRajju.ordinal]} / ${p.rajjus[r.brideRajju.ordinal]}" else ""
                KootaRow(name = p.names[k.ordinal], score = p.grades[grade.ordinal], detail = detail)
            }
            Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PartnerChecklist(onOpenPremium: () -> Unit) {
    val r = ReadinessText.current()
    val items by PlannerStore.dao.criteria().collectAsState(initial = null)
    val isPremium by PremiumStore.isPremium.collectAsState()
    val locked = FirebaseServices.partnerChecklistPremium() && !isPremium
    var open by rememberSaveable { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val list = items ?: emptyList()
            val must = list.filter { it.section == CriterionSection.MUST.name }
            Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                    if (must.isNotEmpty()) {
                        Text(
                            r.progress.replace("{n}", must.count { it.met }.toString()).replace("{m}", must.size.toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            }
            if (!open) return@Column
            Text(r.intro, style = MaterialTheme.typography.bodyMedium)
            if (locked) {
                OutlinedButton(onClick = onOpenPremium, modifier = Modifier.fillMaxWidth()) { Text(r.unlock) }
                return@Column
            }
            if (items != null && list.isEmpty()) {
                OutlinedButton(onClick = {
                    PlannerStore.addCriteria(CriterionSection.entries.flatMap { s -> r.suggestions[s.ordinal].map { s to it } })
                }, modifier = Modifier.fillMaxWidth()) { Text(r.suggest) }
            }
            CriterionSection.entries.forEach { section ->
                Text(r.sections[section.ordinal], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                list.filter { it.section == section.name }.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = c.met, onCheckedChange = { PlannerStore.update(c.copy(met = it)) })
                        Text(c.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { PlannerStore.remove(c) }) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                var text by rememberSaveable(section.name) { mutableStateOf("") }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = text, onValueChange = { text = it.take(140) }, placeholder = { Text(r.addHint) },
                        singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(enabled = text.isNotBlank(), onClick = {
                        PlannerStore.addCriteria(listOf(section to text.trim()))
                        text = ""
                    }) { Text(r.add) }
                }
            }
            Text(r.lastCheck, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(r.privacy, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
