package com.astroveda.app.ui.match

import android.content.Intent
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import java.time.LocalDate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.astroveda.app.ui.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.astroveda.app.ui.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.FirebaseServices
import com.astroveda.app.data.PeopleOps
import com.astroveda.app.data.PeopleStore
import com.astroveda.app.data.Person
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.planner.CriterionSection
import com.astroveda.app.data.planner.PlannerStore
import com.astroveda.app.data.toBirthInput
import com.astroveda.app.data.toSavedBirth
import kotlinx.coroutines.launch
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
import com.astroveda.app.ui.kundli.rememberKundliNames
import com.astroveda.core.AstroConstants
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
import com.astroveda.app.ui.birth.BirthEntryState
import com.astroveda.app.ui.birth.BirthEntryStateSaver
import com.astroveda.app.ui.l10n.AppFormat
import com.astroveda.app.ui.share.MatchShareSheet
import com.astroveda.app.ui.share.MatchShareText
import com.astroveda.app.ui.share.ShareText

class MatchViewModel : ViewModel() {
    var result by mutableStateOf<MatchResult?>(null)
        private set
    var failed by mutableStateOf(false)
        private set
    var porutham by mutableStateOf<PoruthamResult?>(null)
        private set

    var starOnly by mutableStateOf(false)
        private set

    fun match(groom: MatchSide, bride: MatchSide) {
        try {
            // Honour the user's chosen ayanamsa (from Settings) instead of the
            // default Lahiri config — matches the Kundli path in KundliViewModel.
            val engine = Astro.engine(AstroSettings.chartConfig())
            if (groom is MatchSide.Birth && bride is MatchSide.Birth) {
                val g = engine.computeChart(groom.input)
                val b = engine.computeChart(bride.input)
                result = GunaMilan.computeMatch(g, b)
                porutham = PoruthamMatch.computeMatch(g, b)
                starOnly = false
            } else {
                fun moon(side: MatchSide): Pair<Int, Int> = when (side) {
                    is MatchSide.Birth -> engine.computeChart(side.input).planet("Moon").let { it.nakshatraIndex to it.signIndex }
                    is MatchSide.Star -> side.nakshatra to side.sign
                }
                val (gn, gs) = moon(groom)
                val (bn, bs) = moon(bride)
                result = null
                porutham = PoruthamMatch.compute(bn, bs, gn, gs)
                starOnly = true
            }
            failed = false
        } catch (e: Exception) {
            Log.w("MatchViewModel", "match failed", e)
            result = null
            porutham = null
            starOnly = false
            failed = true
        }
    }
}

/** What is known about one side of a match: full birth details, or only the Moon's star and sign. */
sealed class MatchSide {
    data class Birth(val input: BirthInput) : MatchSide()
    data class Star(val nakshatra: Int, val sign: Int) : MatchSide()
}

/** Who a match-screen side is drawn from. */
sealed class MatchSource {
    object Me : MatchSource()
    data class Saved(val personId: String) : MatchSource()
    object Typed : MatchSource()
    object StarOnly : MatchSource()
}

internal fun MatchSource.toChoice(): String = when (this) {
    is MatchSource.Me -> "me"
    is MatchSource.Saved -> "saved:$personId"
    is MatchSource.Typed -> "typed"
    is MatchSource.StarOnly -> "star"
}

internal fun resolveMatchSource(
    choice: String?,
    default: MatchSource,
    hasMe: Boolean,
    peopleIds: List<String>,
): MatchSource = when {
    choice == null -> default
    choice == "me" && hasMe -> MatchSource.Me
    choice == "star" -> MatchSource.StarOnly
    choice.startsWith("saved:") && choice.removePrefix("saved:") in peopleIds ->
        MatchSource.Saved(choice.removePrefix("saved:"))
    else -> MatchSource.Typed
}

internal fun resolveMatchSides(
    groomChoice: String?,
    brideChoice: String?,
    hasMe: Boolean,
    peopleIds: List<String>,
): Pair<MatchSource, MatchSource> =
    resolveMatchSource(groomChoice, MatchSource.Typed, hasMe, peopleIds) to
        resolveMatchSource(brideChoice, MatchSource.Typed, hasMe, peopleIds)

@Composable
fun MatchScreen(
    modifier: Modifier = Modifier,
    viewModel: MatchViewModel = viewModel { MatchViewModel() },
    onOpenPremium: (String) -> Unit = {},
) {
    val groomTyped = rememberSaveable(saver = BirthEntryStateSaver) { BirthEntryState() }
    val brideTyped = rememberSaveable(saver = BirthEntryStateSaver) { BirthEntryState() }
    val s = com.astroveda.app.ui.strings()
    val t = MatchText.current()
    val people by PeopleStore.people.collectAsState()
    val isPremium by PremiumStore.isPremium.collectAsState()

    var groomChoice by rememberSaveable { mutableStateOf<String?>(null) }
    var brideChoice by rememberSaveable { mutableStateOf<String?>(null) }
    val hasMe = UserProfile.birth != null
    val peopleIds = people.map { it.id }
    val (groomSrc, brideSrc) = resolveMatchSides(groomChoice, brideChoice, hasMe, peopleIds)
    var groomStar by rememberSaveable { mutableStateOf<Int?>(null) }
    var groomSign by rememberSaveable { mutableStateOf<Int?>(null) }
    var brideStar by rememberSaveable { mutableStateOf<Int?>(null) }
    var brideSign by rememberSaveable { mutableStateOf<Int?>(null) }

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

        Text(
            s.birthDetails,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SideChooser(
            label = t.groom,
            source = groomSrc,
            people = people,
            typedState = groomTyped,
            star = groomStar,
            sign = groomSign,
            onStar = { groomStar = it },
            onSign = { groomSign = it },
            onChange = {
                groomChoice = it.toChoice()
                if (it == MatchSource.Me && brideSrc == MatchSource.Me) brideChoice = MatchSource.Typed.toChoice()
            },
        )
        SideChooser(
            label = t.bride,
            source = brideSrc,
            people = people,
            typedState = brideTyped,
            star = brideStar,
            sign = brideSign,
            onStar = { brideStar = it },
            onSign = { brideSign = it },
            onChange = {
                brideChoice = it.toChoice()
                if (it == MatchSource.Me && groomSrc == MatchSource.Me) groomChoice = MatchSource.Typed.toChoice()
            },
        )

        val groom = sideFor(groomSrc, groomTyped, groomStar, groomSign)
        val bride = sideFor(brideSrc, brideTyped, brideStar, brideSign)
        val focusManager = LocalFocusManager.current
        val resultView = remember { BringIntoViewRequester() }
        var resultRequest by remember { mutableStateOf(0) }
        var groomTimeUnknown by rememberSaveable { mutableStateOf(false) }
        var brideTimeUnknown by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(resultRequest) {
            if (resultRequest > 0) {
                delay(300)
                resultView.bringIntoView()
            }
        }
        Button(
            onClick = {
                if (groom != null && bride != null) {
                    focusManager.clearFocus()
                    viewModel.match(groom, bride)
                    groomTimeUnknown = groomSrc == MatchSource.Typed && groomTyped.timeUnknown
                    brideTimeUnknown = brideSrc == MatchSource.Typed && brideTyped.timeUnknown
                    resultRequest++
                }
            },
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

        if (viewModel.result != null) {
            SaveTypedSideRow(
                groomTyped = groomSrc == MatchSource.Typed,
                brideTyped = brideSrc == MatchSource.Typed,
                groomState = groomTyped,
                brideState = brideTyped,
                isPremium = isPremium,
                onOpenPremium = { onOpenPremium("match_save") },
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

        viewModel.result?.let {
            Box(Modifier.bringIntoViewRequester(resultView)) { ResultCard(it, t, groomTimeUnknown, brideTimeUnknown) }
        }
        if (viewModel.starOnly) {
            Card(
                modifier = Modifier.fillMaxWidth().bringIntoViewRequester(resultView),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(StarMatchText.current().skipped, style = MaterialTheme.typography.bodyMedium)
                    MatchDisplay.timeNotes(groomTimeUnknown, brideTimeUnknown, t).forEach { note ->
                        Text(
                            note,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        viewModel.porutham?.let { PoruthamCard(it) { onOpenPremium("porutham") } }
        viewModel.result?.let { ShareResultButton(it, viewModel.porutham, t, isPremium) }
    }
}

@Composable
private fun ShareResultButton(m: MatchResult, porutham: PoruthamResult?, t: MatchStrings, isPremium: Boolean) {
    val context = LocalContext.current
    val st = ShareText.current()
    val p = PoruthamText.current()
    val s = com.astroveda.app.ui.strings()
    val poruthamLocked = FirebaseServices.poruthamPremium() && !isPremium
    Button(
        onClick = {
            val poruthamLine = porutham?.takeUnless { poruthamLocked }?.let { r ->
                MatchShareText.poruthamLine(p, r.matches, r.partials)
            }
            val text = MatchShareText.format(
                title = s.matchTitle,
                lines = listOfNotNull(
                    t.outOf.replace("{max}", AppFormat.decimal(m.maximum, 0)).let {
                        "${AppFormat.decimal(m.total, 1)} $it · ${t.bands.getValue(m.band)}"
                    },
                    "${t.mangalDosha}: ${MatchDisplay.mangalVerdict(m.mangal, t)}",
                    poruthamLine,
                ),
                footer = st.todayShareFooter,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, st.shareResult))
            Analytics.log(Analytics.Event.SHARE_CARD, mapOf("kind" to "match_text"))
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(st.shareResult, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
    var showCard by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(
        onClick = { showCard = true },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Text(st.shareImage, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
    if (showCard) {
        MatchShareSheet(
            content = MatchShareText.card(s.matchTitle, t, p, m, porutham?.takeUnless { poruthamLocked }),
            onDismiss = { showCard = false },
        )
    }
}

@Composable
private fun ResultCard(m: MatchResult, t: MatchStrings, groomTimeUnknown: Boolean, brideTimeUnknown: Boolean) {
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

            MangalSection(
                mangal = m.mangal,
                t = t,
                groomApproximate = groomTimeUnknown,
                brideApproximate = brideTimeUnknown,
            )

            MatchDisplay.timeNotes(groomTimeUnknown, brideTimeUnknown, t).forEach { note ->
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
            }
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
                color = MaterialTheme.colorScheme.onPrimaryContainer,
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
private fun MangalSection(mangal: MangalResult, t: MatchStrings, groomApproximate: Boolean, brideApproximate: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t.mangalDosha, style = MaterialTheme.typography.titleMedium)

        MangalRow(
            who = t.groom,
            manglik = mangal.groomManglik,
            marsHouse = mangal.groomMarsHouse,
            approximate = groomApproximate,
            t = t,
        )
        MangalRow(
            who = t.bride,
            manglik = mangal.brideManglik,
            marsHouse = mangal.brideMarsHouse,
            approximate = brideApproximate,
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
private fun MangalRow(who: String, manglik: Boolean, marsHouse: Int, approximate: Boolean, t: MatchStrings) {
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
                text = MatchDisplay.manglikLabel(manglik, approximate, t),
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
            Text(count, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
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

/** The "Choose: Me / saved people / Type details" chip row for one side. */
@Composable
private fun SideChooser(
    label: String,
    source: MatchSource,
    people: List<Person>,
    typedState: com.astroveda.app.ui.birth.BirthEntryState,
    star: Int?,
    sign: Int?,
    onStar: (Int?) -> Unit,
    onSign: (Int?) -> Unit,
    onChange: (MatchSource) -> Unit,
) {
    val pt = com.astroveda.app.ui.profile.PeopleText.current()
    val st = StarMatchText.current()
    val names = rememberKundliNames()
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            // Chip row: Me, each saved person, Type details.
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (UserProfile.birth != null) {
                    FilterChip(
                        selected = source is MatchSource.Me,
                        onClick = { onChange(MatchSource.Me) },
                        label = { Text(pt.me) },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = source is MatchSource.Me,
                            borderColor = MaterialTheme.colorScheme.outline,
                        ),
                    )
                }
                people.forEach { p ->
                    FilterChip(
                        selected = source is MatchSource.Saved && source.personId == p.id,
                        onClick = { onChange(MatchSource.Saved(p.id)) },
                        label = { Text(p.displayNameForMatch(pt)) },
                    )
                }
                FilterChip(
                    selected = source is MatchSource.Typed,
                    onClick = { onChange(MatchSource.Typed) },
                    label = { Text(pt.typeDetails) },
                )
                FilterChip(
                    selected = source is MatchSource.StarOnly,
                    onClick = { onChange(MatchSource.StarOnly) },
                    label = { Text(st.chip) },
                )
            }
            if (source is MatchSource.Me) {
                UserProfile.birth?.let { b ->
                    val name = b.name.trim().takeUnless { it.isEmpty() || it == "Chart" }
                    val date = AppFormat.date(LocalDate.of(b.year, b.month, b.day), AstroSettings.language)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (name != null) {
                            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            date,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (source is MatchSource.Typed) {
                BirthEntry(state = typedState, title = null)
            }
            if (source is MatchSource.StarOnly) {
                Text(st.star, style = MaterialTheme.typography.labelLarge)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AstroConstants.NAKSHATRAS.forEachIndexed { n, name ->
                        FilterChip(
                            selected = star == n,
                            onClick = {
                                onStar(n)
                                onSign(PoruthamMatch.signsOf(n).singleOrNull())
                            },
                            label = { Text(names.nakshatra(name)) },
                        )
                    }
                }
                Text(st.rasi, style = MaterialTheme.typography.labelLarge)
                if (star == null) {
                    Text(
                        st.pickStar,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PoruthamMatch.signsOf(star).forEach { i ->
                            FilterChip(
                                selected = sign == i,
                                onClick = { onSign(i) },
                                label = { Text(names.sign(i)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Person.displayNameForMatch(pt: com.astroveda.app.ui.profile.PeopleStrings): String =
    birth.name.trim().takeUnless { it.isEmpty() || it == "Chart" }
        ?: relation?.trim()?.takeIf { it.isNotBlank() }
        ?: pt.people

private fun sideFor(
    source: MatchSource,
    typed: com.astroveda.app.ui.birth.BirthEntryState,
    star: Int?,
    sign: Int?,
): MatchSide? = when (source) {
    is MatchSource.Me -> UserProfile.birth?.let { MatchSide.Birth(it) }
    is MatchSource.Saved -> PeopleStore.get(source.personId)?.birth?.toBirthInput()?.let { MatchSide.Birth(it) }
    is MatchSource.Typed -> typed.toBirthInput()?.let { MatchSide.Birth(it) }
    is MatchSource.StarOnly -> if (star != null && sign != null) MatchSide.Star(star, sign) else null
}

/** Prompt to save a side that was typed by hand, once a match has been produced. */
@Composable
private fun SaveTypedSideRow(
    groomTyped: Boolean,
    brideTyped: Boolean,
    groomState: com.astroveda.app.ui.birth.BirthEntryState,
    brideState: com.astroveda.app.ui.birth.BirthEntryState,
    isPremium: Boolean,
    onOpenPremium: () -> Unit,
) {
    val pt = com.astroveda.app.ui.profile.PeopleText.current()
    val scope = rememberCoroutineScope()
    val canAdd = PeopleStore.canAdd(isPremium)
    val groomBirth = groomState.toBirthInput().takeIf { groomTyped }
    val brideBirth = brideState.toBirthInput().takeIf { brideTyped }
    if (groomBirth == null && brideBirth == null) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        groomBirth?.let { b ->
            SaveToPeopleButton(
                name = b.name.takeUnless { it == "Chart" } ?: "",
                city = groomState.city?.label,
                birth = b,
                canAdd = canAdd,
                onOpenPremium = onOpenPremium,
                scope = scope,
                pt = pt,
            )
        }
        brideBirth?.let { b ->
            SaveToPeopleButton(
                name = b.name.takeUnless { it == "Chart" } ?: "",
                city = brideState.city?.label,
                birth = b,
                canAdd = canAdd,
                onOpenPremium = onOpenPremium,
                scope = scope,
                pt = pt,
            )
        }
    }
}

@Composable
private fun SaveToPeopleButton(
    name: String,
    city: String?,
    birth: BirthInput,
    canAdd: Boolean,
    onOpenPremium: () -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
    pt: com.astroveda.app.ui.profile.PeopleStrings,
) {
    val people by PeopleStore.people.collectAsState()
    val saved = people.any { it.birth == birth.toSavedBirth() }
    val label = pt.saveToPeople.replace("{name}", name.ifBlank { pt.me })
    OutlinedButton(
        onClick = {
            if (!canAdd) {
                onOpenPremium()
                return@OutlinedButton
            }
            val person = Person(
                id = PeopleOps.newId(),
                birth = birth.toSavedBirth(),
                ayanamsa = AstroSettings.chartConfig().ayanamsa.name,
                cityLabel = city,
            )
            scope.launch { PeopleStore.add(person) }
        },
        enabled = !saved,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (saved) "✓ $label" else label) }
}
