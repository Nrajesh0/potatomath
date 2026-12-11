package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.local.NumSparkDao
import com.example.data.local.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.TimeZone

class LeaderboardRepository(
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

    fun currentWeekKey(): String {
        val now = System.currentTimeMillis()
        val tzOffset = TimeZone.getDefault().getOffset(now)
        val epochDay = (now + tzOffset) / 86_400_000L
        return "w_${(epochDay + 3L) / 7L}"
    }

    fun weekDayRange(weekKey: String): Pair<Long, Long> {
        val weekNum = weekKey.removePrefix("w_").toLongOrNull() ?: 0L
        val startEpochDay = weekNum * 7L - 3L
        return startEpochDay to (startEpochDay + 6L)
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in before accessing leaderboard." }
        return uid
    }

    fun observeWeeklyLeaderboard(
        weekKey: String = currentWeekKey(),
        limitCount: Long = 50L
    ): Flow<List<WeeklyLeaderboardEntry>> = flow {
        val uid = requireUserId()
        val collectionPath = "weekly_leaderboard"
        emitAll(
            db.collection(collectionPath)
                .whereEqualTo("weekKey", weekKey)
                .orderBy("weeklyXp", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WeeklyLeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionPath)
                    }
                    throw error
                }
        )
    }

    suspend fun publishCurrentUserScore(
        profile: UserProfileEntity,
        weekKey: String = currentWeekKey()
    ): Result<Unit> {
        return try {
            requireUserId()
            val (startEpochDay, endEpochDay) = weekDayRange(weekKey)
            val weekSessions = localDao.getSessionsForWeekOnce(startEpochDay, endEpochDay)
            val sessionPayloads = weekSessions.take(80).map { s ->
                hashMapOf(
                    "timestampMillis" to s.timestampMillis,
                    "epochDay" to s.epochDay,
                    "mode" to s.mode,
                    "difficulty" to s.difficulty,
                    "durationSeconds" to s.durationSeconds,
                    "totalAnswered" to s.totalAnswered,
                    "correctCount" to s.correctCount,
                    "wrongCount" to s.wrongCount,
                    "accuracyPercent" to s.accuracyPercent,
                    "score" to s.score,
                    "qpm" to s.qpm,
                    "maxCombo" to s.maxCombo,
                    "xpEarned" to s.xpEarned
                )
            }
            val payload = hashMapOf(
                "weekKey" to weekKey,
                "displayName" to profile.displayName.trim().ifBlank { "Speedster" }.take(30),
                "equippedMascotId" to profile.equippedMascotId,
                "equippedHatId" to profile.equippedHatId,
                "equippedColorId" to profile.equippedColorId,
                "prestigeStars" to profile.prestigeStars.coerceIn(0, 5000),
                "botElo" to profile.botElo.coerceIn(600, 5000),
                "sessions" to sessionPayloads
            )
            Firebase.functions
                .getHttpsCallable("publishWeeklyLeaderboard")
                .call(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "functions/publishWeeklyLeaderboard")
            Result.failure(e)
        }
    }
}
