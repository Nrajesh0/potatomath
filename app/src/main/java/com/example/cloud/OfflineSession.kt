package com.example.cloud

/** Local play and permission to send account data are separate decisions. */
internal enum class CloudAccess { Checking, Ready, Paused, Reauthenticate, SwitchRequired }

internal fun canResumeLocalSave(
    pendingDeletion: Boolean,
    owned: Boolean,
    cachedLogin: Boolean,
    restoredLogin: Boolean,
    guestReviewRequired: Boolean
): Boolean = !pendingDeletion && owned && !guestReviewRequired && (cachedLogin || restoredLogin)

internal enum class MarkerDecision { Wait, Verified, Moved, Recheck }

private val generationFormat = Regex("[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}")

internal fun markerDecision(
    expected: String, generation: String?, cached: Boolean, pendingWrites: Boolean
): MarkerDecision = when {
    cached || pendingWrites -> MarkerDecision.Wait
    generation == null || !generationFormat.matches(generation) || !generationFormat.matches(expected) -> MarkerDecision.Recheck
    generation == expected -> MarkerDecision.Verified
    else -> MarkerDecision.Moved
}

internal fun deviceRetryDelay(failures: Int): Long = when (failures) {
    0 -> 30_000L
    1 -> 90_000L
    2 -> 300_000L
    else -> 900_000L
}

// Owned by the account gate, outside the foreground listener's coroutine.
internal class DeviceRetryWindow {
    private var failures = 0
    private var retryAt = 0L
    private var manualAt = 0L

    fun waitMillis(now: Long) = (retryAt - now).coerceAtLeast(0)
    fun failed(now: Long, limited: Boolean) {
        retryAt = now + maxOf(deviceRetryDelay(failures), if (limited) 60000L else 0L)
        failures = (failures + 1).coerceAtMost(3)
        if (limited) manualAt = retryAt
    }
    fun request(now: Long): Boolean {
        if (now < manualAt) return false
        manualAt = now + 5000
        retryAt = 0
        return true
    }
    fun verified() {
        failures = 0
        retryAt = 0
    }
}
