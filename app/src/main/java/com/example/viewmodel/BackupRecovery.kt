package com.example.viewmodel

import com.example.cloud.WorkerApiException
import com.google.firebase.firestore.FirebaseFirestoreException

// A denial from Firestore can mean a service restriction or a rejected write.
// Only the active-session marker can establish that another device took over.
internal fun backupError(error: Throwable?): String {
    val codes = generateSequence(error) { it.cause }.mapNotNull {
        when (it) {
            is FirebaseFirestoreException -> it.code.name.lowercase().replace('_', '-')
            is WorkerApiException -> it.code
            else -> null
        }
    }.toSet()
    return when {
        "resource-exhausted" in codes -> "Cloud sync is busy. Your progress stays on this device. Try again later."
        "permission-denied" in codes || "unauthenticated" in codes ->
            "We couldn’t verify cloud access. Keep your save on this device and try syncing again later."
        else -> "Cloud sync didn’t finish. Your progress stays on this device. Try again later."
    }
}

// Owned by one account view model. Use monotonic time so changing the clock
// cannot cause a burst of requests. Manual sync never waits on this schedule.
internal class BackupRecovery {
    private var failures = 0
    private var retryAt = 0L
    private var successAt: Long? = null

    fun failed(now: Long) {
        val delay = when (failures) {
            0 -> 30_000L
            1 -> 90_000L
            2 -> 300_000L
            else -> 900_000L
        }
        retryAt = now + delay
        failures = (failures + 1).coerceAtMost(3)
        successAt = null
    }

    fun succeeded(now: Long) {
        retryAt = 0L
        failures = 0
        successAt = now
    }

    fun waitMillis(now: Long): Long = (retryAt - now).coerceAtLeast(0L)

    fun justSynced(now: Long, unchanged: Boolean): Boolean =
        unchanged && successAt?.let { now - it in 0L until 15_000L } == true
}
