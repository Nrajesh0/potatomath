package com.example

import com.example.cloud.developerInventory
import com.example.cloud.managedDeveloperItem
import com.example.data.model.GameCatalog
import org.junit.Assert.*
import org.junit.Test

class DeveloperKitsTest {
    @Test fun settingsShowsProgressOnlyForManualBackups() {
        fun label(manual: Boolean, review: Boolean = false) =
            com.example.ui.screens.settingsSyncLabel(true, manual, false, review)
        assertEquals("Sync Now", label(false))
        assertEquals("Review saves", label(false, true))
        assertEquals("Syncing...", label(true))
    }

    @Test fun developerInputIgnoresInvisiblePasteCharactersButNotTypos() {
        assertEquals("GETLIMITED5", GameCatalog.normalizeDeveloperCode("get\u200Blimited\t5"))
        assertEquals("DEV-LUNA", GameCatalog.normalizeDeveloperCode(" dev-luna\uFEFF"))
        assertNotEquals("GETLIMITED5", GameCatalog.normalizeDeveloperCode("GETLIMITEDS"))
    }

    @Test fun onlyInstalledDeveloperAssetsAreRestored() {
        val kit = mapOf("id" to "mascot_dev_luna", "includedItems" to
            listOf("hat_dev_luna", "hat_dev_missing", "hat_beanie"), "coinMultiplier" to 1.25)
        assertTrue(developerInventory(listOf(kit), emptySet()).isEmpty())
        val items = developerInventory(listOf(kit), setOf("mascot_dev_luna", "hat_dev_luna", "hat_beanie"))
        assertEquals(setOf("mascot_dev_luna", "hat_dev_luna", "devrate:mascot_dev_luna:1.25"), items)
        assertTrue(items.all(::managedDeveloperItem))
        assertFalse(managedDeveloperItem("mascot_akari"))
        assertTrue(GameCatalog.isDeveloperMascot("mascot_dev_luna"))
    }
}
