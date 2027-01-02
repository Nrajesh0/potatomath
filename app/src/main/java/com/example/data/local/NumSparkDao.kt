package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PracticeDay(
    val epochDay: Long,
    val answered: Long,
    val correct: Long,
    val runs: Long,
    val paceSum: Double
)

// Negative sentinel represents the single claim, separate from calendar days.
private const val FREYA_HISTORY = """SELECT DISTINCT CASE WHEN sourceType = 'FREYA_STREAK' THEN -1 ELSE epochDay END AS day
    FROM currency_events WHERE direction = 'EARN' AND syncStatus IN ('PENDING','ACCEPTED')
    AND (sourceType = 'FREYA_STREAK' OR (sourceType = 'STREAK_DAY' AND metadataJson LIKE '%"practice":1%'))
    ORDER BY day DESC"""

@Dao
interface NumSparkDao {
    @Query(FREYA_HISTORY)
    fun observeFreyaHistory(): Flow<List<Long>>

    @Query(FREYA_HISTORY)
    suspend fun freyaHistory(): List<Long>

    @Query("""
        SELECT epochDay, SUM(totalAnswered) AS answered, SUM(correctCount) AS correct,
               COUNT(*) AS runs, SUM(qpm) AS paceSum
        FROM session_history
        WHERE epochDay BETWEEN :firstDay AND :lastDay AND totalAnswered > 0
        GROUP BY epochDay ORDER BY epochDay
    """)
    fun observePracticeDays(firstDay: Long, lastDay: Long): Flow<List<PracticeDay>>


    // Save selection needs existence only. Keep the full fingerprint for a reviewed replacement.
    @Query("""SELECT EXISTS(SELECT 1 FROM session_history)
        OR EXISTS(SELECT 1 FROM mistake_records)
        OR EXISTS(SELECT 1 FROM credited_purchases)
        OR EXISTS(SELECT 1 FROM currency_events)
        OR EXISTS(SELECT 1 FROM claimed_reward_keys WHERE claimKey != :privateGuest)
        OR EXISTS(SELECT 1 FROM daily_missions WHERE claimed = 1 OR currentCount > 0)
        OR EXISTS(SELECT 1 FROM operation_stats)
        OR EXISTS(SELECT 1 FROM memory_fact_mastery)
        OR EXISTS(SELECT 1 FROM quest_progress)
        OR EXISTS(SELECT 1 FROM claimed_chests)
        OR EXISTS(SELECT 1 FROM unlocked_rewards WHERE rewardId NOT IN
            ('mascot_pip','title_spark','theme_default','hat_none','color_default','fx_none'))""")
    suspend fun hasProgressRecords(privateGuest: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM currency_events WHERE syncStatus = 'PENDING')")
    suspend fun hasPendingCurrencyEvents(): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM currency_events WHERE sourceType = 'TESTER_COINS')")
    suspend fun hasTesterEvents(): Boolean

    @Query("SELECT * FROM currency_events WHERE eventId IN (:ids)")
    suspend fun currencyEventsByIds(ids: List<String>): List<CurrencyChangeEventEntity>

    // Called inside the wallet transaction. Keep each query below older SQLite bind limits.
    suspend fun affectedCurrencyEvents(ids: Set<String>): List<CurrencyChangeEventEntity> =
        ids.chunked(800).flatMap { currencyEventsByIds(it) }

    @Query("SELECT COUNT(*) FROM mistake_records WHERE mastered = 0 AND missCount > 0")
    fun observeActiveMistakeCount(): Flow<Int>

    // Keep in sync with MemoryCatalog.classifyMastery. Compare ratios without rounding.
    @Query("""SELECT COUNT(*) FROM memory_fact_mastery WHERE attempts > 0
        AND correct * 100 >= attempts * 65 AND streak >= 2 AND avgResponseMs BETWEEN 1 AND 1750""")
    fun observeInstantFactCount(): Flow<Int>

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

    @Query("SELECT * FROM session_history WHERE id > :lastId ORDER BY timestampMillis DESC")
    suspend fun sessionsAfterId(lastId: Long): List<SessionHistoryEntity>

    @Query("SELECT * FROM session_history ORDER BY timestampMillis DESC LIMIT 60")
    fun observeRecentSessions(): Flow<List<SessionHistoryEntity>>

    @Query("SELECT mode, MAX(score) as bestScore, COUNT(*) as runCount, MAX(maxCombo) as bestCombo, MAX(accuracyPercent) as bestAccuracy, MAX(qpm) as bestQpm, SUM(CASE WHEN wonBotMatch = 1 THEN 1 ELSE 0 END) as wonCount FROM session_history GROUP BY mode")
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
    suspend fun insertMissingRewards(rewards: List<UnlockedRewardEntity>)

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

    @Query("SELECT EXISTS(SELECT 1 FROM credited_purchases WHERE tokenHash = :tokenHash AND purchaseState = 'VERIFIED')")
    suspend fun isPurchaseTokenCredited(tokenHash: String): Boolean

    @Query("SELECT * FROM credited_purchases WHERE tokenHash = :tokenHash")
    suspend fun getCreditedPurchaseOnce(tokenHash: String): CreditedPurchaseEntity?

    @Query("SELECT * FROM credited_purchases")
    suspend fun getAllCreditedPurchasesOnce(): List<CreditedPurchaseEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM credited_purchases)")
    suspend fun hasCreditedPurchases(): Boolean

    @Query("SELECT * FROM credited_purchases WHERE purchaseState IN ('CHECKING', 'PENDING')")
    suspend fun unsettledPurchases(): List<CreditedPurchaseEntity>

    @Query("SELECT tokenHash FROM credited_purchases WHERE purchaseState = 'REFUNDED'")
    suspend fun refundedPurchaseHashes(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCreditedPurchase(purchase: CreditedPurchaseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCreditedPurchase(purchase: CreditedPurchaseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCreditedPurchases(purchases: List<CreditedPurchaseEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM currency_events WHERE sourceType = 'MISTAKE_MASTERY' AND sourceId = :expression)")
    suspend fun hasMasteryReward(expression: String): Boolean

    @Query("SELECT * FROM currency_events ORDER BY createdAtMillis ASC")
    fun observeCurrencyEvents(): Flow<List<CurrencyChangeEventEntity>>

    @Query("SELECT * FROM currency_events ORDER BY createdAtMillis ASC")
    suspend fun getAllCurrencyEventsOnce(): List<CurrencyChangeEventEntity>

    @Query("SELECT * FROM currency_events WHERE syncStatus = 'ACCEPTED' AND direction IN ('EARN','SPEND') ORDER BY createdAtMillis DESC, eventId DESC LIMIT 20")
    suspend fun recentSettledCurrency(): List<CurrencyChangeEventEntity>

    @Query("SELECT eventId FROM currency_events WHERE sourceType = 'RIVALS_REWARD'")
    suspend fun appliedRivalEventIds(): List<String>

    @Query("SELECT eventId FROM currency_events WHERE sourceType = 'INBOX_GIFT' AND syncStatus = 'ACCEPTED'")
    suspend fun appliedGiftIds(): List<String>

    @Query("SELECT * FROM currency_events WHERE syncStatus = 'PENDING' ORDER BY createdAtMillis ASC")
    suspend fun getPendingCurrencyEventsOnce(): List<CurrencyChangeEventEntity>

    @Query("""SELECT COUNT(*) FROM currency_events WHERE syncStatus = 'PENDING'
        AND direction = 'EARN' AND metadataJson LIKE '%"leagueTicket":"%'""")
    fun observePendingLeagueEvents(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCurrencyEvent(event: CurrencyChangeEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCurrencyEvents(events: List<CurrencyChangeEventEntity>)

    @Query("DELETE FROM currency_events WHERE eventId = :eventId")
    suspend fun deleteCurrencyEvent(eventId: String)

    @Query("DELETE FROM currency_events")
    suspend fun clearAllCurrencyEvents()

    @Query("SELECT * FROM claimed_reward_keys")
    suspend fun getAllClaimedRewardKeysOnce(): List<ClaimedRewardKeyEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM claimed_reward_keys WHERE claimKey = :claimKey)")
    suspend fun isRewardKeyClaimed(claimKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaimedRewardKey(entry: ClaimedRewardKeyEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaimedRewardKeys(entries: List<ClaimedRewardKeyEntity>)

    @Query("DELETE FROM claimed_reward_keys")
    suspend fun clearAllClaimedRewardKeys()

    @Query("DELETE FROM unlocked_rewards WHERE rewardId = :rewardId")
    suspend fun deleteUnlockedReward(rewardId: String)

    suspend fun upsertLocalProfileMutation(profile: UserProfileEntity) {
        upsertProfile(profile.copy(localRevision = profile.localRevision + 1L))
    }

    @Transaction
    suspend fun recordPendingPlayPurchaseAtomically(
        tokenHash: String,
        productId: String,
        nowMillis: Long = System.currentTimeMillis(),
        checking: Boolean = false,
        expectedOwnerUid: String? = null
    ) {
        check(expectedOwnerUid == null || getProfileOnce()?.ownerUid == expectedOwnerUid) {
            "The active save changed. Retry Google Play on the original account."
        }
        if (tokenHash.isBlank()) return
        val existing = getCreditedPurchaseOnce(tokenHash)
        if (checking && existing?.purchaseState == "PENDING") {
            upsertCreditedPurchase(existing.copy(purchaseState = "CHECKING"))
        } else if (existing == null) {
            insertCreditedPurchase(
                CreditedPurchaseEntity(
                    tokenHash = tokenHash,
                    productId = productId,
                    coinsCredited = 0,
                    gemsCredited = 0,
                    creditedAtMillis = nowMillis,
                    purchaseState = if (checking) "CHECKING" else "PENDING"
                )
            )
        }
    }

    @Transaction
    suspend fun applyVerifiedPlayPurchaseAtomically(
        purchase: CreditedPurchaseEntity,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        expectedOwnerUid: String? = null
    ): Boolean {
        check(expectedOwnerUid == null || getProfileOnce()?.ownerUid == expectedOwnerUid) {
            "The active save changed. Retry Google Play on the original account."
        }
        val existing = getCreditedPurchaseOnce(purchase.tokenHash)
        check(existing == null || existing.productId == purchase.productId || existing.purchaseState == "REFUNDED")
        if (existing != null && existing.purchaseState !in setOf("PENDING", "CHECKING")) {
            return false
        }
        val now = System.currentTimeMillis()
        upsertCreditedPurchase(
            purchase.copy(
                purchaseState = "VERIFIED",
                verifiedAtMillis = if (purchase.verifiedAtMillis > 0L) purchase.verifiedAtMillis else now
            )
        )
        // Local receipt history can be incomplete or awaiting a refund update.
        val effectivePurchasedCoins = serverPurchasedCoins.coerceAtLeast(0)
        val effectivePurchasedGems = serverPurchasedGems.coerceAtLeast(0)

        val p = getProfileOnce() ?: UserProfileEntity()
        val impliedEarnedCoins = if (
            p.earnedCoins == 0 && p.spentCoins == 0 && p.purchasedCoinsSynced == 0 && p.sparkCoins > 100
        ) {
            p.sparkCoins - 100
        } else {
            p.earnedCoins
        }
        val impliedEarnedGems = if (
            p.earnedGems == 0 && p.spentGems == 0 && p.purchasedGemsSynced == 0 && p.sparkGems > 0
        ) {
            p.sparkGems
        } else {
            p.earnedGems
        }

        // A pre-ledger save can have spent some of its original starter coins.
        val effectiveSpent = if (p.earnedCoins == 0 && p.spentCoins == 0 && p.purchasedCoinsSynced == 0)
            (100 - p.sparkCoins).coerceIn(0, 100) else p.spentCoins
        val walletCoins = (100 + effectivePurchasedCoins + impliedEarnedCoins - effectiveSpent).coerceAtLeast(0)
        val walletGems = (effectivePurchasedGems + impliedEarnedGems - p.spentGems).coerceAtLeast(0)
        // Play verification does not include spends still waiting for wallet sync.
        val pendingSpends = getPendingCurrencyEventsOnce().filter { it.direction == "SPEND" }
        val nextCoins = if (effectiveSpent > p.spentCoins) walletCoins else maxOf(walletCoins, serverSparkCoins - pendingSpends.sumOf { it.coinsDelta })
        val nextGems = maxOf(walletGems, serverSparkGems - pendingSpends.sumOf { it.gemsDelta })

        upsertProfile(
            p.copy(
                purchasedCoinsSynced = effectivePurchasedCoins,
                purchasedGemsSynced = effectivePurchasedGems,
                earnedCoins = impliedEarnedCoins,
                spentCoins = effectiveSpent,
                earnedGems = impliedEarnedGems,
                sparkCoins = nextCoins,
                sparkGems = nextGems,
                localRevision = p.localRevision + 1L
            )
        )
        return true
    }

    @Transaction
    suspend fun applyRefundedPlayPurchaseAtomically(
        tokenHash: String,
        productId: String,
        nowMillis: Long = System.currentTimeMillis(),
        expectedOwnerUid: String? = null
    ): Boolean {
        check(expectedOwnerUid == null || getProfileOnce()?.ownerUid == expectedOwnerUid) {
            "The active save changed. Retry Google Play on the original account."
        }
        val existing = getCreditedPurchaseOnce(tokenHash)
        if (existing != null && existing.purchaseState == "REFUNDED") {
            return false
        }
        val refundedRow = (existing ?: CreditedPurchaseEntity(
            tokenHash = tokenHash,
            productId = productId,
            coinsCredited = 0,
            gemsCredited = 0,
            creditedAtMillis = nowMillis
        )).copy(
            purchaseState = "REFUNDED",
            refundedAtMillis = nowMillis
        )
        upsertCreditedPurchase(refundedRow)

        // Restores include account totals, but may have no local receipts for other devices.
        val p = getProfileOnce() ?: return true
        if (existing?.purchaseState != "VERIFIED") return true
        val verifiedCoins = (p.purchasedCoinsSynced - existing.coinsCredited).coerceAtLeast(0)
        val verifiedGems = (p.purchasedGemsSynced - existing.gemsCredited).coerceAtLeast(0)
        val rawCoins = 100 + verifiedCoins + p.earnedCoins - p.spentCoins
        val rawGems = verifiedGems + p.earnedGems - p.spentGems
        val deficitCoins = (-rawCoins).coerceAtLeast(0)
        val deficitGems = (-rawGems).coerceAtLeast(0)
        upsertProfile(
            p.copy(
                purchasedCoinsSynced = verifiedCoins,
                purchasedGemsSynced = verifiedGems,
                sparkCoins = rawCoins.coerceAtLeast(0),
                sparkGems = rawGems.coerceAtLeast(0),
                heldCoins = p.heldCoins + minOf(deficitCoins, existing.coinsCredited),
                heldGems = p.heldGems + minOf(deficitGems, existing.gemsCredited),
                heldReason = if (deficitCoins > 0 || deficitGems > 0) {
                    "A refunded Google Play purchase exceeded your remaining balance."
                } else {
                    p.heldReason
                },
                localRevision = p.localRevision + 1L
            )
        )
        return true
    }

    @Transaction
    suspend fun reconcileServerWalletAtomically(
        expectedRevision: Long,
        acceptedEventIds: Set<String>,
        heldEventIds: Set<String>,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        serverEarnedCoins: Int,
        serverSpentCoins: Int,
        serverEarnedGems: Int,
        serverSpentGems: Int,
        serverHeldCoins: Int,
        serverHeldGems: Int,
        serverHeldReason: String,
        hasOverspendConflict: Boolean,
        refundedHashes: List<String> = emptyList(),
        partialAdjustments: List<CreditedPurchaseEntity> = emptyList(),
        recoveredOrders: List<CreditedPurchaseEntity> = emptyList(),
        resolvedRewardIds: Set<String> = emptySet(),
        duplicateEventIds: Set<String> = emptySet(),
        expectedOwnerUid: String? = null
    ): Boolean {
        val initialProfile = getProfileOnce() ?: return false
        check(expectedOwnerUid == null || initialProfile.ownerUid == expectedOwnerUid)
        val hadNoConcurrentLocalEdit = initialProfile.localRevision == expectedRevision
        refundedHashes.forEach { applyRefundedPlayPurchaseAtomically(it, "") }
        recoveredOrders.forEach { row ->
            val old = getCreditedPurchaseOnce(row.tokenHash)
            if (old?.purchaseState in setOf("CHECKING", "PENDING") && old?.productId == row.productId &&
                row.purchaseState == "VERIFIED") upsertCreditedPurchase(row)
        }
        partialAdjustments.forEach { row ->
            val old = getCreditedPurchaseOnce(row.tokenHash)
            if (old?.purchaseState == "VERIFIED" && old.productId == row.productId) {
                upsertCreditedPurchase(old.copy(
                    coinsCredited = minOf(old.coinsCredited, row.coinsCredited),
                    gemsCredited = minOf(old.gemsCredited, row.gemsCredited)
                ))
            }
        }
        val allEvents = affectedCurrencyEvents(acceptedEventIds + heldEventIds + resolvedRewardIds)
        val updatedEvents = mutableListOf<CurrencyChangeEventEntity>()
        allEvents.forEach { ev ->
            when {
                ev.eventId in duplicateEventIds && (ev.eventId in acceptedEventIds ||
                    (ev.syncStatus == "HELD" && ev.eventId in resolvedRewardIds)) ->
                    updatedEvents.add(ev.copy(syncStatus = "DUPLICATE_IGNORED", coinsDelta = 0, gemsDelta = 0))
                ev.syncStatus == "HELD" && ev.eventId in resolvedRewardIds && ev.direction == "EARN" ->
                    updatedEvents.add(ev.copy(syncStatus = "ACCEPTED"))
                ev.eventId in acceptedEventIds && ev.syncStatus != "ACCEPTED" ->
                    updatedEvents.add(ev.copy(syncStatus = "ACCEPTED"))
                ev.eventId in heldEventIds && ev.syncStatus != "HELD" ->
                    updatedEvents.add(ev.copy(syncStatus = "HELD"))
            }
        }
        if (updatedEvents.isNotEmpty()) {
            upsertCurrencyEvents(updatedEvents)
        }

        val p = getProfileOnce() ?: return false
        val concurrentPending = getPendingCurrencyEventsOnce().filter {
            it.eventId !in acceptedEventIds && it.eventId !in heldEventIds
        }
        val concurrentEarnCoins = concurrentPending.filter { it.direction == "EARN" }.sumOf { it.coinsDelta.coerceAtLeast(0) }
        val concurrentSpendCoins = concurrentPending.filter { it.direction == "SPEND" }.sumOf { it.coinsDelta.coerceAtLeast(0) }
        val concurrentEarnGems = concurrentPending.filter { it.direction == "EARN" }.sumOf { it.gemsDelta.coerceAtLeast(0) }
        val concurrentSpendGems = concurrentPending.filter { it.direction == "SPEND" }.sumOf { it.gemsDelta.coerceAtLeast(0) }

        val nextPurchasedCoins = serverPurchasedCoins.coerceAtLeast(0)
        val nextPurchasedGems = serverPurchasedGems.coerceAtLeast(0)
        val nextEarnedCoins = (serverEarnedCoins + concurrentEarnCoins).coerceAtLeast(0)
        val nextSpentCoins = (serverSpentCoins + concurrentSpendCoins).coerceAtLeast(0)
        val nextEarnedGems = (serverEarnedGems + concurrentEarnGems).coerceAtLeast(0)
        val nextSpentGems = (serverSpentGems + concurrentSpendGems).coerceAtLeast(0)

        val nextCoins = if (hadNoConcurrentLocalEdit && concurrentPending.isEmpty()) {
            serverSparkCoins.coerceAtLeast(0)
        } else {
            (100 + nextPurchasedCoins + nextEarnedCoins - nextSpentCoins).coerceAtLeast(0)
        }
        val nextGems = if (hadNoConcurrentLocalEdit && concurrentPending.isEmpty()) {
            serverSparkGems.coerceAtLeast(0)
        } else {
            (nextPurchasedGems + nextEarnedGems - nextSpentGems).coerceAtLeast(0)
        }

        val updated = p.copy(
            purchasedCoinsSynced = nextPurchasedCoins,
            purchasedGemsSynced = nextPurchasedGems,
            earnedCoins = nextEarnedCoins,
            spentCoins = nextSpentCoins,
            earnedGems = nextEarnedGems,
            spentGems = nextSpentGems,
            sparkCoins = nextCoins,
            sparkGems = nextGems,
            heldCoins = serverHeldCoins.coerceAtLeast(0),
            heldGems = serverHeldGems.coerceAtLeast(0),
            heldReason = serverHeldReason,
            pendingSpendConflict = hasOverspendConflict
        )
        if (updated != p) {
            upsertProfile(updated)
        }
        return hadNoConcurrentLocalEdit
    }

    @Transaction
    suspend fun rollbackSpentEventsAtomically(
        revertedEventIds: Set<String>,
        revokedRewardIds: Set<String>,
        streakFreezeRefundCount: Int,
        prestigeStarRefundCount: Int,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        serverEarnedCoins: Int,
        serverSpentCoins: Int,
        serverEarnedGems: Int,
        serverSpentGems: Int,
        stillConflicted: Boolean = false,
        serverHeldCoins: Int? = null,
        serverHeldGems: Int? = null,
        serverHeldReason: String? = null,
        expectedOwnerUid: String? = null
    ) {
        val p = getProfileOnce() ?: UserProfileEntity()
        check(expectedOwnerUid == null || p.ownerUid == expectedOwnerUid)
        val reverted = affectedCurrencyEvents(revertedEventIds.toSet()).map { it.copy(syncStatus = "REVERTED") }
        if (reverted.isNotEmpty()) {
            upsertCurrencyEvents(reverted)
        }
        revokedRewardIds.forEach { rewardId ->
            deleteUnlockedReward(rewardId)
        }
        val remainingPending = getPendingCurrencyEventsOnce()
        val pendingEarnCoins = remainingPending.filter { it.direction == "EARN" }.sumOf { it.coinsDelta.coerceAtLeast(0) }
        val pendingSpendCoins = remainingPending.filter { it.direction == "SPEND" }.sumOf { it.coinsDelta.coerceAtLeast(0) }
        val pendingEarnGems = remainingPending.filter { it.direction == "EARN" }.sumOf { it.gemsDelta.coerceAtLeast(0) }
        val pendingSpendGems = remainingPending.filter { it.direction == "SPEND" }.sumOf { it.gemsDelta.coerceAtLeast(0) }

        val finalEarnedCoins = (serverEarnedCoins + pendingEarnCoins).coerceAtLeast(0)
        val finalSpentCoins = (serverSpentCoins + pendingSpendCoins).coerceAtLeast(0)
        val finalEarnedGems = (serverEarnedGems + pendingEarnGems).coerceAtLeast(0)
        val finalSpentGems = (serverSpentGems + pendingSpendGems).coerceAtLeast(0)
        val nextCoins = if (remainingPending.isEmpty()) serverSparkCoins.coerceAtLeast(0) else (100 + serverPurchasedCoins + finalEarnedCoins - finalSpentCoins).coerceAtLeast(0)
        val nextGems = if (remainingPending.isEmpty()) serverSparkGems.coerceAtLeast(0) else (serverPurchasedGems + finalEarnedGems - finalSpentGems).coerceAtLeast(0)

        upsertProfile(
            p.copy(
                purchasedCoinsSynced = serverPurchasedCoins.coerceAtLeast(0),
                purchasedGemsSynced = serverPurchasedGems.coerceAtLeast(0),
                earnedCoins = finalEarnedCoins,
                spentCoins = finalSpentCoins,
                earnedGems = finalEarnedGems,
                spentGems = finalSpentGems,
                sparkCoins = nextCoins,
                sparkGems = nextGems,
                streakFreezes = (p.streakFreezes - streakFreezeRefundCount).coerceAtLeast(0),
                prestigeStars = (p.prestigeStars - prestigeStarRefundCount).coerceAtLeast(0),
                equippedMascotId = if (p.equippedMascotId in revokedRewardIds) "mascot_pip" else p.equippedMascotId,
                equippedHatId = if (p.equippedHatId in revokedRewardIds) "hat_none" else p.equippedHatId,
                equippedColorId = if (p.equippedColorId in revokedRewardIds) "color_default" else p.equippedColorId,
                equippedFxId = if (p.equippedFxId in revokedRewardIds) "fx_none" else p.equippedFxId,
                equippedThemeId = if (p.equippedThemeId in revokedRewardIds) "theme_default" else p.equippedThemeId,
                equippedTitleId = if (p.equippedTitleId in revokedRewardIds) "title_spark" else p.equippedTitleId,
                pendingSpendConflict = stillConflicted,
                heldCoins = serverHeldCoins ?: p.heldCoins,
                heldGems = serverHeldGems ?: p.heldGems,
                heldReason = serverHeldReason ?: p.heldReason,
                localRevision = p.localRevision + 1L
            )
        )
    }

    @Transaction
    suspend fun resetForAccountSwitchAtomically(newOwnerUid: String) {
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
        clearAllCurrencyEvents()
        clearAllClaimedRewardKeys()

        upsertProfile(UserProfileEntity(ownerUid = newOwnerUid))
        insertUnlockedRewards(
            listOf(
                UnlockedRewardEntity("mascot_pip"),
                UnlockedRewardEntity("title_spark"),
                UnlockedRewardEntity("hat_none"),
                UnlockedRewardEntity("color_default"),
                UnlockedRewardEntity("fx_none"),
                UnlockedRewardEntity("theme_default")
            )
        )
    }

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
        creditedPurchases: List<CreditedPurchaseEntity> = emptyList(),
        currencyEvents: List<CurrencyChangeEventEntity> = emptyList(),
        claimedRewardKeys: List<ClaimedRewardKeyEntity> = emptyList(),
        expectedProfile: UserProfileEntity = profile
    ): Boolean {
        if ((getProfileOnce() ?: UserProfileEntity()) != expectedProfile) return false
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
        clearAllCurrencyEvents()
        clearAllClaimedRewardKeys()

        upsertProfile(profile.copy(localRevision = profile.localRevision + 1L))
        if (sessions.isNotEmpty()) insertSessions(sessions)
        if (questProgress.isNotEmpty()) upsertQuestProgressList(questProgress)
        if (unlockedRewards.isNotEmpty()) insertUnlockedRewards(unlockedRewards)
        if (claimedChests.isNotEmpty()) insertClaimedChests(claimedChests)
        if (dailyMissions.isNotEmpty()) upsertDailyMissions(dailyMissions)
        if (operationStats.isNotEmpty()) upsertOperationStats(operationStats)
        if (memoryFacts.isNotEmpty()) upsertMemoryFacts(memoryFacts)
        if (mistakes.isNotEmpty()) upsertMistakes(mistakes)
        if (creditedPurchases.isNotEmpty()) insertCreditedPurchases(creditedPurchases)
        if (currencyEvents.isNotEmpty()) upsertCurrencyEvents(currencyEvents)
        if (claimedRewardKeys.isNotEmpty()) insertClaimedRewardKeys(claimedRewardKeys)
        return true
    }

    /**
     * Converts a permanently deleted cloud account's local profile into an unlinked offline profile
     * while keeping all user learning progress, companions, streaks, quests, and balances intact.
     */
    @Transaction
    suspend fun detachDeletedCloudProfileLocally() {
        val current = getProfileOnce() ?: return
        clearAllCreditedPurchases()
        val detachedEvents = detachCurrencyEventsForOffline(getAllCurrencyEventsOnce())
        clearAllCurrencyEvents()
        if (detachedEvents.isNotEmpty()) {
            upsertCurrencyEvents(detachedEvents)
        }
        upsertProfile(
            current.copy(
                ownerUid = "",
                heldCoins = 0,
                heldGems = 0,
                heldReason = "",
                pendingSpendConflict = false,
                purchasedCoinsSynced = 0,
                purchasedGemsSynced = 0,
                localRevision = current.localRevision + 1L
            )
        )
    }
}

/**
 * Prepares historical currency events from a deleted cloud account so that if the user later
 * links a new cloud account, legitimately earned events replay cleanly without triggering an
 * overspend conflict from previously consumed Play purchases.
 */
internal fun detachCurrencyEventsForOffline(
    events: List<CurrencyChangeEventEntity>
): List<CurrencyChangeEventEntity> {
    val active = events
        .filter { it.syncStatus == "ACCEPTED" || it.syncStatus == "PENDING" }
        .sortedBy { it.createdAtMillis }

    val earnEvents = active.filter {
        it.direction == "EARN" && it.sourceType != "LEGACY_SPEND"
    }
    var availableCoins = 100 + earnEvents.sumOf { it.coinsDelta.coerceAtLeast(0) }
    var availableGems = earnEvents.sumOf { it.gemsDelta.coerceAtLeast(0) }

    val kept = ArrayList<CurrencyChangeEventEntity>(active.size)
    for (event in active) {
        if (event.direction == "EARN") {
            if (event.sourceType != "LEGACY_SPEND") {
                kept.add(event.copy(syncStatus = "PENDING"))
            }
        } else if (event.direction == "SPEND" && event.sourceType != "LEGACY_SPEND") {
            val c = event.coinsDelta.coerceAtLeast(0)
            val g = event.gemsDelta.coerceAtLeast(0)
            if (c <= availableCoins && g <= availableGems) {
                availableCoins -= c
                availableGems -= g
                kept.add(event.copy(syncStatus = "PENDING"))
            }
        }
    }
    return kept
}
