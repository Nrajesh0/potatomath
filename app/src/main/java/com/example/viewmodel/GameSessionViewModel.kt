package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEffectEngine
import com.example.cloud.LeaderboardRepository
import com.example.cloud.SubmittedChallengeAnswer
import com.example.data.model.BotOpponent
import com.example.data.model.BotPlayStyle
import com.example.data.model.Difficulty
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.MathQuestion
import com.example.data.model.MissedQuestionReview
import com.example.data.model.OperationType
import com.example.data.model.QuestNode
import com.example.data.model.QuestTipKind
import com.example.data.model.SessionSummaryResult
import com.example.data.repository.NumSparkRepository
import com.example.data.repository.OperationAttemptRecord
import com.example.domain.ActiveGameClock
import com.example.domain.MathQuestionGenerator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.example.data.model.earnedAccuracyPercent
import kotlin.math.roundToInt
import kotlin.random.Random

enum class FeedbackFlash { NONE, CORRECT, RETRY, WRONG }

enum class RankedRunStatus { OFFLINE_PRACTICE, CONNECTING, RANKED, SUBMITTED, SUBMISSION_FAILED }

data class GameSessionUiState(
    val mode: GameMode = GameMode.SPEED_DRILL,
    val difficulty: Difficulty = Difficulty.EASY,
    val operationFilter: OperationType = OperationType.MIXED,
    val totalDurationSeconds: Int = 120,
    val remainingSeconds: Int = 120,
    val elapsedSeconds: Int = 0,
    val currentQuestion: MathQuestion = MathQuestion(0, "12 + 8", 20, OperationType.ADD, 1),
    val typedInput: String = "",
    val triesRemaining: Int = 3,
    val score: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val currentCombo: Int = 0,
    val maxCombo: Int = 0,
    val currentTier: Int = 1,
    val peakTier: Int = 1,
    val tierProgress: Float = 0f,
    val tierUpBannerText: String? = null,
    val feedbackFlash: FeedbackFlash = FeedbackFlash.NONE,
    val feedbackNonce: Int = 0,
    val lastPointsText: String? = null,
    val lastCorrectionText: String? = null,
    val pipReactionLine: String = "Find your rhythm!",
    val heartsRemaining: Int = 3,
    val survivalQuestionProgress: Float = 1f,
    val questNode: QuestNode? = null,
    val botOpponent: BotOpponent? = null,
    val botScore: Int = 0,
    val botSolvedCount: Int = 0,
    val botStatusTicker: String = "Ready...",
    val autoSubmitEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val isFinished: Boolean = false,
    val saveFailed: Boolean = false,
    val rankedStatus: RankedRunStatus = RankedRunStatus.OFFLINE_PRACTICE,
    val summary: SessionSummaryResult? = null
) {
    val totalAnswered: Int get() = correctCount + wrongCount
    val accuracyPercent: Int
        get() = if (totalAnswered == 0) 100 else earnedAccuracyPercent(correctCount, totalAnswered)

    val comboMultiplier: Int
        get() = when {
            currentCombo >= 15 -> 4
            currentCombo >= 10 -> 3
            currentCombo >= 5 -> 2
            else -> 1
        }

    val isFeverMode: Boolean get() = currentCombo >= 5
}

class GameSessionViewModel(
    private val repository: NumSparkRepository,
    private val leaderboardRepository: LeaderboardRepository? = null,
    nowMs: () -> Long = { System.nanoTime() / 1_000_000L }
) : ViewModel() {

    private val generator = MathQuestionGenerator()
    private val _uiState = MutableStateFlow(GameSessionUiState())
    val uiState: StateFlow<GameSessionUiState> = _uiState.asStateFlow()
    private val isPausedFlow = MutableStateFlow(false)

    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var survivalJob: Job? = null
    private var tierBannerJob: Job? = null
    private var feedbackResetJob: Job? = null
    private var challengeFetchJob: Job? = null
    private val clock = ActiveGameClock(nowMs)
    private var sessionNumber = 0L
    val hasStarted: Boolean get() = sessionNumber != 0L
    private var questionShownAtMs = 0L
    private val attemptRecords = mutableListOf<OperationAttemptRecord>()
    private val missedReviews = mutableListOf<MissedQuestionReview>()
    private val serverQuestionQueue = ArrayDeque<MathQuestion>()
    private val submittedChallengeAnswers = mutableListOf<SubmittedChallengeAnswer>()
    private var activeChallengeId: String? = null
    private var activeChallengeWeekKey: String = ""
    private var challengeIssuedLocalMs: Long = System.nanoTime() / 1_000_000L
    private var lastRecordedAnswerOffsetMs: Long = 0L
    private var lastWrongTyped: String? = null
    private var hasRecordedSession = false
    private var pausedDuringConnect = false

    fun startSession(
        mode: GameMode,
        difficulty: Difficulty,
        durationSeconds: Int,
        operation: OperationType,
        autoSubmit: Boolean,
        questNodeId: String? = null,
        questAssistActive: Boolean = false,
        botId: String? = null
    ) {
        cancelJobs()
        sessionNumber++
        attemptRecords.clear()
        missedReviews.clear()
        serverQuestionQueue.clear()
        submittedChallengeAnswers.clear()
        activeChallengeId = null
        activeChallengeWeekKey = ""
        lastRecordedAnswerOffsetMs = 0L
        lastWrongTyped = null
        hasRecordedSession = false
        pausedDuringConnect = false

        val isDailySeeded = mode == GameMode.DAILY_CHALLENGE
        if (isDailySeeded) {
            val today = repository.currentEpochDay()
            generator.resetHistory(seed = today * 7919L + 1337L)
        } else {
            generator.resetHistory(seed = null)
        }

        val questNode = if (mode == GameMode.QUEST && questNodeId != null) {
            GameCatalog.getQuestById(questNodeId).withAdaptiveAssist(questAssistActive)
        } else null

        val botOpponent = if (mode == GameMode.BOT_DUEL && botId != null) {
            GameCatalog.getBotById(botId)
        } else null

        val resolvedDiff = when {
            isDailySeeded -> Difficulty.MEDIUM
            questNode != null -> questNode.difficulty
            botOpponent != null -> botOpponent.difficulty
            else -> difficulty
        }
        val resolvedDur = when {
            isDailySeeded -> 120
            questNode != null -> questNode.durationSeconds
            botOpponent != null -> botOpponent.durationSeconds
            else -> durationSeconds
        }
        val resolvedOp = when {
            isDailySeeded -> OperationType.MIXED
            questNode != null -> questNode.operation
            else -> operation
        }

        val firstQuestion = generator.nextQuestion(
            difficulty = resolvedDiff,
            operationFilter = resolvedOp,
            tier = 1,
            allowReview = !isDailySeeded,
            tableRange = questNode?.tableRange,
            cubeRange = questNode?.cubeRange,
            squareRange = questNode?.squareRange,
            drillFocus = questNode?.drillFocus
        )
        clock.reset()
        questionShownAtMs = 0L

        _uiState.value = GameSessionUiState(
            mode = mode,
            difficulty = resolvedDiff,
            operationFilter = resolvedOp,
            totalDurationSeconds = resolvedDur,
            remainingSeconds = resolvedDur,
            elapsedSeconds = 0,
            currentQuestion = firstQuestion,
            typedInput = "",
            triesRemaining = 3,
            score = 0,
            correctCount = 0,
            wrongCount = 0,
            currentCombo = 0,
            maxCombo = 0,
            currentTier = 1,
            peakTier = 1,
            tierProgress = 0f,
            heartsRemaining = 3,
            survivalQuestionProgress = 1f,
            questNode = questNode,
            botOpponent = botOpponent,
            botScore = 0,
            botSolvedCount = 0,
            botStatusTicker = botOpponent?.let { "${it.name} · ${it.playStyle.badge}" } ?: "",
            autoSubmitEnabled = autoSubmit,
            pipReactionLine = when (mode) {
                GameMode.DAILY_CHALLENGE -> "Today's seeded gauntlet — chase Diamond!"
                GameMode.BOT_DUEL -> "Outpace ${botOpponent?.name ?: "the bot"}!"
                GameMode.QUEST -> when {
                    (questNode?.targetCombo ?: 0) > 0 ->
                        "Hit ${questNode?.targetCombo}× streak & ${questNode?.targetCorrect} solved!"
                    !questNode?.conceptTag.isNullOrBlank() ->
                        "${questNode?.conceptTag} · Goal ${questNode?.targetCorrect}"
                    else ->
                        "Goal: ${questNode?.targetCorrect ?: 15} solved · ${questNode?.targetAccuracy ?: 85}% acc"
                }
                GameMode.SURVIVAL -> "3 hearts · stay sharp!"
                else -> "Build a streak to level up!"
            },
            isFinished = false,
            summary = null
        )

        isPausedFlow.value = false
        if (mode == GameMode.QUEST) {
            SoundEffectEngine.playQuestStart()
        } else {
            SoundEffectEngine.playSprintStart()
        }

        val lbRepo = leaderboardRepository
        val ranked = lbRepo != null && lbRepo.isSignedIn()
        if (mode == GameMode.SURVIVAL) {
            startSurvivalQuestionTimer()
            startSessionTimer(countdown = false)
        } else if (!ranked) {
            startSessionTimer(countdown = true)
        }

        if (mode == GameMode.BOT_DUEL && botOpponent != null) {
            startBotSimulation(botOpponent)
        }

        if (lbRepo != null && ranked) {
            _uiState.update { it.copy(rankedStatus = RankedRunStatus.CONNECTING) }
            challengeFetchJob = viewModelScope.launch {
                val challengeRes = withTimeoutOrNull(3500L) {
                    lbRepo.startLeaderboardChallenge(
                        mode = mode,
                        difficulty = resolvedDiff,
                        durationSeconds = resolvedDur,
                        operationFilter = resolvedOp,
                        tableRange = questNode?.tableRange,
                        cubeRange = questNode?.cubeRange,
                        squareRange = questNode?.squareRange,
                        drillFocus = questNode?.drillFocus
                    )
                }
                val challenge = challengeRes?.getOrNull()
                if (_uiState.value.isFinished) return@launch
                clock.reset()
                clock.setPaused(_uiState.value.isPaused)
                if (challenge == null || _uiState.value.isPaused || pausedDuringConnect) {
                    _uiState.update { it.copy(rankedStatus = RankedRunStatus.SUBMISSION_FAILED) }
                } else {
                    activeChallengeId = challenge.challengeId
                    activeChallengeWeekKey = challenge.weekKey
                    challengeIssuedLocalMs = System.nanoTime() / 1_000_000L
                    lastRecordedAnswerOffsetMs = 0L
                    serverQuestionQueue.clear()
                    serverQuestionQueue.addAll(challenge.questions)
                    val first = serverQuestionQueue.removeFirst()
                    _uiState.update { it.copy(currentQuestion = first, rankedStatus = RankedRunStatus.RANKED) }
                }
                startSessionTimer(countdown = true)
            }
        } else {
            _uiState.update { it.copy(rankedStatus = RankedRunStatus.OFFLINE_PRACTICE) }
        }
    }

    private fun drawNextQuestion(
        difficulty: Difficulty,
        operationFilter: OperationType,
        tier: Int,
        allowReview: Boolean,
        questNode: QuestNode?
    ): MathQuestion {
        if (serverQuestionQueue.isNotEmpty()) {
            return serverQuestionQueue.removeFirst().copy(tier = tier)
        }
        return generator.nextQuestion(
            difficulty = difficulty,
            operationFilter = operationFilter,
            tier = tier,
            allowReview = allowReview,
            tableRange = questNode?.tableRange,
            cubeRange = questNode?.cubeRange,
            squareRange = questNode?.squareRange,
            drillFocus = questNode?.drillFocus
        )
    }

    private fun recordServerAnswerIfNeeded(
        question: MathQuestion,
        submittedAnswer: Int,
        nowMs: Long
    ) {
        val qid = question.serverQid ?: return
        if (activeChallengeId.isNullOrBlank()) return
        val offsetMs = maxOf(
            (nowMs - challengeIssuedLocalMs).coerceAtLeast(150L),
            lastRecordedAnswerOffsetMs + 160L
        )
        if (offsetMs > 60_000L) return
        lastRecordedAnswerOffsetMs = offsetMs
        submittedChallengeAnswers.add(
            SubmittedChallengeAnswer(
                qid = qid,
                answer = submittedAnswer,
                answeredAtOffsetMs = offsetMs
            )
        )
    }

    fun setPaused(paused: Boolean) {
        if (_uiState.value.isFinished) return
        if (paused && (activeChallengeId != null || _uiState.value.rankedStatus == RankedRunStatus.CONNECTING)) {
            if (_uiState.value.rankedStatus == RankedRunStatus.CONNECTING) {
                pausedDuringConnect = true
            }
            activeChallengeId = null
            _uiState.update { it.copy(rankedStatus = RankedRunStatus.SUBMISSION_FAILED) }
        }
        clock.setPaused(paused)
        isPausedFlow.value = paused
        _uiState.update { it.copy(isPaused = paused) }
    }

    fun toggleAutoSubmitInSession() {
        val nextEnabled = !_uiState.value.autoSubmitEnabled
        _uiState.update { it.copy(autoSubmitEnabled = nextEnabled) }
        if (nextEnabled) {
            val s = _uiState.value
            if (!s.isFinished && !s.isPaused && s.typedInput == s.currentQuestion.correctAnswer.toString()) {
                handleAnswerEvaluation(isCorrect = true)
            }
        }
    }

    fun onDigitPressed(digit: String) {
        val state = _uiState.value
        if (state.isFinished || state.rankedStatus == RankedRunStatus.CONNECTING || state.isPaused) return
        if (state.typedInput.length >= 6) return
        SoundEffectEngine.playTap()

        val nextInput = state.typedInput + digit
        _uiState.update {
            it.copy(
                typedInput = nextInput,
                feedbackFlash = if (it.feedbackFlash == FeedbackFlash.RETRY || it.feedbackFlash == FeedbackFlash.WRONG) {
                    FeedbackFlash.NONE
                } else it.feedbackFlash
            )
        }

        if (state.autoSubmitEnabled) {
            val targetStr = state.currentQuestion.correctAnswer.toString()
            if (nextInput == targetStr) {
                handleAnswerEvaluation(isCorrect = true)
            } else if (nextInput.length >= targetStr.length) {
                lastWrongTyped = nextInput
                handleAnswerEvaluation(isCorrect = false)
            }
        }
    }

    fun onBackspace() {
        val state = _uiState.value
        if (state.isFinished || state.rankedStatus == RankedRunStatus.CONNECTING || state.isPaused || state.typedInput.isEmpty()) return
        SoundEffectEngine.playTap()
        _uiState.update { it.copy(typedInput = it.typedInput.dropLast(1)) }
    }

    fun onClear() {
        val state = _uiState.value
        if (state.isFinished || state.rankedStatus == RankedRunStatus.CONNECTING || state.isPaused) return
        SoundEffectEngine.playTap()
        _uiState.update { it.copy(typedInput = "") }
    }

    fun onManualSubmit() {
        val state = _uiState.value
        if (state.isFinished || state.rankedStatus == RankedRunStatus.CONNECTING || state.isPaused || state.typedInput.isEmpty()) return
        val parsed = state.typedInput.toIntOrNull()
        val ok = parsed == state.currentQuestion.correctAnswer
        if (!ok) lastWrongTyped = state.typedInput
        handleAnswerEvaluation(ok)
    }

    private fun finishIfExpired(): Boolean {
        val state = _uiState.value
        if (state.mode == GameMode.SURVIVAL || !clock.expired(state.totalDurationSeconds)) return false
        _uiState.update { it.copy(remainingSeconds = 0, elapsedSeconds = it.totalDurationSeconds) }
        finishSession()
        return true
    }

    private fun survivalLimitMs(tier: Int) = when (tier) {
        1 -> 9500L
        2 -> 8000L
        3 -> 6500L
        else -> 5200L
    }

    private fun handleAnswerEvaluation(isCorrect: Boolean) {
        val state = _uiState.value
        if (state.isFinished || state.isPaused || finishIfExpired()) return
        val now = System.nanoTime() / 1_000_000L
        val responseMs = (clock.elapsedMs() - questionShownAtMs).coerceAtLeast(150L)
        val timedOut = state.mode == GameMode.SURVIVAL && responseMs >= survivalLimitMs(state.currentTier)
        val allowReview = state.mode != GameMode.DAILY_CHALLENGE

        if (isCorrect && !timedOut) {
            val wasReview = state.currentQuestion.isReview
            recordServerAnswerIfNeeded(
                question = state.currentQuestion,
                submittedAnswer = state.currentQuestion.correctAnswer,
                nowMs = now
            )
            attemptRecords.add(
                OperationAttemptRecord(
                    operation = state.currentQuestion.operation,
                    isCorrect = true,
                    responseMs = responseMs
                )
            )
            lastWrongTyped = null
            val isFirstTry = state.triesRemaining == 3
            val newCorrect = state.correctCount + 1
            val newCombo = if (isFirstTry) state.currentCombo + 1 else 1
            val newMaxCombo = maxOf(state.maxCombo, newCombo)
            val multiplier = when {
                newCombo >= 15 -> 4
                newCombo >= 10 -> 3
                newCombo >= 5 -> 2
                else -> 1
            }
            val speedBonus = if (isFirstTry && responseMs < 1900L) 6 else if (isFirstTry && responseMs < 3300L) 3 else 0
            val pointsGained = (((10 + speedBonus) * state.difficulty.scoreMultiplier) * multiplier).roundToInt()
            // Never regress an unlocked Speed Tier mid-sprint (avoids jarring tier drops & duplicate banners).
            // Keep beginning Quest stages (Ch 1-2) and Adaptive Assist runs in small-number tiers.
            val qNode = state.questNode
            val maxAllowedTier = when {
                state.mode == GameMode.QUEST && qNode?.assistActive == true ->
                    if (state.difficulty == Difficulty.EASY) 1 else 2
                state.mode == GameMode.QUEST && qNode != null && qNode.stageNumber == 1 -> 1
                state.mode == GameMode.QUEST && qNode != null && (qNode.chapter == 1 || (qNode.chapter == 2 && !qNode.isBoss)) -> 2
                else -> 4
            }
            val newTier = maxOf(
                state.currentTier,
                generator.computeDynamicTier(newCorrect, newCombo, state.totalDurationSeconds)
            ).coerceAtMost(maxAllowedTier)
            val newTierProgress = if (newTier >= maxAllowedTier) {
                1f
            } else {
                generator.computeTierProgress(
                    correctCount = newCorrect,
                    currentCombo = newCombo,
                    currentTier = newTier,
                    durationSeconds = state.totalDurationSeconds
                )
            }
            val leveledUpTier = newTier > state.currentTier
            val newPeakTier = maxOf(state.peakTier, newTier)

            val nextQ = drawNextQuestion(
                difficulty = state.difficulty,
                operationFilter = state.operationFilter,
                tier = newTier,
                allowReview = allowReview,
                questNode = state.questNode
            )
            questionShownAtMs = clock.elapsedMs()

            when {
                leveledUpTier -> SoundEffectEngine.playTierUp()
                newCombo == 5 || newCombo == 10 || newCombo == 15 -> SoundEffectEngine.playFever()
                else -> SoundEffectEngine.playCorrect(newCombo)
            }

            val pipLine = when {
                wasReview -> "Conquered that review!"
                leveledUpTier -> "Level Up! Speed Tier $newTier!"
                newCombo == 15 -> "×4 Hyper Fever! Unstoppable!"
                newCombo == 10 -> "×3 Blazing streak!"
                newCombo == 5 -> "×2 Fever Mode ignited!"
                !isFirstTry -> "Got it! Nice recovery!"
                speedBonus == 6 -> "Lightning fast!"
                else -> listOf("Crisp!", "Spot on!", "Locked in!", "Smooth!", "Clean!").random()
            }

            _uiState.update {
                it.copy(
                    currentQuestion = nextQ,
                    typedInput = "",
                    triesRemaining = 3,
                    score = it.score + pointsGained,
                    correctCount = newCorrect,
                    currentCombo = newCombo,
                    maxCombo = newMaxCombo,
                    currentTier = newTier,
                    peakTier = newPeakTier,
                    tierProgress = newTierProgress,
                    tierUpBannerText = if (leveledUpTier) "Speed Tier $newTier Unlocked" else null,
                    feedbackFlash = FeedbackFlash.CORRECT,
                    feedbackNonce = it.feedbackNonce + 1,
                    lastPointsText = "+$pointsGained",
                    lastCorrectionText = null,
                    pipReactionLine = pipLine,
                    survivalQuestionProgress = 1f
                )
            }

            scheduleFeedbackReset(680L)

            if (leveledUpTier) {
                tierBannerJob?.cancel()
                tierBannerJob = viewModelScope.launch {
                    delay(1700)
                    _uiState.update { s -> s.copy(tierUpBannerText = null) }
                }
            }

            if (state.mode == GameMode.SURVIVAL) {
                startSurvivalQuestionTimer()
            }
        } else {
            // 3-CHANCE SYSTEM: Give up to 3 tries on the same question without counting multiple wrongs!
            val nextTries = if (timedOut || activeChallengeId != null) 0 else state.triesRemaining - 1
            if (nextTries > 0) {
                SoundEffectEngine.playRetrySoft()
                val triesLabel = "$nextTries ${if (nextTries == 1) "try" else "tries"} left"
                val wrongSnippet = lastWrongTyped?.takeIf { it.isNotBlank() }
                val retryTierProgress = generator.computeTierProgress(
                    correctCount = state.correctCount,
                    currentCombo = 0,
                    currentTier = state.currentTier,
                    durationSeconds = state.totalDurationSeconds
                )
                val retryCue = if (
                    state.mode == GameMode.QUEST &&
                    nextTries == 1 &&
                    state.questNode?.tipKind == QuestTipKind.SHORTCUT &&
                    !state.questNode.conceptTag.isNullOrBlank()
                ) {
                    "Last try · ${state.questNode.conceptTag}!"
                } else {
                    "Try again — you've got this!"
                }
                _uiState.update {
                    it.copy(
                        typedInput = "",
                        triesRemaining = nextTries,
                        currentCombo = 0,
                        tierProgress = retryTierProgress,
                        feedbackFlash = FeedbackFlash.RETRY,
                        feedbackNonce = it.feedbackNonce + 1,
                        lastPointsText = null,
                        lastCorrectionText = if (wrongSnippet != null) "$wrongSnippet? Not quite · $triesLabel" else "Not quite · $triesLabel",
                        pipReactionLine = retryCue
                    )
                }
                scheduleFeedbackReset(720L)
                return
            }

            if (state.mode == GameMode.SURVIVAL) {
                SoundEffectEngine.playHeartLost()
            } else {
                SoundEffectEngine.playWrong()
            }

            // All 3 tries exhausted (or survival timer ran out) -> count as ONLY 1 wrong,
            // record for Mistake Review, and schedule Spaced Repetition!
            val missedQ = state.currentQuestion
            val submittedWrongInt = lastWrongTyped?.toIntOrNull()?.takeIf { it != missedQ.correctAnswer }
                ?: (missedQ.correctAnswer + 1)
            recordServerAnswerIfNeeded(
                question = missedQ,
                submittedAnswer = submittedWrongInt,
                nowMs = now
            )
            attemptRecords.add(
                OperationAttemptRecord(
                    operation = missedQ.operation,
                    isCorrect = false,
                    responseMs = responseMs
                )
            )
            if (missedReviews.none { it.expression == missedQ.expression }) {
                missedReviews.add(
                    MissedQuestionReview(
                        expression = missedQ.expression,
                        correctAnswer = missedQ.correctAnswer,
                        userAnswer = if (timedOut) "Timed out" else lastWrongTyped,
                        hint = missedQ.shortcutHint.ifBlank { "${missedQ.expression} = ${missedQ.correctAnswer}" },
                        operation = missedQ.operation
                    )
                )
            }
            lastWrongTyped = null

            if (allowReview) {
                generator.scheduleReview(missedQ)
            }

            val newWrong = state.wrongCount + 1
            val newHearts = if (state.mode == GameMode.SURVIVAL) state.heartsRemaining - 1 else state.heartsRemaining
            val correction = "${missedQ.expression} = ${missedQ.correctAnswer}"

            if (state.mode == GameMode.SURVIVAL && newHearts <= 0) {
                _uiState.update {
                    it.copy(
                        typedInput = "",
                        triesRemaining = 0,
                        wrongCount = newWrong,
                        currentCombo = 0,
                        heartsRemaining = 0,
                        feedbackFlash = FeedbackFlash.WRONG,
                        feedbackNonce = it.feedbackNonce + 1,
                        lastPointsText = null,
                        lastCorrectionText = correction,
                        pipReactionLine = "Out of hearts! Awesome run!"
                    )
                }
                finishSession()
                return
            }

            val nextQ = drawNextQuestion(
                difficulty = state.difficulty,
                operationFilter = state.operationFilter,
                tier = state.currentTier,
                allowReview = allowReview,
                questNode = state.questNode
            )
            questionShownAtMs = clock.elapsedMs()

            val postMissTierProgress = generator.computeTierProgress(
                correctCount = state.correctCount,
                currentCombo = 0,
                currentTier = state.currentTier,
                durationSeconds = state.totalDurationSeconds
            )
            _uiState.update {
                it.copy(
                    currentQuestion = nextQ,
                    typedInput = "",
                    triesRemaining = 3,
                    wrongCount = newWrong,
                    currentCombo = 0,
                    tierProgress = postMissTierProgress,
                    heartsRemaining = newHearts,
                    feedbackFlash = FeedbackFlash.WRONG,
                    feedbackNonce = it.feedbackNonce + 1,
                    lastPointsText = null,
                    lastCorrectionText = correction,
                    pipReactionLine = "Next one's yours!",
                    survivalQuestionProgress = 1f
                )
            }

            scheduleFeedbackReset(750L)

            if (state.mode == GameMode.SURVIVAL) {
                startSurvivalQuestionTimer()
            }
        }
    }

    private fun scheduleFeedbackReset(delayMs: Long) {
        feedbackResetJob?.cancel()
        feedbackResetJob = viewModelScope.launch {
            delay(delayMs)
            _uiState.update { s ->
                if (s.feedbackFlash != FeedbackFlash.NONE) s.copy(feedbackFlash = FeedbackFlash.NONE) else s
            }
        }
    }

    /**
     * Waits until the active session reaches [deadlineMs]. When paused, suspends with
     * zero CPU wakeups on [isPausedFlow] instead of polling on a tight timer loop.
     */
    private suspend fun awaitActiveTime(deadlineMs: Long) {
        while (!_uiState.value.isFinished) {
            isPausedFlow.first { !it }
            val remaining = deadlineMs - clock.elapsedMs()
            if (remaining <= 0) return
            delay(remaining)
        }
    }

    private fun startSessionTimer(countdown: Boolean) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (!_uiState.value.isFinished) {
                val previous = _uiState.value
                awaitActiveTime((previous.elapsedSeconds + 1L) * 1000L)
                if (_uiState.value.isFinished) break
                val elapsed = clock.seconds()
                if (!countdown) {
                    _uiState.update { it.copy(elapsedSeconds = elapsed) }
                    continue
                }
                val remaining = (previous.totalDurationSeconds - elapsed).coerceAtLeast(0)
                if (remaining in 1..5) SoundEffectEngine.playCountdownTick(urgent = remaining <= 2)
                _uiState.update {
                    it.copy(remainingSeconds = remaining, elapsedSeconds = it.totalDurationSeconds - remaining)
                }
                if (remaining == 0) finishSession()
            }
        }
    }

    private fun startSurvivalQuestionTimer() {
        survivalJob?.cancel()
        val tier = _uiState.value.currentTier
        val limitMs = survivalLimitMs(tier)
        val start = questionShownAtMs
        survivalJob = viewModelScope.launch {
            var elapsed = 0L
            while (elapsed < limitMs && !_uiState.value.isFinished) {
                awaitActiveTime(start + minOf(limitMs, elapsed + 100L))
                elapsed = clock.elapsedMs() - start
                val frac = (1f - elapsed.toFloat() / limitMs.toFloat()).coerceIn(0f, 1f)
                _uiState.update { it.copy(survivalQuestionProgress = frac) }
            }
            if (!_uiState.value.isFinished) {
                handleAnswerEvaluation(isCorrect = false)
            }
        }
    }

    /** Live bot pacing loop tuned per [BotOpponent.playStyle]. */
    private fun startBotSimulation(bot: BotOpponent) {
        botJob?.cancel()
        botJob = viewModelScope.launch {
            val rng = Random.Default
            var botCombo = 0
            var burstStep = 0

            while (!_uiState.value.isFinished) {
                val snap = _uiState.value
                val progress = if (snap.totalDurationSeconds > 0) {
                    (snap.elapsedSeconds.toDouble() / snap.totalDurationSeconds.toDouble()).coerceIn(0.0, 1.0)
                } else 0.5
                val remaining = snap.remainingSeconds

                // Compute playStyle-specific pace & accuracy multipliers
                var speedFactor = 1.0
                var accAdjust = 0.0
                var specialTicker: String? = null

                when (bot.playStyle) {
                    BotPlayStyle.STEADY -> {
                        if (burstStep > 0 && burstStep % 6 == 0) {
                            speedFactor = 1.25
                            specialTicker = "${bot.name} recalibrating…"
                        }
                    }
                    BotPlayStyle.FAST_OPENER -> {
                        if (progress < 0.35) {
                            speedFactor = 0.76
                            specialTicker = "${bot.name} blazing early!"
                        } else if (progress > 0.65) {
                            speedFactor = 1.22
                            accAdjust = -0.06
                            specialTicker = "${bot.name} tiring out!"
                        }
                    }
                    BotPlayStyle.BURST_WAVE -> {
                        val inWave = (burstStep % 4) < 3
                        speedFactor = if (inWave) 0.78 else 1.48
                        if (!inWave) specialTicker = "${bot.name} tactical pause…"
                    }
                    BotPlayStyle.LATE_SURGE -> {
                        if (remaining <= 30) {
                            speedFactor = 0.72
                            accAdjust = 0.03
                            specialTicker = "${bot.name}: OVERDRIVE SURGE!"
                        } else if (progress > 0.5) {
                            speedFactor = 0.88
                        }
                    }
                    BotPlayStyle.PRECISION -> {
                        speedFactor = 0.96 + (rng.nextDouble() * 0.08)
                        accAdjust = 0.02
                    }
                    BotPlayStyle.ADAPTIVE_BOSS -> {
                        val playerAhead = snap.score > snap.botScore + 20
                        if (playerAhead) {
                            speedFactor = 0.78
                            accAdjust = 0.02
                            specialTicker = "${bot.name} overclocking!"
                        } else if (snap.botScore > snap.score + 120) {
                            speedFactor = 1.12
                        }
                    }
                }

                val jitter = (rng.nextDouble() * 2.0 - 1.0) * bot.varianceSeconds
                val waitSec = ((bot.avgSecondsPerQuestion * speedFactor) + jitter).coerceAtLeast(0.75)
                val waitMs = (waitSec * 1000).toLong()
                awaitActiveTime(clock.elapsedMs() + waitMs)
                if (_uiState.value.isFinished || finishIfExpired()) break

                burstStep++
                val effectiveAcc = (bot.accuracyRate + accAdjust).coerceIn(0.65, 0.99)
                val solved = rng.nextDouble() <= effectiveAcc
                if (solved) {
                    botCombo++
                    val mult = when {
                        botCombo >= 15 -> 4
                        botCombo >= 10 -> 3
                        botCombo >= 5 -> 2
                        else -> 1
                    }
                    val pts = (12.0 * bot.difficulty.scoreMultiplier * mult).roundToInt()
                    val ticker = specialTicker ?: if (botCombo >= 5) {
                        "${bot.name} ${botCombo}× streak (+$pts)"
                    } else {
                        "${bot.name} +$pts"
                    }
                    _uiState.update {
                        it.copy(
                            botScore = it.botScore + pts,
                            botSolvedCount = it.botSolvedCount + 1,
                            botStatusTicker = ticker
                        )
                    }
                } else {
                    botCombo = 0
                    _uiState.update { it.copy(botStatusTicker = "${bot.name} missed!") }
                }
            }
        }
    }

    fun finishEarly() {
        if (_uiState.value.mode == GameMode.BOT_DUEL) return
        finishSession()
    }

    fun retrySave() {
        if (!_uiState.value.saveFailed) return
        hasRecordedSession = false
        finishSession()
    }

    private fun finishSession() {
        if (hasRecordedSession) return
        // Freeze once. A retry must keep the original elapsed time.
        if (!_uiState.value.isFinished) {
            val elapsed = clock.seconds()
            _uiState.update {
                it.copy(elapsedSeconds = if (it.mode == GameMode.SURVIVAL) elapsed else elapsed.coerceAtMost(it.totalDurationSeconds))
            }
        }
        hasRecordedSession = true
        cancelJobs()
        challengeFetchJob?.cancel()
        val s = _uiState.value
        val completedSession = sessionNumber
        val attempts = attemptRecords.toList()
        val mistakes = missedReviews.toList()
        val challengeIdToSubmit = activeChallengeId
        val weekKeyToSubmit = activeChallengeWeekKey
        val answersToSubmit = submittedChallengeAnswers.toList()
        _uiState.update { it.copy(isPaused = false, isFinished = true, saveFailed = false) }

        viewModelScope.launch {
            val result = try {
                repository.recordCompletedSession(
                    mode = s.mode,
                    difficulty = s.difficulty,
                    durationSeconds = if (s.mode == GameMode.BOT_DUEL) s.totalDurationSeconds else s.elapsedSeconds.coerceAtLeast(1),
                    elapsedSeconds = s.elapsedSeconds.coerceAtLeast(1),
                    correctCount = s.correctCount,
                    wrongCount = s.wrongCount,
                    score = s.score,
                    maxCombo = s.maxCombo,
                    peakTier = s.peakTier,
                    attempts = attempts,
                    questNodeId = s.questNode?.id,
                    questAssistApplied = s.questNode?.assistActive == true,
                    botId = s.botOpponent?.id,
                    botScore = s.botScore,
                    missedQuestions = mistakes,
                    ranked = leaderboardRepository != null
                )
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                // Room rolled back the session and rewards together. Keep the frozen run for retry.
                if (sessionNumber == completedSession) _uiState.update { it.copy(saveFailed = true) }
                return@launch
            }
            if (sessionNumber != completedSession) return@launch
            val isLoss = (s.mode == GameMode.QUEST && !result.questCleared) ||
                (s.mode == GameMode.BOT_DUEL && !result.wonBotMatch)
            if (isLoss) {
                SoundEffectEngine.playRetrySoft()
            } else {
                SoundEffectEngine.playVictory()
            }


            val lbRepo = leaderboardRepository
            if (lbRepo != null && lbRepo.isSignedIn() && s.elapsedSeconds >= 60 && !challengeIdToSubmit.isNullOrBlank() && answersToSubmit.isNotEmpty()) {
                val publishResult = withTimeoutOrNull(15_000L) {
                    lbRepo.submitChallengeAndPublishLeaderboard(
                        challengeId = challengeIdToSubmit,
                        weekKey = weekKeyToSubmit,
                        answers = answersToSubmit
                    )
                }
                if (sessionNumber != completedSession) return@launch
                _uiState.update {
                    it.copy(
                        rankedStatus = if (publishResult?.isSuccess == true) {
                            RankedRunStatus.SUBMITTED
                        } else {
                            RankedRunStatus.SUBMISSION_FAILED
                        }
                    )
                }
            }
            _uiState.update { it.copy(summary = result,
                rankedStatus = if (it.rankedStatus == RankedRunStatus.RANKED) RankedRunStatus.SUBMISSION_FAILED else it.rankedStatus) }
        }
    }

    private fun cancelJobs() {
        timerJob?.cancel()
        botJob?.cancel()
        survivalJob?.cancel()
        tierBannerJob?.cancel()
        feedbackResetJob?.cancel()
        challengeFetchJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        cancelJobs()
    }

    class Factory(
        private val repository: NumSparkRepository,
        private val leaderboardRepository: LeaderboardRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameSessionViewModel(repository, leaderboardRepository) as T
        }
    }
}
