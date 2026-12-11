package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.local.ClaimedChestEntity
import com.example.data.local.NumSparkDao
import com.example.data.local.QuestProgressEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UnlockedRewardEntity
import com.example.data.local.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.TimeZone

enum class CloudRestoreStrategy {
    MERGE_BOTH,
    USE_CLOUD,
    OVERWRITE_CLOUD_WITH_LOCAL
}

data class CloudSyncSummary(
    val syncedAtMillis: Long,
    val level: Int,
    val xp: Int,
    val questCount: Int,
    val sessionCount: Int,
    val restoredFromCloud: Boolean
)

data class CloudConflictSnapshot(
    val cloudBackup: UserCloudBackup,
    val localProfile: UserProfileEntity
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val localDao: NumSparkDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, localDao: NumSparkDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao = localDao
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing cloud backup." }
        return uid
    }

    fun currentEpochDay(): Long {
        val now = System.currentTimeMillis()
        val tzOffset = TimeZone.getDefault().getOffset(now)
        return (now + tzOffset) / 86_400_000L
    }

    fun currentWeekKey(epochDay: Long = currentEpochDay()): String {
        val weekNum = (epochDay + 3L) / 7L
        return "w_$weekNum"
    }

    suspend fun checkCloudBackup(): Result<UserCloudBackup?> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            val backup = if (snap.exists()) {
                snap.toObject(UserCloudBackup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(backup)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun detectSignInConflict(): Result<CloudConflictSnapshot?> {
        return try {
            val cloudResult = checkCloudBackup()
            if (cloudResult.isFailure) return Result.failure(cloudResult.exceptionOrNull()!!)
            val cloud = cloudResult.getOrNull() ?: return Result.success(null)
            val local = localDao.getProfileOnce() ?: UserProfileEntity()
            val hasMeaningfulLocal = local.totalSolved > 0 || local.xp > 0 || local.bestStreak > 0
            val hasMeaningfulCloud = cloud.totalSolved > 0 || cloud.xp > 0 || cloud.bestStreak > 0
            if (hasMeaningfulLocal && hasMeaningfulCloud) {
                Result.success(CloudConflictSnapshot(cloudBackup = cloud, localProfile = local))
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushBackupToCloud(): Result<CloudSyncSummary> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val profile = localDao.getProfileOnce() ?: UserProfileEntity()
            val unlocked = localDao.getAllUnlockedRewardsOnce().map { it.rewardId }.distinct()
            val chests = localDao.getAllClaimedChestsOnce().map { it.chestId }.distinct()
            val quests = localDao.getAllQuestProgressOnce()
            val sessions = localDao.getAllSessionsOnce().take(40)

            val userDocRef = db.collection("users").document(uid)
            path = userDocRef.path
            val existingUserSnap = userDocRef.get().await()
            val payloadModel = profile.toCloudBackup(
                uid = uid,
                unlockedIds = unlocked,
                chestIds = chests
            )
            if (existingUserSnap.exists()) {
                userDocRef.update(payloadModel.toUpdateMap()).await()
            } else {
                userDocRef.set(payloadModel.toCreateMap()).await()
            }

            quests.forEach { q ->
                val safeNodeId = q.nodeId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                val questDocRef = userDocRef.collection("quests").document(safeNodeId)
                path = questDocRef.path
                val existingQuest = questDocRef.get().await()
                val questModel = CloudQuestNode(
                    userId = uid,
                    nodeId = safeNodeId,
                    starsEarned = q.starsEarned.toLong(),
                    bestScore = q.bestScore.toLong(),
                    bestAccuracy = q.bestAccuracy.toLong(),
                    consecutiveFailures = q.consecutiveFailures.toLong(),
                    completedAtMillis = q.completedAtMillis
                )
                if (existingQuest.exists()) {
                    questDocRef.update(questModel.toUpdateMap()).await()
                } else {
                    questDocRef.set(questModel.toCreateMap()).await()
                }
            }

            sessions.forEach { s ->
                val sessionKey = "s_${s.timestampMillis}_${s.mode.replace(Regex("[^a-zA-Z0-9_\\-]"), "")}"
                val sessionDocRef = userDocRef.collection("sessions").document(sessionKey)
                path = sessionDocRef.path
                val existingSession = sessionDocRef.get().await()
                if (!existingSession.exists()) {
                    val sessionModel = CloudSessionRecord(
                        userId = uid,
                        timestampMillis = s.timestampMillis,
                        epochDay = s.epochDay,
                        mode = s.mode,
                        difficulty = s.difficulty,
                        durationSeconds = s.durationSeconds.toLong(),
                        totalAnswered = s.totalAnswered.toLong(),
                        correctCount = s.correctCount.toLong(),
                        wrongCount = s.wrongCount.toLong(),
                        accuracyPercent = s.accuracyPercent.toLong(),
                        score = s.score.toLong(),
                        qpm = s.qpm,
                        maxCombo = s.maxCombo.toLong(),
                        peakTier = s.peakTier.toLong(),
                        xpEarned = s.xpEarned.toLong(),
                        coinsEarned = s.coinsEarned.toLong(),
                        botName = s.botName,
                        botScore = s.botScore.toLong(),
                        wonBotMatch = s.wonBotMatch,
                        questNodeId = s.questNodeId
                    )
                    sessionDocRef.set(sessionModel.toCreateMap()).await()
                }
            }

            // Update public weekly leaderboard row (no PII)
            val weekKey = currentWeekKey()
            val entryId = "${weekKey}_$uid"
            val lbDocRef = db.collection("weekly_leaderboard").document(entryId)
            path = lbDocRef.path
            val existingLb = lbDocRef.get().await()
            val lbModel = WeeklyLeaderboardEntry(
                userId = uid,
                weekKey = weekKey,
                displayName = profile.displayName,
                equippedMascotId = profile.equippedMascotId,
                equippedHatId = profile.equippedHatId,
                equippedColorId = profile.equippedColorId,
                prestigeStars = profile.prestigeStars.toLong(),
                weeklyXp = profile.xp.toLong(),
                bestQpm = profile.bestQpm,
                botElo = profile.botElo.toLong()
            )
            if (existingLb.exists()) {
                lbDocRef.update(lbModel.toUpdateMap()).await()
            } else {
                lbDocRef.set(lbModel.toCreateMap()).await()
            }

            Result.success(
                CloudSyncSummary(
                    syncedAtMillis = System.currentTimeMillis(),
                    level = profile.level,
                    xp = profile.xp,
                    questCount = quests.size,
                    sessionCount = sessions.size,
                    restoredFromCloud = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncWithStrategy(strategy: CloudRestoreStrategy): Result<CloudSyncSummary> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val userDocRef = db.collection("users").document(uid)
            path = userDocRef.path

            if (strategy == CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL) {
                return pushBackupToCloud()
            }

            val cloudSnap = userDocRef.get().await()
            val cloud = if (cloudSnap.exists()) {
                cloudSnap.toObject(UserCloudBackup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            if (cloud == null) {
                return pushBackupToCloud()
            }

            val cloudQuestsSnap = userDocRef.collection("quests").get().await()
            val cloudQuests = cloudQuestsSnap.toObjects(
                CloudQuestNode::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            val cloudSessionsSnap = userDocRef.collection("sessions").get().await()
            val cloudSessions = cloudSessionsSnap.toObjects(
                CloudSessionRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            val localProfile = localDao.getProfileOnce() ?: UserProfileEntity()
            val localUnlocked = localDao.getAllUnlockedRewardsOnce().map { it.rewardId }.toSet()
            val localChests = localDao.getAllClaimedChestsOnce().map { it.chestId }.toSet()
            val localQuests = localDao.getAllQuestProgressOnce().associateBy { it.nodeId }
            val localSessions = localDao.getAllSessionsOnce()
            val localMissions = localDao.getAllMissionsOnce()
            val localOpStats = localDao.getAllOperationStatsOnce()
            val localMemory = localDao.getAllMemoryFactsOnce()
            val localMistakes = localDao.getAllMistakesOnce()

            val mergedProfile = when (strategy) {
                CloudRestoreStrategy.USE_CLOUD -> cloud.toLocalProfile(localProfile)
                CloudRestoreStrategy.MERGE_BOTH -> mergeProfiles(localProfile, cloud)
                CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL -> localProfile
            }

            val mergedUnlockedIds = if (strategy == CloudRestoreStrategy.USE_CLOUD) {
                cloud.unlockedRewardIds.toSet()
            } else {
                localUnlocked + cloud.unlockedRewardIds
            }

            val mergedChestIds = if (strategy == CloudRestoreStrategy.USE_CLOUD) {
                cloud.claimedChestIds.toSet()
            } else {
                localChests + cloud.claimedChestIds
            }

            val mergedQuestsMap = LinkedHashMap<String, QuestProgressEntity>()
            if (strategy == CloudRestoreStrategy.MERGE_BOTH) {
                mergedQuestsMap.putAll(localQuests)
            }
            cloudQuests.forEach { cq ->
                val nodeId = cq.nodeId.ifBlank { cq.id }
                val existing = mergedQuestsMap[nodeId]
                val incoming = QuestProgressEntity(
                    nodeId = nodeId,
                    starsEarned = cq.starsEarned.toInt(),
                    bestScore = cq.bestScore.toInt(),
                    bestAccuracy = cq.bestAccuracy.toInt(),
                    completedAtMillis = cq.completedAtMillis,
                    consecutiveFailures = cq.consecutiveFailures.toInt()
                )
                mergedQuestsMap[nodeId] = if (existing == null) incoming else {
                    QuestProgressEntity(
                        nodeId = nodeId,
                        starsEarned = maxOf(existing.starsEarned, incoming.starsEarned),
                        bestScore = maxOf(existing.bestScore, incoming.bestScore),
                        bestAccuracy = maxOf(existing.bestAccuracy, incoming.bestAccuracy),
                        completedAtMillis = maxOf(existing.completedAtMillis, incoming.completedAtMillis),
                        consecutiveFailures = minOf(existing.consecutiveFailures, incoming.consecutiveFailures)
                    )
                }
            }

            val existingKeys = localSessions.map { "${it.timestampMillis}_${it.mode}_${it.score}" }.toMutableSet()
            val mergedSessions = if (strategy == CloudRestoreStrategy.USE_CLOUD) {
                mutableListOf()
            } else {
                localSessions.toMutableList()
            }
            if (strategy == CloudRestoreStrategy.USE_CLOUD) existingKeys.clear()
            cloudSessions.forEach { cs ->
                val key = "${cs.timestampMillis}_${cs.mode}_${cs.score}"
                if (existingKeys.add(key)) {
                    mergedSessions.add(
                        SessionHistoryEntity(
                            timestampMillis = cs.timestampMillis,
                            epochDay = cs.epochDay,
                            mode = cs.mode,
                            difficulty = cs.difficulty,
                            durationSeconds = cs.durationSeconds.toInt(),
                            totalAnswered = cs.totalAnswered.toInt(),
                            correctCount = cs.correctCount.toInt(),
                            wrongCount = cs.wrongCount.toInt(),
                            accuracyPercent = cs.accuracyPercent.toInt(),
                            score = cs.score.toInt(),
                            qpm = cs.qpm,
                            maxCombo = cs.maxCombo.toInt(),
                            peakTier = cs.peakTier.toInt(),
                            xpEarned = cs.xpEarned.toInt(),
                            coinsEarned = cs.coinsEarned.toInt(),
                            botName = cs.botName,
                            botScore = cs.botScore.toInt(),
                            wonBotMatch = cs.wonBotMatch,
                            questNodeId = cs.questNodeId
                        )
                    )
                }
            }

            localDao.replaceAllDataAtomically(
                profile = mergedProfile.copy(id = 1, onboardingCompleted = true),
                sessions = mergedSessions.sortedByDescending { it.timestampMillis }.take(120),
                questProgress = mergedQuestsMap.values.toList(),
                unlockedRewards = mergedUnlockedIds.map { UnlockedRewardEntity(it) },
                claimedChests = mergedChestIds.map { ClaimedChestEntity(it) },
                dailyMissions = localMissions,
                operationStats = localOpStats,
                memoryFacts = localMemory,
                mistakes = localMistakes
            )

            if (strategy == CloudRestoreStrategy.MERGE_BOTH) {
                return pushBackupToCloud()
            }

            Result.success(
                CloudSyncSummary(
                    syncedAtMillis = System.currentTimeMillis(),
                    level = mergedProfile.level,
                    xp = mergedProfile.xp,
                    questCount = mergedQuestsMap.size,
                    sessionCount = mergedSessions.size,
                    restoredFromCloud = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudAccountAndData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val userDocRef = db.collection("users").document(uid)

            path = "users/$uid/quests"
            val quests = userDocRef.collection("quests").get().await()
            quests.documents.forEach { it.reference.delete().await() }

            path = "users/$uid/sessions"
            val sessions = userDocRef.collection("sessions").get().await()
            sessions.documents.forEach { it.reference.delete().await() }

            val lbEntryId = "${currentWeekKey()}_$uid"
            path = "weekly_leaderboard/$lbEntryId"
            val lbRef = db.collection("weekly_leaderboard").document(lbEntryId)
            if (lbRef.get().await().exists()) {
                lbRef.delete().await()
            }

            path = userDocRef.path
            if (userDocRef.get().await().exists()) {
                userDocRef.delete().await()
            }

            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun mergeProfiles(local: UserProfileEntity, cloud: UserCloudBackup): UserProfileEntity {
        val localLessons = local.completedLessonIds.split(",").filter { it.isNotBlank() }.toSet()
        val cloudLessons = cloud.completedLessonIds.split(",").filter { it.isNotBlank() }.toSet()
        val localMilestones = local.claimedStreakMilestones.split(",").filter { it.isNotBlank() }.toSet()
        val cloudMilestones = cloud.claimedStreakMilestones.split(",").filter { it.isNotBlank() }.toSet()

        return local.copy(
            displayName = if (cloud.xp > local.xp) cloud.displayName else local.displayName,
            xp = maxOf(local.xp, cloud.xp.toInt()),
            level = maxOf(local.level, cloud.level.toInt()),
            sparkCoins = maxOf(local.sparkCoins, cloud.sparkCoins.toInt()),
            sparkGems = maxOf(local.sparkGems, cloud.sparkGems.toInt()),
            currentStreak = if (cloud.lastPlayedEpochDay > local.lastPlayedEpochDay) cloud.currentStreak.toInt() else maxOf(local.currentStreak, cloud.currentStreak.toInt()),
            bestStreak = maxOf(local.bestStreak, cloud.bestStreak.toInt()),
            lastPlayedEpochDay = maxOf(local.lastPlayedEpochDay, cloud.lastPlayedEpochDay),
            botElo = maxOf(local.botElo, cloud.botElo.toInt()),
            totalSolved = maxOf(local.totalSolved, cloud.totalSolved.toInt()),
            totalCorrect = maxOf(local.totalCorrect, cloud.totalCorrect.toInt()),
            bestQpm = maxOf(local.bestQpm, cloud.bestQpm),
            bestScore = maxOf(local.bestScore, cloud.bestScore.toInt()),
            streakFreezes = maxOf(local.streakFreezes, cloud.streakFreezes.toInt()),
            prestigeStars = maxOf(local.prestigeStars, cloud.prestigeStars.toInt()),
            completedLessonIds = (localLessons + cloudLessons).joinToString(","),
            claimedStreakMilestones = (localMilestones + cloudMilestones).joinToString(","),
            lastStreakRewardEpochDay = maxOf(local.lastStreakRewardEpochDay, cloud.lastStreakRewardEpochDay),
            onboardingCompleted = true
        )
    }

    private fun UserProfileEntity.toCloudBackup(
        uid: String,
        unlockedIds: List<String>,
        chestIds: List<String>
    ): UserCloudBackup = UserCloudBackup(
        userId = uid,
        displayName = displayName,
        xp = xp.toLong(),
        level = level.toLong(),
        sparkCoins = sparkCoins.toLong(),
        sparkGems = sparkGems.toLong(),
        currentStreak = currentStreak.toLong(),
        bestStreak = bestStreak.toLong(),
        lastPlayedEpochDay = lastPlayedEpochDay,
        botElo = botElo.toLong(),
        totalSolved = totalSolved.toLong(),
        totalCorrect = totalCorrect.toLong(),
        bestQpm = bestQpm,
        bestScore = bestScore.toLong(),
        streakFreezes = streakFreezes.toLong(),
        prestigeStars = prestigeStars.toLong(),
        equippedMascotId = equippedMascotId,
        equippedThemeId = equippedThemeId,
        equippedHatId = equippedHatId,
        equippedColorId = equippedColorId,
        equippedFxId = equippedFxId,
        unlockedRewardIds = unlockedIds,
        claimedChestIds = chestIds,
        completedLessonIds = completedLessonIds,
        mascotSavedCoats = mascotSavedCoats,
        claimedStreakMilestones = claimedStreakMilestones,
        lastStreakRewardEpochDay = lastStreakRewardEpochDay,
        dailyGoalMinutes = dailyGoalMinutes.toLong(),
        autoSubmitEnabled = autoSubmitEnabled,
        hapticsEnabled = hapticsEnabled,
        soundEnabled = soundEnabled,
        mascotVoicesEnabled = mascotVoicesEnabled,
        numpadCalculatorLayout = numpadCalculatorLayout,
        surfaceThemeId = surfaceThemeId,
        accentColorId = accentColorId,
        soundPackId = soundPackId,
        syncVersion = 1L
    )

    private fun UserCloudBackup.toLocalProfile(fallback: UserProfileEntity): UserProfileEntity = fallback.copy(
        displayName = displayName,
        xp = xp.toInt(),
        level = level.toInt().coerceAtLeast(1),
        sparkCoins = sparkCoins.toInt(),
        sparkGems = sparkGems.toInt(),
        currentStreak = currentStreak.toInt(),
        bestStreak = bestStreak.toInt(),
        lastPlayedEpochDay = lastPlayedEpochDay,
        botElo = botElo.toInt(),
        totalSolved = totalSolved.toInt(),
        totalCorrect = totalCorrect.toInt(),
        bestQpm = bestQpm,
        bestScore = bestScore.toInt(),
        streakFreezes = streakFreezes.toInt(),
        prestigeStars = prestigeStars.toInt(),
        equippedMascotId = equippedMascotId,
        equippedThemeId = equippedThemeId,
        equippedHatId = equippedHatId,
        equippedColorId = equippedColorId,
        equippedFxId = equippedFxId,
        completedLessonIds = completedLessonIds,
        mascotSavedCoats = mascotSavedCoats,
        claimedStreakMilestones = claimedStreakMilestones,
        lastStreakRewardEpochDay = lastStreakRewardEpochDay,
        dailyGoalMinutes = dailyGoalMinutes.toInt().coerceIn(5, 120),
        autoSubmitEnabled = autoSubmitEnabled,
        hapticsEnabled = hapticsEnabled,
        soundEnabled = soundEnabled,
        mascotVoicesEnabled = mascotVoicesEnabled,
        numpadCalculatorLayout = numpadCalculatorLayout,
        surfaceThemeId = surfaceThemeId,
        accentColorId = accentColorId,
        soundPackId = soundPackId,
        onboardingCompleted = true
    )
}
