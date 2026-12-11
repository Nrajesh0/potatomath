package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.local.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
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
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun currentWeekKey(): String {
        val now = System.currentTimeMillis()
        val tzOffset = TimeZone.getDefault().getOffset(now)
        val epochDay = (now + tzOffset) / 86_400_000L
        return "w_${(epochDay + 3L) / 7L}"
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
        var docPath = "weekly_leaderboard/unauthenticated"
        return try {
            val uid = requireUserId()
            val entryId = "${weekKey}_$uid"
            val docRef = db.collection("weekly_leaderboard").document(entryId)
            docPath = docRef.path
            val existing = docRef.get().await()
            val entry = WeeklyLeaderboardEntry(
                userId = uid,
                weekKey = weekKey,
                displayName = profile.displayName.trim().ifBlank { "Speedster" }.take(30),
                equippedMascotId = profile.equippedMascotId,
                equippedHatId = profile.equippedHatId,
                equippedColorId = profile.equippedColorId,
                prestigeStars = profile.prestigeStars.toLong(),
                weeklyXp = profile.xp.toLong().coerceIn(0L, 2_000_000L),
                bestQpm = profile.bestQpm.coerceIn(0.0, 250.0),
                botElo = profile.botElo.toLong().coerceIn(0L, 5000L)
            )
            if (existing.exists()) {
                docRef.update(entry.toUpdateMap()).await()
            } else {
                docRef.set(entry.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
