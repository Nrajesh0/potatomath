package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.local.NumSparkDao
import kotlinx.coroutines.flow.combine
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flatMapLatest

internal fun leagueWeekKey(nowMs: Long) = "w_${(nowMs / 86_400_000L + 3) / 7}"

data class LeagueStandings(
    val entries: List<WeeklyLeaderboardEntry>,
    val ownEntry: WeeklyLeaderboardEntry?,
    val lastPrize: String?
)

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

    private val owner = auth.currentUser?.uid
    fun isSignedIn() = owner != null && owner == auth.currentUser?.uid
    fun currentWeekKey() = leagueWeekKey(System.currentTimeMillis())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun standings(division: String?) = flow {
        while (true) {
            val now = System.currentTimeMillis()
            emit(leagueWeekKey(now))
            delay(604800000L - (now + 259200000L) % 604800000L)
        }
    }.flatMapLatest { week ->
        val uid = requireUserId()
        val previous = week.removePrefix("w_").toLong() - 1
        combine(
            observeWeeklyLeaderboard(week, division),
            db.collection("weekly_leaderboard").document("${week}_$uid").snapshots(),
            db.document("users/$uid/currency_events/league_w_$previous").snapshots()
        ) { entries, own, prize ->
            val notice = if (prize.getString("sourceType") == "LEAGUE_PRIZE") {
                "Last week · ${prize.getString("division")} #${prize.getLong("rank")} · " +
                    "+${prize.getLong("coinsDelta")} coins · +${prize.getLong("gemsDelta")} gems"
            } else null
            LeagueStandings(entries, own.toObject(WeeklyLeaderboardEntry::class.java), notice)
        }
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank() && uid == owner) { "User must be signed in before accessing leaderboard." }
        return uid
    }

    fun observeWeeklyLeaderboard(
        weekKey: String,
        division: String?,
        limitCount: Long = 50L
    ): Flow<List<WeeklyLeaderboardEntry>> = flow {
        val uid = requireUserId()
        val collectionPath = "weekly_leaderboard"
        emitAll(
            db.collection(collectionPath)
                .whereEqualTo("weekKey", weekKey)
                .let { if (division == null) it else it.whereEqualTo("division", division) }
                .orderBy("weeklyXp", Query.Direction.DESCENDING)
                .orderBy("bestQpm", Query.Direction.DESCENDING)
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
                "leagueVersion" to 1,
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
                auth = auth, expectedUid = owner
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
            if (challengeId.isBlank() || mappedQuestions.isEmpty() || mappedQuestions.size != rawQuestions.size) {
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
            val result = WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "publishWeeklyLeaderboard",
                payload = payload,
                auth = auth, expectedUid = owner
            )
            check((result["sessionXpEarned"] as? Number)?.toLong() != null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, com.example.cloud.OperationType.WRITE, "functions/publishWeeklyLeaderboard")
            Result.failure(e)
        }
    }

}
