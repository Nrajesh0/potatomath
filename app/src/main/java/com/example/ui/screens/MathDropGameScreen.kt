package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.data.model.MathQuestion
import com.example.data.model.OperationType
import com.example.viewmodel.RoundSave
import com.example.data.repository.OperationAttemptRecord
import com.example.domain.MathQuestionGenerator
import com.example.ui.components.AutoPauseOnBackground
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.GamePauseOverlay
import com.example.ui.components.HighScorePill
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PausePillButton
import com.example.ui.components.PipMood
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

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
    val palette = LocalNumSparkPalette.current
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
    var lives by remember(restartKey) { mutableIntStateOf(3) }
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
    var bannerText by remember(restartKey) {
        mutableStateOf("Type any block's answer to blast it!")
    }
    var lastSpawnOp by remember(restartKey) { mutableStateOf<OperationType?>(null) }

    BackHandler {
        if (isGameOver) onExit() else isPaused = !isPaused
    }

    AutoPauseOnBackground(enabled = !isGameOver && !isPaused) {
        isPaused = true
    }

    fun spawnBlock() {
        val occupiedTop = blocks.filter { it.yFraction < 0.25f }.map { it.lane }.toSet()
        val availableLanes = listOf(0, 1, 2).filter { it !in occupiedTop }
        val lane = if (availableLanes.isNotEmpty()) availableLanes.random(rng) else rng.nextInt(3)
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
        val canSpawnHeart = lives < 3 &&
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
        blocks.add(
            FallingBlock(
                id = nextBlockId++,
                lane = lane,
                question = q,
                initialYFraction = -0.04f,
                speedPerSec = (baseSpeed + speedRamp) * opWeight * specialSpeedFactor + rng.nextFloat() * 0.009f,
                spawnedAtSec = clockRef[0],
                isGolden = isGolden,
                isHeart = isHeart
            )
        )
    }

    fun emitExplosion(lane: Int, yFrac: Float, color: Color) {
        val centerX = (lane + 0.5f) / 3f
        repeat(16) { i ->
            val angle = (i / 16f) * (Math.PI * 2.0) + rng.nextDouble() * 0.25
            val speed = 0.28f + rng.nextFloat() * 0.45f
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
                    if (nextFreeze <= 0f && isFrozen) {
                        isFrozen = false
                    }
                }

                // Update shatter particles in-place (zero object allocations per frame)
                if (particles.isNotEmpty()) {
                    for (i in particles.lastIndex downTo 0) {
                        val p = particles[i]
                        val nextLife = p.life - dt * 2.0f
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

                val speedFactor = if (clockRef[1] > 0f) 0.12f else 1f
                var hitFloor = false
                for (i in blocks.lastIndex downTo 0) {
                    val b = blocks[i]
                    val nextY = b.yFraction + b.speedPerSec * speedFactor * dt
                    if (nextY >= 0.89f) {
                        blocks.removeAt(i)
                        if (b.isHeart) {
                            // Heart rescue blocks are a pure lifeline — missing one shatters harmlessly without costing a heart
                            emitExplosion(b.lane, 0.89f, palette.coral.copy(alpha = 0.7f))
                            bannerText = "Missed a +1♥ rescue block!"
                        } else {
                            emitExplosion(b.lane, 0.89f, palette.coral)
                            SoundEffectEngine.playHeartLost()
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val fallMs = ((clockRef[0] - b.spawnedAtSec) * 1000f).toLong().coerceIn(500L, 12_000L)
                            attempts.add(OperationAttemptRecord(b.question.operation, false, fallMs))
                            missedCount++
                            combo = 0
                            lives = (lives - 1).coerceAtLeast(0)
                            reactionNonce++
                            bannerText = "${b.question.expression} = ${b.question.correctAnswer} · Lost a heart!"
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

                val (startInterval, minInterval) = when (difficulty) {
                    Difficulty.EASY -> 3.05f to 1.45f
                    Difficulty.MEDIUM -> 2.65f to 1.18f
                    Difficulty.HARD -> 2.30f to 0.98f
                    Difficulty.EXPERT -> 2.00f to 0.85f
                }
                val spawnProgress = solvedCount / (solvedCount + 22f)
                val spawnInterval = startInterval - (startInterval - minInterval) * spawnProgress
                spawnAccumulator += dt * (if (clockRef[1] > 0f) 0.3f else 1f)
                if (blocks.isEmpty() || (spawnAccumulator >= spawnInterval && blocks.size < 5)) {
                    spawnAccumulator = 0f
                    spawnBlock()
                }
            }
        }
    }

    fun blastMatchingAnswer(answer: Int): Boolean {
        if (isGameOver || isPaused) return false
        val matchIndex = blocks
            .withIndex()
            .filter { it.value.question.correctAnswer == answer }
            .maxByOrNull { it.value.yFraction }
            ?.index ?: return false

        val blasted = blocks.removeAt(matchIndex)
        val blastColor = when {
            blasted.isHeart -> palette.coral
            blasted.isGolden -> palette.amber
            else -> palette.success
        }
        emitExplosion(blasted.lane, blasted.yFraction, blastColor)
        val responseMs = ((clockRef[0] - blasted.spawnedAtSec) * 1000f).toLong().coerceIn(250L, 12_000L)
        attempts.add(OperationAttemptRecord(blasted.question.operation, true, responseMs))
        solvedCount++
        combo++
        maxCombo = maxOf(maxCombo, combo)
        reactionNonce++
        val mult = when {
            combo >= 12 -> 3
            combo >= 5 -> 2
            else -> 1
        }
        val bonus = if (blasted.isGolden) 2 else 1
        val pts = (15 * difficulty.scoreMultiplier * mult * bonus).roundToInt()
        score += pts

        val restoredHeart = blasted.isHeart && lives < 3
        if (restoredHeart) {
            lives = (lives + 1).coerceAtMost(3)
        }

        popups.add(
            FloatingScoreTag(
                id = nextBlockId++,
                lane = blasted.lane,
                initialYFrac = blasted.yFraction.coerceIn(0.10f, 0.80f),
                text = when {
                    restoredHeart -> "+$pts +1♥"
                    blasted.isGolden -> "+$pts FREEZE!"
                    else -> "+$pts"
                },
                color = when {
                    blasted.isHeart -> palette.coralDeep
                    blasted.isGolden -> palette.amberDeep
                    else -> palette.successDeep
                },
                initialLife = 1f
            )
        )

        if (blasted.isHeart) {
            SoundEffectEngine.playFever()
            bannerText = if (restoredHeart) {
                "Heart Restored! +$pts · +1♥ Life!"
            } else {
                "Full Hearts! +$pts Bonus!"
            }
        } else if (blasted.isGolden) {
            clockRef[1] = 3.2f
            isFrozen = true
            SoundEffectEngine.playBlockBlast(isGolden = true)
            bannerText = "Golden Blast! +$pts · Time Frozen!"
        } else {
            if (combo == 5 || combo == 12) SoundEffectEngine.playFever() else SoundEffectEngine.playBlockBlast(isGolden = false)
            bannerText = "Blasted ${blasted.question.expression}! +$pts"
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("math_drop_screen"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Polished HUD Header: Pause | 3 Hearts | High Score + Live Score
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PausePillButton(onClick = { isPaused = true })

                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(3) { idx ->
                        Icon(
                            imageVector = if (idx < lives) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (idx < lives) palette.coral else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HighScorePill(score = score, highScore = startingHighScore)
                    Surface(shape = RoundedCornerShape(12.dp), color = palette.emeraldSoft) {
                        Text(
                            text = "$score",
                            color = palette.emeraldDeep,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Falling Playfield Arena (Harmonized with active Light/Dark paper theme)
            val arenaBg = if (palette.isDark) MaterialTheme.colorScheme.surface else palette.subtleSurface
            val laneDividerColor = if (palette.isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(24.dp),
                color = arenaBg,
                border = BorderStroke(
                    width = if (isFrozen) 2.dp else 1.2.dp,
                    color = if (isFrozen) palette.sky else palette.border
                )
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val fieldW = maxWidth
                    val fieldH = maxHeight
                    val laneW = fieldW / 3f

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val w = size.width
                                val h = size.height
                                val freezeBrush = Brush.verticalGradient(
                                    listOf(
                                        palette.sky.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
                                        Color.Transparent
                                    )
                                )
                                val dangerBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        palette.coral.copy(alpha = if (palette.isDark) 0.25f else 0.16f)
                                    ),
                                    startY = h * 0.76f,
                                    endY = h * 0.90f
                                )
                                onDrawBehind {
                                    // Subscribe draw phase to particle updates only when particles exist
                                    val tick = particleDrawTick
                                    if (tick < 0) return@onDrawBehind
                                    drawLine(laneDividerColor, Offset(w / 3f, 0f), Offset(w / 3f, h * 0.89f), 1.5f)
                                    drawLine(laneDividerColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h * 0.89f), 1.5f)

                                    if (isFrozen) {
                                        drawRect(brush = freezeBrush)
                                    }

                                    drawRect(
                                        brush = dangerBrush,
                                        topLeft = Offset(0f, h * 0.76f),
                                        size = androidx.compose.ui.geometry.Size(w, h * 0.14f)
                                    )
                                    drawLine(
                                        color = palette.coral,
                                        start = Offset(0f, h * 0.89f),
                                        end = Offset(w, h * 0.89f),
                                        strokeWidth = 4.5f
                                    )

                                    for (i in 0 until particles.size) {
                                        val p = particles[i]
                                        drawCircle(
                                            color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                                            radius = (7.5f * p.life).coerceAtLeast(2f) * density,
                                            center = Offset(p.xFrac * w, p.yFrac * h)
                                        )
                                    }
                                }
                            }
                    )

                    // Falling Equation Tiles (keyed + GPU-translated so yFraction is only read inside graphicsLayer!)
                    blocks.forEach { block ->
                        key(block.id) {
                            val isDanger = block.isDanger
                            val tileBg = when {
                                block.isHeart -> palette.coralSoft
                                block.isGolden -> palette.amber
                                isDanger -> palette.coral
                                palette.isDark -> palette.subtleSurface
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val tileBorder = when {
                                block.isHeart -> palette.coral
                                block.isGolden -> palette.amberLip
                                isDanger -> palette.coralLip
                                else -> palette.emerald.copy(alpha = if (palette.isDark) 0.65f else 0.55f)
                            }
                            val tileTextCol = when {
                                block.isHeart -> palette.coralDeep
                                block.isGolden -> palette.onAmber
                                isDanger -> palette.onCoral
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            val xOffset = laneW * block.lane + 6.dp
                            val travelRange = fieldH - 58.dp

                            Surface(
                                modifier = Modifier
                                    .graphicsLayer {
                                        val yOffset = travelRange * block.yFraction.coerceIn(-0.04f, 0.91f)
                                        translationX = xOffset.toPx()
                                        translationY = yOffset.toPx()
                                    }
                                    .width(laneW - 12.dp)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = tileBg,
                                border = BorderStroke(if (block.isHeart) 2.dp else 1.5.dp, tileBorder),
                                shadowElevation = if (palette.isDark) 4.dp else 2.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (block.isHeart) {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = "Extra life block",
                                            tint = palette.coral,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                    }
                                    Text(
                                        text = block.question.expression,
                                        color = tileTextCol,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = when {
                                                block.question.expression.length > 9 || (block.isHeart && block.question.expression.length > 7) -> 12.sp
                                                block.question.expression.length > 7 -> 14.sp
                                                else -> 15.5.sp
                                            }
                                        ),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Floating "+pts" Popups (keyed + deferred into graphicsLayer so animation skips composition/layout)
                    popups.forEach { tag ->
                        key(tag.id) {
                            val xOff = laneW * tag.lane + 4.dp
                            val popupTravel = fieldH - 40.dp
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        val yOff = popupTravel * tag.yFrac.coerceIn(0.04f, 0.85f)
                                        translationX = xOff.toPx()
                                        translationY = yOff.toPx()
                                        alpha = tag.life.coerceIn(0f, 1f)
                                    }
                                    .width(laneW - 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tag.text,
                                    color = tag.color,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                            }
                        }
                    }

                    // Freeze Banner Pill if active
                    if (isFrozen) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp),
                            shape = RoundedCornerShape(50),
                            color = palette.sky
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val freezeFg = palette.contentColorFor(palette.sky)
                                Icon(Icons.Rounded.AcUnit, null, tint = freezeFg, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "TIME FROZEN",
                                    color = freezeFg,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
                                )
                            }
                        }
                    }

                    // Live Companion Coach Docked at Bottom Strip
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            MascotAvatar2D(
                                mascotId = mascotId,
                                mood = mascotMood,
                                hatId = hatId,
                                colorId = colorId,
                                fxId = fxId,
                                size = 34.dp,
                                reactionNonce = reactionNonce
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = bannerText,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                        if (combo >= 3) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.amber, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${combo}×",
                                    color = palette.amberDeep,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().height(270.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Compact inline blaster input bar (38dp)
                val inputAccent by animateColorAsState(
                    targetValue = if (typedInput.isNotEmpty()) palette.emerald else palette.border,
                    animationSpec = tween(120),
                    label = "drop_input"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.4.dp, inputAccent)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (typedInput.isEmpty()) "Type answer to blast" else typedInput,
                            color = if (typedInput.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (typedInput.isEmpty()) 14.sp else 21.sp
                            )
                        )
                    }
                }

                // Compact 48dp-key Numpad (226dp total -> 38 + 6 + 226 = 270dp exact)
                CleanSpeedNumpad(
                    onDigit = { d ->
                        SoundEffectEngine.playTap()
                        if (typedInput.length < 5) {
                            val next = typedInput + d
                            typedInput = next
                            checkTypedMatch(next)
                        }
                    },
                    onBackspace = {
                        SoundEffectEngine.playTap()
                        if (typedInput.isNotEmpty()) typedInput = typedInput.dropLast(1)
                    },
                    onClear = {
                        SoundEffectEngine.playTap()
                        typedInput = ""
                    },
                    onSubmit = { checkTypedMatch(typedInput) },
                    autoSubmitEnabled = true,
                    hapticsEnabled = hapticsEnabled,
                    compact = true
                )
            }
        }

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

