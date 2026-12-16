package com.example.cloud

import java.security.MessageDigest

// Acknowledgements are per account and local to this installation. Refund reminders
// still recur in a new session. Never store the server's free-form reason here.
internal fun HeldCurrencyNotice.acknowledgement(): String? {
    if (refundDebtCoins > 0 || refundDebtGems > 0) return null
    val digest = MessageDigest.getInstance("SHA-256")
        .digest("$heldCoins/$heldGems/$reason".toByteArray())
    return digest.joinToString("") { "%02x".format(it) }
}

// A cumulative hold can cover multiple events. The Worker gives us only the last reason.
internal fun rewardExplanation(reason: String): String = when {
    reason.startsWith("Duplicate reward claim blocked") ||
        reason == "This milestone or match was already rewarded." ->
        "A reward was already counted on this account."
    reason.startsWith("Some offline rewards exceeded") ->
        "Some rewards exceeded the daily limit for syncing offline progress."
    reason == "Adjusted offline reward (LEGACY_BALANCE) to match official values." ->
        "An older save included a balance adjustment during migration."
    reason == "Mistake mastery did not match the backed-up record." ->
        "Master the question again and sync to confirm the reward."
    reason.startsWith("Adjusted offline reward") ->
        "An offline reward differed from the amount calculated during sync."
    reason.contains("backed-up session") || reason.contains("backed-up activity") ->
        "A reward couldn’t be matched to a saved game."
    reason.startsWith("Training bonus") || reason.startsWith("Training reward") ->
        "A training reward couldn’t be confirmed from saved practice."
    reason.startsWith("Mission reward") || reason.startsWith("All three weekly missions") ->
        "A mission reward couldn’t be confirmed from saved progress."
    else -> "Some rewards couldn’t be confirmed during sync."
}
