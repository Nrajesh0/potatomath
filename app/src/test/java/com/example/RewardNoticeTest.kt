package com.example

import com.example.cloud.HeldCurrencyNotice
import com.example.cloud.acknowledgement
import com.example.cloud.rewardExplanation
import org.junit.Assert.*
import org.junit.Test

class RewardNoticeTest {
    private val hold = HeldCurrencyNotice(10, 0, "Duplicate reward claim blocked (SESSION).", 0, 0)

    @Test fun onlyTheSameRewardNoticeCanReuseAnAcknowledgement() {
        val saved = hold.acknowledgement()
        assertNotNull(saved)
        assertEquals(saved, hold.copy().acknowledgement())
        assertNotEquals(saved, hold.copy(heldCoins = 11).acknowledgement())
        assertNotEquals(saved, hold.copy(heldGems = 1).acknowledgement())
        assertNotEquals(saved, hold.copy(reason = "Training bonus exceeded valid range.").acknowledgement())
        assertNull(hold.copy(refundDebtCoins = 2).acknowledgement())
        assertNull(hold.copy(heldGems = 3, refundDebtGems = 1).acknowledgement())
    }

    @Test fun ordinaryCoinDifferencesStayQuietWhileGemsAndRefundsRemainVisible() {
        fun notice(coins: Int, gems: Int = 0, refund: Int = 0) =
            com.example.cloud.rewardNotice(coins, gems, "review", refund, 0)
        assertNull(notice(1))
        assertNull(notice(9999))
        assertEquals(10000, notice(10000)?.heldCoins)
        assertEquals(0, notice(35, 2)?.heldCoins)
        assertEquals(2, notice(35, 2)?.heldGems)
        assertEquals(5, notice(10004, refund = 5)?.heldCoins)
        assertEquals(10005, notice(10005, refund = 5)?.heldCoins)
    }

    @Test fun historyWhitelistsStatesAndSeparatesCreditsFromPendingAmounts() {
        val raw = mapOf("source" to "SESSION", "mode" to "SPEED_DRILL", "ref" to "abc123def456",
            "state" to "Daily limit", "coins" to 35, "waitingCoins" to 8)
        val entry = requireNotNull(com.example.cloud.rewardEntry(raw))
        assertEquals("Speed Sprint", entry.label)
        assertEquals("35 coins", entry.amount)
        assertTrue(entry.pending)
        assertEquals(8L, entry.waitingCoins)
        assertNull(com.example.cloud.rewardEntry(raw + ("state" to "private details")))
        assertNull(com.example.cloud.rewardEntry(raw + ("ref" to "private details")))
    }

    @Test fun explanationsAvoidRawServerDetails() {
        assertTrue(rewardExplanation(hold.reason).contains("already counted"))
        assertTrue(rewardExplanation("Reward did not match a backed-up session.").contains("saved game"))
        assertTrue(rewardExplanation("Adjusted offline reward (LEGACY_BALANCE) to match official values.")
            .contains("older save"))
        assertTrue(rewardExplanation("Mistake mastery did not match the backed-up record.").contains("sync"))
        assertFalse(rewardExplanation("Unknown private identifier").contains("private identifier"))
    }
}
