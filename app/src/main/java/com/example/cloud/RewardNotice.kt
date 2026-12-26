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

// All wallet entry points (including cached restores) share this policy.
internal fun rewardNotice(coins: Int, gems: Int, reason: String, debtCoins: Int, debtGems: Int): HeldCurrencyNotice? {
    val reviewCoins = (coins - debtCoins).coerceAtLeast(0).takeIf { it >= 10_000 } ?: 0
    val visibleCoins = reviewCoins + debtCoins
    if (visibleCoins == 0 && gems == 0 && debtGems == 0) return null
    return HeldCurrencyNotice(visibleCoins, maxOf(gems, debtGems), reason, debtCoins, debtGems)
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
        "Try another sync to check your saved mastery progress."
    reason.startsWith("Adjusted offline reward") ->
        "An offline reward differed from the amount calculated during sync."
    reason.startsWith("Session companion bonus") ->
        "Sync again to check the saved game and companion bonus."
    reason.startsWith("The level reward") || reason.startsWith("The streak milestone") ||
        reason.startsWith("Streak reward") || reason.startsWith("The daily milestone") ->
        "Sync your latest progress to check this milestone."
    reason.startsWith("The exam lesson") || reason.startsWith("The chapter chest") ->
        "Sync your saved progress to check the lesson or chapter reward."
    reason.startsWith("The companion interaction") || reason.startsWith("Split Duel activity") ->
        "Sync your latest activity to check this daily bonus."
    reason.contains("backed-up session") || reason.contains("backed-up activity") ->
        "A reward couldn’t be matched to a saved game."
    reason.startsWith("Training bonus") || reason.startsWith("Training reward") ->
        "A training reward couldn’t be confirmed from saved practice."
    reason.startsWith("Mission reward") || reason.startsWith("All three weekly missions") ->
        "A mission reward couldn’t be confirmed from saved progress."
    else -> "Your balance includes confirmed rewards. Sync again or contact support@potatomath.net if a reward is missing."
}
