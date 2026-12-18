package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

internal val verificationDeliveryFailure = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

private const val EMAIL_AUTH_TAG = "EmailAuth"

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

fun isValidEmailFormat(raw: String): Boolean = EMAIL_REGEX.matches(raw.trim())

fun signInWithEmailAccount(
    email: String,
    password: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    if (!isValidEmailFormat(cleanEmail)) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (password.isEmpty()) {
        onAuthError("Please enter your password.")
        return
    }
    scope.launch {
        try {
            if (SignInAttempt.submit {
                Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await().user
            }) onAuthSuccess() else onAuthError("You’re still playing as Guest.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(EMAIL_AUTH_TAG, "Email sign-in failed")
            onAuthError(mapEmailAuthError(e, isSignUp = false))
        }
    }
}

fun createAccountWithEmail(
    email: String,
    password: String,
    displayName: String?,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    if (!isValidEmailFormat(cleanEmail)) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (password.length < 6) {
        onAuthError("Password must be at least 6 characters.")
        return
    }
    scope.launch {
        try {
            val cleanName = displayName?.trim()?.take(30).orEmpty()
            if (SignInAttempt.submit {
                val user = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await().user
                if (user != null && Firebase.auth.currentUser?.uid == user.uid) {
                    user.sendEmailVerification().addOnFailureListener {
                        if (Firebase.auth.currentUser?.uid == user.uid) verificationDeliveryFailure.value = user.uid
                        Log.w(EMAIL_AUTH_TAG, "Initial verification email could not be sent.")
                    }
                    if (cleanName.isNotBlank()) {
                        user.updateProfile(userProfileChangeRequest { this.displayName = cleanName })
                            .addOnFailureListener { Log.w(EMAIL_AUTH_TAG, "Profile update failed.") }
                    }
                }
                user
            }) onAuthSuccess() else onAuthError("You’re playing as Guest. Your account may have been created. Try signing in later.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(EMAIL_AUTH_TAG, "Email sign-up failed")
            onAuthError(mapEmailAuthError(e, isSignUp = true))
        }
    }
}

fun sendEmailPasswordReset(
    email: String,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    if (!isValidEmailFormat(cleanEmail)) {
        onError("Enter a valid email address first to reset your password.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            onSuccess("If an account uses this email, check your inbox or spam folder for the reset link.")
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthInvalidUserException) {
            onSuccess("If an account uses this email, check your inbox or spam folder for the reset link.")
        } catch (e: Exception) {
            com.example.Reliability.report(com.example.ReliabilityIssue.PASSWORD_RESET_FAILED)
            Log.w(EMAIL_AUTH_TAG, "Password reset failed")
            onError(mapEmailAuthError(e, isSignUp = false))
        }
    }
}

fun sendEmailVerificationLink(
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("Sign in first to verify your email address.")
        return
    }
    if (user.isEmailVerified) {
        onSuccess("Your email address is already verified.")
        return
    }
    scope.launch {
        try {
            user.sendEmailVerification().await()
            val address = user.email ?: "your email"
            if (Firebase.auth.currentUser?.uid != user.uid) return@launch
            verificationDeliveryFailure.compareAndSet(user.uid, null)
            onSuccess("Verification link sent to $address. Check your inbox or spam folder.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(EMAIL_AUTH_TAG, "Email verification send failed")
            onError(mapEmailAuthError(e, isSignUp = false))
        }
    }
}

fun refreshEmailVerificationStatus(
    scope: CoroutineScope,
    onResult: (Boolean) -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("No signed-in user found.")
        return
    }
    scope.launch {
        try {
            user.reload().await()
            if (Firebase.auth.currentUser?.uid != user.uid) return@launch
            val verified = user.isEmailVerified
            if (verified) user.getIdToken(true).await()
            onResult(verified)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(EMAIL_AUTH_TAG, "Email verification refresh failed")
            onError(mapEmailAuthError(e, isSignUp = false))
        }
    }
}

fun reauthenticateWithEmailPassword(
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    val email = user?.email
    if (user == null || email.isNullOrBlank()) {
        onError("No signed-in email account available to re-verify.")
        return
    }
    if (password.isEmpty()) {
        onError("Enter your password to confirm account deletion.")
        return
    }
    scope.launch {
        try {
            val credential = EmailAuthProvider.getCredential(email, password)
            user.reauthenticate(credential).await()
            user.getIdToken(true).await()
            if (Firebase.auth.currentUser?.uid == user.uid) onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(EMAIL_AUTH_TAG, "Email reauthentication failed")
            onError(mapEmailAuthError(e, isSignUp = false))
        }
    }
}

internal fun mapEmailAuthError(error: Exception, isSignUp: Boolean): String {
    return when (error) {
        is FirebaseAuthWeakPasswordException ->
            "Password is too weak. Use at least 6 characters."
        is FirebaseAuthUserCollisionException ->
            "An account with this email already exists. Try signing in instead."
        is FirebaseAuthInvalidUserException ->
            "Incorrect email or password. Please double-check and try again."
        is FirebaseAuthInvalidCredentialsException -> {
            if (isSignUp) "Please check your email address format and try again."
            else "Incorrect email or password. Please double-check and try again."
        }
        is FirebaseTooManyRequestsException ->
            "Too many attempts right now. Please wait a moment and try again."
        is FirebaseNetworkException ->
            "Network error. Check your internet connection and try again."
        is FirebaseAuthException -> when (error.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email sign-in is temporarily unavailable."
            "ERROR_INVALID_EMAIL" ->
                "Please enter a valid email address."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled."
            else ->
                "We couldn’t complete that request. Please try again."
        }
        else -> "We couldn’t complete that request. Please try again."
    }
}
