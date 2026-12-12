package com.astroveda.app.ui.reveal

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroveda.app.data.Analytics
import com.astroveda.app.ui.share.saveBitmapToCache
import com.astroveda.app.ui.share.shareFile
import com.astroveda.core.LuckyRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

private const val IMAGE_WIDTH = 1080
private const val IMAGE_HEIGHT = 1350
private val CARD_WIDTH = 360.dp
private val CARD_HEIGHT = 450.dp

/** The cosmic profile as a 4:5 card, laid out at a fixed 360×450 dp with font scale 1. */
@Composable
private fun RevealShareCard(content: RevealContent, t: RevealStrings, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val facts = listOf(
        t.moonSign to content.rashi,
        t.birthStar to content.nakshatra,
        t.ascendant to content.lagna,
        t.rulingPlanet to content.rulingPlanet,
        t.element to content.element,
        t.nature to content.modality,
        t.gana to content.gana,
        t.yoni to content.yoni,
    )
    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface)))
            .padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(scheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.WbSunny, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
            }
            Text("JeeveAstro", style = typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(14.dp))
        Text(t.cardHeading, style = typography.labelLarge.forScript(), color = scheme.onPrimaryContainer)
        Text(
            content.archetype,
            style = typography.headlineMedium.forScript(),
            color = scheme.onSurface,
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 23.sp),
        )
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
            facts.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (label, value) -> CardFact(label, value, Modifier.weight(1f)) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t.luckyTitle, style = typography.labelMedium.forScript(), color = scheme.onSurfaceVariant)
            ColourSwatch(content.luckyColourKey, Modifier.size(14.dp))
            Text(
                "${content.luckyColour} · ${content.luckyNumber} · ${content.luckyDay}",
                style = typography.labelLarge.forScript(),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = scheme.primary.copy(alpha = 0.3f))
        Spacer(Modifier.height(8.dp))
        Text("✨ ${t.madeWith}", style = typography.labelMedium.forScript(), color = scheme.onSurface, maxLines = 1)
        Text(t.freeOnPlay, style = typography.labelSmall.forScript(), color = scheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun CardFact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.forScript(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.forScript(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 15.sp),
        )
    }
}

/** A round swatch of a [LuckyRules] colour, outlined so white stays visible. */
@Composable
internal fun ColourSwatch(colourKey: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(Color(LuckyRules.colourArgb(colourKey)))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
    )
}

/**
 * Bottom sheet that previews the share card and shares it as a 1080×1350 PNG
 * with the Play link in the message, or the whole profile as plain text. A
 * failed image capture falls back to the text share.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevealShareSheet(content: RevealContent, t: RevealStrings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    var sharing by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                t.shareSheetTitle,
                style = MaterialTheme.typography.titleMedium.forScript(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))

            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val w = CARD_WIDTH.roundToPx()
                        val h = CARD_HEIGHT.roundToPx()
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        val fit = min(1f, constraints.maxWidth / w.toFloat())
                        layout((w * fit).roundToInt(), (h * fit).roundToInt()) {
                            placeable.placeWithLayer(0, 0) {
                                scaleX = fit
                                scaleY = fit
                                transformOrigin = TransformOrigin(0f, 0f)
                            }
                        }
                    }
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
                    RevealShareCard(
                        content = content,
                        t = t,
                        modifier = Modifier
                            .width(CARD_WIDTH)
                            .height(CARD_HEIGHT)
                            .drawWithContent {
                                val sx = IMAGE_WIDTH / size.width
                                val sy = IMAGE_HEIGHT / size.height
                                layer.record(IntSize(IMAGE_WIDTH, IMAGE_HEIGHT)) {
                                    scale(sx, sy, pivot = Offset.Zero) { this@drawWithContent.drawContent() }
                                }
                                scale(1 / sx, 1 / sy, pivot = Offset.Zero) { drawLayer(layer) }
                            },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (sharing) return@Button
                    sharing = true
                    scope.launch {
                        val shared = try {
                            val bitmap = layer.toImageBitmap().asAndroidBitmap()
                            val uri = withContext(Dispatchers.IO) {
                                saveBitmapToCache(context, bitmap, "pushya_cosmic_profile.png")
                            }
                            shareFile(
                                context, uri, "image/png", t.shareSheetTitle,
                                "${t.madeWith} ✨\n${t.shareInvite} $PLAY_LINK",
                            )
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        if (shared) {
                            Analytics.log(Analytics.Event.REVEAL_SHARE)
                            Analytics.log(Analytics.Event.SHARE_CARD, mapOf("kind" to "reveal"))
                        } else {
                            shareProfileText(context, t, content)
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
                Text(t.shareImage, style = MaterialTheme.typography.labelLarge.forScript())
            }
            TextButton(onClick = { shareProfileText(context, t, content); onDismiss() }) {
                Text(t.shareAsText, style = MaterialTheme.typography.labelLarge.forScript())
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun shareProfileText(context: Context, t: RevealStrings, content: RevealContent) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, content.shareText(t))
    }
    runCatching { context.startActivity(Intent.createChooser(intent, t.shareSheetTitle)) }
        .onSuccess { Analytics.log(Analytics.Event.REVEAL_SHARE) }
}
