package com.example

import com.example.data.local.ClaimedChestEntity
import com.example.data.local.ClaimedRewardKeyEntity
import com.example.data.local.CreditedPurchaseEntity
import com.example.data.local.CurrencyChangeEventEntity
import com.example.data.local.DailyActivityCount
import com.example.data.local.DailyMissionEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.ModeRecordSummary
import com.example.data.local.NumSparkDao
import com.example.data.local.OperationStatEntity
import com.example.data.local.detachCurrencyEventsForOffline
import com.example.data.local.QuestProgressEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UnlockedRewardEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.Difficulty
import com.example.data.model.GameCatalog
import com.example.data.model.MemoryCatalog
import com.example.data.model.MemoryDeckType
import com.example.data.model.GameMode
import com.example.data.model.OperationType
import com.example.data.model.QuestCampaignCatalog
import com.example.data.model.QuestNode
import com.example.data.model.QuestRuleType
import com.example.data.model.RewardCategory
import com.example.billing.BillingUiState
import com.example.billing.StorePackCatalog
import com.example.billing.StoreProductOffer
import com.example.billing.buildOfferDiscountDisplay
import com.example.cloud.RemoteFeatureFlags
import com.example.cloud.forRelease
import com.example.cloud.UserCloudBackup
import com.example.cloud.isSameProgressSnapshot
import com.example.cloud.isValidEmailFormat
import com.example.cloud.prioritizeClaimedChests
import com.example.data.repository.NumSparkRepository
import com.example.data.repository.RedeemCodeResult
import com.example.domain.MathExpressionEvaluator
import com.example.util.formatCompactCurrency
import com.example.util.formatExactCurrency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Fast, offline-safe JVM unit tests for [NumSparkRepository], covering streaks,
 * automatic Streak Freeze consumption, coin purchases & balance guards, promo codes,
 * settings theme overrides, and Quest star grading + 3-fail adaptive assist.
 */
class NumSparkRepositoryTest {
    private val developerPackage = BuildConfig.APPLICATION_ID == "com.byrj.potato.dev"

    private lateinit var dao: FakeNumSparkDao
    private lateinit var repo: NumSparkRepository

    @Before
    fun setUp() {
        GameCatalog.resetHiddenEventOverridesForTesting()
        dao = FakeNumSparkDao()
        repo = NumSparkRepository(dao)
    }


    // -------------------------------------------------------------------------
    // 1. Streaks & Automatic Streak Freeze Protection
    // -------------------------------------------------------------------------

    @Test
    fun repeatInitializationAvoidsRedundantRewardWrites() = runBlocking {
        repo.ensureInitialized()
        dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.FROST_QUEEN_MASCOT_ID))
        repo.ensureInitialized()
        val expected = dao.getAllUnlockedRewardsOnce()
        assertTrue(expected.map { it.rewardId }.containsAll(GameCatalog.frostGiftThemeIds))
        dao.rewardInsertAttempts = 0
        repeat(5) { repo.ensureInitialized() }
        assertEquals(expected, dao.getAllUnlockedRewardsOnce())
        assertEquals(0, dao.rewardInsertAttempts)
    }

    @Test
    fun initializationReadsOwnershipOnceWithoutIndividualRewardQueries() = runBlocking {
        repo.ensureInitialized()
        dao.rewardQueries = 0
        repo.ensureInitialized()
        assertEquals(1, dao.rewardQueries)
    }

    @Test
    fun trainingRejectsMissingOrExcessiveEvidenceAndCapsWarmup() = runBlocking {
        repo.ensureInitialized()
        val before = dao.currentProfile()
        assertFalse(repo.grantTrainingBonus(10, 50, 0))
        assertFalse(repo.grantTrainingBonus(10, 50, 601))
        assertEquals(before, dao.currentProfile())
        assertEquals(220, GameCatalog.trainingCoins(1200, 600, false))
        assertEquals(81, GameCatalog.trainingCoins(900, 1, true))
        assertEquals(50, GameCatalog.trainingCoins(900, 1, false))
    }

    @Test
    fun levelBannerUsesActualRewardsAcrossMultipleLevelsAndStopsAtWorkerLimit() = runBlocking {
        repo.ensureInitialized()
        suspend fun run() = repo.recordCompletedSession(
            GameMode.SPEED_DRILL, Difficulty.EXPERT, 120, 120, 70, 0, 2000, 70, 4, emptyList()
        )
        val result = run()
        assertTrue(result.newLevel >= 5)
        assertEquals((result.newLevel - 1) * 50, result.levelCoins)
        assertEquals(10, result.levelGems)
        val xp = (1..1000).sumOf { GameCatalog.xpForLevel(it) } - 1
        dao.upsertProfile(dao.currentProfile().copy(xp = xp, level = 1000))
        val high = run()
        assertEquals(1001, high.newLevel)
        assertEquals(0, high.levelCoins)
        assertTrue(repo.pendingCurrencyEvents().none { it.sourceType == "LEVEL_UP" && it.sourceId == "1001" })
    }

    @Test
    fun fullFreezeInventoryDoesNotAdvertiseAnotherFreeze() = runBlocking {
        repo.ensureInitialized()
        dao.upsertProfile(dao.currentProfile().copy(currentStreak = 29, bestStreak = 29,
            lastPlayedEpochDay = repo.currentEpochDay() - 1, claimedStreakMilestones = "14",
            streakFreezes = GameCatalog.STREAK_FREEZE_MAX))
        val result = repo.recordCompletedSession(GameMode.SPEED_DRILL, Difficulty.EASY, 60, 60, 1, 0, 10, 1, 1, emptyList())
        assertFalse(result.dailyStreakRewardLabel.orEmpty().contains("Freeze"))
        assertEquals(GameCatalog.STREAK_FREEZE_MAX, dao.currentProfile().streakFreezes)
        assertEquals(45, result.gemsEarned)
    }

    @Test
    fun allActiveChaptersCanReachTheirChestAndNextChapter() {
        val stars = mutableMapOf<String, Int>()
        for (chest in GameCatalog.activeChapterChests.sortedBy { it.chapter }) {
            val stages = GameCatalog.activeQuestNodes.filter { it.chapter == chest.chapter }
            assertTrue(stages.isNotEmpty())
            for (node in stages) {
                assertTrue(node.id, QuestCampaignCatalog.isNodeUnlocked(node, stars))
                stars[node.id] = 3
            }
            assertTrue(QuestCampaignCatalog.starsEarnedInChapter(chest.chapter, stars) >= chest.requiredStars)
        }
        assertEquals(GameCatalog.activeQuestNodes.size, stars.size)
    }

    @Test
    fun longTablePracticeKeepsXpAndMatchesWorkerCoinLimit() = runBlocking {
        repo.ensureInitialized()
        val count = MemoryCatalog.buildCustomTablesDrillQueue(
            MemoryCatalog.allTableBases.toSet(), emptyMap(), count = 0, includeTrivialEnds = true
        ).size
        assertEquals(240, count)
        val before = dao.currentProfile()
        repo.grantTrainingBonus(count * 3, count * 4 + 12, count, 2)
        val after = dao.currentProfile()
        val events = repo.pendingCurrencyEvents()
        assertEquals(220, events.single { it.sourceType == "TRAINING_BONUS" }.coinsDelta)
        assertEquals(before.sparkCoins + 220 + 25 + events.filter { it.sourceType == "LEVEL_UP" }.sumOf { it.coinsDelta }, after.sparkCoins)
        assertEquals(before.xp + 972, after.xp)
        assertEquals(before.totalCorrect + count, after.totalCorrect)
    }

    @Test
    fun allFractionCardsRoundToNearestHundredthAndHaveUniqueOptions() {
        for (fact in MemoryCatalog.fractionsFacts) {
            val (a, b) = fact.gridLabel.split("/").map { it.toInt() }
            val hundredths = (10000 * a + b / 2) / b
            assertEquals(fact.gridLabel, hundredths / 100.0, fact.answerDisplay.removeSuffix("%").toDouble(), 0.00001)
            assertEquals(4, (fact.distractors + fact.answerDisplay).toSet().size)
        }
    }

    @Test
    fun dueFactsBeatFreshMissesAndRecentlyPracticedFacts() {
        val now = 1000000L
        val (a, b, c) = MemoryCatalog.squaresFacts
        val missed = MemoryFactEntity(a.key, a.deck.id, attempts = 1, nextReviewAtMillis = now + 60000)
        val overdue = missed.copy(factKey = b.key, correct = 1, streak = 1, nextReviewAtMillis = now - 10)
        val oldest = overdue.copy(factKey = c.key, nextReviewAtMillis = now - 10000)
        val records = listOf(missed, overdue, oldest).associateBy { it.factKey }
        fun next(time: Long) = MemoryCatalog.buildDrillQueue(MemoryDeckType.SQUARES, records, 1, time).single().key
        assertEquals(c.key, next(now))
        assertEquals(a.key, next(now + 60000))
    }

    @Test
    fun warmupIncludesOverdueTablesBeyondFirstThirty() {
        val fact = MemoryCatalog.factsForTable(25, false).last()
        val record = MemoryFactEntity(fact.key, fact.deck.id, attempts = 1, nextReviewAtMillis = 100)
        val queue = MemoryCatalog.buildDrillQueue(null, mapOf(fact.key to record), 24, 101)
        assertTrue(fact in queue)
        assertTrue(queue.all { it.numericAnswer != null })
    }

    private suspend fun practiceForFreya(days: Int) {
        repo.ensureInitialized()
        val today = repo.currentEpochDay()
        for (i in days - 1 downTo 0) {
            val day = today - i
            dao.upsertCurrencyEvent(CurrencyChangeEventEntity(
                eventId = "practice_$day", direction = "EARN", sourceType = "STREAK_DAY",
                sourceId = "1", claimKey = "streak_day:$day", coinsDelta = 25, gemsDelta = 0,
                epochDay = day, createdAtMillis = System.currentTimeMillis(),
                metadataJson = "{\"practice\":1}", syncStatus = "ACCEPTED"
            ))
        }
    }

    @Test
    fun dayFifteenUnlocksAndEquipsFreyaOnceWithHerTheme() = runBlocking {
        practiceForFreya(14)
        val freya = GameCatalog.getMascotById(GameCatalog.FROST_QUEEN_MASCOT_ID)
        val before = dao.currentProfile().sparkCoins
        assertFalse(repo.buyOrEquipMascot(freya, false, claimFreyaStreak = true))
        practiceForFreya(15)
        assertTrue(repo.buyOrEquipMascot(freya, false, claimFreyaStreak = true))
        assertTrue(dao.isRewardUnlocked(freya.id))
        assertTrue(dao.isRewardUnlocked(GameCatalog.FROST_THEME_BOREALIS_ID))
        assertEquals(freya.id, dao.currentProfile().equippedMascotId)
        assertFalse(repo.claimFreyaOwnerCoins())
        assertEquals(before, dao.currentProfile().sparkCoins)
        assertEquals(1, repo.pendingCurrencyEvents().count { it.sourceType == "FREYA_STREAK" })
    }

    @Test
    fun mascotRejectionReportsActualShortfallAndDoesNotSpend() = runBlocking {
        repo.ensureInitialized()
        val freya = GameCatalog.getMascotById(GameCatalog.FROST_QUEEN_MASCOT_ID)
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = 4900))
        val before = dao.currentProfile()
        assertEquals("Not enough coins. You need 1100 more coins to unlock Freya.", repo.mascotActionError(freya, false))
        assertEquals(before, dao.currentProfile())
        assertFalse(dao.isRewardUnlocked(freya.id))
        assertFalse(repo.pendingCurrencyEvents().any { it.sourceType == "MASCOT_PURCHASE" })
    }

    @Test
    fun buyingFreyaBeforeDayFifteenPreservesOneRefundAndHerTheme() = runBlocking {
        practiceForFreya(14)
        val freya = GameCatalog.getMascotById(GameCatalog.FROST_QUEEN_MASCOT_ID)
        assertEquals(6000, freya.costCoins)
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = 5999))
        assertFalse(repo.buyOrEquipMascot(freya, false))
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = 7000))
        assertFalse(repo.buyOrEquipMascot(freya, false, claimFreyaStreak = true))
        assertTrue(repo.buyOrEquipMascot(freya, false))
        assertEquals(1000, dao.currentProfile().sparkCoins)
        assertTrue(dao.isRewardUnlocked(GameCatalog.FROST_THEME_BOREALIS_ID))
        assertFalse(repo.claimFreyaOwnerCoins())
        practiceForFreya(15)
        assertTrue(repo.claimFreyaOwnerCoins())
        assertFalse(repo.claimFreyaOwnerCoins())
        assertEquals(7000, dao.currentProfile().sparkCoins)
        assertTrue(dao.isRewardUnlocked(freya.id))
        assertTrue(dao.isRewardUnlocked(GameCatalog.FROST_THEME_BOREALIS_ID))
        assertEquals(freya.id, dao.currentProfile().equippedMascotId)
    }

    @Test
    fun freyaOwnerKeepsHerAndEquipmentAndReceivesOneCredit() = runBlocking {
        practiceForFreya(14)
        val id = GameCatalog.FROST_QUEEN_MASCOT_ID
        dao.insertUnlockedReward(UnlockedRewardEntity(id))
        val before = dao.currentProfile()
        assertFalse(repo.claimFreyaOwnerCoins())
        practiceForFreya(15)
        assertTrue(repo.claimFreyaOwnerCoins())
        assertFalse(repo.claimFreyaOwnerCoins())
        val after = dao.currentProfile()
        assertEquals(before.sparkCoins + 6000, after.sparkCoins)
        assertEquals(before.earnedCoins + 6000, after.earnedCoins)
        assertEquals(before.spentCoins, after.spentCoins)
        assertEquals(before.equippedMascotId, after.equippedMascotId)
        assertTrue(dao.isRewardUnlocked(id))
        assertTrue(dao.isRewardUnlocked(GameCatalog.FROST_THEME_BOREALIS_ID))
    }

    @Test
    fun attemptedPracticeCountsOnceAndGapsResetOnlyUnfinishedProgress() = runBlocking {
        repo.ensureInitialized()
        val today = repo.currentEpochDay()
        assertTrue(dao.freyaHistory().isEmpty())
        repo.recordCompletedSession(GameMode.SPEED_DRILL, Difficulty.EASY, 60, 60, 0, 1, 0, 0, 0, emptyList())
        assertEquals(listOf(today), dao.freyaHistory())
        repo.grantTrainingBonus(10, 5, 1, 2)
        assertEquals(listOf(today), dao.freyaHistory())
        practiceForFreya(14)
        assertEquals(0, com.example.data.repository.freyaProgress(dao.freyaHistory(), today + 2).days)
        practiceForFreya(15)
        assertEquals(today, com.example.data.repository.freyaProgress(dao.freyaHistory(), today + 2).earnedDay)
    }

    @Test
    fun practiceWithoutAWinPaysOnlyTheDailyRewardOnce() = runBlocking {
        repo.ensureInitialized()
        val before = dao.currentProfile()
        repo.recordPracticeAttempt()
        repo.recordPracticeAttempt()
        repo.recordMemoryFactAttempt("square_4", "squares", false, 800L)
        val after = dao.currentProfile()
        assertEquals(1, after.currentStreak)
        assertEquals(before.sparkCoins + GameCatalog.streakRewardForStreak(1).coins, after.sparkCoins)
        assertEquals(before.totalCorrect, after.totalCorrect)
        assertEquals(before.xp, after.xp)
        assertEquals(listOf(repo.currentEpochDay()), dao.freyaHistory())
        assertEquals(1, repo.pendingCurrencyEvents().count { it.sourceType == "STREAK_DAY" })
        assertFalse(repo.pendingCurrencyEvents().any { it.sourceType == "TRAINING_BONUS" })
    }

    @Test
    fun memoryAndMistakeAttemptsEachCountBeforeMastery() = runBlocking {
        val calendar = java.util.Calendar.getInstance()
        val timed = NumSparkRepository(dao, nowMillis = { calendar.timeInMillis })
        timed.ensureInitialized()
        timed.recordMemoryFactAttempt("square_4", "squares", false, 800L)
        assertEquals(1, dao.currentProfile().currentStreak)
        calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
        assertFalse(timed.recordMistakeRedemptionAttempt("absent", false))
        assertEquals(1, dao.freyaHistory().size)
        dao.upsertMistake(MistakeRecordEntity("8 + 9", 17, lastWrongAnswer = "16"))
        assertFalse(timed.recordMistakeRedemptionAttempt("8 + 9", false))
        assertEquals(2, dao.currentProfile().currentStreak)
        assertEquals(2, dao.freyaHistory().size)
        assertTrue(timed.grantTrainingBonus(10, 5, 1))
        assertEquals(2, dao.currentProfile().currentStreak)
        assertEquals(2, timed.pendingCurrencyEvents().count { it.sourceType == "STREAK_DAY" })
    }

    @Test
    fun onboardingSkipDoesNotCountButCompletedCalibrationDoes() = runBlocking {
        repo.completeOnboarding("Alex", 10, false, 9, 0)
        assertTrue(dao.freyaHistory().isEmpty())
        val second = FakeNumSparkDao()
        val calibrated = NumSparkRepository(second)
        calibrated.completeOnboarding("Alex", 10, false, 9, 0, practiced = true)
        assertEquals(listOf(calibrated.currentEpochDay()), second.freyaHistory())
        calibrated.recordRivalPractice("round-1")
        assertEquals(1, calibrated.pendingCurrencyEvents().count { it.sourceType == "STREAK_DAY" })
    }

    @Test
    fun westboundCalendarChangeDoesNotResetOrDoublePayStreak() = runBlocking {
        repo.ensureInitialized()
        val tomorrow = repo.currentEpochDay() + 1
        dao.upsertProfile(dao.currentProfile().copy(currentStreak = 9, bestStreak = 9,
            lastPlayedEpochDay = tomorrow, lastStreakRewardEpochDay = tomorrow, streakFreezes = 1))
        repo.grantTrainingBonus(10, 5, 1, 2)
        assertEquals(9, dao.currentProfile().currentStreak)
        assertEquals(tomorrow, dao.currentProfile().lastPlayedEpochDay)
        assertTrue(dao.freyaHistory().isEmpty())
        repo.recordCompletedSession(GameMode.SPEED_DRILL, Difficulty.EASY, 60, 60, 1, 0, 10, 1, 1, emptyList())
        assertEquals(9, dao.currentProfile().currentStreak)
        assertEquals(tomorrow, dao.currentProfile().lastPlayedEpochDay)
        assertEquals(1, dao.currentProfile().streakFreezes)
        assertTrue(repo.pendingCurrencyEvents().none { it.sourceType == "STREAK_DAY" })
    }

    @Test
    fun legacyMissionCannotDisplaceRequiredWeeklyObjective() = runBlocking {
        repo.ensureInitialized()
        val weekly = repo.observeWeeklyMissions().first()
        val legacy = weekly.last().copy(missionKey = "obsolete", currentCount = 0)
        dao.clearAllDailyMissions()
        dao.upsertDailyMissions(weekly.take(2) + legacy)
        repo.ensureMissions()
        val current = repo.observeWeeklyMissions().first()
        assertEquals(weekly.map { it.missionKey }.toSet(), current.map { it.missionKey }.toSet())
        for (row in current) {
            dao.upsertDailyMission(row.copy(currentCount = row.targetCount))
            assertTrue(repo.claimMission(row))
        }
        assertEquals(1, repo.pendingCurrencyEvents().count { it.sourceType == "WEEKLY_ALL_MISSIONS_GEM" })
    }

    @Test
    fun partialStudyAndDeletionTriggerBackupAndHideRemovedMistakes() = runBlocking {
        repo.ensureInitialized()
        val start = dao.getProfileOnce()!!.localRevision
        repo.recordMemoryFactAttempt("square_4", "squares", true, 800L)
        assertTrue(dao.getProfileOnce()!!.localRevision > start)
        dao.upsertMistake(MistakeRecordEntity("8 + 9", 17, lastWrongAnswer = "16"))
        val before = dao.getProfileOnce()!!.localRevision
        assertFalse(repo.recordMistakeRedemptionAttempt("8 + 9", true))
        assertTrue(dao.getProfileOnce()!!.localRevision > before)
        repo.deleteMistakeRecord("8 + 9")
        assertTrue(repo.mistakes.first().isEmpty())
        assertEquals(0, dao.getMistakeOnce("8 + 9")!!.missCount)
        assertFalse(repo.recordMistakeRedemptionAttempt("8 + 9", true))
    }

    @Test
    fun incompleteMissionSetsAreRepairedWithoutOverwritingClaimedProgress() = runBlocking {
        repo.ensureInitialized()
        val daily = repo.observeDailyMissions().first().first().copy(claimed = true, currentCount = 40)
        val weekly = repo.observeWeeklyMissions().first().first().copy(currentCount = 12)
        dao.clearAllDailyMissions()
        dao.upsertDailyMissions(listOf(daily, weekly))
        repo.ensureMissions()
        assertEquals(3, repo.observeDailyMissions().first().size)
        assertEquals(3, repo.observeWeeklyMissions().first().size)
        assertTrue(daily in repo.observeDailyMissions().first())
        assertTrue(weekly in repo.observeWeeklyMissions().first())
    }

    @Test
    fun accuracyBoundariesUseExactRatiosForMissionsAndTiedDuels() = runBlocking {
        suspend fun duel(correct: Int, wrong: Int) = repo.recordCompletedSession(
            GameMode.BOT_DUEL, Difficulty.EASY, 60, 60, correct, wrong, 200, 3, 1, emptyList(),
            botId = GameCatalog.bots.first().id, botScore = 200
        )
        suspend fun progress() = repo.observeDailyMissions().first().single { it.missionType == "HIGH_ACCURACY" }.currentCount
        assertEquals(87, duel(7, 1).accuracyPercent)
        assertEquals(0, progress())
        assertEquals(88, duel(22, 3).accuracyPercent)
        assertEquals(1, progress())
        val below = duel(26, 3)
        assertEquals(89, below.accuracyPercent)
        assertFalse(below.wonBotMatch)
        assertTrue(duel(9, 1).wonBotMatch)
    }

    @Test
    fun incompleteDuelCannotEarnWinOrFirstWinReward() = runBlocking {
        val result = repo.recordCompletedSession(
            GameMode.BOT_DUEL, Difficulty.EASY, 60, 2, 1, 0, 12, 1, 1, emptyList(),
            botId = GameCatalog.bots.first().id, botScore = 0
        )
        assertFalse(result.wonBotMatch)
        assertFalse(result.isFirstDailyBotWin)
        assertTrue(repo.pendingCurrencyEvents().none { it.sourceType.startsWith("BOT_") })
    }

    @Test
    fun notebookKeepsEveryMissAndGrantsMasteryOnlyOnce() = runBlocking {
        val errors = (1..9).map {
            com.example.data.model.MissedQuestionReview("$it − 10", it - 10, "0", "", OperationType.SUB)
        }
        suspend fun runDrill() = repo.recordCompletedSession(
            GameMode.SPEED_DRILL, Difficulty.HARD, 60, 60, 0, 9, 0, 0, 1, emptyList(),
            missedQuestions = errors
        )
        val expr = errors.last().expression
        repeat(2) {
            runDrill()
            assertEquals(9, repo.mistakes.first().size)
            assertFalse(dao.getMistakeOnce(expr)!!.mastered)
            assertEquals(it == 1, dao.isRewardKeyClaimed("mastery:$expr"))
            assertFalse(repo.recordMistakeRedemptionAttempt(expr, true))
            assertTrue(repo.recordMistakeRedemptionAttempt(expr, true))
        }
        assertEquals(2, dao.getMistakeOnce(expr)?.missCount)
        assertEquals(1, repo.pendingCurrencyEvents().count { it.sourceType == "MISTAKE_MASTERY" })
    }

    @Test
    fun streak_firstSessionAndSameDayRepeat_remainsOne() = runBlocking {
        repo.ensureInitialized()
        val first = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 12,
            wrongCount = 1,
            score = 400,
            maxCombo = 6,
            peakTier = 1,
            attempts = emptyList()
        )
        assertFalse(first.streakFreezeUsed)
        assertEquals(1, dao.currentProfile().currentStreak)
        assertEquals(1, dao.currentProfile().bestStreak)

        assertEquals("mascot_pip=6", dao.currentProfile().mascotBonds)
        dao.insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))
        assertTrue(repo.buyOrEquipMascot(GameCatalog.getMascotById("mascot_mochi"), true))

        // Playing again the same day must not double-increment streak
        repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 10,
            wrongCount = 0,
            score = 350,
            maxCombo = 10,
            peakTier = 1,
            attempts = emptyList()
        )
        assertEquals("mascot_mochi=5,mascot_pip=6", dao.currentProfile().mascotBonds)
        assertEquals(1, dao.currentProfile().currentStreak)
    }

    @Test
    fun streak_nextDayIncrementsWithoutConsumingFreeze() = runBlocking {
        val today = repo.currentEpochDay()
        dao.upsertProfile(
            UserProfileEntity(
                currentStreak = 4,
                bestStreak = 4,
                lastPlayedEpochDay = today - 1L,
                streakFreezes = 2,
                frostEventFirstSeenEpochDay = today
            )
        )

        val result = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.MEDIUM,
            durationSeconds = 60,
            elapsedSeconds = 55,
            correctCount = 15,
            wrongCount = 1,
            score = 600,
            maxCombo = 8,
            peakTier = 2,
            attempts = emptyList()
        )

        assertFalse(result.streakFreezeUsed)
        assertEquals(5, dao.currentProfile().currentStreak)
        assertEquals(5, dao.currentProfile().bestStreak)
        assertEquals(2, dao.currentProfile().streakFreezes)
    }

    @Test
    fun streak_twoDayGapWithFreeze_consumesOneFreezeAndPreservesStreak() = runBlocking {
        val today = repo.currentEpochDay()
        dao.upsertProfile(
            UserProfileEntity(
                currentStreak = 6,
                bestStreak = 6,
                lastPlayedEpochDay = today - 2L,
                streakFreezes = 2,
                frostEventFirstSeenEpochDay = today
            )
        )

        val result = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.MEDIUM,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 10,
            wrongCount = 0,
            score = 500,
            maxCombo = 10,
            peakTier = 1,
            attempts = emptyList()
        )

        assertTrue("Expected Streak Freeze to trigger on 2-day gap", result.streakFreezeUsed)
        assertEquals(7, dao.currentProfile().currentStreak)
        assertEquals(7, dao.currentProfile().bestStreak)
        assertEquals(1, dao.currentProfile().streakFreezes)
    }

    @Test
    fun streak_twoDayGapWithoutFreeze_resetsToOne() = runBlocking {
        val today = repo.currentEpochDay()
        dao.upsertProfile(
            UserProfileEntity(
                currentStreak = 9,
                bestStreak = 9,
                lastPlayedEpochDay = today - 2L,
                streakFreezes = 0,
                frostEventFirstSeenEpochDay = today
            )
        )

        val result = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 8,
            wrongCount = 2,
            score = 250,
            maxCombo = 4,
            peakTier = 1,
            attempts = emptyList()
        )

        assertFalse(result.streakFreezeUsed)
        assertEquals(1, dao.currentProfile().currentStreak)
        assertEquals(9, dao.currentProfile().bestStreak)
    }

    @Test
    fun streak_threeDayGap_resetsEvenWithFreezesAndDoesNotWasteFreeze() = runBlocking {
        val today = repo.currentEpochDay()
        dao.upsertProfile(
            UserProfileEntity(
                currentStreak = 12,
                bestStreak = 12,
                lastPlayedEpochDay = today - 3L,
                streakFreezes = 3,
                frostEventFirstSeenEpochDay = today
            )
        )

        val result = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 10,
            wrongCount = 0,
            score = 320,
            maxCombo = 10,
            peakTier = 1,
            attempts = emptyList()
        )

        assertFalse(result.streakFreezeUsed)
        assertEquals(1, dao.currentProfile().currentStreak)
        assertEquals(3, dao.currentProfile().streakFreezes)
    }

    @Test
    fun grantTrainingBonus_appliesStreakFreezeOnTwoDayGap() = runBlocking {
        val today = repo.currentEpochDay()
        dao.upsertProfile(
            UserProfileEntity(
                sparkCoins = 50,
                currentStreak = 5,
                bestStreak = 5,
                lastPlayedEpochDay = today - 2L,
                streakFreezes = 1,
                frostEventFirstSeenEpochDay = today
            )
        )

        repo.grantTrainingBonus(coins = 30, xp = 40, solvedCount = 1, workoutStepBit = 4)

        val updated = dao.currentProfile()
        assertEquals(80 + 100, updated.sparkCoins)
        assertEquals(6, updated.currentStreak)
        assertEquals(0, updated.streakFreezes)
        assertEquals(today, updated.lastPlayedEpochDay)
    }

    // -------------------------------------------------------------------------
    // 2. Coin Purchases, Balance Guards & Missions
    // -------------------------------------------------------------------------

    @Test
    fun buyOrEquipMascot_enforcesBalanceAndNeverDoubleCharges() = runBlocking {
        val today = repo.currentEpochDay()
        val mochi = GameCatalog.getMascotById("mascot_mochi") // costCoins = 400
        dao.upsertProfile(
            UserProfileEntity(sparkCoins = mochi.costCoins - 1, frostEventFirstSeenEpochDay = today)
        )

        val failedBuy = repo.buyOrEquipMascot(mochi, alreadyUnlocked = false)
        assertFalse("Should block purchase when 1 coin short", failedBuy)
        assertFalse(dao.isRewardUnlocked(mochi.id))
        assertEquals(mochi.costCoins - 1, dao.currentProfile().sparkCoins)

        // Fund enough coins and buy
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = mochi.costCoins + 250))
        val bought = repo.buyOrEquipMascot(mochi, alreadyUnlocked = false)
        assertTrue(bought)
        assertTrue(dao.isRewardUnlocked(mochi.id))
        assertEquals(250, dao.currentProfile().sparkCoins)
        assertEquals(mochi.id, dao.currentProfile().equippedMascotId)

        // Re-equipping even if UI passes alreadyUnlocked=false must not double-charge
        val reEquip = repo.buyOrEquipMascot(mochi, alreadyUnlocked = false)
        assertTrue(reEquip)
        assertEquals(250, dao.currentProfile().sparkCoins)
    }

    @Test
    fun purchaseOrEquipReward_enforcesExclusiveMascotAndDeductsOnce() = runBlocking {
        val today = repo.currentEpochDay()
        val mochiBow = GameCatalog.rewards.first { it.id == "hat_mochi_bow" }
        dao.upsertProfile(
            UserProfileEntity(sparkCoins = 1_000, frostEventFirstSeenEpochDay = today)
        )

        // Cannot buy Mochi-exclusive hat before unlocking Mochi
        val blocked = repo.purchaseOrEquipReward(mochiBow, alreadyUnlocked = false)
        assertFalse("Should block mascot-exclusive item if mascot not owned", blocked)
        assertEquals(1_000, dao.currentProfile().sparkCoins)

        // Unlock Mochi, then buy Mochi's bow
        dao.insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))
        assertFalse(repo.purchaseOrEquipReward(mochiBow, alreadyUnlocked = false))
        assertEquals(1_000, dao.currentProfile().sparkCoins)
        dao.upsertProfile(dao.currentProfile().copy(equippedMascotId = "mascot_mochi"))
        val bought = repo.purchaseOrEquipReward(mochiBow, alreadyUnlocked = false)
        assertTrue(bought)
        assertEquals(1_000 - mochiBow.costCoins, dao.currentProfile().sparkCoins)
        assertEquals(mochiBow.id, dao.currentProfile().equippedHatId)

        // Second call equips for free
        val reEquipped = repo.purchaseOrEquipReward(mochiBow, alreadyUnlocked = true)
        assertTrue(reEquipped)
        assertEquals(1_000 - mochiBow.costCoins, dao.currentProfile().sparkCoins)
    }

    @Test
    fun unresolvedSpendingStopsFurtherCurrencyDeductions() = runBlocking {
        repo.ensureInitialized()
        val p = dao.currentProfile().copy(sparkCoins = 5000, streakFreezes = 0, pendingSpendConflict = true)
        dao.upsertProfile(p)
        assertFalse(repo.buyStreakFreeze().first)
        assertFalse(repo.buyPrestigeStar().first)
        assertEquals(p, dao.currentProfile())
    }

    @Test
    fun buyStreakFreeze_respectsCostAndMaxCap() = runBlocking {
        dao.upsertProfile(
            UserProfileEntity(
                sparkCoins = GameCatalog.STREAK_FREEZE_COST * 2,
                streakFreezes = GameCatalog.STREAK_FREEZE_MAX - 1
            )
        )

        val (ok1, _) = repo.buyStreakFreeze()
        assertTrue(ok1)
        assertEquals(GameCatalog.STREAK_FREEZE_MAX, dao.currentProfile().streakFreezes)
        assertEquals(GameCatalog.STREAK_FREEZE_COST, dao.currentProfile().sparkCoins)

        // At max cap -> must fail without charging coins
        val (ok2, _) = repo.buyStreakFreeze()
        assertFalse(ok2)
        assertEquals(GameCatalog.STREAK_FREEZE_MAX, dao.currentProfile().streakFreezes)
        assertEquals(GameCatalog.STREAK_FREEZE_COST, dao.currentProfile().sparkCoins)

        // Insufficient funds guard
        dao.upsertProfile(
            UserProfileEntity(
                sparkCoins = GameCatalog.STREAK_FREEZE_COST - 10,
                streakFreezes = 0
            )
        )
        val (ok3, _) = repo.buyStreakFreeze()
        assertFalse(ok3)
        assertEquals(0, dao.currentProfile().streakFreezes)
        assertEquals(GameCatalog.STREAK_FREEZE_COST - 10, dao.currentProfile().sparkCoins)
    }

    @Test
    fun dailyChestUsesCurrentProgressAndCatalogAmountsOnlyOnce() = runBlocking {
        repo.ensureInitialized()
        val initial = dao.currentProfile()
        dao.upsertProfile(initial.copy(dailyWorkoutEpochDay = repo.currentEpochDay() - 1, dailyWorkoutStepsMask = 7))
        assertFalse(repo.claimDailyMilestoneChest(1, 30, 35))
        repo.markDailyWorkoutStep(1)
        assertFalse(repo.claimDailyMilestoneChest(2, 50, 60))
        assertFalse(repo.claimDailyMilestoneChest(1, 100, 35))
        assertTrue(repo.claimDailyMilestoneChest(1, 30, 35))
        assertFalse(repo.claimDailyMilestoneChest(1, 30, 35))
        assertEquals(initial.sparkCoins + 30, dao.currentProfile().sparkCoins)
        assertEquals(initial.xp + 35, dao.currentProfile().xp)
    }

    @Test
    fun yesterdayMissionCannotBeClaimedAfterRollover() = runBlocking {
        repo.ensureInitialized()
        val mission = dao.getMissionsOnce(repo.currentEpochDay(), "DAILY").first()
        val expired = mission.copy(epochDay = mission.epochDay - 1, currentCount = mission.targetCount)
        dao.upsertDailyMission(expired)
        assertFalse(repo.claimMission(expired))
    }

    @Test
    fun claimMission_rewardsOnceAndPreventsDoubleClaim() = runBlocking {
        repo.ensureInitialized()
        val today = repo.currentEpochDay()
        val mission = dao.getMissionsOnce(today, "DAILY").first()

        // Incomplete mission cannot be claimed
        assertFalse(repo.claimMission(mission))

        // Mark completed
        val completed = mission.copy(currentCount = mission.targetCount)
        dao.upsertDailyMission(completed)
        val coinsBefore = dao.currentProfile().sparkCoins

        assertTrue(repo.claimMission(completed))
        assertEquals(coinsBefore + mission.rewardCoins, dao.currentProfile().sparkCoins)

        // Second attempt must be rejected
        assertFalse(repo.claimMission(completed))
        assertEquals(coinsBefore + mission.rewardCoins, dao.currentProfile().sparkCoins)
    }

    // -------------------------------------------------------------------------
    // 3. Promo codes
    // -------------------------------------------------------------------------

    @Test
    fun redeemCode_frenchFries_grantsCoinsAndNormalizesInput() = runBlocking {
        repo.ensureInitialized()
        val first = repo.redeemCode("  french fries ")
        assertEquals(developerPackage, first is RedeemCodeResult.CoinsGranted)
        if (developerPackage) {
            assertEquals(99_999, dao.currentProfile().sparkCoins)

            val second = repo.redeemCode("FRENCHFRIES")
            assertTrue(second is RedeemCodeResult.CoinsGranted)
            assertEquals(109_999, dao.currentProfile().sparkCoins)
        }

        val freyaResult = repo.redeemCode(GameCatalog.FROST_PROMO_CODE)
        assertEquals(developerPackage, freyaResult is RedeemCodeResult.MascotUnlocked)
    }

    @Test
    fun settingsThemeUpdates_resetEquippedFullAppThemeToDefault() = runBlocking {
        dao.upsertProfile(
            UserProfileEntity(equippedThemeId = "fx_glacier_palace")
        )
        repo.updateSurfaceTheme("dark_obsidian")
        assertEquals("dark_obsidian", dao.currentProfile().surfaceThemeId)
        assertTrue(dao.currentProfile().darkThemeEnabled)
        assertEquals(GameCatalog.DEFAULT_THEME_ID, dao.currentProfile().equippedThemeId)

        dao.upsertProfile(
            dao.currentProfile().copy(equippedThemeId = "fx_frost_blizzard")
        )
        repo.updateAccentColor("accent_emerald")
        assertEquals("accent_emerald", dao.currentProfile().accentColorId)
        assertEquals(GameCatalog.DEFAULT_THEME_ID, dao.currentProfile().equippedThemeId)
    }

    // -------------------------------------------------------------------------
    // 4. Quest Star Grading & 3-Fail Adaptive Assist
    // -------------------------------------------------------------------------

    @Test
    fun questNodeEvaluateStars_respectsCountAccuracyAndComboThresholds() {
        val node = QuestNode(
            id = "test_node",
            chapter = 1,
            chapterName = "Test Chapter",
            stageNumber = 1,
            title = "Combo Precision",
            subtitle = "Test",
            ruleType = QuestRuleType.COMBO,
            difficulty = Difficulty.MEDIUM,
            durationSeconds = 60,
            targetCorrect = 15,
            targetAccuracy = 80,
            targetCombo = 6,
            operation = OperationType.ADD,
            rewardCoins = 50,
            rewardXp = 60,
            assistEligible = true
        )

        // Miss count, accuracy, or combo -> 0 stars
        assertEquals(0, node.evaluateStars(correctCount = 14, accuracyPercent = 95, maxCombo = 10))
        assertEquals(0, node.evaluateStars(correctCount = 20, accuracyPercent = 79, maxCombo = 10))
        assertEquals(0, node.evaluateStars(correctCount = 20, accuracyPercent = 95, maxCombo = 5))

        // Exact 1-star pass
        assertEquals(1, node.evaluateStars(correctCount = 15, accuracyPercent = 80, maxCombo = 6))

        // 2-star pass
        assertEquals(
            2,
            node.evaluateStars(
                correctCount = node.twoStarTarget,
                accuracyPercent = node.twoStarAccuracy,
                maxCombo = 6
            )
        )

        // 3-star pass
        assertEquals(
            3,
            node.evaluateStars(
                correctCount = node.threeStarTarget,
                accuracyPercent = node.threeStarAccuracy,
                maxCombo = 6
            )
        )
    }

    @Test
    fun questProgress_threeFailsActivateAdaptiveAssistAndClearResetsCounter() = runBlocking {
        repo.ensureInitialized()
        val assistNode = GameCatalog.questNodes.first { it.assistEligible }
        val assistedNode = assistNode.withAdaptiveAssist(true)
        assertTrue(assistedNode.targetCorrect < assistNode.targetCorrect)

        // Fail 3 times in a row
        var lastSummary = repo.recordCompletedSession(
            mode = GameMode.QUEST,
            difficulty = assistNode.difficulty,
            durationSeconds = assistNode.durationSeconds,
            elapsedSeconds = assistNode.durationSeconds,
            correctCount = 2,
            wrongCount = 8,
            score = 40,
            maxCombo = 1,
            peakTier = 1,
            attempts = emptyList(),
            questNodeId = assistNode.id
        )
        assertFalse(lastSummary.questCleared)
        assertFalse(lastSummary.questAssistNextRun)
        assertEquals(1, dao.getQuestProgressOnce(assistNode.id)?.consecutiveFailures)

        lastSummary = repo.recordCompletedSession(
            mode = GameMode.QUEST,
            difficulty = assistNode.difficulty,
            durationSeconds = assistNode.durationSeconds,
            elapsedSeconds = assistNode.durationSeconds,
            correctCount = 2,
            wrongCount = 8,
            score = 40,
            maxCombo = 1,
            peakTier = 1,
            attempts = emptyList(),
            questNodeId = assistNode.id
        )
        assertFalse(lastSummary.questAssistNextRun)
        assertEquals(2, dao.getQuestProgressOnce(assistNode.id)?.consecutiveFailures)

        lastSummary = repo.recordCompletedSession(
            mode = GameMode.QUEST,
            difficulty = assistNode.difficulty,
            durationSeconds = assistNode.durationSeconds,
            elapsedSeconds = assistNode.durationSeconds,
            correctCount = 2,
            wrongCount = 8,
            score = 40,
            maxCombo = 1,
            peakTier = 1,
            attempts = emptyList(),
            questNodeId = assistNode.id
        )
        assertTrue("3rd consecutive fail must flag adaptive assist for next run", lastSummary.questAssistNextRun)
        assertEquals(3, dao.getQuestProgressOnce(assistNode.id)?.consecutiveFailures)

        // 4th run meets eased assist target (below normal target) -> clears with 1 star & resets failures
        val assistedClear = repo.recordCompletedSession(
            mode = GameMode.QUEST,
            difficulty = assistedNode.difficulty,
            durationSeconds = assistNode.durationSeconds,
            elapsedSeconds = assistNode.durationSeconds,
            correctCount = assistedNode.targetCorrect,
            wrongCount = 0,
            score = 300,
            maxCombo = maxOf(assistedNode.targetCombo, assistedNode.targetCorrect),
            peakTier = 1,
            attempts = emptyList(),
            questNodeId = assistNode.id,
            questAssistApplied = true
        )
        assertTrue(assistedClear.questAssistActive)
        assertTrue(assistedClear.questCleared)
        assertEquals(1, assistedClear.questStarsEarned)
        val saved = dao.getQuestProgressOnce(assistNode.id)
        assertEquals(1, saved?.starsEarned)
        assertEquals(0, saved?.consecutiveFailures)
    }

    // -------------------------------------------------------------------------
    // 5. Companion Build-Variant Gating & Legacy Equipment Sanitization
    // -------------------------------------------------------------------------

    @Test
    fun ensureInitialized_dropsRetiredEquipmentAndMigratesLegacyTheme() = runBlocking {
        val firstSeen = repo.currentEpochDay() - 2
        dao.upsertProfile(
            UserProfileEntity(
                displayName = "Navya \"Ace\" ✨",
                equippedMascotId = "mascot_pebble",
                equippedHatId = "hat_pebble_chef",
                equippedColorId = "color_retired_fixture",
                equippedFxId = "fx_retired_fixture",
                equippedThemeId = "theme_retired_fixture",
                equippedTitleId = "title_retired_fixture",
                frostEventFirstSeenEpochDay = firstSeen
            )
        )
        listOf(
            "mascot_pebble",
            "hat_pebble_chef",
            "color_retired_fixture",
            "fx_retired_fixture",
            "title_retired_fixture"
        ).forEach { dao.insertUnlockedReward(UnlockedRewardEntity(it)) }

        repo.ensureInitialized()

        assertEquals("mascot_pip", dao.currentProfile().equippedMascotId)
        assertEquals(GameCatalog.DEFAULT_THEME_ID, dao.currentProfile().equippedThemeId)
        assertEquals("hat_none", dao.currentProfile().equippedHatId)
        assertEquals("color_default", dao.currentProfile().equippedColorId)
        assertEquals("fx_none", dao.currentProfile().equippedFxId)
        assertEquals("title_spark", dao.currentProfile().equippedTitleId)
        assertEquals(firstSeen, dao.currentProfile().frostEventFirstSeenEpochDay)
    }

    @Test
    fun runeRequiresServerOwnershipAndRestoresOnlyGrantedGear() = runBlocking {
        repo.ensureInitialized()
        val id = GameCatalog.RUNE_MASCOT_ID
        val kit = GameCatalog.rewards.filter { it.exclusiveMascotId == id }
        val installed = (GameCatalog.mascots.map { it.id } + GameCatalog.rewards.map { it.id }).toSet()
        val grant = mapOf("id" to id, "coinMultiplier" to 1.25, "includedItems" to kit.map { it.id })
        val owned = com.example.cloud.developerInventory(listOf(grant), installed)
        assertTrue(repo.redeemCode("DEV-RUNE") is RedeemCodeResult.Failed)
        if (!developerPackage) {
            assertTrue(kit.isEmpty())
            assertFalse(id in installed)
            assertTrue(owned.isEmpty())
            assertFalse(GameCatalog.RUNE_NIGHT in GameCatalog.fullAppThemeRewardIds)
        } else {
            val rune = GameCatalog.getMascotById(id)
            assertEquals(10, kit.map { it.id }.distinct().size)
            assertTrue("devrate:$id:1.25" in owned)
            assertFalse(GameCatalog.isMascotVisibleInShop(rune, false, 0, 0))
            assertFalse(repo.buyOrEquipMascot(rune, false))
            dao.insertUnlockedReward(UnlockedRewardEntity(id))
            assertTrue(repo.buyOrEquipMascot(rune, true))
            for (item in kit) {
                assertFalse(GameCatalog.isRewardVisibleInShop(item, setOf(id), 0, 0))
                assertFalse(repo.purchaseOrEquipReward(item, false))
            }
            dao.insertUnlockedRewards(owned.map { UnlockedRewardEntity(it) })
            for (item in kit) {
                assertTrue(GameCatalog.isRewardVisibleInShop(item, owned, 0, 0))
                assertTrue(repo.purchaseOrEquipReward(item, true))
                val p = dao.currentProfile()
                assertTrue(item.id in listOf(p.equippedHatId, p.equippedFxId, p.equippedTitleId,
                    p.equippedColorId, p.equippedThemeId))
            }
            dao.deleteUnlockedReward(id)
            repo.ensureInitialized()
            val clean = dao.currentProfile()
            assertEquals("mascot_pip", clean.equippedMascotId)
            assertEquals(GameCatalog.DEFAULT_THEME_ID, clean.equippedThemeId)
            assertEquals("hat_none", clean.equippedHatId)
            assertEquals("color_default", clean.equippedColorId)
        }
    }

    @Test
    fun reiRequiresServerOwnershipAndRestoresOnlyGrantedGear() = runBlocking {
        repo.ensureInitialized()
        val id = GameCatalog.REI_MASCOT_ID
        val kit = GameCatalog.rewards.filter { it.exclusiveMascotId == id }
        val installed = (GameCatalog.mascots.map { it.id } + GameCatalog.rewards.map { it.id }).toSet()
        val grant = mapOf("id" to id, "coinMultiplier" to 1.25, "includedItems" to kit.map { it.id })
        val owned = com.example.cloud.developerInventory(listOf(grant), installed)
        assertTrue(repo.redeemCode("DEV-REI") is RedeemCodeResult.Failed)
        if (!developerPackage) {
            assertTrue(kit.isEmpty())
            assertFalse(id in installed)
            assertTrue(owned.isEmpty())
            assertFalse(GameCatalog.REI_NIGHT in GameCatalog.fullAppThemeRewardIds)
        } else {
            val rei = GameCatalog.getMascotById(id)
            assertEquals(10, kit.map { it.id }.distinct().size)
            assertTrue("devrate:$id:1.25" in owned)
            assertFalse(GameCatalog.isMascotVisibleInShop(rei, false, 0, 0))
            assertFalse(repo.buyOrEquipMascot(rei, false))
            dao.insertUnlockedReward(UnlockedRewardEntity(id))
            assertTrue(repo.buyOrEquipMascot(rei, true))
            for (item in kit) {
                assertFalse(GameCatalog.isRewardVisibleInShop(item, setOf(id), 0, 0))
                assertFalse(repo.purchaseOrEquipReward(item, false))
            }
            dao.insertUnlockedRewards(owned.map { UnlockedRewardEntity(it) })
            for (item in kit) {
                assertTrue(GameCatalog.isRewardVisibleInShop(item, owned, 0, 0))
                assertTrue(repo.purchaseOrEquipReward(item, true))
                val p = dao.currentProfile()
                assertTrue(item.id in listOf(p.equippedHatId, p.equippedFxId, p.equippedTitleId,
                    p.equippedColorId, p.equippedThemeId))
            }
            dao.deleteUnlockedReward(id)
            repo.ensureInitialized()
            val clean = dao.currentProfile()
            assertEquals("mascot_pip", clean.equippedMascotId)
            assertEquals(GameCatalog.DEFAULT_THEME_ID, clean.equippedThemeId)
            assertEquals("hat_none", clean.equippedHatId)
            assertEquals("color_default", clean.equippedColorId)
        }
    }

    @Test
    fun vespaRequiresServerOwnershipAndRestoresOnlyGrantedGear() = runBlocking {
        repo.ensureInitialized()
        val id = GameCatalog.VESPA_MASCOT_ID
        val kit = GameCatalog.rewards.filter { it.exclusiveMascotId == id }
        val installed = (GameCatalog.mascots.map { it.id } + GameCatalog.rewards.map { it.id }).toSet()
        val grant = mapOf("id" to id, "coinMultiplier" to 1.25, "includedItems" to kit.map { it.id })
        val owned = com.example.cloud.developerInventory(listOf(grant), installed)
        assertTrue(repo.redeemCode("DEV-VESPA") is RedeemCodeResult.Failed)
        if (!developerPackage) {
            assertTrue(kit.isEmpty())
            assertFalse(id in installed)
            assertTrue(owned.isEmpty())
            assertFalse(GameCatalog.VESPA_NIGHT in GameCatalog.fullAppThemeRewardIds)
        } else {
            val vespa = GameCatalog.getMascotById(id)
            assertEquals(10, kit.map { it.id }.distinct().size)
            assertTrue("devrate:$id:1.25" in owned)
            assertFalse(GameCatalog.isMascotVisibleInShop(vespa, false, 0, 0))
            assertFalse(repo.buyOrEquipMascot(vespa, false))
            dao.insertUnlockedReward(UnlockedRewardEntity(id))
            assertTrue(repo.buyOrEquipMascot(vespa, true))
            for (item in kit) {
                assertFalse(GameCatalog.isRewardVisibleInShop(item, setOf(id), 0, 0))
                assertFalse(repo.purchaseOrEquipReward(item, false))
            }
            dao.insertUnlockedRewards(owned.map { UnlockedRewardEntity(it) })
            for (item in kit) {
                assertTrue(GameCatalog.isRewardVisibleInShop(item, owned, 0, 0))
                assertTrue(repo.purchaseOrEquipReward(item, true))
                val p = dao.currentProfile()
                assertTrue(item.id in listOf(p.equippedHatId, p.equippedFxId, p.equippedTitleId,
                    p.equippedColorId, p.equippedThemeId))
            }
            dao.deleteUnlockedReward(id)
            repo.ensureInitialized()
            val clean = dao.currentProfile()
            assertEquals("mascot_pip", clean.equippedMascotId)
            assertEquals(GameCatalog.DEFAULT_THEME_ID, clean.equippedThemeId)
            assertEquals("hat_none", clean.equippedHatId)
            assertEquals("color_default", clean.equippedColorId)
        }
    }

    @Test
    fun rioGrantIsDeveloperOnlyAndPersistsTheWholeKit() = runBlocking {
        repo.ensureInitialized()
        val id = GameCatalog.RIO_MASCOT_ID
        val marker = GameCatalog.UNHIDE_LIMITED_6_MARKER
        val kit = GameCatalog.rewards.filter { it.exclusiveMascotId == id }
        val today = repo.currentEpochDay()
        assertFalse(GameCatalog.isRioEventActive)
        assertFalse(kit.any { GameCatalog.isRewardVisibleInShop(it, emptySet(), today, today) })
        val result = repo.redeemCode(" getlimited6 ")
        if (!developerPackage) {
            assertTrue(result is RedeemCodeResult.Failed)
            assertTrue(kit.isEmpty())
            assertFalse(GameCatalog.mascots.any { it.id == id })
            assertFalse(GameCatalog.RIO_NIGHT in GameCatalog.fullAppThemeRewardIds)
            dao.insertUnlockedRewards(listOf(id, marker, GameCatalog.RIO_NIGHT, "hat_rio_bolt",
                "color_rio_mint", "fx_rio_comets", "title_rio_rider").map { UnlockedRewardEntity(it) })
            dao.upsertProfile(dao.currentProfile().copy(equippedMascotId = id, equippedThemeId = GameCatalog.RIO_NIGHT,
                equippedHatId = "hat_rio_bolt", equippedColorId = "color_rio_mint",
                equippedFxId = "fx_rio_comets", equippedTitleId = "title_rio_rider"))
            repo.ensureInitialized()
            assertFalse(repo.unlockedRewardIds.first().any { "rio" in it || it == marker })
            assertFalse(GameCatalog.isRioEventActive)
            val clean = dao.currentProfile()
            assertEquals("mascot_pip", clean.equippedMascotId)
            assertEquals(GameCatalog.DEFAULT_THEME_ID, clean.equippedThemeId)
            assertEquals("hat_none", clean.equippedHatId)
            assertEquals("fx_none", clean.equippedFxId)
            assertEquals("color_default", clean.equippedColorId)
            assertEquals("title_spark", clean.equippedTitleId)
        } else {
            assertTrue(result is RedeemCodeResult.MascotUnlocked)
            assertEquals(id, dao.currentProfile().equippedMascotId)
            assertEquals(10, kit.map { it.id }.distinct().size)
            val owned = repo.unlockedRewardIds.first()
            assertTrue(owned.containsAll(listOf(marker, id) + kit.map { it.id }))
            GameCatalog.resetHiddenEventOverridesForTesting()
            repo.ensureInitialized()
            assertTrue(GameCatalog.isRioEventActive)
            for (item in kit) {
                assertTrue(GameCatalog.isRewardVisibleInShop(item, owned, today, today))
                assertTrue(repo.purchaseOrEquipReward(item, true))
                val p = dao.currentProfile()
                assertTrue(item.id in listOf(p.equippedHatId, p.equippedFxId, p.equippedTitleId,
                    p.equippedColorId, p.equippedThemeId))
            }
            val before = dao.currentProfile()
            assertTrue((repo.redeemCode("GETLIMITED6") as RedeemCodeResult.MascotUnlocked).alreadyOwned)
            assertEquals(before, dao.currentProfile())
            val otherSave = NumSparkRepository(FakeNumSparkDao())
            assertFalse(otherSave.buyOrEquipMascot(GameCatalog.getMascotById(id), false))
            assertFalse(otherSave.purchaseOrEquipReward(kit.first(), false))
        }
    }

    @Test
    fun akariGrantIsDeveloperOnlyAndPersistsTheWholeKit() = runBlocking {
        repo.ensureInitialized()
        val id = GameCatalog.AKARI_MASCOT_ID
        val marker = GameCatalog.UNHIDE_LIMITED_5_MARKER
        val kit = GameCatalog.rewards.filter { it.exclusiveMascotId == id }
        val today = repo.currentEpochDay()
        assertFalse(GameCatalog.isAkariEventActive)
        assertFalse(kit.any { GameCatalog.isRewardVisibleInShop(it, emptySet(), today, today) })
        val result = repo.redeemCode("\u200B get\u00A0limited5 \uFEFF")
        if (!developerPackage) {
            assertTrue(result is RedeemCodeResult.Failed)
            assertTrue(kit.isEmpty())
            assertFalse(GameCatalog.mascots.any { it.id == id })
            assertFalse(GameCatalog.AKARI_NIGHT in GameCatalog.fullAppThemeRewardIds)
            dao.insertUnlockedRewards(listOf(id, marker, GameCatalog.AKARI_NIGHT, "hat_akari_moon",
                "color_akari_jade", "fx_akari_fireflies", "title_akari_keeper").map { UnlockedRewardEntity(it) })
            dao.upsertProfile(dao.currentProfile().copy(equippedMascotId = id, equippedThemeId = GameCatalog.AKARI_NIGHT,
                equippedHatId = "hat_akari_moon", equippedColorId = "color_akari_jade",
                equippedFxId = "fx_akari_fireflies", equippedTitleId = "title_akari_keeper"))
            repo.ensureInitialized()
            assertFalse(repo.unlockedRewardIds.first().any { "akari" in it || it == marker })
            assertFalse(GameCatalog.isAkariEventActive)
            val clean = dao.currentProfile()
            assertEquals("mascot_pip", clean.equippedMascotId)
            assertEquals(GameCatalog.DEFAULT_THEME_ID, clean.equippedThemeId)
            assertEquals("hat_none", clean.equippedHatId)
            assertEquals("fx_none", clean.equippedFxId)
            assertEquals("color_default", clean.equippedColorId)
            assertEquals("title_spark", clean.equippedTitleId)
        } else {
            assertTrue(result is RedeemCodeResult.MascotUnlocked)
            assertEquals(id, dao.currentProfile().equippedMascotId)
            assertEquals(10, kit.map { it.id }.distinct().size)
            val owned = repo.unlockedRewardIds.first()
            assertTrue(owned.containsAll(listOf(marker, id) + kit.map { it.id }))
            GameCatalog.resetHiddenEventOverridesForTesting()
            repo.ensureInitialized()
            assertTrue(GameCatalog.isAkariEventActive)
            for (item in kit) {
                assertTrue(GameCatalog.isRewardVisibleInShop(item, owned, today, today))
                assertTrue(repo.purchaseOrEquipReward(item, true))
                val p = dao.currentProfile()
                assertTrue(item.id in listOf(p.equippedHatId, p.equippedFxId, p.equippedTitleId,
                    p.equippedColorId, p.equippedThemeId))
            }
            val before = dao.currentProfile()
            assertTrue((repo.redeemCode("GETLIMITED5") as RedeemCodeResult.MascotUnlocked).alreadyOwned)
            assertEquals(before, dao.currentProfile())
            val otherSave = NumSparkRepository(FakeNumSparkDao())
            assertFalse(otherSave.buyOrEquipMascot(GameCatalog.getMascotById(id), false))
            assertFalse(otherSave.purchaseOrEquipReward(kit.first(), false))
        }
    }

    @Test
    fun ownedLimitedCompanionsKeepTheirWardrobesWithoutEventFlags() = runBlocking {
        repo.ensureInitialized()
        val today = repo.currentEpochDay()
        val start = today - 90
        dao.upsertProfile(dao.currentProfile().copy(frostEventFirstSeenEpochDay = start,
            sparkCoins = 500000, sparkGems = 100000))
        for (mascot in GameCatalog.mascots.filter { it.isLimitedTime && GameCatalog.isMascotEnabled(it.id) }) {
            val id = mascot.id
            GameCatalog.resetHiddenEventOverridesForTesting()
            assertEquals(id == GameCatalog.FROST_QUEEN_MASCOT_ID, GameCatalog.isMascotVisibleInShop(mascot, false, start, today))
            assertEquals(id == GameCatalog.FROST_QUEEN_MASCOT_ID, repo.buyOrEquipMascot(mascot, false))
            val gear = GameCatalog.rewards.filter { it.exclusiveMascotId == id }
            assertTrue(id, gear.isNotEmpty())
            // Restore just ownership, without a promo marker or a running event.
            dao.insertUnlockedReward(UnlockedRewardEntity(id))
            assertTrue(GameCatalog.isMascotVisibleInShop(mascot, true, start, today))
            assertTrue(repo.buyOrEquipMascot(mascot, true))
            if (GameCatalog.requiresKit(id)) {
                assertFalse(repo.purchaseOrEquipReward(gear.first(), false))
                dao.insertUnlockedRewards(gear.map { UnlockedRewardEntity(it.id) })
            }
            for (item in gear) {
                val owned = repo.unlockedRewardIds.first()
                assertTrue(item.id, GameCatalog.isRewardVisibleInShop(item, owned, start, today))
                val before = dao.currentProfile()
                val paid = item.id !in owned
                assertTrue(item.id, repo.purchaseOrEquipReward(item, !paid))
                assertTrue(item.id, repo.purchaseOrEquipReward(item, true))
                val after = dao.currentProfile()
                assertEquals(before.sparkCoins - (if (paid) item.costCoins else 0), after.sparkCoins)
                assertEquals(before.sparkGems - (if (paid) item.costGems else 0), after.sparkGems)
            }
            val equipped = dao.currentProfile()
            repo.ensureInitialized()
            val restored = dao.currentProfile()
            assertEquals(id, restored.equippedMascotId)
            assertEquals(equipped.equippedHatId, restored.equippedHatId)
            assertEquals(equipped.equippedColorId, restored.equippedColorId)
            assertEquals(equipped.equippedThemeId, restored.equippedThemeId)
            for (theme in GameCatalog.themeIdsForMascot(id)) {
                assertTrue(theme, com.example.ui.theme.AppThemeAtmosphere.fromThemeId(theme) !=
                    com.example.ui.theme.AppThemeAtmosphere.NONE)
            }
            assertEquals(equipped.equippedFxId, restored.equippedFxId)
            assertEquals(equipped.equippedTitleId, restored.equippedTitleId)
            assertTrue(repo.buyOrEquipMascot(GameCatalog.getMascotById("mascot_pip"), true))
            assertTrue(repo.buyOrEquipMascot(mascot, true))
            assertEquals(restored.sparkCoins, dao.currentProfile().sparkCoins)
        }
    }

    @Test
    fun onlyFreyaIsPublicAndTesterCodesWorkAfterTheEvent() = runBlocking {
        repo.ensureInitialized()
        val today = repo.currentEpochDay()
        dao.upsertProfile(dao.currentProfile().copy(frostEventFirstSeenEpochDay = today - 90))
        val freya = GameCatalog.FROST_QUEEN_MASCOT_ID
        val visible = GameCatalog.mascots.filter { it.isLimitedTime &&
            GameCatalog.isMascotVisibleInShop(it, false, today, today) }
        assertEquals(listOf(freya), visible.map { it.id })
        assertEquals(developerPackage, repo.redeemCode("GETFREYA") is RedeemCodeResult.MascotUnlocked)
        val before = dao.currentProfile()
        val result = repo.redeemCode("getallmascots")
        if (developerPackage) {
            assertEquals(RedeemCodeResult.AllMascotsGranted, result)
            val ids = repo.unlockedRewardIds.first()
            val (managed, builtIns) = GameCatalog.mascots.partition { it.id.startsWith("mascot_dev_") }
            for (mascot in builtIns) {
                assertTrue("Missing built-in ${mascot.id}", mascot.id in ids)
                assertTrue(GameCatalog.isMascotVisibleInShop(mascot, true, today - 90, today))
            }
            for (mascot in managed) {
                assertFalse("Requires server grant: ${mascot.id}", mascot.id in ids)
                assertFalse(GameCatalog.isMascotVisibleInShop(mascot, false, today, today))
                assertFalse(GameCatalog.rewards.any { it.exclusiveMascotId == mascot.id && it.id in ids })
            }
            // Simulate a newer catalog on the next startup, with no second redemption.
            val marker = com.example.cloud.ALL_MASCOTS_CODE_GRANT
            assertTrue(dao.isRewardUnlocked(marker))
            dao.deleteUnlockedReward(GameCatalog.RIO_MASCOT_ID)
            dao.deleteUnlockedReward("hat_rio_bolt")
            dao.deleteUnlockedReward(GameCatalog.UNHIDE_LIMITED_6_MARKER)
            repo.ensureInitialized()
            assertTrue(dao.isRewardUnlocked(GameCatalog.RIO_MASCOT_ID))
            assertTrue(dao.isRewardUnlocked("hat_rio_bolt"))
            assertTrue(GameCatalog.isRioEventActive)
            val restored = com.example.cloud.withDeveloperPreviews(setOf(marker), approved = true)
            assertTrue(builtIns.all { it.id in restored })
            assertTrue(managed.none { it.id in restored })
            assertEquals(result, repo.redeemCode("GETALLMASCOTS"))
        } else {
            assertTrue(result is RedeemCodeResult.Failed)
            assertFalse(GameCatalog.mascots.any { it.isLimitedTime && it.id != freya &&
                GameCatalog.isMascotVisibleInShop(it, true, today, today) })
        }
        assertEquals(before.sparkCoins, dao.currentProfile().sparkCoins)
        assertEquals(before.sparkGems, dao.currentProfile().sparkGems)
    }

    @Test
    fun retiredEllaFallsBackWithoutDeletingReceiptsOrBondProgress() = runBlocking {
        repo.ensureInitialized()
        val retired = setOf(GameCatalog.CINDERELLA_MASCOT_ID, GameCatalog.UNHIDE_LIMITED_3_MARKER,
            GameCatalog.CINDERELLA_THEME_MIDNIGHT_BALL_ID, "hat_glass_tiara", "color_midnight_waltz")
        dao.insertUnlockedRewards(retired.map { UnlockedRewardEntity(it) })
        dao.upsertProfile(dao.currentProfile().copy(
            equippedMascotId = GameCatalog.CINDERELLA_MASCOT_ID,
            equippedHatId = "hat_glass_tiara", equippedColorId = "color_midnight_waltz",
            equippedThemeId = GameCatalog.CINDERELLA_THEME_MIDNIGHT_BALL_ID, mascotBondXp = 480
        ))
        repo.ensureInitialized()
        assertTrue(repo.redeemCode(GameCatalog.LIMITED_3_PROMO_CODE) is RedeemCodeResult.Failed)
        val restored = dao.currentProfile()
        assertEquals("mascot_pip", restored.equippedMascotId)
        assertEquals("hat_none", restored.equippedHatId)
        assertEquals("color_default", restored.equippedColorId)
        assertEquals(GameCatalog.DEFAULT_THEME_ID, restored.equippedThemeId)
        assertEquals(480, restored.mascotBondXp)
        assertTrue(retired.all { dao.isRewardUnlocked(it) })
        assertTrue(repo.unlockedRewardIds.first().none { it in retired })
        assertTrue(com.example.cloud.builtInCompanionInventory().none { it in retired })
    }

    @Test
    fun unreleasedCompanionAccessMatchesBuildVariant() = runBlocking {
        repo.ensureInitialized()
        val cases = listOf(
            Triple(GameCatalog.LIMITED_2_PROMO_CODE, GameCatalog.AURELIA_MASCOT_ID, GameCatalog.UNHIDE_LIMITED_2_MARKER),
            Triple(GameCatalog.LIMITED_4_PROMO_CODE, GameCatalog.WUKONG_MASCOT_ID, GameCatalog.UNHIDE_LIMITED_4_MARKER)
        )
        for ((code, mascotId, marker) in cases) {
            val result = repo.redeemCode(code)
            assertEquals(developerPackage, result is RedeemCodeResult.MascotUnlocked)
            val theme = GameCatalog.themeIdsForMascot(mascotId).first()
            dao.insertUnlockedRewards(
                listOf(UnlockedRewardEntity(mascotId), UnlockedRewardEntity(marker), UnlockedRewardEntity(theme))
            )
            dao.upsertProfile(
                dao.currentProfile().copy(equippedMascotId = mascotId, equippedThemeId = theme)
            )
            repo.ensureInitialized()
            assertEquals(if (developerPackage) mascotId else "mascot_pip", dao.currentProfile().equippedMascotId)
            assertEquals(if (developerPackage) theme else GameCatalog.DEFAULT_THEME_ID, dao.currentProfile().equippedThemeId)
            val mascot = GameCatalog.mascots.first { it.id == mascotId }
            val today = repo.currentEpochDay()
            assertEquals(developerPackage, GameCatalog.isMascotVisibleInShop(mascot, true, today, today))
        }
    }

    // -------------------------------------------------------------------------
    // 8. Batch 1: Compact Currency, Season 2 Gating, Gems & Economy Balance
    // -------------------------------------------------------------------------

    @Test
    fun formatCompactCurrency_formatsThousandsAndMillionsCleanly() {
        assertEquals("0", formatCompactCurrency(0))
        assertEquals("999", formatCompactCurrency(999))
        assertEquals("1K", formatCompactCurrency(1_000))
        assertEquals("1.8K", formatCompactCurrency(1_850))
        assertEquals("99.9K", formatCompactCurrency(99_900))
        assertEquals("125K", formatCompactCurrency(125_400))
        assertEquals("1M", formatCompactCurrency(1_000_000))
        assertEquals("1.2M", formatCompactCurrency(1_250_000))
        assertEquals("1,850", formatExactCurrency(1_850))
        assertEquals("99,900", formatExactCurrency(99_900))
    }

    @Test
    fun season2Gating_exposesSeason1Chapters1To12WhilePreservingFullCatalog() {
        assertFalse(QuestCampaignCatalog.SEASON_2_ENABLED)
        assertEquals(12, QuestCampaignCatalog.activeMaxChapter)
        assertEquals(98, GameCatalog.activeQuestNodes.size)
        assertEquals(12, GameCatalog.activeChapterChests.size)
        assertEquals(170, GameCatalog.questNodes.size)
        assertEquals(20, GameCatalog.chapterChests.size)

        val lastSeason1Node = GameCatalog.activeQuestNodes.last()
        assertEquals(12, lastSeason1Node.chapter)
        assertEquals(null, QuestCampaignCatalog.nextActiveNodeAfter(lastSeason1Node.id))
        assertTrue(QuestCampaignCatalog.nextNodeAfter(lastSeason1Node.id)?.chapter == 13)
    }

    @Test
    fun streakRewardsAndMilestones_grantGemsOncePerDayAndNeverMultipliedByMascotPerk() = runBlocking {
        val today = repo.currentEpochDay()
        // Set up Day 2 streak with Freya equipped (+25% coins/XP perk must NOT boost Gems!)
        dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.FROST_QUEEN_MASCOT_ID))
        dao.upsertProfile(
            UserProfileEntity(
                equippedMascotId = GameCatalog.FROST_QUEEN_MASCOT_ID,
                currentStreak = 2,
                bestStreak = 2,
                lastPlayedEpochDay = today - 1L,
                lastStreakRewardEpochDay = today - 1L,
                frostEventFirstSeenEpochDay = today
            )
        )

        // Day 3 streak -> +5 Gems (exact, NOT 6 from +25% perk)
        val day3 = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 10,
            wrongCount = 0,
            score = 300,
            maxCombo = 10,
            peakTier = 1,
            attempts = emptyList()
        )
        assertEquals(5, day3.gemsEarned)
        assertEquals(5, dao.currentProfile().sparkGems)

        // Playing again on the same day must NOT double-award Day 3 streak Gems
        val sameDayRepeat = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 10,
            wrongCount = 0,
            score = 300,
            maxCombo = 10,
            peakTier = 1,
            attempts = emptyList()
        )
        assertEquals(0, sameDayRepeat.gemsEarned)
        assertEquals(5, dao.currentProfile().sparkGems)

        // Day 30 milestone -> Day 2 in cycle (+40c, 0 cycle gems) + 30-day milestone (+45 Gems & +1 Freeze)
        dao.upsertProfile(
            dao.currentProfile().copy(
                currentStreak = 29,
                bestStreak = 29,
                streakFreezes = 1,
                lastPlayedEpochDay = today - 1L,
                lastStreakRewardEpochDay = today - 1L,
                claimedStreakMilestones = "14"
            )
        )
        val day30 = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 10,
            wrongCount = 0,
            score = 300,
            maxCombo = 10,
            peakTier = 1,
            attempts = emptyList()
        )
        assertEquals(45, day30.gemsEarned)
        assertEquals(50, dao.currentProfile().sparkGems)
        assertEquals(2, dao.currentProfile().streakFreezes)
        assertTrue(dao.currentProfile().claimedStreakMilestones.contains("30"))
    }

    @Test
    fun chapterChestAndWeeklyMissions_grantExpectedGems() = runBlocking {
        repo.ensureInitialized()
        // Start comfortably at Lv 6 so XP from chest/missions stays inside Lv 6..9
        dao.upsertProfile(dao.currentProfile().copy(level = 6, xp = 1_500))
        val chest = GameCatalog.activeChapterChests.first()
        assertEquals(10, chest.rewardGems)
        assertFalse(repo.claimChapterChest(chest))
        GameCatalog.activeQuestNodes.filter { it.chapter == chest.chapter }.forEach {
            dao.upsertQuestProgress(QuestProgressEntity(it.id, 3, 1000, 100))
        }
        assertTrue(repo.claimChapterChest(chest))
        assertEquals(10, dao.currentProfile().sparkGems)

        // Claiming all 3 weekly missions grants +10 Gems once for the week
        val weekly = dao.getAllMissionsOnce().filter { it.periodType == "WEEKLY" }
        assertEquals(3, weekly.size)
        weekly.forEach { m -> dao.upsertDailyMission(m.copy(currentCount = m.targetCount)) }

        val (ok1, g1) = repo.claimMissionWithBonus(weekly[0])
        val (ok2, g2) = repo.claimMissionWithBonus(weekly[1])
        val (ok3, g3) = repo.claimMissionWithBonus(weekly[2])
        assertTrue(ok1 && ok2 && ok3)
        assertEquals(0, g1)
        assertEquals(0, g2)
        assertEquals(GameCatalog.WEEKLY_ALL_MISSIONS_GEMS, g3)
        assertEquals(20, dao.currentProfile().sparkGems)
    }

    @Test
    fun levelFiveMilestone_grantsTenGemsWithoutMascotMultiplier() = runBlocking {
        repo.ensureInitialized()
        val today = repo.currentEpochDay()
        // Compute XP right below Level 5 so a single session crosses Level 5
        var xpJustBelowLv5 = 0
        while (GameCatalog.calculateLevelFromXp(xpJustBelowLv5 + 1).first < 5) {
            xpJustBelowLv5++
        }
        dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.FROST_QUEEN_MASCOT_ID))
        dao.upsertProfile(
            dao.currentProfile().copy(
                equippedMascotId = GameCatalog.FROST_QUEEN_MASCOT_ID,
                level = 4,
                xp = xpJustBelowLv5,
                sparkGems = 0,
                lastStreakRewardEpochDay = today
            )
        )

        val result = repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 10,
            wrongCount = 0,
            score = 300,
            maxCombo = 10,
            peakTier = 1,
            attempts = emptyList()
        )
        assertTrue(result.leveledUp)
        assertEquals(5, result.newLevel)
        assertEquals(GameCatalog.LEVEL_FIVE_MILESTONE_GEMS, result.gemsEarned)
        assertEquals(GameCatalog.LEVEL_FIVE_MILESTONE_GEMS, dao.currentProfile().sparkGems)
    }

    @Test
    fun economyRebalance_capsBotDailyFirstWinsAndGrantsDailyArcadeAndSplitDuelBonuses() = runBlocking {
        repo.ensureInitialized()
        val today = repo.currentEpochDay()
        dao.upsertProfile(dao.currentProfile().copy(lastStreakRewardEpochDay = today))

        // Beat 4 unique bots on the same day -> first 3 get first-win bonus, 4th gets repeat bonus
        val bots = GameCatalog.bots.take(4)
        val botResults = bots.map { bot ->
            repo.recordCompletedSession(
                mode = GameMode.BOT_DUEL,
                difficulty = Difficulty.MEDIUM,
                durationSeconds = 60,
                elapsedSeconds = 60,
                correctCount = 15,
                wrongCount = 0,
                score = 900,
                maxCombo = 15,
                peakTier = 2,
                attempts = emptyList(),
                botId = bot.id,
                botScore = 400
            )
        }
        assertTrue(botResults[0].isFirstDailyBotWin)
        assertTrue(botResults[1].isFirstDailyBotWin)
        assertTrue(botResults[2].isFirstDailyBotWin)
        assertFalse("4th unique bot win on same day should be capped to repeat reward", botResults[3].isFirstDailyBotWin)

        // Daily Arcade first-win bonus (+60c) triggers once per day
        val arcade1 = repo.recordCompletedSession(
            mode = GameMode.ARCADE_DROP,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 5,
            wrongCount = 0,
            score = 200,
            maxCombo = 5,
            peakTier = 1,
            attempts = emptyList()
        )
        val arcade2 = repo.recordCompletedSession(
            mode = GameMode.ARCADE_DROP,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 5,
            wrongCount = 0,
            score = 200,
            maxCombo = 5,
            peakTier = 1,
            attempts = emptyList()
        )
        assertEquals(GameCatalog.DAILY_ARCADE_FIRST_WIN_COINS, arcade1.coinsEarned - arcade2.coinsEarned)

        // Daily Split Duel bonus (+40c) triggers once per day
        assertEquals(GameCatalog.DAILY_SPLIT_DUEL_BONUS_COINS, repo.claimSplitDuelDailyBonus())
        assertEquals(0, repo.claimSplitDuelDailyBonus())

        // Streak Freeze rebalanced constants
        assertEquals(2, GameCatalog.STREAK_FREEZE_MAX)
        assertEquals(650, GameCatalog.STREAK_FREEZE_COST)
    }

    @Test
    fun perMascotCoats_noUniversalCoats_andStandardMascotsHaveAffordableCoinCoats() = runBlocking {
        repo.ensureInitialized()
        val coats = GameCatalog.rewards.filter { it.category == RewardCategory.COLOR }
        assertTrue(
            "Every coat besides color_default must belong to a specific mascot",
            coats.filter { it.id != "color_default" }.all { it.exclusiveMascotId != null }
        )

        val starterUnlocked = dao.observeUnlockedRewards().first().map { it.rewardId }.toSet()
        assertFalse("color_sky must not be auto-unlocked at start", "color_sky" in starterUnlocked)
        assertEquals("color_default", dao.currentProfile().equippedColorId)

        val standardMascots = listOf("mascot_pip", "mascot_mochi", "mascot_kibo", "mascot_astro", "mascot_bloop")
        standardMascots.forEach { mascotId ->
            val mascotCoats = coats.filter { it.exclusiveMascotId == mascotId }
            assertEquals("Expected 4 exclusive coats for $mascotId", 4, mascotCoats.size)
            assertEquals(listOf(150, 250, 380, 550), mascotCoats.map { it.costCoins }.sorted())
            assertTrue(mascotCoats.all { it.costGems == 0 })
        }
    }

    @Test
    fun gemPurchase_deductsGemsOnceAndBlocksWhenInsufficient() = runBlocking {
        repo.ensureInitialized()
        // Unlock Freya so her exclusive Gem coat & Gem theme are eligible
        dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.FROST_QUEEN_MASCOT_ID))
        dao.upsertProfile(dao.currentProfile().copy(sparkGems = 100))

        val gemCoat = GameCatalog.rewards.first { it.id == "color_midnight_glacier" } // 80 Gems
        val gemTheme = GameCatalog.rewards.first { it.id == GameCatalog.FROST_THEME_GLACIER_ID } // 120 Gems

        // 100 Gems cannot buy 120-Gem theme
        assertFalse(repo.purchaseOrEquipReward(gemTheme, alreadyUnlocked = false))
        assertEquals(100, dao.currentProfile().sparkGems)

        // Incompatible gear must never spend gems.
        assertFalse(repo.purchaseOrEquipReward(gemCoat, alreadyUnlocked = false))
        assertEquals(100, dao.currentProfile().sparkGems)
        dao.upsertProfile(dao.currentProfile().copy(equippedMascotId = GameCatalog.FROST_QUEEN_MASCOT_ID))
        assertTrue(repo.purchaseOrEquipReward(gemCoat, alreadyUnlocked = false))
        assertEquals(20, dao.currentProfile().sparkGems)
        assertEquals("color_midnight_glacier", dao.currentProfile().equippedColorId)

        // Re-equipping does not double-deduct Gems
        assertTrue(repo.purchaseOrEquipReward(gemCoat, alreadyUnlocked = true))
        assertEquals(20, dao.currentProfile().sparkGems)
    }

    @Test
    fun switchingMascots_savesAndRestoresEachMascotsEquippedCoat() = runBlocking {
        repo.ensureInitialized()
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = 5000))

        val rook = GameCatalog.getMascotById("mascot_pip")
        assertEquals("Rook", rook.name)
        assertEquals("Spark Raccoon", rook.speciesLabel)
        assertEquals(rook.id, dao.currentProfile().equippedMascotId)
        val mochi = GameCatalog.getMascotById("mascot_mochi")
        val rookGold = GameCatalog.rewards.first { it.id == "color_pip_gold" }
        val mochiBerry = GameCatalog.rewards.first { it.id == "color_mochi_berry" }

        // Equip Rook's Champion Gold coat
        assertTrue(repo.purchaseOrEquipReward(rookGold, alreadyUnlocked = false))
        assertEquals("mascot_pip", dao.currentProfile().equippedMascotId)
        assertEquals("color_pip_gold", dao.currentProfile().equippedColorId)

        // Unlock & switch to Mochi -> Mochi starts with Signature Coat (not Rook's coat!)
        assertTrue(repo.buyOrEquipMascot(mochi, alreadyUnlocked = false))
        assertEquals("mascot_mochi", dao.currentProfile().equippedMascotId)
        assertEquals("color_default", dao.currentProfile().equippedColorId)

        // Buy & equip Mochi's Berry Sorbet coat
        assertTrue(repo.purchaseOrEquipReward(mochiBerry, alreadyUnlocked = false))
        assertEquals("color_mochi_berry", dao.currentProfile().equippedColorId)

        // Switch back to Rook -> automatically restores Rook's Champion Gold coat
        assertTrue(repo.buyOrEquipMascot(rook, alreadyUnlocked = true))
        assertEquals("mascot_pip", dao.currentProfile().equippedMascotId)
        assertEquals("color_pip_gold", dao.currentProfile().equippedColorId)

        // Switch back to Mochi -> automatically restores Mochi's Berry Sorbet coat
        assertTrue(repo.buyOrEquipMascot(mochi, alreadyUnlocked = true))
        assertEquals("mascot_mochi", dao.currentProfile().equippedMascotId)
        assertEquals("color_mochi_berry", dao.currentProfile().equippedColorId)
        assertTrue(dao.currentProfile().mascotSavedCoats.contains("mascot_pip=color_pip_gold"))
        assertTrue(dao.currentProfile().mascotSavedCoats.contains("mascot_mochi=color_mochi_berry"))
    }

    @Test
    fun playCreditDoesNotRestoreSpentStarterCoins() = runBlocking {
        repo.ensureInitialized()
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = 40))
        assertTrue(repo.applyVerifiedPlayPurchase("legacy_credit", "pack_gems_starter", 0, 80, 100, 80, 0, 80))
        assertEquals(40, dao.currentProfile().sparkCoins)
        assertEquals(60, dao.currentProfile().spentCoins)
        assertEquals(80, dao.currentProfile().sparkGems)
    }

    @Test
    fun applyVerifiedPlayPurchase_isIdempotentAndReconcilesWithServerBalance() = runBlocking {
        repo.ensureInitialized()
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = 250, sparkGems = 15))

        val first = repo.applyVerifiedPlayPurchase(
            tokenHash = "sha256_token_abc",
            productId = "pack_gems_starter",
            coinsForToken = 0,
            gemsForToken = 80,
            serverSparkCoins = 100,
            serverSparkGems = 80,
            serverPurchasedCoins = 0,
            serverPurchasedGems = 80
        )
        assertTrue("First application of verified token must credit", first)
        assertEquals(250, dao.currentProfile().sparkCoins)
        assertEquals(95, dao.currentProfile().sparkGems)
        assertTrue(dao.isPurchaseTokenCredited("sha256_token_abc"))

        // Retry / crash-recovery with the same tokenHash must NOT double-credit
        val retry = repo.applyVerifiedPlayPurchase(
            tokenHash = "sha256_token_abc",
            productId = "pack_gems_starter",
            coinsForToken = 0,
            gemsForToken = 80,
            serverSparkCoins = 100,
            serverSparkGems = 80,
            serverPurchasedCoins = 0,
            serverPurchasedGems = 80
        )
        assertFalse("Duplicate tokenHash must be ignored", retry)
        assertEquals(95, dao.currentProfile().sparkGems)

        // New token where serverSparkCoins exceeds local balance adopts server ceiling
        val secondToken = repo.applyVerifiedPlayPurchase(
            tokenHash = "sha256_token_def",
            productId = "pack_coins_treasury",
            coinsForToken = 5000,
            gemsForToken = 0,
            serverSparkCoins = 6000,
            serverSparkGems = 80,
            serverPurchasedCoins = 5000,
            serverPurchasedGems = 80
        )
        assertTrue(secondToken)
        assertEquals(6000, dao.currentProfile().sparkCoins)
    }

    @Test
    fun observeCurrentWeekXp_countsOnlyActiveWeekAndExcludesPriorWeeks() = runBlocking {
        repo.ensureInitialized()
        val (weekStart, weekEnd) = repo.weekEpochDayRange()
        dao.upsertProfile(dao.currentProfile().copy(xp = 9999))

        dao.insertSessions(
            listOf(
                SessionHistoryEntity(
                    epochDay = weekStart,
                    mode = GameMode.SPEED_DRILL.name,
                    difficulty = Difficulty.MEDIUM.name,
                    durationSeconds = 60,
                    totalAnswered = 15,
                    correctCount = 14,
                    wrongCount = 1,
                    accuracyPercent = 93,
                    score = 500,
                    qpm = 14.0,
                    maxCombo = 10,
                    peakTier = 1,
                    xpEarned = 140,
                    coinsEarned = 30
                ),
                SessionHistoryEntity(
                    epochDay = weekEnd,
                    mode = GameMode.ARCADE_DROP.name,
                    difficulty = Difficulty.HARD.name,
                    durationSeconds = 60,
                    totalAnswered = 12,
                    correctCount = 10,
                    wrongCount = 2,
                    accuracyPercent = 83,
                    score = 420,
                    qpm = 10.0,
                    maxCombo = 7,
                    peakTier = 1,
                    xpEarned = 110,
                    coinsEarned = 25
                ),
                SessionHistoryEntity(
                    epochDay = weekStart - 1L,
                    mode = GameMode.SPEED_DRILL.name,
                    difficulty = Difficulty.EXPERT.name,
                    durationSeconds = 60,
                    totalAnswered = 30,
                    correctCount = 30,
                    wrongCount = 0,
                    accuracyPercent = 100,
                    score = 1800,
                    qpm = 30.0,
                    maxCombo = 30,
                    peakTier = 3,
                    xpEarned = 750,
                    coinsEarned = 90
                )
            )
        )

        assertEquals(250, repo.observeCurrentWeekXp().first())
        assertEquals(2, dao.getSessionsForWeekOnce(weekStart, weekEnd).size)
    }

    @Test
    fun mathExpressionEvaluator_evaluatesAllSupportedFormats() {
        assertEquals(57, MathExpressionEvaluator.evaluate("23 + 34"))
        assertEquals(29, MathExpressionEvaluator.evaluate("71 − 42"))
        assertEquals(144, MathExpressionEvaluator.evaluate("12 × 12"))
        assertEquals(16, MathExpressionEvaluator.evaluate("144 ÷ 9"))
        assertEquals(576, MathExpressionEvaluator.evaluate("24²"))
        assertEquals(1728, MathExpressionEvaluator.evaluate("12³"))
        assertEquals(10, MathExpressionEvaluator.evaluate("12.5% of 80"))
        assertEquals(25, MathExpressionEvaluator.evaluate("√625"))
        assertEquals(12, MathExpressionEvaluator.evaluate("³√1728"))
        assertEquals(27, MathExpressionEvaluator.evaluate("? + 15 = 42"))
        assertEquals(31, MathExpressionEvaluator.evaluate("50 − ? = 19"))
        assertEquals(12, MathExpressionEvaluator.evaluate("? × 8 = 96"))
        assertEquals(12, MathExpressionEvaluator.evaluate("144 ÷ ? = 12"))
        assertEquals(100, MathExpressionEvaluator.evaluate("(12 + 8) × 5"))
        assertEquals(40, MathExpressionEvaluator.evaluate("9 × 6 − 14"))
        assertEquals(20, MathExpressionEvaluator.evaluate("72 ÷ 8 + 11"))
    }

    @Test
    fun walletLedger_tracksEarnSpendAndAtomicPurchaseReconciliation() = runBlocking {
        repo.ensureInitialized()
        val initial = dao.currentProfile()
        assertEquals(100, initial.sparkCoins)
        assertEquals(0, initial.earnedCoins)
        assertEquals(0, initial.spentCoins)

        // Earn coins via session
        repo.recordCompletedSession(
            mode = GameMode.SPEED_DRILL,
            difficulty = Difficulty.MEDIUM,
            durationSeconds = 60,
            elapsedSeconds = 60,
            correctCount = 20,
            wrongCount = 0,
            score = 800,
            maxCombo = 20,
            peakTier = 2,
            attempts = emptyList()
        )
        val afterSession = dao.currentProfile()
        assertTrue(afterSession.earnedCoins > 0)
        assertEquals(
            100 + afterSession.purchasedCoinsSynced + afterSession.earnedCoins - afterSession.spentCoins,
            afterSession.sparkCoins
        )

        // Earn training bonus and spend coins on Streak Freeze
        repeat(4) { repo.grantTrainingBonus(coins = 175, xp = if (it < 2) 13 else 12, solvedCount = 70) }
        assertTrue(repo.buyStreakFreeze().first)
        val afterSpend = dao.currentProfile()
        assertEquals(GameCatalog.STREAK_FREEZE_COST, afterSpend.spentCoins)
        assertEquals(
            100 + afterSpend.purchasedCoinsSynced + afterSpend.earnedCoins - afterSpend.spentCoins,
            afterSpend.sparkCoins
        )

        // Atomic verified Play purchase updates purchasedCoinsSynced / purchasedGemsSynced cleanly
        val credited = repo.applyVerifiedPlayPurchase(
            tokenHash = "sha256_ledger_test_1",
            productId = "pack_gems_starter",
            coinsForToken = 0,
            gemsForToken = 80,
            serverSparkCoins = afterSpend.sparkCoins,
            serverSparkGems = 80,
            serverPurchasedCoins = 0,
            serverPurchasedGems = 80
        )
        assertTrue(credited)
        val afterPurchase = dao.currentProfile()
        assertEquals(80, afterPurchase.purchasedGemsSynced)
        assertEquals(80, afterPurchase.sparkGems)
        assertEquals(afterSpend.sparkCoins, afterPurchase.sparkCoins)

        // Spend 20 gems via reconcileCloudWallet simulation / prestige or reward
        repo.reconcileCloudWallet(
            serverSparkCoins = afterPurchase.sparkCoins,
            serverSparkGems = 60,
            serverPurchasedCoins = 0,
            serverPurchasedGems = 80,
            serverEarnedCoins = afterPurchase.earnedCoins,
            serverSpentCoins = afterPurchase.spentCoins,
            serverEarnedGems = 0,
            serverSpentGems = 20
        )
        val afterSync = dao.currentProfile()
        assertEquals(20, afterSync.spentGems)
        assertEquals(60, afterSync.sparkGems)
    }

    @Test
    fun emailValidation_acceptsValidAndRejectsInvalidAddresses() {
        assertTrue(isValidEmailFormat("player@potatomath.app"))
        assertTrue(isValidEmailFormat("  alex.dev+test@gmail.com  "))
        assertFalse(isValidEmailFormat(""))
        assertFalse(isValidEmailFormat("player@"))
        assertFalse(isValidEmailFormat("player.potatomath.app"))
        assertFalse(isValidEmailFormat("player@domain"))
    }

    @Test
    fun switchingCompanionsKeepsSeparateXpAndOneDailyCoinReward() = runBlocking {
        repo.ensureInitialized()
        dao.insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))
        dao.upsertProfile(dao.currentProfile().copy(mascotBonds = "mascot_pip=720"))
        assertTrue(repo.highFiveMascot().first)
        assertTrue(repo.buyOrEquipMascot(GameCatalog.getMascotById("mascot_mochi"), true))
        assertEquals("mascot_pip=740", dao.currentProfile().mascotBonds)
        assertFalse(repo.highFiveMascot().first)
        assertEquals("mascot_mochi=3,mascot_pip=740", dao.currentProfile().mascotBonds)
        assertTrue(repo.buyOrEquipMascot(GameCatalog.getMascotById("mascot_pip"), true))
        assertFalse(repo.highFiveMascot().first)
        assertEquals("mascot_mochi=3,mascot_pip=743", dao.currentProfile().mascotBonds)
    }

    @Test
    fun offlineWelcomeAndCompanionCoinsHaveLedgerEntries() = runBlocking {
        repo.ensureInitialized()
        val startingCoins = dao.currentProfile().sparkCoins

        assertTrue(repo.completeOnboarding("Solver", 10, false, 19, 0))
        assertTrue(repo.highFiveMascot().first)
        assertFalse(repo.highFiveMascot().first)
        val xpBeforeReplay = dao.currentProfile().xp
        repo.resetOnboardingForReplay()
        assertTrue(repo.completeOnboarding("Solver", 10, false, 19, 0))

        assertEquals(xpBeforeReplay, dao.currentProfile().xp)
        val rewards = repo.pendingCurrencyEvents().filter {
            it.sourceType == "ONBOARDING_WELCOME" || it.sourceType == "HIGH_FIVE"
        }
        assertEquals(2, rewards.size)
        assertEquals(dao.currentProfile().sparkCoins - startingCoins, rewards.sumOf { it.coinsDelta })
    }

    @Test
    fun currencyEventLedger_recordsEventsAndPreventsDoubleClaims() = runBlocking {
        repo.ensureInitialized()
        repeat(4) { repo.grantTrainingBonus(coins = 175, xp = if (it < 2) 13 else 12, solvedCount = 70) }
        assertTrue(repo.buyStreakFreeze().first)

        val chest = GameCatalog.activeChapterChests.first()
        assertFalse(repo.claimChapterChest(chest))
        GameCatalog.activeQuestNodes.filter { it.chapter == chest.chapter }.forEach {
            dao.upsertQuestProgress(QuestProgressEntity(it.id, 3, 1000, 100))
        }
        assertTrue(repo.claimChapterChest(chest))
        assertFalse("Duplicate chest claim must be rejected", repo.claimChapterChest(chest))

        val events = repo.pendingCurrencyEvents()
        assertEquals(700, events.filter { it.sourceType == "TRAINING_BONUS" }.sumOf { it.coinsDelta })
        assertTrue(events.any { it.direction == "SPEND" && it.sourceType == "STREAK_FREEZE_BUY" && it.coinsDelta == GameCatalog.STREAK_FREEZE_COST })
        assertEquals(1, events.count { it.sourceType == "CHAPTER_CHEST" && it.sourceId == chest.chestId })
        assertEquals(events.size, events.map { it.eventId }.toSet().size)
    }

    @Test
    fun playPurchaseLifecycle_handlesPendingToVerifiedAndRefundDeficit() = runBlocking {
        repo.ensureInitialized()
        // 1. Record PENDING without crediting balance
        repo.recordPendingPlayPurchase(tokenHash = "tok_pending_1", productId = "pack_gems_starter")
        assertEquals(0, dao.currentProfile().sparkGems)
        assertEquals("PENDING", dao.getCreditedPurchaseOnce("tok_pending_1")?.purchaseState)

        // 2. Payment clears -> VERIFIED purchase credits 80 gems atomically
        val credited = repo.applyVerifiedPlayPurchase(
            tokenHash = "tok_pending_1",
            productId = "pack_gems_starter",
            coinsForToken = 0,
            gemsForToken = 80,
            serverSparkCoins = 100,
            serverSparkGems = 80,
            serverPurchasedCoins = 0,
            serverPurchasedGems = 80
        )
        assertTrue(credited)
        assertEquals(80, dao.currentProfile().sparkGems)
        assertEquals("VERIFIED", dao.getCreditedPurchaseOnce("tok_pending_1")?.purchaseState)

        // 3. Re-recovery does not double-credit
        assertFalse(
            repo.applyVerifiedPlayPurchase(
                tokenHash = "tok_pending_1",
                productId = "pack_gems_starter",
                coinsForToken = 0,
                gemsForToken = 80,
                serverSparkCoins = 100,
                serverSparkGems = 80,
                serverPurchasedCoins = 0,
                serverPurchasedGems = 80
            )
        )
        assertEquals(80, dao.currentProfile().sparkGems)

        // 4. Spend 50 gems, then refund purchase -> remaining gems go to 0 and 50 deficit becomes heldGems
        dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.FROST_QUEEN_MASCOT_ID))
        dao.upsertProfile(dao.currentProfile().copy(equippedMascotId = GameCatalog.FROST_QUEEN_MASCOT_ID, sparkGems = 80, earnedGems = 0, spentGems = 0))
        val gemReward = GameCatalog.rewards.first { it.costGems in 1..80 && it.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID }
        assertTrue(repo.purchaseOrEquipReward(gemReward, alreadyUnlocked = false))

        assertTrue(repo.applyRefundedPlayPurchase(tokenHash = "tok_pending_1", productId = "pack_gems_starter"))
        val afterRefund = dao.currentProfile()
        assertEquals("REFUNDED", dao.getCreditedPurchaseOnce("tok_pending_1")?.purchaseState)
        assertEquals(0, afterRefund.purchasedGemsSynced)
        assertEquals(0, afterRefund.sparkGems)
        assertEquals(gemReward.costGems, afterRefund.heldGems)
    }

    @Test
    fun playCreditDoesNotUndoAPendingOfflineSpend() = runBlocking {
        repo.ensureInitialized()
        dao.upsertProfile(dao.currentProfile().copy(sparkCoins = 1100, earnedCoins = 1000))
        assertTrue(repo.buyStreakFreeze().first)
        val afterSpend = dao.currentProfile().sparkCoins
        assertTrue(repo.applyVerifiedPlayPurchase("coins", "pack_coins_treasury", 5000, 0, 6100, 0, 5000, 0))
        assertEquals(afterSpend + 5000, dao.currentProfile().sparkCoins)
    }

    @Test
    fun refundPreservesOtherDeviceCreditsAndRejectsLateVerification() = runBlocking {
        repo.ensureInitialized()
        val sku = "pack_gems_starter"
        suspend fun verify() = repo.applyVerifiedPlayPurchase("local", sku, 0, 80, 100, 300, 0, 300)
        assertTrue(verify())
        assertTrue(repo.applyRefundedPlayPurchase("local", sku))
        assertEquals(220, dao.currentProfile().sparkGems)
        assertFalse(dao.isPurchaseTokenCredited("local"))
        assertFalse(verify())
        assertEquals("REFUNDED", dao.getCreditedPurchaseOnce("local")?.purchaseState)
        repo.recordPendingPlayPurchase("canceled", sku)
        assertTrue(repo.applyRefundedPlayPurchase("canceled", sku))
        assertEquals(220, dao.currentProfile().purchasedGemsSynced)
        assertEquals(220, dao.currentProfile().sparkGems)
    }

    @Test
    fun reconcileServerWallet_preservesConcurrentLocalPendingEvents() = runBlocking {
        repo.ensureInitialized()
        repo.grantTrainingBonus(coins = 100, xp = 10, solvedCount = 50)
        val initialEventIds = repo.pendingCurrencyEvents().map { it.eventId }.toSet()
        val oldRevision = dao.currentProfile().localRevision

        // Concurrent gameplay occurs while network sync request is in flight
        repo.grantTrainingBonus(coins = 50, xp = 10, solvedCount = 25)
        val concurrentEvent = repo.pendingCurrencyEvents().first { it.eventId !in initialEventIds }

        val revisionMatched = repo.reconcileServerWallet(
            expectedRevision = oldRevision,
            acceptedEventIds = initialEventIds,
            heldEventIds = emptySet(),
            serverSparkCoins = 200,
            serverSparkGems = 0,
            serverPurchasedCoins = 0,
            serverPurchasedGems = 0,
            serverEarnedCoins = 100,
            serverSpentCoins = 0,
            serverEarnedGems = 0,
            serverSpentGems = 0,
            serverHeldCoins = 0,
            serverHeldGems = 0,
            serverHeldReason = "",
            hasOverspendConflict = false
        )

        assertFalse("Concurrent write must report revision advance", revisionMatched)
        val updated = dao.currentProfile()
        assertEquals(150, updated.earnedCoins)
        assertEquals(250, updated.sparkCoins)
        val remainingPending = repo.pendingCurrencyEvents()
        assertEquals(listOf(concurrentEvent.eventId), remainingPending.map { it.eventId })
    }

    @Test
    fun rollbackConflictingSpends_revokesUnlockAndRebalancesWallet() = runBlocking {
        repo.ensureInitialized()
        dao.insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))
        dao.upsertProfile(dao.currentProfile().copy(equippedMascotId = "mascot_mochi", sparkCoins = 1000, earnedCoins = 900))
        val mochiBow = GameCatalog.rewards.first { it.id == "hat_mochi_bow" }
        assertTrue(repo.purchaseOrEquipReward(mochiBow, alreadyUnlocked = false))
        val spendEvent = repo.pendingCurrencyEvents().last { it.direction == "SPEND" && it.sourceId == mochiBow.id }

        repo.rollbackConflictingSpends(
            revertedEventIds = setOf(spendEvent.eventId),
            revokedRewardIds = setOf(mochiBow.id),
            streakFreezeRefundCount = 0,
            prestigeStarRefundCount = 0,
            serverSparkCoins = 1000,
            serverSparkGems = 0,
            serverPurchasedCoins = 0,
            serverPurchasedGems = 0,
            serverEarnedCoins = 900,
            serverSpentCoins = 0,
            serverEarnedGems = 0,
            serverSpentGems = 0
        )

        assertFalse(dao.isRewardUnlocked(mochiBow.id))
        assertEquals("hat_none", dao.currentProfile().equippedHatId)
        assertEquals(1000, dao.currentProfile().sparkCoins)
        assertFalse(dao.currentProfile().pendingSpendConflict)
    }

    @Test
    fun lateWalletRepliesCannotChangeTheNextAccount() = runBlocking {
        repo.ensureInitialized()
        val before = dao.currentProfile().copy(ownerUid = "bob", sparkCoins = 425)
        dao.upsertProfile(before)
        dao.insertUnlockedReward(UnlockedRewardEntity("hat_red"))
        val undo = runCatching {
            dao.rollbackSpentEventsAtomically(emptySet(), setOf("hat_red"), 0, 0,
                100, 0, 0, 0, 0, 0, 0, 0, expectedOwnerUid = "alice")
        }
        assertTrue(undo.exceptionOrNull() is IllegalStateException)
        val sync = runCatching {
            dao.reconcileServerWalletAtomically(before.localRevision, emptySet(), emptySet(),
                100, 0, 0, 0, 0, 0, 0, 0, 0, 0, "", false, expectedOwnerUid = "alice")
        }
        assertTrue(sync.exceptionOrNull() is IllegalStateException)
        assertEquals(before, dao.currentProfile())
        assertTrue(dao.isRewardUnlocked("hat_red"))
    }

    @Test
    fun resetLocalForAccountSwitch_clearsPreviousUsersRecords() = runBlocking {
        repo.ensureInitialized()
        dao.upsertProfile(dao.currentProfile().copy(ownerUid = "uid_alice"))
        repo.grantTrainingBonus(coins = 200, xp = 120, solvedCount = 100)
        dao.insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))
        dao.upsertMistake(
            MistakeRecordEntity(
                expression = "7 × 8",
                correctAnswer = 56,
                lastWrongAnswer = "54",
                operation = OperationType.MUL.name
            )
        )

        repo.resetLocalForAccountSwitch("uid_bob")

        val profile = dao.currentProfile()
        assertEquals("uid_bob", profile.ownerUid)
        assertEquals(100, profile.sparkCoins)
        assertEquals(0, profile.xp)
        assertFalse(dao.isRewardUnlocked("mascot_mochi"))
        assertTrue(dao.getAllMistakesOnce().isEmpty())
        assertTrue(repo.pendingCurrencyEvents().isEmpty())
    }

    @Test
    fun detachDeletedCloudProfileLocally_preservesProgressAndSanitizesWalletForOffline() = runBlocking {
        repo.ensureInitialized()
        dao.upsertProfile(dao.currentProfile().copy(ownerUid = "uid_deleted"))
        dao.insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))
        dao.insertCreditedPurchase(
            CreditedPurchaseEntity(
                tokenHash = "tok_1",
                productId = "coins_small",
                coinsCredited = 500,
                gemsCredited = 0,
                purchaseState = "VERIFIED"
            )
        )
        dao.upsertCurrencyEvents(
            listOf(
                CurrencyChangeEventEntity(
                    eventId = "earn_1",
                    direction = "EARN",
                    sourceType = "QUIZ_REWARD",
                    sourceId = "s1",
                    coinsDelta = 150,
                    epochDay = 10L,
                    createdAtMillis = 100L,
                    syncStatus = "ACCEPTED"
                ),
                CurrencyChangeEventEntity(
                    eventId = "spend_iap_1",
                    direction = "SPEND",
                    sourceType = "MASCOT_PURCHASE",
                    sourceId = "mascot_mochi",
                    coinsDelta = 400,
                    epochDay = 10L,
                    createdAtMillis = 200L,
                    syncStatus = "ACCEPTED"
                ),
                CurrencyChangeEventEntity(
                    eventId = "held_1",
                    direction = "EARN",
                    sourceType = "QUIZ_REWARD",
                    sourceId = "s2",
                    coinsDelta = 9999,
                    epochDay = 10L,
                    createdAtMillis = 300L,
                    syncStatus = "HELD"
                )
            )
        )
        dao.upsertProfile(
            dao.currentProfile().copy(
                xp = 250,
                sparkCoins = 400,
                purchasedCoinsSynced = 500,
                heldCoins = 9999,
                heldReason = "Review",
                pendingSpendConflict = true
            )
        )

        dao.detachDeletedCloudProfileLocally()

        val profile = dao.currentProfile()
        assertEquals("", profile.ownerUid)
        assertEquals(250, profile.xp)
        assertEquals(400, profile.sparkCoins)
        assertEquals(0, profile.purchasedCoinsSynced)
        assertEquals(0, profile.heldCoins)
        assertEquals("", profile.heldReason)
        assertFalse(profile.pendingSpendConflict)
        assertTrue(dao.isRewardUnlocked("mascot_mochi"))
        assertTrue(dao.getAllCreditedPurchasesOnce().isEmpty())

        val detachedEvents = dao.getAllCurrencyEventsOnce()
        // starter(100) + earn_1(150) = 250, so spend_iap_1(400) and HELD event are excluded from PENDING replay
        assertEquals(listOf("earn_1"), detachedEvents.map { it.eventId })
        assertEquals("PENDING", detachedEvents.single().syncStatus)
    }

    @Test
    fun detachCurrencyEventsForOffline_capsAcceptedSpendsToAvailableEarnedPool() {
        val result = detachCurrencyEventsForOffline(
            listOf(
                CurrencyChangeEventEntity("e1", "EARN", "QUIZ_REWARD", "q1", coinsDelta = 200, createdAtMillis = 1L, syncStatus = "ACCEPTED"),
                CurrencyChangeEventEntity("s1", "SPEND", "REWARD_PURCHASE", "hat_1", coinsDelta = 250, createdAtMillis = 2L, syncStatus = "ACCEPTED"),
                CurrencyChangeEventEntity("s2", "SPEND", "REWARD_PURCHASE", "hat_2", coinsDelta = 100, createdAtMillis = 3L, syncStatus = "ACCEPTED"),
                CurrencyChangeEventEntity("r1", "SPEND", "REWARD_PURCHASE", "hat_3", coinsDelta = 50, createdAtMillis = 4L, syncStatus = "REVERTED")
            )
        )

        // 100 starter + 200 e1 = 300 available; s1(250) fits, s2(100) exceeds remaining 50, r1 is REVERTED.
        assertEquals(listOf("e1", "s1"), result.map { it.eventId })
        assertTrue(result.all { it.syncStatus == "PENDING" })
    }

    @Test
    fun isSameProgressSnapshot_matchesIdenticalProgressAndDetectsDivergence() {
        val local = UserProfileEntity(
            xp = 1200,
            level = 9,
            totalSolved = 85,
            totalCorrect = 80,
            bestStreak = 6,
            bestScore = 450,
            sparkCoins = 720,
            sparkGems = 15
        )
        val matchingCloud = UserCloudBackup(
            xp = 1200L,
            level = 9L,
            totalSolved = 85L,
            totalCorrect = 80L,
            bestStreak = 6L,
            bestScore = 450L,
            sparkCoins = 720L,
            sparkGems = 15L
        )
        val divergedCloud = matchingCloud.copy(xp = 1500L, level = 10L)

        assertTrue(isSameProgressSnapshot(local, matchingCloud))
        assertFalse(isSameProgressSnapshot(local.copy(mascotBonds = "mascot_pip=20"), matchingCloud))
        assertTrue(isSameProgressSnapshot(local, matchingCloud.copy(sparkCoins = 1020L, sparkGems = 30L)))
        assertFalse(isSameProgressSnapshot(local, divergedCloud))
    }

    @Test
    fun buildOfferDiscountDisplay_returnsFormattedFullPriceAndBadgeForPlayDiscount() {
        val (fullPricePct, pctBadge) = buildOfferDiscountDisplay(
            priceAmountMicros = 79_000_000L,
            fullPriceMicros = 129_000_000L,
            currencyCode = "INR",
            percentageDiscount = 39,
            formattedDiscountAmount = null
        )
        assertFalse(fullPricePct.isNullOrBlank())
        assertTrue(fullPricePct!!.contains("129"))
        assertEquals("39% OFF", pctBadge)

        val (_, amtBadge) = buildOfferDiscountDisplay(
            priceAmountMicros = 1_990_000L,
            fullPriceMicros = 2_990_000L,
            currencyCode = "USD",
            percentageDiscount = null,
            formattedDiscountAmount = "$1.00"
        )
        assertEquals("SAVE $1.00", amtBadge)

        val (noneFull, noneBadge) = buildOfferDiscountDisplay(
            priceAmountMicros = 990_000L,
            fullPriceMicros = null,
            currencyCode = "USD",
            percentageDiscount = null,
            formattedDiscountAmount = null
        )
        assertEquals(null, noneFull)
        assertEquals(null, noneBadge)
    }

    @Test
    fun storePackCatalog_includesStarterBundleWithGemsAndCoins() {
        val bundle = StorePackCatalog.byProductId("pack_bundle_starter")
        assertTrue(bundle != null)
        assertEquals(50, bundle!!.gemsGranted)
        assertEquals(2000, bundle.coinsGranted)
        assertEquals(5, StorePackCatalog.packs.size)
    }

    @Test
    fun prioritizeClaimedChests_keepsChapterChestsAndNewestDailyMilestones() {
        val chapterChests = listOf("ch1_bronze", "ch1_silver", "ch1_gold")
        val dailyChests = (1L..120L).map { day -> "daily_milestone_${20000L + day}_1" }
        val prioritized = prioritizeClaimedChests(dailyChests + chapterChests, maxCount = 100)
        assertEquals(100, prioritized.size)
        assertTrue(prioritized.containsAll(chapterChests))
        assertTrue(prioritized.contains("daily_milestone_20120_1"))
        assertFalse(prioritized.contains("daily_milestone_20001_1"))
    }

    @Test
    fun remoteControlsAreIndependentAndExpiredFlagsCloseBothFeatures() {
        val checkout = RemoteFeatureFlags(storeCurrencyPacksEnabled = true)
        assertEquals(checkout, checkout.forRelease(true, 100L, 110L))
        assertEquals(RemoteFeatureFlags(), checkout.forRelease(false, 100L, 110L))
        val league = RemoteFeatureFlags(weeklyLeaderboardEnabled = true)
        assertEquals(league, league.forRelease(false, 100L, 110L))
        val both = checkout.copy(weeklyLeaderboardEnabled = true)
        assertEquals(RemoteFeatureFlags(), both.forRelease(true, 100L, 1_000_000L))
        assertEquals(RemoteFeatureFlags(), both.forRelease(true, 0L, 110L))
        assertEquals(RemoteFeatureFlags(), both.forRelease(true, 120L, 110L))
    }

    @Test
    fun remoteFeatureFlags_keepStorePacksAndLeaderboardOptIn() {
        val defaults = RemoteFeatureFlags()
        assertFalse(defaults.storeCurrencyPacksEnabled)
        assertFalse(defaults.weeklyLeaderboardEnabled)
        assertFalse(defaults.potatoLeague)
        val trial = defaults.copy(potatoLeague = true)
        assertFalse(trial.forRelease(true, 100L, 110L).potatoLeague)
        assertTrue(trial.copy(weeklyLeaderboardEnabled = true).forRelease(false,100L,110L).potatoLeague)
        assertFalse(trial.copy(weeklyLeaderboardEnabled = true).forRelease(true,100L,999999L).potatoLeague)
    }

    @Test
    fun storeCheckout_requiresLivePriceAndBlocksWhileAnotherCheckoutIsOpen() {
        val id = "pack_bundle_starter"
        val offer = StoreProductOffer(id, "₹99.00", isAvailableInPlay = true)
        val ready = BillingUiState(isBillingReady = true, ordersUnavailable = false, offers = mapOf(id to offer))

        assertFalse(BillingUiState(isBillingReady = true, offers = mapOf(id to offer)).canStartCheckout(id))
        assertFalse(ready.copy(checkoutPaused = true).canStartCheckout(id))
        assertFalse(ready.copy(checkingOrders = true).canStartCheckout(id))
        assertTrue(ready.canStartCheckout(id))
        assertFalse(ready.canStartCheckout("pack_coins_treasury"))
        assertFalse(ready.copy(isBillingReady = false).canStartCheckout(id))
        assertFalse(ready.copy(isLoadingOffers = true).canStartCheckout(id))
        assertFalse(ready.copy(ordersUnavailable = true).canStartCheckout(id))
        assertFalse(ready.copy(verifyingProductIds = setOf(id)).canStartCheckout(id))
        assertFalse(ready.copy(pendingProductIds = setOf(id)).canStartCheckout(id))
        assertFalse(ready.copy(isPurchasingProductId = "pack_gems_starter").canStartCheckout(id))
    }

    @Test
    fun nonSessionXpRewards_grantUnifiedLevelUpCoinsAndFiveLevelGems() = runBlocking {
        repo.ensureInitialized()
        var xpJustBelowLv5 = 0
        while (GameCatalog.calculateLevelFromXp(xpJustBelowLv5 + 1).first < 5) {
            xpJustBelowLv5++
        }
        dao.upsertProfile(
            dao.currentProfile().copy(
                level = 4,
                xp = xpJustBelowLv5,
                sparkCoins = 0,
                sparkGems = 0
            )
        )
        val chest = GameCatalog.activeChapterChests.first()
        GameCatalog.activeQuestNodes.filter { it.chapter == chest.chapter }.forEach {
            dao.upsertQuestProgress(QuestProgressEntity(it.id, 3, 1000, 100))
        }

        assertTrue(repo.claimChapterChest(chest))
        val afterChest = dao.currentProfile()
        val expectedLvAfterChest = GameCatalog.calculateLevelFromXp(xpJustBelowLv5 + chest.rewardXp).first
        assertEquals(expectedLvAfterChest, afterChest.level)
        assertEquals(chest.rewardCoins + (expectedLvAfterChest - 4) * 50, afterChest.sparkCoins)
        assertEquals(chest.rewardGems + 10, afterChest.sparkGems)
        assertTrue(
            repo.pendingCurrencyEvents().any {
                it.sourceType == "LEVEL_UP" && it.claimKey == "level_up:5" && it.coinsDelta == 50 && it.gemsDelta == 10
            }
        )

        var xpJustBelowNext = afterChest.xp
        val nextLevel = afterChest.level + 1
        while (GameCatalog.calculateLevelFromXp(xpJustBelowNext + 1).first < nextLevel) {
            xpJustBelowNext++
        }
        dao.upsertProfile(afterChest.copy(xp = xpJustBelowNext, sparkCoins = 0))
        repo.grantTrainingBonus(coins = 10, xp = 1, solvedCount = 1)
        assertEquals(nextLevel, dao.currentProfile().level)
        assertEquals(10 + 50 + 25, dao.currentProfile().sparkCoins)

        var xpJustBelowLessonLv = dao.currentProfile().xp
        val lessonNextLevel = dao.currentProfile().level + 1
        while (GameCatalog.calculateLevelFromXp(xpJustBelowLessonLv + 1).first < lessonNextLevel) {
            xpJustBelowLessonLv++
        }
        dao.upsertProfile(dao.currentProfile().copy(xp = xpJustBelowLessonLv, sparkCoins = 0))
        assertTrue(repo.completeExamLesson("exam_levelup_test", rewardCoins = 25, rewardXp = 1))
        assertEquals(lessonNextLevel, dao.currentProfile().level)
        assertEquals(25 + 50, dao.currentProfile().sparkCoins)
    }

    @Test
    fun warmupAndLessonReplayAreOncePerDay() = runBlocking {
        repo.ensureInitialized()
        assertTrue(repo.grantTrainingBonus(81, 102, 1, 3))
        assertFalse(repo.grantTrainingBonus(81, 102, 1, 3))
        assertTrue(repo.completeExamLesson("trick_scale25", 25, 40))
        assertFalse(repo.completeExamLesson("trick_scale25", 25, 40))
        val before = dao.currentProfile()
        repo.completeExamLesson("trick_scale25", 25, 40)
        assertEquals(before, dao.currentProfile())
        assertEquals(1, repo.pendingCurrencyEvents().count { it.sourceType == "EXAM_LESSON_REPLAY" })
    }

    @Test
    fun observeModeRecords_tracksLifetimeBotWinsBeyondSixtySessions() = runBlocking {
        val sessions = (1..65).map { idx ->
            SessionHistoryEntity(
                epochDay = 20_000L + idx,
                mode = GameMode.BOT_DUEL.name,
                difficulty = Difficulty.MEDIUM.name,
                durationSeconds = 60,
                totalAnswered = 15,
                correctCount = 14,
                wrongCount = 1,
                accuracyPercent = 93,
                score = 400 + idx,
                qpm = 14.0,
                maxCombo = 8,
                peakTier = 1,
                xpEarned = 30,
                coinsEarned = 20,
                botName = "Bit",
                botScore = 300,
                wonBotMatch = idx <= 62
            )
        }
        dao.insertSessions(sessions)

        val recent = dao.observeRecentSessions().first()
        val botSummary = dao.observeModeRecords().first().first { it.mode == GameMode.BOT_DUEL.name }
        assertEquals(60, recent.size)
        assertEquals(65, botSummary.runCount)
        assertEquals(62, botSummary.wonCount)
    }
}

/**
 * In-memory [NumSparkDao] test double for deterministic, offline JVM unit tests.
 */
private class FakeNumSparkDao : NumSparkDao {
    private val profileFlow = MutableStateFlow<UserProfileEntity?>(null)
    private val sessionsFlow = MutableStateFlow<List<SessionHistoryEntity>>(emptyList())
    private val questFlow = MutableStateFlow<Map<String, QuestProgressEntity>>(emptyMap())
    private val rewardsFlow = MutableStateFlow<Map<String, UnlockedRewardEntity>>(emptyMap())
    private val chestsFlow = MutableStateFlow<Map<String, ClaimedChestEntity>>(emptyMap())
    private val missionsFlow = MutableStateFlow<Map<String, DailyMissionEntity>>(emptyMap())
    private val opStatsFlow = MutableStateFlow<Map<String, OperationStatEntity>>(emptyMap())
    private val memoryFactsFlow = MutableStateFlow<Map<String, MemoryFactEntity>>(emptyMap())
    private val mistakesFlow = MutableStateFlow<Map<String, MistakeRecordEntity>>(emptyMap())
    private val creditedPurchasesFlow = MutableStateFlow<Map<String, CreditedPurchaseEntity>>(emptyMap())
    private val currencyEventsFlow = MutableStateFlow<Map<String, CurrencyChangeEventEntity>>(emptyMap())
    private val claimedRewardKeysFlow = MutableStateFlow<Map<String, ClaimedRewardKeyEntity>>(emptyMap())
    private var nextSessionId = 1L

    fun currentProfile(): UserProfileEntity = profileFlow.value ?: UserProfileEntity()

    override suspend fun hasProgressRecords(privateGuest: String) =
        sessionsFlow.value.isNotEmpty() || mistakesFlow.value.isNotEmpty() ||
            getAllCreditedPurchasesOnce().isNotEmpty() || getAllCurrencyEventsOnce().isNotEmpty() ||
            getAllClaimedRewardKeysOnce().any { it.claimKey != privateGuest } ||
            missionsFlow.value.values.any { it.claimed || it.currentCount > 0 } ||
            opStatsFlow.value.isNotEmpty() || memoryFactsFlow.value.isNotEmpty() ||
            questFlow.value.isNotEmpty() || chestsFlow.value.isNotEmpty() ||
            rewardsFlow.value.keys.any { it !in setOf("mascot_pip","title_spark","theme_default","hat_none","color_default","fx_none") }
    override suspend fun hasTesterEvents() = getAllCurrencyEventsOnce().any { it.sourceType == "TESTER_COINS" }
    override suspend fun currencyEventsByIds(ids: List<String>) =
        getAllCurrencyEventsOnce().filter { it.eventId in ids }

    override suspend fun hasPendingCurrencyEvents() = getPendingCurrencyEventsOnce().isNotEmpty()
    override fun observeActiveMistakeCount() = mistakesFlow.map { records ->
        records.values.count { it.missCount > 0 && !it.mastered }
    }
    override fun observeInstantFactCount() = memoryFactsFlow.map { records ->
        records.values.count { MemoryCatalog.classifyMastery(it) == com.example.data.model.FactMasteryTier.INSTANT }
    }

    override fun observeProfile(): Flow<UserProfileEntity?> = profileFlow
    override suspend fun getProfileOnce(): UserProfileEntity? = profileFlow.value
    override suspend fun upsertProfile(profile: UserProfileEntity) {
        profileFlow.value = profile
    }

    override suspend fun insertSession(session: SessionHistoryEntity): Long {
        val id = nextSessionId++
        sessionsFlow.value = listOf(session.copy(id = id)) + sessionsFlow.value
        return id
    }

    override suspend fun insertSessions(sessions: List<SessionHistoryEntity>) {
        sessionsFlow.value = sessions + sessionsFlow.value
    }

    override suspend fun sessionsAfterId(lastId: Long) =
        sessionsFlow.value.filter { it.id > lastId }.sortedByDescending { it.timestampMillis }

    override suspend fun getAllSessionsOnce(): List<SessionHistoryEntity> = sessionsFlow.value

    override fun observePracticeDays(firstDay: Long, lastDay: Long) =
        sessionsFlow.map { sessions ->
            sessions.filter { it.epochDay in firstDay..lastDay && it.totalAnswered > 0 }
                .groupBy { it.epochDay }.toSortedMap().map { (day, runs) ->
                    com.example.data.local.PracticeDay(
                        day, runs.sumOf { it.totalAnswered.toLong() },
                        runs.sumOf { it.correctCount.toLong() }, runs.size.toLong(), runs.sumOf { it.qpm }
                    )
                }
        }

    override fun observeRecentSessions(): Flow<List<SessionHistoryEntity>> =
        sessionsFlow.map { it.take(60) }

    override fun observeModeRecords(): Flow<List<ModeRecordSummary>> =
        sessionsFlow.map { list ->
            list.groupBy { it.mode }.map { (mode, runs) ->
                ModeRecordSummary(
                    mode = mode,
                    bestScore = runs.maxOf { it.score },
                    runCount = runs.size,
                    bestCombo = runs.maxOf { it.maxCombo },
                    bestAccuracy = runs.maxOf { it.accuracyPercent },
                    bestQpm = runs.maxOf { it.qpm },
                    wonCount = runs.count { it.wonBotMatch }
                )
            }
        }

    override fun observeBeatenBotNames(): Flow<List<String>> =
        sessionsFlow.map { list ->
            list.filter { it.wonBotMatch && it.botName != null }.mapNotNull { it.botName }.distinct()
        }

    override fun observeDailyActivitySince(sinceEpochDay: Long): Flow<List<DailyActivityCount>> =
        sessionsFlow.map { list ->
            list.filter { it.epochDay >= sinceEpochDay }
                .groupBy { it.epochDay }
                .map { (day, runs) -> DailyActivityCount(day, runs.sumOf { it.totalAnswered }) }
        }

    override fun observeQuestProgress(): Flow<List<QuestProgressEntity>> =
        questFlow.map { it.values.toList() }

    override suspend fun getAllQuestProgressOnce(): List<QuestProgressEntity> =
        questFlow.value.values.toList()

    override suspend fun getQuestProgressOnce(nodeId: String): QuestProgressEntity? =
        questFlow.value[nodeId]

    override suspend fun upsertQuestProgress(progress: QuestProgressEntity) {
        questFlow.value = questFlow.value + (progress.nodeId to progress)
    }

    override suspend fun upsertQuestProgressList(progressList: List<QuestProgressEntity>) {
        val next = questFlow.value.toMutableMap()
        progressList.forEach { next[it.nodeId] = it }
        questFlow.value = next
    }

    override fun observeUnlockedRewards(): Flow<List<UnlockedRewardEntity>> =
        rewardsFlow.map { it.values.toList() }

    var rewardQueries = 0
    var rewardInsertAttempts = 0

    override suspend fun getAllUnlockedRewardsOnce(): List<UnlockedRewardEntity> {
        rewardQueries++
        return rewardsFlow.value.values.toList()
    }

    override suspend fun isRewardUnlocked(rewardId: String): Boolean {
        rewardQueries++
        return rewardsFlow.value.containsKey(rewardId)
    }

    override suspend fun insertMissingRewards(rewards: List<UnlockedRewardEntity>) {
        rewards.forEach { insertUnlockedReward(it) }
    }

    override suspend fun insertUnlockedReward(reward: UnlockedRewardEntity): Long {
        rewardInsertAttempts++
        if (rewardsFlow.value.containsKey(reward.rewardId)) return -1L
        rewardsFlow.value = rewardsFlow.value + (reward.rewardId to reward)
        return rewardsFlow.value.size.toLong()
    }

    override suspend fun insertUnlockedRewards(rewards: List<UnlockedRewardEntity>) {
        val next = rewardsFlow.value.toMutableMap()
        rewards.forEach { next[it.rewardId] = it }
        rewardsFlow.value = next
    }

    override fun observeClaimedChests(): Flow<List<ClaimedChestEntity>> =
        chestsFlow.map { it.values.toList() }

    override suspend fun getAllClaimedChestsOnce(): List<ClaimedChestEntity> =
        chestsFlow.value.values.toList()

    override suspend fun insertClaimedChest(chest: ClaimedChestEntity): Long {
        if (chestsFlow.value.containsKey(chest.chestId)) return -1L
        chestsFlow.value = chestsFlow.value + (chest.chestId to chest)
        return chestsFlow.value.size.toLong()
    }

    override suspend fun insertClaimedChests(chests: List<ClaimedChestEntity>) {
        val next = chestsFlow.value.toMutableMap()
        chests.forEach { next[it.chestId] = it }
        chestsFlow.value = next
    }

    override fun observeMissions(periodId: Long, periodType: String): Flow<List<DailyMissionEntity>> =
        missionsFlow.map { map ->
            map.values
                .filter { it.epochDay == periodId && it.periodType == periodType }
                .sortedBy { it.missionKey }
        }

    override suspend fun getMissionsOnce(periodId: Long, periodType: String): List<DailyMissionEntity> =
        missionsFlow.value.values.filter { it.epochDay == periodId && it.periodType == periodType }

    override suspend fun getAllMissionsOnce(): List<DailyMissionEntity> =
        missionsFlow.value.values.toList()

    override suspend fun upsertDailyMissions(missions: List<DailyMissionEntity>) {
        val next = missionsFlow.value.toMutableMap()
        missions.forEach { next[it.missionKey] = it }
        missionsFlow.value = next
    }

    override suspend fun upsertDailyMission(mission: DailyMissionEntity) {
        missionsFlow.value = missionsFlow.value + (mission.missionKey to mission)
    }

    override fun observeOperationStats(): Flow<List<OperationStatEntity>> =
        opStatsFlow.map { it.values.toList() }

    override suspend fun getAllOperationStatsOnce(): List<OperationStatEntity> =
        opStatsFlow.value.values.toList()

    override suspend fun getOperationStatOnce(operation: String): OperationStatEntity? =
        opStatsFlow.value[operation]

    override suspend fun upsertOperationStat(stat: OperationStatEntity) {
        opStatsFlow.value = opStatsFlow.value + (stat.operation to stat)
    }

    override suspend fun upsertOperationStats(stats: List<OperationStatEntity>) {
        val next = opStatsFlow.value.toMutableMap()
        stats.forEach { next[it.operation] = it }
        opStatsFlow.value = next
    }

    override fun observeMemoryFacts(): Flow<List<MemoryFactEntity>> =
        memoryFactsFlow.map { it.values.toList() }

    override suspend fun getAllMemoryFactsOnce(): List<MemoryFactEntity> =
        memoryFactsFlow.value.values.toList()

    override suspend fun getMemoryFactOnce(factKey: String): MemoryFactEntity? =
        memoryFactsFlow.value[factKey]

    override suspend fun upsertMemoryFact(fact: MemoryFactEntity) {
        memoryFactsFlow.value = memoryFactsFlow.value + (fact.factKey to fact)
    }

    override suspend fun upsertMemoryFacts(facts: List<MemoryFactEntity>) {
        val next = memoryFactsFlow.value.toMutableMap()
        facts.forEach { next[it.factKey] = it }
        memoryFactsFlow.value = next
    }

    override fun observeMistakes(): Flow<List<MistakeRecordEntity>> =
        mistakesFlow.map { it.values.toList() }

    override suspend fun getAllMistakesOnce(): List<MistakeRecordEntity> =
        mistakesFlow.value.values.toList()

    override suspend fun getMistakeOnce(expression: String): MistakeRecordEntity? =
        mistakesFlow.value[expression]

    override suspend fun upsertMistake(record: MistakeRecordEntity) {
        mistakesFlow.value = mistakesFlow.value + (record.expression to record)
    }

    override suspend fun upsertMistakes(records: List<MistakeRecordEntity>) {
        val next = mistakesFlow.value.toMutableMap()
        records.forEach { next[it.expression] = it }
        mistakesFlow.value = next
    }

    override suspend fun deleteMistake(expression: String) {
        mistakesFlow.value = mistakesFlow.value - expression
    }

    override fun observeWeeklyXp(startEpochDay: Long, endEpochDay: Long): Flow<Int> =
        sessionsFlow.map { list ->
            list.filter { it.epochDay in startEpochDay..endEpochDay }.sumOf { it.xpEarned }
        }

    override suspend fun getWeeklyXpOnce(startEpochDay: Long, endEpochDay: Long): Int =
        sessionsFlow.value.filter { it.epochDay in startEpochDay..endEpochDay }.sumOf { it.xpEarned }

    override suspend fun getSessionsForWeekOnce(
        startEpochDay: Long,
        endEpochDay: Long
    ): List<SessionHistoryEntity> =
        sessionsFlow.value
            .filter { it.epochDay in startEpochDay..endEpochDay }
            .sortedByDescending { it.timestampMillis }
            .take(80)

    override suspend fun isPurchaseTokenCredited(tokenHash: String): Boolean =
        creditedPurchasesFlow.value[tokenHash]?.purchaseState == "VERIFIED"

    override suspend fun getCreditedPurchaseOnce(tokenHash: String): CreditedPurchaseEntity? =
        creditedPurchasesFlow.value[tokenHash]

    override suspend fun hasCreditedPurchases() = creditedPurchasesFlow.value.isNotEmpty()
    override suspend fun unsettledPurchases() =
        getAllCreditedPurchasesOnce().filter { it.purchaseState in setOf("CHECKING", "PENDING") }
    override suspend fun refundedPurchaseHashes() =
        getAllCreditedPurchasesOnce().filter { it.purchaseState == "REFUNDED" }.map { it.tokenHash }

    override suspend fun getAllCreditedPurchasesOnce(): List<CreditedPurchaseEntity> =
        creditedPurchasesFlow.value.values.toList()

    override suspend fun insertCreditedPurchase(purchase: CreditedPurchaseEntity): Long {
        if (creditedPurchasesFlow.value.containsKey(purchase.tokenHash)) return -1L
        creditedPurchasesFlow.value = creditedPurchasesFlow.value + (purchase.tokenHash to purchase)
        return creditedPurchasesFlow.value.size.toLong()
    }

    override suspend fun upsertCreditedPurchase(purchase: CreditedPurchaseEntity) {
        creditedPurchasesFlow.value = creditedPurchasesFlow.value + (purchase.tokenHash to purchase)
    }

    override suspend fun insertCreditedPurchases(purchases: List<CreditedPurchaseEntity>) {
        val next = creditedPurchasesFlow.value.toMutableMap()
        purchases.forEach { if (!next.containsKey(it.tokenHash)) next[it.tokenHash] = it }
        creditedPurchasesFlow.value = next
    }

    override fun observePendingLeagueEvents(): Flow<Int> = currencyEventsFlow.map { map ->
        map.values.count { it.syncStatus == "PENDING" && it.direction == "EARN" && "leagueTicket" in it.metadataJson }
    }

    private fun history(events: List<CurrencyChangeEventEntity>) = events
        .filter { it.direction == "EARN" && it.syncStatus in listOf("PENDING", "ACCEPTED") }
        .mapNotNull {
            when {
                it.sourceType == "FREYA_STREAK" -> -1L
                it.sourceType == "STREAK_DAY" && it.metadataJson.contains("\"practice\":1") -> it.epochDay
                else -> null
            }
        }.distinct().sortedDescending()

    override fun observeFreyaHistory() = observeCurrencyEvents().map { history(it) }
    override suspend fun freyaHistory() = history(getAllCurrencyEventsOnce())

    override fun observeCurrencyEvents(): Flow<List<CurrencyChangeEventEntity>> =
        currencyEventsFlow.map { map -> map.values.sortedBy { it.createdAtMillis } }

    override suspend fun appliedGiftIds(): List<String> =
        getAllCurrencyEventsOnce().filter { it.sourceType == "INBOX_GIFT" && it.syncStatus == "ACCEPTED" }.map { it.eventId }

    override suspend fun appliedRivalEventIds(): List<String> =
        getAllCurrencyEventsOnce().filter { it.sourceType == "RIVALS_REWARD" }.map { it.eventId }

    override suspend fun recentSettledCurrency(): List<CurrencyChangeEventEntity> =
        getAllCurrencyEventsOnce().filter { it.syncStatus == "ACCEPTED" && it.direction in setOf("EARN", "SPEND") }
            .sortedWith(compareByDescending<CurrencyChangeEventEntity> { it.createdAtMillis }.thenByDescending { it.eventId })
            .take(20)

    override suspend fun getAllCurrencyEventsOnce(): List<CurrencyChangeEventEntity> =
        currencyEventsFlow.value.values.sortedBy { it.createdAtMillis }

    override suspend fun hasMasteryReward(expression: String): Boolean =
        currencyEventsFlow.value.values.any { it.sourceType == "MISTAKE_MASTERY" && it.sourceId == expression }

    override suspend fun getPendingCurrencyEventsOnce(): List<CurrencyChangeEventEntity> =
        currencyEventsFlow.value.values.filter { it.syncStatus == "PENDING" }.sortedBy { it.createdAtMillis }

    override suspend fun upsertCurrencyEvent(event: CurrencyChangeEventEntity) {
        currencyEventsFlow.value = currencyEventsFlow.value + (event.eventId to event)
    }

    override suspend fun upsertCurrencyEvents(events: List<CurrencyChangeEventEntity>) {
        val next = currencyEventsFlow.value.toMutableMap()
        events.forEach { next[it.eventId] = it }
        currencyEventsFlow.value = next
    }

    override suspend fun deleteCurrencyEvent(eventId: String) {
        currencyEventsFlow.value = currencyEventsFlow.value - eventId
    }

    override suspend fun clearAllCurrencyEvents() {
        currencyEventsFlow.value = emptyMap()
    }

    override suspend fun getAllClaimedRewardKeysOnce(): List<ClaimedRewardKeyEntity> =
        claimedRewardKeysFlow.value.values.toList()

    override suspend fun isRewardKeyClaimed(claimKey: String): Boolean =
        claimedRewardKeysFlow.value.containsKey(claimKey)

    override suspend fun insertClaimedRewardKey(entry: ClaimedRewardKeyEntity): Long {
        if (claimedRewardKeysFlow.value.containsKey(entry.claimKey)) return -1L
        claimedRewardKeysFlow.value = claimedRewardKeysFlow.value + (entry.claimKey to entry)
        return claimedRewardKeysFlow.value.size.toLong()
    }

    override suspend fun insertClaimedRewardKeys(entries: List<ClaimedRewardKeyEntity>) {
        val next = claimedRewardKeysFlow.value.toMutableMap()
        entries.forEach { if (!next.containsKey(it.claimKey)) next[it.claimKey] = it }
        claimedRewardKeysFlow.value = next
    }

    override suspend fun clearAllClaimedRewardKeys() {
        claimedRewardKeysFlow.value = emptyMap()
    }

    override suspend fun deleteUnlockedReward(rewardId: String) {
        rewardsFlow.value = rewardsFlow.value - rewardId
    }

    override suspend fun clearAllCreditedPurchases() {
        creditedPurchasesFlow.value = emptyMap()
    }

    override suspend fun clearAllProfiles() {
        profileFlow.value = null
    }

    override suspend fun clearAllSessions() {
        sessionsFlow.value = emptyList()
    }

    override suspend fun clearAllQuestProgress() {
        questFlow.value = emptyMap()
    }

    override suspend fun clearAllUnlockedRewards() {
        rewardsFlow.value = emptyMap()
    }

    override suspend fun clearAllClaimedChests() {
        chestsFlow.value = emptyMap()
    }

    override suspend fun clearAllDailyMissions() {
        missionsFlow.value = emptyMap()
    }

    override suspend fun clearAllOperationStats() {
        opStatsFlow.value = emptyMap()
    }

    override suspend fun clearAllMemoryFacts() {
        memoryFactsFlow.value = emptyMap()
    }

    override suspend fun clearAllMistakes() {
        mistakesFlow.value = emptyMap()
    }
}
