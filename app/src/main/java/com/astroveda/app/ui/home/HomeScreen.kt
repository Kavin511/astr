package com.astroveda.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import com.astroveda.app.data.Persona
import com.astroveda.app.data.Personas
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.StreakStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.ui.chat.ChatScreen
import com.astroveda.app.ui.persona.PersonaDetailScreen
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Green "online" indicator — kept as a named constant so availability rows across
// the discovery card and the detail screen share the exact same accent.
private val ONLINE = Color(0xFF2E9E5B)

// Screen-edge gutter. Kept in one place so the header, chip row (via
// contentPadding), and card list share the same visual left/right rail.
private val ScreenGutter = 12.dp

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onOpenWallet: () -> Unit = {},
    onOpenReadings: (ReadingTopic?) -> Unit = {},
) {
    var category by rememberSaveable { mutableStateOf("All") }
    var chatWith by remember { mutableStateOf<Persona?>(null) }
    var detail by remember { mutableStateOf<Persona?>(null) }
    val personas = Personas.filter(category)

    val chatting = chatWith
    if (chatting != null) {
        // Live chat is gated for the free v1 (see Features.CHAT_ENABLED) — it
        // depends on Firebase App Check + billing + a server wallet. Until then,
        // show a "coming soon" screen instead of the billing-backed chat.
        if (com.astroveda.app.data.Features.CHAT_ENABLED) {
            ChatScreen(
                persona = chatting,
                onBack = { chatWith = null },
                onRecharge = onOpenWallet,
                modifier = modifier,
            )
        } else {
            com.astroveda.app.ui.chat.ChatComingSoon(
                persona = chatting,
                onBack = { chatWith = null },
                modifier = modifier,
            )
        }
        return
    }

    val open = detail
    if (open != null) {
        PersonaDetailScreen(
            persona = open,
            onBack = { detail = null },
            onChat = { chatWith = it; detail = null },
            modifier = modifier,
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header — screen title + honest, small subtitle. Padded to the shared
        // gutter so it lines up with the card list below.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenGutter)
                .padding(top = 8.dp, bottom = 16.dp),
        ) {
            Text(
                com.astroveda.app.ui.strings().homeTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                com.astroveda.app.ui.strings().homeSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Category filter — horizontally scrolling, gutter-aware via contentPadding.
        // The `contentPadding` idiom (start/end padding inside the scrolling row)
        // lets the first chip sit flush with the header text while allowing the
        // last chip to scroll fully to the right edge without a jarring cutoff.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = ScreenGutter),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Personas.CATEGORIES.forEach { c ->
                FilterChip(
                    selected = c == category,
                    onClick = { category = c },
                    label = { Text(c, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = ScreenGutter,
                end = ScreenGutter,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "daily_horoscope") {
                val hasChart = UserProfile.chart != null
                DailyHoroscopeCard(
                    hasChart = hasChart,
                    onClick = { onOpenReadings(if (hasChart) ReadingTopic.TODAY else null) },
                )
            }
            items(personas, key = { it.id }) { p ->
                PersonaCard(p, onOpen = { detail = p }, onChat = { chatWith = p })
            }
        }
    }
}

/**
 * The daily-habit hook: a warm, always-present card inviting the user to read
 * today's horoscope. Tapping deep-links into the TODAY reading (or, if no birth
 * chart exists yet, into the readings tab to add birth details). This is the
 * free surface that gives users a reason to open the app every morning.
 */
@Composable
private fun DailyHoroscopeCard(hasChart: Boolean, onClick: () -> Unit) {
    val today = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH))
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.WbSunny,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    com.astroveda.app.ui.strings().todaysHoroscope,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (hasChart) today else com.astroveda.app.ui.strings().addBirthToUnlock,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                // Reading streak — the retention reward. Reads the observable
                // StreakStore so it updates the moment today's reading is opened.
                val streak = StreakStore.current
                if (hasChart && streak > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "🔥 $streak-day streak" + if (streak >= 3) " — keep it going!" else "",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun PersonaCard(p: Persona, onOpen: () -> Unit, onChat: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            // Top row: avatar + name/badge/tagline. Avatar is centered vertically
            // against the two-line name+tagline block for a stable anchor.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(p)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            p.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        p.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Specialty pills — outlined so they read as taxonomy, not as CTAs.
            // Amber is reserved for the primary "Chat" button; specialty pills
            // stay neutral so the eye lands on the CTA, not the metadata.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                p.specialties.forEach { SpecialtyPill(it) }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "Speaks " + p.languages.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            // Footer — availability + price on the left, primary CTA on the
            // right. While chat is off (Features.CHAT_ENABLED = false) the
            // footer collapses to a neutral "Coming soon" line: showing prices
            // for a service that can't be purchased is a Play review risk.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    if (com.astroveda.app.data.Features.CHAT_ENABLED) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(ONLINE),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Available now",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = ONLINE,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "First ${p.freeMinutes} min free · ₹${p.pricePerMin}/min",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            "Coming soon",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = onChat,
                    // 48dp is the Material touch-target minimum. `defaultMinSize`
                    // holds the button's height even if the label collapses.
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(
                        "Chat",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun Avatar(p: Persona) {
    // Slightly larger (56dp) than the previous 52dp — reads as a confident
    // anchor for the two-line name+tagline block without dominating the card.
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color(p.accent)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            p.name.first().toString(),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AiBadge() {
    // Small honey-tinted badge — uses primaryContainer so the "AI" mark reads as
    // brand-adjacent (amber family) without competing with the primary CTA.
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            "AI",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun SpecialtyPill(label: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
