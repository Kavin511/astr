package com.astroveda.app.ui.persona

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Persona
import com.astroveda.app.data.Personas

private val ONLINE = Color(0xFF2E9E5B)

/**
 * Detail screen for an AI astrology companion.
 *
 * Deliberately honest metadata only — no fabricated reviews, order counts, star
 * ratings, or years-of-experience (see SCOPE.md / [Persona] doc). Reuses the
 * same visual language as [com.astroveda.app.ui.home.HomeScreen]: colored
 * initial avatar, "AI" badge, green "Available now" dot, and the
 * "First N min free · ₹X/min" pricing line.
 */
@Composable
fun PersonaDetailScreen(
    persona: Persona,
    onBack: () -> Unit,
    onChat: (Persona) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Back affordance — plain TextButton to avoid experimental TopAppBar opt-in.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            com.astroveda.app.ui.BackButton(onBack = onBack)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(persona)
            if (com.astroveda.app.data.Features.CHAT_ENABLED) {
                AvailabilityRow()
            } else {
                ComingSoonRow()
            }
            SectionCard(title = "Specialties") {
                SpecialtyChips(persona.specialties)
            }
            SectionCard(title = "Languages") {
                Text(
                    persona.languages.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            SectionCard(title = "How I can help") {
                Text(
                    helpBlurb(persona),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    "${persona.name} is an AI astrology companion.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (com.astroveda.app.data.Features.CHAT_ENABLED) {
                SectionCard(title = "Pricing") {
                    Text(
                        "First ${persona.freeMinutes} minutes free, then ₹${persona.pricePerMin}/min.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "You're only charged after the free window.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.size(4.dp))
        }

        // Prominent bottom CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            Button(
                onClick = { onChat(persona) },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 14.dp),
            ) {
                Text(
                    "Chat with ${persona.name}",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun Header(p: Persona) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LargeAvatar(p)
        Text(p.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            p.tagline,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LargeAvatar(p: Persona) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(Color(p.accent)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            p.name.first().toString(),
            color = Color.White,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AiBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            "AI",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun AvailabilityRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(ONLINE))
        Spacer(Modifier.width(6.dp))
        Text(
            "Available now",
            style = MaterialTheme.typography.labelMedium,
            color = ONLINE,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ComingSoonRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Coming soon",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun SpecialtyChips(specialties: List<String>) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        specialties.forEach { s -> SpecialtyChip(s) }
    }
}

@Composable
private fun SpecialtyChip(label: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * An honest, deterministic blurb built from the persona's own specialties.
 * We do NOT invent credentials or experience — we just describe the ground
 * the AI can discuss (which mirrors what a real Vedic reading covers).
 */
private fun helpBlurb(p: Persona): String {
    val name = p.name
    val topics = p.specialties.mapNotNull { specialtyDescription(it) }
    val topicSentence = when (topics.size) {
        0 -> "general guidance grounded in your Vedic chart"
        1 -> topics[0]
        2 -> "${topics[0]} and ${topics[1]}"
        else -> topics.dropLast(1).joinToString(", ") + ", and " + topics.last()
    }
    return "$name can talk through $topicSentence, grounded in your Vedic chart. " +
        "Share your birth details in chat and ask anything — you'll get direct, " +
        "plain-language answers, not vague predictions."
}

private fun specialtyDescription(specialty: String): String? = when (specialty) {
    "Vedic" -> "your Vedic chart, planetary placements, and dashas"
    "Career" -> "career direction, timing of changes, and work decisions"
    "Love" -> "relationship patterns and compatibility"
    "Marriage" -> "marriage timing and partner compatibility"
    "Numerology" -> "numerology, name and date patterns"
    "Tarot" -> "tarot pulls for specific questions and choices"
    "Health" -> "wellbeing themes and remedial practices"
    else -> null
}

@Preview(showBackground = true)
@Composable
private fun PersonaDetailScreenPreview() {
    PersonaDetailScreen(
        persona = Personas.ALL.first(),
        onBack = {},
        onChat = {},
    )
}
