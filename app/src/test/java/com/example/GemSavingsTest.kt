package com.example

import com.example.billing.BillingUiState
import com.example.billing.StoreProductOffer
import com.example.billing.gemSavings
import com.example.billing.extraGemsPerRupee
import com.example.billing.validPlayOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GemSavingsTest {
    private val spark = "pack_gems_starter"
    private val prism = "pack_gems_scholar"
    private val vault = "pack_gems_sovereign"

    private fun offer(id: String, amount: Long) =
        StoreProductOffer(id, "₹$amount", true, priceMicros = amount * 1_000_000, currencyCode = "INR")

    private val state = BillingUiState(isBillingReady = true, offers = mapOf(
        spark to offer(spark, 39), prism to offer(prism, 89), vault to offer(vault, 199),
        "pack_coins_treasury" to offer("pack_coins_treasury", 49),
        "pack_bundle_starter" to offer("pack_bundle_starter", 39)
    ))

    @Test fun comparesOnlyGemPacks() {
        assertEquals(mapOf(prism to 17, vault to 26), state.gemSavings())
        assertEquals(mapOf(prism to 21, vault to 35), state.extraGemsPerRupee())
        assertTrue(state.copy(offers = state.offers + (spark to offer(spark, 20))).gemSavings().isEmpty())
    }

    @Test fun onlyOneTimeOrderNumbersAreAccepted() {
        assertTrue(validPlayOrder(" gpa.1234-5678-9012-34567 "))
        assertTrue(!validPlayOrder("GPA.1234-5678-9012-34567..1"))
        assertTrue(!validPlayOrder("123456"))
        assertTrue(!state.copy(recoveringReceipt = true, ordersUnavailable = false).canStartCheckout(spark))
    }

    @Test fun requiresCurrentComparablePrices() {
        assertTrue(state.copy(offers = state.offers - spark).gemSavings().isEmpty())
        assertTrue(state.copy(isLoadingOffers = true).gemSavings().isEmpty())
        assertTrue(state.copy(isBillingReady = false).gemSavings().isEmpty())
        val changed = state.offers + mapOf(
            prism to offer(prism, 89).copy(currencyCode = "USD"),
            vault to offer(vault, 199).copy(discountBadge = "10% OFF")
        )
        assertTrue(state.copy(offers = changed).gemSavings().isEmpty())
    }
}
