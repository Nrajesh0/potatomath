package com.example.cloud

import com.example.data.model.GameCatalog

internal data class InboxGift(
    val id: String,
    val revision: String,
    val title: String,
    val message: String,
    val expiresAt: Long,
    val automatic: Boolean,
    val status: String,
    val coins: Int,
    val gems: Int,
    val itemId: String,
    val receipt: String
) {
    val claimable get() = status == "ready" && !automatic
    val itemName get() = GameCatalog.mascots.find { it.id == itemId }?.name
        ?: GameCatalog.rewards.find { it.id == itemId }?.name ?: "New item"
}

internal data class GiftInbox(
    val gifts: List<InboxGift> = emptyList(),
    val checkedAt: Long? = null,
    val serverTime: Long = 0,
    val loading: Boolean = false,
    val claiming: String? = null,
    val error: String? = null,
    val notice: String? = null,
    val newAutomatic: Boolean = false
) {
    fun freshForOpen(now: Long): Boolean =
        error == null && !loading && checkedAt?.let { now - it in 0L until 30_000L } == true

    fun active(now: Long): List<InboxGift> {
        val elapsed = (now - (checkedAt ?: now)).coerceAtLeast(0)
        return gifts.filter { it.expiresAt > serverTime + elapsed }
            .sortedWith(compareBy<InboxGift> { !it.claimable }.thenBy { it.expiresAt })
    }
}

internal data class GiftReply(val inbox: GiftInbox, val missingReceipts: Boolean)

internal fun giftReply(data: Map<String, Any?>, applied: Set<String>, now: Long): GiftReply {
    val gifts = (data["gifts"] as List<*>).map { row ->
        val g = row as Map<*, *>
        val status = g["status"] as String
        val delivery = g["delivery"] as String
        check(delivery in setOf("auto", "claim") && status in setOf("ready", "claimed", "owned", "blocked"))
        check(status != "ready" || delivery == "claim")
        InboxGift(g["id"] as String, g["revision"] as String, g["title"] as String,
            g["message"] as String, (g["expiresAt"] as Number).toLong(), delivery == "auto",
            status, (g["coins"] as Number).toInt(), (g["gems"] as Number).toInt(),
            g["itemId"] as String, g["receipt"] as String)
    }
    val missing = gifts.filter { it.status == "claimed" && it.receipt !in applied }
    val notice = when (data["result"]) {
        "granted" -> "Gift claimed! Your rewards are in your account."
        "claimed" -> "You’ve already received this gift."
        "changed" -> "This gift changed. Review the details before claiming."
        "unavailable" -> "This gift is no longer available."
        "blocked" -> "Check your wallet and sync before claiming."
        "ok" -> null
        else -> error("Invalid gift response")
    }
    return GiftReply(GiftInbox(gifts, now, (data["serverTime"] as Number).toLong(),
        notice = notice, newAutomatic = missing.any { it.automatic }), missing.isNotEmpty())
}
