package com.example.cloud

/** Local play and permission to send account data are separate decisions. */
internal enum class CloudAccess { Checking, Ready, Paused, Reauthenticate }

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
