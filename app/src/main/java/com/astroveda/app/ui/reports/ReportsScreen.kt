package com.astroveda.app.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingAccess
import com.astroveda.app.data.ReadingGroup
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.Viewing
import com.astroveda.app.ui.PremiumPreviewChip
import com.astroveda.app.ui.birth.BirthOnboarding
import com.astroveda.app.ui.kundli.ViewingChip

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
    onAsk: ((com.astroveda.app.data.ask.AskTopic) -> Unit)? = null,
) {
    var openTopic by rememberSaveable { mutableStateOf<ReadingTopic?>(null) }
    val isPremium by PremiumStore.isPremium.collectAsState()

    val tryOpen: (ReadingTopic) -> Unit = { topic -> openTopic = topic }

    // Deep-link: when the caller (e.g. the Home daily-horoscope card) requests a
    // topic, open it once and clear the request so back-navigation returns here.
    LaunchedEffect(initialTopic) {
        if (initialTopic != null) {
            openTopic = initialTopic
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
                    onOpenPremium = onOpenPremium,
                    onAsk = onAsk,
                )
            }
        } else {
            val viewingId = Viewing.personId
            val chart = if (viewingId != null) Viewing.chart else UserProfile.chart
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ReportsHeader()

                if (viewingId != null) {
                    ViewingChip(name = Viewing.name ?: "", onBackToMe = { Viewing.backToMe() })
                }

                if (chart == null) {
                    BirthOnboarding()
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
                preview = ReadingAccess.isPreview(topic, isPremium),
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
    preview: Boolean,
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
            if (preview) {
                PremiumPreviewChip()
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = ReadingText.current().openReading.replace("{title}", topic.title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
