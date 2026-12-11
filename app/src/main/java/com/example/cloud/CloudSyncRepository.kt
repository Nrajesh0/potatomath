package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.local.ClaimedChestEntity
import com.example.data.local.CreditedPurchaseEntity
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
import com.google.firebase.functions.functions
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

            val walletPayload = hashMapOf(
                "earnedCoins" to profile.earnedCoins.coerceAtLeast(0),
                "spentCoins" to profile.spentCoins.coerceAtLeast(0),
                "earnedGems" to profile.earnedGems.coerceAtLeast(0),
                "spentGems" to profile.spentGems.coerceAtLeast(0)
            )
            val walletRes = Firebase.functions
                .getHttpsCallable("syncCloudWallet")
                .call(walletPayload)
                .await()
            val walletMap = walletRes.data as? Map<*, *>
            if (walletMap != null) {
                val sCoins = (walletMap["sparkCoins"] as? Number)?.toInt() ?: profile.sparkCoins
                val sGems = (walletMap["sparkGems"] as? Number)?.toInt() ?: profile.sparkGems
                val sPurchasedCoins = (walletMap["purchasedCoins"] as? Number)?.toInt() ?: profile.purchasedCoinsSynced
                val sPurchasedGems = (walletMap["purchasedGems"] as? Number)?.toInt() ?: profile.purchasedGemsSynced
                val sEarnedCoins = (walletMap["earnedCoins"] as? Number)?.toInt() ?: profile.earnedCoins
                val sSpentCoins = (walletMap["spentCoins"] as? Number)?.toInt() ?: profile.spentCoins
                val sEarnedGems = (walletMap["earnedGems"] as? Number)?.toInt() ?: profile.earnedGems
                val sSpentGems = (walletMap["spentGems"] as? Number)?.toInt() ?: profile.spentGems
                val refreshed = profile.copy(
                    purchasedCoinsSynced = maxOf(profile.purchasedCoinsSynced, sPurchasedCoins),
                    purchasedGemsSynced = maxOf(profile.purchasedGemsSynced, sPurchasedGems),
                    earnedCoins = maxOf(profile.earnedCoins, sEarnedCoins),
                    spentCoins = maxOf(profile.spentCoins, sSpentCoins),
                    earnedGems = maxOf(profile.earnedGems, sEarnedGems),
                    spentGems = maxOf(profile.spentGems, sSpentGems),
                    sparkCoins = sCoins.coerceAtLeast(0),
                    sparkGems = sGems.coerceAtLeast(0)
                )
                if (refreshed != profile) {
                    localDao.upsertProfile(refreshed)
                }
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

            val cloudReceiptsSnap = userDocRef.collection("receipts").get().await()
            val cloudReceipts = cloudReceiptsSnap.documents.map { doc ->
                CreditedPurchaseEntity(
                    tokenHash = doc.id,
                    productId = doc.getString("productId") ?: "",
                    coinsCredited = (doc.getLong("coinsAdded") ?: 0L).toInt().coerceAtLeast(0),
                    gemsCredited = (doc.getLong("gemsAdded") ?: 0L).toInt().coerceAtLeast(0)
                )
            }

            val localProfile = localDao.getProfileOnce() ?: UserProfileEntity()
            val localUnlocked = localDao.getAllUnlockedRewardsOnce().map { it.rewardId }.toSet()
            val localChests = localDao.getAllClaimedChestsOnce().map { it.chestId }.toSet()
            val localQuests = localDao.getAllQuestProgressOnce().associateBy { it.nodeId }
            val localSessions = localDao.getAllSessionsOnce()
            val localMissions = localDao.getAllMissionsOnce()
            val localOpStats = localDao.getAllOperationStatsOnce()
            val localMemory = localDao.getAllMemoryFactsOnce()
            val localMistakes = localDao.getAllMistakesOnce()
            val localCredited = localDao.getAllCreditedPurchasesOnce()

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

            val mergedCreditedPurchases = if (strategy == CloudRestoreStrategy.USE_CLOUD) {
                cloudReceipts
            } else {
                (localCredited + cloudReceipts).distinctBy { it.tokenHash }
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
                mistakes = localMistakes,
                creditedPurchases = mergedCreditedPurchases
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
        return try {
            requireUserId()
            Firebase.functions
                .getHttpsCallable("deleteUserAccountData")
                .call()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "functions/deleteUserAccountData")
            Result.failure(e)
        }
    }

    private fun mergeProfiles(local: UserProfileEntity, cloud: UserCloudBackup): UserProfileEntity {
        val localLessons = local.completedLessonIds.split(",").filter { it.isNotBlank() }.toSet()
        val cloudLessons = cloud.completedLessonIds.split(",").filter { it.isNotBlank() }.toSet()
        val localMilestones = local.claimedStreakMilestones.split(",").filter { it.isNotBlank() }.toSet()
        val cloudMilestones = cloud.claimedStreakMilestones.split(",").filter { it.isNotBlank() }.toSet()

        val cloudPurchasedCoins = cloud.purchasedCoins.toInt().coerceAtLeast(0)
        val cloudPurchasedGems = cloud.purchasedGems.toInt().coerceAtLeast(0)
        val effectiveCloudEarnedCoins = maxOf(
            cloud.earnedCoins.toInt().coerceAtLeast(0),
            (cloud.sparkCoins.toInt() - 100 - cloudPurchasedCoins).coerceAtLeast(0)
        )
        val effectiveCloudEarnedGems = maxOf(
            cloud.earnedGems.toInt().coerceAtLeast(0),
            (cloud.sparkGems.toInt() - cloudPurchasedGems).coerceAtLeast(0)
        )
        val cloudSpentCoins = cloud.spentCoins.toInt().coerceAtLeast(0)
        val cloudSpentGems = cloud.spentGems.toInt().coerceAtLeast(0)

        val mergedPurchasedCoins = maxOf(local.purchasedCoinsSynced, cloudPurchasedCoins)
        val mergedPurchasedGems = maxOf(local.purchasedGemsSynced, cloudPurchasedGems)
        val mergedEarnedCoins = maxOf(local.earnedCoins, effectiveCloudEarnedCoins)
        val mergedEarnedGems = maxOf(local.earnedGems, effectiveCloudEarnedGems)
        val mergedSpentCoins = maxOf(local.spentCoins, cloudSpentCoins)
        val mergedSpentGems = maxOf(local.spentGems, cloudSpentGems)

        val mergedCoins = (100 + mergedPurchasedCoins + mergedEarnedCoins - mergedSpentCoins).coerceAtLeast(0)
        val mergedGems = (mergedPurchasedGems + mergedEarnedGems - mergedSpentGems).coerceAtLeast(0)

        return local.copy(
            displayName = if (cloud.xp > local.xp) cloud.displayName else local.displayName,
            xp = maxOf(local.xp, cloud.xp.toInt()),
            level = maxOf(local.level, cloud.level.toInt()),
            sparkCoins = mergedCoins,
            sparkGems = mergedGems,
            purchasedCoinsSynced = mergedPurchasedCoins,
            purchasedGemsSynced = mergedPurchasedGems,
            earnedCoins = mergedEarnedCoins,
            spentCoins = mergedSpentCoins,
            earnedGems = mergedEarnedGems,
            spentGems = mergedSpentGems,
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
        purchasedCoins = purchasedCoinsSynced.toLong(),
        purchasedGems = purchasedGemsSynced.toLong(),
        earnedCoins = earnedCoins.toLong(),
        spentCoins = spentCoins.toLong(),
        earnedGems = earnedGems.toLong(),
        spentGems = spentGems.toLong(),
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

    private fun UserCloudBackup.toLocalProfile(fallback: UserProfileEntity): UserProfileEntity {
        val cloudPurchasedCoins = purchasedCoins.toInt().coerceAtLeast(0)
        val cloudPurchasedGems = purchasedGems.toInt().coerceAtLeast(0)
        val effectiveEarnedCoins = maxOf(
            earnedCoins.toInt().coerceAtLeast(0),
            (sparkCoins.toInt() - 100 - cloudPurchasedCoins).coerceAtLeast(0)
        )
        val effectiveEarnedGems = maxOf(
            earnedGems.toInt().coerceAtLeast(0),
            (sparkGems.toInt() - cloudPurchasedGems).coerceAtLeast(0)
        )
        return fallback.copy(
            displayName = displayName,
            xp = xp.toInt(),
            level = level.toInt().coerceAtLeast(1),
            sparkCoins = sparkCoins.toInt().coerceAtLeast(0),
            sparkGems = sparkGems.toInt().coerceAtLeast(0),
            purchasedCoinsSynced = cloudPurchasedCoins,
            purchasedGemsSynced = cloudPurchasedGems,
            earnedCoins = effectiveEarnedCoins,
            spentCoins = spentCoins.toInt().coerceAtLeast(0),
            earnedGems = effectiveEarnedGems,
            spentGems = spentGems.toInt().coerceAtLeast(0),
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
}
