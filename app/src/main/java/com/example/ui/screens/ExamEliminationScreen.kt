package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.domain.ActiveGameClock
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.AutoPauseOnBackground
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.ResultMetric
import com.example.ui.components.ResultRewardPill
import com.example.ui.components.SegmentedControl
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import com.example.data.model.earnedAccuracyPercent
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class EliminationTopic(
    val label: String,
    val quickRule: String,
    val sample: String
) {
    MIX(
        label = "All Mix",
        quickRule = "Eliminate 3 wrong options in 2 seconds — no full calculation.",
        sample = "347 × 689  →  7 × 9 ends in 3"
    ),
    UNIT_DIGIT(
        label = "Unit Digit",
        quickRule = "Check only the last digits to eliminate 3 options instantly.",
        sample = "347 × 689  →  7 × 9 = 63 → ends in 3"
    ),
    APPROX(
        label = "Approx",
        quickRule = "Round both numbers to clean benchmarks and pick the closest.",
        sample = "49.8% of 802  →  50% of 800 = 400"
    ),
    FRACTIONS(
        label = "Fractions",
        quickRule = "Anchor each fraction against ½, ⅔, or ¾ instead of dividing.",
        sample = "5/6 (83%)  >  3/4 (75%)  >  5/8 (62%)"
    ),
    DIVISIBILITY(
        label = "Divisibility",
        quickRule = "Use last-2 digits (4), digit sum (9), or alternating sum (11).",
        sample = "4,752 ÷ 9  →  4+7+5+2 = 18 ✓"
    )
}

private enum class BlitzFormat(
    val label: String,
    val durationSec: Int,
    val questionCap: Int?
) {
    BLITZ_60("60s Blitz", 60, null),
    MARATHON_90("90s Run", 90, null),
    SPRINT_10("10 Qs", 0, 10)
}

private data class McqQuestion(
    val id: Int,
    val topicBadge: String,
    val prompt: String,
    val options: List<String>,
    val correctOption: String,
    val trickNote: String
)

private data class BlitzMistake(
    val prompt: String,
    val correctOption: String,
    val chosenOption: String,
    val trickNote: String
)

private enum class ElimPhase { SETUP, PLAY, SUMMARY }

@Composable
fun ExamEliminationScreen(
    onPractice: () -> Unit,
    onGrantBonus: (coins: Int, xp: Int, solved: Int, workoutBit: Int, toast: String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var selectedTopic by remember { mutableStateOf(EliminationTopic.MIX) }
    var selectedFormat by remember { mutableStateOf(BlitzFormat.BLITZ_60) }
    var phase by remember { mutableStateOf(ElimPhase.SETUP) }
    var isPaused by remember { mutableStateOf(false) }
    val elimClock = remember { ActiveGameClock() }

    var questionSeq by remember { mutableIntStateOf(1) }
    var remainingSec by remember { mutableIntStateOf(60) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var answeredCount by remember { mutableIntStateOf(0) }
    var currentQ by remember { mutableStateOf(generateEliminationQuestion(EliminationTopic.MIX, 1)) }
    var pickedOption by remember { mutableStateOf<String?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var wrongCount by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var maxStreak by remember { mutableIntStateOf(0) }
    var earnedCoins by remember { mutableIntStateOf(0) }
    var earnedXp by remember { mutableIntStateOf(0) }
    var mistakesExpanded by remember { mutableStateOf(false) }
    val sessionMistakes = remember { mutableStateListOf<BlitzMistake>() }

    fun finishRun() {
        if (phase != ElimPhase.PLAY) return
        val coins = if (correctCount > 0) (correctCount * 2 + maxStreak).coerceAtLeast(8) else 0
        val xp = if (correctCount > 0) (correctCount * 5 + 15) else 0
        earnedCoins = coins
        earnedXp = xp
        if (coins > 0 || xp > 0) {
            onGrantBonus(coins, xp, correctCount, 4, null)
        } else if (answeredCount > 0) onPractice()
        if (correctCount > 0) SoundEffectEngine.playVictory()
        isPaused = false
        mistakesExpanded = false
        phase = ElimPhase.SUMMARY
    }

    fun startRun() {
        elimClock.reset()
        questionSeq = 1
        remainingSec = selectedFormat.durationSec
        elapsedSec = 0
        answeredCount = 0
        score = 0
        correctCount = 0
        wrongCount = 0
        streak = 0
        maxStreak = 0
        earnedCoins = 0
        earnedXp = 0
        isPaused = false
        pickedOption = null
        mistakesExpanded = false
        sessionMistakes.clear()
        currentQ = generateEliminationQuestion(selectedTopic, 1)
        phase = ElimPhase.PLAY
        SoundEffectEngine.playSprintStart()
    }

    fun advanceQuestion() {
        if (pickedOption == null || isPaused || phase != ElimPhase.PLAY) return
        val cap = selectedFormat.questionCap
        if (cap != null && answeredCount >= cap) {
            finishRun()
            return
        }
        questionSeq++
        pickedOption = null
        currentQ = generateEliminationQuestion(selectedTopic, questionSeq)
    }

    BackHandler {
        when {
            phase == ElimPhase.PLAY && !isPaused -> isPaused = true
            phase == ElimPhase.PLAY && isPaused -> isPaused = false
            phase == ElimPhase.SUMMARY -> phase = ElimPhase.SETUP
            else -> onBack()
        }
    }

    val isLifecycleStarted = rememberIsLifecycleStarted()
    AutoPauseOnBackground(enabled = phase == ElimPhase.PLAY && !isPaused) {
        isPaused = true
    }

    // Lifecycle-aware clock (countdown for timed formats, elapsed stopwatch for 10-Q Sprint)
    LaunchedEffect(phase, isPaused, isLifecycleStarted, selectedFormat) {
        elimClock.setPaused(phase != ElimPhase.PLAY || isPaused || !isLifecycleStarted)
        if (phase != ElimPhase.PLAY || isPaused || !isLifecycleStarted) return@LaunchedEffect
        val durationSec = selectedFormat.durationSec
        if (selectedFormat.questionCap == null) {
            while (remainingSec > 0 && phase == ElimPhase.PLAY && !isPaused && isLifecycleStarted) {
                val sec = elimClock.awaitNextSecond()
                elapsedSec = sec
                remainingSec = (durationSec - sec).coerceAtLeast(0)
                if (remainingSec in 1..3) SoundEffectEngine.playCountdownTick(urgent = remainingSec <= 2)
            }
            if (phase == ElimPhase.PLAY && remainingSec == 0) {
                finishRun()
            }
        } else {
            while (phase == ElimPhase.PLAY && !isPaused && isLifecycleStarted) {
                elapsedSec = elimClock.awaitNextSecond()
            }
        }
    }

    // Auto-advance after option tap (snappy on right, readable pause on wrong; paused when menu opens)
    LaunchedEffect(pickedOption, currentQ.id, phase, isPaused, isLifecycleStarted) {
        if (phase != ElimPhase.PLAY || isPaused || !isLifecycleStarted) return@LaunchedEffect
        val picked = pickedOption ?: return@LaunchedEffect
        val ok = picked == currentQ.correctOption
        delay(if (ok) 460L else 1750L)
        if (phase == ElimPhase.PLAY && !isPaused && isLifecycleStarted && pickedOption == picked) {
            advanceQuestion()
        }
    }

    when (phase) {
        ElimPhase.SETUP -> {
            AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.amber) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp)
                        .testTag("exam_elimination_screen"),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Clean Header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onBack()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("exam_elim_back")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text(
                                text = "COMPETITIVE MCQ",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.amberDeep
                            )
                            Text(
                                text = "Exam Blitz",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = BricolageFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    // Primary Obsidian Launch Card
                    ObsidianHeroCard(
                        glowColor = palette.amber,
                        cornerRadius = 28.dp,
                        contentPadding = PaddingValues(22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = selectedTopic.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.amber
                                )
                                Text(
                                    text = "Eliminate in 2 seconds.",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.heroInk
                                )
                                Text(
                                    text = selectedTopic.quickRule,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.heroMutedInk
                                )
                            }

                            // Crisp 1-line example preview (updates dynamically with selected topic)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.heroSurfaceElevated,
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.10f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = selectedTopic.sample,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.heroInk,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }

                            ChunkyButton(
                                text = "Start ${selectedFormat.label}",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                containerColor = palette.heroAccent,
                                contentColor = palette.onHeroAccent,
                                onClick = ::startRun,
                                testTag = "start_exam_elim_btn",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Format Switcher (60s Blitz · 90s Run · 10 Qs)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "FORMAT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SegmentedControl(
                            options = BlitzFormat.entries,
                            selected = selectedFormat,
                            labelFor = { it.label },
                            tagFor = { "blitz_format_${it.name.lowercase()}" },
                            onSelect = { selectedFormat = it }
                        )
                    }

                    // Topic Filter Strip
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "TOPIC",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EliminationTopic.entries) { topic ->
                                val isSel = topic == selectedTopic
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        selectedTopic = topic
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (isSel) palette.heroSurface else MaterialTheme.colorScheme.surface,
                                    border = if (isSel) null else BorderStroke(1.dp, palette.border),
                                    shadowElevation = if (palette.isDark || isSel) 0.dp else 1.dp,
                                    modifier = Modifier.testTag("elim_topic_${topic.name.lowercase()}")
                                ) {
                                    Text(
                                        text = topic.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSel) palette.heroInk else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ElimPhase.PLAY -> {
            val isAnswered = pickedOption != null
            val wasCorrect = pickedOption == currentQ.correctOption
            val optionLetters = remember { listOf("A", "B", "C", "D") }
            val questionCap = selectedFormat.questionCap
            val progressFrac = if (questionCap != null && questionCap > 0) {
                (answeredCount.toFloat() / questionCap.toFloat()).coerceIn(0f, 1f)
            } else {
                (remainingSec.toFloat() / selectedFormat.durationSec.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            }

            AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.amber) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 560.dp)
                            .align(Alignment.Center)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Clean HUD Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    isPaused = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("exam_blitz_pause")
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = "Pause")
                            }

                            // Center Timer or Question Progress Pill
                            val isUrgent = selectedFormat.questionCap == null && remainingSec <= 10
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isUrgent) palette.coralSoft else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (isUrgent) palette.coral else palette.border)
                            ) {
                                Text(
                                    text = if (questionCap != null) {
                                        "Q ${minOf(answeredCount + 1, questionCap)}/$questionCap"
                                    } else {
                                        "${remainingSec}s"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isUrgent) palette.coralDeep else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (streak >= 2) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = palette.amberSoft
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = palette.amber,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${streak}×",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = palette.amberDeep
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = palette.emeraldSoft
                                ) {
                                    Text(
                                        text = "$score",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.emeraldDeep,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progressFrac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (selectedFormat.questionCap == null && remainingSec <= 10) palette.coral else palette.amber,
                            trackColor = palette.subtleSurface,
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )

                        // Obsidian Question Stage
                        ObsidianHeroCard(
                            glowColor = when {
                                !isAnswered -> palette.amber
                                wasCorrect -> palette.success
                                else -> palette.coral
                            },
                            cornerRadius = 28.dp,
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
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = palette.heroSurfaceElevated,
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
                                ) {
                                    Text(
                                        text = currentQ.topicBadge,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.heroAccent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }

                                Spacer(Modifier.height(20.dp))

                                AnimatedContent(
                                    targetState = currentQ,
                                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(90)) },
                                    label = "elim_prompt"
                                ) { q ->
                                    Text(
                                        text = q.prompt,
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = when {
                                                q.prompt.length > 20 -> 24.sp
                                                q.prompt.length > 14 -> 29.sp
                                                else -> 36.sp
                                            },
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.heroInk,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Spacer(Modifier.height(18.dp))

                                // Instant elimination proof appears after answering; tap to skip wait on wrong answers
                                AnimatedVisibility(
                                    visible = isAnswered,
                                    enter = fadeIn(tween(140)),
                                    exit = fadeOut(tween(90))
                                ) {
                                    Surface(
                                        onClick = {
                                            if (isAnswered) advanceQuestion()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.heroSurfaceElevated,
                                        border = BorderStroke(
                                            width = 0.8.dp,
                                            color = (if (wasCorrect) palette.success else palette.coral).copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (wasCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Lightbulb,
                                                contentDescription = null,
                                                tint = if (wasCorrect) palette.success else palette.amber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = currentQ.trickNote,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily
                                                ),
                                                color = palette.heroInk,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (!wasCorrect) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                    contentDescription = "Next question",
                                                    tint = palette.heroMutedInk,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Authentic A / B / C / D 2×2 MCQ Grid
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            currentQ.options.chunked(2).forEachIndexed { rowIdx, row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    row.forEachIndexed { colIdx, opt ->
                                        val letter = optionLetters[(rowIdx * 2 + colIdx).coerceIn(0, 3)]
                                        val isRight = opt == currentQ.correctOption
                                        val isChosen = opt == pickedOption
                                        val bg = when {
                                            isAnswered && isRight -> palette.successSoft
                                            isAnswered && isChosen && !isRight -> palette.coralSoft
                                            else -> MaterialTheme.colorScheme.surface
                                        }
                                        val border = when {
                                            isAnswered && isRight -> BorderStroke(1.5.dp, palette.success)
                                            isAnswered && isChosen && !isRight -> BorderStroke(1.5.dp, palette.coral)
                                            else -> BorderStroke(1.dp, palette.border)
                                        }
                                        val ink = when {
                                            isAnswered && isRight -> palette.successDeep
                                            isAnswered && isChosen && !isRight -> palette.coralDeep
                                            isAnswered -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                        Surface(
                                            onClick = {
                                                if (phase != ElimPhase.PLAY || pickedOption != null || isPaused || !isLifecycleStarted) return@Surface
                                                if (selectedFormat.questionCap == null && elimClock.expired(selectedFormat.durationSec)) return@Surface
                                                pickedOption = opt
                                                answeredCount++
                                                if (isRight) {
                                                    correctCount++
                                                    streak++
                                                    maxStreak = maxOf(maxStreak, streak)
                                                    score += 15 + (streak * 2)
                                                    SoundEffectEngine.playCorrect(streak)
                                                } else {
                                                    wrongCount++
                                                    streak = 0
                                                    sessionMistakes.add(
                                                        BlitzMistake(
                                                            prompt = currentQ.prompt,
                                                            correctOption = currentQ.correctOption,
                                                            chosenOption = opt,
                                                            trickNote = currentQ.trickNote
                                                        )
                                                    )
                                                    SoundEffectEngine.playWrong()
                                                }
                                            },
                                            shape = RoundedCornerShape(22.dp),
                                            color = bg,
                                            border = border,
                                            shadowElevation = if (palette.isDark || isAnswered) 0.dp else 1.5.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(78.dp)
                                                .testTag("elim_opt_$letter")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                isAnswered && isRight -> palette.success
                                                                isAnswered && isChosen -> palette.coral
                                                                else -> palette.subtleSurface
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = letter,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (isAnswered && (isRight || isChosen)) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = opt,
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = if (opt.length > 7) 18.sp else 21.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    // Clean Pause Overlay
                    AnimatedVisibility(
                        visible = isPaused,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(120))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xCC060C1A))
                                .clickable(enabled = true) {},
                            contentAlignment = Alignment.Center
                        ) {
                            CleanCard(
                                contentPadding = PaddingValues(22.dp),
                                modifier = Modifier
                                    .padding(horizontal = 24.dp)
                                    .fillMaxWidth()
                                    .widthIn(max = 380.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Blitz Paused",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$score pts · $correctCount solved",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    ChunkyButton(
                                        text = "Resume",
                                        leadingIcon = Icons.Rounded.PlayArrow,
                                        containerColor = palette.emerald,
                                        contentColor = palette.onAccent,
                                        onClick = { isPaused = false },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ChunkyButton(
                                            text = "Restart",
                                            leadingIcon = Icons.Rounded.Refresh,
                                            containerColor = palette.subtleSurface,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            onClick = ::startRun,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ChunkyButton(
                                            text = "Exit",
                                            leadingIcon = Icons.Rounded.Close,
                                            containerColor = palette.coralSoft,
                                            contentColor = palette.coralDeep,
                                            onClick = {
                                                isPaused = false
                                                phase = ElimPhase.SETUP
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ElimPhase.SUMMARY -> {
            val total = correctCount + wrongCount
            val acc = earnedAccuracyPercent(correctCount, total)
            val avgSec = if (total > 0 && elapsedSec > 0) elapsedSec.toDouble() / total else 0.0
            val headline = when {
                correctCount == 0 -> "Warm-Up Round"
                acc >= 90 -> "Razor Sharp!"
                acc >= 75 -> "Solid Blitz!"
                else -> "Blitz Complete"
            }
            val rewards = buildList {
                if (earnedXp > 0) add(ResultRewardPill("+$earnedXp", Icons.Rounded.Bolt, palette.sky))
                if (earnedCoins > 0) add(ResultRewardPill("+$earnedCoins", Icons.Rounded.MonetizationOn, palette.amber))
            }

            UnifiedResultSummaryScaffold(
                kicker = "EXAM BLITZ · ${selectedTopic.label}",
                headline = headline,
                heroGlow = if (correctCount > 0) palette.amber else palette.coral,
                heroValue = "$score",
                heroValueLabel = "SCORE",
                rewards = rewards,
                leadingBadge = {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier.size(30.dp)
                    )
                },
                metrics = listOf(
                    ResultMetric("ACC", "$acc%"),
                    ResultMetric("SOLVED", "$correctCount/$total"),
                    ResultMetric("PACE", String.format(Locale.US, "%.1fs/q", avgSec)),
                    ResultMetric("STREAK", "${maxStreak}×")
                ),
                supportingContent = if (sessionMistakes.isNotEmpty()) {
                    {
                        CleanCard(contentPadding = PaddingValues(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        SoundEffectEngine.playTap()
                                        mistakesExpanded = !mistakesExpanded
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(palette.amberSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = palette.amberDeep,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "${sessionMistakes.size} Missed ${if (sessionMistakes.size == 1) "Shortcut" else "Shortcuts"}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (mistakesExpanded) "Tap to collapse" else "Tap to see elimination rules",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (mistakesExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(
                                visible = mistakesExpanded,
                                enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                                exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                            ) {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    sessionMistakes.take(6).forEachIndexed { idx, m ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${m.prompt}  →  ${m.correctOption}",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = m.chosenOption,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily
                                                    ),
                                                    color = palette.coralDeep
                                                )
                                            }
                                            Text(
                                                text = m.trickNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (idx < minOf(sessionMistakes.lastIndex, 5)) {
                                            HorizontalDivider(
                                                color = palette.border.copy(alpha = 0.55f),
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else null,
                primaryActionLabel = "Play Again",
                primaryActionIcon = Icons.Rounded.Refresh,
                primaryActionColor = palette.emerald,
                primaryActionContentColor = palette.onAccent,
                onPrimaryAction = ::startRun,
                secondaryActionLabel = "Done",
                onSecondaryAction = onBack,
                showConfetti = correctCount >= 4,
                confettiKey = score + 1,
                modifier = modifier
            )
        }
    }
}

private fun formatComma(value: Int): String = NumberFormat.getNumberInstance(Locale.US).format(value)

private fun generateEliminationQuestion(topic: EliminationTopic, id: Int): McqQuestion {
    val chosen = if (topic == EliminationTopic.MIX) {
        listOf(
            EliminationTopic.UNIT_DIGIT,
            EliminationTopic.APPROX,
            EliminationTopic.FRACTIONS,
            EliminationTopic.DIVISIBILITY
        ).random()
    } else topic

    return when (chosen) {
        EliminationTopic.UNIT_DIGIT -> genUnitDigitQuestion(id)
        EliminationTopic.APPROX -> genApproximationQuestion(id)
        EliminationTopic.FRACTIONS -> genFractionCompareQuestion(id)
        EliminationTopic.DIVISIBILITY -> genDivisibilityQuestion(id)
        EliminationTopic.MIX -> genUnitDigitQuestion(id)
    }
}

private fun genUnitDigitQuestion(id: Int): McqQuestion {
    val style = Random.nextInt(3)
    val (prompt, exact, proof) = when (style) {
        0 -> {
            val a = Random.nextInt(112, 489).let { if (it % 10 == 0 || it % 10 == 5) it + 2 else it }
            val b = Random.nextInt(113, 398).let { if (it % 10 == 0 || it % 10 == 5) it + 3 else it }
            val prod = a * b
            val da = a % 10
            val db = b % 10
            Triple("$a × $b", prod, "$da × $db = ${da * db} → ends in ${prod % 10}")
        }
        1 -> {
            val n = Random.nextInt(42, 99).let { if (it % 10 == 0 || it % 10 == 5) it + 2 else it }
            val sq = n * n
            val d = n % 10
            Triple("${n}²", sq, "$d² = ${d * d} → ends in ${sq % 10}")
        }
        else -> {
            val a = Random.nextInt(23, 89)
            val b = Random.nextInt(13, 69)
            val c = Random.nextInt(14, 79)
            val ans = a * b + c
            val lastMul = ((a % 10) * (b % 10)) % 10
            val lastSum = (lastMul + (c % 10)) % 10
            Triple("$a × $b + $c", ans, "(${a % 10}×${b % 10}) + ${c % 10} → ends in $lastSum")
        }
    }

    val trueLast = exact % 10
    val baseTen = exact - trueLast
    val fakeDigits = (0..9).filter { it != trueLast }.shuffled().take(3)
    val decoys = fakeDigits.map { d ->
        val jitterTen = listOf(-20, -10, 0, 10, 20).random()
        (baseTen + jitterTen + d).coerceAtLeast(100)
    }
    val options = (listOf(exact) + decoys).map(::formatComma).distinct().let { list ->
        if (list.size == 4) list.shuffled()
        else listOf(exact, exact + 2, exact - 3, exact + 7).map(::formatComma).shuffled()
    }
    return McqQuestion(
        id = id,
        topicBadge = "UNIT DIGIT",
        prompt = prompt,
        options = options,
        correctOption = formatComma(exact),
        trickNote = proof
    )
}

private fun genApproximationQuestion(id: Int): McqQuestion {
    return when (Random.nextInt(3)) {
        0 -> {
            // Clean exam percentage approximation where the clean rounded estimate IS the exact option!
            val pctBase = listOf(20, 25, 30, 40, 50, 60, 75).random()
            val pctJitter = listOf(-0.4, -0.2, 0.2, 0.3).random()
            val shownPct = String.format(Locale.US, "%.1f", pctBase + pctJitter)
            val wholeBase = listOf(200, 400, 600, 800, 1200).random()
            val shownWhole = wholeBase + listOf(-3, -2, 2, 3).random()
            val cleanEstimate = pctBase * wholeBase / 100
            val step = (cleanEstimate * 0.22).roundToInt().coerceAtLeast(25).let { (it / 5) * 5 }
            val candidates = listOf(
                cleanEstimate,
                (cleanEstimate - step).coerceAtLeast(10),
                cleanEstimate + step,
                cleanEstimate + step * 2
            ).distinct()
            val options = candidates.take(4).map(::formatComma).shuffled()
            McqQuestion(
                id = id,
                topicBadge = "APPROXIMATION",
                prompt = "$shownPct% of $shownWhole ≈ ?",
                options = options,
                correctOption = formatComma(cleanEstimate),
                trickNote = "Round: $pctBase% of $wholeBase = ${formatComma(cleanEstimate)}"
            )
        }
        1 -> {
            // Product approximation: e.g. 19.9 × 25.1 ≈ 500
            val a = listOf(15, 20, 25, 30, 40, 50).random()
            val b = listOf(12, 16, 18, 24, 32, 36).random()
            val aShown = String.format(Locale.US, "%.1f", a + listOf(-0.2, -0.1, 0.1, 0.2).random())
            val bShown = String.format(Locale.US, "%.1f", b + listOf(-0.2, -0.1, 0.1, 0.2).random())
            val cleanApprox = a * b
            val delta = (cleanApprox * 0.20).roundToInt().coerceAtLeast(30).let { (it / 10) * 10 }
            val options = listOf(cleanApprox, cleanApprox - delta, cleanApprox + delta, cleanApprox + delta * 2)
                .map(::formatComma)
                .shuffled()
            McqQuestion(
                id = id,
                topicBadge = "APPROXIMATION",
                prompt = "$aShown × $bShown ≈ ?",
                options = options,
                correctOption = formatComma(cleanApprox),
                trickNote = "Round: $a × $b = ${formatComma(cleanApprox)}"
            )
        }
        else -> {
            // Square root approximation: √624 ≈ 25
            val root = Random.nextInt(14, 34)
            val inside = root * root + listOf(-4, -2, -1, 1, 2, 4).random()
            val options = listOf(root, root - 4, root + 4, root + 8).map { it.toString() }.shuffled()
            McqQuestion(
                id = id,
                topicBadge = "ROOT APPROX",
                prompt = "√$inside ≈ ?",
                options = options,
                correctOption = root.toString(),
                trickNote = "${root}² = ${root * root} is closest to $inside"
            )
        }
    }
}

private fun genFractionCompareQuestion(id: Int): McqQuestion {
    val bank = listOf(
        Triple("1/3", 0.333, "33.3%"),
        Triple("3/8", 0.375, "37.5%"),
        Triple("2/5", 0.400, "40.0%"),
        Triple("4/9", 0.444, "44.4%"),
        Triple("1/2", 0.500, "50.0%"),
        Triple("4/7", 0.571, "57.1%"),
        Triple("5/8", 0.625, "62.5%"),
        Triple("2/3", 0.667, "66.7%"),
        Triple("3/4", 0.750, "75.0%"),
        Triple("4/5", 0.800, "80.0%"),
        Triple("5/6", 0.833, "83.3%"),
        Triple("7/8", 0.875, "87.5%")
    )
    val askLargest = Random.nextBoolean()
    // Ensure a clear >= 4.5% gap between the winning fraction and the runner-up so it's solvable in 2s
    var picked = bank.shuffled().take(4)
    for (attempt in 0 until 20) {
        val cand = bank.shuffled().take(4)
        val sorted = cand.sortedBy { it.second }
        val gap = if (askLargest) sorted[3].second - sorted[2].second else sorted[1].second - sorted[0].second
        if (gap >= 0.045) {
            picked = cand
            break
        }
    }
    val sorted = picked.sortedBy { it.second }
    val winner = if (askLargest) sorted.last() else sorted.first()
    val runnerUp = if (askLargest) sorted[2] else sorted[1]
    return McqQuestion(
        id = id,
        topicBadge = "FRACTIONS",
        prompt = if (askLargest) "Largest fraction?" else "Smallest fraction?",
        options = picked.map { it.first },
        correctOption = winner.first,
        trickNote = "${winner.first} (${winner.third}) vs ${runnerUp.first} (${runnerUp.third})"
    )
}

private fun genDivisibilityQuestion(id: Int): McqQuestion {
    val divisor = listOf(4, 8, 9, 11).random()
    val winner = when (divisor) {
        4 -> Random.nextInt(300, 2200) * 4
        8 -> Random.nextInt(150, 1100) * 8
        9 -> Random.nextInt(130, 990) * 9
        else -> Random.nextInt(110, 860) * 11
    }
    val decoys = buildList {
        while (size < 3) {
            val cand = Random.nextInt(1100, 9600)
            if (cand % divisor != 0 && cand !in this && cand != winner) add(cand)
        }
    }
    val digits = winner.toString().map { it.digitToInt() }
    val trick = when (divisor) {
        4 -> "Last 2 digits ${winner % 100} ÷ 4 = ${(winner % 100) / 4}"
        8 -> "Last 3 digits ${winner % 1000} ÷ 8 = ${(winner % 1000) / 8}"
        9 -> "Digit sum ${digits.joinToString("+")} = ${digits.sum()} (÷9)"
        else -> {
            val alt = digits.mapIndexed { i, d -> if (i % 2 == 0) d else -d }.sum()
            "Alternating sum = ${abs(alt)} (÷11)"
        }
    }
    return McqQuestion(
        id = id,
        topicBadge = "DIVISIBILITY",
        prompt = "Divisible by $divisor?",
        options = (listOf(winner) + decoys).map(::formatComma).shuffled(),
        correctOption = formatComma(winner),
        trickNote = trick
    )
}
