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
}
