package com.astroveda.app.ui.kundli

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.ui.chart.VedicChart
import com.astroveda.core.Chart
import com.astroveda.core.Varga

/**
 * Divisional (Varga) chart card with a D1 · D9 · D10 selector.
 *
 * The user picks a division; we compute the varga chart on-demand via
 * [Varga.divisional] and hand it to the existing [NorthIndianChart] renderer.
 * D1 is the identity — no reprojection cost.
 *
 * Visual style matches ChartCard in KundliScreen: RoundedCornerShape(16.dp),
 * surface container, 16.dp inner padding, titleMedium header.
 */
@Composable
fun VargaSection(
    chart: Chart,
    modifier: Modifier = Modifier,
) {
    // Selected division persists across configuration change / process death.
    // 1 = Rashi (D1), 9 = Navamsa (D9), 10 = Dasamsa (D10).
    var selected by rememberSaveable(chart.julianDayUt) { mutableIntStateOf(1) }

    // Recompute only when the selection or source chart changes.
    val vargaChart = remember(chart, selected) {
        Varga.divisional(chart, selected)
    }
    val k = KundliText.current()
    val names = rememberKundliNames()
    val meta = remember(selected, k) { metaFor(selected, k) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = k.divisionalCharts,
                style = scriptSafe(MaterialTheme.typography.titleMedium),
            )

            VargaSelector(
                selected = selected,
                onSelect = { selected = it },
            )

            Text(
                text = meta.caption,
                style = scriptSafe(MaterialTheme.typography.bodySmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            VedicChart(
                chart = vargaChart,
                style = AstroSettings.chartStyle,
                modifier = Modifier.fillMaxWidth(),
            )

            // Lagna line matches ChartCard's summary format so users can
            // orient themselves in the varga at a glance.
            val asc = vargaChart.ascendant
            Text(
                text = k.vargaLagna.fill("varga" to meta.shortName, "sign" to names.sign(asc.signIndex)),
                style = scriptSafe(MaterialTheme.typography.bodyMedium),
            )
        }
    }
}

// -- Selector --------------------------------------------------------------

/**
 * Segmented three-button selector for D1 / D9 / D10.
 *
 * Implemented with Row + clip + background so we don't depend on any
 * experimental Material3 SegmentedButton API and it renders consistently
 * across Compose versions in this project.
 */
@Composable
private fun VargaSelector(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = remember { listOf(1, 9, 10) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { d ->
            SegmentButton(
                text = "D$d",
                isSelected = d == selected,
                onClick = { onSelect(d) },
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp)),
            )
        }
    }
}

@Composable
private fun SegmentButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val fg = if (isSelected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val weight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium

    Row(
        modifier = modifier
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            fontWeight = weight,
            textAlign = TextAlign.Center,
        )
    }
}

// -- Metadata --------------------------------------------------------------

private data class VargaMeta(
    val shortName: String,
    val caption: String,
)

private fun metaFor(division: Int, k: KundliStrings): VargaMeta = when (division) {
    1 -> VargaMeta(shortName = "D1", caption = k.captionD1)
    9 -> VargaMeta(shortName = "D9", caption = k.captionD9)
    10 -> VargaMeta(shortName = "D10", caption = k.captionD10)
    else -> VargaMeta(shortName = "D$division", caption = "D$division")
}
