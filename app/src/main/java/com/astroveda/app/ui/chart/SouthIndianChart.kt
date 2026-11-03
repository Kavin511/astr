package com.astroveda.app.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroveda.core.BirthInput
import com.astroveda.core.Chart
import com.astroveda.core.Placement
import com.astroveda.app.theme.ChartAccent
import com.astroveda.app.theme.ChartLineDark
import com.astroveda.app.theme.ChartLineLight
import com.astroveda.app.theme.ChartPlanetDark
import com.astroveda.app.theme.ChartPlanetLight
import com.astroveda.app.theme.MyApplicationTheme

/**
 * South Indian style natal chart (D1 / Rashi).
 *
 * Geometry: a fixed 4x4 grid. The 12 border cells each map to a FIXED sign
 * (not house). Signs are laid out clockwise from Pisces at top-left:
 *
 *   (0,0) Pisces 11  | (0,1) Aries  0  | (0,2) Taurus  1 | (0,3) Gemini  2
 *   (1,0) Aquarius10 |   [CENTER]       |   [CENTER]      | (1,3) Cancer  3
 *   (2,0) Capricorn9 |   [CENTER]       |   [CENTER]      | (2,3) Leo     4
 *   (3,0) Sagittari8 | (3,1) Scorpio 7  | (3,2) Libra   6 | (3,3) Virgo   5
 *
 * The central 2x2 cells are left blank (decorative). In each sign cell, planets
 * whose signIndex equals that sign are drawn. The lagna sign cell is highlighted
 * in amber and gets a diagonal corner marker — the classic South Indian lagna
 * indicator.
 *
 * The chart is SIGN-fixed (the grid does not rotate with the ascendant);
 * instead, each sign cell shows the house number that corresponds to that
 * sign given the current ascendant (house = (signIndex - ascSignIndex + 12) % 12 + 1).
 */
@Composable
fun SouthIndianChart(
    chart: Chart,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val lineColor = if (dark) ChartLineDark else ChartLineLight
    val planetColor = if (dark) ChartPlanetDark else ChartPlanetLight
    val accentColor = ChartAccent
    val surface = MaterialTheme.colorScheme.surface

    val textMeasurer = rememberTextMeasurer()

    // sign index -> list of planets in that sign
    val planetsBySign = remember(chart) {
        val map = HashMap<Int, MutableList<Placement>>(12)
        for (p in chart.planets) {
            map.getOrPut(p.signIndex) { mutableListOf() }.add(p)
        }
        map
    }
    val ascSignIndex = chart.ascendant.signIndex

    // Standard South Indian fixed sign assignment for each (row, col) border cell.
    // Inner cells (rows 1-2, cols 1-2) are the blank center; border cells only.
    // Signs increase clockwise starting with Pisces at top-left.
    val borderCells: List<Triple<Int, Int, Int>> = listOf(
        // row, col, signIndex
        Triple(0, 0, 11), // Pisces
        Triple(0, 1,  0), // Aries
        Triple(0, 2,  1), // Taurus
        Triple(0, 3,  2), // Gemini
        Triple(1, 3,  3), // Cancer
        Triple(2, 3,  4), // Leo
        Triple(3, 3,  5), // Virgo
        Triple(3, 2,  6), // Libra
        Triple(3, 1,  7), // Scorpio
        Triple(3, 0,  8), // Sagittarius
        Triple(2, 0,  9), // Capricorn
        Triple(1, 0, 10), // Aquarius
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            val side = size.minDimension
            val originX = (size.width - side) / 2f
            val originY = (size.height - side) / 2f
            val cellSize = side / 4f

            // Fill the chart surface so it renders legibly on any background.
            drawRect(
                color = surface,
                topLeft = Offset(originX, originY),
                size = Size(side, side),
            )

            val strokeThin = (side * 0.004f).coerceAtLeast(1.2f)
            val strokeBold = (side * 0.006f).coerceAtLeast(1.6f)

            val rashiStyle = TextStyle(
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            val planetStyle = TextStyle(
                color = planetColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
            )
            val houseNumStyle = TextStyle(
                color = lineColor.copy(alpha = 0.45f),
                fontSize = 8.sp,
                fontWeight = FontWeight.Normal,
            )

            // Draw each border sign cell.
            for ((row, col, signIdx) in borderCells) {
                val cellLeft  = originX + col * cellSize
                val cellTop   = originY + row * cellSize
                val isLagna   = signIdx == ascSignIndex
                val houseNum  = (signIdx - ascSignIndex + 12) % 12 + 1
                val planets   = planetsBySign[signIdx].orEmpty()

                // Lagna highlight: soft amber fill.
                if (isLagna) {
                    drawRect(
                        color = accentColor.copy(alpha = 0.12f),
                        topLeft = Offset(cellLeft, cellTop),
                        size = Size(cellSize, cellSize),
                    )
                    // Classic South Indian lagna marker: a small diagonal line
                    // in the top-left corner of the ascendant cell.
                    val markerLen = cellSize * 0.25f
                    drawLine(
                        color = accentColor,
                        start = Offset(cellLeft, cellTop),
                        end = Offset(cellLeft + markerLen, cellTop + markerLen),
                        strokeWidth = strokeBold,
                    )
                }

                // Cell content: rashi sign number (1-based), optional house, planets.
                val signNumber = signIdx + 1 // 1..12, Aries=1 … Pisces=12
                val cellCenter = Offset(cellLeft + cellSize / 2f, cellTop + cellSize / 2f)
                drawSouthCellContent(
                    textMeasurer = textMeasurer,
                    center = cellCenter,
                    signNumber = signNumber,
                    houseNumber = houseNum,
                    planets = planets,
                    isLagna = isLagna,
                    rashiStyle = rashiStyle,
                    planetStyle = planetStyle,
                    houseNumStyle = houseNumStyle,
                )
            }

            // Draw the full 4x4 grid lines over everything.
            // Outer border (bold).
            val outerPath = Path().apply {
                moveTo(originX, originY)
                lineTo(originX + side, originY)
                lineTo(originX + side, originY + side)
                lineTo(originX, originY + side)
                close()
            }
            drawPath(outerPath, color = lineColor, style = Stroke(width = strokeBold))

            // Inner grid lines (thin).
            for (i in 1..3) {
                val x = originX + i * cellSize
                val y = originY + i * cellSize
                drawLine(lineColor, Offset(x, originY), Offset(x, originY + side), strokeWidth = strokeThin)
                drawLine(lineColor, Offset(originX, y), Offset(originX + side, y), strokeWidth = strokeThin)
            }
        }
    }
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawSouthCellContent(
    textMeasurer: TextMeasurer,
    center: Offset,
    signNumber: Int,
    houseNumber: Int,
    planets: List<Placement>,
    isLagna: Boolean,
    rashiStyle: TextStyle,
    planetStyle: TextStyle,
    houseNumStyle: TextStyle,
) {
    // Layout (top to bottom, centered): sign number | house tag | planets.
    val rashiLayout = textMeasurer.measure(
        text = buildAnnotatedString { append(signNumber.toString()) },
        style = rashiStyle,
    )
    val houseLayout = textMeasurer.measure(
        text = buildAnnotatedString { append("H$houseNumber") },
        style = houseNumStyle,
    )
    val planetLayouts = planets.map { p ->
        val text = buildAnnotatedString {
            append(siPlanetAbbrev(p.name))
            if (p.retrograde) {
                withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append("(R)") }
            }
        }
        textMeasurer.measure(text = text, style = planetStyle)
    }

    val gap = 1.5f
    val totalHeight =
        rashiLayout.size.height.toFloat() + gap +
        houseLayout.size.height.toFloat() + gap +
        planetLayouts.sumOf { it.size.height.toDouble() }.toFloat() +
        (gap * (planetLayouts.size).coerceAtLeast(0))

    var cursorY = center.y - totalHeight / 2f

    drawText(
        textLayoutResult = rashiLayout,
        topLeft = Offset(center.x - rashiLayout.size.width / 2f, cursorY),
    )
    cursorY += rashiLayout.size.height + gap

    drawText(
        textLayoutResult = houseLayout,
        topLeft = Offset(center.x - houseLayout.size.width / 2f, cursorY),
    )
    cursorY += houseLayout.size.height + gap

    for (layout in planetLayouts) {
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(center.x - layout.size.width / 2f, cursorY),
        )
        cursorY += layout.size.height + gap
    }
}

/** Local copy of the planet abbreviation logic (mirrors NorthIndianChart). */
private fun siPlanetAbbrev(name: String): String {
    val n = name.trim().lowercase()
    return when {
        n.startsWith("su") || n.contains("surya") || n.contains("ravi")          -> "Su"
        n.startsWith("mo") || n.contains("chandra") || n.contains("soma")        -> "Mo"
        n.startsWith("mar") || n.contains("mangal") || n.contains("kuja")        -> "Ma"
        n.startsWith("me") || n.contains("budha")                                 -> "Me"
        n.startsWith("ju") || n.contains("guru") || n.contains("brihaspati")     -> "Ju"
        n.startsWith("ve") || n.contains("shukra")                               -> "Ve"
        n.startsWith("sa") || n.contains("shani")                                -> "Sa"
        n.startsWith("ra") || n.contains("rahu")                                 -> "Ra"
        n.startsWith("ke") || n.contains("ketu")                                 -> "Ke"
        else -> name.take(2).replaceFirstChar { it.uppercase() }
    }
}

// -----------------------------------------------------------------------------
// Previews
// -----------------------------------------------------------------------------

@Preview(showBackground = true, widthDp = 360, heightDp = 400)
@Composable
private fun SouthIndianChartPreview() {
    MyApplicationTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            SouthIndianChart(chart = siSampleChart())
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 400, uiMode = 32)
@Composable
private fun SouthIndianChartPreviewDark() {
    MyApplicationTheme(darkTheme = true) {
        Box(modifier = Modifier.padding(16.dp)) {
            SouthIndianChart(chart = siSampleChart())
        }
    }
}

/** Fabricated chart for preview. Ascendant = Leo (signIndex 4). */
private fun siSampleChart(): Chart {
    val input = BirthInput(
        year = 1990, month = 5, day = 20, hour = 8, minute = 30, second = 0,
        tz = "Asia/Kolkata", lat = 12.9716, lon = 77.5946, name = "Sample",
    )
    fun p(
        name: String, signIndex: Int, signEn: String, house: Int,
        degrees: Double, retrograde: Boolean = false,
    ) = Placement(
        name = name, longitude = signIndex * 30.0 + degrees,
        signIndex = signIndex, sign = signEn, signEn = signEn,
        degreesInSign = degrees, nakshatraIndex = 0, nakshatra = "-",
        pada = 1, nakshatraLord = "-", retrograde = retrograde, house = house,
    )
    val asc = p("Ascendant", signIndex = 4, signEn = "Leo", house = 1, degrees = 12.4)
    val planets = listOf(
        p("Sun",     1,  "Taurus",      house = 10, degrees = 5.2),
        p("Moon",    2,  "Gemini",      house = 11, degrees = 18.0),
        p("Mars",    11, "Pisces",      house = 8,  degrees = 21.7),
        p("Mercury", 1,  "Taurus",      house = 10, degrees = 2.1),
        p("Jupiter", 3,  "Cancer",      house = 12, degrees = 14.9, retrograde = true),
        p("Venus",   2,  "Gemini",      house = 11, degrees = 27.3),
        p("Saturn",  8,  "Sagittarius", house = 5,  degrees = 9.6,  retrograde = true),
        p("Rahu",    10, "Aquarius",    house = 7,  degrees = 3.0),
        p("Ketu",    4,  "Leo",         house = 1,  degrees = 3.0),
    )
    return Chart(
        input = input, julianDayUt = 0.0, ayanamsa = 23.85,
        ascendant = asc, planets = planets,
    )
}
