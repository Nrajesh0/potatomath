package com.example.cloud

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// A single subscription checks ownership on startup and watches subsequent transfers.
// A cached document, timeout or service denial is never evidence of a transfer.
private fun markers(databaseId: String, uid: String, expected: String) = callbackFlow<MarkerDecision> {
    val marker = FirebaseFirestore.getInstance(databaseId).collection("device_sessions").document(uid)
    val listener = marker.addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
        if (error != null) close(error)
        else if (doc != null) {
            val decision = markerDecision(expected, doc.get("generation") as? String,
                doc.metadata.isFromCache, doc.metadata.hasPendingWrites())
            trySend(decision)
        }
    }
    awaitClose { listener.remove() }
}

internal suspend fun monitorDevice(
    databaseId: String,
    uid: String,
    initialGeneration: String?,
    retries: DeviceRetryWindow,
    onStatus: (CloudAccess) -> Unit,
    onTerminal: (DeviceAccess) -> Unit
) {
    var generation = initialGeneration
    fun now() = android.os.SystemClock.elapsedRealtime()
    while (Firebase.auth.currentUser?.uid == uid) {
        val wait = retries.waitMillis(now())
        if (wait > 0) {
            onStatus(CloudAccess.Paused)
            delay(wait)
        }
        var limited = false
        try {
            if (generation == null) {
                // No usable login cache. Never submit transfer consent on an automatic retry.
                val result = withTimeoutOrNull(20_000L) { DeviceSession.claim(uid) }
                if (Firebase.auth.currentUser?.uid != uid) return
                when (result) {
                    is DeviceAccess.Active -> generation = result.generation
                    is DeviceAccess.Confirm -> {
                        onStatus(CloudAccess.SwitchRequired)
                        return
                    }
                    DeviceAccess.Reauthenticate -> {
                        onStatus(CloudAccess.Reauthenticate)
                        return
                    }
                    DeviceAccess.Moved, DeviceAccess.Deleting -> {
                        onTerminal(result)
                        return
                    }
                    else -> error("Device verification unavailable")
                }
            }
            val decision = markers(databaseId, uid, generation).first { event ->
                when (event) {
                    MarkerDecision.Wait -> {
                        onStatus(CloudAccess.Checking)
                        false
                    }
                    MarkerDecision.Verified -> {
                        retries.verified()
                        onStatus(CloudAccess.Ready)
                        false
                    }
                    else -> true
                }
            }
            if (Firebase.auth.currentUser?.uid != uid) return
            if (decision == MarkerDecision.Moved) {
                onTerminal(DeviceAccess.Moved)
                return
            }
            // Missing or malformed markers require the Worker to establish ownership.
            generation = null
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            limited = (error is WorkerApiException && error.code == "resource-exhausted") ||
                (error is FirebaseFirestoreException && error.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)
            if (error is FirebaseAuthInvalidUserException ||
                (error is WorkerApiException && error.code == "unauthenticated") ||
                (error is FirebaseFirestoreException && error.code == FirebaseFirestoreException.Code.UNAUTHENTICATED)) {
                onStatus(CloudAccess.Reauthenticate)
                return
            }
        }
        retries.failed(now(), limited)
    }
}
