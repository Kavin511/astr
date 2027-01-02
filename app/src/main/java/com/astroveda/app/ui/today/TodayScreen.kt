package com.astroveda.app.ui.today

import android.text.format.DateFormat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.City
import com.astroveda.app.data.NativeCityNames
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ProfileStore
import com.astroveda.app.ui.planner.PlannerText
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.RevealStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.ValueMoments
import com.astroveda.app.ui.birth.BirthOnboarding
import com.astroveda.app.ui.birth.CityPickerField
import com.astroveda.app.ui.chart.VedicChart
import com.astroveda.app.ui.match.MatchText
import com.astroveda.app.ui.match.PoruthamText
import com.astroveda.app.ui.reveal.RevealText
import com.astroveda.app.ui.share.PanchangShareSheet
import com.astroveda.app.ui.share.ShareText
import com.astroveda.app.ui.share.panchangShareContent
import com.astroveda.app.ui.strings
import com.astroveda.core.Band
import com.astroveda.core.Chart
import com.astroveda.core.ChartInsights
import com.astroveda.core.DailyLucky
import com.astroveda.core.DayFlag
import com.astroveda.core.DayOutlook
import com.astroveda.core.LuckyRules
import com.astroveda.core.Muhurta
import com.astroveda.core.MuhurtaDay
import com.astroveda.core.ObservanceDay
import com.astroveda.core.Panchang
import com.astroveda.core.Phrases
import com.astroveda.core.TimeWindow
import com.astroveda.core.phrasesFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The Today home (start tab): greeting, day score, Panchang, timings, lucky elements and observances. */
@Composable
fun TodayScreen(
    onOpenReading: (ReadingTopic) -> Unit,
    onOpenReadings: () -> Unit,
    onOpenKundli: () -> Unit,
    onOpenMatch: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenPlanner: () -> Unit = {},
    onOpenTimeline: () -> Unit = {},
    onAsk: (() -> Unit)? = null,
) {
    val restored by ProfileStore.restored.collectAsState()
    val chart = UserProfile.chart
    val city = PanchangSettings.city
    IndicSafeTypography {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                !restored -> Skeleton()
                chart == null -> BirthOnboarding()
                city == null -> Skeleton()
                else -> TodayContent(chart, city, onOpenReading, onOpenReadings, onOpenKundli, onOpenMatch, onOpenPremium, onOpenPlanner, onOpenTimeline, onAsk)
            }
        }
    }
}

private sealed interface TodayState {
    data object Loading : TodayState
    data object Failed : TodayState
    data class Ready(val data: TodayData) : TodayState
}

@Composable
private fun TodayContent(
    chart: Chart,
    city: City,
    onOpenReading: (ReadingTopic) -> Unit,
    onOpenReadings: () -> Unit,
    onOpenKundli: () -> Unit,
    onOpenMatch: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenTimeline: () -> Unit,
    onAsk: (() -> Unit)?,
) {
    val t = TodayText.current()
    val lang = AstroSettings.language
    val phrases = remember(lang) { phrasesFor(lang.code) }
    val locale = remember(lang) { Locale(lang.code, "IN") }
    val zone = remember(city.tz) { ZoneId.of(city.tz) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)

    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = Instant.now()
        }
    }
    LifecycleResumeEffect(Unit) {
        now = Instant.now()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) { Analytics.log(Analytics.Event.TODAY_VIEW) }

    val date = now.atZone(zone).toLocalDate()
    val config = UserProfile.chartConfig
    var attempt by remember { mutableIntStateOf(0) }
    val state by produceState<TodayState>(
        initialValue = TodayRepository.cached(date, city, chart, config)?.let { TodayState.Ready(it) }
            ?: TodayState.Loading,
        date, city, chart, config, attempt,
    ) {
        value = TodayRepository.cached(date, city, chart, config)?.let { TodayState.Ready(it) } ?: TodayState.Loading
        value = try {
            TodayState.Ready(TodayRepository.load(date, city, chart, config))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ValueMoments.errorShown()
            TodayState.Failed
        }
    }
    val fmt = remember(locale, zone, is24Hour, date) { TimeFormat(locale, zone, is24Hour, date) }

    Greeting(t, date, locale)
    KundliSnapshotCard(t, chart, phrases, onOpenKundli)
    when (val s = state) {
        TodayState.Loading -> Skeleton()
        TodayState.Failed -> ErrorCard(t.loadError) { attempt++ }
        is TodayState.Ready -> {
            val moonSignLord = ChartInsights.signLord(chart.planet("Moon").signIndex)
            DayScoreCard(t, s.data.outlook, s.data.panchang.tithis.first().index, now, fmt, phrases, moonSignLord, onAsk, onOpenPremium) {
                onOpenReading(ReadingTopic.TODAY)
            }
            MatchCard(onOpenMatch)
            GoodForCard(t, s.data.muhurta)
            PanchangCard(t, s.data.panchang, city, locale, fmt, phrases, s.data.observances)
            TimingsCard(t, s.data.panchang, now, fmt)
            LuckyCard(t, s.data.outlook.lucky, now, fmt, phrases, lang.code)
            ObservancesCard(t, s.data.observances, date, locale)
        }
    }
    QuickTiles(t, onOpenKundli, onOpenMatch, onOpenReadings, onOpenPremium, onOpenPlanner, onOpenTimeline)
    val revealShown by RevealStore.shown.collectAsState()
    if (!revealShown) RevealCard(t)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun IndicSafeTypography(content: @Composable () -> Unit) {
    if (AstroSettings.language == AstroSettings.Language.ENGLISH) {
        content()
    } else {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            shapes = MaterialTheme.shapes,
            typography = MaterialTheme.typography.withFontFamily(FontFamily.Default),
            content = content,
        )
    }
}

private fun Typography.withFontFamily(f: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = f),
    displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f),
    headlineMedium = headlineMedium.copy(fontFamily = f),
    headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f),
)

// ---------------------------------------------------------------------------
// Cards
// ---------------------------------------------------------------------------

@Composable
private fun Greeting(t: TodayStrings, date: LocalDate, locale: Locale) {
    val name = UserProfile.givenName
    val dateText = remember(date, locale) { DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(date) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (name == null) t.namaste else t.namasteName.fill("name" to name),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            "${t.varaNames[date.dayOfWeek.value % 7]} · $dateText",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KundliSnapshotCard(t: TodayStrings, chart: Chart, phrases: Phrases, onOpenKundli: () -> Unit) {
    val moon = chart.planet("Moon")
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenKundli),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VedicChart(chart, AstroSettings.chartStyle, Modifier.size(88.dp), compact = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(strings().navKundli, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                LabelValue(RevealText.current().moonSign, phrases.signName[moon.signIndex])
                LabelValue(t.nakshatra, phrases.nakshatraName[moon.nakshatra] ?: moon.nakshatra)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
internal fun bandColor(band: Band): Color = when (band) {
    Band.FAVOURABLE -> Color(0xFF2E7D32)
    Band.MIXED -> MaterialTheme.colorScheme.onPrimaryContainer
    Band.CAREFUL -> MaterialTheme.colorScheme.error
}

@Composable
private fun DayScoreCard(
    t: TodayStrings,
    outlook: DayOutlook,
    tithi: Int,
    now: Instant,
    fmt: TimeFormat,
    phrases: Phrases,
    moonSignLord: String,
    onAsk: (() -> Unit)?,
    onOpenPremium: () -> Unit,
    onRead: () -> Unit,
) {
    val isPremium by PremiumStore.isPremium.collectAsState()
    val current = outlook.at(now)
    val shift = outlook.nextShift(now)
    val color = bandColor(current.band)
    SectionCard(t.dayScoreTitle) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ScoreRing(current.score, color)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f), contentColor = color) {
                    Text(
                        t.bandName(current.band),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Text(t.why(current.why, phrases, moonSignLord), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(
            t.tip(current, phrases),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            t.remedy(outlook.varaLord, phrases),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(t.dayDo(tithi), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(t.dayDont(tithi), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        if (!isPremium) {
            TextButton(onClick = onOpenPremium) { Text("${t.premiumTile} · ${t.premiumTileHint}") }
        }
        if (shift != null) {
            val up = shift.score > current.score
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    if (up) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    tint = bandColor(shift.band),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    (if (up) t.improvesAfter else t.dipsAfter).fill("time" to fmt.time(shift.from)),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Button(onClick = onRead, modifier = Modifier.fillMaxWidth()) { Text(t.readToday) }
        onAsk?.let {
            androidx.compose.material3.OutlinedButton(onClick = it, modifier = Modifier.fillMaxWidth()) {
                Text(com.astroveda.app.ui.ask.AskText.current().askAboutDay)
            }
        }
    }
}

@Composable
private fun MatchCard(onOpenMatch: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenMatch),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    strings().matchTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    MatchText.current().subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    PoruthamText.current().title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun GoodForCard(t: TodayStrings, day: MuhurtaDay) {
    SectionCard(t.goodForHeading(day)) {
        val reason = when {
            DayFlag.CHANDRASHTAMA in day.flags -> t.notTodayChandrashtama
            DayFlag.NAIDHANA_TARA in day.flags -> t.notTodayNaidhana
            DayFlag.AMAVASYA in day.flags -> t.notTodayAmavasya
            DayFlag.RIKTA_TITHI in day.flags -> t.notTodayRikta
            else -> null
        }
        val good = Muhurta.goodFor(day)
        when {
            reason != null -> Text(reason, style = MaterialTheme.typography.bodyMedium)
            good.isEmpty() -> Text(t.goodForNone, style = MaterialTheme.typography.bodyMedium)
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                good.forEach { p ->
                    Surface(shape = RoundedCornerShape(50), color = Color(0xFF2E7D32).copy(alpha = 0.14f), contentColor = Color(0xFF2E7D32)) {
                        Text(t.purposeNames.getValue(p), style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
        }
        if (reason == null && DayFlag.MERCURY_RETRO in day.flags) {
            Text(t.mercuryRetroNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScoreRing(score: Int, color: Color) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
            drawArc(color, startAngle = -90f, sweepAngle = 360f * score / 100f, useCenter = false, style = stroke)
        }
        Text(score.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PanchangCard(
    t: TodayStrings,
    p: Panchang,
    city: City,
    locale: Locale,
    fmt: TimeFormat,
    phrases: Phrases,
    observances: List<ObservanceDay>,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val cityLabel = NativeCityNames.localized(city, AstroSettings.language).label
    SectionCard(t.panchangTitle) {
        AssistChip(
            onClick = { picking = !picking },
            label = { Text(cityLabel) },
            leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = { Icon(Icons.Filled.Edit, contentDescription = t.changeCity, modifier = Modifier.size(16.dp)) },
        )
        if (picking) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CityPickerField(
                    selected = PanchangSettings.chosen,
                    onSelect = { picked ->
                        if (picked != null) {
                            PanchangSettings.setCity(picked)
                            picking = false
                        }
                    },
                    label = t.panchangCity,
                )
                if (PanchangSettings.chosen != null) {
                    TextButton(onClick = {
                        PanchangSettings.setCity(null)
                        picking = false
                    }) { Text(t.useBirthPlace) }
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            LabelValue(t.sunrise, fmt.time(p.sunrise), Modifier.weight(1f))
            LabelValue(t.sunset, fmt.time(p.sunset), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            LabelValue(t.moonrise, p.moonrise?.let(fmt::time) ?: "—", Modifier.weight(1f))
            LabelValue(t.moonset, p.moonset?.let(fmt::time) ?: "—", Modifier.weight(1f))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LabelValue(t.tithi, t.spanLine(p.tithis, p.nextSunrise, t::tithiName, fmt::time), caption = t.pakshaName(p.paksha))
        LabelValue(t.nakshatra, t.spanLine(p.nakshatras, p.nextSunrise, phrases::nakshatra, fmt::time))
        LabelValue(t.yoga, t.spanLine(p.yogas, p.nextSunrise, { t.yogaNames[it] }, fmt::time))
        LabelValue(t.karana, t.spanLine(p.karanas, p.nextSunrise, t::karanaName, fmt::time))
        OutlinedButton(onClick = { sharing = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(ShareText.current().sharePanchang)
        }
    }
    if (sharing) {
        val footer = ShareText.current().todayShareFooter
        PanchangShareSheet(panchangShareContent(t, p, cityLabel, locale, fmt, phrases, observances, footer)) { sharing = false }
    }
}

@Composable
private fun LabelValue(label: String, value: String, modifier: Modifier = Modifier, caption: String? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
        if (caption != null) {
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TimingsCard(t: TodayStrings, p: Panchang, now: Instant, fmt: TimeFormat) {
    val avoid = listOf(t.rahuKaal to p.rahuKaal, t.yamaganda to p.yamaganda, t.gulika to p.gulika)
    val good = listOf(t.abhijit to p.abhijit, t.brahmaMuhurta to p.brahmaMuhurta)
    SectionCard(t.timingsTitle) {
        val active = avoid.firstOrNull { now in it.second }
        if (active != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    t.nowEnds.fill("name" to active.first, "time" to fmt.time(active.second.end)),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Text(t.avoid, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
        avoid.forEach { (name, window) -> TimingRow(name, window, now, fmt, t, MaterialTheme.colorScheme.error, announce = false) }
        Text(t.auspicious, style = MaterialTheme.typography.labelLarge, color = bandColor(Band.FAVOURABLE))
        good.forEach { (name, window) ->
            if (window == null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        t.noAbhijit,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                TimingRow(name, window, now, fmt, t, bandColor(Band.FAVOURABLE), announce = true)
            }
        }
    }
}

@Composable
private fun TimingRow(
    name: String,
    window: TimeWindow,
    now: Instant,
    fmt: TimeFormat,
    t: TodayStrings,
    accent: Color,
    announce: Boolean,
) {
    val isNow = now in window
    val over = !now.isBefore(window.end)
    Column(Modifier.fillMaxWidth().alpha(if (over) 0.5f else 1f)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isNow) accent else accent.copy(alpha = 0.3f)),
                )
                Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (isNow) FontWeight.SemiBold else null)
            }
            Text(fmt.range(window), style = MaterialTheme.typography.bodyMedium)
        }
        if (isNow && announce) {
            Text(
                t.nowEnds.fill("name" to name, "time" to fmt.time(window.end)),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
    }
}

@Composable
private fun LuckyCard(
    t: TodayStrings,
    lucky: DailyLucky,
    now: Instant,
    fmt: TimeFormat,
    phrases: Phrases,
    langCode: String,
) {
    SectionCard(t.luckyTitle) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(t.luckyColour, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(LuckyRules.colourArgb(lucky.colourKey)))
                            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), CircleShape),
                    )
                    Text(LuckyRules.colourName(lucky.colourKey, langCode), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(t.luckyNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(lucky.number.toString(), style = MaterialTheme.typography.titleLarge)
            }
        }
        lucky.horaAfter(now)?.let { hora ->
            LabelValue(
                t.luckyHora,
                "${t.horaOf.fill("planet" to phrases.planet(hora.lord))} · ${fmt.range(hora.window)}",
            )
        }
    }
}

@Composable
private fun ObservancesCard(t: TodayStrings, observances: List<ObservanceDay>, today: LocalDate, locale: Locale) {
    val dayFormat = remember(locale) { DateTimeFormatter.ofPattern("EEE, d MMM", locale) }
    SectionCard(t.upcomingTitle) {
        if (observances.isEmpty()) {
            Text(
                t.noObservances.fill("days" to TodayRepository.OBSERVANCE_DAYS.toString()),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        observances.forEach { o ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when (o.date) {
                        today -> t.today
                        today.plusDays(1) -> t.tomorrow
                        else -> dayFormat.format(o.date)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(112.dp),
                )
                Text(t.observanceName(o), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun QuickTiles(
    t: TodayStrings,
    onOpenKundli: () -> Unit,
    onOpenMatch: () -> Unit,
    onOpenReadings: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenTimeline: () -> Unit,
) {
    val s = strings()
    val p = PlannerText.current()
    val isPremium by PremiumStore.isPremium.collectAsState()
    val hint by PremiumStore.upgradeHint.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            t.exploreTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(s.navKundli, null, Icons.Filled.GridView, onOpenKundli, Modifier.weight(1f))
            Tile(s.navMatch, null, Icons.Filled.Favorite, onOpenMatch, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(s.navReadings, null, Icons.Filled.AutoStories, onOpenReadings, Modifier.weight(1f))
            Tile(p.tile, null, Icons.Filled.Flag, onOpenPlanner, Modifier.weight(1f))
        }
        Tile(com.astroveda.app.ui.timeline.TimelineText.current().title, null, Icons.Filled.Timeline, onOpenTimeline, Modifier.fillMaxWidth())
        if (!isPremium) {
            Tile(t.premiumTile, hint ?: t.premiumTileHint, Icons.Filled.WorkspacePremium, onOpenPremium, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Tile(label: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (subtitle == null) 56.dp else 64.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun RevealCard(t: TodayStrings) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { RevealStore.requestReveal() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    t.revealTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    t.revealBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onRetry) { Text(strings().tryAgain) }
        }
    }
}

@Composable
private fun Skeleton() {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeleton-alpha",
    )
    Column(Modifier.alpha(pulse), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SkeletonBlock(height = 220.dp)
        SkeletonBlock(height = 260.dp)
        SkeletonBlock(height = 160.dp)
    }
}

@Composable
private fun SkeletonBlock(height: Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}
