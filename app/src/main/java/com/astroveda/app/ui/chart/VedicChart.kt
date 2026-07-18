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
) = when (style) {
    AstroSettings.ChartStyle.NORTH -> NorthIndianChart(chart, modifier)
    AstroSettings.ChartStyle.SOUTH -> SouthIndianChart(chart, modifier)
    AstroSettings.ChartStyle.EAST  -> EastIndianChart(chart, modifier)
}
