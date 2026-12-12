package com.astroveda.app.ui.reveal

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.ReminderSettings
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.ValueMoments
import com.astroveda.app.notif.DailyReminder
import com.astroveda.app.notif.NotificationPermission
import com.astroveda.app.notif.rememberNotificationPermissionRequester
import com.astroveda.app.ui.strings
import com.astroveda.core.CosmicProfile
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val STEPS = 8
private const val STEP_DELAY_MS = 140
private const val STEP_MS = 480
private const val REVEAL_MS = (STEPS - 1) * STEP_DELAY_MS + STEP_MS

/**
 * The one-time cosmic-profile reveal: the user's chart facts appear card by
 * card (all at once when the system has animations off), can be shared as an
 * image, and Continue or system back leads through a notification soft-ask
 * when Android still needs to ask for the permission. [onDone] is called
 * exactly once.
 */
@Composable
fun RevealScreen(onDone: () -> Unit) {
    val currentOnDone by rememberUpdatedState(onDone)
    val chart = UserProfile.chart
    if (chart == null) {
        LaunchedEffect(Unit) { currentOnDone() }
        return
    }
    val language = AstroSettings.language
    val t = RevealText.current()
    val content = remember(chart, language) { RevealContent.of(CosmicProfile.of(chart, Instant.now()), language) }
    val context = LocalContext.current

    var viewLogged by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!viewLogged) {
            viewLogged = true
            Analytics.log(Analytics.Event.REVEAL_VIEW)
        }
    }

    var finished by remember { mutableStateOf(false) }
    val finish = {
        if (!finished) {
            finished = true
            context.findActivity()?.let(ValueMoments::revealCompleted)
            currentOnDone()
        }
    }
    val requestPermission = rememberNotificationPermissionRequester { granted ->
        if (granted) {
            ReminderSettings.enabled = true
            DailyReminder.apply(context)
        }
        finish()
    }
    val declineReminder = {
        ReminderSettings.enabled = false
        DailyReminder.apply(context)
        finish()
    }
    var asking by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val next = {
        if (NotificationPermission.needsRuntimePermission(context) && !ReminderSettings.permissionAsked) {
            asking = true
        } else {
            finish()
        }
    }
    BackHandler(enabled = asking, onBack = declineReminder)
    BackHandler(enabled = !asking, onBack = next)

    AnimatedContent(targetState = asking, label = "reveal") { ask ->
        if (ask) {
            NotificationSoftAsk(t = t, onYes = requestPermission, onNotNow = declineReminder)
        } else {
            ProfileReveal(
                content = content,
                t = t,
                onShare = { sharing = true },
                onContinue = next,
            )
        }
    }
    if (sharing) RevealShareSheet(content = content, t = t, onDismiss = { sharing = false })
}

@Composable
private fun ProfileReveal(content: RevealContent, t: RevealStrings, onShare: () -> Unit, onContinue: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val progress = rememberRevealProgress()
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface, scheme.surface)))
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 28.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Hero(content, t, Modifier.revealStep(progress, 0))
            FactCard(t.moonSign, content.rashi, content.rashiTrait, Modifier.revealStep(progress, 1))
            FactCard(
                t.birthStar, content.nakshatra, content.nakshatraTrait, Modifier.revealStep(progress, 2),
                detail = content.nakshatraDetail,
            )
            FactCard(
                t.ascendant, content.lagna, content.lagnaTrait, Modifier.revealStep(progress, 3),
                detail = "${t.rulingPlanet}: ${content.rulingPlanet}",
            )
            Row(
                Modifier.revealStep(progress, 4).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FactCard(t.element, content.element, content.elementLine, Modifier.weight(1f).fillMaxHeight())
                FactCard(t.nature, content.modality, content.modalityLine, Modifier.weight(1f).fillMaxHeight())
            }
            Row(
                Modifier.revealStep(progress, 5).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FactCard(t.gana, content.gana, content.ganaLine, Modifier.weight(1f).fillMaxHeight())
                FactCard(t.yoni, content.yoni, t.yoniLine, Modifier.weight(1f).fillMaxHeight())
            }
            LuckyCard(content, t, Modifier.revealStep(progress, 6))
            content.mahadasha?.let {
                FactCard(t.mahadasha, it.planet, it.theme, Modifier.revealStep(progress, 7), detail = it.until)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(scheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings().share, style = MaterialTheme.typography.labelLarge.forScript())
            }
            Button(onClick = onContinue, modifier = Modifier.weight(1f)) {
                Text(t.continueLabel, style = MaterialTheme.typography.labelLarge.forScript())
            }
        }
    }
}

@Composable
private fun Hero(content: RevealContent, t: RevealStrings, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = scheme.onPrimaryContainer,
            modifier = Modifier.size(32.dp),
        )
        Text(t.eyebrow, style = MaterialTheme.typography.labelLarge.forScript(), color = scheme.onPrimaryContainer)
        Text(
            content.archetype,
            style = MaterialTheme.typography.displaySmall.forScript(),
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            t.intro,
            style = MaterialTheme.typography.bodyMedium.forScript(),
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FactCard(
    label: String,
    value: String,
    body: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium.forScript(), color = scheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge.forScript(), color = scheme.onSurface)
            detail?.let {
                Text(it, style = MaterialTheme.typography.labelLarge.forScript(), color = scheme.onPrimaryContainer)
            }
            if (body.isNotBlank()) {
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium.forScript(),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun LuckyCard(content: RevealContent, t: RevealStrings, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t.luckyTitle, style = MaterialTheme.typography.labelMedium.forScript(), color = scheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LuckyItem(t.luckyColour, Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ColourSwatch(content.luckyColourKey, Modifier.size(18.dp))
                        Text(content.luckyColour, style = MaterialTheme.typography.titleMedium.forScript())
                    }
                }
                LuckyItem(t.luckyNumber, Modifier.weight(1f)) {
                    Text(content.luckyNumber, style = MaterialTheme.typography.titleMedium)
                }
                LuckyItem(t.luckyDay, Modifier.weight(1f)) {
                    Text(content.luckyDay, style = MaterialTheme.typography.titleMedium.forScript())
                }
            }
        }
    }
}

@Composable
private fun LuckyItem(label: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.forScript(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        value()
    }
}

@Composable
private fun NotificationSoftAsk(t: RevealStrings, onYes: () -> Unit, onNotNow: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val language = AstroSettings.language
    val time = remember(language) {
        LocalTime.of(ReminderSettings.hour, ReminderSettings.minute).format(
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale(language.code, "IN")),
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface)))
            .statusBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = scheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Text(
                    t.askTitle.replace("{time}", time),
                    style = MaterialTheme.typography.headlineSmall.forScript(),
                    textAlign = TextAlign.Center,
                )
                Text(
                    t.askBody,
                    style = MaterialTheme.typography.bodyMedium.forScript(),
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Button(onClick = onYes, modifier = Modifier.fillMaxWidth()) {
                    Text(t.askYes, style = MaterialTheme.typography.labelLarge.forScript())
                }
                TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth()) {
                    Text(t.askNo, style = MaterialTheme.typography.labelLarge.forScript())
                }
            }
        }
    }
}

/**
 * 0→1 over the whole staggered reveal. Starts complete when the system has
 * animations turned off or the reveal already played (e.g. after rotation).
 */
@Composable
private fun rememberRevealProgress(): Animatable<Float, AnimationVector1D> {
    val context = LocalContext.current
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played || animationsOff(context)) 1f else 0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(REVEAL_MS, easing = LinearEasing))
        played = true
    }
    return progress
}

/** Fades and lifts the [step]-th block in as [progress] passes its slot. */
private fun Modifier.revealStep(progress: Animatable<Float, AnimationVector1D>, step: Int): Modifier =
    graphicsLayer {
        val local = ((progress.value * REVEAL_MS - step * STEP_DELAY_MS) / STEP_MS).coerceIn(0f, 1f)
        val eased = FastOutSlowInEasing.transform(local)
        alpha = eased
        translationY = (1f - eased) * 24.dp.toPx()
    }

private fun animationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** This style in the system font unless the app language is English. */
@Composable
@ReadOnlyComposable
internal fun TextStyle.forScript(): TextStyle =
    if (AstroSettings.language == AstroSettings.Language.ENGLISH) this else copy(fontFamily = FontFamily.Default)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
