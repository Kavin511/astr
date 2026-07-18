package com.astroveda.app.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.RechargePacks
import com.astroveda.app.data.StubPaymentProvider
import com.astroveda.app.data.Wallet
import com.astroveda.app.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Wallet screen: shows the user's current balance and a list of recharge packs.
 *
 * Tapping a pack button calls [StubPaymentProvider.purchase] in a coroutine,
 * then credits [Wallet] on success. Loading and error states are handled inline.
 *
 * Navigation: reach this screen from the Profile tab via a "Wallet" row (see
 * integration notes in the companion KDoc / README). Pass [onBack] from your
 * NavController's [popBackStack].
 *
 * IMPORTANT — SECURITY NOTE:
 * In production, wallet credits must be applied server-side after verifying the
 * payment provider's webhook/receipt. This client-side [Wallet.credit] call is a
 * placeholder only. See [Wallet] for the full migration guide.
 */
@Composable
fun WalletScreen(
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Which pack (by index) is currently being purchased; null = idle.
    var loadingPackIndex by remember { mutableStateOf<Int?>(null) }

    val provider = remember { StubPaymentProvider() }

    // The snackbar is shown at the bottom via a scaffold-free approach; we
    // keep the host near the top-level composable so it overlays the content.
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Back navigation — matches SettingsScreen/ProfileScreen convention.
            onBack?.let { TextButton(onClick = it) { Text("← Back") } }

            Text("Wallet", style = MaterialTheme.typography.headlineMedium)

            // --- Balance card ------------------------------------------------
            BalanceCard()

            // --- Recharge packs ----------------------------------------------
            RechargePacksCard(
                loadingPackIndex = loadingPackIndex,
                onPackSelected = { index, packPaise ->
                    if (loadingPackIndex != null) return@RechargePacksCard
                    loadingPackIndex = index
                    scope.launch {
                        val result = provider.purchase(packPaise)
                        result.fold(
                            onSuccess = { creditedPaise ->
                                Wallet.credit(creditedPaise)
                                snackbarHostState.showSnackbar(
                                    "Recharged ₹${creditedPaise / 100} successfully"
                                )
                            },
                            onFailure = { error ->
                                snackbarHostState.showSnackbar(
                                    "Payment failed: ${error.message ?: "Unknown error"}"
                                )
                            },
                        )
                        loadingPackIndex = null
                    }
                },
            )

            // Info note about client-side wallet.
            Text(
                "Balance is maintained locally for now. Server-side balance coming soon.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Snackbar positioned at the bottom of the surface.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SnackbarHost(hostState = snackbarHostState)
        }
    }
}

// --- Balance card ------------------------------------------------------------

@Composable
private fun BalanceCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Available balance", style = MaterialTheme.typography.titleSmall)
            // Wallet.balancePaise is Compose-observable; this Text recomposes
            // automatically when the balance changes after a recharge or debit.
            Text(
                formatRupees(Wallet.balancePaise),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// --- Recharge packs card -----------------------------------------------------

@Composable
private fun RechargePacksCard(
    loadingPackIndex: Int?,
    onPackSelected: (index: Int, packPaise: Int) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Recharge", style = MaterialTheme.typography.titleSmall)
            Text(
                "Select an amount to add to your wallet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            RechargePacks.PACKS.forEachIndexed { index, packPaise ->
                RechargeRow(
                    packPaise = packPaise,
                    isLoading = loadingPackIndex == index,
                    isDisabled = loadingPackIndex != null,
                    onClick = { onPackSelected(index, packPaise) },
                )
            }
        }
    }
}

@Composable
private fun RechargeRow(
    packPaise: Int,
    isLoading: Boolean,
    isDisabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                formatRupees(packPaise),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .height(36.dp)
                    .padding(horizontal = 12.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Button(
                onClick = onClick,
                enabled = !isDisabled,
            ) {
                Text("Add ${formatRupees(packPaise)}")
            }
        }
    }
}

// --- Helpers -----------------------------------------------------------------

/**
 * Format a paise amount as a rupee string, e.g. 25000 → "₹250".
 * Uses whole-rupee display (no decimal) since all packs are whole-rupee amounts.
 */
private fun formatRupees(paise: Int): String {
    val rupees = paise / 100.0
    return if (rupees == rupees.toLong().toDouble()) {
        "₹${rupees.toLong()}"
    } else {
        "₹${String.format(Locale.getDefault(), "%.2f", rupees)}"
    }
}

// --- Preview -----------------------------------------------------------------

@Preview(showBackground = true)
@Composable
private fun WalletScreenPreview() {
    MyApplicationTheme {
        WalletScreen()
    }
}
