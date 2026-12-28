package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.domain.ActiveGameClock
import com.example.domain.formatGameTime
import com.example.data.model.Difficulty
import com.example.data.model.OperationType
import com.example.domain.MathQuestionGenerator
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.ResultMetric
import com.example.ui.components.SegmentedControl
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import com.example.util.ShareResultHelper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class SplitDuelStage { SETUP, PLAYING, VICTORY }

private enum class SplitDuelFormat(val label: String, val targetPoints: Int, val timerSec: Int) {
    FIRST_10("First to 10", 10, 0),
    FIRST_15("First to 15", 15, 0),
    BLITZ_60("60s Blitz", 0, 60)
}

private data class SplitRoundQuestion(
    val id: Int,
    val expression: String,
    val answer: Int,
    val options: List<Int>
)

private fun generateSplitRound(
    id: Int,
    difficulty: Difficulty,
    generator: MathQuestionGenerator,
    rng: Random
): SplitRoundQuestion {
    val baseTier = when (difficulty) {
        Difficulty.EASY -> 1
        Difficulty.MEDIUM -> 1
        else -> 2
    }
    val tier = (baseTier + (id - 1) / 4).coerceIn(1, 4)
    val q = generator.nextQuestion(difficulty, OperationType.MIXED, tier)
    val correct = q.correctAnswer
    val distractors = linkedSetOf(correct)
    // Operation-aware plausible distractors so parity/units-digit shortcuts don't spoil answers
    val offsets = when (q.operation) {
        OperationType.SQUARES -> listOf(-30, -20, -10, 10, 20, 30, -4, 4, -2, 2, -12, 12)
        OperationType.MUL -> listOf(-20, -10, 10, 20, -12, 12, -8, 8, -4, 4, -2, 2, -6, 6)
        OperationType.DIV, OperationType.ROOTS_CUBES -> listOf(-3, -2, -1, 1, 2, 3, -4, 4, -5, 5, 10)
        OperationType.PERCENT -> listOf(-20, -10, -5, -4, -2, -1, 1, 2, 4, 5, 10, 20)
        else -> listOf(-20, -11, -10, -9, -3, -2, -1, 1, 2, 3, 9, 10, 11, 20)
    }
    var tries = 0
    while (distractors.size < 4 && tries < 50) {
        tries++
        val delta = offsets.random(rng)
        val cand = correct + delta
        if (cand >= 0 || correct < 0) {
            distractors.add(cand)
        }
    }
    var fallback = 1
    while (distractors.size < 4) {
        distractors.add(correct + fallback)
        fallback++
    }
    return SplitRoundQuestion(
        id = id,
        expression = q.expression,
        answer = correct,
        options = distractors.toList().shuffled(rng)
    )
}

@Composable
fun SplitDuelGameScreen(
    onPractice: () -> Unit,
    hapticsEnabled: Boolean,
    onMatchComplete: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val rng = remember { Random.Default }
    val generator = remember { MathQuestionGenerator() }

    var stage by remember { mutableStateOf(SplitDuelStage.SETUP) }
    var difficulty by remember { mutableStateOf(Difficulty.EASY) }
    var format by remember { mutableStateOf(SplitDuelFormat.FIRST_10) }
    var p1Name by remember { mutableStateOf("Player 1") }
    var p2Name by remember { mutableStateOf("Player 2") }

    // Live arena state
    var roundId by remember { mutableIntStateOf(1) }
    var round by remember { mutableStateOf(generateSplitRound(1, difficulty, generator, rng)) }
    var p1Score by remember { mutableIntStateOf(0) }
    var p2Score by remember { mutableIntStateOf(0) }
    var p1Wrong by remember { mutableIntStateOf(0) }
    var p2Wrong by remember { mutableIntStateOf(0) }
    var p1LockUntil by remember { mutableLongStateOf(0L) }
    var p2LockUntil by remember { mutableLongStateOf(0L) }
    var p1Flash by remember { mutableStateOf<Boolean?>(null) }
    var p2Flash by remember { mutableStateOf<Boolean?>(null) }
    var remainingSec by remember { mutableIntStateOf(60) }
    val clock = remember { ActiveGameClock() }
    var tickNow by remember { mutableLongStateOf(0L) }

    val p1Accent = palette.sky
    val p1Deep = palette.skyDeep
    val p1Soft = palette.skySoft
    val p2Accent = palette.coral
    val p2Deep = palette.coralDeep
    val p2Soft = palette.coralSoft

    fun startMatch() {
        clock.reset()
        tickNow = 0L
        generator.resetHistory()
        roundId = 1
        round = generateSplitRound(1, difficulty, generator, rng)
        p1Score = 0
        p2Score = 0
        p1Wrong = 0
        p2Wrong = 0
        p1LockUntil = 0L
        p2LockUntil = 0L
        p1Flash = null
        p2Flash = null
        remainingSec = format.timerSec.takeIf { it > 0 } ?: 60
        stage = SplitDuelStage.PLAYING
    }

    fun finishMatch() {
        stage = SplitDuelStage.VICTORY
        SoundEffectEngine.playVictory()
        if (p1Score + p2Score > 0) onMatchComplete()
        else if (p1Wrong + p2Wrong > 0) onPractice()
    }

    BackHandler {
        when (stage) {
            SplitDuelStage.SETUP -> onExit()
            SplitDuelStage.PLAYING -> stage = SplitDuelStage.SETUP
            SplitDuelStage.VICTORY -> stage = SplitDuelStage.SETUP
        }
    }

    // Lifecycle-aware Blitz countdown (1s cadence only when Blitz mode is active & foregrounded)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, stage, format) {
        if (stage == SplitDuelStage.PLAYING && format.timerSec > 0) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                clock.setPaused(false)
                try {
                    while (stage == SplitDuelStage.PLAYING && remainingSec > 0) {
                        remainingSec = (format.timerSec - clock.awaitNextSecond()).coerceAtLeast(0)
                        if (remainingSec in 1..5) {
                            SoundEffectEngine.playCountdownTick(urgent = remainingSec <= 2)
                        }
                        if (remainingSec == 0) finishMatch()
                    }
                } finally {
                    clock.setPaused(true)
                }
            }
        }
    }

    // Targeted lockout expiry updater — runs ONLY during brief 850ms wrong-answer lockouts
    LaunchedEffect(stage, p1LockUntil, p2LockUntil) {
        if (stage != SplitDuelStage.PLAYING) return@LaunchedEffect
        while (true) {
            val now = System.nanoTime() / 1_000_000L
            tickNow = now
            val nextExpiry = when {
                p1LockUntil <= now -> p2LockUntil
                p2LockUntil <= now -> p1LockUntil
                else -> minOf(p1LockUntil, p2LockUntil)
            }
            if (nextExpiry <= now) break
            delay(nextExpiry - now)
        }
    }

    LaunchedEffect(p1Flash) {
        if (p1Flash != null) {
            delay(280L)
            p1Flash = null
        }
    }
    LaunchedEffect(p2Flash) {
        if (p2Flash != null) {
            delay(280L)
            p2Flash = null
        }
    }

    fun handleAnswer(isPlayerOne: Boolean, choice: Int, expectedRoundId: Int) {
        if (stage != SplitDuelStage.PLAYING || expectedRoundId != roundId) return
        if (format.timerSec > 0 && clock.expired(format.timerSec)) return
        val now = System.nanoTime() / 1_000_000L
        if (isPlayerOne && now < p1LockUntil) return
        if (!isPlayerOne && now < p2LockUntil) return

        if (choice == round.answer) {
            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            SoundEffectEngine.playDuelPoint(playerOne = isPlayerOne)
            if (isPlayerOne) {
                p1Score++
                p1Flash = true
            } else {
                p2Score++
                p2Flash = true
            }
            p1LockUntil = 0L
            p2LockUntil = 0L
            val reachedTarget = format.targetPoints > 0 && (p1Score >= format.targetPoints || p2Score >= format.targetPoints)
            if (reachedTarget) {
                finishMatch()
            } else {
                roundId++
                round = generateSplitRound(roundId, difficulty, generator, rng)
            }
        } else {
            SoundEffectEngine.playWrong()
            if (isPlayerOne) {
                p1Wrong++
                p1Flash = false
                p1LockUntil = now + 850L
            } else {
                p2Wrong++
                p2Flash = false
                p2LockUntil = now + 850L
            }
        }
    }

    when (stage) {
        SplitDuelStage.SETUP -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .testTag("split_duel_setup_screen"),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onExit()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("split_duel_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "2-Player Split Duel",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Face-to-face on one screen · Pass & play",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Visual Split-Screen Preview Hero
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.2.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(p2Soft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${p2Name.ifBlank { "Player 2" }}  (Top · Rotated 180°)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = p2Deep
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.Groups, null, tint = palette.amber, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Place phone flat between both players",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(p1Soft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${p1Name.ifBlank { "Player 1" }}  (Bottom)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = p1Deep
                                    )
                                }
                            }
                        }

                        // Player names
                        CleanCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "Players",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = p1Name,
                                    onValueChange = { if (it.length <= 12) p1Name = it },
                                    singleLine = true,
                                    label = { Text("Player 1 (Cyan)") },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("split_p1_name")
                                )
                                OutlinedTextField(
                                    value = p2Name,
                                    onValueChange = { if (it.length <= 12) p2Name = it },
                                    singleLine = true,
                                    label = { Text("Player 2 (Coral)") },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("split_p2_name")
                                )
                            }
                        }

                        // Match Format & Difficulty
                        CleanCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "Match Format",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            SegmentedControl(
                                options = SplitDuelFormat.entries,
                                selected = format,
                                labelFor = { it.label },
                                tagFor = { "split_format_${it.name.lowercase()}" },
                                onSelect = {
                                    SoundEffectEngine.playTap()
                                    format = it
                                }
                            )

                            Spacer(Modifier.height(14.dp))

                            Text(
                                text = "Difficulty",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            SegmentedControl(
                                options = listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD),
                                selected = difficulty,
                                labelFor = { it.label },
                                tagFor = { "split_diff_${it.name.lowercase()}" },
                                onSelect = {
                                    SoundEffectEngine.playTap()
                                    difficulty = it
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        ChunkyButton(
                            text = "Start 2-Player Duel",
                            leadingIcon = Icons.Rounded.PlayArrow,
                            onClick = {
                                SoundEffectEngine.playTap()
                                startMatch()
                            },
                            testTag = "start_split_duel_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        SplitDuelStage.PLAYING -> {
            val totalScore = (p1Score + p2Score).coerceAtLeast(1)
            val p1Ratio by animateFloatAsState(
                targetValue = if (p1Score == 0 && p2Score == 0) 0.5f
                else (p1Score.toFloat() / totalScore.toFloat()).coerceIn(0.12f, 0.88f),
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "tug_bar"
            )
            val p1Locked = tickNow < p1LockUntil
            val p2Locked = tickNow < p2LockUntil

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("split_duel_arena")
            ) {
                // TOP HALF: PLAYER 2 (ROTATED 180 DEGREES!)
                val currentRoundId = roundId
                SplitPlayerHalf(
                    playerName = p2Name.ifBlank { "Player 2" },
                    score = p2Score,
                    question = round,
                    accent = p2Accent,
                    deepAccent = p2Deep,
                    softAccent = p2Soft,
                    flash = p2Flash,
                    locked = p2Locked,
                    tagPrefix = "p2",
                    onPick = { handleAnswer(isPlayerOne = false, choice = it, expectedRoundId = currentRoundId) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer { rotationZ = 180f }
                )

                // ANIMATED TUG-OF-WAR CENTER ENERGY DIVIDER
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${p1Name.ifBlank { "P1" }} $p1Score",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = p1Deep
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(shape = RoundedCornerShape(10.dp), color = palette.subtleSurface) {
                                    Text(
                                        text = if (format.timerSec > 0) formatGameTime(remainingSec)
                                        else "GOAL ${format.targetPoints}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        stage = SplitDuelStage.SETUP
                                    },
                                    shape = CircleShape,
                                    color = palette.subtleSurface,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("split_duel_close_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Exit match",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "$p2Score ${p2Name.ifBlank { "P2" }}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = p2Deep
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Live Tug-of-War Energy Bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(p2Accent)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(p1Ratio)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(p1Accent)
                            )
                        }
                    }
                }

                // BOTTOM HALF: PLAYER 1 (NORMAL ORIENTATION)
                SplitPlayerHalf(
                    playerName = p1Name.ifBlank { "Player 1" },
                    score = p1Score,
                    question = round,
                    accent = p1Accent,
                    deepAccent = p1Deep,
                    softAccent = p1Soft,
                    flash = p1Flash,
                    locked = p1Locked,
                    tagPrefix = "p1",
                    onPick = { handleAnswer(isPlayerOne = true, choice = it, expectedRoundId = currentRoundId) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }

        SplitDuelStage.VICTORY -> {
            val p1Resolved = p1Name.ifBlank { "Player 1" }
            val p2Resolved = p2Name.ifBlank { "Player 2" }
            val winnerHeadline = when {
                p1Score > p2Score -> "$p1Resolved Wins!"
                p2Score > p1Score -> "$p2Resolved Wins!"
                else -> "Dead-Even Tie!"
            }
            val heroGlow = when {
                p1Score > p2Score -> p1Accent
                p2Score > p1Score -> p2Accent
                else -> palette.amber
            }
            val p1Acc = if (p1Score + p1Wrong > 0) (p1Score * 100) / (p1Score + p1Wrong) else 100
            val p2Acc = if (p2Score + p2Wrong > 0) (p2Score * 100) / (p2Score + p2Wrong) else 100

            UnifiedResultSummaryScaffold(
                kicker = "SPLIT DUEL · ${format.label} · ${difficulty.label}",
                headline = winnerHeadline,
                heroGlow = heroGlow,
                leadingBadge = {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Winner trophy",
                        tint = palette.amber,
                        modifier = Modifier.size(30.dp)
                    )
                },
                heroCenterOverride = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = p1Resolved.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = p1Accent
                            )
                            Text(
                                text = "$p1Score",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.heroInk
                            )
                        }
                        Text(
                            text = "VS",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = palette.heroMutedInk
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = p2Resolved.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = p2Accent
                            )
                            Text(
                                text = "$p2Score",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.heroInk
                            )
                        }
                    }
                },
                metrics = listOf(
                    ResultMetric("${p1Resolved.take(8)} ACC", "$p1Acc%"),
                    ResultMetric("MARGIN", "${kotlin.math.abs(p1Score - p2Score)}"),
                    ResultMetric("${p2Resolved.take(8)} ACC", "$p2Acc%")
                ),
                primaryActionLabel = "Rematch",
                primaryActionIcon = Icons.Rounded.Refresh,
                primaryActionColor = palette.emerald,
                primaryActionContentColor = palette.onAccent,
                primaryActionTag = "split_rematch_btn",
                onPrimaryAction = { startMatch() },
                secondaryActionLabel = "Hub",
                secondaryActionTag = "split_back_hub_btn",
                onSecondaryAction = onExit,
                onShare = {
                    ShareResultHelper.shareSplitDuelResult(
                        context = context,
                        winnerLabel = winnerHeadline,
                        p1Name = p1Resolved,
                        p1Score = p1Score,
                        p2Name = p2Resolved,
                        p2Score = p2Score,
                        difficultyLabel = difficulty.label
                    )
                },
                shareTag = "split_share_btn",
                showConfetti = true,
                confettiKey = p1Score + p2Score + 1,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun SplitPlayerHalf(
    playerName: String,
    score: Int,
    question: SplitRoundQuestion,
    accent: Color,
    deepAccent: Color,
    softAccent: Color,
    flash: Boolean?,
    locked: Boolean,
    tagPrefix: String,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val bgTint by animateColorAsState(
        targetValue = when (flash) {
            true -> palette.success.copy(alpha = 0.22f)
            false -> palette.coral.copy(alpha = 0.22f)
            null -> accent.copy(alpha = if (palette.isDark) 0.08f else 0.05f)
        },
        animationSpec = tween(160),
        label = "${tagPrefix}_bg"
    )

    Column(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(bgTint, Color.Transparent))
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Player badge + locked indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(10.dp), color = softAccent) {
                Text(
                    text = "$playerName · $score",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = deepAccent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (locked) {
                Surface(shape = RoundedCornerShape(10.dp), color = palette.coralSoft) {
                    Text(
                        text = "COOLDOWN",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.coralDeep,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Crisp Equation Prompt
        Text(
            text = question.expression,
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 32.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        // 2x2 Large Simultaneous Choice Buttons
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            question.options.chunked(2).forEachIndexed { rowIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEachIndexed { colIdx, opt ->
                        Surface(
                            onClick = { onPick(opt) },
                            enabled = !locked,
                            shape = RoundedCornerShape(16.dp),
                            color = if (locked) palette.subtleSurface.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.3.dp, if (locked) palette.border else accent.copy(alpha = 0.48f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("${tagPrefix}_opt_${rowIdx * 2 + colIdx}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$opt",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
