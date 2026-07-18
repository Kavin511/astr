package com.astroveda.app.ui.auth

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.AuthManager

/**
 * Two-step phone-OTP sign-in screen for AstroVeda.
 *
 * Step 1 — Phone entry: user types their 10-digit Indian mobile number;
 *           we prepend "+91" to build E.164 and call [AuthManager.startPhoneVerification].
 * Step 2 — OTP entry: user types the 6-digit SMS code and taps "Verify".
 *
 * Either step can be bypassed with "Continue as guest", which calls [onSignedIn]
 * immediately without an account — the rest of the app already supports guest mode.
 *
 * @param onSignedIn  Called after successful sign-in OR after the user chooses guest mode.
 * @param onBack      Optional back handler (e.g., if reached via Navigation from Profile).
 * @param modifier    Passed to the root [Column].
 */
@Composable
fun AuthScreen(
    onSignedIn: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // Obtain the hosting Activity — required by FirebaseAuth's phone verification
    // to show the reCAPTCHA/Play Integrity bottom sheet.
    val context = LocalContext.current
    val activity = context as? Activity

    // ── UI state ──────────────────────────────────────────────────────────────
    var phoneDigits by remember { mutableStateOf("") }       // 10 raw digits
    var otpCode by remember { mutableStateOf("") }           // 6-digit code
    var verificationId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val inOtpStep = verificationId != null

    // ── Helpers ───────────────────────────────────────────────────────────────

    fun clearError() { error = null }

    fun e164(): String = "+91${phoneDigits.trim()}"

    fun sendCode() {
        val digits = phoneDigits.trim()
        if (digits.length != 10) {
            error = "Enter a 10-digit Indian mobile number."
            return
        }
        if (activity == null) {
            error = "Unable to start verification — please restart the app."
            return
        }
        clearError()
        loading = true
        AuthManager.startPhoneVerification(
            activity = activity,
            e164Phone = e164(),
            onCodeSent = { vid ->
                verificationId = vid
                loading = false
            },
            onError = { msg ->
                error = msg
                loading = false
            },
            onAutoVerified = {
                loading = false
                onSignedIn()
            },
        )
    }

    fun verifyOtp() {
        val vid = verificationId ?: return
        if (otpCode.trim().length != 6) {
            error = "Enter the 6-digit code we sent you."
            return
        }
        clearError()
        loading = true
        AuthManager.confirmOtp(
            verificationId = vid,
            code = otpCode.trim(),
            onSuccess = {
                loading = false
                onSignedIn()
            },
            onError = { msg ->
                error = msg
                loading = false
            },
        )
    }

    // ── Layout ────────────────────────────────────────────────────────────────

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        onBack?.let {
            TextButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("← Back")
            }
        }

        Text(
            text = "Sign in",
            style = MaterialTheme.typography.headlineMedium,
        )

        Text(
            text = if (inOtpStep)
                "Enter the 6-digit code sent to ${e164()}."
            else
                "We'll text you a 6-digit code to verify your number.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // ── Input card ────────────────────────────────────────────────────────
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!inOtpStep) {
                    PhoneEntrySection(
                        phoneDigits = phoneDigits,
                        onPhoneChange = { digits ->
                            // Accept only numeric input, max 10 digits.
                            if (digits.all { it.isDigit() } && digits.length <= 10) {
                                phoneDigits = digits
                                clearError()
                            }
                        },
                        enabled = !loading,
                        onDone = { sendCode() },
                    )
                } else {
                    OtpEntrySection(
                        otpCode = otpCode,
                        onOtpChange = { code ->
                            if (code.all { it.isDigit() } && code.length <= 6) {
                                otpCode = code
                                clearError()
                            }
                        },
                        enabled = !loading,
                        onDone = { verifyOtp() },
                    )
                }
            }
        }

        // ── Error banner ──────────────────────────────────────────────────────
        error?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Error: $msg" },
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }

        // ── Primary action ────────────────────────────────────────────────────
        if (loading) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = "Verifying, please wait" },
                )
            }
        } else {
            Button(
                onClick = { if (inOtpStep) verifyOtp() else sendCode() },
                enabled = if (inOtpStep) otpCode.trim().length == 6 else phoneDigits.trim().length == 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = if (inOtpStep) "Verify" else "Send code",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        // ── Secondary actions ─────────────────────────────────────────────────
        if (inOtpStep && !loading) {
            TextButton(
                onClick = {
                    // Return to phone entry to resend or correct the number.
                    verificationId = null
                    otpCode = ""
                    clearError()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("← Change number / Resend")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        GuestSection(onSignedIn = onSignedIn)
    }
}

// ── Phone entry section ───────────────────────────────────────────────────────

@Composable
private fun PhoneEntrySection(
    phoneDigits: String,
    onPhoneChange: (String) -> Unit,
    enabled: Boolean,
    onDone: () -> Unit,
) {
    Text("Mobile number", style = MaterialTheme.typography.titleSmall)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Country code badge — non-editable, makes the +91 prefix visible.
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
        ) {
            Text(
                text = "+91",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            )
        }

        OutlinedTextField(
            value = phoneDigits,
            onValueChange = onPhoneChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(
                    "10-digit number",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
    }

    Text(
        text = "Standard SMS rates may apply.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// ── OTP entry section ─────────────────────────────────────────────────────────

@Composable
private fun OtpEntrySection(
    otpCode: String,
    onOtpChange: (String) -> Unit,
    enabled: Boolean,
    onDone: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    Text("Verification code", style = MaterialTheme.typography.titleSmall)

    OutlinedTextField(
        value = otpCode,
        onValueChange = onOtpChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        placeholder = {
            Text(
                "6-digit code",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )

    Text(
        text = "Check your SMS inbox. The code is valid for 60 seconds.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// ── Guest section ─────────────────────────────────────────────────────────────

@Composable
private fun GuestSection(onSignedIn: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "Not ready to sign in?",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = onSignedIn,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                "Continue as guest",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Your kundli and chat history are stored only on this device in guest mode.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

// ── Preview ───────────────────────────────────────────────────────────────────

@Preview(showBackground = true)
@Composable
private fun AuthScreenPreview() {
    // Simulate the phone-entry step with a partial number entered.
    com.astroveda.app.theme.MyApplicationTheme {
        // Preview only renders the composable structure; Firebase calls are
        // never reached because buttons are not clicked in preview mode.
        AuthScreen(onSignedIn = {})
    }
}
