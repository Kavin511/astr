package com.astroveda.app.data

import android.app.Activity
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

/**
 * App-wide, Compose-observable authentication state backed by Firebase Auth.
 *
 * Primary sign-in method: phone OTP (India-first, +91 prefix). Guest mode is
 * supported by simply not signing in — [isSignedIn] returns false and the app
 * degrades gracefully everywhere it checks.
 *
 * Call [init] once at app startup (AstrApp.onCreate). The integrator adds:
 *
 *     AuthManager.init()
 *
 * All Firebase access is wrapped in [runCatching] so the object is inert if
 * FirebaseApp was never initialized (e.g., missing google-services.json).
 */
object AuthManager {

    private const val TAG = "AuthManager"

    // -------------------------------------------------------------------------
    // Observable state
    // -------------------------------------------------------------------------

    /**
     * The currently signed-in Firebase user, or null for guest/anonymous.
     * Backed by [mutableStateOf] so any Composable that reads it recomposes
     * automatically when sign-in state changes.
     */
    var user: FirebaseUser? by mutableStateOf(null)
        private set

    /** True when a real (non-anonymous) user is signed in. */
    val isSignedIn: Boolean get() = user != null

    /**
     * Human-readable identifier for the current session.
     * Returns the phone number if available, then email, then "Guest".
     */
    fun displayName(): String =
        user?.phoneNumber?.takeIf { it.isNotBlank() }
            ?: user?.email?.takeIf { it.isNotBlank() }
            ?: "Guest"

    // -------------------------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------------------------

    /**
     * Attach a [FirebaseAuth.AuthStateListener] that keeps [user] in sync.
     * Safe to call even when Firebase is not configured — the [runCatching]
     * swallows any [IllegalStateException] from [FirebaseApp.getInstance].
     *
     * The listener is never explicitly removed because [AuthManager] is a
     * singleton that lives for the entire process lifetime.
     */
    fun init() {
        // FirebaseAuth.getInstance() throws IllegalStateException when FirebaseApp
        // isn't initialized. runCatching converts that into a log line so the app
        // starts fine even before Firebase is configured.
        runCatching {
            val auth = FirebaseAuth.getInstance()
            // Immediately sync current user in case the app was relaunched while
            // already signed in (Firebase persists auth tokens to disk).
            user = auth.currentUser
            auth.addAuthStateListener { firebaseAuth ->
                user = firebaseAuth.currentUser
                Log.d(TAG, "auth state -> ${user?.uid ?: "signed out"}")
            }
        }.onFailure { t ->
            Log.w(TAG, "init failed — running in guest-only mode: ${t.message}")
        }
    }

    // -------------------------------------------------------------------------
    // Phone OTP flow
    // -------------------------------------------------------------------------

    /**
     * Begin the phone-number verification flow.
     *
     * @param activity          The foreground [Activity]; required by [PhoneAuthProvider]
     *                          for reCAPTCHA and Play Integrity verification.
     * @param e164Phone         Phone number in E.164 format, e.g. "+919876543210".
     * @param onCodeSent        Called with the verificationId when Firebase dispatches
     *                          the SMS. Store this id and pass it to [confirmOtp].
     * @param onError           Called with a user-facing message on any failure
     *                          (provider not enabled, quota exceeded, network error, etc.).
     * @param onAutoVerified    Called when Firebase auto-verifies the number without
     *                          manual OTP entry (instant-verify / Play Integrity path).
     *                          The user is already signed in when this fires.
     */
    fun startPhoneVerification(
        activity: Activity,
        e164Phone: String,
        onCodeSent: (verificationId: String) -> Unit,
        onError: (String) -> Unit,
        onAutoVerified: () -> Unit,
    ) {
        runCatching {
            val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    // Auto-verified (Pixel / Play Integrity). Sign in immediately.
                    Log.i(TAG, "auto-verification completed")
                    signInWithPhoneCredential(credential, onSuccess = onAutoVerified, onError = onError)
                }

                override fun onVerificationFailed(e: com.google.firebase.FirebaseException) {
                    Log.e(TAG, "phone verification failed", e)
                    onError(friendlyPhoneError(e))
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken,
                ) {
                    Log.i(TAG, "OTP code sent")
                    onCodeSent(verificationId)
                }
            }

            val options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                .setPhoneNumber(e164Phone)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
                .build()

            PhoneAuthProvider.verifyPhoneNumber(options)
        }.onFailure { t ->
            Log.e(TAG, "startPhoneVerification failed", t)
            onError(friendlyGenericError(t))
        }
    }

    /**
     * Complete the OTP flow by verifying the 6-digit [code] against the
     * [verificationId] returned by [startPhoneVerification]'s onCodeSent callback.
     */
    fun confirmOtp(
        verificationId: String,
        code: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        runCatching {
            val credential = PhoneAuthProvider.getCredential(verificationId, code)
            signInWithPhoneCredential(credential, onSuccess = onSuccess, onError = onError)
        }.onFailure { t ->
            Log.e(TAG, "confirmOtp failed", t)
            onError(friendlyGenericError(t))
        }
    }

    // -------------------------------------------------------------------------
    // Sign-out
    // -------------------------------------------------------------------------

    fun signOut() {
        runCatching { FirebaseAuth.getInstance().signOut() }
            .onFailure { Log.w(TAG, "signOut failed (Firebase not configured?)", it) }
        // AuthStateListener will set user = null; set it eagerly too so the UI
        // responds even if the listener fires with a slight delay.
        user = null
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private fun signInWithPhoneCredential(
        credential: PhoneAuthCredential,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        runCatching {
            FirebaseAuth.getInstance()
                .signInWithCredential(credential)
                .addOnSuccessListener {
                    Log.i(TAG, "signInWithCredential success — uid=${it.user?.uid}")
                    // user is updated by the AuthStateListener; calling onSuccess
                    // here gives the UI an immediate signal.
                    onSuccess()
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "signInWithCredential failed", e)
                    onError(friendlyGenericError(e))
                }
        }.onFailure { t ->
            Log.e(TAG, "signInWithCredential setup failed", t)
            onError(friendlyGenericError(t))
        }
    }

    private fun friendlyPhoneError(e: com.google.firebase.FirebaseException): String =
        when {
            e.message?.contains("TOO_SHORT", ignoreCase = true) == true ->
                "Phone number is too short. Include the full 10-digit number."
            e.message?.contains("TOO_LONG", ignoreCase = true) == true ->
                "Phone number is too long. Use your 10-digit mobile number."
            e.message?.contains("INVALID_PHONE_NUMBER", ignoreCase = true) == true ->
                "Invalid phone number. Please check and try again."
            e.message?.contains("QUOTA_EXCEEDED", ignoreCase = true) == true ->
                "SMS quota exceeded. Please try again later."
            e.message?.contains("not enabled", ignoreCase = true) == true ||
                e.message?.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) == true ->
                "Phone sign-in isn't enabled yet. Use 'Continue as guest' for now."
            else -> e.message ?: "Verification failed. Please try again."
        }

    private fun friendlyGenericError(t: Throwable): String =
        when {
            t.message?.contains("not initialized", ignoreCase = true) == true ->
                "Firebase isn't configured yet. Use 'Continue as guest' for now."
            t.message?.contains("network", ignoreCase = true) == true ->
                "Network error. Check your connection and try again."
            else -> t.message ?: "Something went wrong. Please try again."
        }
}
