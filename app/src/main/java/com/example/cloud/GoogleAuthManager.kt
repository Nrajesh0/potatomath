package com.example.cloud

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import androidx.credentials.exceptions.NoCredentialException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow<FirebaseUser?> {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}.combine(SignInAttempt.state) { _, _ -> SignInAttempt.visibleUser(currentUser) }

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google sign-in is unavailable in this version. Try updating Potato Math.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        var stage = "GOOGLE"
        try {
            val activityContext = context as? Activity
            val cred = credentialManager.getCredential(activityContext ?: context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                stage = "TOKEN"
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                stage = "FIREBASE"
                if (SignInAttempt.submit {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user
                }) onAuthSuccess() else onAuthCancelled()
            } else {
                onAuthError("Google couldn’t confirm this account. Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed")
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Keep raw provider messages, identifiers and tokens out of logs and UI.
            val code = (e as? FirebaseAuthException)?.errorCode
                ?.takeIf { it.matches(Regex("ERROR_[A-Z0-9_]{1,64}")) } ?: stage
            Log.w(AUTH_TAG, "Sign-in stopped at $stage ($code)")
            onAuthError(when (e) {
                is FirebaseNetworkException -> "Couldn’t reach the sign-in service. Check your connection and retry."
                is FirebaseTooManyRequestsException -> "Too many sign-in attempts. Wait a while before trying again."
                is NoCredentialException -> "No Google account is available. Check your phone’s Google accounts."
                else -> when (stage) {
                    "GOOGLE" -> "Google couldn’t confirm your account. Check Google Play services and retry."
                    "TOKEN" -> "Couldn’t read the Google sign-in response. Try again."
                    else -> "Google sign-in didn’t finish. Please try again or contact support."
                }
            })
        }
    }
}

fun signOutGoogleAccount(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    // Firebase already persists signed-in sessions. Never prompt for credentials on guest startup.
    Firebase.auth.currentUser?.uid?.let(DeviceSession::forget)
    Firebase.auth.signOut()
    onSignOutComplete()
    scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state")
            }
        }
    }
}

fun reauthenticateWithGoogle(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit = {}
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("No active signed-in Google account found.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google verification is unavailable in this version. Try updating Potato Math.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activityContext = context as? Activity
            val cred = credentialManager.getCredential(activityContext ?: context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
                user.getIdToken(true).await()
                if (Firebase.auth.currentUser?.uid == user.uid) onSuccess()
            } else {
                onError("Google couldn’t verify this account. Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google reauthentication cancelled")
            onCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google reauthentication failed")
            onError("Google re-verification failed. Check your account and try again.")
        }
    }
}
