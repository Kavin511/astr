package com.astroveda.app.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Persona
import com.astroveda.app.theme.MyApplicationTheme

/**
 * Paywall banner/card displayed in [com.astroveda.app.ui.chat.ChatScreen] when
 * the user's free minutes with [persona] are exhausted and the wallet balance is
 * insufficient to cover the next paid minute.
 *
 * When [isPaywalled] is true in [com.astroveda.app.billing.ChatBillingController],
 * insert this composable above (or in place of) the chat input bar. Connect
 * [onRecharge] to your NavController's navigate call for the Wallet route so the
 * user can top up and return to the chat.
 *
 * Example placement in ChatScreen (do NOT edit ChatScreen.kt — this note is for
 * the integrating developer):
 * ```kotlin
 * if (billingController.isPaywalled) {
 *     Paywall(
 *         persona = persona,
 *         onRecharge = { navController.navigate("wallet") },
 *     )
 * } else {
 *     InputBar(...)
 * }
 * ```
 *
 * @param persona The persona whose session triggered the paywall. Used to render
 *   the persona's name and per-minute rate in the explanation copy.
 * @param onRecharge Called when the user taps "Recharge". Navigate to
 *   [WalletScreen] from here.
 */
@Composable
fun Paywall(
    persona: Persona,
    onRecharge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Headline
            Text(
                "Free minutes used up",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            // Explanation copy — personalized to the astrologer.
            Text(
                "Your free minutes with ${persona.name} are over. " +
                    "Recharge your wallet to continue at ₹${persona.pricePerMin}/min.",
                style = MaterialTheme.typography.bodySmall,
            )

            Spacer(Modifier.height(2.dp))

            // Current balance hint — helps the user know how much to top up.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        "Current balance",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                    )
                    // Wallet.balancePaise is Compose-observable; auto-recomposes
                    // if the user recharges from another entry point and returns.
                    Text(
                        formatRupeesPaywall(com.astroveda.app.data.Wallet.balancePaise),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(Modifier.width(12.dp))

                Button(
                    onClick = onRecharge,
                    // Minimum 48dp touch target (accessibility).
                ) {
                    Text(
                        "Recharge",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Format paise as a short rupee string for the paywall balance hint. */
private fun formatRupeesPaywall(paise: Int): String {
    val rupees = paise / 100.0
    return if (rupees == rupees.toLong().toDouble()) {
        "₹${rupees.toLong()}"
    } else {
        "₹${String.format(java.util.Locale.getDefault(), "%.2f", rupees)}"
    }
}

// --- Preview -----------------------------------------------------------------

@Preview(showBackground = true)
@Composable
private fun PaywallPreview() {
    MyApplicationTheme {
        Paywall(
            persona = com.astroveda.app.data.Personas.ALL.first(),
            onRecharge = {},
        )
    }
}
