package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.data.model.MathQuestion
import com.example.data.model.OperationType
import com.example.data.repository.OperationAttemptRecord
import com.example.domain.MathQuestionGenerator
import com.example.ui.components.AutoPauseOnBackground
import com.example.ui.components.GamePauseOverlay
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.theme.OutfitFontFamily
import com.example.viewmodel.RoundSave
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal const val DROP_START_LIVES = 3
internal const val DROP_MAX_LIVES = 5

internal fun dropLivesAfter(lives: Int, heart: Boolean, solved: Boolean): Int = when {
    heart && solved -> (lives + 1).coerceAtMost(DROP_MAX_LIVES)
    !heart && !solved -> (lives - 1).coerceAtLeast(0)
    else -> lives
}

internal fun dropMultiplier(combo: Int) = when {
    combo >= 12 -> 3
    combo >= 5 -> 2
    else -> 1
}

private class FallingBlock(
    val id: Int,
    val lane: Int,
    val question: MathQuestion,
    initialYFraction: Float,
    val speedPerSec: Float,
    val spawnedAtSec: Float,
    val isGolden: Boolean = false,
    val isHeart: Boolean = false
) {
    var yFraction by mutableFloatStateOf(initialYFraction)
    var isDanger by mutableStateOf(initialYFraction > 0.64f)
}

private class BlastParticle(
    var xFrac: Float,
    var yFrac: Float,
    val vx: Float,
    val vy: Float,
    val color: Color,
    var life: Float
)

private class FloatingScoreTag(
    val id: Int,
    val lane: Int,
    initialYFrac: Float,
    val text: String,
    val color: Color,
    initialLife: Float
) {
    var yFrac by mutableFloatStateOf(initialYFrac)
    var life by mutableFloatStateOf(initialLife)
}

// The keypad submits immediately, so "4" and "42" cannot be live together.
internal fun nextDropQuestion(active: Set<Int>, generate: () -> MathQuestion): MathQuestion? {
    val prefixes = active.map { it.toString() }
    repeat(8) {
        val question = generate()
        val digits = question.correctAnswer.toString()
        if (prefixes.none { digits.startsWith(it) || it.startsWith(digits) }) return question
    }
    // A narrow operation pool can be blocked. Retry at the next spawn interval.
    return null
}

@Composable
fun MathDropGameScreen(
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
        mode: GameMode,
        difficulty: Difficulty,
        durationSeconds: Int,
        elapsedSeconds: Int,
        correctCount: Int,
        wrongCount: Int,
        score: Int,
        maxCombo: Int,
        peakTier: Int,
        attempts: List<OperationAttemptRecord>,
        onResult: (RoundSave) -> Unit
    ) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val generator = remember { MathQuestionGenerator() }
    val rng = remember { Random.Default }

    var restartKey by remember { mutableIntStateOf(0) }
    val startingHighScore = remember(restartKey) { highScore }
    val blocks = remember(restartKey) { mutableStateListOf<FallingBlock>() }
    val particles = remember(restartKey) { ArrayList<BlastParticle>(32) }
    var particleDrawTick by remember(restartKey) { mutableIntStateOf(0) }
    val popups = remember(restartKey) { mutableStateListOf<FloatingScoreTag>() }
    val attempts = remember(restartKey) { mutableListOf<OperationAttemptRecord>() }

    // Non-observable loop clock [0] = elapsedSec, [1] = freezeSeconds so 60fps ticks don't recompose the screen
    val clockRef = remember(restartKey) { FloatArray(2) }
    // Cooldown tracker for +1 Heart rescue blocks: [0] = lastSpawnSolvedCount, [1] = lastSpawnSec
    val lastHeartSpawnRef = remember(restartKey) { floatArrayOf(-99f, -99f) }
    var isFrozen by remember(restartKey) { mutableStateOf(false) }

    var typedInput by remember(restartKey) { mutableStateOf("") }
    var lives by remember(restartKey) { mutableIntStateOf(DROP_START_LIVES) }
    var score by remember(restartKey) { mutableIntStateOf(0) }
    var solvedCount by remember(restartKey) { mutableIntStateOf(0) }
    var missedCount by remember(restartKey) { mutableIntStateOf(0) }
    var combo by remember(restartKey) { mutableIntStateOf(0) }
    var maxCombo by remember(restartKey) { mutableIntStateOf(0) }
    var nextBlockId by remember(restartKey) { mutableIntStateOf(1) }
    var reactionNonce by remember(restartKey) { mutableIntStateOf(0) }
    var isPaused by remember(restartKey) { mutableStateOf(false) }
    var isGameOver by remember(restartKey) { mutableStateOf(false) }
    var summary by remember(restartKey) { mutableStateOf<RoundSave?>(null) }
    val freezeTenths = remember(restartKey) { mutableIntStateOf(0) }
    var correction by remember(restartKey) { mutableStateOf<String?>(null) }
    LaunchedEffect(correction, isPaused) {
        if (correction != null && !isPaused) {
            kotlinx.coroutines.delay(1600)
            correction = null
        }
    }
    var lastSpawnOp by remember(restartKey) { mutableStateOf<OperationType?>(null) }

    BackHandler {
        if (isGameOver) onExit() else isPaused = !isPaused
    }

    AutoPauseOnBackground(enabled = !isGameOver && !isPaused) {
        isPaused = true
    }

    // Keep one tile of clearance, including on short screens. Only the loop reads this.
    val laneGap = remember { floatArrayOf(0.25f) }
    fun spawnBlock() {
        val occupiedTop = blocks.filter { it.yFraction < laneGap[0] }.map { it.lane }.toSet()
        val availableLanes = listOf(0, 1, 2).filter { it !in occupiedTop }
        val lane = availableLanes.randomOrNull(rng) ?: return
        val tier = (1 + solvedCount / 8).coerceAtMost(4)
        // Weighted compact operations that fit cleanly inside 1/3-width tiles; never repeat same op back-to-back
        val weightedOps = buildList {
            repeat(3) { add(OperationType.ADD) }
            repeat(3) { add(OperationType.SUB) }
            repeat(3) { add(OperationType.MUL) }
            repeat(2) { add(OperationType.DIV) }
            add(OperationType.SQUARES)
            if (difficulty != Difficulty.EASY && tier >= 2) {
                add(OperationType.PERCENT)
            }
        }
        val opCandidates = weightedOps.filter { it != lastSpawnOp }.ifEmpty { weightedOps }
        val pickedOp = opCandidates.random(rng)
        val activeAnswers = blocks.map { it.question.correctAnswer }.toSet()
        val q = nextDropQuestion(activeAnswers) {
            generator.nextQuestion(
                difficulty = difficulty,
                operationFilter = pickedOp,
                tier = tier,
                excludedAnswers = activeAnswers
            )
        } ?: return
        lastSpawnOp = pickedOp
        val baseSpeed = when (difficulty) {
            Difficulty.EASY -> 0.080f
            Difficulty.MEDIUM -> 0.098f
            Difficulty.HARD -> 0.118f
            Difficulty.EXPERT -> 0.138f
        }
        // Smooth asymptotic ramp tuned for longer heart-sustained runs without any abrupt plateau
        val speedRamp = 0.115f * solvedCount / (solvedCount + 30f)
        // Heavier operations fall slightly slower so mental compute time stays fair & tactical
        val opWeight = when (q.operation) {
            OperationType.ADD, OperationType.SUB -> 1.0f
            OperationType.MUL, OperationType.DIV -> 0.90f
            OperationType.SQUARES, OperationType.PERCENT -> 0.84f
            else -> 0.92f
        }
        val canSpawnHeart = lives < DROP_MAX_LIVES &&
            blocks.none { it.isHeart } &&
            (solvedCount - lastHeartSpawnRef[0] >= 5f || clockRef[0] - lastHeartSpawnRef[1] >= 14f)
        val heartChance = if (lives <= 1) 0.30f else 0.18f
        val isHeart = canSpawnHeart && rng.nextFloat() < heartChance
        if (isHeart) {
            lastHeartSpawnRef[0] = solvedCount.toFloat()
            lastHeartSpawnRef[1] = clockRef[0]
        }
        val isGolden = !isHeart && solvedCount > 0 && rng.nextFloat() < 0.14f
        val specialSpeedFactor = if (isHeart) 0.88f else 1f
        // Never let a faster question catch a slower one in the same lane.
        val speed = (baseSpeed + speedRamp) * opWeight * specialSpeedFactor + rng.nextFloat() * 0.009f
        val leadingSpeed = blocks.filter { it.lane == lane }.minOfOrNull { it.speedPerSec }
        blocks.add(
            FallingBlock(
                id = nextBlockId++,
                lane = lane,
                question = q,
                initialYFraction = -0.04f,
                speedPerSec = minOf(speed, leadingSpeed ?: speed),
                spawnedAtSec = clockRef[0],
                isGolden = isGolden,
                isHeart = isHeart
            )
        )
    }

    fun emitExplosion(lane: Int, yFrac: Float, color: Color) {
        val centerX = (lane + 0.5f) / 3f
        repeat(8) { i ->
            val angle = (i / 8f) * (Math.PI * 2.0) + rng.nextDouble() * 0.25
            val speed = 0.12f + rng.nextFloat() * 0.18f
            particles.add(
                BlastParticle(
                    xFrac = centerX,
                    yFrac = yFrac.coerceIn(0.05f, 0.92f),
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat(),
                    color = color,
                    life = 1f
                )
            )
        }
        particleDrawTick++
    }

    fun triggerGameOver() {
        if (isGameOver) return
        isGameOver = true
        if (solvedCount > 0) SoundEffectEngine.playVictory() else SoundEffectEngine.playWrong()
        val totalSec = clockRef[0].roundToInt()
        onRecordSession(
            GameMode.ARCADE_DROP,
            difficulty,
            totalSec.coerceAtLeast(10),
            totalSec.coerceAtLeast(5),
            solvedCount,
            missedCount,
            score,
            maxCombo,
            (1 + solvedCount / 8).coerceAtMost(4),
            attempts.toList()
        ) { res -> summary = res }
    }

    val isLifecycleStarted = com.example.ui.components.rememberIsLifecycleStarted()

    // 60fps smooth falling loop — cleanly pauses when isPaused == true or app is backgrounded!
    LaunchedEffect(restartKey, isGameOver, isPaused, isLifecycleStarted) {
        if (isGameOver || isPaused || !isLifecycleStarted) return@LaunchedEffect
        if (blocks.isEmpty() && solvedCount == 0 && missedCount == 0) {
            SoundEffectEngine.playSprintStart()
            generator.resetHistory()
            spawnBlock()
        }
        var lastNanos = 0L
        val (startInterval, minInterval) = when (difficulty) {
            Difficulty.EASY -> 3.05f to 1.45f
            Difficulty.MEDIUM -> 2.65f to 1.18f
            Difficulty.HARD -> 2.30f to 0.98f
            Difficulty.EXPERT -> 2.00f to 0.85f
        }
        var spawnAccumulator = 0f

        while (!isGameOver && !isPaused && isLifecycleStarted) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos
                clockRef[0] += dt

                if (clockRef[1] > 0f) {
                    val nextFreeze = (clockRef[1] - dt).coerceAtLeast(0f)
                    clockRef[1] = nextFreeze
                    freezeTenths.intValue = kotlin.math.ceil(nextFreeze * 10f).toInt()
                    if (nextFreeze <= 0f && isFrozen) {
                        isFrozen = false
                    }
                }

                // Update shatter particles in-place (zero object allocations per frame)
                if (particles.isNotEmpty()) {
                    for (i in particles.lastIndex downTo 0) {
                        val p = particles[i]
                        val nextLife = p.life - dt * 2.8f
                        if (nextLife <= 0f) {
                            particles.removeAt(i)
                        } else {
                            p.xFrac += p.vx * dt
                            p.yFrac += p.vy * dt
                            p.life = nextLife
                        }
                    }
                    particleDrawTick++
                }

                // Update floating +pts tags in-place (read only inside graphicsLayer)
                for (i in popups.lastIndex downTo 0) {
                    val tag = popups[i]
                    val nextLife = tag.life - dt * 1.45f
                    if (nextLife <= 0f) {
                        popups.removeAt(i)
                    } else {
                        tag.yFrac -= dt * 0.14f
                        tag.life = nextLife
                    }
                }

                if (isFrozen) return@withFrameNanos
                var hitFloor = false
                for (i in blocks.lastIndex downTo 0) {
                    val b = blocks[i]
                    val nextY = b.yFraction + b.speedPerSec * dt
                    if (nextY >= 0.89f) {
                        blocks.removeAt(i)
                        if (b.isHeart) {
                            // Heart rescue blocks are a pure lifeline — missing one shatters harmlessly without costing a heart
                            emitExplosion(b.lane, 0.89f, DropRed.copy(alpha = 0.7f))
                        } else {
                            emitExplosion(b.lane, 0.89f, DropRed)
                            SoundEffectEngine.playHeartLost()
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val fallMs = ((clockRef[0] - b.spawnedAtSec) * 1000f).toLong().coerceIn(500L, 12_000L)
                            attempts.add(OperationAttemptRecord(b.question.operation, false, fallMs))
                            missedCount++
                            combo = 0
                            lives = dropLivesAfter(lives, heart = false, solved = false)
                            reactionNonce++
                            correction = "${b.question.expression} = ${b.question.correctAnswer}"
                            hitFloor = true
                        }
                    } else {
                        b.yFraction = nextY
                        if (!b.isDanger && nextY > 0.64f) {
                            b.isDanger = true
                        }
                    }
                }

                if (hitFloor && lives <= 0) {
                    triggerGameOver()
                    return@withFrameNanos
                }

                val spawnProgress = solvedCount / (solvedCount + 22f)
                val spawnInterval = startInterval - (startInterval - minInterval) * spawnProgress
                spawnAccumulator += dt
                if (blocks.isEmpty() || (spawnAccumulator >= spawnInterval && blocks.size < 5)) {
                    spawnAccumulator = 0f
                    spawnBlock()
                }
            }
        }
    }

    fun blastMatchingAnswer(answer: Int): Boolean {
        if (isGameOver || isPaused) return false
        var matchIndex = -1
        for (i in blocks.indices) {
            val block = blocks[i]
            if (block.question.correctAnswer == answer &&
                (matchIndex < 0 || block.yFraction > blocks[matchIndex].yFraction)) matchIndex = i
        }
        if (matchIndex < 0) return false

        val blasted = blocks.removeAt(matchIndex)
        val blastColor = when {
            blasted.isHeart -> DropRed
            blasted.isGolden -> DropGold
            else -> DropLime
        }
        emitExplosion(blasted.lane, blasted.yFraction, blastColor)
        val responseMs = ((clockRef[0] - blasted.spawnedAtSec) * 1000f).toLong().coerceIn(250L, 12_000L)
        attempts.add(OperationAttemptRecord(blasted.question.operation, true, responseMs))
        solvedCount++
        combo++
        maxCombo = maxOf(maxCombo, combo)
        reactionNonce++
        val mult = dropMultiplier(combo)
        correction = null
        val bonus = if (blasted.isGolden) 2 else 1
        val pts = (15 * difficulty.scoreMultiplier * mult * bonus).roundToInt()
        score += pts

        lives = dropLivesAfter(lives, blasted.isHeart, solved = true)

        popups.add(
            FloatingScoreTag(
                id = nextBlockId++,
                lane = blasted.lane,
                initialYFrac = blasted.yFraction.coerceIn(0.10f, 0.80f),
                text = when {
                    blasted.isHeart -> "+$pts  +1♥"
                    else -> "+$pts"
                },
                color = blastColor,
                initialLife = 1f
            )
        )

        if (blasted.isHeart) {
            SoundEffectEngine.playFever()
        } else if (blasted.isGolden) {
            clockRef[1] = 3.2f
            freezeTenths.intValue = 32
            isFrozen = true
            SoundEffectEngine.playBlockBlast(isGolden = true)
        } else {
            if (combo == 5 || combo == 12) SoundEffectEngine.playFever() else SoundEffectEngine.playBlockBlast(isGolden = false)
        }
        typedInput = ""
        if (blocks.isEmpty()) spawnBlock()
        return true
    }

    fun checkTypedMatch(input: String) {
        if (input.isEmpty() || isGameOver || isPaused) return
        val parsed = input.toIntOrNull() ?: return
        val matched = blastMatchingAnswer(parsed)
        if (!matched) {
            val maxAnswerLen = blocks.maxOfOrNull { it.question.correctAnswer.toString().length } ?: 3
            if (input.length > maxAnswerLen) {
                val tail = input.takeLast(1)
                val tailParsed = tail.toIntOrNull()
                if (tailParsed != null && blastMatchingAnswer(tailParsed)) {
                    return
                }
                typedInput = tail
            }
        }
    }

    if (isGameOver) {
        ArcadeSummaryView(
            title = "Math Drop",
            save = summary,
            highScore = maxOf(startingHighScore, score),
            previousHighScore = startingHighScore,
            isNewRecord = score > startingHighScore && score > 0,
            mascotId = mascotId,
            hatId = hatId,
            colorId = colorId,
            fxId = fxId,
            onPlayAgain = { restartKey++ },
            onExit = onExit,
            modifier = modifier
        )
        return
    }

    val mascotMood = when {
        lives <= 1 -> PipMood.OOPS
        isFrozen || combo >= 5 -> PipMood.FEVER
        combo >= 1 -> PipMood.CHEER
        else -> PipMood.FOCUSED
    }

    Box(modifier = modifier.fillMaxSize().background(DropInk)) {
        DropLayout(
            header = { DropHeader(score, startingHighScore, lives) { isPaused = true } },
            arena = {
                val shape = RoundedCornerShape(26.dp)
                val rim by animateColorAsState(
                    if (isFrozen) DropIce else Color(0xFF393A42), tween(180), label = "arena rim"
                )
                BoxWithConstraints(
                    Modifier.fillMaxSize().clip(shape).border(1.dp, rim, shape)
                ) {
                    val laneWidth = maxWidth / 3
                    val tileHeight = (maxHeight * 0.19f).coerceIn(40.dp, 54.dp)
                    val travel = (maxHeight - 30.dp - tileHeight).coerceAtLeast(1.dp)
                    SideEffect { laneGap[0] = maxOf(0.25f, (tileHeight + 6.dp) / travel * 0.93f) }
                    DropBackdrop(isFrozen)
                    Canvas(Modifier.fillMaxSize()) {
                        // Only this draw layer observes the particle clock.
                        if (particleDrawTick == 0) return@Canvas
                        for (i in particles.indices) {
                            val p = particles[i]
                            drawCircle(
                                p.color.copy(alpha = p.life),
                                (1f + 3f * p.life) * density,
                                Offset(p.xFrac * size.width, p.yFrac * size.height)
                            )
                        }
                    }

                    blocks.forEach { block ->
                        key(block.id) {
                            DropTile(
                                block.question.expression, block.isHeart, block.isGolden,
                                block.isDanger, isFrozen,
                                Modifier.graphicsLayer {
                                    translationX = (laneWidth * block.lane + 6.dp).toPx()
                                    translationY = travel.toPx() * (block.yFraction + 0.04f) / 0.93f
                                }.width(laneWidth - 12.dp).height(tileHeight)
                            )
                        }
                    }
                    popups.forEach { tag ->
                        key(tag.id) {
                            Text(
                                tag.text,
                                modifier = Modifier.graphicsLayer {
                                    translationX = (laneWidth * tag.lane).toPx()
                                    translationY = travel.toPx() * tag.yFrac.coerceAtLeast(0.04f)
                                    alpha = tag.life
                                }.width(laneWidth),
                                textAlign = TextAlign.Center,
                                color = tag.color, fontFamily = OutfitFontFamily,
                                fontSize = 16.sp, fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    if (isFrozen) {
                        DropCountdown(freezeTenths, Modifier.align(Alignment.BottomCenter).height(29.dp))
                    }
                }
            },
            controls = {
                Row(
                    Modifier.fillMaxWidth().height(52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MascotAvatar2D(
                        mascotId = mascotId, mood = mascotMood, hatId = hatId, colorId = colorId,
                        fxId = fxId, size = 42.dp, reactionNonce = reactionNonce, animated = !isPaused
                    )
                    DropStreak(combo, correction, isFrozen, Modifier.weight(1f))
                    DropAnswer(typedInput, isFrozen, Modifier.weight(1.1f))
                }
                DropKeypad(isFrozen, hapticsEnabled) { key ->
                    if (!isPaused && !isGameOver) {
                        SoundEffectEngine.playTap()
                        when (key) {
                            "clear" -> typedInput = ""
                            "backspace" -> typedInput = typedInput.dropLast(1)
                            else -> if (typedInput.length < 5) {
                                typedInput += key
                                checkTypedMatch(typedInput)
                            }
                        }
                    }
                }
            }
        )

        // Pause / Resume Overlay
        GamePauseOverlay(
            visible = isPaused && !isGameOver,
            gameTitle = "Math Drop · ${difficulty.label}",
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

