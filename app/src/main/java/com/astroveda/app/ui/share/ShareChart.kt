package com.astroveda.app.ui.share

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.ui.chart.VedicChart
import com.astroveda.app.ui.reveal.PLAY_LINK
import com.astroveda.core.Chart
import com.astroveda.core.phrasesFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A branded, screenshot-ready card of the user's birth chart — the kundli
 * diagram plus lagna/moon basics — and a bottom sheet that shares it as a PNG.
 * Reuses the capture/share plumbing in [saveBitmapToCache] / [shareImage].
 */
@Composable
fun ChartShareCard(
    chart: Chart,
    personName: String?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val t = ShareText.current()
    val phrases = phrasesFor(AstroSettings.language.code)
    val moon = chart.planets.firstOrNull { it.name == "Moon" }
    val moonSign = moon?.let { phrases.signName[it.signIndex] }
    val moonNakshatra = moon?.let { phrases.nakshatraName[it.nakshatra] ?: it.nakshatra }
    Column(
        modifier = modifier
            .width(360.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface)))
            .border(1.dp, scheme.primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.size(34.dp).clip(CircleShape).background(scheme.primary),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.WbSunny, null, tint = scheme.onPrimary, modifier = Modifier.size(20.dp))
            }
            Text("JeeveAstro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            if (!personName.isNullOrBlank()) t.kundliOf.replace("{name}", personName) else t.myKundli,
            style = MaterialTheme.typography.headlineMedium,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        VedicChart(chart = chart, style = AstroSettings.chartStyle, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(12.dp))
        Text(
            buildString {
                append("${t.lagna} ${phrases.signName[chart.ascendant.signIndex]}")
                if (moonSign != null) append("  ·  ${phrases.planetName["Moon"] ?: "Moon"} $moonSign")
                if (moonNakshatra != null) append("  ·  $moonNakshatra")
            },
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = scheme.primary.copy(alpha = 0.25f))
        Spacer(Modifier.height(12.dp))
        Text(
            t.chartFooter,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartShareSheet(
    chart: Chart,
    personName: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }
    val t = ShareText.current()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(t.shareYourKundli, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))

            Column(
                Modifier.drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                },
            ) {
                ChartShareCard(chart = chart, personName = personName)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (sharing) return@Button
                    sharing = true
                    scope.launch {
                        runCatching {
                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            val uri = withContext(Dispatchers.IO) {
                                saveBitmapToCache(context, bitmap, "pushya_kundli.png")
                            }
                            shareImage(context, uri, t.shareKundli, "${t.kundliImageText} $PLAY_LINK")
                            Analytics.log(Analytics.Event.SHARE_CARD, mapOf("kind" to "kundli_image"))
                        }
                        sharing = false
                        onDismiss()
                    }
                },
                enabled = !sharing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(t.shareImage)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
