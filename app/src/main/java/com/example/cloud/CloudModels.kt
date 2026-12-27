package com.example.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

internal fun prioritizeClaimedChests(chestIds: List<String>, maxCount: Int = 100): List<String> {
    val distinct = chestIds.distinct()
    if (distinct.size <= maxCount) return distinct
    val nonDaily = distinct.filterNot { it.startsWith("daily_milestone_") }
    val remaining = (maxCount - nonDaily.size).coerceAtLeast(0)
    val recentDaily = distinct
        .filter { it.startsWith("daily_milestone_") }
        .sortedByDescending { id ->
            val parts = id.split("_")
            val day = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            val tier = parts.getOrNull(3)?.toLongOrNull() ?: 0L
            day * 100L + tier
        }
        .take(remaining)
    return (nonDaily + recentDaily).take(maxCount)
}

@Keep
@IgnoreExtraProperties
data class UserCloudBackup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Speedster",
    val xp: Long = 0L,
    val level: Long = 1L,
    val sparkCoins: Long = 100L,
    val sparkGems: Long = 0L,
    val purchasedCoins: Long = 0L,
    val purchasedGems: Long = 0L,
    val earnedCoins: Long = 0L,
    val spentCoins: Long = 0L,
    val earnedGems: Long = 0L,
    val spentGems: Long = 0L,
    val heldCoins: Long = 0L,
    val refundDebtCoins: Long = 0L,
    val refundDebtGems: Long = 0L,
    val heldGems: Long = 0L,
    val heldReason: String = "",
    val pendingSpendConflict: Boolean = false,
    val currentStreak: Long = 0L,
    val bestStreak: Long = 0L,
    val lastPlayedEpochDay: Long = 0L,
    val botElo: Long = 1000L,
    val totalSolved: Long = 0L,
    val totalCorrect: Long = 0L,
    val bestQpm: Double = 0.0,
    val bestScore: Long = 0L,
    val streakFreezes: Long = 1L,
    val prestigeStars: Long = 0L,
    val equippedMascotId: String = "mascot_pip",
    val equippedTitleId: String = "title_spark",
    val equippedThemeId: String = "theme_default",
    val equippedHatId: String = "hat_none",
    val equippedColorId: String = "color_default",
    val equippedFxId: String = "fx_none",
    val mascotBondXp: Long = 0L,
    val mascotBonds: String? = null,
    // Read-only server grants used to migrate older cloud inventories.
    val devCharacterIds: List<String> = emptyList(),
    val lastMascotGiftDay: Long = 0L,
    val dailyBotWinsEpochDay: Long = 0L,
    val dailyBotWinsIds: String = "",
    val dailyChallengeDay: Long = 0L,
    val dailyChallengeBestScore: Long = 0L,
    val dailyChallengeMedal: String = "",
    val onboardingCompleted: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Long = 19L,
    val reminderMinute: Long = 0L,
    val dailyWorkoutEpochDay: Long = 0L,
    val dailyWorkoutStepsMask: Long = 0L,
    val frostEventFirstSeenEpochDay: Long = 0L,
    val frostPromoPopupShownCount: Long = 0L,
    val frostThemeUpgradeChecked: Boolean = false,
    val frostThemeTourEligible: Boolean = false,
    val frostThemeTourCompleted: Boolean = false,
    val aureliaPromoPopupShownCount: Long = 0L,
    val dailyArcadeBonusEpochDay: Long = 0L,
    val dailySplitDuelBonusEpochDay: Long = 0L,
    val weeklyGemBonusWeekKey: String = "",
    val unlockedRewardIds: List<String> = emptyList(),
    val testerRewardIds: List<String> = emptyList(),
    val claimedChestIds: List<String> = emptyList(),
    val completedLessonIds: String = "",
    val mascotSavedCoats: String = "",
    val claimedStreakMilestones: String = "",
    val lastStreakRewardEpochDay: Long = 0L,
    val dailyGoalMinutes: Long = 10L,
    val autoSubmitEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicVolume: Double = 0.55,
    val sfxVolume: Double = 0.85,
    val musicStyleId: String = "auto",
    val darkThemeEnabled: Boolean = false,
    val mascotVoicesEnabled: Boolean = true,
    val numpadCalculatorLayout: Boolean = false,
    val surfaceThemeId: String = "light_paper",
    val accentColorId: String = "accent_indigo",
    val soundPackId: String = "crystal",
    // Read-only server markers. Never include these in client writes.
    val rivalBaseXp: Long = -1L,
    val rivalRewardVersion: Long = -1L,
    val syncVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    internal fun restoredBonds(): String = mascotBonds
        ?: com.example.data.local.MascotBonds.migrate(mascotBondXp, unlockedRewardIds + testerRewardIds + devCharacterIds)

    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any>(
        "userId" to userId,
        "displayName" to displayName.trim().ifBlank { "Speedster" }.take(30),
        "xp" to xp.coerceIn(0L, 100_000_000L),
        "level" to level.coerceIn(1L, 10_000L),
        "sparkCoins" to 100L,
        "sparkGems" to 0L,
        "purchasedCoins" to 0L,
        "purchasedGems" to 0L,
        "earnedCoins" to 0L,
        "spentCoins" to 0L,
        "earnedGems" to 0L,
        "spentGems" to 0L,
        "currentStreak" to currentStreak.coerceIn(0L, 50_000L),
        "bestStreak" to bestStreak.coerceIn(0L, 50_000L),
        "lastPlayedEpochDay" to lastPlayedEpochDay.coerceAtLeast(0L),
        "botElo" to botElo.coerceIn(0L, 10_000L),
        "totalSolved" to totalSolved.coerceAtLeast(0L),
        "totalCorrect" to totalCorrect.coerceAtLeast(0L),
        "bestQpm" to bestQpm.coerceIn(0.0, 250.0),
        "bestScore" to bestScore.coerceAtLeast(0L),
        "streakFreezes" to streakFreezes.coerceIn(0L, 1L),
        "prestigeStars" to 0L,
        "equippedMascotId" to equippedMascotId.take(64),
        "equippedTitleId" to equippedTitleId.take(64),
        "equippedThemeId" to equippedThemeId.take(64),
        "equippedHatId" to equippedHatId.take(64),
        "equippedColorId" to equippedColorId.take(64),
        "equippedFxId" to equippedFxId.take(64),
        "mascotBondXp" to mascotBondXp.coerceIn(0L, 9999L),
        "mascotBonds" to restoredBonds(),
        "lastMascotGiftDay" to lastMascotGiftDay.coerceAtLeast(0L),
        "dailyBotWinsEpochDay" to dailyBotWinsEpochDay.coerceAtLeast(0L),
        "dailyBotWinsIds" to dailyBotWinsIds.take(300),
        "dailyChallengeDay" to dailyChallengeDay.coerceAtLeast(0L),
        "dailyChallengeBestScore" to dailyChallengeBestScore.coerceAtLeast(0L),
        "dailyChallengeMedal" to dailyChallengeMedal.take(32),
        "onboardingCompleted" to onboardingCompleted,
        "reminderEnabled" to reminderEnabled,
        "reminderHour" to reminderHour.coerceIn(0L, 23L),
        "reminderMinute" to reminderMinute.coerceIn(0L, 59L),
        "dailyWorkoutEpochDay" to dailyWorkoutEpochDay.coerceAtLeast(0L),
        "dailyWorkoutStepsMask" to dailyWorkoutStepsMask.coerceIn(0L, 1024L),
        "frostEventFirstSeenEpochDay" to frostEventFirstSeenEpochDay.coerceAtLeast(0L),
        "frostPromoPopupShownCount" to frostPromoPopupShownCount.coerceIn(0L, 100L),
        "frostThemeUpgradeChecked" to frostThemeUpgradeChecked,
        "frostThemeTourEligible" to frostThemeTourEligible,
        "frostThemeTourCompleted" to frostThemeTourCompleted,
        "aureliaPromoPopupShownCount" to aureliaPromoPopupShownCount.coerceIn(0L, 100L),
        "dailyArcadeBonusEpochDay" to dailyArcadeBonusEpochDay.coerceAtLeast(0L),
        "dailySplitDuelBonusEpochDay" to dailySplitDuelBonusEpochDay.coerceAtLeast(0L),
        "weeklyGemBonusWeekKey" to weeklyGemBonusWeekKey.take(32),
        "unlockedRewardIds" to listOf("mascot_pip", "title_spark", "hat_none", "color_default", "fx_none", "theme_default"),
        "claimedChestIds" to prioritizeClaimedChests(claimedChestIds, 100),
        "completedLessonIds" to completedLessonIds.take(1500),
        "mascotSavedCoats" to mascotSavedCoats.take(1500),
        "claimedStreakMilestones" to claimedStreakMilestones.take(300),
        "lastStreakRewardEpochDay" to lastStreakRewardEpochDay.coerceAtLeast(0L),
        "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(1L, 180L),
        "autoSubmitEnabled" to autoSubmitEnabled,
        "hapticsEnabled" to hapticsEnabled,
        "soundEnabled" to soundEnabled,
        "musicEnabled" to musicEnabled,
        "musicVolume" to musicVolume.coerceIn(0.0, 1.0),
        "sfxVolume" to sfxVolume.coerceIn(0.0, 1.0),
        "musicStyleId" to musicStyleId.take(64),
        "darkThemeEnabled" to darkThemeEnabled,
        "mascotVoicesEnabled" to mascotVoicesEnabled,
        "numpadCalculatorLayout" to numpadCalculatorLayout,
        "surfaceThemeId" to surfaceThemeId.take(64),
        "accentColorId" to accentColorId.take(64),
        "soundPackId" to soundPackId.take(64),
        "syncVersion" to syncVersion.coerceAtLeast(1L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(maxAllowedStreakFreezes: Long? = null): Map<String, Any> = linkedMapOf<String, Any>(
        "displayName" to displayName.trim().ifBlank { "Speedster" }.take(30),
        "xp" to xp.coerceIn(0L, 100_000_000L),
        "level" to level.coerceIn(1L, 10_000L),
        "currentStreak" to currentStreak.coerceIn(0L, 50_000L),
        "bestStreak" to bestStreak.coerceIn(0L, 50_000L),
        "lastPlayedEpochDay" to lastPlayedEpochDay.coerceAtLeast(0L),
        "botElo" to botElo.coerceIn(0L, 10_000L),
        "totalSolved" to totalSolved.coerceAtLeast(0L),
        "totalCorrect" to totalCorrect.coerceAtLeast(0L),
        "bestQpm" to bestQpm.coerceIn(0.0, 250.0),
        "bestScore" to bestScore.coerceAtLeast(0L),
        "streakFreezes" to (maxAllowedStreakFreezes?.let { streakFreezes.coerceIn(0L, it.coerceIn(0L, 20L)) }
            ?: streakFreezes.coerceIn(0L, 1L)),
        "equippedMascotId" to equippedMascotId.take(64),
        "equippedTitleId" to equippedTitleId.take(64),
        "equippedThemeId" to equippedThemeId.take(64),
        "equippedHatId" to equippedHatId.take(64),
        "equippedColorId" to equippedColorId.take(64),
        "equippedFxId" to equippedFxId.take(64),
        "mascotBondXp" to mascotBondXp.coerceIn(0L, 9999L),
        "mascotBonds" to restoredBonds(),
        "lastMascotGiftDay" to lastMascotGiftDay.coerceAtLeast(0L),
        "dailyBotWinsEpochDay" to dailyBotWinsEpochDay.coerceAtLeast(0L),
        "dailyBotWinsIds" to dailyBotWinsIds.take(300),
        "dailyChallengeDay" to dailyChallengeDay.coerceAtLeast(0L),
        "dailyChallengeBestScore" to dailyChallengeBestScore.coerceAtLeast(0L),
        "dailyChallengeMedal" to dailyChallengeMedal.take(32),
        "onboardingCompleted" to onboardingCompleted,
        "reminderEnabled" to reminderEnabled,
        "reminderHour" to reminderHour.coerceIn(0L, 23L),
        "reminderMinute" to reminderMinute.coerceIn(0L, 59L),
        "dailyWorkoutEpochDay" to dailyWorkoutEpochDay.coerceAtLeast(0L),
        "dailyWorkoutStepsMask" to dailyWorkoutStepsMask.coerceIn(0L, 1024L),
        "frostEventFirstSeenEpochDay" to frostEventFirstSeenEpochDay.coerceAtLeast(0L),
        "frostPromoPopupShownCount" to frostPromoPopupShownCount.coerceIn(0L, 100L),
        "frostThemeUpgradeChecked" to frostThemeUpgradeChecked,
        "frostThemeTourEligible" to frostThemeTourEligible,
        "frostThemeTourCompleted" to frostThemeTourCompleted,
        "aureliaPromoPopupShownCount" to aureliaPromoPopupShownCount.coerceIn(0L, 100L),
        "dailyArcadeBonusEpochDay" to dailyArcadeBonusEpochDay.coerceAtLeast(0L),
        "dailySplitDuelBonusEpochDay" to dailySplitDuelBonusEpochDay.coerceAtLeast(0L),
        "weeklyGemBonusWeekKey" to weeklyGemBonusWeekKey.take(32),
        "claimedChestIds" to prioritizeClaimedChests(claimedChestIds, 100),
        "completedLessonIds" to completedLessonIds.take(1500),
        "mascotSavedCoats" to mascotSavedCoats.take(1500),
        "claimedStreakMilestones" to claimedStreakMilestones.take(300),
        "lastStreakRewardEpochDay" to lastStreakRewardEpochDay.coerceAtLeast(0L),
        "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(1L, 180L),
        "autoSubmitEnabled" to autoSubmitEnabled,
        "hapticsEnabled" to hapticsEnabled,
        "soundEnabled" to soundEnabled,
        "musicEnabled" to musicEnabled,
        "musicVolume" to musicVolume.coerceIn(0.0, 1.0),
        "sfxVolume" to sfxVolume.coerceIn(0.0, 1.0),
        "musicStyleId" to musicStyleId.take(64),
        "darkThemeEnabled" to darkThemeEnabled,
        "mascotVoicesEnabled" to mascotVoicesEnabled,
        "numpadCalculatorLayout" to numpadCalculatorLayout,
        "surfaceThemeId" to surfaceThemeId.take(64),
        "accentColorId" to accentColorId.take(64),
        "soundPackId" to soundPackId.take(64),
        "syncVersion" to syncVersion.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudQuestNode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nodeId: String = "",
    val starsEarned: Long = 0L,
    val bestScore: Long = 0L,
    val bestAccuracy: Long = 0L,
    val consecutiveFailures: Long = 0L,
    val completedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf(
        "userId" to userId,
        "nodeId" to nodeId,
        "starsEarned" to starsEarned.coerceIn(0L, 3L),
        "bestScore" to bestScore.coerceAtLeast(0L),
        "bestAccuracy" to bestAccuracy.coerceIn(0L, 100L),
        "consecutiveFailures" to consecutiveFailures.coerceAtLeast(0L),
        "completedAtMillis" to completedAtMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = linkedMapOf(
        "starsEarned" to starsEarned.coerceIn(0L, 3L),
        "bestScore" to bestScore.coerceAtLeast(0L),
        "bestAccuracy" to bestAccuracy.coerceIn(0L, 100L),
        "consecutiveFailures" to consecutiveFailures.coerceAtLeast(0L),
        "completedAtMillis" to completedAtMillis.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudSessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val timestampMillis: Long = 0L,
    val epochDay: Long = 0L,
    val mode: String = "",
    val difficulty: String = "",
    val durationSeconds: Long = 0L,
    val totalAnswered: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val accuracyPercent: Long = 0L,
    val score: Long = 0L,
    val qpm: Double = 0.0,
    val maxCombo: Long = 0L,
    val peakTier: Long = 0L,
    val xpEarned: Long = 0L,
    val coinsEarned: Long = 0L,
    val botName: String? = null,
    val botScore: Long = 0L,
    val wonBotMatch: Boolean = false,
    val questNodeId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "userId" to userId,
        "timestampMillis" to timestampMillis.coerceAtLeast(0L),
        "epochDay" to epochDay.coerceAtLeast(0L),
        "mode" to mode.take(48),
        "difficulty" to difficulty.take(24),
        "durationSeconds" to durationSeconds.coerceIn(0L, 3600L),
        "totalAnswered" to totalAnswered.coerceAtLeast(0L),
        "correctCount" to correctCount.coerceAtLeast(0L),
        "wrongCount" to wrongCount.coerceAtLeast(0L),
        "accuracyPercent" to accuracyPercent.coerceIn(0L, 100L),
        "score" to score.coerceAtLeast(0L),
        "qpm" to qpm.coerceIn(0.0, 250.0),
        "maxCombo" to maxCombo.coerceAtLeast(0L),
        "peakTier" to peakTier.coerceAtLeast(0L),
        "xpEarned" to xpEarned.coerceIn(0L, 5000L),
        "coinsEarned" to coinsEarned.coerceIn(0L, 3000L),
        "botName" to botName?.take(48)?.takeIf { it.isNotBlank() },
        "botScore" to botScore.coerceAtLeast(0L),
        "wonBotMatch" to wonBotMatch,
        "questNodeId" to questNodeId?.take(64)?.takeIf { it.isNotBlank() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class CloudMissionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val missionKey: String = "",
    val epochDay: Long = 0L,
    val periodType: String = "DAILY",
    val missionType: String = "",
    val title: String = "",
    val targetCount: Long = 1L,
    val currentCount: Long = 0L,
    val rewardCoins: Long = 0L,
    val rewardXp: Long = 0L,
    val claimed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf(
        "userId" to userId,
        "missionKey" to missionKey.take(96),
        "epochDay" to epochDay.coerceAtLeast(0L),
        "periodType" to periodType.take(16),
        "missionType" to missionType.take(48),
        "title" to title.take(120),
        "targetCount" to targetCount.coerceIn(1L, 10_000L),
        "currentCount" to currentCount.coerceIn(0L, 10_000L),
        "rewardCoins" to rewardCoins.coerceIn(0L, 5_000L),
        "rewardXp" to rewardXp.coerceIn(0L, 10_000L),
        "claimed" to claimed,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = linkedMapOf(
        "currentCount" to currentCount.coerceIn(0L, 10_000L),
        "claimed" to claimed,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudOperationStat(
    @DocumentId val id: String = "",
    val userId: String = "",
    val operation: String = "",
    val totalAttempts: Long = 0L,
    val correctAttempts: Long = 0L,
    val totalResponseMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf(
        "userId" to userId,
        "operation" to operation.take(32),
        "totalAttempts" to totalAttempts.coerceAtLeast(0L),
        "correctAttempts" to correctAttempts.coerceAtLeast(0L),
        "totalResponseMs" to totalResponseMs.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = linkedMapOf(
        "totalAttempts" to totalAttempts.coerceAtLeast(0L),
        "correctAttempts" to correctAttempts.coerceAtLeast(0L),
        "totalResponseMs" to totalResponseMs.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudMemoryFact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val factKey: String = "",
    val deckId: String = "",
    val attempts: Long = 0L,
    val correct: Long = 0L,
    val streak: Long = 0L,
    val avgResponseMs: Long = 0L,
    val bestResponseMs: Long = 0L,
    val nextReviewAtMillis: Long = 0L,
    val lastPracticedMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf(
        "userId" to userId,
        "factKey" to factKey.take(128),
        "deckId" to deckId.take(64),
        "attempts" to attempts.coerceAtLeast(0L),
        "correct" to correct.coerceAtLeast(0L),
        "streak" to streak.coerceAtLeast(0L),
        "avgResponseMs" to avgResponseMs.coerceAtLeast(0L),
        "bestResponseMs" to bestResponseMs.coerceAtLeast(0L),
        "nextReviewAtMillis" to nextReviewAtMillis.coerceAtLeast(0L),
        "lastPracticedMillis" to lastPracticedMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = linkedMapOf(
        "attempts" to attempts.coerceAtLeast(0L),
        "correct" to correct.coerceAtLeast(0L),
        "streak" to streak.coerceAtLeast(0L),
        "avgResponseMs" to avgResponseMs.coerceAtLeast(0L),
        "bestResponseMs" to bestResponseMs.coerceAtLeast(0L),
        "nextReviewAtMillis" to nextReviewAtMillis.coerceAtLeast(0L),
        "lastPracticedMillis" to lastPracticedMillis.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudMistakeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mistakeId: String = "",
    val expression: String = "",
    val correctAnswer: Long = 0L,
    val lastWrongAnswer: String = "",
    val hint: String = "",
    val operation: String = "MIXED",
    val missCount: Long = 1L,
    val redemptionStreak: Long = 0L,
    val mastered: Boolean = false,
    val masteryEarned: Boolean = false,
    val lastMissedMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf(
        "userId" to userId,
        "mistakeId" to mistakeId.take(128),
        "expression" to expression.take(128),
        "correctAnswer" to correctAnswer,
        "lastWrongAnswer" to lastWrongAnswer.take(64),
        "hint" to hint.take(240),
        "operation" to operation.take(32),
        "missCount" to missCount.coerceAtLeast(0L),
        "redemptionStreak" to redemptionStreak.coerceIn(0L, 10L),
        "mastered" to mastered,
        "masteryEarned" to masteryEarned,
        "lastMissedMillis" to lastMissedMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = linkedMapOf(
        "lastWrongAnswer" to lastWrongAnswer.take(64),
        "missCount" to missCount.coerceAtLeast(0L),
        "redemptionStreak" to redemptionStreak.coerceIn(0L, 10L),
        "mastered" to mastered,
        "masteryEarned" to masteryEarned,
        "lastMissedMillis" to lastMissedMillis.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class WeeklyLeaderboardEntry(
    val division: String,
    val displayName: String,
    val weeklyXp: Long,
    val bestQpm: Double,
    val isMe: Boolean
)
