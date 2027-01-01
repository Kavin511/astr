package com.astroveda.app.ui.consent

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.astroveda.app.LegalLinks
import com.astroveda.app.data.ConsentStore
import com.astroveda.app.ui.settings.SettingsText
import com.astroveda.app.ui.strings

/**
 * First-run consent screen shown to the user before the main app is accessible.
 *
 * Responsibilities:
 * - Clearly discloses what data is collected and where it goes (Google Gemini
 *   via Firebase AI Logic).
 * - Clarifies that AstroVeda's "astrologers" are AI companions, not real people.
 * - Provides a reference to the full Privacy Policy.
 * - On affirmative action, calls [ConsentStore.grant] and then [onAgree].
 *
 * The caller is responsible for navigation after [onAgree] returns (e.g. popping
 * this screen off the back stack and showing the main nav graph). No state is
 * held here; everything is delegated to [ConsentStore].
 *
 * @param onAgree Called after [ConsentStore.grant] succeeds. Navigate to the
 *   main app inside this lambda.
 * @param modifier Standard Compose modifier forwarded to the root layout.
 */
@Composable
fun ConsentScreen(
    onAgree: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val t = ConsentText.current()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ── Title ──────────────────────────────────────────────────────────────
            Text(
                text = t.title,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = t.intro,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // ── AI companions disclosure ───────────────────────────────────────────
            DisclosureCard(title = t.howTitle, body = t.howBody)

            // ── Data collected ────────────────────────────────────────────────────
            DisclosureCard(title = t.collectTitle, body = t.collectBody)

            // ── Where data goes ───────────────────────────────────────────────────
            DisclosureCard(title = t.whereTitle, body = t.whereBody)

            // ── Place lookups ─────────────────────────────────────────────────────
            DisclosureCard(title = t.placesTitle, body = t.placesBody)

            // ── Privacy policy link ───────────────────────────────────────────────
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = t.policyNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LegalLinks.PRIVACY_POLICY_URL))
                    context.startActivity(intent)
                },
            ) {
                Text(t.readPolicy)
            }

            Text(
                text = t.turnOffHint.replace(
                    "{path}",
                    "${strings().settings} → ${SettingsText.current().shareUsageTitle}",
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ── Primary action ────────────────────────────────────────────────────
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    ConsentStore.grant()
                    onAgree()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(t.agree)
            }

            Text(
                text = t.ageNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ── Private helpers ────────────────────────────────────────────────────────────

@Composable
private fun DisclosureCard(
    title: String,
    body: String,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ── Preview ────────────────────────────────────────────────────────────────────

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ConsentScreenPreview() {
    // Wrapping in MaterialTheme without MyApplicationTheme import keeps the
    // preview self-contained and avoids a dependency on the theme module.
    MaterialTheme {
        ConsentScreen(onAgree = {})
    }
}
