package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.GameCatalog
import com.example.ui.LaunchOffer
import com.example.ui.nextOffer
import com.example.ui.recordOfferShown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LaunchOffersTest {
    private val prefs get() = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("launch_test", 0)
    private val freya = LaunchOffer(GameCatalog.FROST_QUEEN_MASCOT_ID, 0L)
    private val rio = LaunchOffer(GameCatalog.RIO_MASCOT_ID, 100L)

    @Test fun threeCalendarDaysFromFirstDisplayWithNoRepeatEvenAfterForceClose() {
        for (offer in listOf(freya, rio)) {
            val account = offer.id
            val live = listOf(offer)
            assertNull(nextOffer(prefs, account, 99L, live, setOf(offer.id)))
            for (day in 110L..112L) {
                assertEquals(offer, nextOffer(prefs, account, day, live, emptySet()))
                recordOfferShown(prefs, account, offer, day)
                assertNull(nextOffer(prefs, account, day, live, emptySet()))
            }
            assertNull(nextOffer(prefs, account, 113L, live, emptySet()))
        }
    }

    @Test fun missedDaysDoNotExtendWindowAndLaterCampaignHasItsOwnWindow() {
        val live = listOf(rio, freya)
        recordOfferShown(prefs, "a", rio, 10L)
        assertNull(nextOffer(prefs, "a", 10L, live, emptySet()))
        assertEquals(freya, nextOffer(prefs, "a", 13L, live, emptySet()))
        assertEquals(rio, nextOffer(prefs, "b", 13L, live, emptySet()))
        val later = rio.copy(start = 200L)
        assertEquals(later, nextOffer(prefs, "a", 14L, listOf(later), emptySet()))
        assertNull(nextOffer(prefs, "a", 14L, emptyList(), emptySet()))
    }

    @Test fun preserveOldDismissalsAndNeverAdvertiseOwnedCompanions() {
        prefs.edit().putBoolean("guest:freya_coin_offer", true).putLong("guest:${rio.id}", rio.start).apply()
        assertNull(nextOffer(prefs, "guest", 90L, listOf(rio, freya), emptySet()))
        assertNull(nextOffer(prefs, "owner", 90L, listOf(freya, rio), setOf(freya.id, rio.id)))
    }
}
