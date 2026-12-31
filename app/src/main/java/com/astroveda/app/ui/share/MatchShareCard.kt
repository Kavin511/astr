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
import com.astroveda.app.ui.reveal.PLAY_LINK
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Branded card of a match result: the score and each porutham, with no birth details. */
@Composable
internal fun MatchShareCard(content: MatchCardContent, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .width(340.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface)))
            .border(1.dp, scheme.primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(24.dp),
    ) {
        Text(content.title, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
        Text(content.sides, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)

        Spacer(Modifier.height(14.dp))
        Text(
            content.guna,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = scheme.primary,
        )
        Text(content.verdict, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)

        if (content.poruthamCount != null) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = scheme.primary.copy(alpha = 0.25f))
            Spacer(Modifier.height(10.dp))
            Text(
                content.poruthamCount,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                content.poruthamRows.forEach { (name, grade) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                        Text(grade, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("JeeveAstro", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MatchShareSheet(content: MatchCardContent, onDismiss: () -> Unit) {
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
            Text(t.shareResult, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))

            Column(
                Modifier.drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                },
            ) {
                MatchShareCard(content)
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
                                saveBitmapToCache(context, bitmap, "pushya_match.png")
                            }
                            shareImage(context, uri, t.shareResult, t.todayShareFooter.replace("{link}", PLAY_LINK))
                            Analytics.log(Analytics.Event.SHARE_CARD, mapOf("kind" to "match_image"))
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
            Spacer(Modifier.height(12.dp))
        }
    }
}
