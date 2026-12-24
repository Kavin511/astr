package com.astroveda.app.ui.share

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.astroveda.app.ui.today.TimeFormat
import com.astroveda.app.ui.today.TodayStrings
import com.astroveda.app.ui.today.karanaName
import com.astroveda.app.ui.today.nakshatra
import com.astroveda.app.ui.today.observanceName
import com.astroveda.app.ui.today.pakshaName
import com.astroveda.app.ui.today.spanLine
import com.astroveda.app.ui.today.tithiName
import com.astroveda.core.ObservanceDay
import com.astroveda.core.Panchang
import com.astroveda.core.Phrases
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The text of the Daily Panchang image: [rows] are label to value. */
internal data class PanchangShareContent(
    val title: String,
    val date: String,
    val city: String,
    val rows: List<Pair<String, String>>,
    val text: String = "",
)

internal fun panchangShareContent(
    t: TodayStrings,
    p: Panchang,
    city: String,
    locale: Locale,
    fmt: TimeFormat,
    phrases: Phrases,
    observances: List<ObservanceDay> = emptyList(),
    footer: String = "",
): PanchangShareContent = PanchangShareContent(
    title = t.panchangTitle,
    date = "${t.varaNames[p.vara]} · ${DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(p.date)}",
    city = city,
    text = TodayShareText.format(
        date = "${t.varaNames[p.vara]} · ${DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(p.date)}",
        details = listOf(
            "${t.tithi} · ${t.pakshaName(p.paksha)}" to t.spanLine(p.tithis, p.nextSunrise, t::tithiName, fmt::time),
            t.nakshatra to t.spanLine(p.nakshatras, p.nextSunrise, phrases::nakshatra, fmt::time),
            t.sunrise to fmt.time(p.sunrise),
            t.sunset to fmt.time(p.sunset),
        ),
        vrats = observances.filter { it.date == p.date }.map { t.observanceName(it) },
        footer = footer,
    ),
    rows = listOf(
        t.sunrise to fmt.time(p.sunrise),
        t.sunset to fmt.time(p.sunset),
        "${t.tithi} · ${t.pakshaName(p.paksha)}" to t.spanLine(p.tithis, p.nextSunrise, t::tithiName, fmt::time),
        t.nakshatra to t.spanLine(p.nakshatras, p.nextSunrise, phrases::nakshatra, fmt::time),
        t.yoga to t.spanLine(p.yogas, p.nextSunrise, { t.yogaNames[it] }, fmt::time),
        t.karana to t.spanLine(p.karanas, p.nextSunrise, t::karanaName, fmt::time),
        t.rahuKaal to fmt.range(p.rahuKaal),
    ),
)

@Composable
private fun PanchangShareCard(content: PanchangShareContent) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(340.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface)))
            .border(1.dp, scheme.primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(28.dp),
    ) {
        Text("JeeveAstro", style = MaterialTheme.typography.titleMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)

        Spacer(Modifier.height(20.dp))
        Text(content.title, style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface)
        Text(content.date, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
        Text(content.city, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = scheme.primary.copy(alpha = 0.25f))
        content.rows.forEach { (label, value) ->
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
        }
    }
}

/** Bottom sheet that previews the Daily Panchang card and shares it as a PNG image. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PanchangShareSheet(content: PanchangShareContent, onDismiss: () -> Unit) {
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
            Text(t.sharePanchang, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))

            Column(
                Modifier.drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                },
            ) {
                PanchangShareCard(content)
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
                                saveBitmapToCache(context, bitmap, "pushya_panchang.png")
                            }
                            shareImage(context, uri, t.sharePanchang, t.panchangImageText.replace("{date}", content.date))
                            Analytics.log(Analytics.Event.SHARE_CARD, mapOf("kind" to "panchang_image"))
                        }
                        sharing = false
                        onDismiss()
                    }
                },
                enabled = !sharing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(t.shareImage)
            }
            TextButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, content.text)
                    }
                    context.startActivity(Intent.createChooser(intent, t.sharePanchang))
                    Analytics.log(Analytics.Event.SHARE_TODAY)
                    onDismiss()
                },
            ) {
                Text(t.shareAsText)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
