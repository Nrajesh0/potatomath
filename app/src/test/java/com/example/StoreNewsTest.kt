package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.billing.*
import com.example.ui.components.StoreNews
import com.example.ui.components.availablePacks
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoreNewsTest {
    private val gemPacks = StorePackCatalog.packs.filter { it.coinsGranted == 0 }
    private fun prices(vararg amounts: Int) = BillingUiState(
        isBillingReady = true, ordersUnavailable = false,
        offers = gemPacks.zip(amounts.toList()).associate { (pack, amount) ->
            pack.productId to StoreProductOffer(pack.productId, "₹$amount", true,
                priceMicros = amount * 1_000_000L, currency = "INR")
        }
    )

    @Test fun comparisonRequiresCompleteComparablePricesAndUniqueWinner() {
        val live = prices(10, 24, 50)
        assertEquals("pack_gems_sovereign", live.bestGemPack())
        assertEquals("pack_gems_scholar", prices(10, 15, 50).bestGemPack())
        assertNull(prices(8, 22, 55).bestGemPack())
        assertNull(prices(10, 24).bestGemPack())
        assertNull(prices(0, 24, 50).bestGemPack())
        assertNull(live.copy(isLoadingOffers = true).bestGemPack())
        val pack = gemPacks.first()
        val offer = live.offers.getValue(pack.productId)
        assertNull(live.copy(offers = live.offers + (pack.productId to offer.copy(currency = "USD"))).bestGemPack())
        assertEquals("INTRO PRICE", pack.promotion(offer, null, true))
        assertNull(pack.promotion(offer, null, false))
        assertEquals("BEST VALUE", pack.promotion(offer, pack.productId, true))
        assertEquals("25% OFF", pack.promotion(offer.copy(discountBadge = "25% OFF"), pack.productId, true))
    }

    @Test fun noNudgesForUnavailablePacks() {
        val live = prices(10, 24, 50)
        assertTrue(availablePacks(false, live).isEmpty())
        assertTrue(availablePacks(true, live.copy(checkoutPaused = true)).isEmpty())
        assertTrue(availablePacks(true, live.copy(ordersUnavailable = true)).isEmpty())
        assertEquals(3, availablePacks(true, live).size)
    }

    @Test fun visitsAndViewedRowsAreIndependentAndScopedToAccount() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("news_test", 0)
        val alice = StoreNews(prefs, "alice")
        val items = setOf("theme", "coat")
        assertTrue(alice.hasUpdates(items))
        alice.visit(items)
        val before = alice.viewedSnapshot()
        alice.markViewed(setOf("coat"))
        assertTrue(before.isEmpty())
        val restored = StoreNews(prefs, "alice")
        assertFalse(restored.hasUpdates(items))
        assertTrue(restored.hasUpdates(items + "new"))
        assertEquals(setOf("theme"), items - restored.viewedSnapshot())
        assertTrue(StoreNews(prefs, "guest").hasUpdates(items))
    }
}
