package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.util.ShareResultHelper
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.SoundEffectEngine
import com.example.data.local.QuestProgressEntity
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.QuestCampaignCatalog
import com.example.data.model.QuestNode
import com.example.data.model.QuestTipKind
import com.example.data.model.SessionSummaryResult
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ThemeAtmosphereBackdrop
import com.example.ui.components.AutoPauseOnBackground
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.GamePauseOverlay
import com.example.ui.components.HighScorePill
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.ResultMetric
import com.example.ui.components.ResultRewardPill
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.components.PausePillButton
import com.example.ui.components.PipMood
import com.example.ui.components.QuestStageBriefingSheet
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.AppThemeAtmosphere
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.viewmodel.FeedbackFlash
import com.example.viewmodel.GameSessionUiState
import com.example.viewmodel.GameSessionViewModel
import com.example.viewmodel.RankedRunStatus
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GamePlayScreen(
    leagueSummary: (@Composable () -> Unit)? = null,
    viewModel: GameSessionViewModel,
    highScore: Int,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    equippedMascotId: String,
    equippedHatId: String,
    equippedColorId: String,
    equippedFxId: String,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onExit: () -> Unit,
    onPlayAgain: () -> Unit,
    onNextQuestStage: ((QuestNode) -> Unit)? = null,
    personalBestQpm: Double = 0.0,
    onOpenMistakeNotebook: (() -> Unit)? = null,
    onQuestCleared: (String) -> Unit = {},
    questProgress: Map<String, QuestProgressEntity> = emptyMap()
) {
    val liveState = viewModel.uiState.collectAsStateWithLifecycle()
    // Only the HUD and personal-best pacer display clock values.
    val state by remember(liveState) {
        androidx.compose.runtime.derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy<GameSessionUiState>()) {
            liveState.value.copy(remainingSeconds = 0, elapsedSeconds = 0)
        }
    }
    val palette = LocalNumSparkPalette.current
    var mascotTrickNonce by remember { mutableIntStateOf(0) }

    var confirmRankedPause by remember { mutableStateOf(false) }
    fun requestPause() {
        if (state.rankedStatus == RankedRunStatus.RANKED) confirmRankedPause = true
        else viewModel.setPaused(true)
    }
    if (confirmRankedPause && !state.isFinished && state.rankedStatus == RankedRunStatus.RANKED) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmRankedPause = false },
            title = { Text("Switch to practice?") },
            text = { Text("Pausing ends your ranked attempt. You can finish as practice. The timer is still running.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmRankedPause = false
                    viewModel.setPaused(true)
                }) { Text("Pause as practice") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmRankedPause = false }) { Text("Keep playing") }
            }
        )
    }
    BackHandler(enabled = !confirmRankedPause || state.isFinished || state.rankedStatus != RankedRunStatus.RANKED) {
        if (state.isFinished && state.summary == null) return@BackHandler
        if (state.isFinished || state.rankedStatus == RankedRunStatus.CONNECTING) {
            onExit()
        } else {
            val nextPause = !state.isPaused
            if (nextPause) SoundEffectEngine.playPause() else SoundEffectEngine.playResume()
            if (nextPause) requestPause() else viewModel.setPaused(false)
        }
    }

    AutoPauseOnBackground(enabled = !state.isFinished && !state.isPaused) {
        viewModel.setPaused(true)
    }

    if (state.saveFailed) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text("Couldn’t save this round") },
            text = { Text("Your results and rewards haven’t been saved. Check your phone’s storage and try again before leaving.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = viewModel::retrySave) { Text("Try again") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = onExit) { Text("Leave without saving") }
            }
        )
        return
    }
    if (state.rankedStatus == RankedRunStatus.CONNECTING || state.isFinished && state.summary == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(if (state.isFinished) "Saving results…" else "Loading ranked sprint…")
        }
        return
    }
    val summary = state.summary
    LaunchedEffect(summary?.questNodeId, summary?.questCleared) {
        if (summary != null && summary.mode == GameMode.QUEST && summary.questCleared && summary.questNodeId != null) {
            onQuestCleared(summary.questNodeId)
        }
    }
    if (state.isFinished && summary != null) {
        SessionSummaryView(
            leagueSummary = leagueSummary,
            summary = summary,
            rankedStatus = state.rankedStatus,
            equippedMascotId = equippedMascotId,
            equippedHatId = equippedHatId,
            equippedColorId = equippedColorId,
            equippedFxId = equippedFxId,
            questProgress = questProgress,
            onPlayAgain = onPlayAgain,
            onNextQuestStage = onNextQuestStage,
            onOpenMistakeNotebook = onOpenMistakeNotebook,
            onDone = onExit
        )
        return
    }

    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(state.feedbackNonce) {
        if (state.feedbackFlash == FeedbackFlash.WRONG || state.feedbackFlash == FeedbackFlash.RETRY) {
            shakeX.snapTo(0f)
            val pattern = if (state.feedbackFlash == FeedbackFlash.RETRY) {
                listOf(-9f, 9f, -5f, 5f, 0f)
            } else {
                listOf(-13f, 13f, -9f, 9f, -4f, 0f)
            }
            for (dx in pattern) {
                shakeX.animateTo(dx, tween(32))
            }
        }
    }

    val stageBorder by animateColorAsState(
        targetValue = when {
            state.feedbackFlash == FeedbackFlash.WRONG -> palette.coral
            state.feedbackFlash == FeedbackFlash.RETRY -> palette.amber
            state.isFeverMode -> palette.amber.copy(alpha = 0.72f)
            state.feedbackFlash == FeedbackFlash.CORRECT -> palette.success.copy(alpha = 0.72f)
            else -> palette.border
        },
        animationSpec = tween(180),
        label = "stage_border"
    )

    val ambientGlowColor = animateColorAsState(
        targetValue = when {
            state.feedbackFlash == FeedbackFlash.WRONG -> palette.coral.copy(alpha = if (palette.isDark) 0.16f else 0.08f)
            state.feedbackFlash == FeedbackFlash.RETRY -> palette.amber.copy(alpha = if (palette.isDark) 0.15f else 0.08f)
            state.isFeverMode -> palette.amber.copy(alpha = if (palette.isDark) 0.18f else 0.10f)
            state.feedbackFlash == FeedbackFlash.CORRECT -> palette.success.copy(alpha = if (palette.isDark) 0.16f else 0.09f)
            else -> palette.emerald.copy(alpha = if (palette.isDark) 0.12f else 0.05f)
        },
        animationSpec = tween(280),
        label = "ambient_glow"
    )

    val underlineColor by animateColorAsState(
        targetValue = when {
            state.feedbackFlash == FeedbackFlash.WRONG -> palette.coral
            state.feedbackFlash == FeedbackFlash.RETRY -> palette.amber
            state.typedInput.isNotEmpty() -> palette.emerald
            else -> palette.border
        },
        animationSpec = tween(150),
        label = "underline_col"
    )

    val mascotMood = when {
        state.feedbackFlash == FeedbackFlash.WRONG -> PipMood.OOPS
        state.feedbackFlash == FeedbackFlash.RETRY -> PipMood.OOPS
        state.isFeverMode -> PipMood.FEVER
        state.feedbackFlash == FeedbackFlash.CORRECT -> PipMood.CHEER
        state.mode == GameMode.BOT_DUEL -> PipMood.FOCUSED
        else -> PipMood.IDLE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (palette.atmosphere != AppThemeAtmosphere.NONE) {
            ThemeAtmosphereBackdrop(atmosphere = palette.atmosphere)
        }
        // Radial ambient focus backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .align(Alignment.TopCenter)
                .drawBehind {
                    drawRect(Brush.verticalGradient(listOf(ambientGlowColor.value, Color.Transparent)))
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Sleek Minimal Focus HUD with Pause & High Score
            MinimalGameTopBar(
                liveState = liveState,
                highScore = highScore,
                onPause = { requestPause() },
                onToggleAutoSubmit = viewModel::toggleAutoSubmitInSession
            )

            Spacer(Modifier.height(8.dp))

            // 2. Razor-clean Progress / Bot Tug-of-War / PB Ghost Pacer Strip
            MinimalModeStrip(liveState = liveState, survivalProgress = viewModel.survivalProgress, personalBestQpm = personalBestQpm)

            Spacer(Modifier.height(12.dp))

            // 3. Clean Elevated Focus Stage Card
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { translationX = shakeX.value * density },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(if (state.isFeverMode) 1.5.dp else 1.dp, stageBorder),
                shadowElevation = if (palette.isDark) 0.dp else 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Stage Top Strip: Operation Tag · 3-Try Dots · Score + Streak
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.subtleSurface
                            ) {
                                Text(
                                    text = state.currentQuestion.tag,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (state.rankedStatus == RankedRunStatus.RANKED || state.rankedStatus == RankedRunStatus.SUBMISSION_FAILED) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (state.rankedStatus == RankedRunStatus.RANKED) palette.emeraldSoft else palette.subtleSurface
                                ) {
                                    Text(
                                        text = if (state.rankedStatus == RankedRunStatus.RANKED) "Ranked" else "Practice",
                                        color = if (state.rankedStatus == RankedRunStatus.RANKED) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (state.currentQuestion.isReview) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.amberSoft
                                ) {
                                    Text(
                                        text = "Review",
                                        color = palette.amberDeep,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // 3-Chance Visual Try Dots
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.testTag("tries_indicator")
                        ) {
                            repeat(3) { idx ->
                                val active = idx < state.triesRemaining
                                val dotScale = animateFloatAsState(
                                    targetValue = if (active) 1f else 0.7f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "try_dot_$idx"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .graphicsLayer { scaleX = dotScale.value; scaleY = dotScale.value }
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                active && state.triesRemaining == 1 -> palette.coral
                                                active && state.triesRemaining == 2 -> palette.amber
                                                active -> palette.emerald
                                                else -> palette.border
                                            }
                                        )
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.currentCombo >= 3) {
                                Surface(shape = RoundedCornerShape(10.dp), color = palette.amberSoft) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = palette.amber,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "${state.currentCombo}×",
                                            color = palette.amberDeep,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = palette.emeraldSoft) {
                                Text(
                                    text = "${state.score}",
                                    color = palette.emeraldDeep,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Centerpiece: Crisp Equation + Modern Inline Glowing Answer Slot
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedContent(
                            targetState = state.currentQuestion,
                            transitionSpec = {
                                (slideInVertically(tween(140)) { it / 3 } + fadeIn(tween(120)))
                                    .togetherWith(slideOutVertically(tween(100)) { -it / 3 } + fadeOut(tween(80)))
                            },
                            label = "eq_swap"
                        ) { q ->
                            Text(
                                text = q.expression,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = if (q.expression.length >= 10) 38.sp else 48.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-1.2).sp
                                ),
                                modifier = Modifier.testTag("equation_text")
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        // Sleek Inline Modern Answer Field (No clunky old box!)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(200.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("answer_display")
                            ) {
                                if (state.typedInput.isNotEmpty()) {
                                    Text(
                                        text = state.typedInput,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 36.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.5.sp
                                        )
                                    )
                                }
                                // Isolated pulsing focus caret (zero parent recompositions!)
                                PulsingAnswerCaret(
                                    color = underlineColor,
                                    modifier = Modifier.padding(start = if (state.typedInput.isEmpty()) 0.dp else 3.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(underlineColor)
                            )
                        }
                    }

                    // Bottom Coach Bar inside Stage: Active Animated Mascot + Live Reaction + Points Delta
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        MascotAvatar2D(
                            mascotId = equippedMascotId,
                            mood = mascotMood,
                            hatId = equippedHatId,
                            colorId = equippedColorId,
                            fxId = equippedFxId,
                            size = 54.dp,
                            reactionNonce = state.feedbackNonce,
                            trickNonce = mascotTrickNonce,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                mascotTrickNonce++
                                SoundEffectEngine.playMascotJoy(mascotTrickNonce, equippedMascotId)
                            }
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val statusMsg = state.tierUpBannerText
                                ?: state.lastCorrectionText
                                ?: state.pipReactionLine
                            val statusColor = when {
                                state.tierUpBannerText != null -> palette.amberDeep
                                state.feedbackFlash == FeedbackFlash.RETRY -> palette.amberDeep
                                state.lastCorrectionText != null -> palette.coral
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = statusMsg,
                                    color = statusColor,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1
                                )
                                state.lastPointsText?.let { pts ->
                                    Surface(shape = RoundedCornerShape(8.dp), color = palette.emeraldSoft) {
                                        Text(
                                            text = pts,
                                            color = palette.emeraldDeep,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Numpad
            CleanSpeedNumpad(
                onDigit = viewModel::onDigitPressed,
                onBackspace = viewModel::onBackspace,
                onClear = viewModel::onClear,
                onSubmit = viewModel::onManualSubmit,
                autoSubmitEnabled = state.autoSubmitEnabled,
                hapticsEnabled = hapticsEnabled
            )
            Spacer(Modifier.height(4.dp))
        }

        val sessionTitle = when (state.mode) {
            GameMode.DAILY_CHALLENGE -> "Daily Gauntlet · Seeded"
            GameMode.QUEST -> state.questNode?.title ?: "Quest Stage"
            GameMode.BOT_DUEL -> "vs ${state.botOpponent?.name ?: "Bot"}"
            GameMode.SURVIVAL -> "Endless Surge · ${state.difficulty.label}"
            else -> "Speed Sprint · ${state.difficulty.label}"
        }
        GamePauseOverlay(
            visible = state.isPaused && !state.isFinished,
            gameTitle = sessionTitle,
            score = state.score,
            highScore = highScore,
            mascotId = equippedMascotId,
            hatId = equippedHatId,
            colorId = equippedColorId,
            fxId = equippedFxId,
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled,
            onToggleSound = onToggleSound,
            onToggleHaptics = onToggleHaptics,
            onResume = { viewModel.setPaused(false) },
            onRestart = {
                viewModel.setPaused(false)
                onPlayAgain()
            },
            onQuit = {
                // A duel only awards a win after both players have had the full clock.
                if (state.mode == GameMode.BOT_DUEL || state.totalAnswered == 0) onExit()
                else viewModel.finishEarly()
            }
        )
    }
}

@Composable
private fun PulsingAnswerCaret(
    color: Color,
    modifier: Modifier = Modifier
) {
    val isStarted = rememberIsLifecycleStarted()
    val caretAlphaState: androidx.compose.runtime.State<Float> = if (isStarted) {
        val caretInf = rememberInfiniteTransition(label = "caret_pulse")
        caretInf.animateFloat(
            initialValue = 0.22f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(550, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "caret_alpha"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    }
    Box(
        modifier = modifier
            .width(3.dp)
            .height(30.dp)
            .graphicsLayer { alpha = caretAlphaState.value }
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

@Composable
private fun MinimalGameTopBar(
    liveState: androidx.compose.runtime.State<GameSessionUiState>,
    highScore: Int,
    onPause: () -> Unit,
    onToggleAutoSubmit: () -> Unit
) {
    val state by liveState
    val palette = LocalNumSparkPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        PausePillButton(onClick = onPause)

        if (state.mode == GameMode.SURVIVAL) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { i ->
                    val alive = i < state.heartsRemaining
                    Icon(
                        imageVector = if (alive) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (alive) palette.coral else palette.border,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        } else {
            val mins = state.remainingSeconds / 60
            val secs = state.remainingSeconds % 60
            val urgent = state.remainingSeconds <= 10
            Surface(
                shape = RoundedCornerShape(50),
                color = if (urgent) palette.coralSoft else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (urgent) palette.coral else palette.border)
            ) {
                Text(
                    text = String.format(Locale.US, "%d:%02d", mins, secs),
                    color = if (urgent) palette.coral else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HighScorePill(score = state.score, highScore = highScore)
            Surface(
                onClick = onToggleAutoSubmit,
                shape = RoundedCornerShape(50),
                color = if (state.autoSubmitEnabled) palette.emeraldSoft else palette.subtleSurface,
                modifier = Modifier.testTag("toggle_auto_submit_hud")
            ) {
                Text(
                    text = if (state.autoSubmitEnabled) "Auto" else "Manual",
                    color = if (state.autoSubmitEnabled) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun MinimalModeStrip(
    survivalProgress: kotlinx.coroutines.flow.StateFlow<Float>,
    liveState: androidx.compose.runtime.State<GameSessionUiState>,
    personalBestQpm: Double = 0.0
) {
    val state by liveState
    val palette = LocalNumSparkPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        when (state.mode) {
            GameMode.BOT_DUEL -> {
                val bot = state.botOpponent ?: return
                val total = (state.score + state.botScore).coerceAtLeast(1)
                val playerFrac by animateFloatAsState(
                    targetValue = if (state.score == 0 && state.botScore == 0) 0.5f
                    else (state.score.toFloat() / total.toFloat()).coerceIn(0.12f, 0.88f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "bot_split"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "You  ${state.score}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.emeraldDeep
                    )
                    Text(
                        text = state.botStatusTicker,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "${state.botScore}  ${bot.name}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.indigo
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.indigo.copy(alpha = 0.75f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(playerFrac)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(palette.emerald)
                    )
                }
            }

            GameMode.QUEST -> {
                val node = state.questNode ?: return
                val baseNode = remember(node.id) { QuestCampaignCatalog.activeNodes.firstOrNull { it.id == node.id } ?: node }
                val liveStars = if (node.assistActive) {
                    maxOf(
                        baseNode.evaluateStars(
                            correctCount = state.correctCount,
                            accuracyPercent = state.accuracyPercent,
                            maxCombo = state.maxCombo
                        ),
                        node.evaluateStars(
                            correctCount = state.correctCount,
                            accuracyPercent = state.accuracyPercent,
                            maxCombo = state.maxCombo
                        ).coerceAtMost(1)
                    )
                } else {
                    node.evaluateStars(
                        correctCount = state.correctCount,
                        accuracyPercent = state.accuracyPercent,
                        maxCombo = state.maxCombo
                    )
                }
                val targetForBar = if (liveStars >= 1) baseNode.threeStarTarget else node.targetCorrect
                val progress by animateFloatAsState(
                    targetValue = (state.correctCount.toFloat() / targetForBar.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
                    label = "q_bar"
                )
                val accMet = state.totalAnswered == 0 || state.accuracyPercent >= node.targetAccuracy
                val countMet = state.correctCount >= node.targetCorrect
                val comboMet = node.targetCombo <= 0 || state.maxCombo >= node.targetCombo

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Stage ${node.stageNumber} · ${node.title}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (node.assistActive) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.skySoft,
                                modifier = Modifier.testTag("quest_hud_assist_badge")
                            ) {
                                Text(
                                    text = "Assist",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.skyDeep,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (s in 1..3) {
                            Icon(
                                imageVector = if (s <= liveStars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = if (s <= liveStars) "Star $s earned" else "Star $s pending",
                                tint = if (s <= liveStars) palette.amber else palette.border,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Solved ${state.correctCount}/${node.targetCorrect}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (countMet) palette.successDeep else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Acc ${state.accuracyPercent}%/${node.targetAccuracy}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (accMet) palette.skyDeep else palette.coralDeep
                    )
                    if (node.targetCombo > 0) {
                        Text(
                            text = "Streak ${state.maxCombo}/${node.targetCombo}×",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (comboMet) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = when {
                        liveStars >= 3 -> palette.amber
                        liveStars >= 1 -> palette.success
                        else -> palette.emerald
                    },
                    trackColor = palette.subtleSurface,
                    strokeCap = StrokeCap.Round
                )
            }

            GameMode.SURVIVAL -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tier ${state.currentTier} · ${state.correctCount} solved",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Streak ${state.currentCombo}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = palette.amberDeep
                    )
                }
                Spacer(Modifier.height(6.dp))
                val progress = survivalProgress.collectAsStateWithLifecycle()
                val urgent by remember(progress) {
                    androidx.compose.runtime.derivedStateOf { progress.value < 0.3f }
                }
                LinearProgressIndicator(
                    progress = { progress.value },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (urgent) palette.coral else palette.sky,
                    trackColor = palette.subtleSurface,
                    strokeCap = StrokeCap.Round
                )
            }

            GameMode.DAILY_CHALLENGE -> {
                val (nextLabel, nextTarget) = when {
                    state.score >= 2000 -> "💎 Diamond Unlocked!" to 2000
                    state.score >= 1300 -> "Next: 💎 Diamond (2000)" to 2000
                    state.score >= 750 -> "Next: 🥇 Gold (1300)" to 1300
                    state.score >= 350 -> "Next: 🥈 Silver (750)" to 750
                    else -> "Next: 🥉 Bronze (350)" to 350
                }
                val medalFrac by animateFloatAsState(
                    targetValue = (state.score.toFloat() / nextTarget.toFloat()).coerceIn(0f, 1f),
                    label = "daily_bar"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Daily Gauntlet · Tier ${state.currentTier}/4",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.amberDeep
                    )
                    Text(
                        text = nextLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { medalFrac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = palette.amber,
                    trackColor = palette.subtleSurface,
                    strokeCap = StrokeCap.Round
                )
            }

            else -> {
                val animFrac by animateFloatAsState(state.tierProgress, label = "t_bar")
                val ghostExpected = if (personalBestQpm > 0.0 && state.elapsedSeconds >= 5) {
                    (personalBestQpm * (state.elapsedSeconds / 60.0)).roundToInt()
                } else null
                val ghostDelta = ghostExpected?.let { state.correctCount - it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.difficulty.label} · Tier ${state.currentTier}/4",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (ghostDelta != null) {
                            val ahead = ghostDelta >= 0
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (ahead) palette.successSoft else palette.amberSoft,
                                modifier = Modifier.testTag("pb_ghost_pacer")
                            ) {
                                Text(
                                    text = if (ahead) "PB +$ghostDelta" else "PB $ghostDelta",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (ahead) palette.successDeep else palette.amberDeep,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${state.correctCount} solved",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { animFrac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (state.currentTier >= 4) palette.amber else palette.emerald,
                    trackColor = palette.subtleSurface,
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun SessionSummaryView(
    leagueSummary: (@Composable () -> Unit)?,
    summary: SessionSummaryResult,
    rankedStatus: RankedRunStatus = RankedRunStatus.OFFLINE_PRACTICE,
    equippedMascotId: String,
    equippedHatId: String,
    equippedColorId: String,
    equippedFxId: String,
    questProgress: Map<String, QuestProgressEntity> = emptyMap(),
    onPlayAgain: () -> Unit,
    onNextQuestStage: ((QuestNode) -> Unit)? = null,
    onOpenMistakeNotebook: (() -> Unit)? = null,
    onDone: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    val baseQuestNode = remember(summary.questNodeId) {
        if (summary.mode == GameMode.QUEST && summary.questNodeId != null) {
            GameCatalog.getQuestById(summary.questNodeId)
        } else null
    }
    val questNode = remember(baseQuestNode, summary.questAssistActive) {
        baseQuestNode?.withAdaptiveAssist(summary.questAssistActive)
    }
    val sequentialNextQuest = remember(summary.questNodeId) {
        if (summary.mode == GameMode.QUEST && summary.questNodeId != null) {
            QuestCampaignCatalog.nextActiveNodeAfter(summary.questNodeId)
        } else null
    }
    val effectiveStarsById = remember(questProgress, summary.questNodeId, summary.questStarsEarned) {
        val base = questProgress.mapValues { it.value.starsEarned }.toMutableMap()
        val qId = summary.questNodeId
        if (summary.mode == GameMode.QUEST && qId != null) {
            base[qId] = maxOf(base[qId] ?: 0, summary.questStarsEarned)
        }
        base.toMap()
    }
    val unlockedChapters = remember(effectiveStarsById) {
        QuestCampaignCatalog.computeUnlockedChapters(effectiveStarsById)
    }
    val unlockedNodeIds = remember(effectiveStarsById) {
        QuestCampaignCatalog.computeUnlockedNodeIds(effectiveStarsById)
    }
    val currentChapter = baseQuestNode?.chapter ?: 1
    val hasActiveNextChapter = currentChapter < QuestCampaignCatalog.activeMaxChapter
    val currentChapterStars = remember(currentChapter, effectiveStarsById) {
        QuestCampaignCatalog.starsEarnedInChapter(currentChapter, effectiveStarsById)
    }
    val nextChapterReq = remember(currentChapter, hasActiveNextChapter) {
        if (hasActiveNextChapter) QuestCampaignCatalog.starsToUnlockNextChapter(currentChapter) else 0
    }
    val nextChapterUnlocked = hasActiveNextChapter && (currentChapter + 1) in unlockedChapters
    val nextQuestNode = remember(
        summary.mode,
        summary.questCleared,
        baseQuestNode,
        sequentialNextQuest,
        unlockedNodeIds,
        effectiveStarsById
    ) {
        if (summary.mode != GameMode.QUEST || !summary.questCleared || baseQuestNode == null) {
            null
        } else if (sequentialNextQuest != null && sequentialNextQuest.id in unlockedNodeIds) {
            sequentialNextQuest
        } else {
            // Next chapter is still star-gated (or Season 1 finale): route player to an unlocked unplayed stage in this chapter
            GameCatalog.activeQuestNodes.firstOrNull { candidate ->
                candidate.chapter == baseQuestNode.chapter &&
                    candidate.id != baseQuestNode.id &&
                    candidate.id in unlockedNodeIds &&
                    (effectiveStarsById[candidate.id] ?: 0) == 0
            }
        }
    }
    val justUnlockedNextChapter = summary.mode == GameMode.QUEST &&
        summary.questCleared &&
        hasActiveNextChapter &&
        nextChapterReq > 0 &&
        nextChapterUnlocked &&
        (currentChapterStars - summary.questStarsEarned) < nextChapterReq
    val isVictory = when (summary.mode) {
        GameMode.QUEST -> summary.questCleared
        GameMode.BOT_DUEL -> summary.wonBotMatch
        else -> summary.correctCount > 0
    }
    var mistakesExpanded by remember { mutableStateOf(false) }
    var previewNextQuest by remember { mutableStateOf<QuestNode?>(null) }

    if (summary.mode == GameMode.QUEST) {
        LaunchedEffect(summary.questStarsEarned) {
            if (summary.questStarsEarned > 0) {
                delay(420L)
                for (star in 1..summary.questStarsEarned) {
                    SoundEffectEngine.playStarEarned(star)
                    delay(210L)
                }
            }
        }
    }

    val kicker = when {
        summary.mode == GameMode.QUEST && questNode != null ->
            "STAGE ${questNode.stageNumber} · ${questNode.title}"
        summary.mode == GameMode.BOT_DUEL ->
            "BOT ARENA · ${summary.difficulty.label}"
        else ->
            "${summary.mode.label} · ${summary.difficulty.label}"
    }

    val headline = when {
        summary.mode == GameMode.DAILY_CHALLENGE && summary.dailyChallengeMedal != null ->
            "${summary.dailyChallengeMedal} Medal!"
        summary.mode == GameMode.DAILY_CHALLENGE -> "Gauntlet Complete"
        summary.mode == GameMode.BOT_DUEL && summary.wonBotMatch -> "Beat ${summary.botName}!"
        summary.mode == GameMode.BOT_DUEL -> "${summary.botName} Edged Ahead"
        summary.mode == GameMode.QUEST && summary.questCleared -> "Stage Cleared!"
        summary.mode == GameMode.QUEST -> "Almost There"
        summary.isNewPersonalBest -> "New Personal Best!"
        summary.correctCount == 0 -> "Warm-Up Round"
        summary.accuracyPercent >= 92 -> "Sharp Sprint!"
        else -> "Solid Sprint!"
    }

    val heroGlow = when {
        summary.isNewPersonalBest || (summary.mode == GameMode.DAILY_CHALLENGE && summary.dailyChallengeMedal != null) -> palette.amber
        isVictory -> palette.emerald
        else -> palette.coral
    }

    val rewards = buildList {
        if (summary.xpEarned > 0) add(ResultRewardPill("+${summary.xpEarned}", Icons.Rounded.Bolt, palette.sky))
        if (summary.coinsEarned > 0) add(ResultRewardPill("+${summary.coinsEarned}", Icons.Rounded.MonetizationOn, palette.amber))
        if (summary.gemsEarned > 0) add(ResultRewardPill("+${summary.gemsEarned}", Icons.Rounded.Diamond, Color(0xFF38BDF8)))
    }

    val bannerText = when {
        summary.leveledUp -> buildString {
            append("Level Up · Welcome to Level ${summary.newLevel}")
            if (summary.levelCoins > 0) {
                append(" (+${summary.levelCoins}c")
                if (summary.levelGems > 0) append(" & +${summary.levelGems} Gems")
                append(")")
            }
        }
        summary.mode == GameMode.QUEST && !summary.questCleared && summary.questAssistNextRun ->
            "Adaptive Assist Ready · Next try uses easier numbers & targets"
        justUnlockedNextChapter ->
            "Chapter ${currentChapter + 1} Unlocked! First 2 stages open"
        summary.mode == GameMode.QUEST && summary.questCleared && !hasActiveNextChapter && !QuestCampaignCatalog.SEASON_2_ENABLED && baseQuestNode?.isBoss == true ->
            "Season 1 Finale Cleared! Season 2 Chapters 13–20 Coming Soon"
        summary.mode == GameMode.QUEST && summary.questCleared && nextChapterReq > 0 && !nextChapterUnlocked -> {
            val needed = (nextChapterReq - currentChapterStars).coerceAtLeast(0)
            "Ch $currentChapter: $currentChapterStars/$nextChapterReq★ · Need $needed more ★ for Ch ${currentChapter + 1}"
        }
        summary.dailyStreakRewardLabel != null -> summary.dailyStreakRewardLabel
        summary.mode == GameMode.QUEST && baseQuestNode != null && summary.questCleared && summary.questStarsEarned < 3 -> {
            if (summary.questStarsEarned == 1) {
                "Next: 2★ at ${baseQuestNode.twoStarTarget} solved · ${baseQuestNode.twoStarAccuracy}% acc"
            } else {
                "Next: 3★ Master at ${baseQuestNode.threeStarTarget} solved · ${baseQuestNode.threeStarAccuracy}% acc"
            }
        }
        summary.streakFreezeUsed -> "Streak Freeze saved your daily streak"
        rankedStatus == RankedRunStatus.SUBMITTED -> "Ranked sprint verified · correct answers earn league XP"
        rankedStatus == RankedRunStatus.SUBMISSION_FAILED -> "Ranking unconfirmed · saved locally"
        else -> null
    }

    // Summary metrics (color-coded pass/miss goals for quests)
    val metrics = if (summary.mode == GameMode.QUEST && questNode != null) {
        val countMet = summary.correctCount >= questNode.targetCorrect
        val accMet = summary.accuracyPercent >= questNode.targetAccuracy
        val comboMet = questNode.targetCombo <= 0 || summary.maxCombo >= questNode.targetCombo
        buildList {
            add(
                ResultMetric(
                    label = "SOLVED",
                    value = "${summary.correctCount}/${questNode.targetCorrect}",
                    accentColor = if (countMet) palette.success else palette.coral
                )
            )
            add(
                ResultMetric(
                    label = "ACC ≥${questNode.targetAccuracy}%",
                    value = "${summary.accuracyPercent}%",
                    accentColor = if (accMet) palette.success else palette.coral
                )
            )
            if (questNode.targetCombo > 0) {
                add(
                    ResultMetric(
                        label = "STREAK",
                        value = "${summary.maxCombo}/${questNode.targetCombo}×",
                        accentColor = if (comboMet) palette.success else palette.coral
                    )
                )
            } else {
                add(ResultMetric("STREAK", "${summary.maxCombo}×"))
            }
            add(ResultMetric("QPM", String.format(Locale.US, "%.1f", summary.qpm)))
        }
    } else {
        listOf(
            ResultMetric("ACC", "${summary.accuracyPercent}%"),
            ResultMetric("QPM", String.format(Locale.US, "%.1f", summary.qpm)),
            ResultMetric("SOLVED", "${summary.correctCount}/${summary.totalAnswered}"),
            ResultMetric("STREAK", "${summary.maxCombo}×")
        )
    }

    val hasNextStage = summary.mode == GameMode.QUEST && summary.questCleared && nextQuestNode != null && onNextQuestStage != null

    UnifiedResultSummaryScaffold(
        kicker = kicker,
        headline = headline,
        heroGlow = heroGlow,
        heroValue = "${summary.score}",
        heroValueLabel = "SCORE",
        starsEarned = if (summary.mode == GameMode.QUEST) summary.questStarsEarned else null,
        bannerText = bannerText,
        bannerColor = when {
            justUnlockedNextChapter && !summary.leveledUp -> palette.emerald
            (summary.streakFreezeUsed || summary.questAssistNextRun) && !summary.leveledUp -> palette.sky
            else -> palette.amber
        },
        rewards = rewards,
        leadingBadge = {
            MascotAvatar2D(
                mascotId = equippedMascotId,
                mood = if (isVictory) PipMood.VICTORY else PipMood.IDLE,
                hatId = equippedHatId,
                colorId = equippedColorId,
                fxId = equippedFxId,
                size = 54.dp,
                reactionNonce = summary.score + 1
            )
        },
        heroCenterOverride = if (summary.mode == GameMode.BOT_DUEL && summary.botName != null) {
            {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("YOU", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = palette.heroAccent)
                            Text(
                                "${summary.score}",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.heroInk
                            )
                        }
                        Text("VS", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily), color = palette.heroMutedInk)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(summary.botName.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = palette.sky)
                            Text(
                                "${summary.botScore}",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.heroInk
                            )
                        }
                    }
                    val sign = if (summary.eloDelta >= 0) "+" else ""
                    Text(
                        text = "ARENA ELO $sign${summary.eloDelta}",
                        color = if (summary.eloDelta >= 0) palette.success else palette.coral,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        } else null,
        metrics = metrics,
        supportingContent = {
            leagueSummary?.invoke()
            // Optional single quiet recall tip only when a Quest wasn't cleared
            if (summary.mode == GameMode.QUEST && questNode != null && !summary.questCleared &&
                questNode.tipKind != QuestTipKind.NONE && (questNode.exampleWalkthrough.isNotBlank() || questNode.learningTip.isNotBlank())
            ) {
                val isRecall = questNode.tipKind == QuestTipKind.RECALL
                val accentFg = if (isRecall) palette.indigoDeep else palette.skyDeep
                CleanCard(
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.testTag("summary_quest_strategy_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isRecall) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = accentFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (isRecall) "Quick Recall Review" else "Shortcut · ${questNode.conceptTag}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accentFg
                            )
                            if (questNode.exampleWalkthrough.isNotBlank()) {
                                Text(
                                    text = questNode.exampleWalkthrough,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Text(
                                    text = questNode.learningTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Collapsed-by-default Mistake Coach Drawer (1-tap expand or drill)
            if (summary.missedQuestions.isNotEmpty()) {
                CleanCard(
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.testTag("mistake_review_card")
                ) {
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
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(palette.coralSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = palette.coral,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "${summary.missedQuestions.size} ${if (summary.missedQuestions.size == 1) "Mistake" else "Mistakes"} Saved",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (mistakesExpanded) "Tap to collapse" else "Tap to review shortcuts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (onOpenMistakeNotebook != null) {
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        onOpenMistakeNotebook()
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = palette.coralSoft,
                                    modifier = Modifier.testTag("summary_open_mistake_notebook")
                                ) {
                                    Text(
                                        text = "Fix",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.coralDeep,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (mistakesExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (mistakesExpanded) "Collapse mistakes" else "Expand mistakes",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = mistakesExpanded,
                        enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                    ) {
                        Column(modifier = Modifier.padding(top = 14.dp)) {
                            summary.missedQuestions.take(6).forEachIndexed { idx, item ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${item.expression} = ${item.correctAnswer}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (!item.userAnswer.isNullOrBlank()) {
                                            Text(
                                                text = "You: ${item.userAnswer}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily
                                                ),
                                                color = palette.coralDeep
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (idx < minOf(5, summary.missedQuestions.lastIndex)) {
                                    HorizontalDivider(
                                        color = palette.border.copy(alpha = 0.55f),
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        primaryActionLabel = when {
            hasNextStage && nextQuestNode != null && nextQuestNode.chapter > currentChapter ->
                "Ch ${nextQuestNode.chapter} · Stage ${nextQuestNode.stageNumber}"
            hasNextStage && nextQuestNode != null -> "Next · Stage ${nextQuestNode.stageNumber}"
            summary.mode == GameMode.QUEST && summary.questCleared && nextChapterReq > 0 && !nextChapterUnlocked ->
                "Replay for More ★"
            summary.mode == GameMode.QUEST && !summary.questCleared -> "Retry Stage"
            else -> "Play Again"
        },
        primaryActionIcon = if (hasNextStage) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Refresh,
        primaryActionColor = if (hasNextStage && nextQuestNode?.isBoss == true) palette.amber else palette.emerald,
        primaryActionContentColor = if (hasNextStage && nextQuestNode?.isBoss == true) palette.onAmber else palette.onAccent,
        primaryActionTag = if (hasNextStage) "summary_next_quest_stage" else "summary_play_again",
        onPrimaryAction = {
            if (hasNextStage) {
                previewNextQuest = nextQuestNode
            } else {
                onPlayAgain()
            }
        },
        secondaryActionLabel = if (summary.mode == GameMode.QUEST) "Map" else "Done",
        secondaryActionTag = "summary_continue",
        onSecondaryAction = onDone,
        onShare = {
            ShareResultHelper.shareScoreCard(
                context = context,
                modeLabel = summary.mode.label,
                score = summary.score,
                accuracyPercent = summary.accuracyPercent,
                solvedCount = summary.correctCount,
                qpm = summary.qpm,
                maxCombo = summary.maxCombo,
                medalLabel = summary.dailyChallengeMedal?.let { "$it Medal" }
                    ?: summary.botName?.let { if (summary.wonBotMatch) "Beat $it" else "vs $it" }
            )
        },
        showConfetti = isVictory,
        confettiKey = summary.score + summary.xpEarned + 1
    )

    val previewNode = previewNextQuest
    if (previewNode != null && onNextQuestStage != null) {
        val chapterThemes = remember(palette) {
            listOf(
                palette.emerald to palette.emeraldDeep,
                palette.sky to palette.skyDeep,
                palette.indigo to palette.indigoDeep,
                palette.amber to palette.amberDeep,
                palette.coral to palette.coralDeep
            )
        }
        val (chFill, chDeep) = chapterThemes[(previewNode.chapter - 1) % chapterThemes.size]
        QuestStageBriefingSheet(
            node = previewNode,
            previousProgress = questProgress[previewNode.id],
            isUnlocked = true,
            chapterFill = chFill,
            chapterDeep = chDeep,
            onDismiss = { previewNextQuest = null },
            onStart = { nodeToStart ->
                previewNextQuest = null
                onNextQuestStage(nodeToStart)
            }
        )
    }
}

