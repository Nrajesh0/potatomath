package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import com.example.util.ShareResultHelper
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.domain.ActiveGameClock
import com.example.domain.formatGameTime
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.data.model.OperationType
import com.example.viewmodel.RoundSave
import com.example.data.repository.OperationAttemptRecord
import com.example.domain.MathQuestionGenerator
import com.example.ui.components.ArcadeHighScoreCelebrationOverlay
import com.example.ui.components.AutoPauseOnBackground
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.GamePauseOverlay
import com.example.ui.components.HighScorePill
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MonetizationOn
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PausePillButton
import com.example.ui.components.PipMood
import com.example.ui.components.ResultMetric
import com.example.ui.components.ResultRewardPill
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

// True / False Blitz

private data class TrueFalseCard(
    val id: Int,
    val expression: String,
    val shownResult: Int,
    val isActuallyTrue: Boolean,
    val operation: OperationType
)

@Composable
fun TrueFalseBlitzScreen(
    difficulty: Difficulty,
    highScore: Int,
    mascotId: String,
    hatId: String,
    colorId: String,
    fxId: String,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onRecordSession: (
        GameMode, Difficulty, Int, Int, Int, Int, Int, Int, Int,
        List<OperationAttemptRecord>, (RoundSave) -> Unit
    ) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current
    val generator = remember { MathQuestionGenerator() }
    val rng = remember { Random.Default }

    var restartKey by remember { mutableIntStateOf(0) }
    val clock = remember(restartKey) { ActiveGameClock() }
    val startingHighScore = remember(restartKey) { highScore }
    val attempts = remember(restartKey) { mutableListOf<OperationAttemptRecord>() }
    var cardId by remember(restartKey) { mutableIntStateOf(1) }
    val recentOps = remember(restartKey) { mutableListOf<OperationType>() }
    val recentTruths = remember(restartKey) { mutableListOf<Boolean>() }

    fun nextCard(solved: Int): TrueFalseCard {
        if (solved == 0 && recentOps.isEmpty()) {
            generator.resetHistory()
        }
        val tier = (1 + solved / 8).coerceAtMost(4)
        // Exclude OperationType.MISSING so we never render "a + ? = c" above "= shownResult"
        val cleanOps = if (difficulty == Difficulty.EASY && tier <= 2) {
            listOf(OperationType.ADD, OperationType.SUB, OperationType.MUL, OperationType.DIV)
        } else {
            listOf(
                OperationType.ADD,
                OperationType.SUB,
                OperationType.MUL,
                OperationType.DIV,
                OperationType.SQUARES,
                OperationType.PERCENT,
                OperationType.CHAINS
            )
        }
        val lastOp = recentOps.lastOrNull()
        val prevOp = if (recentOps.size >= 2) recentOps[recentOps.size - 2] else null
        val thirdOp = if (recentOps.size >= 3) recentOps[recentOps.size - 3] else null
        val candidateOps = cleanOps.filter { op ->
            if (op == lastOp) return@filter false
            if (thirdOp != null && lastOp == thirdOp && op == prevOp) return@filter false
            true
        }.ifEmpty { cleanOps.filter { it != lastOp } }
        val chosenOp = candidateOps.random(rng)
        recentOps.add(chosenOp)
        if (recentOps.size > 4) recentOps.removeAt(0)

        val q = generator.nextQuestion(difficulty, chosenOp, tier)
        // Prevent 4+ identical True or False streaks in a row
        val isTrue = if (recentTruths.size >= 3 && recentTruths.takeLast(3).all { it }) {
            false
        } else if (recentTruths.size >= 3 && recentTruths.takeLast(3).all { !it }) {
            true
        } else {
            rng.nextBoolean()
        }
        recentTruths.add(isTrue)
        if (recentTruths.size > 4) recentTruths.removeAt(0)

        val shown = if (isTrue) {
            q.correctAnswer
        } else {
            // Operation-aware plausible decoys (preserve units digit frequently so quick parity tricks don't spoil it)
            val ans = q.correctAnswer
            val rawOffsets = when (q.operation) {
                OperationType.SQUARES -> listOf(-20, -10, 10, 20, -30, 30, -2, 2, -4, 4)
                OperationType.MUL -> listOf(-20, -10, 10, 20, -12, 12, -8, 8, -4, 4, -2, 2)
                OperationType.DIV -> listOf(-3, -2, -1, 1, 2, 3, -10, 10)
                OperationType.PERCENT -> listOf(-10, -5, -2, -1, 1, 2, 5, 10, 20, -20)
                else -> listOf(-20, -11, -10, -9, -2, -1, 1, 2, 9, 10, 11, 20)
            }
            val validOffsets = rawOffsets.filter { ans + it > 0 && it != 0 }
            val chosenOffset = (if (validOffsets.isNotEmpty()) validOffsets else listOf(1, 2, 10)).random(rng)
            ans + chosenOffset
        }
        return TrueFalseCard(cardId++, q.expression, shown, isTrue, q.operation)
    }

    var currentCard by remember(restartKey) { mutableStateOf(nextCard(0)) }
    var cardShownAtMs by remember(restartKey) { mutableLongStateOf(0L) }
    var lives by remember(restartKey) { mutableIntStateOf(3) }
    var score by remember(restartKey) { mutableIntStateOf(0) }
    var correctCount by remember(restartKey) { mutableIntStateOf(0) }
    var wrongCount by remember(restartKey) { mutableIntStateOf(0) }
    var combo by remember(restartKey) { mutableIntStateOf(0) }
    var maxCombo by remember(restartKey) { mutableIntStateOf(0) }
    var barFraction by remember(restartKey) { mutableFloatStateOf(1f) }
    var feedbackColor by remember(restartKey) { mutableStateOf<Color?>(null) }
    var lastDeltaText by remember(restartKey) { mutableStateOf<String?>(null) }
    var reactionNonce by remember(restartKey) { mutableIntStateOf(0) }
    var isPaused by remember(restartKey) { mutableStateOf(false) }
    var isFinished by remember(restartKey) { mutableStateOf(false) }
    var summary by remember(restartKey) { mutableStateOf<RoundSave?>(null) }
    val shakeX = remember { Animatable(0f) }

    BackHandler { if (isFinished) onExit() else isPaused = !isPaused }
    AutoPauseOnBackground(enabled = !isFinished && !isPaused) { isPaused = true }

    fun finish() {
        if (isFinished) return
        isFinished = true
        if (score > 0) SoundEffectEngine.playVictory() else SoundEffectEngine.playWrong()
        onRecordSession(
            GameMode.ARCADE_TRUE_FALSE, difficulty,
            clock.seconds().coerceAtLeast(1), clock.seconds().coerceAtLeast(1),
            correctCount, wrongCount, score, maxCombo,
            (1 + correctCount / 8).coerceAtMost(4), attempts.toList()
        ) { summary = it }
    }

    val displayedCard = currentCard
    val limitMs = (4600L - correctCount * 55L).coerceAtLeast(2200L)
    fun submitChoice(choseTrue: Boolean?) {
        if (isFinished || isPaused || displayedCard !== currentCard) return
        val now = clock.elapsedMs()
        val timedOut = now - cardShownAtMs >= limitMs
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val ok = !timedOut && choseTrue == currentCard.isActuallyTrue
        val responseMs = (now - cardShownAtMs).coerceIn(200L, 10_000L)
        attempts.add(OperationAttemptRecord(currentCard.operation, ok, responseMs))
        reactionNonce++
        if (ok) {
            correctCount++
            combo++
            maxCombo = maxOf(maxCombo, combo)
            val mult = if (combo >= 10) 3 else if (combo >= 5) 2 else 1
            val pts = (12 * difficulty.scoreMultiplier * mult).roundToInt()
            score += pts
            lastDeltaText = "+$pts"
            feedbackColor = palette.success
            if (combo == 5 || combo == 10) SoundEffectEngine.playFever() else SoundEffectEngine.playCorrect(combo)
            currentCard = nextCard(correctCount)
            cardShownAtMs = now
            barFraction = 1f
        } else {
            wrongCount++
            combo = 0
            lives = (lives - 1).coerceAtLeast(0)
            lastDeltaText = if (timedOut) "TIME!" else "OOPS!"
            feedbackColor = palette.coral
            SoundEffectEngine.playWrong()
            if (lives <= 0) {
                finish()
            } else {
                currentCard = nextCard(correctCount)
                cardShownAtMs = now
                barFraction = 1f
            }
        }
    }

    // Per-card draining reflex bar (pauses cleanly when isPaused == true!)
    LaunchedEffect(currentCard.id, isFinished, isPaused, restartKey) {
        if (isFinished || isPaused) return@LaunchedEffect
        while (barFraction > 0f && !isFinished && !isPaused) {
            delay(40L)
            barFraction = (1f - (clock.elapsedMs() - cardShownAtMs).toFloat() / limitMs).coerceIn(0f, 1f)
        }
        if (!isFinished && !isPaused && barFraction <= 0f) submitChoice(null)
    }

    LaunchedEffect(restartKey, isFinished, isPaused) {
        clock.setPaused(isPaused)
    }

    LaunchedEffect(feedbackColor, reactionNonce) {
        if (feedbackColor == palette.coral) {
            shakeX.snapTo(0f)
            for (dx in listOf(-12f, 12f, -7f, 7f, 0f)) shakeX.animateTo(dx, tween(30))
        }
        if (feedbackColor != null) {
            delay(260L)
            feedbackColor = null
        }
    }

    if (isFinished) {
        ArcadeSummaryView(
            title = "True / False Blitz",
            save = summary,
            highScore = maxOf(startingHighScore, score),
            previousHighScore = startingHighScore,
            isNewRecord = score > startingHighScore && score > 0,
            mascotId = mascotId, hatId = hatId, colorId = colorId, fxId = fxId,
            onPlayAgain = { restartKey++ },
            onExit = onExit,
            modifier = modifier
        )
        return
    }

    val cardBorder by animateColorAsState(
        targetValue = feedbackColor ?: if (combo >= 5) palette.amber.copy(alpha = 0.7f) else palette.border,
        animationSpec = tween(140),
        label = "tf_border"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle Ambient Arcade Glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            (if (combo >= 5) palette.amber else palette.sky).copy(alpha = if (palette.isDark) 0.16f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .testTag("true_false_screen"),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PausePillButton(onClick = { isPaused = true })
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(3) { i ->
                        Icon(
                            if (i < lives) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (i < lives) palette.coral else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HighScorePill(score = score, highScore = startingHighScore)
                    Surface(shape = RoundedCornerShape(12.dp), color = palette.skySoft) {
                        Text(
                            text = "$score",
                            color = palette.skyDeep,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Center Stage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shakeX.value.roundToInt(), 0) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MascotAvatar2D(
                        mascotId = mascotId,
                        mood = when {
                            feedbackColor == palette.coral -> PipMood.OOPS
                            combo >= 5 -> PipMood.FEVER
                            combo >= 1 -> PipMood.CHEER
                            else -> PipMood.FOCUSED
                        },
                        hatId = hatId, colorId = colorId, fxId = fxId,
                        size = 70.dp,
                        reactionNonce = reactionNonce
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "True or False?",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            lastDeltaText?.let { delta ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (delta.startsWith("+")) palette.successSoft else palette.coralSoft
                                ) {
                                    Text(
                                        text = delta,
                                        color = if (delta.startsWith("+")) palette.successDeep else palette.coralDeep,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (combo >= 3) "${combo}× Reflex Fever!" else "Watch out for sneaky off-by-1 traps!",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (combo >= 3) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val isBarLow by remember { androidx.compose.runtime.derivedStateOf { barFraction < 0.3f } }
                LinearProgressIndicator(
                    progress = { barFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = if (isBarLow) palette.coral else palette.sky,
                    trackColor = palette.subtleSurface,
                    strokeCap = StrokeCap.Round
                )

                AnimatedContent(
                    targetState = currentCard,
                    transitionSpec = {
                        (slideInHorizontally { it / 2 } + fadeIn(tween(150)))
                            .togetherWith(slideOutHorizontally { -it / 2 } + fadeOut(tween(110)))
                    },
                    label = "tf_card_anim"
                ) { card ->
                    CleanCard(
                        borderColor = cardBorder,
                        cornerRadius = 28.dp,
                        contentPadding = PaddingValues(vertical = 36.dp, horizontal = 20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = card.expression,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (card.expression.length > 10) 30.sp else 38.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(12.dp))
                            Surface(shape = RoundedCornerShape(16.dp), color = palette.subtleSurface) {
                                Text(
                                    text = "= ${card.shownResult}",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 36.sp
                                    ),
                                    color = palette.skyDeep,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Massive tactile FALSE / TRUE buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ChunkyButton(
                    text = "FALSE",
                    leadingIcon = Icons.Rounded.Close,
                    containerColor = palette.coral,
                    lipColor = palette.coralLip,
                    contentColor = palette.onCoral,
                    height = 66.dp,
                    testTag = "tf_false_button",
                    onClick = { submitChoice(false) },
                    modifier = Modifier.weight(1f)
                )
                ChunkyButton(
                    text = "TRUE",
                    leadingIcon = Icons.Rounded.Check,
                    containerColor = palette.success,
                    lipColor = palette.successLip,
                    contentColor = palette.onSuccess,
                    height = 66.dp,
                    testTag = "tf_true_button",
                    onClick = { submitChoice(true) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        GamePauseOverlay(
            visible = isPaused && !isFinished,
            gameTitle = "True / False Blitz · ${difficulty.label}",
            score = score,
            highScore = highScore,
            mascotId = mascotId,
            hatId = hatId,
            colorId = colorId,
            fxId = fxId,
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled,
            onToggleSound = onToggleSound,
            onToggleHaptics = onToggleHaptics,
            onResume = { isPaused = false },
            onRestart = { restartKey++ },
            onQuit = onExit
        )
    }
}

// Target Matrix

private data class MatrixPuzzle(
    val id: Int,
    val isMultiply: Boolean,
    val target: Int,
    val grid: List<Int>
)

@Composable
fun TargetMatrixScreen(
    difficulty: Difficulty,
    highScore: Int,
    mascotId: String,
    hatId: String,
    colorId: String,
    fxId: String,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onRecordSession: (
        GameMode, Difficulty, Int, Int, Int, Int, Int, Int, Int,
        List<OperationAttemptRecord>, (RoundSave) -> Unit
    ) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current
    val rng = remember { Random.Default }

    var restartKey by remember { mutableIntStateOf(0) }
    val clock = remember(restartKey) { ActiveGameClock() }
    val startingHighScore = remember(restartKey) { highScore }
    val attempts = remember(restartKey) { mutableListOf<OperationAttemptRecord>() }
    var puzzleId by remember(restartKey) { mutableIntStateOf(1) }
    val seenMatrixKeys = remember(restartKey) { mutableSetOf<String>() }
    val recentMatrixTargets = remember(restartKey) { mutableListOf<Int>() }
    val recentMatrixModes = remember(restartKey) { mutableListOf<Boolean>() }

    fun generatePuzzle(round: Int): MatrixPuzzle {
        val baseMulChance = when (difficulty) {
            Difficulty.EASY -> if (round > 2) 0.35f else 0.0f
            Difficulty.MEDIUM -> 0.45f
            else -> 0.55f
        }
        val isMul = when {
            baseMulChance <= 0f -> false
            recentMatrixModes.size >= 2 && recentMatrixModes.takeLast(2).all { it } -> false
            recentMatrixModes.size >= 2 && recentMatrixModes.takeLast(2).all { !it } && baseMulChance > 0f -> true
            else -> rng.nextFloat() < baseMulChance
        }
        recentMatrixModes.add(isMul)
        if (recentMatrixModes.size > 3) recentMatrixModes.removeAt(0)

        val ramp = (round / 4).coerceAtMost(4)
        var bestA = 6
        var bestB = 9
        var bestTarget = if (isMul) bestA * bestB else bestA + bestB
        for (attempt in 0 until 40) {
            val rawPair = if (isMul) {
                when (difficulty) {
                    Difficulty.EASY -> rng.nextInt(2, 7 + ramp) to rng.nextInt(2, 7 + ramp)
                    Difficulty.MEDIUM -> rng.nextInt(4 + ramp, 14 + ramp * 2) to rng.nextInt(3, 12 + ramp)
                    else -> rng.nextInt(6 + ramp, 19 + ramp * 2) to rng.nextInt(4, 15 + ramp)
                }
            } else {
                when (difficulty) {
                    Difficulty.EASY -> rng.nextInt(2 + ramp * 2, 14 + ramp * 4) to rng.nextInt(2 + ramp, 13 + ramp * 3)
                    Difficulty.MEDIUM -> rng.nextInt(14 + ramp * 4, 58 + ramp * 8) to rng.nextInt(12 + ramp * 3, 48 + ramp * 7)
                    else -> rng.nextInt(28 + ramp * 6, 96 + ramp * 12) to rng.nextInt(25 + ramp * 5, 88 + ramp * 10)
                }
            }
            val a = rawPair.first
            val b = rawPair.second
            if (a == b) continue // Keep all 9 grid tiles strictly unique
            val t = if (isMul) a * b else a + b
            val key = "${if (isMul) "M" else "A"}:${minOf(a, b)}:${maxOf(a, b)}"
            bestA = a
            bestB = b
            bestTarget = t
            if (key !in seenMatrixKeys && (t !in recentMatrixTargets || attempt > 24)) {
                seenMatrixKeys.add(key)
                break
            }
        }
        recentMatrixTargets.add(bestTarget)
        if (recentMatrixTargets.size > 4) recentMatrixTargets.removeAt(0)

        val grid = mutableListOf(bestA, bestB)
        val rangeLo = if (isMul) 2 else (minOf(bestA, bestB) - 12).coerceAtLeast(3)
        val rangeHi = if (isMul) (maxOf(bestA, bestB) + 6) else (maxOf(bestA, bestB) + 16)
        var tries = 0
        while (grid.size < 9 && tries < 60) {
            tries++
            val cand = rng.nextInt(rangeLo, rangeHi.coerceAtLeast(rangeLo + 6))
            if (cand !in grid) grid.add(cand)
        }
        var fill = rangeHi.coerceAtLeast(rangeLo + 6)
        while (grid.size < 9) {
            if (fill !in grid) grid.add(fill)
            fill++
        }
        grid.shuffle(rng)
        return MatrixPuzzle(puzzleId++, isMul, bestTarget, grid)
    }

    var puzzle by remember(restartKey) { mutableStateOf(generatePuzzle(0)) }
    var puzzleShownAtMs by remember(restartKey) { mutableLongStateOf(0L) }
    var selectedIndices by remember(restartKey) { mutableStateOf<List<Int>>(emptyList()) }
    var remainingSec by remember(restartKey) { mutableIntStateOf(60) }
    var score by remember(restartKey) { mutableIntStateOf(0) }
    var correctCount by remember(restartKey) { mutableIntStateOf(0) }
    var wrongCount by remember(restartKey) { mutableIntStateOf(0) }
    var combo by remember(restartKey) { mutableIntStateOf(0) }
    var maxCombo by remember(restartKey) { mutableIntStateOf(0) }
    var reactionNonce by remember(restartKey) { mutableIntStateOf(0) }
    var wrongFlash by remember(restartKey) { mutableStateOf(false) }
    var isPaused by remember(restartKey) { mutableStateOf(false) }
    var isFinished by remember(restartKey) { mutableStateOf(false) }
    var summary by remember(restartKey) { mutableStateOf<RoundSave?>(null) }

    BackHandler { if (isFinished) onExit() else isPaused = !isPaused }
    AutoPauseOnBackground(enabled = !isFinished && !isPaused) { isPaused = true }

    LaunchedEffect(restartKey, isFinished, isPaused) {
        clock.setPaused(isPaused)
        while (!isFinished && !isPaused && remainingSec > 0) {
            remainingSec = (60 - clock.awaitNextSecond()).coerceAtLeast(0)
            if (remainingSec in 1..5) {
                SoundEffectEngine.playCountdownTick(urgent = remainingSec <= 2)
            }
        }
        if (!isFinished && !isPaused && remainingSec == 0) {
            isFinished = true
            if (score > 0) SoundEffectEngine.playVictory() else SoundEffectEngine.playWrong()
            onRecordSession(
                GameMode.ARCADE_MATRIX, difficulty,
                60, 60,
                correctCount, wrongCount, score, maxCombo, 2, attempts.toList()
            ) { summary = it }
        }
    }

    LaunchedEffect(wrongFlash) {
        if (wrongFlash) {
            delay(280L)
            wrongFlash = false
            selectedIndices = emptyList()
        }
    }

    if (isFinished) {
        ArcadeSummaryView(
            title = "Target Matrix",
            save = summary,
            highScore = maxOf(startingHighScore, score),
            previousHighScore = startingHighScore,
            isNewRecord = score > startingHighScore && score > 0,
            mascotId = mascotId, hatId = hatId, colorId = colorId, fxId = fxId,
            onPlayAgain = { restartKey++ },
            onExit = onExit,
            modifier = modifier
        )
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.amber.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .testTag("target_matrix_screen"),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PausePillButton(onClick = { isPaused = true })
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (remainingSec <= 10) palette.coralSoft else palette.subtleSurface
                ) {
                    Text(
                        text = formatGameTime(remainingSec),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (remainingSec <= 10) palette.coralDeep else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 6.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HighScorePill(score = score, highScore = startingHighScore)
                    Surface(shape = RoundedCornerShape(12.dp), color = palette.amberSoft) {
                        Text(
                            text = "$score",
                            color = palette.amberDeep,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Prompt Card
            CleanCard(
                borderColor = palette.amber.copy(alpha = 0.4f),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (puzzle.isMultiply) "TAP 2 TILES THAT MULTIPLY TO" else "TAP 2 TILES THAT ADD TO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = palette.amberDeep
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${puzzle.target}",
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 44.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    MascotAvatar2D(
                        mascotId = mascotId,
                        mood = if (wrongFlash) PipMood.OOPS else if (combo >= 4) PipMood.FEVER else PipMood.FOCUSED,
                        hatId = hatId, colorId = colorId, fxId = fxId,
                        size = 68.dp,
                        reactionNonce = reactionNonce
                    )
                }
            }

            // 3×3 Interactive Tile Grid
            AnimatedContent(
                targetState = puzzle,
                transitionSpec = { (scaleIn(tween(170), initialScale = 0.94f) + fadeIn(tween(150))).togetherWith(fadeOut(tween(100))) },
                label = "matrix_grid"
            ) { p ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (row in 0..2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (col in 0..2) {
                                val idx = row * 3 + col
                                val value = p.grid[idx]
                                val isSelected = idx in selectedIndices
                                val tileScale = animateFloatAsState(
                                    targetValue = if (isSelected) 0.93f else 1f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "tile_scale"
                                )
                                val tileBg = when {
                                    isSelected && wrongFlash -> palette.coral
                                    isSelected -> palette.amber
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val textCol = if (isSelected) palette.contentColorFor(tileBg) else MaterialTheme.colorScheme.onSurface
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.12f)
                                        .graphicsLayer { scaleX = tileScale.value; scaleY = tileScale.value }
                                        .testTag("matrix_tile_$idx")
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable(enabled = !wrongFlash && !isPaused && p === puzzle) {
                                            if (p !== puzzle || wrongFlash || isPaused || isFinished || clock.expired(60)) return@clickable
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (idx in selectedIndices) {
                                                SoundEffectEngine.playTap()
                                                selectedIndices = selectedIndices - idx
                                            } else {
                                                val nextSel = selectedIndices + idx
                                                selectedIndices = nextSel
                                                if (nextSel.size == 1) {
                                                    SoundEffectEngine.playMatrixSelect(combo % 5)
                                                } else if (nextSel.size == 2) {
                                                    val v1 = p.grid[nextSel[0]]
                                                    val v2 = p.grid[nextSel[1]]
                                                    val computed = if (p.isMultiply) v1 * v2 else v1 + v2
                                                    val op = if (p.isMultiply) OperationType.MUL else OperationType.ADD
                                                    val now = clock.elapsedMs()
                                                    val responseMs = (now - puzzleShownAtMs).coerceIn(250L, 12_000L)
                                                    reactionNonce++
                                                    if (computed == p.target) {
                                                        attempts.add(OperationAttemptRecord(op, true, responseMs))
                                                        correctCount++
                                                        combo++
                                                        maxCombo = maxOf(maxCombo, combo)
                                                        val mult = if (combo >= 8) 3 else if (combo >= 4) 2 else 1
                                                        score += (18 * difficulty.scoreMultiplier * mult).roundToInt()
                                                        if (combo == 4 || combo == 8) SoundEffectEngine.playFever() else SoundEffectEngine.playCorrect(combo)
                                                        selectedIndices = emptyList()
                                                        puzzle = generatePuzzle(correctCount)
                                                        puzzleShownAtMs = now
                                                    } else {
                                                        attempts.add(OperationAttemptRecord(op, false, responseMs))
                                                        wrongCount++
                                                        combo = 0
                                                        SoundEffectEngine.playWrong()
                                                        wrongFlash = true
                                                    }
                                                }
                                            }
                                        },
                                    shape = RoundedCornerShape(20.dp),
                                    color = tileBg,
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.2.dp,
                                        color = if (isSelected) tileBg else palette.border
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$value",
                                            color = textCol,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 26.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (combo >= 2) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.amber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${combo}× Streak · $correctCount boards cleared",
                        color = palette.amberDeep,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                } else {
                    Text(
                        text = "$correctCount boards cleared",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        GamePauseOverlay(
            visible = isPaused && !isFinished,
            gameTitle = "Target Matrix · ${difficulty.label}",
            score = score,
            highScore = highScore,
            mascotId = mascotId,
            hatId = hatId,
            colorId = colorId,
            fxId = fxId,
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled,
            onToggleSound = onToggleSound,
            onToggleHaptics = onToggleHaptics,
            onResume = { isPaused = false },
            onRestart = { restartKey++ },
            onQuit = onExit
        )
    }
}

// Operator Rush

private data class OperatorPuzzle(
    val id: Int,
    val left: Int,
    val right: Int,
    val result: Int,
    val answerOp: OperationType
)

@Composable
fun OperatorRushScreen(
    difficulty: Difficulty,
    highScore: Int,
    mascotId: String,
    hatId: String,
    colorId: String,
    fxId: String,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onRecordSession: (
        GameMode, Difficulty, Int, Int, Int, Int, Int, Int, Int,
        List<OperationAttemptRecord>, (RoundSave) -> Unit
    ) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current
    val rng = remember { Random.Default }

    var restartKey by remember { mutableIntStateOf(0) }
    val clock = remember(restartKey) { ActiveGameClock() }
    val startingHighScore = remember(restartKey) { highScore }
    val attempts = remember(restartKey) { mutableListOf<OperationAttemptRecord>() }
    var puzzleId by remember(restartKey) { mutableIntStateOf(1) }
    val seenOpPuzzles = remember(restartKey) { mutableSetOf<String>() }
    val recentOpAnswers = remember(restartKey) { mutableListOf<OperationType>() }

    fun nextOpPuzzle(solved: Int = 0): OperatorPuzzle {
        val ops = listOf(OperationType.ADD, OperationType.SUB, OperationType.MUL, OperationType.DIV)
        val ramp = (solved / 5).coerceAtMost(4)
        // Cap consecutive identical operator answers at 2 so streaks aren't predictable
        val blockedOp = if (recentOpAnswers.size >= 2 && recentOpAnswers.takeLast(2).distinct().size == 1) {
            recentOpAnswers.last()
        } else null
        val allowedOps = if (blockedOp != null) ops.filter { it != blockedOp } else ops

        var fallback: OperatorPuzzle? = null
        repeat(45) { attempt ->
            val op = allowedOps.random(rng)
            val (a, b, res) = when (op) {
                OperationType.ADD -> {
                    val x = when (difficulty) {
                        Difficulty.EASY -> rng.nextInt(2 + ramp * 2, 14 + ramp * 5)
                        Difficulty.MEDIUM -> rng.nextInt(14 + ramp * 4, 66 + ramp * 10)
                        else -> rng.nextInt(25 + ramp * 6, 98 + ramp * 14)
                    }
                    val y = when (difficulty) {
                        Difficulty.EASY -> rng.nextInt(2 + ramp, 13 + ramp * 4)
                        Difficulty.MEDIUM -> rng.nextInt(11 + ramp * 3, 56 + ramp * 8)
                        else -> rng.nextInt(18 + ramp * 5, 86 + ramp * 12)
                    }
                    Triple(x, y, x + y)
                }
                OperationType.SUB -> {
                    val x = when (difficulty) {
                        Difficulty.EASY -> rng.nextInt(7 + ramp * 3, 21 + ramp * 6)
                        Difficulty.MEDIUM -> rng.nextInt(25 + ramp * 5, 86 + ramp * 12)
                        else -> rng.nextInt(45 + ramp * 8, 134 + ramp * 16)
                    }
                    val y = rng.nextInt(2, (x - 2).coerceAtLeast(3))
                    Triple(x, y, x - y)
                }
                OperationType.MUL -> {
                    val x = when (difficulty) {
                        Difficulty.EASY -> rng.nextInt(2, 8 + ramp)
                        Difficulty.MEDIUM -> rng.nextInt(5 + ramp / 2, 16 + ramp * 2)
                        else -> rng.nextInt(7 + ramp, 24 + ramp * 2)
                    }
                    val y = when (difficulty) {
                        Difficulty.EASY -> rng.nextInt(2, 8 + ramp)
                        Difficulty.MEDIUM -> rng.nextInt(3, 12 + ramp)
                        else -> rng.nextInt(4, 15 + ramp)
                    }
                    Triple(x, y, x * y)
                }
                else -> {
                    val divisor = when (difficulty) {
                        Difficulty.EASY -> rng.nextInt(2, 8 + ramp)
                        Difficulty.MEDIUM -> rng.nextInt(3, 13 + ramp)
                        else -> rng.nextInt(4, 16 + ramp)
                    }
                    val quotient = when (difficulty) {
                        Difficulty.EASY -> rng.nextInt(2, 9 + ramp)
                        Difficulty.MEDIUM -> rng.nextInt(4, 17 + ramp * 2)
                        else -> rng.nextInt(6, 23 + ramp * 2)
                    }
                    Triple(divisor * quotient, divisor, quotient)
                }
            }
            val matchingOps = ops.count { candidate ->
                when (candidate) {
                    OperationType.ADD -> a + b == res
                    OperationType.SUB -> a - b == res
                    OperationType.MUL -> a * b == res
                    OperationType.DIV -> b != 0 && a % b == 0 && a / b == res
                    else -> false
                }
            }
            if (matchingOps == 1) {
                val sig = "${op.name}:$a:$b"
                val candidate = OperatorPuzzle(puzzleId, a, b, res, op)
                fallback = candidate
                if (sig !in seenOpPuzzles || attempt > 30) {
                    seenOpPuzzles.add(sig)
                    recentOpAnswers.add(op)
                    if (recentOpAnswers.size > 3) recentOpAnswers.removeAt(0)
                    puzzleId++
                    return candidate
                }
            }
        }
        val picked = fallback ?: OperatorPuzzle(puzzleId, 14, 6, 84, OperationType.MUL)
        puzzleId++
        recentOpAnswers.add(picked.answerOp)
        if (recentOpAnswers.size > 3) recentOpAnswers.removeAt(0)
        return picked
    }

    var puzzle by remember(restartKey) { mutableStateOf(nextOpPuzzle(0)) }
    var puzzleShownAtMs by remember(restartKey) { mutableLongStateOf(0L) }
    var remainingSec by remember(restartKey) { mutableIntStateOf(60) }
    var score by remember(restartKey) { mutableIntStateOf(0) }
    var correctCount by remember(restartKey) { mutableIntStateOf(0) }
    var wrongCount by remember(restartKey) { mutableIntStateOf(0) }
    var combo by remember(restartKey) { mutableIntStateOf(0) }
    var maxCombo by remember(restartKey) { mutableIntStateOf(0) }
    var reactionNonce by remember(restartKey) { mutableIntStateOf(0) }
    var flashColor by remember(restartKey) { mutableStateOf<Color?>(null) }
    var isPaused by remember(restartKey) { mutableStateOf(false) }
    var isFinished by remember(restartKey) { mutableStateOf(false) }
    var summary by remember(restartKey) { mutableStateOf<RoundSave?>(null) }

    BackHandler { if (isFinished) onExit() else isPaused = !isPaused }
    AutoPauseOnBackground(enabled = !isFinished && !isPaused) { isPaused = true }

    LaunchedEffect(restartKey, isFinished, isPaused) {
        clock.setPaused(isPaused)
        while (!isFinished && !isPaused && remainingSec > 0) {
            remainingSec = (60 - clock.awaitNextSecond()).coerceAtLeast(0)
            if (remainingSec in 1..5) {
                SoundEffectEngine.playCountdownTick(urgent = remainingSec <= 2)
            }
        }
        if (!isFinished && !isPaused && remainingSec == 0) {
            isFinished = true
            if (score > 0) SoundEffectEngine.playVictory() else SoundEffectEngine.playWrong()
            onRecordSession(
                GameMode.ARCADE_OPERATOR, difficulty,
                60, 60,
                correctCount, wrongCount, score, maxCombo, 2, attempts.toList()
            ) { summary = it }
        }
    }

    LaunchedEffect(flashColor) {
        if (flashColor != null) {
            delay(200L)
            flashColor = null
        }
    }

    if (isFinished) {
        ArcadeSummaryView(
            title = "Operator Rush",
            save = summary,
            highScore = maxOf(startingHighScore, score),
            previousHighScore = startingHighScore,
            isNewRecord = score > startingHighScore && score > 0,
            mascotId = mascotId, hatId = hatId, colorId = colorId, fxId = fxId,
            onPlayAgain = { restartKey++ },
            onExit = onExit,
            modifier = modifier
        )
        return
    }

    val stageBorder by animateColorAsState(
        targetValue = flashColor ?: palette.border,
        animationSpec = tween(140),
        label = "op_border"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.coral.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .testTag("operator_rush_screen"),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PausePillButton(onClick = { isPaused = true })
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (remainingSec <= 10) palette.coralSoft else palette.subtleSurface
                ) {
                    Text(
                        text = formatGameTime(remainingSec),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (remainingSec <= 10) palette.coralDeep else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 6.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HighScorePill(score = score, highScore = startingHighScore)
                    Surface(shape = RoundedCornerShape(12.dp), color = palette.coralSoft) {
                        Text(
                            text = "$score",
                            color = palette.coralDeep,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MascotAvatar2D(
                    mascotId = mascotId,
                    mood = if (flashColor == palette.coral) PipMood.OOPS else if (combo >= 5) PipMood.FEVER else PipMood.FOCUSED,
                    hatId = hatId, colorId = colorId, fxId = fxId,
                    size = 78.dp,
                    reactionNonce = reactionNonce
                )
                CleanCard(
                    borderColor = stageBorder,
                    cornerRadius = 28.dp,
                    contentPadding = PaddingValues(vertical = 32.dp, horizontal = 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (combo >= 3) "${combo}× COMBO · PICK THE OPERATOR" else "CHOOSE THE MISSING OPERATOR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = if (combo >= 3) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${puzzle.left}",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 34.sp
                                )
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.coralSoft,
                                border = BorderStroke(1.5.dp, palette.coral)
                            ) {
                                Text(
                                    text = "?",
                                    color = palette.coralDeep,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "${puzzle.right}  =  ${puzzle.result}",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 34.sp
                                )
                            )
                        }
                    }
                }
            }

            // 2×2 Chunky Operator Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val displayedPuzzle = puzzle
                val pickOp: (OperationType) -> Unit = { chosen ->
                    if (!isPaused && !isFinished && displayedPuzzle === puzzle && !clock.expired(60)) {
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val ok = chosen == puzzle.answerOp
                        val now = clock.elapsedMs()
                        val responseMs = (now - puzzleShownAtMs).coerceIn(200L, 10_000L)
                        attempts.add(OperationAttemptRecord(puzzle.answerOp, ok, responseMs))
                        reactionNonce++
                        if (ok) {
                            correctCount++
                            combo++
                            maxCombo = maxOf(maxCombo, combo)
                            val mult = if (combo >= 10) 3 else if (combo >= 5) 2 else 1
                            score += (12 * difficulty.scoreMultiplier * mult).roundToInt()
                            flashColor = palette.success
                            if (combo == 5 || combo == 10) SoundEffectEngine.playFever() else SoundEffectEngine.playCorrect(combo)
                        } else {
                            wrongCount++
                            combo = 0
                            flashColor = palette.coral
                            SoundEffectEngine.playWrong()
                        }
                        puzzle = nextOpPuzzle(correctCount)
                        puzzleShownAtMs = now
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChunkyButton(
                        text = "+",
                        containerColor = palette.success,
                        lipColor = palette.successLip,
                        contentColor = palette.onSuccess,
                        height = 68.dp,
                        testTag = "op_btn_add",
                        onClick = { pickOp(OperationType.ADD) },
                        modifier = Modifier.weight(1f)
                    )
                    ChunkyButton(
                        text = "−",
                        containerColor = palette.sky,
                        lipColor = palette.lipColorFor(palette.sky),
                        height = 68.dp,
                        testTag = "op_btn_sub",
                        onClick = { pickOp(OperationType.SUB) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChunkyButton(
                        text = "×",
                        containerColor = palette.indigo,
                        lipColor = palette.lipColorFor(palette.indigo),
                        height = 68.dp,
                        testTag = "op_btn_mul",
                        onClick = { pickOp(OperationType.MUL) },
                        modifier = Modifier.weight(1f)
                    )
                    ChunkyButton(
                        text = "÷",
                        containerColor = palette.amber,
                        lipColor = palette.amberLip,
                        contentColor = palette.onAmber,
                        height = 68.dp,
                        testTag = "op_btn_div",
                        onClick = { pickOp(OperationType.DIV) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        GamePauseOverlay(
            visible = isPaused && !isFinished,
            gameTitle = "Operator Rush · ${difficulty.label}",
            score = score,
            highScore = highScore,
            mascotId = mascotId,
            hatId = hatId,
            colorId = colorId,
            fxId = fxId,
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled,
            onToggleSound = onToggleSound,
            onToggleHaptics = onToggleHaptics,
            onResume = { isPaused = false },
            onRestart = { restartKey++ },
            onQuit = onExit
        )
    }
}

// Shared arcade summary view

@Composable
fun ArcadeSummaryView(
    title: String,
    save: RoundSave?,
    highScore: Int = 0,
    previousHighScore: Int = 0,
    isNewRecord: Boolean = false,
    mascotId: String,
    hatId: String,
    colorId: String,
    fxId: String,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    if (save !is RoundSave.Saved) {
        RoundSaveStatus(save, onExit)
        return
    }
    val summary = save.result
    val score = summary.score
    val best = maxOf(score, highScore)
    var showRecordCelebration by remember(title, isNewRecord) { mutableStateOf(isNewRecord) }

    AnimatedContent(
        targetState = showRecordCelebration && isNewRecord,
        transitionSpec = {
            (fadeIn(tween(260)) + scaleIn(tween(280), initialScale = 0.96f))
                .togetherWith(fadeOut(tween(200)))
        },
        label = "arcade_record_celebration_switch",
        modifier = modifier.fillMaxSize()
    ) { celebrating ->
        if (celebrating) {
            ArcadeHighScoreCelebrationOverlay(
                gameTitle = title,
                newScore = score,
                previousHighScore = previousHighScore,
                mascotId = mascotId,
                hatId = hatId,
                colorId = colorId,
                fxId = fxId,
                onContinue = { showRecordCelebration = false }
            )
        } else {
            val headline = when {
                isNewRecord -> "New High Score!"
                score == 0 -> "Warm-Up Round"
                (summary.accuracyPercent) >= 90 -> "Sharp Run!"
                else -> "$title Complete"
            }
            val heroGlow = when {
                isNewRecord -> palette.amber
                score > 0 -> palette.emerald
                else -> palette.coral
            }
            val rewards = buildList {
                val xp = summary.xpEarned
                val coins = summary.coinsEarned
                if (xp > 0) add(ResultRewardPill("+$xp", Icons.Rounded.Bolt, palette.sky))
                if (coins > 0) add(ResultRewardPill("+$coins", Icons.Rounded.MonetizationOn, palette.amber))
            }

            UnifiedResultSummaryScaffold(
                kicker = "ARCADE · $title",
                headline = headline,
                heroGlow = heroGlow,
                heroValue = "$score",
                heroValueLabel = "SCORE",
                bannerText = if (isNewRecord) "NEW RECORD · BEAT PREVIOUS BEST" else null,
                bannerColor = palette.amber,
                rewards = rewards,
                leadingBadge = {
                    MascotAvatar2D(
                        mascotId = mascotId,
                        mood = if (score > 0) PipMood.VICTORY else PipMood.IDLE,
                        hatId = hatId,
                        colorId = colorId,
                        fxId = fxId,
                        size = 54.dp
                    )
                },
                metrics = listOf(
                    ResultMetric("BEST", "$best"),
                    ResultMetric("ACC", "${summary.accuracyPercent}%"),
                    ResultMetric("SOLVED", "${summary.correctCount}"),
                    ResultMetric("STREAK", "${summary.maxCombo}×")
                ),
                primaryActionLabel = "Play Again",
                primaryActionIcon = Icons.Rounded.Refresh,
                primaryActionColor = palette.emerald,
                primaryActionContentColor = palette.onAccent,
                primaryActionTag = "arcade_play_again",
                onPrimaryAction = onPlayAgain,
                secondaryActionLabel = "Hub",
                secondaryActionTag = "arcade_done_button",
                onSecondaryAction = onExit,
                onShare = summary.let { s ->
                    {
                        ShareResultHelper.shareScoreCard(
                            context = context,
                            modeLabel = title,
                            score = s.score,
                            accuracyPercent = s.accuracyPercent,
                            solvedCount = s.correctCount,
                            qpm = s.qpm,
                            maxCombo = s.maxCombo,
                            medalLabel = if (isNewRecord) "NEW RECORD!" else null
                        )
                    }
                },
                shareTag = "arcade_share_button",
                showConfetti = score > 0,
                confettiKey = score + 1
            )
        }
    }
}


@Composable
internal fun RoundSaveStatus(save: RoundSave?, onExit: () -> Unit) {
    BackHandler { /* Wait for the write or an explicit discard. */ }
    if (save is RoundSave.Failed) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text("Couldn’t save this round") },
            text = { Text("Check your phone’s storage and try again. Leaving now discards this round and its rewards.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = save.retry) { Text("Try again") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = onExit) { Text("Leave without saving") }
            }
        )
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Saving results…") }
    }
}
