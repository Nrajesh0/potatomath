package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.local.NumSparkDao
import com.example.data.local.UserProfileEntity
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.data.model.MathQuestion
import com.example.data.model.OperationType
import com.example.data.model.QuestDrillFocus
import com.example.domain.MathExpressionEvaluator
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

data class ServerLeaderboardChallenge(
    val challengeId: String,
    val weekKey: String,
    val questions: List<MathQuestion>
)

data class SubmittedChallengeAnswer(
    val qid: String,
    val answer: Int,
    val answeredAtOffsetMs: Long
)

class LeaderboardRepository(
    private val db: FirebaseFirestore,
    private val localDao: NumSparkDao,
    private val auth: FirebaseAuth = Firebase.auth,
    private val workerBaseUrl: String = ""
) {
    constructor(context: Context, localDao: NumSparkDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao = localDao,
        workerBaseUrl = context.applicationContext.getString(R.string.cloud_worker_base_url)
    )

    fun isSignedIn(): Boolean = !auth.currentUser?.uid.isNullOrBlank()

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
                        handleFirestoreError(exceptionToLog, com.example.cloud.OperationType.LIST, collectionPath)
                    }
                    throw error
                }
        )
    }

    suspend fun startLeaderboardChallenge(
        mode: GameMode,
        difficulty: Difficulty,
        durationSeconds: Int,
        operationFilter: OperationType,
        tableRange: IntRange? = null,
        cubeRange: IntRange? = null,
        squareRange: IntRange? = null,
        drillFocus: QuestDrillFocus? = null
    ): Result<ServerLeaderboardChallenge> {
        return try {
            requireUserId()
            val payload = hashMapOf<String, Any>(
                "mode" to mode.name,
                "difficulty" to difficulty.name,
                "durationSeconds" to durationSeconds.coerceIn(0, 600),
                "operationFilter" to operationFilter.name,
                "weekKey" to currentWeekKey()
            )
            if (tableRange != null) {
                payload["tableMin"] = tableRange.first
                payload["tableMax"] = tableRange.last
            }
            if (cubeRange != null) {
                payload["cubeMin"] = cubeRange.first
                payload["cubeMax"] = cubeRange.last
            }
            if (squareRange != null) {
                payload["squareMin"] = squareRange.first
                payload["squareMax"] = squareRange.last
            }
            if (drillFocus != null) {
                payload["drillFocus"] = drillFocus.name
            }

            val data = WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "startLeaderboardChallenge",
                payload = payload,
                auth = auth
            )
            val challengeId = (data["challengeId"] as? String).orEmpty()
            val weekKey = (data["weekKey"] as? String).orEmpty().ifBlank { currentWeekKey() }
            val rawQuestions = data["questions"] as? List<*>
                ?: return Result.failure(IllegalStateException("Challenge contained no questions."))

            val mappedQuestions = rawQuestions.mapIndexedNotNull { idx, item ->
                val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
                val qid = (map["qid"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                val prompt = (map["prompt"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                val expected = MathExpressionEvaluator.evaluate(prompt) ?: return@mapIndexedNotNull null
                val opName = (map["op"] as? String).orEmpty()
                val op = OperationType.entries.firstOrNull { it.name == opName } ?: OperationType.MIXED
                val tier = (map["tier"] as? Number)?.toInt()?.coerceIn(1, 4) ?: 1
                val hint = (map["hint"] as? String).orEmpty()
                MathQuestion(
                    id = idx + 1,
                    expression = prompt,
                    correctAnswer = expected,
                    operation = op,
                    tier = tier,
                    tag = op.label,
                    shortcutHint = hint,
                    isReview = false,
                    serverQid = qid
                )
            }
            if (challengeId.isBlank() || mappedQuestions.isEmpty()) {
                return Result.failure(IllegalStateException("Empty server challenge."))
            }
            Result.success(
                ServerLeaderboardChallenge(
                    challengeId = challengeId,
                    weekKey = weekKey,
                    questions = mappedQuestions
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, com.example.cloud.OperationType.WRITE, "functions/startLeaderboardChallenge")
            Result.failure(e)
        }
    }

    suspend fun submitChallengeAndPublishLeaderboard(
        challengeId: String,
        weekKey: String,
        answers: List<SubmittedChallengeAnswer>
    ): Result<Unit> {
        return try {
            requireUserId()
            if (challengeId.isBlank() || answers.isEmpty()) {
                return Result.failure(IllegalArgumentException("No server-tracked answers to submit."))
            }
            val payload = hashMapOf(
                "weekKey" to weekKey,
                "challengeId" to challengeId,
                "answers" to answers.take(300).map { a ->
                    hashMapOf(
                        "qid" to a.qid,
                        "answer" to a.answer,
                        "answeredAtOffsetMs" to a.answeredAtOffsetMs
                    )
                }
            )
            WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "publishWeeklyLeaderboard",
                payload = payload,
                auth = auth
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, com.example.cloud.OperationType.WRITE, "functions/publishWeeklyLeaderboard")
            Result.failure(e)
        }
    }

    suspend fun publishCurrentUserScore(
        profile: UserProfileEntity,
        weekKey: String = currentWeekKey()
    ): Result<Unit> {
        return try {
            requireUserId()
            // Metadata refresh only; XP & QPM are computed strictly from server-graded challenges.
            val payload = hashMapOf(
                "weekKey" to weekKey,
                "displayName" to profile.displayName.trim().ifBlank { "Speedster" }.take(30),
                "equippedMascotId" to profile.equippedMascotId,
                "equippedHatId" to profile.equippedHatId,
                "equippedColorId" to profile.equippedColorId,
                "prestigeStars" to profile.prestigeStars.coerceIn(0, 5000),
                "botElo" to profile.botElo.coerceIn(600, 5000)
            )
            WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "publishWeeklyLeaderboard",
                payload = payload,
                auth = auth
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, com.example.cloud.OperationType.WRITE, "functions/publishWeeklyLeaderboard")
            Result.failure(e)
        }
    }
}
