package com.astroveda.app.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * A branded, screenshot-ready card summarising a reading, plus a bottom sheet
 * that previews it and shares it as a PNG image (the viral "status card") or as
 * plain text. Rendered on-brand (parchment + amber) so shares carry the app's
 * identity.
 */

private const val TEASER_MAX = 360

/** Trim [text] to a whole-word teaser so the card stays attractive, not a wall. */
private fun teaser(text: String): String {
    val flat = text.replace("\n", " ").trim()
    if (flat.length <= TEASER_MAX) return flat
    val cut = flat.take(TEASER_MAX)
    val lastSpace = cut.lastIndexOf(' ')
    return (if (lastSpace > 0) cut.take(lastSpace) else cut).trimEnd(',', '.', ';', ':') + "…"
}

@Composable
fun ShareCard(
    title: String,
    body: String,
    personName: String?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .width(340.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface)))
            .border(1.dp, scheme.primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(28.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.size(34.dp).clip(CircleShape).background(scheme.primary),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Filled.WbSunny, contentDescription = null,
                    tint = scheme.onPrimary, modifier = Modifier.size(20.dp),
                )
            }
            Text("AstroVeda", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface)
        if (!personName.isNullOrBlank()) {
            Text(
                "for $personName",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            teaser(body),
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
        )

        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = scheme.primary.copy(alpha = 0.25f))
        Spacer(Modifier.height(12.dp))
        Text(
            "✨ Your free Vedic reading · AstroVeda",
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}

/**
 * Bottom sheet that previews the [ShareCard] and shares it as an image, or as
 * plain text. [text] is the full reading; the card shows a teaser of it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCardSheet(
    title: String,
    text: String,
    personName: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Share your reading", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))

            // Draw the card into a capturable graphics layer.
            Column(
                Modifier.drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                },
            ) {
                ShareCard(title = title, body = text, personName = personName)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (sharing) return@Button
                    sharing = true
                    scope.launch {
                        runCatching {
                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            val uri = withContext(Dispatchers.IO) { saveCardBitmap(context, bitmap) }
                            shareImage(context, uri, title)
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
                Text("Share image")
            }
            TextButton(onClick = { shareText(context, title, text); onDismiss() }) {
                Text("Share as text instead")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// -- Sharing plumbing ---------------------------------------------------------

internal fun saveCardBitmap(
    context: Context,
    bitmap: Bitmap,
    fileName: String = "astroveda_reading.png",
): android.net.Uri {
    val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
    val file = File(dir, fileName)
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

internal fun shareImage(context: Context, uri: android.net.Uri, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "$title — my Vedic reading from AstroVeda ✨")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share reading"))
}

private fun shareText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "$title — my reading from AstroVeda:\n\n$text")
    }
    context.startActivity(Intent.createChooser(intent, "Share reading"))
}
