package com.astroveda.app.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingGroup
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.UserProfile
import com.astroveda.app.ui.birth.BirthEntry
import com.astroveda.app.ui.birth.rememberBirthEntryState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Entry point
// ---------------------------------------------------------------------------

/**
 * Hero "Reports" hub.
 *
 * Internal navigation: tapping a topic card swaps the composition to
 * [ReportDetailScreen] — no NavController hop is needed because the detail
 * screen is self-contained and simple back-navigation is handled by
 * [openTopic] state.
 *
 * Birth-entry flow: if [UserProfile.chart] is null the screen shows a
 * friendly onboarding prompt (no "kundli"/"cast" jargon) with an inline
 * [BirthEntry] form and a primary CTA button.  Casting happens on a
 * background dispatcher, matching [KundliViewModel.cast] precedent.
 */
@Composable
fun ReportsScreen(
    modifier: Modifier = Modifier,
    initialTopic: ReadingTopic? = null,
    onConsumeInitialTopic: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
) {
    var openTopic by remember { mutableStateOf<ReadingTopic?>(null) }
    val isPremium by PremiumStore.isPremium.collectAsState()

    val tryOpen: (ReadingTopic) -> Unit = { topic ->
        if (topic.isPremium && !isPremium) onOpenPremium() else openTopic = topic
    }

    // Deep-link: when the caller (e.g. the Home daily-horoscope card) requests a
    // topic, open it once and clear the request so back-navigation returns here.
    LaunchedEffect(initialTopic, isPremium) {
        if (initialTopic != null) {
            if (initialTopic.isPremium && !isPremium) {
                onOpenPremium()
            } else {
                openTopic = initialTopic
            }
            onConsumeInitialTopic()
        }
    }

    // The reading detail slides in from the right over the list, and back out on
    // return — a forward/back motion like Google's list→detail screens.
    AnimatedContent(
        targetState = openTopic,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(tween(300)) { it } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(300)) { -it / 4 } + fadeOut(tween(200)))
            } else {
                (slideInHorizontally(tween(300)) { -it / 4 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(300)) { it } + fadeOut(tween(200)))
            }
        },
        label = "reading-detail",
    ) { topic ->
        if (topic != null) {
            // System back (incl. the predictive-back gesture) peels the reading
            // away and returns to the list.
            com.astroveda.app.ui.PredictiveBackContainer(
                enabled = openTopic != null,
                onBack = { openTopic = null },
            ) {
                ReportDetailScreen(
                    topic = topic,
                    onBack = { openTopic = null },
                    modifier = modifier,
                )
            }
        } else {
            val chart = UserProfile.chart
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ReportsHeader()

                if (chart == null) {
                    BirthOnboardingSection()
                } else {
                    val s = com.astroveda.app.ui.strings()
                    ReadingSection(
                        label = s.secHoroscope,
                        topics = ReadingTopic.entries.filter { it.group == ReadingGroup.HOROSCOPE },
                        isPremium = isPremium,
                        onTopicClick = tryOpen,
                    )
                    ReadingSection(
                        label = s.secYourLife,
                        topics = ReadingTopic.entries.filter { it.group == ReadingGroup.LIFE },
                        isPremium = isPremium,
                        onTopicClick = tryOpen,
                    )
                    ReadingSection(
                        label = s.secHighlights,
                        topics = ReadingTopic.entries.filter { it.group == ReadingGroup.HIGHLIGHTS },
                        isPremium = isPremium,
                        onTopicClick = tryOpen,
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun ReportsHeader() {
    val s = com.astroveda.app.ui.strings()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(s.readingsTitle, style = MaterialTheme.typography.headlineMedium)
        Text(
            s.readingsSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Onboarding / birth-entry state (no chart yet)
// ---------------------------------------------------------------------------

@Composable
private fun BirthOnboardingSection() {
    val scope = rememberCoroutineScope()
    val birthState = rememberBirthEntryState()
    var isCasting by remember { mutableStateOf(false) }
    var castError by remember { mutableStateOf<String?>(null) }

    // Hero prompt above the form.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Unlock your personal readings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Add your birth details once — we'll read your stars for career, " +
                "love, health and the year ahead.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }

    // Inline birth-entry form (reuses the shared component).
    BirthEntry(state = birthState, title = "Your birth details")

    // Error surface — shown only when the last cast attempt failed.
    castError?.let { message ->
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    val birth = birthState.toBirthInput()
    Button(
        onClick = {
            val b = birth ?: return@Button
            isCasting = true
            castError = null
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.Default) {
                        val chart = Astro.engine(AstroSettings.chartConfig()).computeChart(b)
                        UserProfile.set(b, chart, birthState.city?.label)
                    }
                }
                isCasting = false
                result.onFailure { castError = it.message ?: "Something went wrong. Please try again." }
                // On success UserProfile.chart becomes non-null via mutableStateOf,
                // which triggers recomposition and renders the readings hub.
            }
        },
        enabled = birth != null && !isCasting,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            if (isCasting) "Setting up your readings…" else "Get my readings",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// ---------------------------------------------------------------------------
// A labelled section of reading cards
// ---------------------------------------------------------------------------

@Composable
private fun ReadingSection(
    label: String,
    topics: List<ReadingTopic>,
    isPremium: Boolean,
    onTopicClick: (ReadingTopic) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 4.dp),
        )
        topics.forEach { topic ->
            ReadingCard(
                topic = topic,
                locked = topic.isPremium && !isPremium,
                onClick = { onTopicClick(topic) },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Individual topic card
// ---------------------------------------------------------------------------

@Composable
private fun ReadingCard(
    topic: ReadingTopic,
    locked: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = topic.blurb,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (locked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Premium — tap to unlock",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open ${topic.title} reading",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
