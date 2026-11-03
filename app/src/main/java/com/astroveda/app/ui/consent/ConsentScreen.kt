package com.astroveda.app.ui.consent

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.astroveda.app.LegalLinks
import com.astroveda.app.data.ConsentStore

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ── Title ──────────────────────────────────────────────────────────────
        Text(
            text = "Before we begin",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = "A few things you should know about how Pushya works and how we handle your data.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // ── AI companions disclosure ───────────────────────────────────────────
        DisclosureCard(
            title = "Pushya's astrologers are AI",
            body = "Your kundli, readings and predictions are calculated on this device from " +
                "classical Vedic astrology rules. The astrologer chat (coming soon) uses AI " +
                "companions powered by Google's Gemini model — not licensed human astrologers, " +
                "therapists, or counsellors. Everything is offered as reflective guidance, not " +
                "certainty, and is not a substitute for professional advice.",
        )

        // ── Data collected ────────────────────────────────────────────────────
        DisclosureCard(
            title = "What we collect",
            body = buildAnnotatedString {
                append("To compute your Kundli and generate personalised readings, we ask for your ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append("birth date, birth time, and place of birth.")
                }
                append(
                    " If you sign in, we use your phone number to verify your account.",
                )
            }.toString(),
        )

        // ── Where data goes ───────────────────────────────────────────────────
        DisclosureCard(
            title = "Where your data goes",
            body = "Your birth details and readings stay on this device. With your consent we " +
                "use Google Firebase Analytics and Crashlytics to understand app usage and fix " +
                "crashes — these never include your birth details. Sign-in uses Firebase " +
                "Authentication, and purchases are handled by Google Play. We do not sell your " +
                "data or share it with advertising networks.",
        )

        // ── Place lookups ─────────────────────────────────────────────────────
        DisclosureCard(
            title = "City searches stay on-device",
            body = "Place name and city lookups use an offline database bundled with the app. " +
                "No location queries are sent to external servers.",
        )

        // ── Privacy policy link ───────────────────────────────────────────────
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "See our Privacy Policy for full details, your rights under India's DPDP Act, " +
                "and how to request deletion of your data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LegalLinks.PRIVACY_POLICY_URL))
                context.startActivity(intent)
            },
        ) {
            Text("Read Privacy Policy")
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Primary action ────────────────────────────────────────────────────
        Button(
            onClick = {
                ConsentStore.grant()
                onAgree()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Agree & continue")
        }

        Text(
            text = "By continuing you confirm you are 18 years of age or older and agree " +
                "to the processing of your data as described above.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = "You can turn off usage & crash reports any time from Settings → Share usage & crash reports.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
