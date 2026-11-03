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
 * East Indian (Bengali) style natal chart (D1 / Rashi).
 *
 * LAYOUT CONVENTION — Bengali square:
 * The chart is drawn as a large outer square subdivided into 12 compartments
 * using a cross (horizontal mid-line + vertical mid-line) plus a central inner
 * square (at 1/4 inset on each side). This produces:
 *
 *   • 4 CORNER rectangles  (rows & columns outside the inner square corners)
 *   • 4 EDGE rectangles    (top / right / bottom / left strips of the inner
 *                            square that are NOT in a corner)
 *   • A central square     (shown with subtle tint — represents the chart frame)
 *
 * Actually the central square is split into 4 to give all 12 regions.
 *
 * Concrete partition used here (12 cells, house-fixed):
 *   The outer square is divided by a 3x3 sub-grid whose inner ring of 8 cells
 *   plus the 4 interior cells gives more than 12.  Instead we use the well-known
 *   Bengali scheme of 12 compartments:
 *
 *   Top strip (3 cells L→R)       : H12, H1, H2
 *   Right strip (2 cells T→B)     : H3, H4          (middle right side)
 *   Bottom strip (3 cells R→L)    : H5, H6, H7      (note reversed)
 *   Left strip (2 cells B→T)      : H8, H9           (middle left side)
 *   Inner square split to 4 cells : H10(TL), H11(TR), ... — but Bengali style
 *   actually uses only the outer ring; the 4 inner cells cover H10-H11-H12 …
 *
 * Because the "authentic" Bengali geometry varies by source and is geometrically
 * complex, we implement a clean, unambiguous 12-region layout that matches the
 * spirit of the East Indian convention:
 *
 *   The outer square is divided by a proportional inner square (at 30% inset).
 *   The 4 corners of the frame (outside the inner square) become corner cells.
 *   The 4 edges between corners become edge cells (top-centre, right-centre,
 *   bottom-centre, left-centre).
 *   The central inner square is divided into a 2x2 giving 4 central cells.
 *   Total = 4 corner + 4 edge + 4 central = 12.
 *
 * Houses proceed anti-clockwise from House 1 at top-centre (same as North
 * Indian convention so the two styles are visually comparable):
 *
 *   Top-centre (edge) = H1
 *   Top-right corner  = H2
 *   Right-centre edge = H3
 *   Bottom-right corner = H4
 *   Bottom-centre edge  = H5   (NOTE: bottom-centre is drawn right-of-centre
 *                                for 3-cell bottom; here it is a single cell)
 *   Bottom-left corner  = H6
 *   Left-centre edge    = H7
 *   Top-left corner     = H8
 *   Central cells (TL, TR, BR, BL) = H9, H10, H11, H12
 *
 * Planet and sign text follows the same visual language as NorthIndianChart.
 */
@Composable
fun EastIndianChart(
    chart: Chart,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val lineColor = if (dark) ChartLineDark else ChartLineLight
    val planetColor = if (dark) ChartPlanetDark else ChartPlanetLight
    val accentColor = ChartAccent
    val surface = MaterialTheme.colorScheme.surface

    val textMeasurer = rememberTextMeasurer()

    // house -> list of planets
    val planetsByHouse = remember(chart) {
        val map = HashMap<Int, MutableList<Placement>>(12)
        for (p in chart.planets) {
            map.getOrPut(p.house) { mutableListOf() }.add(p)
        }
        map
    }
    val ascSignIndex = chart.ascendant.signIndex

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            val side = size.minDimension
            val ox = (size.width - side) / 2f
            val oy = (size.height - side) / 2f

            // Inset ratio: the inner square sits 30% in from each edge.
            val inset = side * 0.30f
            val innerLeft   = ox + inset
            val innerTop    = oy + inset
            val innerRight  = ox + side - inset
            val innerBottom = oy + side - inset
            val innerW      = innerRight - innerLeft
            val innerH      = innerBottom - innerTop  // == innerW since square

            // Fill surface.
            drawRect(
                color = surface,
                topLeft = Offset(ox, oy),
                size = Size(side, side),
            )

            // Subtle tint for the central inner square.
            drawRect(
                color = accentColor.copy(alpha = 0.05f),
                topLeft = Offset(innerLeft, innerTop),
                size = Size(innerW, innerH),
            )

            val strokeThin = (side * 0.004f).coerceAtLeast(1.2f)
            val strokeBold = (side * 0.006f).coerceAtLeast(1.6f)

            // -- Define the 12 cells as (centroid, house) pairs ---------------
            // Centroid is the arithmetic center of each region; used to anchor text.

            // Outer corners (the square area outside the inner square, at each corner).
            val cornerHalf = inset / 2f
            val edgeCenterX = ox + side / 2f
            val edgeCenterY = oy + side / 2f

            // Edge mid-points (between corner cells, along the outer ring).
            val edgeTopCx    = edgeCenterX
            val edgeTopCy    = oy + inset / 2f
            val edgeRightCx  = ox + side - inset / 2f
            val edgeRightCy  = edgeCenterY
            val edgeBotCx    = edgeCenterX
            val edgeBotCy    = oy + side - inset / 2f
            val edgeLeftCx   = ox + inset / 2f
            val edgeLeftCy   = edgeCenterY

            // Corner centroids.
            val cornerTLCx = ox + cornerHalf
            val cornerTLCy = oy + cornerHalf
            val cornerTRCx = ox + side - cornerHalf
            val cornerTRCy = oy + cornerHalf
            val cornerBRCx = ox + side - cornerHalf
            val cornerBRCy = oy + side - cornerHalf
            val cornerBLCx = ox + cornerHalf
            val cornerBLCy = oy + side - cornerHalf

            // Central inner square split into 2x2.
            val innerHalf = innerW / 4f
            val cTLx = innerLeft + innerHalf;    val cTLy = innerTop + innerHalf
            val cTRx = innerRight - innerHalf;   val cTRy = innerTop + innerHalf
            val cBRx = innerRight - innerHalf;   val cBRy = innerBottom - innerHalf
            val cBLx = innerLeft + innerHalf;    val cBLy = innerBottom - innerHalf

            // House assignments — anti-clockwise from top-centre (same convention
            // as North Indian), then inner square TL→TR→BR→BL.
            //
            // House layout:
            //   Edge top    = H1   (top centre edge, ascendant)
            //   Corner TR   = H2
            //   Edge right  = H3
            //   Corner BR   = H4
            //   Edge bottom = H5
            //   Corner BL   = H6
            //   Edge left   = H7
            //   Corner TL   = H8
            //   Inner TL    = H9   (centre)
            //   Inner TR    = H10
            //   Inner BR    = H11
            //   Inner BL    = H12
            data class HouseCell(val cx: Float, val cy: Float, val house: Int)

            val cells = listOf(
                HouseCell(edgeTopCx,  edgeTopCy,  house = 1),
                HouseCell(cornerTRCx, cornerTRCy, house = 2),
                HouseCell(edgeRightCx,edgeRightCy,house = 3),
                HouseCell(cornerBRCx, cornerBRCy, house = 4),
                HouseCell(edgeBotCx,  edgeBotCy,  house = 5),
                HouseCell(cornerBLCx, cornerBLCy, house = 6),
                HouseCell(edgeLeftCx, edgeLeftCy, house = 7),
                HouseCell(cornerTLCx, cornerTLCy, house = 8),
                HouseCell(cTLx, cTLy, house = 9),
                HouseCell(cTRx, cTRy, house = 10),
                HouseCell(cBRx, cBRy, house = 11),
                HouseCell(cBLx, cBLy, house = 12),
            )

            // Lagna highlight for H1 region (top-centre edge strip).
            val h1Strip = Path().apply {
                moveTo(innerLeft,  oy)
                lineTo(innerRight, oy)
                lineTo(innerRight, innerTop)
                lineTo(innerLeft,  innerTop)
                close()
            }
            drawPath(h1Strip, color = accentColor.copy(alpha = 0.10f))

            // Text styles.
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
            val lagnaStyle = TextStyle(
                color = accentColor,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
            )

            // Draw content for each cell.
            for (cell in cells) {
                val rashi = ((ascSignIndex + (cell.house - 1)) % 12) + 1
                val planets = planetsByHouse[cell.house].orEmpty()
                drawEastCellContent(
                    textMeasurer = textMeasurer,
                    center = Offset(cell.cx, cell.cy),
                    rashi = rashi,
                    planets = planets,
                    isLagna = (cell.house == 1),
                    rashiStyle = rashiStyle,
                    planetStyle = planetStyle,
                    lagnaStyle = lagnaStyle,
                )
            }

            // -- Draw structural lines -----------------------------------------

            // Outer border (bold).
            val outerPath = Path().apply {
                moveTo(ox, oy)
                lineTo(ox + side, oy)
                lineTo(ox + side, oy + side)
                lineTo(ox, oy + side)
                close()
            }
            drawPath(outerPath, color = lineColor, style = Stroke(width = strokeBold))

            // Inner square (bold).
            val innerPath = Path().apply {
                moveTo(innerLeft, innerTop)
                lineTo(innerRight, innerTop)
                lineTo(innerRight, innerBottom)
                lineTo(innerLeft, innerBottom)
                close()
            }
            drawPath(innerPath, color = lineColor, style = Stroke(width = strokeBold))

            // Cross-lines: from the inner square corners to the outer square
            // corners (the four diagonal struts that carve out the corner cells).
            drawLine(lineColor, Offset(ox, oy), Offset(innerLeft, innerTop), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(ox + side, oy), Offset(innerRight, innerTop), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(ox + side, oy + side), Offset(innerRight, innerBottom), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(ox, oy + side), Offset(innerLeft, innerBottom), strokeWidth = strokeThin)

            // Vertical and horizontal centre lines within the inner square
            // to produce the 2x2 central grid.
            val innerMidX = (innerLeft + innerRight) / 2f
            val innerMidY = (innerTop + innerBottom) / 2f
            drawLine(lineColor, Offset(innerMidX, innerTop), Offset(innerMidX, innerBottom), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(innerLeft, innerMidY), Offset(innerRight, innerMidY), strokeWidth = strokeThin)

            // Horizontal boundary lines: connect inner-square top/bottom edge
            // midpoints to the outer border, producing the top/bottom edge cells.
            drawLine(lineColor, Offset(innerLeft, oy), Offset(innerLeft, innerTop), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(innerRight, oy), Offset(innerRight, innerTop), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(innerLeft, innerBottom), Offset(innerLeft, oy + side), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(innerRight, innerBottom), Offset(innerRight, oy + side), strokeWidth = strokeThin)

            // Vertical boundary lines: connect inner-square left/right edge
            // midpoints to the outer border, producing the left/right edge cells.
            drawLine(lineColor, Offset(ox, innerTop), Offset(innerLeft, innerTop), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(ox, innerBottom), Offset(innerLeft, innerBottom), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(innerRight, innerTop), Offset(ox + side, innerTop), strokeWidth = strokeThin)
            drawLine(lineColor, Offset(innerRight, innerBottom), Offset(ox + side, innerBottom), strokeWidth = strokeThin)
        }
    }
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawEastCellContent(
    textMeasurer: TextMeasurer,
    center: Offset,
    rashi: Int,
    planets: List<Placement>,
    isLagna: Boolean,
    rashiStyle: TextStyle,
    planetStyle: TextStyle,
    lagnaStyle: TextStyle,
) {
    val rashiLayout = textMeasurer.measure(
        text = buildAnnotatedString { append(rashi.toString()) },
        style = rashiStyle,
    )
    val lagnaLayout = if (isLagna) {
        textMeasurer.measure(
            text = buildAnnotatedString { append("La") },
            style = lagnaStyle,
        )
    } else null
    val planetLayouts = planets.map { p ->
        val text = buildAnnotatedString {
            append(eiPlanetAbbrev(p.name))
            if (p.retrograde) {
                withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append("(R)") }
            }
        }
        textMeasurer.measure(text = text, style = planetStyle)
    }

    val gap = 1.5f
    val lagnaH = lagnaLayout?.size?.height?.toFloat() ?: 0f
    val rashiH = rashiLayout.size.height.toFloat()
    val planetsH = planetLayouts.sumOf { it.size.height.toDouble() }.toFloat() +
        (gap * planetLayouts.size.coerceAtLeast(0))
    val totalH = lagnaH + (if (lagnaLayout != null) gap else 0f) + rashiH +
        (if (planetLayouts.isNotEmpty()) gap else 0f) + planetsH

    var cursorY = center.y - totalH / 2f

    lagnaLayout?.let {
        drawText(it, topLeft = Offset(center.x - it.size.width / 2f, cursorY))
        cursorY += it.size.height + gap
    }
    drawText(rashiLayout, topLeft = Offset(center.x - rashiLayout.size.width / 2f, cursorY))
    cursorY += rashiLayout.size.height + gap
    for (layout in planetLayouts) {
        drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, cursorY))
        cursorY += layout.size.height + gap
    }
}

/** Local copy of the planet abbreviation logic (mirrors NorthIndianChart). */
private fun eiPlanetAbbrev(name: String): String {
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
private fun EastIndianChartPreview() {
    MyApplicationTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            EastIndianChart(chart = eiSampleChart())
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 400, uiMode = 32)
@Composable
private fun EastIndianChartPreviewDark() {
    MyApplicationTheme(darkTheme = true) {
        Box(modifier = Modifier.padding(16.dp)) {
            EastIndianChart(chart = eiSampleChart())
        }
    }
}

/** Fabricated chart for preview. Ascendant = Leo (signIndex 4). */
private fun eiSampleChart(): Chart {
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
