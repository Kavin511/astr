package com.astroveda.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroveda.app.data.AstroSettings

/**
 * First-run language selection screen shown before the user has made any
 * configuration choices.
 *
 * Design intent:
 * - A low-literacy user should be able to recognise their language by its
 *   native script alone — tiles are large, the native label is prominent, and
 *   the English name is secondary.
 * - The bilingual welcome headline ("Welcome to Pushya" / "अपनी भाषा चुनें")
 *   anchors the screen for both English-primary and Hindi-primary users, the two
 *   most common first impressions in the India market.
 * - Tap targets meet the 48dp minimum required by Material accessibility guidelines.
 *
 * Behaviour:
 * - Tapping a tile sets [AstroSettings.language] and immediately calls [onDone].
 *   The language selection is persisted by [AstroSettings] (SharedPreferences).
 *   The caller is responsible for recording that onboarding is complete so this
 *   screen is not shown again.
 *
 * Integration sequence:
 * 1. Show [OnboardingLanguageScreen] as the very first destination.
 * 2. In [onDone], mark onboarding complete (e.g. write a flag to SharedPreferences
 *    or [ConsentStore]) and navigate to [ConsentScreen].
 * 3. After consent, navigate to the main nav graph.
 *
 * @param onDone Called immediately after the user selects a language. Navigate
 *   to the next onboarding step (typically [ConsentScreen]) inside this lambda.
 * @param modifier Standard Compose modifier forwarded to the root [Surface].
 */
@Composable
fun OnboardingLanguageScreen(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deviceCode = LocalConfiguration.current.locales[0].language
    val text = OnboardingLanguageText.forLanguage(pickerLanguage(AstroSettings.language, deviceCode))

    // Surface applies the window background colour and lets inner composables
    // inherit the correct content colour automatically.
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))

            // Brand wordmark — plain text keeps the implementation self-contained
            // (no SVG/vector dependency) while still carrying the brand identity.
            Text(
                text = "✦ JeeveAstro",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(20.dp))

            // Primary welcome line — English first so any user landing here
            // without reading the native labels sees a recognisable anchor.
            Text(
                text = text.welcome,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(Modifier.height(6.dp))

            // Secondary bilingual cue — Devanagari + English prompt. Rendered in
            // FontFamily.Default so the Hindi text displays without box glyphs.
            Text(
                text = text.choosePrompt,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(32.dp))

            // Language grid — 2 columns fills the screen width comfortably on
            // both phone and small-tablet form factors and keeps tiles large enough
            // to be tapped by a single finger on a crowded bus.
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = AstroSettings.Language.entries,
                    key = { it.name },
                ) { lang ->
                    LanguageTile(
                        language = lang,
                        onSelect = {
                            AstroSettings.language = lang
                            onDone()
                        },
                    )
                }
            }
        }
    }
}

/**
 * A single tappable language tile in the onboarding grid.
 *
 * The native label is displayed at a larger size so a user who cannot read
 * Latin script can still identify their language. The English name sits below
 * in a smaller, muted style as a secondary confirmation.
 *
 * Touch target: the tile is constrained to a minimum height of 80dp which, at
 * normal density, safely exceeds the 48dp WCAG minimum.
 */
@Composable
private fun LanguageTile(
    language: AstroSettings.Language,
    onSelect: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onSelect)
            // Semantics: announce native + English name so TalkBack users whose
            // TTS engine may not support a script still hear a useful label.
            .semantics {
                role = Role.Button
                contentDescription = "${language.nativeLabel}, ${language.label}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            // Native script — the dominant visual element; FontFamily.Default
            // ensures correct glyph rendering for all 11 supported scripts.
            Text(
                text = language.nativeLabel,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // English label as confirmation for bilingual users.
            if (language.nativeLabel != language.label) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = language.label,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// -- Preview -------------------------------------------------------------------

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun OnboardingLanguageScreenPreview() {
    MaterialTheme {
        OnboardingLanguageScreen(onDone = {})
    }
}
