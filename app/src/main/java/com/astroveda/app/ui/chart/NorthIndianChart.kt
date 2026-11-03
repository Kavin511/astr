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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
 * North-Indian style natal chart (D1 / Rashi).
 *
 * Geometry: outer square + two diagonals + a central diamond whose vertices
 * touch the midpoints of the outer square's sides. This partitions the frame
 * into 12 bhava (four diamond quadrilaterals for houses 1/4/7/10 and eight
 * corner triangles for the rest) in the standard house-fixed North Indian
 * layout — House 1 = top-center, houses proceed anti-clockwise.
 *
 * The chart is house-fixed, so each house region is labelled with its rashi
 * number: sign = ((ascendant.signIndex + houseOffset) % 12) + 1, where
 * houseOffset = houseNumber - 1. Planets are placed by their `house` field.
 */
@Composable
fun NorthIndianChart(
    chart: Chart,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val lineColor = if (dark) ChartLineDark else ChartLineLight
    val planetColor = if (dark) ChartPlanetDark else ChartPlanetLight
    val accentColor = ChartAccent
    val surface = MaterialTheme.colorScheme.surface

    val textMeasurer = rememberTextMeasurer()

    // House -> list of abbreviated planet strings (with retrograde marker).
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
            val originX = (size.width - side) / 2f
            val originY = (size.height - side) / 2f

            // -- Precomputed unit-square anchor points (0..1) ---------------
            // Outer corners
            val tl = Offset(0f, 0f)
            val tr = Offset(1f, 0f)
            val br = Offset(1f, 1f)
            val bl = Offset(0f, 1f)
            // Diamond vertices (midpoints of outer sides)
            val t = Offset(0.5f, 0f)
            val r = Offset(1f, 0.5f)
            val b = Offset(0.5f, 1f)
            val l = Offset(0f, 0.5f)
            // Center + diagonal/diamond intersections
            val c = Offset(0.5f, 0.5f)
            val i1 = Offset(0.25f, 0.25f) // TL-BR meets T-L edge
            val i2 = Offset(0.75f, 0.25f) // TR-BL meets T-R edge
            val i3 = Offset(0.75f, 0.75f) // TL-BR meets R-B edge
            val i4 = Offset(0.25f, 0.75f) // TR-BL meets L-B edge

            fun px(p: Offset) = Offset(originX + p.x * side, originY + p.y * side)

            // -- Fill the chart body with surface color so drawing over any
            //    parent background stays legible.
            drawRect(
                color = surface,
                topLeft = Offset(originX, originY),
                size = Size(side, side),
            )

            val strokeThin = (side * 0.004f).coerceAtLeast(1.2f)
            val strokeBold = (side * 0.006f).coerceAtLeast(1.6f)

            // Outer square
            val outerPath = Path().apply {
                moveTo(px(tl).x, px(tl).y)
                lineTo(px(tr).x, px(tr).y)
                lineTo(px(br).x, px(br).y)
                lineTo(px(bl).x, px(bl).y)
                close()
            }
            drawPath(outerPath, color = lineColor, style = Stroke(width = strokeBold))

            // Two diagonals
            drawLine(lineColor, px(tl), px(br), strokeWidth = strokeThin)
            drawLine(lineColor, px(tr), px(bl), strokeWidth = strokeThin)

            // Central diamond
            val diamond = Path().apply {
                moveTo(px(t).x, px(t).y)
                lineTo(px(r).x, px(r).y)
                lineTo(px(b).x, px(b).y)
                lineTo(px(l).x, px(l).y)
                close()
            }
            drawPath(diamond, color = lineColor, style = Stroke(width = strokeBold))

            // -- Subtle lagna highlight in the House 1 region ---------------
            // Fill the H1 diamond quadrilateral with a whisper of amber so the
            // ascendant reads at a glance.
            val h1Path = Path().apply {
                moveTo(px(t).x, px(t).y)
                lineTo(px(i1).x, px(i1).y)
                lineTo(px(c).x, px(c).y)
                lineTo(px(i2).x, px(i2).y)
                close()
            }
            drawPath(h1Path, color = accentColor.copy(alpha = 0.10f))

            // -- Draw the 12 houses -----------------------------------------
            // House geometry: (houseNumber, centroid in unit square).
            // Centroids computed as the arithmetic mean of each region's
            // vertices — good enough for text anchoring.
            val houseCentroids = arrayOf(
                1 to Offset(0.5f, 0.25f),   // top diamond quad
                2 to Offset(0.25f, 0.083f), // top-left corner, right triangle
                3 to Offset(0.083f, 0.25f), // top-left corner, bottom triangle
                4 to Offset(0.25f, 0.5f),   // left diamond quad
                5 to Offset(0.083f, 0.75f), // bottom-left corner, top triangle
                6 to Offset(0.25f, 0.917f), // bottom-left corner, right triangle
                7 to Offset(0.5f, 0.75f),   // bottom diamond quad
                8 to Offset(0.75f, 0.917f), // bottom-right corner, left triangle
                9 to Offset(0.917f, 0.75f), // bottom-right corner, top triangle
                10 to Offset(0.75f, 0.5f),  // right diamond quad
                11 to Offset(0.917f, 0.25f),// top-right corner, bottom triangle
                12 to Offset(0.75f, 0.083f),// top-right corner, left triangle
            )

            // Text sizes: sp values are density-scaled by Compose. Fixed sp
            // sizes work well because the chart resizes down to fit narrow
            // screens (side is the min dimension); if you nest this in a very
            // small container, the text will still be legible.
            val rashiTextStyle = TextStyle(
                color = accentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            val planetTextStyle = TextStyle(
                color = planetColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            val lagnaLabelStyle = TextStyle(
                color = accentColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )

            for ((house, centroidUnit) in houseCentroids) {
                val centroid = px(centroidUnit)
                val rashiNumber = ((ascSignIndex + (house - 1)) % 12) + 1
                val planets = planetsByHouse[house].orEmpty()

                drawHouseContent(
                    textMeasurer = textMeasurer,
                    center = centroid,
                    rashi = rashiNumber,
                    planets = planets,
                    rashiStyle = rashiTextStyle,
                    planetStyle = planetTextStyle,
                    isLagna = (house == 1),
                    lagnaStyle = lagnaLabelStyle,
                )
            }
        }
    }
}

@OptIn(ExperimentalTextApi::class)
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHouseContent(
    textMeasurer: TextMeasurer,
    center: Offset,
    rashi: Int,
    planets: List<Placement>,
    rashiStyle: TextStyle,
    planetStyle: TextStyle,
    isLagna: Boolean,
    lagnaStyle: TextStyle,
) {
    // Layout: rashi numeral on top, then one planet per line beneath it.
    // Everything is centered around `center`. If House 1, a small "La" tag
    // is drawn above the rashi to indicate the lagna.
    val rashiLayout = textMeasurer.measure(
        text = buildAnnotatedString { append(rashi.toString()) },
        style = rashiStyle,
    )

    val planetLayouts = planets.map { placement ->
        val abbrev = planetAbbrev(placement.name)
        val text = buildAnnotatedString {
            append(abbrev)
            if (placement.retrograde) {
                withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append(" (R)") }
            }
        }
        textMeasurer.measure(text = text, style = planetStyle)
    }

    val lagnaLayout = if (isLagna) {
        textMeasurer.measure(
            text = buildAnnotatedString { append("La") },
            style = lagnaStyle,
        )
    } else null

    val gap = 2f
    val lagnaHeight = lagnaLayout?.size?.height?.toFloat() ?: 0f
    val rashiHeight = rashiLayout.size.height.toFloat()
    val planetsHeight = planetLayouts.sumOf { it.size.height.toDouble() }.toFloat() +
        (gap * (planetLayouts.size).coerceAtLeast(0))
    val totalHeight = lagnaHeight + (if (lagnaLayout != null) gap else 0f) +
        rashiHeight + (if (planetLayouts.isNotEmpty()) gap else 0f) + planetsHeight

    var cursorY = center.y - totalHeight / 2f

    lagnaLayout?.let {
        drawText(
            textLayoutResult = it,
            topLeft = Offset(center.x - it.size.width / 2f, cursorY),
        )
        cursorY += it.size.height + gap
    }

    drawText(
        textLayoutResult = rashiLayout,
        topLeft = Offset(center.x - rashiLayout.size.width / 2f, cursorY),
    )
    cursorY += rashiLayout.size.height + gap

    for (layout in planetLayouts) {
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(center.x - layout.size.width / 2f, cursorY),
        )
        cursorY += layout.size.height + gap
    }
}

/**
 * Two-letter graha abbreviations used in printed North-Indian charts.
 * Matches Sanskrit and English name variants produced by the astro engine.
 */
private fun planetAbbrev(name: String): String {
    val n = name.trim().lowercase()
    return when {
        n.startsWith("su") || n.contains("surya") || n.contains("ravi") -> "Su"
        n.startsWith("mo") || n.contains("chandra") || n.contains("soma") -> "Mo"
        n.startsWith("mar") || n.contains("mangal") || n.contains("kuja") -> "Ma"
        n.startsWith("me") || n.contains("budha") -> "Me"
        n.startsWith("ju") || n.contains("guru") || n.contains("brihaspati") -> "Ju"
        n.startsWith("ve") || n.contains("shukra") -> "Ve"
        n.startsWith("sa") || n.contains("shani") -> "Sa"
        n.startsWith("ra") || n.contains("rahu") -> "Ra"
        n.startsWith("ke") || n.contains("ketu") -> "Ke"
        else -> name.take(2).replaceFirstChar { it.uppercase() }
    }
}

// -----------------------------------------------------------------------------
// Preview
// -----------------------------------------------------------------------------

@Preview(showBackground = true, widthDp = 360, heightDp = 400)
@Composable
private fun NorthIndianChartPreview() {
    MyApplicationTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            NorthIndianChart(chart = sampleChart())
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 400, uiMode = 32) // dark
@Composable
private fun NorthIndianChartPreviewDark() {
    MyApplicationTheme(darkTheme = true) {
        Box(modifier = Modifier.padding(16.dp)) {
            NorthIndianChart(chart = sampleChart())
        }
    }
}

/**
 * Fabricated Chart for preview only. Real charts come from the astro engine.
 * Ascendant = Leo (signIndex 4) so H1 shows sign 5, H2 shows 6, etc.
 */
private fun sampleChart(): Chart {
    val input = BirthInput(
        year = 1990, month = 5, day = 20, hour = 8, minute = 30, second = 0,
        tz = "Asia/Kolkata", lat = 12.9716, lon = 77.5946, name = "Sample",
    )
    fun p(
        name: String,
        signIndex: Int,
        signEn: String,
        house: Int,
        degrees: Double,
        retrograde: Boolean = false,
    ) = Placement(
        name = name,
        longitude = signIndex * 30.0 + degrees,
        signIndex = signIndex,
        sign = signEn,
        signEn = signEn,
        degreesInSign = degrees,
        nakshatraIndex = 0,
        nakshatra = "-",
        pada = 1,
        nakshatraLord = "-",
        retrograde = retrograde,
        house = house,
    )
    val asc = p("Ascendant", signIndex = 4, signEn = "Leo", house = 1, degrees = 12.4)
    val planets = listOf(
        p("Sun", 1, "Taurus", house = 10, degrees = 5.2),
        p("Moon", 2, "Gemini", house = 11, degrees = 18.0),
        p("Mars", 11, "Pisces", house = 8, degrees = 21.7),
        p("Mercury", 1, "Taurus", house = 10, degrees = 2.1),
        p("Jupiter", 3, "Cancer", house = 12, degrees = 14.9, retrograde = true),
        p("Venus", 2, "Gemini", house = 11, degrees = 27.3),
        p("Saturn", 8, "Sagittarius", house = 5, degrees = 9.6, retrograde = true),
        p("Rahu", 10, "Aquarius", house = 7, degrees = 3.0),
        p("Ketu", 4, "Leo", house = 1, degrees = 3.0),
    )
    return Chart(
        input = input,
        julianDayUt = 0.0,
        ayanamsa = 23.85,
        ascendant = asc,
        planets = planets,
    )
}
