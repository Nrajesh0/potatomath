package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Verified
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
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.ResultMetric
import com.example.ui.components.SegmentedControl
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay

private enum class MistakeFilter(val label: String) {
    ACTIVE("To Fix"),
    MASTERED("Mastered")
}

private enum class MistakeScreenMode { LIST, DRILL, DONE }

@Composable
fun MistakeNotebookScreen(
    profile: UserProfileEntity,
    mistakes: List<MistakeRecordEntity>,
    onRecordRedemption: (expression: String, isCorrect: Boolean, onSaved: (Boolean) -> Unit) -> Unit,
    onDeleteMistake: (expression: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var filter by remember { mutableStateOf(MistakeFilter.ACTIVE) }
    var screenMode by remember { mutableStateOf(MistakeScreenMode.LIST) }

    val activeMistakes = remember(mistakes) { mistakes.filter { !it.mastered } }
    val masteredMistakes = remember(mistakes) { mistakes.filter { it.mastered } }

    // Drill state
    var drillQueue by remember { mutableStateOf<List<MistakeRecordEntity>>(emptyList()) }
    var drillIdx by remember { mutableIntStateOf(0) }
    var typedInput by remember { mutableStateOf("") }
    var feedbackCorrect by remember { mutableStateOf<Boolean?>(null) }
    var saving by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var clearedInRun by remember { mutableIntStateOf(0) }
    var correctInRun by remember { mutableIntStateOf(0) }

    BackHandler {
        if (screenMode != MistakeScreenMode.LIST) {
            screenMode = MistakeScreenMode.LIST
        } else {
            onBack()
        }
    }

    fun startRedemptionDrill() {
        val batch = activeMistakes.take(10).shuffled()
        if (batch.isEmpty()) return
        generation++
        saving = false
        drillQueue = batch
        drillIdx = 0
        typedInput = ""
        feedbackCorrect = null
        clearedInRun = 0
        correctInRun = 0
        screenMode = MistakeScreenMode.DRILL
        SoundEffectEngine.playSprintStart()
    }

    fun evaluateAttempt(record: MistakeRecordEntity, isCorrect: Boolean) {
        if (saving || feedbackCorrect != null || drillQueue.getOrNull(drillIdx) != record) return
        val run = generation
        saving = true
        feedbackCorrect = isCorrect
        if (isCorrect) {
            correctInRun++
            SoundEffectEngine.playCorrect(correctInRun)
        } else {
            SoundEffectEngine.playWrong()
        }
        onRecordRedemption(record.expression, isCorrect) { mastered ->
            if (run == generation) {
                if (mastered) clearedInRun++
                saving = false
            }
        }
    }

    LaunchedEffect(screenMode, feedbackCorrect, drillIdx, saving) {
        if (saving) return@LaunchedEffect
        if (screenMode != MistakeScreenMode.DRILL) return@LaunchedEffect
        val fb = feedbackCorrect ?: return@LaunchedEffect
        delay(if (fb) 520L else 1350L)
        if (drillIdx + 1 < drillQueue.size) {
            drillIdx++
            typedInput = ""
            feedbackCorrect = null
        } else {
            SoundEffectEngine.playVictory()
            screenMode = MistakeScreenMode.DONE
        }
    }

    if (screenMode == MistakeScreenMode.DONE) {
        val acc = if (drillQueue.isNotEmpty()) ((correctInRun * 100) / drillQueue.size) else 0
        UnifiedResultSummaryScaffold(
            kicker = "REDEMPTION DRILL",
            headline = if (clearedInRun > 0) "Weak Spots Cleared!" else "Drill Complete",
            heroGlow = if (correctInRun > 0) palette.success else palette.coral,
            heroValue = "$correctInRun/${drillQueue.size}",
            heroValueLabel = "SOLVED",
            leadingBadge = {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(30.dp)
                )
            },
            metrics = listOf(
                ResultMetric("ACC", "$acc%"),
                ResultMetric("MASTERED", "$clearedInRun"),
                ResultMetric("LEFT", "${activeMistakes.size}")
            ),
            primaryActionLabel = if (activeMistakes.isNotEmpty()) "Drill Again" else "Done",
            primaryActionIcon = if (activeMistakes.isNotEmpty()) Icons.Rounded.PlayArrow else Icons.Rounded.CheckCircle,
            primaryActionColor = palette.emerald,
            primaryActionContentColor = palette.onAccent,
            onPrimaryAction = {
                if (activeMistakes.isNotEmpty()) startRedemptionDrill()
                else screenMode = MistakeScreenMode.LIST
            },
            secondaryActionLabel = "Notebook",
            onSecondaryAction = { screenMode = MistakeScreenMode.LIST },
            showConfetti = clearedInRun > 0 || acc >= 75,
            confettiKey = correctInRun + clearedInRun + 1,
            modifier = modifier
        )
        return
    }

    AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.coral) {
        when (screenMode) {
            MistakeScreenMode.LIST -> {
                val visibleList = if (filter == MistakeFilter.ACTIVE) activeMistakes else masteredMistakes
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .testTag("mistake_notebook_screen"),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onBack()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("mistake_notebook_back")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Column {
                                Text(
                                    text = "REDEMPTION QUEUE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = palette.coralDeep
                                )
                                Text(
                                    text = "Mistake Notebook",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }

                    // Obsidian Hero
                    item {
                        ObsidianHeroCard(
                            glowColor = if (activeMistakes.isEmpty()) palette.success else palette.coral,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (activeMistakes.isEmpty()) "CLEAN SLATE" else "ACTIVE WEAK SPOTS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = if (activeMistakes.isEmpty()) palette.success else palette.coral
                                    )
                                    Text(
                                        text = "${activeMistakes.size} to fix",
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontSize = 36.sp
                                        ),
                                        color = palette.heroInk
                                    )
                                    Text(
                                        text = "${masteredMistakes.size} redeemed · Solve any mistake 2× to master (+${GameCatalog.MISTAKE_MASTERY_COINS}c first time)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.heroMutedInk
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            ChunkyButton(
                                text = if (activeMistakes.isEmpty()) "All Caught Up" else "Start Redemption Drill",
                                leadingIcon = if (activeMistakes.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
                                containerColor = if (activeMistakes.isEmpty()) palette.heroSurfaceElevated else palette.heroAccent,
                                contentColor = if (activeMistakes.isEmpty()) palette.heroInk else palette.onHeroAccent,
                                enabled = activeMistakes.isNotEmpty(),
                                onClick = ::startRedemptionDrill,
                                testTag = "start_redemption_drill_btn",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Filter Switcher
                    item {
                        SegmentedControl(
                            options = MistakeFilter.entries,
                            selected = filter,
                            labelFor = {
                                if (it == MistakeFilter.ACTIVE) "${it.label} (${activeMistakes.size})"
                                else "${it.label} (${masteredMistakes.size})"
                            },
                            tagFor = { "mistake_filter_${it.name.lowercase()}" },
                            onSelect = {
                                SoundEffectEngine.playTap()
                                filter = it
                            }
                        )
                    }

                    if (visibleList.isEmpty()) {
                        item {
                            CleanCard(contentPadding = PaddingValues(24.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = palette.success,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = if (filter == MistakeFilter.ACTIVE) {
                                            "Zero unfixed mistakes!"
                                        } else {
                                            "No redeemed mistakes yet"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Any problem you miss during Sprints, Quests, or Duels is saved here automatically so you can turn it into instant recall.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(visibleList, key = { it.expression }) { item ->
                            CleanCard(contentPadding = PaddingValues(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "${item.expression} = ${item.correctAnswer}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (item.mastered) palette.successDeep else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (item.lastWrongAnswer.isNotBlank() && !item.mastered) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = palette.coralSoft
                                                ) {
                                                    Text(
                                                        text = "Typed ${item.lastWrongAnswer}",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = JetBrainsMonoFontFamily
                                                        ),
                                                        color = palette.coralDeep,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (item.hint.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Lightbulb,
                                                    contentDescription = null,
                                                    tint = if (palette.isDark) palette.amber else palette.amberDeep,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = item.hint,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        // 2-dot redemption indicator
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            repeat(2) { dot ->
                                                val filled = item.mastered || dot < item.redemptionStreak
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (filled) palette.success else palette.border
                                                        )
                                                )
                                            }
                                            Text(
                                                text = if (item.mastered) "Mastered" else "${item.redemptionStreak}/2 clears · Missed ${item.missCount}×",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            onDeleteMistake(item.expression)
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove mistake",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            MistakeScreenMode.DRILL -> {
                val item = drillQueue.getOrNull(drillIdx)
                if (item != null) {
                    val targetStr = item.correctAnswer.toString()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 580.dp)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    screenMode = MistakeScreenMode.LIST
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Exit drill")
                            }
                            LinearProgressIndicator(
                                progress = { (drillIdx + 1).toFloat() / drillQueue.size.coerceAtLeast(1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = palette.coral,
                                trackColor = palette.subtleSurface,
                                strokeCap = StrokeCap.Round,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                            Text(
                                text = "${drillIdx + 1}/${drillQueue.size}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        ObsidianHeroCard(
                            glowColor = when (feedbackCorrect) {
                                true -> palette.success
                                false -> palette.coral
                                null -> palette.amber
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
                                    text = "REDEMPTION · ${item.redemptionStreak}/2 CLEARS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.9.sp
                                    ),
                                    color = palette.amber
                                )
                                Spacer(Modifier.height(16.dp))
                                AnimatedContent(
                                    targetState = item.expression,
                                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                                    label = "mistake_expr"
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
                                    Spacer(Modifier.height(14.dp))
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.heroSurfaceElevated
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Answer: ${item.correctAnswer}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = palette.amber
                                            )
                                            if (item.hint.isNotBlank()) {
                                                Text(
                                                    text = item.hint,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.heroMutedInk,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        CleanSpeedNumpad(
                            onToggleSign = if (targetStr.startsWith("-")) ({
                                if (feedbackCorrect == null) {
                                    typedInput = if (typedInput.startsWith("-")) typedInput.drop(1) else "-$typedInput"
                                    if (profile.autoSubmitEnabled && typedInput == targetStr) evaluateAttempt(item, true)
                                }
                            }) else null,
                            onDigit = { d ->
                                if (feedbackCorrect != null || typedInput.length >= 6) return@CleanSpeedNumpad
                                val next = typedInput + d
                                typedInput = next
                                if (profile.autoSubmitEnabled) {
                                    if (next == targetStr) {
                                        evaluateAttempt(item, true)
                                    } else if (next.length >= targetStr.length) {
                                        evaluateAttempt(item, false)
                                    }
                                }
                            },
                            onBackspace = {
                                if (feedbackCorrect == null && typedInput.isNotEmpty()) {
                                    typedInput = typedInput.dropLast(1)
                                }
                            },
                            onClear = { if (feedbackCorrect == null) typedInput = "" },
                            onSubmit = {
                                if (feedbackCorrect == null && typedInput.toIntOrNull() != null) {
                                    evaluateAttempt(item, typedInput.toIntOrNull() == item.correctAnswer)
                                }
                            },
                            autoSubmitEnabled = profile.autoSubmitEnabled,
                            hapticsEnabled = profile.hapticsEnabled
                        )
                    }
                }
            }

            MistakeScreenMode.DONE -> Unit
        }
    }
}
