package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.domain.ActiveGameClock
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.Difficulty
import com.example.data.model.MemoryCatalog
import com.example.data.model.OperationType
import com.example.domain.MathQuestionGenerator
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.ResultMetric
import com.example.ui.components.ResultRewardPill
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay

private enum class WarmupStage(
    val stepNum: Int,
    val title: String,
    val badge: String,
    val durationSec: Int
) {
    MEMORY(1, "Memory Recall", "PHASE 1/3 · RECALL", 60),
    MISTAKES(2, "Mistake Redemption", "PHASE 2/3 · WEAK SPOTS", 60),
    SPRINT(3, "Speed Finish", "PHASE 3/3 · SPEED SPRINT", 60)
}

private data class WarmupPrompt(
    val expression: String,
    val answer: Int,
    val memoryKey: String? = null,
    val memoryDeckId: String? = null,
    val mistakeExpr: String? = null
)

@Composable
fun DailyWarmupScreen(
    onPractice: () -> Unit,
    profile: UserProfileEntity,
    memoryFacts: Map<String, MemoryFactEntity>,
    mistakes: List<MistakeRecordEntity>,
    onRecordMemoryFact: (factKey: String, deckId: String, isCorrect: Boolean, responseMs: Long) -> Unit,
    onRecordMistakeRedemption: (expression: String, isCorrect: Boolean) -> Unit,
    onCompleteWarmup: (Int, Int, Int, (Boolean?) -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val generator = remember { MathQuestionGenerator() }
    var runGeneration by remember { mutableIntStateOf(0) }
    // Keep one queue for the run. Saving an answer updates memoryFacts.
    var memoryPool by remember { mutableStateOf(emptyList<com.example.data.model.MemoryFactItem>()) }
    val activeMistakes = remember(mistakes) { mistakes.filter { !it.mastered } }
    val seenMistakes = remember(runGeneration) { mutableSetOf<String>() }

    var rewardStatus by remember(runGeneration) { mutableStateOf("Saving…") }
    var started by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf(WarmupStage.MEMORY) }
    var stageRemaining by remember { mutableIntStateOf(60) }
    var memoryCursor by remember { mutableIntStateOf(0) }
    var typedInput by remember { mutableStateOf("") }
    var feedbackCorrect by remember { mutableStateOf<Boolean?>(null) }
    var totalCorrect by remember { mutableIntStateOf(0) }
    var totalAttempts by remember { mutableIntStateOf(0) }
    val clock = remember { ActiveGameClock() }
    var shownAtMs by remember { mutableLongStateOf(0L) }

    fun nextPromptFor(s: WarmupStage): WarmupPrompt {
        return when (s) {
            WarmupStage.MEMORY -> {
                if (memoryPool.isNotEmpty()) {
                    val f = memoryPool[memoryCursor % memoryPool.size]
                    memoryCursor++
                    WarmupPrompt(
                        expression = f.prompt,
                        answer = f.numericAnswer ?: 0,
                        memoryKey = f.key,
                        memoryDeckId = f.deck.id
                    )
                } else {
                    val q = generator.nextQuestion(Difficulty.EASY, OperationType.SQUARES, 1, false)
                    WarmupPrompt(q.expression, q.correctAnswer)
                }
            }
            WarmupStage.MISTAKES -> {
                if (activeMistakes.isNotEmpty()) {
                    val m = activeMistakes.firstOrNull { it.expression !in seenMistakes } ?: run {
                        seenMistakes.clear()
                        activeMistakes.first()
                    }
                    seenMistakes.add(m.expression)
                    WarmupPrompt(
                        expression = m.expression,
                        answer = m.correctAnswer,
                        mistakeExpr = m.expression
                    )
                } else {
                    val q = generator.nextQuestion(Difficulty.EASY, OperationType.MUL, 1, false)
                    WarmupPrompt(q.expression, q.correctAnswer)
                }
            }
            WarmupStage.SPRINT -> {
                val q = generator.nextQuestion(Difficulty.EASY, OperationType.MIXED, 2, false)
                WarmupPrompt(q.expression, q.correctAnswer)
            }
        }
    }

    var currentPrompt by remember { mutableStateOf(WarmupPrompt("", 0)) }

    var paused by remember { mutableStateOf(false) }
    fun requestExit() {
        if (started && !finished) paused = true else onBack()
    }
    BackHandler { requestExit() }
    if (paused) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { paused = false },
            title = { androidx.compose.material3.Text("Warm-up paused") },
            text = { androidx.compose.material3.Text("Finish all three phases to collect today’s reward. Leaving ends this run.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { paused = false }) {
                androidx.compose.material3.Text("Resume")
            } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = onBack) {
                androidx.compose.material3.Text("Leave")
            } }
        )
    }

    val isLifecycleStarted = rememberIsLifecycleStarted()

    fun earnedCoins() = if (totalCorrect == 0) 0 else (80 + totalCorrect).coerceAtMost(220)
    fun earnedXp() = if (totalCorrect == 0) 0 else 100 + totalCorrect * 2

    LaunchedEffect(started, finished, stage, isLifecycleStarted, paused) {
        if (started && !finished && !isLifecycleStarted) paused = true
        clock.setPaused(!isLifecycleStarted || paused)
        if (!started || finished || paused || !isLifecycleStarted) return@LaunchedEffect
        while (stageRemaining > 0 && started && !finished && isLifecycleStarted) {
            stageRemaining = (stage.durationSec - clock.awaitNextSecond()).coerceAtLeast(0)
        }
        if (!started || finished || stageRemaining > 0) return@LaunchedEffect
        when (stage) {
            WarmupStage.MEMORY -> {
                SoundEffectEngine.playTierUp()
                stage = WarmupStage.MISTAKES
                stageRemaining = WarmupStage.MISTAKES.durationSec
                typedInput = ""
                feedbackCorrect = null
                currentPrompt = nextPromptFor(WarmupStage.MISTAKES)
                clock.reset()
                shownAtMs = 0L
            }
            WarmupStage.MISTAKES -> {
                SoundEffectEngine.playTierUp()
                stage = WarmupStage.SPRINT
                stageRemaining = WarmupStage.SPRINT.durationSec
                typedInput = ""
                feedbackCorrect = null
                currentPrompt = nextPromptFor(WarmupStage.SPRINT)
                clock.reset()
                shownAtMs = 0L
            }
            WarmupStage.SPRINT -> {
                finished = true
                if (totalCorrect > 0) {
                    onCompleteWarmup(earnedCoins(), earnedXp(), totalCorrect) { granted ->
                        rewardStatus = when (granted) {
                            true -> "Saved"
                            false -> "Today’s reward already collected"
                            null -> "Couldn’t save this warm-up"
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(feedbackCorrect, paused, isLifecycleStarted) {
        if (paused || !isLifecycleStarted) return@LaunchedEffect
        val fb = feedbackCorrect ?: return@LaunchedEffect
        delay(if (fb) 360L else 950L)
        if (started && !finished) {
            typedInput = ""
            feedbackCorrect = null
            currentPrompt = nextPromptFor(stage)
            shownAtMs = clock.elapsedMs()
        }
    }

    fun submitAttempt(isCorrect: Boolean) {
        if (paused || !started || finished || feedbackCorrect != null || !isLifecycleStarted || clock.expired(stage.durationSec)) return
        val ms = (clock.elapsedMs() - shownAtMs).coerceIn(200L, 12_000L)
        totalAttempts++
        if (totalAttempts == 1) onPractice()
        if (isCorrect) {
            totalCorrect++
            SoundEffectEngine.playCorrect(totalCorrect)
        } else {
            SoundEffectEngine.playWrong()
        }
        currentPrompt.memoryKey?.let { key ->
            onRecordMemoryFact(key, currentPrompt.memoryDeckId ?: "SQUARES", isCorrect, ms)
        }
        currentPrompt.mistakeExpr?.let { expr ->
            onRecordMistakeRedemption(expr, isCorrect)
        }
        feedbackCorrect = isCorrect
    }

    if (finished) {
        val acc = if (totalAttempts == 0) 0 else ((totalCorrect * 100) / totalAttempts)
        val earnedCoins = earnedCoins()
        val earnedXp = earnedXp()
        UnifiedResultSummaryScaffold(
            kicker = if (totalCorrect > 0) rewardStatus else "GUIDED ROUTINE · 3 PHASES",
            headline = if (totalCorrect > 0) "Warm-Up Complete!" else "Try the warm-up again",
            heroGlow = palette.emerald,
            heroValue = "$totalCorrect",
            heroValueLabel = "SOLVED",
            rewards = if (rewardStatus != "Saved") emptyList() else listOf(
                ResultRewardPill("+$earnedXp", Icons.Rounded.Bolt, palette.sky),
                ResultRewardPill("+$earnedCoins", Icons.Rounded.MonetizationOn, palette.amber)
            ),
            leadingBadge = {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(30.dp)
                )
            },
            metrics = listOf(
                ResultMetric("ACC", "$acc%"),
                ResultMetric("ATTEMPTS", "$totalAttempts"),
                ResultMetric("PHASES", "3/3")
            ),
            primaryActionLabel = "Done",
            primaryActionColor = palette.emerald,
            primaryActionContentColor = palette.onAccent,
            onPrimaryAction = onBack,
            secondaryActionLabel = "Again",
            onSecondaryAction = {
                stage = WarmupStage.MEMORY
                stageRemaining = WarmupStage.MEMORY.durationSec
                totalCorrect = 0
                totalAttempts = 0
                memoryCursor = 0
                runGeneration++
                memoryPool = MemoryCatalog.buildDrillQueue(null, memoryFacts, count = 24)
                seenMistakes.clear()
                typedInput = ""
                feedbackCorrect = null
                currentPrompt = nextPromptFor(WarmupStage.MEMORY)
                clock.reset()
                shownAtMs = 0L
                finished = false
                started = true
                SoundEffectEngine.playSprintStart()
            },
            showConfetti = totalCorrect > 0,
            confettiKey = totalCorrect + 1,
            modifier = modifier
        )
        return
    }

    AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.emerald) {
        when {
            !started -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp)
                        .testTag("daily_warmup_screen"),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = ::requestExit, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text(
                                text = "GUIDED ROUTINE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.emeraldDeep
                            )
                            Text(
                                text = "3-Minute Warm-Up",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = BricolageFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    ObsidianHeroCard(
                        glowColor = palette.emerald,
                        contentPadding = PaddingValues(22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "ZERO DECISION FATIGUE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.heroAccent
                            )
                            Text(
                                text = "One tap. Three sharp minutes.",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = BricolageFontFamily),
                                color = palette.heroInk
                            )
                            Text(
                                text = "Your first completed warm-up with a correct answer each day earns 80 coins plus one per solve, up to 220. Replay for practice.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.heroMutedInk
                            )
                            Spacer(Modifier.height(6.dp))
                            ChunkyButton(
                                text = "Start 3-Min Routine",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                containerColor = palette.heroAccent,
                                contentColor = palette.onHeroAccent,
                                onClick = {
                                    stage = WarmupStage.MEMORY
                                    stageRemaining = WarmupStage.MEMORY.durationSec
                                    memoryPool = MemoryCatalog.buildDrillQueue(null, memoryFacts, count = 24)
                                    currentPrompt = nextPromptFor(WarmupStage.MEMORY)
                                    clock.reset()
                                    shownAtMs = 0L
                                    started = true
                                    SoundEffectEngine.playSprintStart()
                                },
                                testTag = "start_daily_warmup_btn",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    CleanCard(contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            WarmupStepRow("01", "60s Memory Recall", "Due squares, cubes & tables")
                            WarmupStepRow(
                                "02",
                                "60s Weak-Spot Fix",
                                if (activeMistakes.isNotEmpty()) "${activeMistakes.size} saved mistakes ready" else "High-yield multiplication flow"
                            )
                            WarmupStepRow("03", "60s Speed Sprint", "Mixed flow to lock in pace")
                        }
                    }
                }
            }

            else -> {
                val targetStr = currentPrompt.answer.toString()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = ::requestExit, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Exit")
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Text(
                                text = "${stageRemaining}s · Phase ${stage.stepNum}/3",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.emeraldSoft
                        ) {
                            Text(
                                text = "$totalCorrect ✓",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.emeraldDeep,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }

                    // 3-segment phase bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WarmupStage.entries.forEach { s ->
                            val frac = when {
                                s.stepNum < stage.stepNum -> 1f
                                s.stepNum > stage.stepNum -> 0f
                                else -> ((s.durationSec - stageRemaining).toFloat() / s.durationSec).coerceIn(0f, 1f)
                            }
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = palette.emerald,
                                trackColor = palette.subtleSurface,
                                strokeCap = StrokeCap.Round,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                        }
                    }

                    ObsidianHeroCard(
                        glowColor = when (feedbackCorrect) {
                            true -> palette.success
                            false -> palette.coral
                            null -> palette.emerald
                        },
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stage.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.9.sp
                                ),
                                color = palette.heroAccent
                            )
                            Spacer(Modifier.height(16.dp))
                            AnimatedContent(
                                targetState = currentPrompt.expression,
                                transitionSpec = { fadeIn(tween(130)) togetherWith fadeOut(tween(90)) },
                                label = "warmup_expr"
                            ) { expr ->
                                Text(
                                    text = expr,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 46.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.heroInk,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = typedInput.ifEmpty { "—" },
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = when (feedbackCorrect) {
                                    true -> palette.success
                                    false -> palette.coral
                                    null -> palette.heroAccent
                                }
                            )
                            if (feedbackCorrect == false) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Answer: ${currentPrompt.answer}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = palette.amber
                                )
                            }
                        }
                    }

                    CleanSpeedNumpad(
                        onToggleSign = if (targetStr.startsWith("-")) ({
                            if (feedbackCorrect == null) {
                                typedInput = if (typedInput.startsWith("-")) typedInput.drop(1) else "-$typedInput"
                                if (profile.autoSubmitEnabled && typedInput == targetStr) submitAttempt(true)
                            }
                        }) else null,
                        onDigit = { d ->
                            if (feedbackCorrect != null || typedInput.length >= 6) return@CleanSpeedNumpad
                            val next = typedInput + d
                            typedInput = next
                            if (profile.autoSubmitEnabled) {
                                if (next == targetStr) {
                                    submitAttempt(true)
                                } else if (next.length >= targetStr.length) {
                                    submitAttempt(false)
                                }
                            }
                        },
                        onBackspace = { if (feedbackCorrect == null && typedInput.isNotEmpty()) typedInput = typedInput.dropLast(1) },
                        onClear = { if (feedbackCorrect == null) typedInput = "" },
                        onSubmit = {
                            if (feedbackCorrect == null && typedInput.toIntOrNull() != null) {
                                submitAttempt(typedInput.toIntOrNull() == currentPrompt.answer)
                            }
                        },
                        autoSubmitEnabled = profile.autoSubmitEnabled,
                        hapticsEnabled = profile.hapticsEnabled
                    )
                }
            }
        }
    }
}

@Composable
private fun WarmupStepRow(num: String, title: String, subtitle: String) {
    val palette = LocalNumSparkPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.emeraldSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = num,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.emeraldDeep
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
