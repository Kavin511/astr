package com.astroveda.app.ui.match

import androidx.compose.foundation.background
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
import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.ui.birth.BirthEntry
import com.astroveda.app.ui.birth.rememberBirthEntryState

class MatchViewModel : ViewModel() {
    var result by mutableStateOf<MatchResult?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun match(groom: BirthInput, bride: BirthInput) {
        try {
            // Honour the user's chosen ayanamsa (from Settings) instead of the
            // default Lahiri config — matches the Kundli path in KundliViewModel.
            val engine = Astro.engine(AstroSettings.chartConfig())
            val g = engine.computeChart(groom)
            val b = engine.computeChart(bride)
            result = GunaMilan.computeMatch(g, b)
            error = null
        } catch (e: Exception) {
            result = null
            error = e.message ?: "Failed to compute match"
        }
    }
}

@Composable
fun MatchScreen(
    modifier: Modifier = Modifier,
    viewModel: MatchViewModel = viewModel { MatchViewModel() },
) {
    val groomState = rememberBirthEntryState()
    val brideState = rememberBirthEntryState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Screen header — mirrors HomeScreen tone.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(com.astroveda.app.ui.strings().matchTitle, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Ashtakoota Guna Milan · Mangal Dosha check",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Birth details section — BirthEntry itself renders a titled Card,
        // so we only add a section label for grouping and let the two cards
        // stack with the parent's 16.dp arrangement.
        Text(
            "Birth details",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BirthEntry(state = groomState, title = "Groom")
        BirthEntry(state = brideState, title = "Bride")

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
                "Check Compatibility",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        viewModel.error?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Text(
                    text = message,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        viewModel.result?.let { ResultCard(it) }
    }
}

@Composable
private fun ResultCard(m: MatchResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScoreHeadline(total = m.total, maximum = m.maximum, verdict = m.verdict)

            HorizontalDivider()

            KootaBreakdown(kootas = m.kootas)

            HorizontalDivider()

            MangalSection(mangal = m.mangal)
        }
    }
}

/**
 * Big, glanceable score. Number is [headlineLarge] with amber weight; the
 * "/ 36 gunas" trailer is muted so the eye lands on the numerator. Below the
 * headline sits a linear proportion bar against `surfaceVariant`.
 */
@Composable
private fun ScoreHeadline(total: Double, maximum: Double, verdict: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "%.1f".format(total),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "/ ${"%.0f".format(maximum)} gunas",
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
private fun KootaBreakdown(kootas: List<KootaResult>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Ashtakoota breakdown",
            style = MaterialTheme.typography.titleMedium,
        )

        KootaHeaderRow()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        kootas.forEach { k -> KootaRow(k) }
    }
}

@Composable
private fun KootaHeaderRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Koota",
            modifier = Modifier.weight(1.4f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            "Score",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            "Detail",
            modifier = Modifier.weight(2.2f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun KootaRow(k: KootaResult) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            k.name,
            modifier = Modifier.weight(1.4f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            "${"%.1f".format(k.score)}/${"%.0f".format(k.max)}",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            k.detail,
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
private fun MangalSection(mangal: MangalResult) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Mangal Dosha", style = MaterialTheme.typography.titleMedium)

        MangalRow(
            who = "Groom",
            manglik = mangal.groomManglik,
            marsHouse = mangal.groomMarsHouse,
        )
        MangalRow(
            who = "Bride",
            manglik = mangal.brideManglik,
            marsHouse = mangal.brideMarsHouse,
        )

        Text(
            mangal.verdict,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MangalRow(who: String, manglik: Boolean, marsHouse: Int) {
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
                text = if (manglik) "Manglik" else "Not manglik",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Mars in house $marsHouse",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
