package com.example.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
    val equippedThemeId: String = "theme_default",
    val equippedHatId: String = "hat_none",
    val equippedColorId: String = "color_default",
    val equippedFxId: String = "fx_none",
    val unlockedRewardIds: List<String> = emptyList(),
    val claimedChestIds: List<String> = emptyList(),
    val completedLessonIds: String = "",
    val mascotSavedCoats: String = "",
    val claimedStreakMilestones: String = "",
    val lastStreakRewardEpochDay: Long = 0L,
    val dailyGoalMinutes: Long = 10L,
    val autoSubmitEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val mascotVoicesEnabled: Boolean = true,
    val numpadCalculatorLayout: Boolean = false,
    val surfaceThemeId: String = "light_paper",
    val accentColorId: String = "accent_indigo",
    val soundPackId: String = "crystal",
    val syncVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any>(
        "userId" to userId,
        "displayName" to displayName.trim().ifBlank { "Speedster" }.take(30),
        "xp" to xp.coerceIn(0L, 100_000_000L),
        "level" to level.coerceIn(1L, 10_000L),
        "sparkCoins" to sparkCoins.coerceIn(0L, 100_000_000L),
        "sparkGems" to sparkGems.coerceIn(0L, 10_000_000L),
        "currentStreak" to currentStreak.coerceIn(0L, 50_000L),
        "bestStreak" to bestStreak.coerceIn(0L, 50_000L),
        "lastPlayedEpochDay" to lastPlayedEpochDay.coerceAtLeast(0L),
        "botElo" to botElo.coerceIn(0L, 10_000L),
        "totalSolved" to totalSolved.coerceAtLeast(0L),
        "totalCorrect" to totalCorrect.coerceAtLeast(0L),
        "bestQpm" to bestQpm.coerceIn(0.0, 500.0),
        "bestScore" to bestScore.coerceAtLeast(0L),
        "streakFreezes" to streakFreezes.coerceIn(0L, 20L),
        "prestigeStars" to prestigeStars.coerceIn(0L, 5_000L),
        "equippedMascotId" to equippedMascotId.take(64),
        "equippedThemeId" to equippedThemeId.take(64),
        "equippedHatId" to equippedHatId.take(64),
        "equippedColorId" to equippedColorId.take(64),
        "equippedFxId" to equippedFxId.take(64),
        "unlockedRewardIds" to unlockedRewardIds.take(300),
        "claimedChestIds" to claimedChestIds.take(100),
        "completedLessonIds" to completedLessonIds.take(1500),
        "mascotSavedCoats" to mascotSavedCoats.take(1500),
        "claimedStreakMilestones" to claimedStreakMilestones.take(300),
        "lastStreakRewardEpochDay" to lastStreakRewardEpochDay.coerceAtLeast(0L),
        "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(1L, 180L),
        "autoSubmitEnabled" to autoSubmitEnabled,
        "hapticsEnabled" to hapticsEnabled,
        "soundEnabled" to soundEnabled,
        "mascotVoicesEnabled" to mascotVoicesEnabled,
        "numpadCalculatorLayout" to numpadCalculatorLayout,
        "surfaceThemeId" to surfaceThemeId.take(64),
        "accentColorId" to accentColorId.take(64),
        "soundPackId" to soundPackId.take(64),
        "syncVersion" to syncVersion.coerceAtLeast(1L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = linkedMapOf<String, Any>(
        "displayName" to displayName.trim().ifBlank { "Speedster" }.take(30),
        "xp" to xp.coerceIn(0L, 100_000_000L),
        "level" to level.coerceIn(1L, 10_000L),
        "sparkCoins" to sparkCoins.coerceIn(0L, 100_000_000L),
        "sparkGems" to sparkGems.coerceIn(0L, 10_000_000L),
        "currentStreak" to currentStreak.coerceIn(0L, 50_000L),
        "bestStreak" to bestStreak.coerceIn(0L, 50_000L),
        "lastPlayedEpochDay" to lastPlayedEpochDay.coerceAtLeast(0L),
        "botElo" to botElo.coerceIn(0L, 10_000L),
        "totalSolved" to totalSolved.coerceAtLeast(0L),
        "totalCorrect" to totalCorrect.coerceAtLeast(0L),
        "bestQpm" to bestQpm.coerceIn(0.0, 500.0),
        "bestScore" to bestScore.coerceAtLeast(0L),
        "streakFreezes" to streakFreezes.coerceIn(0L, 20L),
        "prestigeStars" to prestigeStars.coerceIn(0L, 5_000L),
        "equippedMascotId" to equippedMascotId.take(64),
        "equippedThemeId" to equippedThemeId.take(64),
        "equippedHatId" to equippedHatId.take(64),
        "equippedColorId" to equippedColorId.take(64),
        "equippedFxId" to equippedFxId.take(64),
        "unlockedRewardIds" to unlockedRewardIds.take(300),
        "claimedChestIds" to claimedChestIds.take(100),
        "completedLessonIds" to completedLessonIds.take(1500),
        "mascotSavedCoats" to mascotSavedCoats.take(1500),
        "claimedStreakMilestones" to claimedStreakMilestones.take(300),
        "lastStreakRewardEpochDay" to lastStreakRewardEpochDay.coerceAtLeast(0L),
        "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(1L, 180L),
        "autoSubmitEnabled" to autoSubmitEnabled,
        "hapticsEnabled" to hapticsEnabled,
        "soundEnabled" to soundEnabled,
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
        "qpm" to qpm.coerceIn(0.0, 500.0),
        "maxCombo" to maxCombo.coerceAtLeast(0L),
        "peakTier" to peakTier.coerceAtLeast(0L),
        "xpEarned" to xpEarned.coerceAtLeast(0L),
        "coinsEarned" to coinsEarned.coerceAtLeast(0L),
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
data class WeeklyLeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weekKey: String = "",
    val displayName: String = "Speedster",
    val equippedMascotId: String = "mascot_pip",
    val equippedHatId: String = "hat_none",
    val equippedColorId: String = "color_default",
    val prestigeStars: Long = 0L,
    val weeklyXp: Long = 0L,
    val bestQpm: Double = 0.0,
    val botElo: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf(
        "userId" to userId,
        "weekKey" to weekKey.take(24),
        "displayName" to displayName.trim().ifBlank { "Speedster" }.take(30),
        "equippedMascotId" to equippedMascotId.ifBlank { "mascot_pip" }.take(64),
        "equippedHatId" to equippedHatId.ifBlank { "hat_none" }.take(64),
        "equippedColorId" to equippedColorId.ifBlank { "color_default" }.take(64),
        "prestigeStars" to prestigeStars.coerceIn(0L, 5000L),
        "weeklyXp" to weeklyXp.coerceIn(0L, 2_000_000L),
        "bestQpm" to bestQpm.coerceIn(0.0, 250.0),
        "botElo" to botElo.coerceIn(0L, 5000L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = linkedMapOf(
        "displayName" to displayName.trim().ifBlank { "Speedster" }.take(30),
        "equippedMascotId" to equippedMascotId.ifBlank { "mascot_pip" }.take(64),
        "equippedHatId" to equippedHatId.ifBlank { "hat_none" }.take(64),
        "equippedColorId" to equippedColorId.ifBlank { "color_default" }.take(64),
        "prestigeStars" to prestigeStars.coerceIn(0L, 5000L),
        "weeklyXp" to weeklyXp.coerceIn(0L, 2_000_000L),
        "bestQpm" to bestQpm.coerceIn(0.0, 250.0),
        "botElo" to botElo.coerceIn(0L, 5000L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
