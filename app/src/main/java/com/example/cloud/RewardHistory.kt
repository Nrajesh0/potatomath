package com.example.cloud

internal data class RewardEntry(
    val ref: String, val label: String, val state: String, val at: Long,
    val coins: Long, val gems: Long, val waitingCoins: Long, val waitingGems: Long,
    val next: Long, val requestedCoins: Long, val requestedGems: Long,
    val refundCoins: Long = 0, val refundGems: Long = 0, val originalRef: String = ""
) {
    val pending get() = state in setOf("Daily limit", "Checking progress", "Checking bonus", "Needs review", "Saved on device")
    val amount get() = listOfNotNull(
        if (coins > 0) "$coins coins" else null,
        if (gems > 0) "$gems gems" else null
    ).joinToString(" · ")
    val detail get() = when (state) {
        "Already counted" -> if (originalRef.isBlank()) "This reward was already applied." else "Original reward · Ref $originalRef"
        "Daily limit" -> "$waitingCoins coins · $waitingGems gems left to transfer"
        "Checking bonus" -> "Your base reward is in your wallet."
        "Base credited" -> "Only the base reward could be confirmed."
        "Checking progress" -> "Waiting for matching progress."
        "Saved on device" -> "Waiting for cloud sync."
        "Needs review" -> "Contact support with the reference below if this looks wrong."
        "Adjusted" -> "Reported by device · $requestedCoins coins · $requestedGems gems"
        else -> null
    }
}

internal data class RewardHistory(
    val rows: List<RewardEntry> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null
)

internal fun rewardLabel(source: String, mode: String): String = when (val key = if (source == "SESSION") mode else source) {
    "SPEED_DRILL" -> "Speed Sprint"
    "ARCADE_DROP" -> "Math Drop"
    "QUEST" -> "Quest game"
    "PUBLIC_PROMO" -> "Redeem code"
    "INBOX_GIFT" -> "Inbox gift"
    "LEVEL_UP_BONUS" -> "Level milestone"
    "RIVALS_REWARD" -> "Rivals"
    "WALLET", "" -> "Wallet activity"
    else -> if (key.matches(Regex("[A-Z_]{2,45}"))) key.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() } else "Wallet activity"
}

internal fun rewardEntry(row: Map<*, *>): RewardEntry? {
    val ref = (row["ref"] as? String)?.takeIf { it.matches(Regex("[a-f0-9]{12}")) } ?: return null
    val state = (row["state"] as? String)?.takeIf { it in setOf("Already counted", "Reversed", "Checking progress",
        "Needs review", "Unknown", "Spent", "Daily limit", "Checking bonus", "Base credited",
        "Recovered", "Adjusted", "Credited") } ?: return null
    fun number(key: String) = (row[key] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
    return RewardEntry(ref, rewardLabel(row["source"] as? String ?: "", row["mode"] as? String ?: ""),
        state, number("at"), number("coins"), number("gems"), number("waitingCoins"), number("waitingGems"),
        number("next"), number("requestedCoins"), number("requestedGems"),
        number("refundCoins"), number("refundGems"),
        (row["originalRef"] as? String)?.takeIf { it.matches(Regex("[a-f0-9]{12}")) }.orEmpty())
}
