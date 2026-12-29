package com.astroveda.app.ui.kundli.pdf

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.ValueMoments
import com.astroveda.app.ui.chart.VedicChart
import com.astroveda.app.ui.kundli.KundliFormat
import com.astroveda.app.ui.kundli.fill
import com.astroveda.app.ui.kundli.scriptSafe
import com.astroveda.app.ui.share.exportFile
import com.astroveda.app.ui.share.shareFile
import com.astroveda.core.Ayanamsa
import com.astroveda.core.Chart
import com.astroveda.core.Varga
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

private const val TAG = "KundliPdf"
private const val PDF_MIME = "application/pdf"
private val CAPTURE_SIZE = 320.dp
private val PREVIEW_SIZE = 140.dp

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Bottom sheet that renders [chart] as the A4 Kundli PDF, in the app language
 * and the user's chart style, then shares it or saves it through the system
 * file picker.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KundliPdfSheet(
    chart: Chart,
    ayanamsa: Ayanamsa,
    onDismiss: () -> Unit,
    cityLabel: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = KundliPdfText.current()
    val lang = AstroSettings.language
    val rasiLayer = rememberGraphicsLayer()
    val navamsaLayer = rememberGraphicsLayer()
    val navamsa = remember(chart) { Varga.divisional(chart, 9) }
    val fileName = remember(chart) { KundliPdfContent.fileName(KundliPdfContent.personName(chart.input)) }
    val exporting = remember { Mutex() }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf<String?>(null) }
    var exported by remember(chart, lang) { mutableStateOf<Uri?>(null) }

    suspend fun pdf(): Uri {
        exported?.let { return it }
        repeat(2) { withFrameNanos { } }
        val charts = mapOf(
            PdfChart.RASI to rasiLayer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false),
            PdfChart.NAVAMSA to navamsaLayer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false),
        )
        val label = cityLabel ?: UserProfile.cityLabel.takeIf { UserProfile.chart == chart }
        val locale = KundliFormat.locale(lang.code)
        val link = "https://play.google.com/store/apps/details?id=${context.packageName}"
        progress = 0f
        val uri = withContext(Dispatchers.IO) {
            val blocks = KundliPdfContent.build(chart, label, ayanamsa, lang, Instant.now(), LocalDate.now())
            val renderer = KundliPdfRenderer(
                charts = charts,
                pageLabel = { page, total ->
                    t.pageOf.fill("n" to KundliFormat.integer(page, locale), "total" to KundliFormat.integer(total, locale))
                },
                footerBrand = t.madeWith,
                footerAsk = t.askCta.fill("link" to link),
            )
            exportFile(context, fileName) { out ->
                renderer.render(blocks, out) { done, total -> progress = done.toFloat() / total }
            }
        }
        exported = uri
        return uri
    }

    fun export(action: String, deliver: suspend (Uri) -> String?) {
        if (!exporting.tryLock()) return
        busy = true
        status = null
        scope.launch {
            try {
                status = deliver(pdf())
                Analytics.log(Analytics.Event.PDF_EXPORT, mapOf("action" to action))
                context.findActivity()?.let { ValueMoments.kundliPdfDelivered(it, shared = action == "share") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF $action failed", e)
                status = t.failed
                ValueMoments.errorShown()
            } finally {
                busy = false
                exporting.unlock()
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PDF_MIME)) { target ->
        if (target != null) {
            export("save") { source ->
                withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    checkNotNull(resolver.openInputStream(source)).use { input ->
                        checkNotNull(resolver.openOutputStream(target)).use { output -> input.copyTo(output) }
                    }
                }
                t.saved
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(t.sheetTitle, style = scriptSafe(MaterialTheme.typography.titleMedium))
            Text(
                t.sheetBody,
                style = scriptSafe(MaterialTheme.typography.bodySmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChartPreview(chart, rasiLayer, t.rasiTitle)
                ChartPreview(navamsa, navamsaLayer, t.navamsaTitle)
            }
            if (busy) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(t.preparing, style = scriptSafe(MaterialTheme.typography.bodySmall))
            }
            status?.let { Text(it, style = scriptSafe(MaterialTheme.typography.bodySmall), textAlign = TextAlign.Center) }
            Button(
                onClick = {
                    export("share") { uri ->
                        val link = "https://play.google.com/store/apps/details?id=${context.packageName}"
                        shareFile(context, uri, PDF_MIME, t.shareTitle, t.shareText.fill("link" to link))
                        null
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(t.sharePdf, style = scriptSafe(MaterialTheme.typography.labelLarge))
            }
            OutlinedButton(
                onClick = { saveLauncher.launch(fileName) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(t.saveToFiles, style = scriptSafe(MaterialTheme.typography.labelLarge))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Shows [chart] at preview size while recording it at [CAPTURE_SIZE], on a white surface, into [layer]. */
@Composable
private fun ChartPreview(chart: Chart, layer: GraphicsLayer, caption: String) {
    Column(
        modifier = Modifier.width(PREVIEW_SIZE),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(PREVIEW_SIZE), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(CAPTURE_SIZE)
                    .graphicsLayer {
                        scaleX = PREVIEW_SIZE / CAPTURE_SIZE
                        scaleY = PREVIEW_SIZE / CAPTURE_SIZE
                    }
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    },
            ) {
                MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(surface = Color.White)) {
                    VedicChart(chart = chart, style = AstroSettings.chartStyle, modifier = Modifier.fillMaxSize())
                }
            }
        }
        Text(caption, style = scriptSafe(MaterialTheme.typography.labelSmall), textAlign = TextAlign.Center)
    }
}
