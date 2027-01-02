package com.astroveda.app.ui.reports

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroveda.app.theme.Amber20
import com.astroveda.app.theme.Saffron40
import com.astroveda.core.AreaScore
import com.astroveda.core.Band
import com.astroveda.core.LifeArea
import com.astroveda.core.LuckyRules
import com.astroveda.core.Section
import java.text.DateFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/** Numbers and weekday names in the app language. */
internal class ReadingFormat(langCode: String) {
    private val locale = Locale.Builder().setLanguage(langCode).setRegion("IN").setUnicodeLocaleKeyword("nu", "latn").build()
    private val numbers = NumberFormat.getIntegerInstance(locale)

    fun number(n: Int): String = numbers.format(n.toLong())

    /** [day] is 0 = Sunday … 6 = Saturday. */
    fun weekday(day: Int): String = DateFormatSymbols.getInstance(locale).weekdays[day + 1]
}

private val FavourableGreen = Color(0xFF2E7D32)

private fun bandColor(band: Band): Color = when (band) {
    Band.FAVOURABLE -> FavourableGreen
    Band.MIXED -> Amber20
    Band.CAREFUL -> Saffron40
}

private fun TextStyle.native(): TextStyle = copy(fontFamily = FontFamily.Default)

private fun describe(t: ReadingStrings, f: ReadingFormat, area: LifeArea, score: Int, band: Band = Band.of(score)): String =
    t.scoreDescription
        .replace("{area}", t.areaNames.getValue(area))
        .replace("{score}", f.number(score))
        .replace("{band}", t.bandNames.getValue(band))

/**
 * The reading's headline score: the first [AreaScore] with its band and why
 * line, then a tile per further area.
 */
@Composable
internal fun ScoreHeader(scores: List<AreaScore>, t: ReadingStrings, f: ReadingFormat) {
    val main = scores.first()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = describe(t, f, main.area, main.score, main.band)
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ScoreRing(main, f)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = t.areaNames.getValue(main.area),
                        style = MaterialTheme.typography.titleMedium.native(),
                    )
                    Text(
                        text = t.bandNames.getValue(main.band),
                        style = MaterialTheme.typography.labelLarge.native(),
                        fontWeight = FontWeight.SemiBold,
                        color = bandColor(main.band),
                    )
                }
            }
            Text(
                text = main.why,
                style = MaterialTheme.typography.bodyMedium.native(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (scores.size > 1) {
                Text(
                    text = t.overallNote,
                    style = MaterialTheme.typography.bodySmall.native(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    scores.drop(1).forEach { AreaTile(it, t, f, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ScoreRing(score: AreaScore, f: ReadingFormat) {
    Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { score.score / 100f },
            modifier = Modifier.fillMaxSize(),
            color = bandColor(score.band),
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            strokeWidth = 6.dp,
        )
        Text(
            text = f.number(score.score),
            style = MaterialTheme.typography.titleLarge.native(),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun AreaTile(score: AreaScore, t: ReadingStrings, f: ReadingFormat, modifier: Modifier) {
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = describe(t, f, score.area, score.score) },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = f.number(score.score),
                style = MaterialTheme.typography.titleMedium.native(),
                fontWeight = FontWeight.Bold,
                color = bandColor(score.band),
            )
            Text(
                text = t.areaNames.getValue(score.area),
                style = MaterialTheme.typography.labelSmall.native(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.5.sp),
            )
        }
    }
}

/** Lucky colour (with swatch), number and, for the lifelong ones, weekday. */
@Composable
internal fun LuckyRow(lucky: LuckyElements, t: ReadingStrings, f: ReadingFormat, langCode: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = lucky.title,
                style = MaterialTheme.typography.titleSmall.native(),
                fontWeight = FontWeight.SemiBold,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LuckyItem(t.luckyColour, LuckyRules.colourName(lucky.colourKey, langCode), Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(LuckyRules.colourArgb(lucky.colourKey)))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    )
                }
                LuckyItem(t.luckyNumber, f.number(lucky.number), Modifier.weight(1f))
                lucky.weekday?.let { LuckyItem(t.luckyDay, f.weekday(it), Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LuckyItem(
    label: String,
    value: String,
    modifier: Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.native(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            leading?.invoke()
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.native(),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * One section of a reading. A scored section shows its score pill when
 * [showScore], and its expandable why line when [showWhy].
 */
@Composable
internal fun SectionCard(
    section: Section,
    t: ReadingStrings,
    f: ReadingFormat,
    showScore: Boolean,
    showWhy: Boolean = showScore,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val area = section.area
            val score = section.score?.takeIf { showScore }
            if (section.heading.isNotBlank() || score != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = section.heading,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium.native(),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (score != null && area != null) ScorePill(area, score, t, f)
                }
            }
            section.paragraphs.forEach { paragraph ->
                Text(
                    text = paragraph,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp).native(),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            val why = section.why
            if (showWhy && why != null) WhyLine(why, t)
        }
    }
}

@Composable
private fun ScorePill(area: LifeArea, score: Int, t: ReadingStrings, f: ReadingFormat) {
    val band = Band.of(score)
    Surface(
        modifier = Modifier.clearAndSetSemantics { contentDescription = describe(t, f, area, score) },
        shape = RoundedCornerShape(50),
        color = bandColor(band).copy(alpha = 0.12f),
        contentColor = bandColor(band),
    ) {
        Text(
            text = "${f.number(score)} · ${t.bandNames.getValue(band)}",
            style = MaterialTheme.typography.labelMedium.native(),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun WhyLine(why: String, t: ReadingStrings) {
    var open by rememberSaveable(why) { mutableStateOf(false) }
    Column {
        TextButton(onClick = { open = !open }, contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(text = t.why, style = MaterialTheme.typography.labelLarge.native())
            Icon(
                imageVector = if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = open) {
            Text(
                text = why,
                style = MaterialTheme.typography.bodyMedium.native(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The premium part of a preview: blurred on API 31+, placeholder bars below,
 * faded out and hidden from accessibility services.
 */
@Composable
internal fun LockedSections(sections: List<Section>, t: ReadingStrings, f: ReadingFormat) {
    val fadeTo = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .clip(RoundedCornerShape(16.dp))
            .clearAndSetSemantics { contentDescription = t.lockedDescription },
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Column(
                modifier = Modifier
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .blur(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                sections.forEach { SectionCard(it, t, f, showScore = true, showWhy = false) }
            }
        } else {
            PlaceholderSections(sections.size)
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, fadeTo))),
        )
    }
}

@Composable
private fun PlaceholderSections(count: Int) {
    val bar = MaterialTheme.colorScheme.outlineVariant
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(count.coerceAtMost(3)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bar),
                    )
                    listOf(1f, 0.92f, 0.85f, 0.6f).forEach { width ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(width)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bar),
                        )
                    }
                }
            }
        }
    }
}

/** Call to action under a preview: opens the paywall, with the plan hint when known. */
@Composable
internal fun UnlockCard(t: ReadingStrings, hint: String?, onOpenPremium: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    text = t.unlockTitle,
                    style = MaterialTheme.typography.titleMedium.native(),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(text = t.unlockBody, style = MaterialTheme.typography.bodyMedium.native())
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelLarge.native(),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Button(onClick = onOpenPremium, modifier = Modifier.fillMaxWidth()) {
                Text(text = t.unlockButton, style = MaterialTheme.typography.labelLarge.native())
            }
        }
    }
}
