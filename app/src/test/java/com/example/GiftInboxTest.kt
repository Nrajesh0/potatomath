package com.example

import com.example.cloud.*
import com.example.data.local.CurrencyChangeEventEntity
import org.junit.Assert.*
import org.junit.Test

class GiftInboxTest {
    @Test fun openingInboxOnlyReusesRecentSuccessfulResponses() {
        val inbox = GiftInbox(checkedAt = 100L)
        assertTrue(inbox.freshForOpen(30_099L))
        assertFalse(inbox.freshForOpen(30_100L))
        assertFalse(inbox.freshForOpen(99L))
        assertFalse(inbox.copy(error = "retry").freshForOpen(101L))
        assertFalse(GiftInbox().freshForOpen(101L))
    }

    private fun gift(id: String, status: String, delivery: String, expiry: Long = 2000L) = mapOf(
        "id" to id, "revision" to "r", "title" to "Thanks", "message" to "Welcome",
        "status" to status, "delivery" to delivery, "expiresAt" to expiry, "coins" to 10,
        "gems" to 5, "itemId" to "", "receipt" to "inbox_gift_$id")
    private val data = mapOf("serverTime" to 1000L, "result" to "ok", "gifts" to listOf(
        gift("a", "claimed", "auto"), gift("b", "ready", "claim", 3000L), gift("c", "ready", "claim")))

    @Test fun staleWalletRefreshesOnlyUntilTheReceiptIsApplied() {
        val reply = giftReply(data, emptySet(), 10L)
        assertTrue(reply.missingReceipts)
        assertTrue(reply.inbox.newAutomatic)
        assertFalse(giftReply(data, setOf("inbox_gift_a"), 10L).missingReceipts)
        assertEquals(listOf("c", "b", "a"), reply.inbox.active(10L).map { it.id })
        assertEquals(listOf("b"), reply.inbox.active(1010L).map { it.id })
        assertTrue(reply.inbox.active(2010L).isEmpty())
    }

    @Test fun deliveryModesCannotBeConfused() {
        val bad = data + ("gifts" to listOf(gift("x", "ready", "auto")))
        assertTrue(runCatching { giftReply(bad, emptySet(), 10L) }.isFailure)
        val history = listOf(
            CurrencyChangeEventEntity("old", "SPEND", "REWARD_PURCHASE", sourceId = "hat_beanie", syncStatus = "REVERTED"),
            CurrencyChangeEventEntity("inbox_gift_new", "EARN", "INBOX_GIFT", sourceId = "hat_beanie", syncStatus = "ACCEPTED"))
        assertTrue(revokedPurchaseItems(history, emptyList(), emptyList()).isEmpty())
    }
}
