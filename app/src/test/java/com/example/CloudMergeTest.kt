package com.example

import com.example.cloud.UserCloudBackup
import com.example.cloud.leagueWeekKey
import com.example.cloud.mergeMistake
import com.example.cloud.mergeProfiles
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.UserProfileEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class CloudMergeTest {
    @Test fun legacyBondMigratesOnceAndNewCompanionsStartAtZero() {
        val backup = UserCloudBackup(mascotBondXp = 387,
            unlockedRewardIds = listOf("mascot_mochi", "hat_none"),
            devCharacterIds = listOf("mascot_dev_rune"))
        val snapshot = "mascot_dev_rune=387,mascot_mochi=387,mascot_pip=387"
        assertEquals(snapshot, backup.restoredBonds())
        val updated = backup.copy(mascotBonds = snapshot,
            unlockedRewardIds = backup.unlockedRewardIds + "mascot_bloop")
        assertEquals(snapshot, updated.toCreateMap()["mascotBonds"])
        assertEquals(snapshot, updated.toUpdateMap()["mascotBonds"])
        assertFalse("devCharacterIds" in updated.toUpdateMap())
        assertEquals("", updated.copy(mascotBonds = "").restoredBonds())
    }

    @Test fun developerAndPlayIdsUseOneBondForTheSameMascot() {
        val bonds = com.example.data.local.MascotBonds
        val previous = bonds.migrate(95, listOf("mascot_dev_rei", "mascot_vespa"))
        val next = bonds.earn(bonds.earn(previous, "mascot_rei", 20), "mascot_dev_vespa", 3)
        assertEquals("mascot_pip=95,mascot_rei=115,mascot_vespa=98", next)
        assertEquals(9999, bonds.decode(bonds.earn(next, "mascot_dev_rei", 9999))["mascot_rei"])
    }

    @Test fun bondMergeIsIndependentAndIdempotent() {
        val local = UserProfileEntity(mascotBonds = "mascot_mochi=100,mascot_pip=720")
        val cloud = UserCloudBackup(mascotBonds = "mascot_mochi=300,mascot_pip=1,mascot_dev_rune=32")
        val result = mergeProfiles(local, cloud, "owner", emptyList())
        assertEquals("mascot_dev_rune=32,mascot_mochi=300,mascot_pip=720", result.mascotBonds)
        assertEquals(result.mascotBonds, mergeProfiles(result, cloud, "owner", emptyList()).mascotBonds)
    }

    @Test fun standingsPreserveServerIdentityAndLimitRows() {
        val row = mapOf("division" to "Gold", "alias" to "Runner DEADBEEF", "isMe" to true,
            "weeklyXp" to 500L, "bestQpm" to 42)
        val board = com.example.cloud.parseStandings(mapOf("entries" to List(51) { row }, "own" to row))
        assertEquals(50, board.entries.size)
        assertTrue(board.entries.first().isMe)
        assertEquals("Runner DEADBEEF", board.ownEntry?.displayName)
        assertNull(board.lastPrize)
    }

    @Test fun newerPlayDayPreservesConsumptionInBothDirectionsAndPendingPurchase() {
        val before = UserProfileEntity(lastPlayedEpochDay = 10, streakFreezes = 1)
        val after = UserCloudBackup(lastPlayedEpochDay = 12, streakFreezes = 0)
        assertEquals(0, mergeProfiles(before, after, "owner", emptyList()).streakFreezes)
        val local = before.copy(lastPlayedEpochDay = 12, streakFreezes = 0)
        val old = after.copy(lastPlayedEpochDay = 10, streakFreezes = 1)
        assertEquals(0, mergeProfiles(local, old, "owner", emptyList()).streakFreezes)
        val buy = com.example.data.local.CurrencyChangeEventEntity("freeze_buy", "SPEND", "STREAK_FREEZE_BUY")
        assertEquals(1, mergeProfiles(before, after, "owner", listOf(buy)).streakFreezes)
    }

    @Test fun newerDayBeatsOlderHighScoreAndSameDayWinsCombine() {
        val local = UserProfileEntity(dailyChallengeDay = 12, dailyChallengeBestScore = 800,
            dailyChallengeMedal = "gold", dailyBotWinsIds = "a,b", dailyBotWinsEpochDay = 13,
            currentStreak = 7, lastPlayedEpochDay = 12, weeklyGemBonusWeekKey = "99")
        val remote = UserCloudBackup(dailyChallengeDay = 13, dailyChallengeBestScore = 5,
            dailyChallengeMedal = "bronze", dailyBotWinsIds = "b,c", dailyBotWinsEpochDay = 13,
            currentStreak = 1, lastPlayedEpochDay = 15, weeklyGemBonusWeekKey = "100",
            earnedCoins = 300, earnedGems = 15)
        val result = mergeProfiles(local, remote, "owner", emptyList())
        assertEquals(5, result.dailyChallengeBestScore)
        assertEquals("bronze", result.dailyChallengeMedal)
        assertEquals("a,b,c", result.dailyBotWinsIds)
        assertEquals(1, result.currentStreak)
        assertEquals("100", result.weeklyGemBonusWeekKey)
        assertEquals(400, result.sparkCoins)
        assertEquals(15, result.sparkGems)
        assertEquals(result, mergeProfiles(result, remote, "owner", emptyList()))
    }

    @Test fun newerMistakesResetMasteryInBothDirections() {
        val old = MistakeRecordEntity("5 + 2", 7, mastered = true, redemptionStreak = 3, lastMissedMillis = 1)
        val fresh = old.copy(mastered = false, redemptionStreak = 0, lastMissedMillis = 2)
        assertEquals(fresh, mergeMistake(old, fresh))
        assertEquals(fresh, mergeMistake(fresh, old))
        assertEquals(old, mergeMistake(old.copy(mastered = false), old))
        val removed = fresh.copy(missCount = 0, lastMissedMillis = 3)
        assertEquals(removed, mergeMistake(fresh, removed))
        assertEquals(removed, mergeMistake(removed, old))
        assertEquals(removed, mergeMistake(fresh.copy(lastMissedMillis = 3), removed))
        val repeated = fresh.copy(lastMissedMillis = 4)
        assertEquals(repeated, mergeMistake(removed, repeated))
    }

    @Test fun utcMondayStartsNextLeague() {
        val boundary = Instant.parse("2026-12-14T00:00:00Z").toEpochMilli()
        val sunday = leagueWeekKey(boundary - 1).removePrefix("w_").toInt()
        assertEquals("w_${sunday + 1}", leagueWeekKey(boundary))
        assertEquals(leagueWeekKey(boundary), leagueWeekKey(boundary + 604799999L))
    }
}
