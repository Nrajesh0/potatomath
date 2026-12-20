package com.example.cloud

import com.example.data.model.GameCatalog

internal data class PublicRedemption(val message: String, val refresh: Boolean)

internal fun publicRedemption(data: Map<String, Any?>): PublicRedemption = when (data["status"]) {
    "invalid" -> PublicRedemption("Invalid or expired redeem code.", false)
    "claimed" -> PublicRedemption("You’ve already claimed this gift.", true)
    "owned" -> PublicRedemption("You already own this item.", true)
    "granted" -> {
        fun amount(key: String): Int {
            val n = data[key]
            check(n is Number && n.toInt() >= 0 && n.toDouble() == n.toInt().toDouble())
            return n.toInt()
        }
        val rewards = buildList {
            amount("coins").takeIf { it > 0 }?.let { add(if (it == 1) "1 coin" else "$it coins") }
            amount("gems").takeIf { it > 0 }?.let { add(if (it == 1) "1 gem" else "$it gems") }
            val id = data["itemId"] as String
            if (id.isNotEmpty()) add(GameCatalog.mascots.find { it.id == id }?.name
                ?: GameCatalog.rewards.find { it.id == id }?.name ?: "a new item")
        }
        check(rewards.isNotEmpty())
        PublicRedemption("Gift claimed! " + rewards.joinToString(" + "), true)
    }
    else -> error("Unknown redemption response")
}
