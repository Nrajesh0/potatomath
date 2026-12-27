package com.example

import com.example.data.model.CompanionFeed
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CompanionFeedTest {
    @Test fun liveWindowsExpireAndNeverBecomeOpenEnded() {
        val raw = JSONObject("""{"rows":[{"id":"mascot_rio","mode":"live","price":5500,"start":100,"end":500000}]}""")
        val feed = CompanionFeed.parse(raw, 100)
        assertEquals("hidden", feed.mode("mascot_rio", 99))
        assertEquals("live", feed.mode("mascot_rio", 100))
        assertEquals("hidden", feed.mode("mascot_rio", 180101))
        assertEquals("hidden", CompanionFeed.parse(raw, 499999).mode("mascot_rio", 500000))
        assertEquals("hidden", feed.mode("mascot_akari", 100))
        raw.getJSONArray("rows").getJSONObject(0).put("price", 0)
        assertTrue(runCatching { CompanionFeed.parse(raw, 100) }.isFailure)
    }

    @Test fun ownershipCannotPreviewACompanionBeforeItsPublicLaunch() {
        val hidden = CompanionFeed(emptyMap())
        val upcoming = CompanionFeed.parse(JSONObject("""{"rows":[{"id":"mascot_rio","mode":"soon","price":5500,"start":0,"end":0}]}"""),100)
        for (id in listOf("mascot_cinderella", "mascot_aurelia", "mascot_rio", "mascot_akari", "mascot_rei", "mascot_vespa", "mascot_wukong")) {
            assertFalse(hidden.allowsOwned(id, false))
            assertTrue(hidden.allowsOwned(id, true))
        }
        assertFalse(upcoming.allowsOwned("mascot_rio", false))
        assertTrue(hidden.allowsOwned("mascot_frost_queen", false))
        val expired = CompanionFeed.parse(JSONObject("""{"rows":[],"released":["mascot_cinderella"]}"""),100)
        assertEquals("hidden", expired.mode("mascot_cinderella"))
        assertTrue(expired.allowsOwned("mascot_cinderella", false))
        val catalog = com.example.data.model.GameCatalog
        for (id in listOf("mascot_cinderella", "theme_midnight_ball", "title_midnight_royalty")) {
            assertFalse(catalog.isPublicInventory(id, hidden, false))
            assertFalse(catalog.isPublicInventory(id, expired, false))
            assertFalse(catalog.isPublicInventory(id, hidden, true))
        }
    }
}
