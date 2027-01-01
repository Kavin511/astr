package com.astroveda.app.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.astroveda.app.data.AstroSettings
import com.astroveda.core.Chart

/**
 * Style dispatcher composable. Delegates to the appropriate regional chart
 * renderer based on [style] without any other logic — the three implementations
 * are fully self-contained.
 *
 * Typical call site in KundliScreen:
 *
 *   VedicChart(
 *       chart  = kundliViewModel.chart,
 *       style  = AstroSettings.chartStyle,
 *       modifier = Modifier.fillMaxWidth(),
 *   )
 */
@Composable
fun VedicChart(
    chart: Chart,
    style: AstroSettings.ChartStyle,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) = when (style) {
    AstroSettings.ChartStyle.NORTH -> NorthIndianChart(chart, modifier, compact)
    AstroSettings.ChartStyle.SOUTH -> SouthIndianChart(chart, modifier, compact)
    AstroSettings.ChartStyle.EAST  -> EastIndianChart(chart, modifier, compact)
}

/** Sign-number text size in a compact chart, as a share of the chart's side. */
internal const val COMPACT_LABEL_SHARE = 0.09f
