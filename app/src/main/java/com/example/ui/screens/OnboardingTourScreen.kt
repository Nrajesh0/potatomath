package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.data.model.Difficulty
import com.example.data.model.GameCatalog
import com.example.notifications.DailyReminderScheduler
import com.example.ui.components.ChunkyButton
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import kotlinx.coroutines.delay

private data class CalibrationPrompt(
    val expression: String,
    val answer: Int,
    val tip: String
)

private val calibrationPrompts = listOf(
    CalibrationPrompt("8 + 7", 15, "Make a 10: 8 + 2 = 10, plus 5 -> 15"),
    CalibrationPrompt("6 × 7", 42, "Anchor fact: 6 × 7 = 42"),
    CalibrationPrompt("50% of 36", 18, "50% is simply half -> 36 ÷ 2 = 18")
)

private data class ReminderTimePreset(
    val label: String,
    val subtitle: String,
    val hour: Int,
    val minute: Int
)

private val reminderTimePresets = listOf(
    ReminderTimePreset("7:30 AM", "Morning", 7, 30),
    ReminderTimePreset("5:00 PM", "Evening", 17, 0),
    ReminderTimePreset("8:00 PM", "Night", 20, 0)
)

@Composable
fun OnboardingTourScreen(
    profile: UserProfileEntity,
    onComplete: (
        displayName: String,
        dailyGoalMinutes: Int,
        recommendedDifficulty: Difficulty,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        practiced: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    val companionName = remember(profile.equippedMascotId) {
        GameCatalog.mascots.firstOrNull { it.id == profile.equippedMascotId }?.name ?: "Rook"
    }

    var step by remember { mutableIntStateOf(0) } // 0: Welcome, 1: Daily Goal, 2: Reminder, 3: Live Calibration
    var nameDraft by remember { mutableStateOf(if (profile.displayName == "Speedster") "" else profile.displayName) }
    var selectedGoalMinutes by remember { mutableIntStateOf(profile.dailyGoalMinutes.takeIf { it in listOf(5, 10, 15, 25) } ?: 10) }
    var reminderEnabled by remember { mutableStateOf(profile.reminderEnabled) }
    var reminderHour by remember { mutableIntStateOf(profile.reminderHour) }
    var reminderMinute by remember { mutableIntStateOf(profile.reminderMinute) }
    var notificationStatusNote by remember { mutableStateOf<String?>(null) }

    // Calibration state
    var calIndex by remember { mutableIntStateOf(0) }
    var calInput by remember { mutableStateOf("") }
    var calCorrect by remember { mutableIntStateOf(0) }
    var calTotalMs by remember { mutableLongStateOf(0L) }
    var calPromptStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var calDone by remember { mutableStateOf(false) }
    var calFeedback by remember { mutableStateOf<Boolean?>(null) } // true=correct, false=wrong
    var mascotReaction by remember { mutableIntStateOf(0) }
    var celebrationKey by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
            notificationStatusNote = "Selected ${DailyReminderScheduler.formatTimeLabel(reminderHour, reminderMinute)}"
            SoundEffectEngine.playVictory()
            mascotReaction++
        } else {
            reminderEnabled = false
            notificationStatusNote = "Notifications off — enable anytime in Settings"
            SoundEffectEngine.playTap()
        }
    }

    fun requestOrEnableReminder(hour: Int, minute: Int) {
        reminderHour = hour
        reminderMinute = minute
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                reminderEnabled = true
                notificationStatusNote = "Selected ${DailyReminderScheduler.formatTimeLabel(hour, minute)}"
                SoundEffectEngine.playVictory()
                mascotReaction++
            } else {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            reminderEnabled = true
            notificationStatusNote = "Selected ${DailyReminderScheduler.formatTimeLabel(hour, minute)}"
            SoundEffectEngine.playVictory()
            mascotReaction++
        }
    }

    LaunchedEffect(step) {
        if (step == 3 && !calDone) {
            calPromptStartMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(calFeedback) {
        if (calFeedback != null) {
            delay(420L)
            calFeedback = null
        }
    }

    BackHandler {
        if (step > 0 && !calDone) {
            SoundEffectEngine.playTap()
            step--
        }
    }

    val nicknameOk = safeNickname(nameDraft)
    val resolvedName = nameDraft.trim().takeIf { nicknameOk && it.isNotBlank() } ?: "Speedster"
    val recommendedDifficulty = remember(calCorrect, calTotalMs, calDone) {
        val avgMs = if (calCorrect > 0) calTotalMs / calCorrect else 5000L
        when {
            calCorrect == 3 && avgMs < 2200L -> Difficulty.HARD
            calCorrect == 3 && avgMs < 4000L -> Difficulty.MEDIUM
            else -> Difficulty.EASY
        }
    }

    val progressFraction by animateFloatAsState(
        targetValue = (step + 1) / 4f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tour_progress"
    )

    val isStarted = rememberIsLifecycleStarted()
    val glowPulseState: State<Float> = if (isStarted) {
        val infinite = rememberInfiniteTransition(label = "tour_glow")
        infinite.animateFloat(
            initialValue = 0.10f,
            targetValue = 0.22f,
            animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "glow_pulse"
        )
    } else {
        remember { mutableFloatStateOf(0.14f) }
    }

    val activeMascotMood = when {
        calDone -> PipMood.VICTORY
        calFeedback == true -> PipMood.CHEER
        calFeedback == false -> PipMood.OOPS
        step == 3 -> PipMood.FOCUSED
        else -> PipMood.IDLE
    }

    fun finishCalibrationPrompt(typed: String) {
        val prompt = calibrationPrompts[calIndex]
        val parsed = typed.toIntOrNull()
        val now = System.currentTimeMillis()
        if (parsed == prompt.answer) {
            calCorrect++
            calTotalMs += (now - calPromptStartMs).coerceIn(300L, 12_000L)
            calFeedback = true
            mascotReaction++
            SoundEffectEngine.playCorrect(calCorrect)
            if (profile.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            calInput = ""
            if (calIndex + 1 >= calibrationPrompts.size) {
                calDone = true
                celebrationKey++
                SoundEffectEngine.playVictory()
            } else {
                calIndex++
                calPromptStartMs = System.currentTimeMillis()
            }
        } else if (typed.length >= prompt.answer.toString().length) {
            calFeedback = false
            SoundEffectEngine.playWrong()
            calInput = ""
            if (calIndex + 1 >= calibrationPrompts.size) {
                calDone = true
                celebrationKey++
                SoundEffectEngine.playVictory()
            } else {
                calIndex++
                calPromptStartMs = System.currentTimeMillis()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("onboarding_tour_screen")
    ) {
        // Soft ambient top glow (airy, open backdrop without heavy card chrome)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .drawWithCache {
                    val baseGlow = Brush.verticalGradient(
                        colors = listOf(
                            palette.emerald,
                            palette.sky.copy(alpha = 0.42f),
                            Color.Transparent
                        )
                    )
                    onDrawBehind {
                        drawRect(brush = baseGlow, alpha = glowPulseState.value)
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Minimal, spacious top progress bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 0 && !calDone) {
                    IconButton(
                        onClick = {
                            SoundEffectEngine.playTap()
                            step--
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tour_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Previous step",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.subtleSurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(listOf(palette.emerald, palette.sky))
                            )
                    )
                }

                val displayedStep = step
                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        focusManager.clearFocus()
                        when (displayedStep) {
                            0 -> step = 1
                            1 -> step = 2
                            // Reminder's Continue offers the optional warm-up. Skip goes to account setup.
                            else -> onComplete(
                                resolvedName,
                                selectedGoalMinutes,
                                if (calDone) recommendedDifficulty else Difficulty.MEDIUM,
                                reminderEnabled,
                                reminderHour,
                                reminderMinute,
                                calIndex > 0 || calDone
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("tour_skip_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Main step canvas — each step owns its own airy composition instead of being squeezed into one rigid box!
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    if (forward) {
                        (slideInHorizontally { it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally { -it / 4 } + fadeOut(tween(180)))
                    } else {
                        (slideInHorizontally { -it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally { it / 4 } + fadeOut(tween(180)))
                    }
                },
                label = "tour_step_content",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { activeStep ->
                when (activeStep) {
                    0 -> TourWelcomeStep(
                        profile = profile,
                        companionName = companionName,
                        activeMood = activeMascotMood,
                        reactionNonce = mascotReaction,
                        nameDraft = nameDraft,
                        resolvedName = resolvedName,
                        onNameChange = { if (it.length <= 20) nameDraft = it },
                        onDoneIme = done@{
                            if (!nicknameOk) return@done
                            focusManager.clearFocus()
                            SoundEffectEngine.playLessonStep()
                            mascotReaction++
                            step = 1
                        }
                    )

                    1 -> TourDailyGoalStep(
                        profile = profile,
                        activeMood = activeMascotMood,
                        reactionNonce = mascotReaction,
                        selectedMinutes = selectedGoalMinutes,
                        onSelectMinutes = { mins ->
                            SoundEffectEngine.playLessonStep()
                            selectedGoalMinutes = mins
                            mascotReaction++
                        }
                    )

                    2 -> TourReminderStep(
                        profile = profile,
                        activeMood = activeMascotMood,
                        reactionNonce = mascotReaction,
                        reminderEnabled = reminderEnabled,
                        selectedHour = reminderHour,
                        selectedMinute = reminderMinute,
                        statusNote = notificationStatusNote,
                        onSelectTime = { h, m ->
                            SoundEffectEngine.playTap()
                            reminderHour = h
                            reminderMinute = m
                            if (reminderEnabled) {
                                notificationStatusNote = "Selected ${DailyReminderScheduler.formatTimeLabel(h, m)}"
                            }
                        },
                        onEnableReminder = { requestOrEnableReminder(reminderHour, reminderMinute) },
                        onDisableReminder = {
                            reminderEnabled = false
                            notificationStatusNote = "Reminders paused"
                            SoundEffectEngine.playTap()
                        }
                    )

                    else -> TourCalibrationStep(
                        profile = profile,
                        resolvedName = resolvedName,
                        activeMood = activeMascotMood,
                        reactionNonce = mascotReaction,
                        calDone = calDone,
                        promptIndex = calIndex,
                        prompt = calibrationPrompts[calIndex],
                        typedInput = calInput,
                        feedback = calFeedback,
                        correctCount = calCorrect,
                        recommendedDifficulty = recommendedDifficulty,
                        onDigit = { d ->
                            if (calInput.length < 4 && !calDone) {
                                if (profile.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                SoundEffectEngine.playTap()
                                val next = calInput + d
                                calInput = next
                                val expected = calibrationPrompts[calIndex].answer.toString()
                                if (next == expected || next.length >= expected.length) {
                                    finishCalibrationPrompt(next)
                                }
                            }
                        },
                        onBackspace = {
                            if (calInput.isNotEmpty()) {
                                SoundEffectEngine.playTap()
                                calInput = calInput.dropLast(1)
                            }
                        }
                    )
                }
            }

            // Clean bottom CTA (hidden during live keypad entry so keypad has full room)
            if (step < 3 || calDone) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp)
                ) {
                    when (step) {
                        0 -> ChunkyButton(
                            text = "Next",
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                            onClick = {
                                focusManager.clearFocus()
                                SoundEffectEngine.playLessonStep()
                                mascotReaction++
                                step = 1
                            },
                            enabled = nicknameOk,
                            testTag = "tour_next_step_0",
                            modifier = Modifier.fillMaxWidth()
                        )

                        1 -> ChunkyButton(
                            text = "Set $selectedGoalMinutes min Goal",
                            leadingIcon = Icons.Rounded.LocalFireDepartment,
                            onClick = {
                                SoundEffectEngine.playLessonStep()
                                mascotReaction++
                                step = 2
                            },
                            testTag = "tour_next_step_1",
                            modifier = Modifier.fillMaxWidth()
                        )

                        2 -> ChunkyButton(
                            text = "Continue",
                            leadingIcon = Icons.Rounded.Bolt,
                            onClick = {
                                SoundEffectEngine.playLessonStep()
                                mascotReaction++
                                step = 3
                            },
                            testTag = "tour_next_step_2",
                            modifier = Modifier.fillMaxWidth()
                        )

                        else -> ChunkyButton(
                            text = "Continue",
                            leadingIcon = Icons.Rounded.AutoAwesome,
                            onClick = {
                                onComplete(
                                    resolvedName,
                                    selectedGoalMinutes,
                                    recommendedDifficulty,
                                    reminderEnabled,
                                    reminderHour,
                                    reminderMinute,
                                    calDone
                                )
                            },
                            testTag = "tour_finish_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        ConfettiBurstOverlay(triggerKey = celebrationKey)
    }
}

@Composable
private fun TourMascotHeader(
    profile: UserProfileEntity,
    mood: PipMood,
    reactionNonce: Int,
    headline: String,
    subtitle: String,
    avatarSizeDp: Int = 112
) {
    val palette = LocalNumSparkPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size((avatarSizeDp + 24).dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            palette.emerald.copy(alpha = 0.20f),
                            palette.sky.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            MascotAvatar2D(
                mascotId = profile.equippedMascotId,
                mood = mood,
                hatId = profile.equippedHatId,
                colorId = profile.equippedColorId,
                fxId = profile.equippedFxId,
                size = avatarSizeDp.dp,
                reactionNonce = reactionNonce
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = headline,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 30.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TourWelcomeStep(
    profile: UserProfileEntity,
    companionName: String,
    activeMood: PipMood,
    reactionNonce: Int,
    nameDraft: String,
    resolvedName: String,
    onNameChange: (String) -> Unit,
    onDoneIme: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TourMascotHeader(
            profile = profile,
            mood = activeMood,
            reactionNonce = reactionNonce,
            headline = if (nameDraft.isBlank()) "Hey! I'm $companionName." else "Hey $resolvedName!",
            subtitle = if (nameDraft.isBlank()) "Pick a nickname or keep Speedster." else "Ready to build lightning reflexes?",
            avatarSizeDp = 128
        )

        Spacer(Modifier.height(28.dp))

        // Open, border-light input directly on the canvas (no claustrophobic outer card)
        OutlinedTextField(
            value = nameDraft,
            isError = !safeNickname(nameDraft),
            supportingText = { Text(if (safeNickname(nameDraft)) "Keep your real name and contact details private." else "Use a nickname without contact details or links.") },
            onValueChange = onNameChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = "Nickname (optional)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            },
            textStyle = MaterialTheme.typography.titleMedium.copy(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onDoneIme() }),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = palette.emerald,
                unfocusedBorderColor = palette.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tour_name_input")
        )

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TourDailyGoalStep(
    profile: UserProfileEntity,
    activeMood: PipMood,
    reactionNonce: Int,
    selectedMinutes: Int,
    onSelectMinutes: (Int) -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val goals = listOf(
        Triple(5, "Casual", "Light warm-up"),
        Triple(10, "Steady", "Balanced pace"),
        Triple(15, "Focused", "Faster speed"),
        Triple(25, "Exam Prep", "Quant pace")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TourMascotHeader(
            profile = profile,
            mood = activeMood,
            reactionNonce = reactionNonce,
            headline = "Daily training goal",
            subtitle = "Pick a pace you can keep up every day",
            avatarSizeDp = 96
        )

        Spacer(Modifier.height(22.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            goals.forEach { (mins, label, desc) ->
                val selected = selectedMinutes == mins
                val problems = GameCatalog.dailyGoalSolvedTarget(mins)
                Surface(
                    onClick = { onSelectMinutes(mins) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) palette.emeraldSoft else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) palette.emerald else palette.border.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .testTag("tour_goal_$mins")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "$mins min / day",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = if (selected) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) palette.emerald else palette.subtleSurface
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (selected) palette.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "$problems Qs",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (selected) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TourReminderStep(
    profile: UserProfileEntity,
    activeMood: PipMood,
    reactionNonce: Int,
    reminderEnabled: Boolean,
    selectedHour: Int,
    selectedMinute: Int,
    statusNote: String?,
    onSelectTime: (Int, Int) -> Unit,
    onEnableReminder: () -> Unit,
    onDisableReminder: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    val isPreset = reminderTimePresets.any { it.hour == selectedHour && it.minute == selectedMinute }

    fun openCustomPicker() {
        SoundEffectEngine.playTap()
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                onSelectTime(hourOfDay, minute)
            },
            selectedHour,
            selectedMinute,
            DateFormat.is24HourFormat(context)
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TourMascotHeader(
            profile = profile,
            mood = activeMood,
            reactionNonce = reactionNonce,
            headline = "Daily nudge?",
            subtitle = "A quick reminder keeps your streak alive",
            avatarSizeDp = 104
        )

        Spacer(Modifier.height(24.dp))

        // Open 2x2 time grid directly on canvas (no outer wrapper card)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                reminderTimePresets.take(2).forEach { preset ->
                    val isSel = selectedHour == preset.hour && selectedMinute == preset.minute
                    Surface(
                        onClick = { onSelectTime(preset.hour, preset.minute) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSel) palette.emeraldSoft else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSel) 2.dp else 1.dp,
                            if (isSel) palette.emerald else palette.border.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 68.dp)
                            .testTag("tour_time_${preset.hour}_${preset.minute}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (isSel) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val third = reminderTimePresets[2]
                val isThirdSel = selectedHour == third.hour && selectedMinute == third.minute
                Surface(
                    onClick = { onSelectTime(third.hour, third.minute) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (isThirdSel) palette.emeraldSoft else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isThirdSel) 2.dp else 1.dp,
                        if (isThirdSel) palette.emerald else palette.border.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 68.dp)
                        .testTag("tour_time_${third.hour}_${third.minute}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = third.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (isThirdSel) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = third.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val isCustomSel = !isPreset
                Surface(
                    onClick = ::openCustomPicker,
                    shape = RoundedCornerShape(18.dp),
                    color = if (isCustomSel) palette.emeraldSoft else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isCustomSel) 2.dp else 1.dp,
                        if (isCustomSel) palette.emerald else palette.border.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 68.dp)
                        .testTag("tour_time_custom")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (isCustomSel) {
                                    DailyReminderScheduler.formatTimeLabel(selectedHour, selectedMinute)
                                } else {
                                    "Custom"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (isCustomSel) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Pick time",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "Pick custom time",
                            tint = if (isCustomSel) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        if (reminderEnabled) {
            Surface(
                onClick = onDisableReminder,
                shape = RoundedCornerShape(16.dp),
                color = palette.emeraldSoft,
                border = BorderStroke(1.5.dp, palette.emerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tour_reminder_enabled_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = palette.emeraldDeep, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Reminders On · ${DailyReminderScheduler.formatTimeLabel(selectedHour, selectedMinute)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.emeraldDeep
                    )
                }
            }
        } else {
            ChunkyButton(
                text = "Turn On Reminders",
                leadingIcon = Icons.Rounded.NotificationsActive,
                containerColor = palette.sky,
                lipColor = palette.skyDeep,
                height = 50.dp,
                onClick = onEnableReminder,
                testTag = "tour_enable_reminder_btn",
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (statusNote != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (reminderEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = if (reminderEnabled) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TourCalibrationStep(
    profile: UserProfileEntity,
    resolvedName: String,
    activeMood: PipMood,
    reactionNonce: Int,
    calDone: Boolean,
    promptIndex: Int,
    prompt: CalibrationPrompt,
    typedInput: String,
    feedback: Boolean?,
    correctCount: Int,
    recommendedDifficulty: Difficulty,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val palette = LocalNumSparkPalette.current

    if (calDone) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TourMascotHeader(
                profile = profile,
                mood = PipMood.VICTORY,
                reactionNonce = reactionNonce,
                headline = "All set, $resolvedName!",
                subtitle = "Starting pace: ${recommendedDifficulty.label} · $correctCount/3 warm-up",
                avatarSizeDp = 132
            )

            Spacer(Modifier.height(24.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.amberSoft) {
                    Text(
                        text = "+60 Coins",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = palette.amberDeep,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(14.dp), color = palette.skySoft) {
                    Text(
                        text = "+40 XP",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = palette.skyDeep,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        return
    }

    val answerBorderColor by animateColorAsState(
        targetValue = when (feedback) {
            true -> palette.emerald
            false -> palette.coral
            null -> if (typedInput.isNotEmpty()) palette.sky else palette.border
        },
        animationSpec = tween(180),
        label = "cal_answer_border"
    )

    val statusText = when (feedback) {
        true -> "Fast!"
        false -> prompt.tip
        null -> "Quick warm-up · ${promptIndex + 1} of ${calibrationPrompts.size}"
    }

    // Dedicated spacious flex layout: compact mascot coach row -> open centered equation -> roomy keypad
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))

        // Compact horizontal mascot coach bar (saves vertical space so the problem & keypad breathe!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            MascotAvatar2D(
                mascotId = profile.equippedMascotId,
                mood = activeMood,
                hatId = profile.equippedHatId,
                colorId = profile.equippedColorId,
                fxId = profile.equippedFxId,
                size = 54.dp,
                reactionNonce = reactionNonce
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = when (feedback) {
                    true -> palette.emeraldDeep
                    false -> palette.coral
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2
            )
        }

        // Open, unboxed equation hero centered naturally in available space
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(calibrationPrompts.size) { i ->
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (i == promptIndex) 28.dp else 8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    i < promptIndex -> palette.emerald
                                    i == promptIndex -> palette.sky
                                    else -> palette.subtleSurface
                                }
                            )
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = prompt.expression,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(2.dp, answerBorderColor),
                modifier = Modifier.width(140.dp)
            ) {
                Text(
                    text = typedInput.ifEmpty { "?" },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (typedInput.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    } else {
                        palette.emeraldDeep
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
        }

        // Open, roomy tactile keypad (no boxed tray squeezing the keys)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { d ->
                        MiniTourKey(
                            label = d,
                            onClick = { onDigit(d) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tour_key_$d")
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Spacer(Modifier.weight(1f))
                MiniTourKey(
                    label = "0",
                    onClick = { onDigit("0") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tour_key_0")
                )
                Surface(
                    onClick = onBackspace,
                    shape = RoundedCornerShape(16.dp),
                    color = palette.subtleSurface,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("tour_key_back")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniTourKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f)),
        modifier = modifier.height(54.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
