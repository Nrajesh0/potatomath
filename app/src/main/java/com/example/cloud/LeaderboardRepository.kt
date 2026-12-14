package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.data.model.MathQuestion
import com.example.data.model.OperationType
import com.example.data.model.QuestDrillFocus
import com.example.domain.MathExpressionEvaluator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay

internal fun leagueWeekKey(nowMs: Long) = "w_${(nowMs / 86_400_000L + 3) / 7}"

data class LeagueStandings(
    val entries: List<WeeklyLeaderboardEntry>,
    val ownEntry: WeeklyLeaderboardEntry?,
    val lastPrize: String?,
    val checkedAt: Long = 0L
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

internal fun parseStandings(data: Map<String, Any?>): LeagueStandings {
    fun row(value: Any?): WeeklyLeaderboardEntry {
        val entry = value as? Map<*, *> ?: error("Missing league row")
        return WeeklyLeaderboardEntry(
            division = entry["division"] as String,
            displayName = entry["alias"] as String,
            weeklyXp = (entry["weeklyXp"] as Number).toLong(),
            bestQpm = (entry["bestQpm"] as Number).toDouble(),
            isMe = entry["isMe"] == true
        )
    }
    val prize = data["prize"] as? Map<*, *>
    val notice = prize?.let {
        "Last week · ${it["division"]} #${it["rank"]} · +${it["coins"]} coins · +${it["gems"]} gems"
    }
    return LeagueStandings((data["entries"] as List<*>).take(50).map(::row), data["own"]?.let(::row), notice)
}

class LeaderboardRepository(context: Context, private val auth: FirebaseAuth = Firebase.auth, private val league: com.example.league.LeagueClient? = null) {
    private val workerBaseUrl = context.applicationContext.getString(R.string.cloud_worker_base_url)
    private val cache = mutableMapOf<String, Pair<Long, LeagueStandings>>()

    private val owner = auth.currentUser?.uid
    fun isSignedIn() = owner != null && owner == auth.currentUser?.uid
    fun currentWeekKey() = leagueWeekKey(System.currentTimeMillis())

    // A repository belongs to one login. Resume collection only while the board is visible.
    fun standings(division: String?): Flow<LeagueStandings> = flow {
        val tab = division ?: "All"
        while (true) {
            val uid = requireUserId()
            val now = android.os.SystemClock.elapsedRealtime()
            val cached = cache[tab]?.takeIf { it.first > now }
            val (expires, board) = cached ?: run {
                val data = WorkerApiClient.callFunction(workerBaseUrl, "readStandings",
                    mapOf("division" to tab), auth, uid)
                val ttl = (data["refreshAfterMillis"] as? Number)?.toLong()?.coerceIn(1000L, 60000L) ?: 60000L
                (android.os.SystemClock.elapsedRealtime() + ttl to parseStandings(data).copy(checkedAt = android.os.SystemClock.elapsedRealtime())).also { cache[tab] = it }
            }
            emit(board)
            delay((expires - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(1000L))
        }
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank() && uid == owner) { "User must be signed in before accessing leaderboard." }
        return uid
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
                "leagueVersion" to if (league != null) 3 else 1,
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
            suspend fun submit() = WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "publishWeeklyLeaderboard",
                payload = payload,
                auth = auth, expectedUid = owner
            )
            // A lost reply can be retried with the same server-issued challenge ID.
            val result = try {
                submit()
            } catch (error: WorkerApiException) {
                if (error.code !in setOf("unavailable", "deadline-exceeded", "internal")) throw error
                delay(600)
                submit()
            }
            check((result["sessionXpEarned"] as? Number)?.toLong() != null)
            cache.clear()
            league?.earned(result)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, com.example.cloud.OperationType.WRITE, "functions/publishWeeklyLeaderboard")
            Result.failure(e)
        }
    }

}
