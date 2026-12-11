package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NumSparkDao {

    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<SessionHistoryEntity>)

    @Query("SELECT * FROM session_history ORDER BY timestampMillis DESC")
    suspend fun getAllSessionsOnce(): List<SessionHistoryEntity>

    @Query("SELECT * FROM session_history ORDER BY timestampMillis DESC LIMIT 60")
    fun observeRecentSessions(): Flow<List<SessionHistoryEntity>>

    @Query("SELECT mode, MAX(score) as bestScore, COUNT(*) as runCount, MAX(maxCombo) as bestCombo, MAX(accuracyPercent) as bestAccuracy, MAX(qpm) as bestQpm FROM session_history GROUP BY mode")
    fun observeModeRecords(): Flow<List<ModeRecordSummary>>

    @Query("SELECT DISTINCT botName FROM session_history WHERE wonBotMatch = 1 AND botName IS NOT NULL")
    fun observeBeatenBotNames(): Flow<List<String>>

    @Query("SELECT epochDay, SUM(totalAnswered) as totalSolved FROM session_history WHERE epochDay >= :sinceEpochDay GROUP BY epochDay")
    fun observeDailyActivitySince(sinceEpochDay: Long): Flow<List<DailyActivityCount>>

    @Query("SELECT * FROM quest_progress")
    fun observeQuestProgress(): Flow<List<QuestProgressEntity>>

    @Query("SELECT * FROM quest_progress")
    suspend fun getAllQuestProgressOnce(): List<QuestProgressEntity>

    @Query("SELECT * FROM quest_progress WHERE nodeId = :nodeId")
    suspend fun getQuestProgressOnce(nodeId: String): QuestProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestProgress(progress: QuestProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestProgressList(progressList: List<QuestProgressEntity>)

    @Query("SELECT * FROM unlocked_rewards")
    fun observeUnlockedRewards(): Flow<List<UnlockedRewardEntity>>

    @Query("SELECT * FROM unlocked_rewards")
    suspend fun getAllUnlockedRewardsOnce(): List<UnlockedRewardEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM unlocked_rewards WHERE rewardId = :rewardId)")
    suspend fun isRewardUnlocked(rewardId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlockedReward(reward: UnlockedRewardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnlockedRewards(rewards: List<UnlockedRewardEntity>)

    @Query("SELECT * FROM claimed_chests")
    fun observeClaimedChests(): Flow<List<ClaimedChestEntity>>

    @Query("SELECT * FROM claimed_chests")
    suspend fun getAllClaimedChestsOnce(): List<ClaimedChestEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaimedChest(chest: ClaimedChestEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClaimedChests(chests: List<ClaimedChestEntity>)

    @Query("SELECT * FROM daily_missions WHERE epochDay = :periodId AND periodType = :periodType ORDER BY missionKey ASC")
    fun observeMissions(periodId: Long, periodType: String): Flow<List<DailyMissionEntity>>

    @Query("SELECT * FROM daily_missions WHERE epochDay = :periodId AND periodType = :periodType")
    suspend fun getMissionsOnce(periodId: Long, periodType: String): List<DailyMissionEntity>

    @Query("SELECT * FROM daily_missions")
    suspend fun getAllMissionsOnce(): List<DailyMissionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyMissions(missions: List<DailyMissionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyMission(mission: DailyMissionEntity)

    @Query("SELECT * FROM operation_stats")
    fun observeOperationStats(): Flow<List<OperationStatEntity>>

    @Query("SELECT * FROM operation_stats")
    suspend fun getAllOperationStatsOnce(): List<OperationStatEntity>

    @Query("SELECT * FROM operation_stats WHERE operation = :operation")
    suspend fun getOperationStatOnce(operation: String): OperationStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOperationStat(stat: OperationStatEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOperationStats(stats: List<OperationStatEntity>)

    @Query("SELECT * FROM memory_fact_mastery")
    fun observeMemoryFacts(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_fact_mastery")
    suspend fun getAllMemoryFactsOnce(): List<MemoryFactEntity>

    @Query("SELECT * FROM memory_fact_mastery WHERE factKey = :factKey")
    suspend fun getMemoryFactOnce(factKey: String): MemoryFactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemoryFact(fact: MemoryFactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemoryFacts(facts: List<MemoryFactEntity>)

    @Query("SELECT * FROM mistake_records ORDER BY mastered ASC, lastMissedMillis DESC")
    fun observeMistakes(): Flow<List<MistakeRecordEntity>>

    @Query("SELECT * FROM mistake_records")
    suspend fun getAllMistakesOnce(): List<MistakeRecordEntity>

    @Query("SELECT * FROM mistake_records WHERE expression = :expression")
    suspend fun getMistakeOnce(expression: String): MistakeRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistake(record: MistakeRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistakes(records: List<MistakeRecordEntity>)

    @Query("DELETE FROM mistake_records WHERE expression = :expression")
    suspend fun deleteMistake(expression: String)

    @Query("SELECT COALESCE(SUM(xpEarned), 0) FROM session_history WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay")
    fun observeWeeklyXp(startEpochDay: Long, endEpochDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(xpEarned), 0) FROM session_history WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay")
    suspend fun getWeeklyXpOnce(startEpochDay: Long, endEpochDay: Long): Int

    @Query("SELECT * FROM session_history WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY timestampMillis DESC LIMIT 80")
    suspend fun getSessionsForWeekOnce(startEpochDay: Long, endEpochDay: Long): List<SessionHistoryEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM credited_purchases WHERE tokenHash = :tokenHash)")
    suspend fun isPurchaseTokenCredited(tokenHash: String): Boolean

    @Query("SELECT * FROM credited_purchases")
    suspend fun getAllCreditedPurchasesOnce(): List<CreditedPurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCreditedPurchase(purchase: CreditedPurchaseEntity): Long

    @Transaction
    suspend fun applyVerifiedPlayPurchaseAtomically(
        purchase: CreditedPurchaseEntity,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int = 0,
        serverPurchasedGems: Int = 0
    ): Boolean {
        val insertedRowId = insertCreditedPurchase(purchase)
        if (insertedRowId == -1L) {
            return false
        }
        val p = getProfileOnce() ?: UserProfileEntity()
        val effectivePurchasedCoins = maxOf(
            p.purchasedCoinsSynced + purchase.coinsCredited,
            serverPurchasedCoins
        ).coerceAtLeast(0)
        val effectivePurchasedGems = maxOf(
            p.purchasedGemsSynced + purchase.gemsCredited,
            serverPurchasedGems
        ).coerceAtLeast(0)
        val purchasedDeltaCoins = (effectivePurchasedCoins - p.purchasedCoinsSynced)
            .coerceAtLeast(purchase.coinsCredited)
        val purchasedDeltaGems = (effectivePurchasedGems - p.purchasedGemsSynced)
            .coerceAtLeast(purchase.gemsCredited)
        upsertProfile(
            p.copy(
                purchasedCoinsSynced = effectivePurchasedCoins,
                purchasedGemsSynced = effectivePurchasedGems,
                sparkCoins = maxOf(p.sparkCoins + purchasedDeltaCoins, serverSparkCoins).coerceAtLeast(0),
                sparkGems = maxOf(p.sparkGems + purchasedDeltaGems, serverSparkGems).coerceAtLeast(0)
            )
        )
        return true
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCreditedPurchases(purchases: List<CreditedPurchaseEntity>)

    @Query("DELETE FROM credited_purchases")
    suspend fun clearAllCreditedPurchases()

    @Query("DELETE FROM user_profile")
    suspend fun clearAllProfiles()

    @Query("DELETE FROM session_history")
    suspend fun clearAllSessions()

    @Query("DELETE FROM quest_progress")
    suspend fun clearAllQuestProgress()

    @Query("DELETE FROM unlocked_rewards")
    suspend fun clearAllUnlockedRewards()

    @Query("DELETE FROM claimed_chests")
    suspend fun clearAllClaimedChests()

    @Query("DELETE FROM daily_missions")
    suspend fun clearAllDailyMissions()

    @Query("DELETE FROM operation_stats")
    suspend fun clearAllOperationStats()

    @Query("DELETE FROM memory_fact_mastery")
    suspend fun clearAllMemoryFacts()

    @Query("DELETE FROM mistake_records")
    suspend fun clearAllMistakes()

    @Transaction
    suspend fun replaceAllDataAtomically(
        profile: UserProfileEntity,
        sessions: List<SessionHistoryEntity>,
        questProgress: List<QuestProgressEntity>,
        unlockedRewards: List<UnlockedRewardEntity>,
        claimedChests: List<ClaimedChestEntity>,
        dailyMissions: List<DailyMissionEntity>,
        operationStats: List<OperationStatEntity>,
        memoryFacts: List<MemoryFactEntity>,
        mistakes: List<MistakeRecordEntity>,
        creditedPurchases: List<CreditedPurchaseEntity> = emptyList()
    ) {
        clearAllProfiles()
        clearAllSessions()
        clearAllQuestProgress()
        clearAllUnlockedRewards()
        clearAllClaimedChests()
        clearAllDailyMissions()
        clearAllOperationStats()
        clearAllMemoryFacts()
        clearAllMistakes()
        clearAllCreditedPurchases()

        upsertProfile(profile)
        if (sessions.isNotEmpty()) insertSessions(sessions)
        if (questProgress.isNotEmpty()) upsertQuestProgressList(questProgress)
        if (unlockedRewards.isNotEmpty()) insertUnlockedRewards(unlockedRewards)
        if (claimedChests.isNotEmpty()) insertClaimedChests(claimedChests)
        if (dailyMissions.isNotEmpty()) upsertDailyMissions(dailyMissions)
        if (operationStats.isNotEmpty()) upsertOperationStats(operationStats)
        if (memoryFacts.isNotEmpty()) upsertMemoryFacts(memoryFacts)
        if (mistakes.isNotEmpty()) upsertMistakes(mistakes)
        if (creditedPurchases.isNotEmpty()) insertCreditedPurchases(creditedPurchases)
    }
}
