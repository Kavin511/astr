package com.astroveda.app.ui.profile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.astroveda.app.LegalLinks
import com.astroveda.app.data.AuthManager
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReauthRequired
import com.astroveda.app.data.Wallet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    onOpenWallet: () -> Unit = {},
    onOpenAuth: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
) {
    // Confirmation dialog and inline success/failure banner state.
    // `deleteMessage` doubles as both the transient status line (green tick or
    // red error) and the source for the auto-dismiss LaunchedEffect below.
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var deleteMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    // Firebase requires a fresh sign-in before deleting an older session; the
    // re-auth OTP dialog opens when deleteAccount returns ReauthRequired.
    var reauthState by remember { mutableStateOf<ReauthDialogState?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Auto-clear success banner after a few seconds so it doesn't linger.
    // Errors persist until the next user action so they can be read fully.
    LaunchedEffect(deleteMessage) {
        val msg = deleteMessage
        if (msg != null && msg.second) {
            delay(4000)
            deleteMessage = null
        }
    }

    // Runs the Firebase delete-account call once, routing a ReauthRequired
    // failure into the OTP dialog. Shared between the initial Delete tap and
    // the "delete again" retry after a successful re-auth so both paths land
    // in the same success banner.
    fun runDelete() {
        deleting = true
        scope.launch {
            val result = AuthManager.deleteAccount()
            deleting = false
            showDeleteDialog = false
            result.fold(
                onSuccess = { deleteMessage = "Account deleted." to true },
                onFailure = { e ->
                    if (e is ReauthRequired) {
                        reauthState = ReauthDialogState(phoneNumber = e.phoneNumber)
                    } else {
                        deleteMessage = (e.message ?: "Failed to delete account.") to false
                    }
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val s = com.astroveda.app.ui.strings()
        Text(s.profileTitle, style = MaterialTheme.typography.headlineMedium)

        // -- Account ------------------------------------------------------
        val signedIn = AuthManager.isSignedIn
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (signedIn) AuthManager.displayName() else "Guest",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (signedIn) "Signed in. You can delete your account any time."
                    else "Optional — sign in with your phone number. You can delete your account any time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (signedIn) {
            OutlinedButton(onClick = { AuthManager.signOut() }, modifier = Modifier.fillMaxWidth()) {
                Text(s.signOut)
            }
        } else {
            Button(onClick = onOpenAuth, modifier = Modifier.fillMaxWidth()) { Text(s.signIn) }
        }

        // -- Pushya Premium ----------------------------------------------
        val isPremium by PremiumStore.isPremium.collectAsState()
        NavRow(
            icon = Icons.Filled.AutoAwesome,
            title = "Pushya Premium",
            trailing = if (isPremium) "Active" else "Upgrade",
            onClick = onOpenPremium,
        )

        // -- Wallet -------------------------------------------------------
        if (com.astroveda.app.data.Features.CHAT_ENABLED) {
            NavRow(
                icon = Icons.Filled.AccountBalanceWallet,
                title = "Wallet",
                trailing = "₹${Wallet.balanceRupees().toLong()}",
                onClick = onOpenWallet,
            )
        }

        // -- Settings -----------------------------------------------------
        NavRow(
            icon = Icons.Filled.Settings,
            title = "Settings",
            trailing = "Ayanamsa · chart style",
            onClick = onOpenSettings,
        )

        // -- Delete account (only for signed-in users) --------------------
        // Google Play policy: apps with sign-in MUST offer in-app deletion of
        // the account AND associated data. See [AuthManager.deleteAccount].
        if (signedIn) {
            NavRow(
                icon = Icons.Filled.DeleteForever,
                title = "Delete account",
                trailing = "Permanent",
                onClick = { if (!deleting) showDeleteDialog = true },
            )
        }

        // Transient status banner for the delete flow (success or error).
        deleteMessage?.let { (message, isSuccess) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = if (isSuccess) {
                    androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                } else {
                    androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
            ) {
                Text(
                    text = message,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // -- Legal --------------------------------------------------------
        NavRow(
            icon = Icons.Filled.Policy,
            title = "Privacy Policy",
            trailing = "",
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LegalLinks.PRIVACY_POLICY_URL))
                context.startActivity(intent)
            },
        )

        // -- About --------------------------------------------------------
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("About", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Pushya's astrologers are AI companions, not real people. Kundli and " +
                        "matchmaking use the Lahiri (Vedic) system, computed on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Place data © GeoNames, licensed under CC BY 4.0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Open source — AGPL-3.0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // Confirmation dialog — kept outside the scrollable Column so the scrim
    // covers the entire screen.
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleting) showDeleteDialog = false },
            title = { Text("Delete account?") },
            text = {
                Text(
                    "This permanently deletes your account and data. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = { runDelete() },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(if (deleting) "Deleting…" else "Delete")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = { showDeleteDialog = false },
                ) { Text("Cancel") }
            },
        )
    }

    // Re-auth OTP dialog — opens when Firebase reports the signed-in session is
    // too old to delete. On a successful OTP verify we immediately retry the
    // delete; cancel leaves the user signed in with a clear message.
    reauthState?.let { state ->
        ReauthOtpDialog(
            state = state,
            onDismiss = {
                reauthState = null
                deleteMessage = "Account not deleted. Try again when you're ready." to false
            },
            onUpdate = { reauthState = it },
            onVerified = {
                reauthState = null
                runDelete()
            },
        )
    }
}

/** State for the re-auth OTP dialog — all transient; nothing is persisted. */
private data class ReauthDialogState(
    val phoneNumber: String?,
    val verificationId: String? = null,
    val otpCode: String = "",
    val sending: Boolean = false,
    val verifying: Boolean = false,
    val error: String? = null,
)

@Composable
private fun ReauthOtpDialog(
    state: ReauthDialogState,
    onDismiss: () -> Unit,
    onUpdate: (ReauthDialogState) -> Unit,
    onVerified: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val phone = state.phoneNumber
    val busy = state.sending || state.verifying
    val inOtpStep = state.verificationId != null

    fun sendCode() {
        if (phone.isNullOrBlank()) {
            onUpdate(state.copy(error = "No phone number on file. Please sign out and sign in again."))
            return
        }
        if (activity == null) {
            onUpdate(state.copy(error = "Unable to start verification — please reopen the app."))
            return
        }
        onUpdate(state.copy(sending = true, error = null))
        AuthManager.startPhoneVerification(
            activity = activity,
            e164Phone = phone,
            onCodeSent = { vid -> onUpdate(state.copy(sending = false, verificationId = vid)) },
            onError = { msg -> onUpdate(state.copy(sending = false, error = msg)) },
            onAutoVerified = { onVerified() },
        )
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Confirm it's you") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (phone.isNullOrBlank())
                        "Your session is older than a few minutes. Deleting an account needs a fresh sign-in."
                    else
                        "Your session is older than a few minutes. We'll send a 6-digit code to $phone to confirm it's you, then delete your account.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (inOtpStep) {
                    OutlinedTextField(
                        value = state.otpCode,
                        onValueChange = { digits ->
                            if (digits.all { it.isDigit() } && digits.length <= 6) {
                                onUpdate(state.copy(otpCode = digits, error = null))
                            }
                        },
                        placeholder = { Text("6-digit code") },
                        singleLine = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                state.error?.let { msg ->
                    Text(
                        msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            if (inOtpStep) {
                TextButton(
                    enabled = !busy && state.otpCode.length == 6,
                    onClick = {
                        val vid = state.verificationId ?: return@TextButton
                        onUpdate(state.copy(verifying = true, error = null))
                        AuthManager.reauthenticateWithOtp(
                            verificationId = vid,
                            code = state.otpCode,
                            onSuccess = { onVerified() },
                            onError = { msg -> onUpdate(state.copy(verifying = false, error = msg)) },
                        )
                    },
                ) { Text(if (state.verifying) "Verifying…" else "Verify & delete") }
            } else {
                TextButton(
                    enabled = !busy,
                    onClick = { sendCode() },
                ) { Text(if (state.sending) "Sending…" else "Send code") }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun NavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    trailing: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null)
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                trailing,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
