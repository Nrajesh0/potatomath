package com.example

import com.example.billing.*
import org.junit.Assert.*
import org.junit.Test

class StoreCatalogTest {
    private val row = mapOf("id" to "pack_new", "title" to "New pack", "coins" to 0, "gems" to 25, "featured" to true)
    private fun catalog(vararg rows: Map<String, Any>) = parseStoreCatalog(mapOf(
        "packs" to rows.toList(), "revision" to 2, "message" to "", "paused" to false))

    @Test fun displayCacheExpiresAndNeverAuthorizes() {
        assertTrue(pricesFresh(100L, 120099L))
        assertFalse(pricesFresh(100L, 120100L))
        assertFalse(pricesFresh(100L, 0L))
        assertFalse(pricesFresh(null, 0L))
        assertFalse(BillingUiState(catalog = catalog(row)).canStartCheckout("pack_new"))
    }

    @Test fun mixedPackSizesPreserveOwnerOrder() {
        val packs = StorePackCatalog.packs.reversed()
        assertEquals(packs, packSections(packs).flatten())
        assertEquals("pack_gems_starter", catalog(row).packs.single().artId)
    }

    @Test fun remoteCatalogIsBoundedAndFailClosed() {
        assertEquals(StorePackCatalog.packs, parseStoreCatalog(null).packs)
        assertEquals("FEATURED", catalog(row).packs.single().badgeText)
        assertTrue(catalog(row, row).paused)
        assertTrue(catalog(row + ("id" to "pack_gems_starter")).paused)
        assertTrue(catalog(row + ("gems" to -1)).paused)
        assertTrue(catalog().packs.isEmpty())
        assertTrue(supportedPack("pack_retired"))
    }
}
