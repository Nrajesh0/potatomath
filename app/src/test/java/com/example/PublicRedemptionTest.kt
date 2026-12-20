package com.example

import com.example.cloud.publicRedemption
import com.example.cloud.revokedPurchaseItems
import com.example.data.local.CurrencyChangeEventEntity
import org.junit.Assert.*
import org.junit.Test

class PublicRedemptionTest {
    @Test fun retriesRefreshAndInvalidCodesDoNot() {
        for (status in listOf("claimed", "owned")) {
            assertTrue(publicRedemption(mapOf("status" to status)).refresh)
        }
        assertFalse(publicRedemption(mapOf("status" to "invalid")).refresh)
        val grant = mapOf("status" to "granted", "coins" to 5L, "gems" to 10, "itemId" to "")
        assertEquals("Gift claimed! 5 coins + 10 gems", publicRedemption(grant).message)
        for (bad in listOf(grant - "gems", grant + ("coins" to -1), grant + ("status" to "unknown"))) {
            assertTrue(runCatching { publicRedemption(bad) }.isFailure)
        }
    }

    @Test fun confirmedGiftSurvivesAnEarlierReturn() {
        val returned = CurrencyChangeEventEntity("return", "SPEND", "REWARD_PURCHASE",
            sourceId = "hat_beanie", syncStatus = "REVERTED")
        val gift = CurrencyChangeEventEntity("promo_1", "EARN", "PUBLIC_PROMO",
            sourceId = "hat_beanie", syncStatus = "ACCEPTED")
        fun removed(status: String) = revokedPurchaseItems(
            listOf(returned, gift.copy(syncStatus = status)), emptyList(), emptyList())
        assertTrue(removed("ACCEPTED").isEmpty())
        assertEquals(setOf("hat_beanie"), removed("HELD"))
    }
}
