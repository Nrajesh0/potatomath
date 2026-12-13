package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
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
import com.example.data.local.UserProfileEntity
import com.example.data.model.Difficulty
import com.example.data.model.MissedQuestionReview
import com.example.data.model.OperationType
import com.example.viewmodel.RoundSave
import com.example.data.repository.OperationAttemptRecord
import com.example.domain.CustomDrillConfig
import com.example.domain.CustomDrillGenerator
import com.example.domain.CustomDrillSession
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.AutoPauseOnBackground
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.GamePauseOverlay
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PausePillButton
import com.example.ui.components.PipMood
import com.example.ui.components.ResultMetric
import com.example.ui.components.ResultRewardPill
import com.example.ui.components.SegmentedControl
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.util.ShareResultHelper
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class CustomLabStage { BUILDER, PLAYING, SUMMARY }

@Composable
fun CustomDrillLabScreen(
    profile: UserProfileEntity,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onRecordSession: (
        Difficulty, Int, Int, Int, Int, Int,
        List<OperationAttemptRecord>, List<MissedQuestionReview>, (RoundSave) -> Unit
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val drillSession = remember { CustomDrillSession() }

    var stage by remember { mutableStateOf(CustomLabStage.BUILDER) }
    var config by remember { mutableStateOf(CustomDrillGenerator.presets.first().config) }
    var activePresetId by remember { mutableStateOf(CustomDrillGenerator.presets.first().id) }

    // Live play state
    var runNonce by remember { mutableIntStateOf(0) }
    var remainingSec by remember { mutableIntStateOf(120) }
    var question by remember { mutableStateOf(drillSession.nextQuestion(config)) }
    val clock = remember { ActiveGameClock() }
    var questionStartMs by remember { mutableLongStateOf(0L) }
    var typedInput by remember { mutableStateOf("") }
    var score by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var wrongCount by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var maxCombo by remember { mutableIntStateOf(0) }
    var mascotNonce by remember { mutableIntStateOf(0) }
    var flashColor by remember { mutableStateOf<Color?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<RoundSave?>(null) }
    val attempts = remember(runNonce) { mutableListOf<OperationAttemptRecord>() }
    val missed = remember(runNonce) { mutableListOf<MissedQuestionReview>() }

    fun launchDrill() {
        runNonce++
        drillSession.reset()
        remainingSec = config.durationSeconds
        question = drillSession.nextQuestion(config)
        clock.reset()
        questionStartMs = 0L
        typedInput = ""
        score = 0
        correctCount = 0
        wrongCount = 0
        combo = 0
        maxCombo = 0
        mascotNonce = 0
        flashColor = null
        isPaused = false
        summary = null
        stage = CustomLabStage.PLAYING
    }

    BackHandler {
        when (stage) {
            CustomLabStage.BUILDER -> onBack()
            CustomLabStage.PLAYING -> isPaused = !isPaused
            CustomLabStage.SUMMARY -> stage = CustomLabStage.BUILDER
        }
    }

    AutoPauseOnBackground(enabled = stage == CustomLabStage.PLAYING && !isPaused) {
        isPaused = true
    }

    LaunchedEffect(stage, isPaused, runNonce) {
        clock.setPaused(isPaused)
        if (stage == CustomLabStage.PLAYING && !isPaused) {
            while (stage == CustomLabStage.PLAYING && !isPaused && remainingSec > 0) {
                remainingSec = (config.durationSeconds - clock.awaitNextSecond()).coerceAtLeast(0)
                if (remainingSec in 1..5) {
                    SoundEffectEngine.playCountdownTick(urgent = remainingSec <= 2)
                }
            }
            if (stage == CustomLabStage.PLAYING && !isPaused && remainingSec == 0) {
                if (score > 0) SoundEffectEngine.playVictory() else SoundEffectEngine.playWrong()
                val diffEstimate = when {
                    config.maxA >= 70 || config.allowNegatives -> Difficulty.HARD
                    config.maxA >= 25 -> Difficulty.MEDIUM
                    else -> Difficulty.EASY
                }
                stage = CustomLabStage.SUMMARY
                val completedRun = runNonce
                onRecordSession(
                    diffEstimate, config.durationSeconds, correctCount, wrongCount, score, maxCombo,
                    attempts.toList(), missed.toList()
                ) { res ->
                    if (completedRun == runNonce) summary = res
                }
            }
        }
    }

    LaunchedEffect(flashColor) {
        if (flashColor != null) {
            delay(200L)
            flashColor = null
        }
    }

    when (stage) {
        CustomLabStage.BUILDER -> {
            val previews = remember(config) { CustomDrillGenerator.generatePreview(config, 3) }
            val durations = listOf(30, 60, 120, 180, 300)

            AtmosphericScreenCanvas(
                modifier = modifier.testTag("custom_lab_screen"),
                auraColor = palette.emerald
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 18.dp, top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onBack()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("custom_lab_back_btn")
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
                                text = "CUSTOM BUILDER",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.emeraldDeep
                            )
                            Text(
                                text = "Custom Drill Lab",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = BricolageFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1-Tap Quant Presets
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "1-Tap Quant Presets",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    items(CustomDrillGenerator.presets, key = { it.id }) { preset ->
                                        val isSel = activePresetId == preset.id
                                        Surface(
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                activePresetId = preset.id
                                                config = preset.config
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isSel) palette.emeraldSoft else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                if (isSel) 1.6.dp else 1.dp,
                                                if (isSel) palette.emerald else palette.border
                                            ),
                                            modifier = Modifier.testTag("preset_${preset.id}")
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                                Text(
                                                    text = preset.name,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = if (isSel) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = preset.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Operations Multi-Select
                        item {
                            CleanCard(contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    text = "Operations",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CustomDrillGenerator.supportedOperations.forEach { op ->
                                        val selected = config.operations.contains(op)
                                        Surface(
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                activePresetId = "custom"
                                                val nextOps = if (selected && config.operations.size > 1) {
                                                    config.operations - op
                                                } else {
                                                    config.operations + op
                                                }
                                                config = config.copy(title = "Custom Drill", operations = nextOps)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) palette.emerald else palette.subtleSurface,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .testTag("custom_op_${op.name.lowercase()}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = op.symbol,
                                                    color = if (selected) palette.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Operand A & B Range Sliders + Negatives Toggle
                        item {
                            CleanCard(contentPadding = PaddingValues(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Operand A Range",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${config.minA} .. ${config.maxA}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = palette.emeraldDeep
                                    )
                                }
                                RangeSlider(
                                    value = config.minA.toFloat()..config.maxA.toFloat(),
                                    onValueChange = { r ->
                                        activePresetId = "custom"
                                        val lo = r.start.roundToInt().coerceIn(1, 149)
                                        val hi = r.endInclusive.roundToInt().coerceIn(lo + 1, 150)
                                        config = config.copy(title = "Custom Drill", minA = lo, maxA = hi)
                                    },
                                    valueRange = 1f..150f,
                                    modifier = Modifier.testTag("slider_range_a")
                                )

                                Spacer(Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Operand B Range",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${config.minB} .. ${config.maxB}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = palette.skyDeep
                                    )
                                }
                                RangeSlider(
                                    value = config.minB.toFloat()..config.maxB.toFloat(),
                                    onValueChange = { r ->
                                        activePresetId = "custom"
                                        val lo = r.start.roundToInt().coerceIn(1, 399)
                                        val hi = r.endInclusive.roundToInt().coerceIn(lo + 1, 400)
                                        config = config.copy(title = "Custom Drill", minB = lo, maxB = hi)
                                    },
                                    valueRange = 1f..400f,
                                    modifier = Modifier.testTag("slider_range_b")
                                )

                                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Allow Negative Answers",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Adds ± key to numpad",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = config.allowNegatives,
                                        onCheckedChange = { enabled ->
                                            SoundEffectEngine.playTap()
                                            activePresetId = "custom"
                                            config = config.copy(title = "Custom Drill", allowNegatives = enabled)
                                        },
                                        modifier = Modifier.testTag("custom_allow_negatives_switch")
                                    )
                                }
                            }
                        }

                        // Duration Selector + Live 3-Equation Preview Strip
                        item {
                            CleanCard(contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    text = "Duration",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(8.dp))
                                SegmentedControl(
                                    options = durations,
                                    selected = config.durationSeconds,
                                    labelFor = { if (it < 60) "${it}s" else "${it / 60}m" },
                                    tagFor = { "custom_dur_$it" },
                                    onSelect = { sec ->
                                        SoundEffectEngine.playTap()
                                        config = config.copy(durationSeconds = sec)
                                    }
                                )

                                Spacer(Modifier.height(14.dp))

                                Text(
                                    text = "LIVE SAMPLE PREVIEW",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!config.hasValidRanges) {
                                        Text("No whole-number percentage fits. Widen either range or turn off %.",
                                            color = palette.coralDeep)
                                    }
                                    previews.forEach { sample ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.subtleSurface,
                                            border = BorderStroke(1.dp, palette.border),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = sample,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.ExtraBold
                                                ),
                                                color = palette.emeraldDeep,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Launch CTA
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        ChunkyButton(
                            text = "Start ${config.title}",
                            enabled = config.hasValidRanges,
                            leadingIcon = Icons.Rounded.PlayArrow,
                            onClick = {
                                SoundEffectEngine.playTap()
                                launchDrill()
                            },
                            testTag = "start_custom_drill_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        CustomLabStage.PLAYING -> {
            val stageBorder by animateColorAsState(
                targetValue = flashColor ?: palette.border,
                animationSpec = tween(150),
                label = "custom_stage_border"
            )

            fun submitAnswer(candidate: String) {
                if (isPaused || remainingSec == 0) return
                val parsed = candidate.toIntOrNull() ?: return
                val now = clock.elapsedMs()
                val elapsedMs = (now - questionStartMs).coerceIn(150L, 15_000L)
                if (parsed == question.correctAnswer) {
                    attempts.add(OperationAttemptRecord(question.operation, true, elapsedMs))
                    correctCount++
                    combo++
                    maxCombo = maxOf(maxCombo, combo)
                    val mult = if (combo >= 8) 3 else if (combo >= 4) 2 else 1
                    score += 18 * mult
                    flashColor = palette.success
                    mascotNonce++
                    if (combo == 4 || combo == 8) SoundEffectEngine.playFever() else SoundEffectEngine.playCorrect(combo)
                    if (profile.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    typedInput = ""
                    question = drillSession.nextQuestion(config)
                    questionStartMs = clock.elapsedMs()
                } else {
                    attempts.add(OperationAttemptRecord(question.operation, false, elapsedMs))
                    if (missed.none { it.expression == question.expression }) {
                        missed.add(
                            MissedQuestionReview(
                                expression = question.expression,
                                correctAnswer = question.correctAnswer,
                                userAnswer = candidate,
                                hint = question.shortcutHint,
                                operation = question.operation
                            )
                        )
                    }
                    questionStartMs = now
                    wrongCount++
                    combo = 0
                    flashColor = palette.coral
                    SoundEffectEngine.playWrong()
                    typedInput = ""
                }
            }

            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .testTag("custom_lab_playing")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .align(Alignment.Center)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // HUD Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PausePillButton(onClick = { isPaused = true })

                        val mins = remainingSec / 60
                        val secs = remainingSec % 60
                        val urgent = remainingSec <= 10
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (urgent) palette.coralSoft else palette.subtleSurface,
                            border = BorderStroke(1.dp, if (urgent) palette.coral else palette.border)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%d:%02d", mins, secs),
                                color = if (urgent) palette.coralDeep else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Surface(shape = RoundedCornerShape(12.dp), color = palette.emeraldSoft) {
                            Text(
                                text = "$score pts",
                                color = palette.emeraldDeep,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Center Equation Card
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MascotAvatar2D(
                            mascotId = profile.equippedMascotId,
                            mood = when {
                                flashColor == palette.coral -> PipMood.OOPS
                                combo >= 5 -> PipMood.FEVER
                                else -> PipMood.FOCUSED
                            },
                            hatId = profile.equippedHatId,
                            colorId = profile.equippedColorId,
                            fxId = profile.equippedFxId,
                            size = 76.dp,
                            reactionNonce = mascotNonce
                        )

                        CleanCard(
                            borderColor = stageBorder,
                            cornerRadius = 28.dp,
                            contentPadding = PaddingValues(vertical = 24.dp, horizontal = 18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (combo >= 3) {
                                        Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.amber, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${combo}× STREAK",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = palette.amberDeep
                                        )
                                    } else {
                                        Text(
                                            text = "${config.title.uppercase()} · $correctCount SOLVED",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.7.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = question.expression,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (config.allowNegatives) {
                                        Surface(
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                typedInput = if (typedInput.startsWith("-")) {
                                                    typedInput.removePrefix("-")
                                                } else {
                                                    "-$typedInput"
                                                }
                                                if (profile.autoSubmitEnabled && typedInput == question.correctAnswer.toString()) {
                                                    submitAnswer(typedInput)
                                                }
                                            },
                                            shape = RoundedCornerShape(13.dp),
                                            color = palette.skySoft,
                                            border = BorderStroke(1.dp, palette.sky.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("custom_sign_toggle_btn")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "±",
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.ExtraBold
                                                    ),
                                                    color = palette.skyDeep
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.subtleSurface,
                                        border = BorderStroke(1.2.dp, palette.emerald.copy(alpha = 0.45f)),
                                        modifier = Modifier.width(156.dp)
                                    ) {
                                        Text(
                                            text = typedInput.ifEmpty { "?" },
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = if (typedInput.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else palette.emeraldDeep,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CleanSpeedNumpad(
                        onDigit = { d ->
                            if (typedInput.length < 7) {
                                SoundEffectEngine.playTap()
                                val next = typedInput + d
                                typedInput = next
                                if (profile.autoSubmitEnabled) {
                                    val targetStr = question.correctAnswer.toString()
                                    val needSignFirst = question.correctAnswer < 0 && !next.startsWith("-")
                                    if (next == targetStr) {
                                        submitAnswer(next)
                                    } else if (!needSignFirst && next.length >= targetStr.length) {
                                        submitAnswer(next)
                                    } else if (needSignFirst && next.length >= targetStr.length) {
                                        // User typed full digits without minus on a negative answer
                                        submitAnswer(next)
                                    }
                                }
                            }
                        },
                        onBackspace = {
                            if (typedInput.isNotEmpty()) {
                                SoundEffectEngine.playTap()
                                typedInput = typedInput.dropLast(1)
                            }
                        },
                        onClear = {
                            SoundEffectEngine.playTap()
                            typedInput = ""
                        },
                        onSubmit = { submitAnswer(typedInput) },
                        autoSubmitEnabled = profile.autoSubmitEnabled,
                        hapticsEnabled = profile.hapticsEnabled
                    )
                }

                GamePauseOverlay(
                    visible = isPaused,
                    gameTitle = config.title,
                    score = score,
                    highScore = score,
                    mascotId = profile.equippedMascotId,
                    hatId = profile.equippedHatId,
                    colorId = profile.equippedColorId,
                    fxId = profile.equippedFxId,
                    soundEnabled = profile.soundEnabled,
                    hapticsEnabled = profile.hapticsEnabled,
                    onToggleSound = onToggleSound,
                    onToggleHaptics = onToggleHaptics,
                    onResume = { isPaused = false },
                    onRestart = { launchDrill() },
                    onQuit = { stage = CustomLabStage.BUILDER }
                )
            }
        }

        CustomLabStage.SUMMARY -> {
            val saved = summary
            if (saved !is RoundSave.Saved) {
                RoundSaveStatus(saved) { stage = CustomLabStage.BUILDER }
                return
            }
            val total = (correctCount + wrongCount).coerceAtLeast(1)
            val accuracy = ((correctCount * 100f) / total).roundToInt()
            val qpm = (correctCount * 60.0) / config.durationSeconds.coerceAtLeast(1)
            var mistakesExpanded by remember(runNonce) { mutableStateOf(false) }

            val rewards = buildList {
                saved.result.let { s ->
                    if (s.xpEarned > 0) add(ResultRewardPill("+${s.xpEarned}", Icons.Rounded.Bolt, palette.sky))
                    if (s.coinsEarned > 0) add(ResultRewardPill("+${s.coinsEarned}", Icons.Rounded.MonetizationOn, palette.amber))
                }
            }

            UnifiedResultSummaryScaffold(
                kicker = "CUSTOM DRILL LAB",
                headline = "${config.title} Done",
                heroGlow = if (correctCount > 0) palette.emerald else palette.coral,
                heroValue = "$score",
                heroValueLabel = "SCORE",
                rewards = rewards,
                leadingBadge = {
                    MascotAvatar2D(
                        mascotId = profile.equippedMascotId,
                        mood = if (correctCount > 0) PipMood.VICTORY else PipMood.IDLE,
                        hatId = profile.equippedHatId,
                        colorId = profile.equippedColorId,
                        fxId = profile.equippedFxId,
                        size = 54.dp
                    )
                },
                metrics = listOf(
                    ResultMetric("SPEED", String.format(Locale.US, "%.1f QPM", qpm)),
                    ResultMetric("ACC", "$accuracy%"),
                    ResultMetric("SOLVED", "$correctCount")
                ),
                supportingContent = if (missed.isNotEmpty()) {
                    {
                        CleanCard(
                            onClick = {
                                SoundEffectEngine.playTap()
                                mistakesExpanded = !mistakesExpanded
                            },
                            borderColor = palette.coral.copy(alpha = 0.28f),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Lightbulb, null, tint = palette.amber, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Review ${missed.size} Mistake${if (missed.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = if (mistakesExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (mistakesExpanded) "Collapse mistakes" else "Expand mistakes",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AnimatedVisibility(
                                visible = mistakesExpanded,
                                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                                exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                            ) {
                                Column(
                                    modifier = Modifier.padding(top = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    missed.take(5).forEachIndexed { i, item ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "${item.expression} = ${item.correctAnswer}",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (item.hint.isNotBlank()) {
                                                Text(
                                                    text = item.hint,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (i < missed.take(5).lastIndex) {
                                            HorizontalDivider(color = palette.border)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else null,
                primaryActionLabel = "Run Again",
                primaryActionIcon = Icons.Rounded.Refresh,
                primaryActionColor = palette.emerald,
                primaryActionContentColor = palette.onAccent,
                primaryActionTag = "custom_summary_again",
                onPrimaryAction = { launchDrill() },
                secondaryActionLabel = "Edit",
                secondaryActionTag = "custom_summary_edit",
                onSecondaryAction = { stage = CustomLabStage.BUILDER },
                onShare = {
                    ShareResultHelper.shareScoreCard(
                        context = context,
                        modeLabel = config.title,
                        score = score,
                        accuracyPercent = accuracy,
                        solvedCount = correctCount,
                        qpm = qpm,
                        maxCombo = maxCombo
                    )
                },
                shareTag = "custom_summary_share",
                showConfetti = correctCount > 0,
                confettiKey = score + 1,
                modifier = modifier
            )
        }
    }
}
