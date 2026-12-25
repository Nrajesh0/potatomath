package com.example

import com.example.cloud.*
import com.example.data.model.GameCatalog
import org.junit.Assert.*
import org.junit.Test

class DeveloperPreviewTest {
    @Test fun previewInventoryIsReversibleAndNeverFakesManagedGrants() {
        val owned = setOf("mascot_pip", "mascot_mochi", "hat_none")
        assertEquals(owned, withDeveloperPreviews(owned, false))
        val preview = withDeveloperPreviews(owned, true)
        assertEquals(BuildConfig.DEVELOPER_FEATURES, FULL_PREVIEW in preview)
        assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.RIO_MASCOT_ID in preview)
        assertFalse(GameCatalog.REI_MASCOT_ID in preview)
        assertEquals(owned, permanentInventory(preview))
    }
}
