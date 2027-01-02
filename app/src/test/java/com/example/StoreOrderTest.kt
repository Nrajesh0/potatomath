package com.example

import com.example.billing.orderFromReceipt
import com.example.billing.shortfall
import org.junit.Assert.*
import org.junit.Test

class StoreOrderTest {
    @Test fun paymentHistoryKeepsAmountsExactAndHidesTestPrices() {
        val receipt = mapOf("purchaseKind" to "standard", "currency" to "INR", "paidPaise" to 3805L,
            "paymentEvents" to listOf(mapOf("id" to "refund-1", "gems" to -80L, "coins" to 0L)))
        val order = orderFromReceipt(receipt, null)
        assertEquals("₹38.05", order.paid)
        assertTrue(order.movements.single().contains("-80 gems"))
        assertNull(orderFromReceipt(receipt + ("purchaseKind" to "test"), null).paid)
        assertTrue(orderFromReceipt(emptyMap(), null).movements.isEmpty())
    }

    @Test fun checkoutRequiresExplicitFreshLaunchDecision() {
        val allow = mapOf("allowLaunch" to true)
        assertEquals(2, com.example.billing.PLAY_RECOVERY_PROTOCOL)
        assertTrue(com.example.billing.checkoutLaunchAllowed(allow, 9999))
        assertFalse(com.example.billing.checkoutLaunchAllowed(allow, 10000))
        assertFalse(com.example.billing.checkoutLaunchAllowed(allow, -1))
        assertFalse(com.example.billing.checkoutLaunchAllowed(mapOf("checkoutReady" to true), 0))
        assertFalse(com.example.billing.checkoutLaunchAllowed(mapOf("allowLaunch" to "true"), 0))
        assertFalse(com.example.billing.checkoutLaunchAllowed(mapOf("allowLaunch" to false), 0))
    }

    @Test fun paymentSupportOnlyIncludesTheSelectedReceiptWithConsent() {
        val number = "GPA.1234-5678-9012-34567"
        val order = orderFromReceipt(mapOf("productId" to "pack_bundle_starter",
            "orderId" to number, "coinsAdded" to 2000, "gemsAdded" to 50,
            "status" to "VERIFIED"), null)
        val draft = com.example.ui.screens.supportDraft(order, "Missing gems", "", false)
        assertFalse(draft.contains(number))
        assertTrue(draft.contains("50 gems"))
        assertTrue(draft.contains("2000 coins"))
        assertFalse(draft.contains("Google Play total"))
        val included = com.example.ui.screens.supportDraft(order, "Missing gems", "", true)
        assertTrue(included.contains(number))
    }

    @Test fun onlyAnUnownedUnaffordableItemPrompts() {
        assertNull(shortfall(0, 0, true, false))
        assertNull(shortfall(120, 120, true, false))
        assertNull(shortfall(3500, 850, false, true))
        assertEquals(55, shortfall(120, 65, true, false)?.missing)
        assertEquals(2650, shortfall(3500, 850, false, false)?.missing)
        assertEquals("coins", shortfall(3500, 0, false, false)?.unit)
        assertEquals("gems", shortfall(120, 0, true, false)?.unit)
    }

    @Test fun receiptUsesOriginalGrantAndReversals() {
        val original = mapOf("productId" to "pack_bundle_starter", "orderId" to "GPA.1234-5678-9012-34567",
            "quantity" to 2L, "status" to "VERIFIED", "coinsAdded" to 3800L, "gemsAdded" to 100L)
        val delivered = orderFromReceipt(original, 1L)
        assertEquals("Delivered", delivered.status)
        assertEquals(3800L, delivered.coins)
        assertFalse(delivered.masked!!.contains("1234"))
        val partial = orderFromReceipt(original + mapOf("refundedQuantity" to 1, "coinsRefunded" to 1900L), 1L)
        assertEquals("Partially refunded", partial.status)
        assertEquals(1900L, partial.coinsRemoved)
        assertEquals("Refunded", orderFromReceipt(original + ("refunded" to true), 1L).status)
        assertNull(orderFromReceipt(mapOf("orderId" to "secret"), null).number)
    }
}
