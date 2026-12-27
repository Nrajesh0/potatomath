package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Speedster",
    val xp: Int = 0,
    val level: Int = 1,
    val sparkCoins: Int = 100,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastPlayedEpochDay: Long = 0L,
    val botElo: Int = 1000,
    val totalSolved: Int = 0,
    val totalCorrect: Int = 0,
    val bestQpm: Double = 0.0,
    val bestScore: Int = 0,
    val autoSubmitEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.85f,
    val mascotVoicesEnabled: Boolean = true,
    val soundPackId: String = "crystal",
    val musicStyleId: String = "auto",
    val darkThemeEnabled: Boolean = false,
    val surfaceThemeId: String = "light_paper",
    val accentColorId: String = "accent_indigo",
    val equippedMascotId: String = "mascot_pip",
    val equippedTitleId: String = "title_spark",
    val equippedHatId: String = "hat_none",
    val equippedColorId: String = "color_default",
    val equippedFxId: String = "fx_none",
    // Retained for old clients. New earnings always go to one companion.
    val mascotBondXp: Int = 0,
    val mascotBonds: String = "",
    val lastMascotGiftDay: Long = 0L,
    val streakFreezes: Int = 1,
    val prestigeStars: Int = 0,
    val dailyBotWinsEpochDay: Long = 0L,
    val dailyBotWinsIds: String = "",
    val dailyChallengeDay: Long = 0L,
    val dailyChallengeBestScore: Int = 0,
    val dailyChallengeMedal: String = "",
    val onboardingCompleted: Boolean = false,
    val dailyGoalMinutes: Int = 10,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val dailyWorkoutEpochDay: Long = 0L,
    val dailyWorkoutStepsMask: Int = 0,
    val completedLessonIds: String = "",
    val numpadCalculatorLayout: Boolean = false,
    val frostEventFirstSeenEpochDay: Long = 0L,
    val frostPromoPopupShownCount: Int = 0,
    val equippedThemeId: String = "theme_default",
    val frostThemeUpgradeChecked: Boolean = false,
    val frostThemeTourEligible: Boolean = false,
    val frostThemeTourCompleted: Boolean = false,
    val aureliaPromoPopupShownCount: Int = 0,
    val sparkGems: Int = 0,
    val lastStreakRewardEpochDay: Long = 0L,
    val claimedStreakMilestones: String = "",
    val dailyArcadeBonusEpochDay: Long = 0L,
    val dailySplitDuelBonusEpochDay: Long = 0L,
    val weeklyGemBonusWeekKey: String = "",
    val restoredFromLocalFile: Boolean = false,
    val mascotSavedCoats: String = "",
    val purchasedCoinsSynced: Int = 0,
    val earnedCoins: Int = 0,
    val spentCoins: Int = 0,
    val purchasedGemsSynced: Int = 0,
    val earnedGems: Int = 0,
    val spentGems: Int = 0,
    val ownerUid: String = "",
    val heldCoins: Int = 0,
    val heldGems: Int = 0,
    val heldReason: String = "",
    val localRevision: Long = 0L,
    val pendingSpendConflict: Boolean = false
)

@Entity(
    tableName = "session_history",
    indices = [
        Index(name = "idx_session_history_timestamp", value = ["timestampMillis"]),
        Index(name = "idx_session_history_epoch_day", value = ["epochDay"]),
        Index(name = "idx_session_history_mode", value = ["mode"])
    ]
)
data class SessionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long = System.currentTimeMillis(),
    val epochDay: Long,
    val mode: String,
    val difficulty: String,
    val durationSeconds: Int,
    val totalAnswered: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val accuracyPercent: Int,
    val score: Int,
    val qpm: Double,
    val maxCombo: Int,
    val peakTier: Int,
    val xpEarned: Int,
    val coinsEarned: Int,
    val botName: String? = null,
    val botScore: Int = 0,
    val wonBotMatch: Boolean = false,
    val questNodeId: String? = null
)

@Entity(tableName = "quest_progress")
data class QuestProgressEntity(
    @PrimaryKey val nodeId: String,
    val starsEarned: Int,
    val bestScore: Int,
    val bestAccuracy: Int,
    val completedAtMillis: Long = System.currentTimeMillis(),
    val consecutiveFailures: Int = 0
)

@Entity(tableName = "unlocked_rewards")
data class UnlockedRewardEntity(
    @PrimaryKey val rewardId: String,
    val unlockedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "claimed_chests")
data class ClaimedChestEntity(
    @PrimaryKey val chestId: String,
    val claimedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_missions",
    indices = [
        Index(name = "idx_daily_missions_day_period", value = ["epochDay", "periodType"])
    ]
)
data class DailyMissionEntity(
    @PrimaryKey val missionKey: String,
    val epochDay: Long,
    val periodType: String = "DAILY", // "DAILY" or "WEEKLY"
    val missionType: String,
    val title: String,
    val targetCount: Int,
    val currentCount: Int = 0,
    val rewardCoins: Int,
    val rewardXp: Int,
    val claimed: Boolean = false
)

@Entity(tableName = "operation_stats")
data class OperationStatEntity(
    @PrimaryKey val operation: String, // ADD, SUB, MUL, DIV, SQUARES
    val totalAttempts: Int = 0,
    val correctAttempts: Int = 0,
    val totalResponseMs: Long = 0L
)

@Entity(tableName = "memory_fact_mastery")
data class MemoryFactEntity(
    @PrimaryKey val factKey: String,
    val deckId: String,
    val attempts: Int = 0,
    val correct: Int = 0,
    val streak: Int = 0,
    val avgResponseMs: Long = 0L,
    val bestResponseMs: Long = 0L,
    val nextReviewAtMillis: Long = 0L,
    val lastPracticedMillis: Long = 0L
)

@Entity(tableName = "mistake_records")
data class MistakeRecordEntity(
    @PrimaryKey val expression: String,
    val correctAnswer: Int,
    val lastWrongAnswer: String = "",
    val hint: String = "",
    val operation: String = "MIXED",
    val missCount: Int = 1,
    val redemptionStreak: Int = 0,
    val mastered: Boolean = false,
    val lastMissedMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "credited_purchases")
data class CreditedPurchaseEntity(
    @PrimaryKey val tokenHash: String,
    val productId: String,
    val coinsCredited: Int,
    val gemsCredited: Int,
    val creditedAtMillis: Long = System.currentTimeMillis(),
    val purchaseState: String = "VERIFIED", // "VERIFIED", "PENDING", "REFUNDED"
    val verifiedAtMillis: Long = 0L,
    val refundedAtMillis: Long = 0L
)

@Entity(
    tableName = "currency_events",
    indices = [
        Index(name = "idx_currency_events_sync_status", value = ["syncStatus"]),
        Index(name = "idx_currency_events_source", value = ["sourceType", "sourceId"])
    ]
)
data class CurrencyChangeEventEntity(
    @PrimaryKey val eventId: String,
    val direction: String, // "EARN" or "SPEND"
    val sourceType: String,
    val sourceId: String = "",
    val claimKey: String? = null,
    val coinsDelta: Int = 0,
    val gemsDelta: Int = 0,
    val epochDay: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val metadataJson: String = "{}",
    val syncStatus: String = "PENDING" // "PENDING", "ACCEPTED", "DUPLICATE_IGNORED", "HELD", "REVERTED"
)

@Entity(tableName = "claimed_reward_keys")
data class ClaimedRewardKeyEntity(
    @PrimaryKey val claimKey: String,
    val claimedAtMillis: Long = System.currentTimeMillis()
)

data class DailyActivityCount(
    val epochDay: Long,
    val totalSolved: Int
)

data class ModeRecordSummary(
    val mode: String,
    val bestScore: Int,
    val runCount: Int,
    val bestCombo: Int,
    val bestAccuracy: Int = 0,
    val bestQpm: Double = 0.0,
    val wonCount: Int = 0
)
