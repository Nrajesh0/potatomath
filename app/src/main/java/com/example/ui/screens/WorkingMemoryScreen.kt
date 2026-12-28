package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.data.model.Difficulty
import com.example.data.model.MathQuestion
import com.example.data.model.OperationType
import com.example.domain.MathQuestionGenerator
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.AutoPauseOnBackground
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random

private enum class WorkingMemoryTab(val label: String) {
    FLASH_ANZAN("Flash Anzan"),
    AUDIO_DRILL("Audio Drill")
}

internal fun spokenArithmetic(expression: String): String = expression
    .replace("³√", "cube root of ")
    .replace("√", "square root of ")
    .replace("³", " cubed")
    .replace("²", " squared")
    .replace("×", " times ")
    .replace("÷", " divided by ")
    .replace("−", " minus ")
    .replace("-", " minus ")
    .replace("+", " plus ")
    .replace("%", " percent")
    .replace("?", " what ")
    .replace("=", " equals ")
    .replace("(", " open bracket ")
    .replace(")", " close bracket ")
    .trim().replace(Regex(" +"), " ")

private enum class FlashState { CONFIG, FLASHING, ANSWER, RESULT }

@Composable
fun WorkingMemoryScreen(
    onPractice: () -> Unit,
    profile: UserProfileEntity,
    onGrantBonus: (coins: Int, xp: Int, solved: Int, workoutBit: Int, toast: String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(WorkingMemoryTab.FLASH_ANZAN) }

    // Flash Anzan state
    var paceMs by remember { mutableIntStateOf(950) }
    var countNumbers by remember { mutableIntStateOf(6) }
    var twoDigitMode by remember { mutableStateOf(false) }
    var flashState by remember { mutableStateOf(FlashState.CONFIG) }
    var sequence by remember { mutableStateOf<List<Int>>(emptyList()) }
    var flashStep by remember { mutableIntStateOf(-1) }
    var flashBlankGap by remember { mutableStateOf(false) }
    var flashInput by remember { mutableStateOf("") }
    var flashStreak by remember { mutableIntStateOf(0) }
    var flashLastCorrect by remember { mutableStateOf(false) }

    // Audio TTS state
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateAsState()
    val resumed = lifecycleState == Lifecycle.State.RESUMED
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var audioActive by remember { mutableStateOf(false) }
    var audioDifficulty by remember { mutableStateOf(Difficulty.EASY) }
    var eyesFreeHidden by remember { mutableStateOf(true) }
    var peekEquation by remember { mutableStateOf(false) }
    val audioGenerator = remember { MathQuestionGenerator() }
    var audioQuestion by remember {
        mutableStateOf(MathQuestion(0, "14 + 9", 23, OperationType.ADD, 1))
    }
    var audioInput by remember { mutableStateOf("") }
    var audioFeedback by remember { mutableStateOf<Boolean?>(null) }
    var audioSolved by remember { mutableIntStateOf(0) }

    fun speakQuestion(q: MathQuestion) {
        if (!ttsReady || lifecycle.currentState != Lifecycle.State.RESUMED) return
        val spoken = spokenArithmetic(q.expression)
        ttsEngine?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "numspark_q_${q.id}")
    }

    fun nextAudioQuestion() {
        val q = audioGenerator.nextQuestion(
            difficulty = audioDifficulty,
            operationFilter = OperationType.MIXED,
            tier = 1,
            allowReview = false
        )
        audioQuestion = q
        audioInput = ""
        audioFeedback = null
        peekEquation = false
    }

    fun finishAudioSession() {
        if (!audioActive) return
        audioActive = false
        ttsEngine?.stop()
        if (audioSolved > 0) {
            val coins = GameCatalog.trainingCoins(audioSolved * 2, audioSolved, warmup = false)
            onGrantBonus(
                coins,
                audioSolved * 4,
                audioSolved,
                1,
                "Audio session saved! +${coins}c"
            )
        }
    }

    // Lazy TTS lifecycle: only initialize TextToSpeech when Audio Drill tab is active
    DisposableEffect(context, activeTab) {
        if (activeTab != WorkingMemoryTab.AUDIO_DRILL) {
            ttsReady = false
            ttsEngine = null
            onDispose { }
        } else {
            val main = android.os.Handler(android.os.Looper.getMainLooper())
            var disposed = false
            val engine = runCatching {
                TextToSpeech(context.applicationContext) { status ->
                    main.post {
                        if (!disposed && status == TextToSpeech.SUCCESS) {
                            ttsReady = runCatching {
                                (ttsEngine?.setLanguage(Locale.US) ?: -1) >= 0
                            }.getOrDefault(false)
                        }
                    }
                }
            }.getOrNull()
            ttsEngine = engine
            onDispose {
                disposed = true
                engine?.stop()
                engine?.shutdown()
                ttsEngine = null
                ttsReady = false
            }
        }
    }

    AutoPauseOnBackground(
        enabled = flashState == FlashState.FLASHING || audioActive,
        onPause = {
            ttsEngine?.stop()
            if (flashState == FlashState.FLASHING) {
                flashState = FlashState.CONFIG
            }
        }
    )

    fun startFlashRun() {
        val list = List(countNumbers) {
            if (twoDigitMode) Random.nextInt(11, 59) else Random.nextInt(2, 10)
        }
        sequence = list
        flashStep = -1
        flashBlankGap = false
        flashInput = ""
        flashState = FlashState.FLASHING
        SoundEffectEngine.playSprintStart()
    }

    // Flash Anzan sequencer coroutine
    LaunchedEffect(flashState, sequence) {
        if (flashState != FlashState.FLASHING) return@LaunchedEffect
        delay(450L)
        for (i in sequence.indices) {
            flashBlankGap = false
            flashStep = i
            SoundEffectEngine.playTap()
            delay((paceMs * 0.78f).toLong().coerceAtLeast(320L))
            flashBlankGap = true
            delay((paceMs * 0.22f).toLong().coerceAtLeast(110L))
        }
        flashState = FlashState.ANSWER
    }

    // Audio drill auto-advance
    LaunchedEffect(audioActive, audioQuestion, ttsReady, resumed) {
        if (audioActive && resumed && ttsReady && audioFeedback == null) speakQuestion(audioQuestion)
    }
    AudioAdvance(audioFeedback, audioActive, lifecycle) {
        if (audioActive && lifecycle.currentState == Lifecycle.State.RESUMED) {
            if (audioSolved >= GameCatalog.MAX_TRAINING_SOLVES) finishAudioSession()
            else nextAudioQuestion()
        }
    }

    BackHandler {
        when {
            activeTab == WorkingMemoryTab.FLASH_ANZAN && flashState != FlashState.CONFIG -> {
                flashState = FlashState.CONFIG
            }
            activeTab == WorkingMemoryTab.AUDIO_DRILL && audioActive -> {
                finishAudioSession()
            }
            else -> onBack()
        }
    }

    AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.sky) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp)
                .testTag("working_memory_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        SoundEffectEngine.playTap()
                        if (activeTab == WorkingMemoryTab.AUDIO_DRILL && audioActive) {
                            finishAudioSession()
                        } else {
                            ttsEngine?.stop()
                        }
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("working_memory_back")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "WORKING MEMORY LAB",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.skyDeep
                    )
                    Text(
                        text = "Flash & Audio",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Tab Switcher (hidden only while actively flashing or in live answer)
            if (flashState == FlashState.CONFIG && !audioActive) {
                SegmentedControl(
                    options = WorkingMemoryTab.entries,
                    selected = activeTab,
                    labelFor = { it.label },
                    tagFor = { "wm_tab_${it.name.lowercase()}" },
                    onSelect = {
                        SoundEffectEngine.playTap()
                        activeTab = it
                    }
                )
            }

            if (activeTab == WorkingMemoryTab.FLASH_ANZAN) {
                when (flashState) {
                    FlashState.CONFIG -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ObsidianHeroCard(
                                glowColor = palette.sky,
                                contentPadding = PaddingValues(22.dp)
                            ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "FLASH ANZAN · MENTAL SUM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = palette.sky
                                )
                                Text(
                                    text = "Hold the running total in your head.",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = BricolageFontFamily
                                    ),
                                    color = palette.heroInk
                                )
                                Text(
                                    text = "$countNumbers numbers · ${paceMs / 1000.0}s per flash · ${if (twoDigitMode) "2-digit" else "1-digit"}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = palette.heroMutedInk
                                )
                                Spacer(Modifier.height(6.dp))
                                ChunkyButton(
                                    text = "Start Flash Sequence",
                                    leadingIcon = Icons.Rounded.PlayArrow,
                                    containerColor = palette.heroAccent,
                                    contentColor = palette.onHeroAccent,
                                    onClick = ::startFlashRun,
                                    testTag = "start_flash_anzan_btn",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        CleanCard(contentPadding = PaddingValues(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(
                                    text = "FLASH SPEED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SegmentedControl(
                                    options = listOf(600, 950, 1250, 1600),
                                    selected = paceMs,
                                    labelFor = { "${it / 1000.0}s" },
                                    onSelect = {
                                        SoundEffectEngine.playTap()
                                        paceMs = it
                                    }
                                )

                                Text(
                                    text = "NUMBERS PER RUN",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SegmentedControl(
                                    options = listOf(5, 7, 10),
                                    selected = countNumbers,
                                    labelFor = { "$it nums" },
                                    onSelect = {
                                        SoundEffectEngine.playTap()
                                        countNumbers = it
                                    }
                                )

                                Text(
                                    text = "DIGIT SIZE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SegmentedControl(
                                    options = listOf(false, true),
                                    selected = twoDigitMode,
                                    labelFor = { if (it) "2-Digit (11–58)" else "1-Digit (2–9)" },
                                    onSelect = {
                                        SoundEffectEngine.playTap()
                                        twoDigitMode = it
                                    }
                                )
                            }
                        }
                        }
                    }

                    FlashState.FLASHING -> {
                        ObsidianHeroCard(
                            glowColor = palette.sky,
                            contentPadding = PaddingValues(28.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (flashStep < 0) "GET READY…" else "FLASH ${flashStep + 1} OF ${sequence.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 1.sp
                                    ),
                                    color = palette.heroAccent
                                )

                                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
                                    AnimatedContent(
                                        targetState = if (flashBlankGap || flashStep < 0) "" else sequence[flashStep].toString(),
                                        transitionSpec = {
                                            (scaleIn(tween(120), initialScale = 0.85f) + fadeIn(tween(110)))
                                                .togetherWith(fadeOut(tween(80)))
                                        },
                                        label = "anzan_flash"
                                    ) { display ->
                                        Text(
                                            text = display.ifEmpty { "·" },
                                            style = MaterialTheme.typography.displayLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 84.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (display.isEmpty()) palette.heroMutedInk.copy(alpha = 0.35f) else palette.heroInk
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sequence.indices.forEach { idx ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (idx == flashStep) 10.dp else 7.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        idx < flashStep -> palette.heroAccent
                                                        idx == flashStep -> palette.amber
                                                        else -> Color.White.copy(alpha = 0.16f)
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FlashState.ANSWER -> {
                        val expectedSum = sequence.sum()
                        ObsidianHeroCard(
                            glowColor = palette.emerald,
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
                                    text = "ENTER RUNNING TOTAL",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 1.sp
                                    ),
                                    color = palette.heroAccent
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = flashInput.ifEmpty { "—" },
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 56.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.heroInk
                                )
                            }
                        }

                        CleanSpeedNumpad(
                            onDigit = { d ->
                                if (flashInput.length < 5) flashInput += d
                            },
                            onBackspace = { if (flashInput.isNotEmpty()) flashInput = flashInput.dropLast(1) },
                            onClear = { flashInput = "" },
                            onSubmit = {
                                if (flashState != FlashState.ANSWER || flashInput.isEmpty()) return@CleanSpeedNumpad
                                flashState = FlashState.RESULT
                                val ok = flashInput.toIntOrNull() == expectedSum
                                flashLastCorrect = ok
                                if (ok) {
                                    flashStreak++
                                    SoundEffectEngine.playVictory()
                                    val rewardCoins = if (twoDigitMode) 24 else 14
                                    onGrantBonus(rewardCoins, 25, 1, 1, null)
                                } else {
                                    onPractice()
                                    flashStreak = 0
                                    SoundEffectEngine.playWrong()
                                }
                            },
                            autoSubmitEnabled = false,
                            hapticsEnabled = profile.hapticsEnabled
                        )
                    }

                    FlashState.RESULT -> {
                        val expectedSum = sequence.sum()
                        ObsidianHeroCard(
                            glowColor = if (flashLastCorrect) palette.success else palette.coral,
                            contentPadding = PaddingValues(26.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    if (flashLastCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = if (flashLastCorrect) palette.success else palette.coral,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = if (flashLastCorrect) "Spot On! ($flashStreak× streak)" else "Answer was $expectedSum",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = BricolageFontFamily),
                                    color = palette.heroInk,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = sequence.joinToString(" + ") + " = $expectedSum",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = palette.heroMutedInk,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                ChunkyButton(
                                    text = "Next Sequence",
                                    leadingIcon = Icons.Rounded.Refresh,
                                    containerColor = palette.heroAccent,
                                    contentColor = palette.onHeroAccent,
                                    onClick = ::startFlashRun,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                ChunkyButton(
                                    text = "Adjust Speed",
                                    containerColor = palette.heroSurfaceElevated,
                                    contentColor = palette.heroInk,
                                    onClick = { flashState = FlashState.CONFIG },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            } else {
                // Eyes-free audio drill (TextToSpeech)
                if (!audioActive) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ObsidianHeroCard(
                            glowColor = palette.emerald,
                            contentPadding = PaddingValues(22.dp)
                        ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "AUDITORY MENTAL MATH",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.heroAccent
                            )
                            Text(
                                text = "Hear the problem, compute by ear.",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = BricolageFontFamily
                                ),
                                color = palette.heroInk
                            )
                            Text(
                                text = "Builds true auditory working memory without visual crutches. Tap Replay anytime or toggle Peek if you need a glance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.heroMutedInk
                            )
                            Spacer(Modifier.height(6.dp))
                            ChunkyButton(
                                text = "Start Audio Drill",
                                leadingIcon = Icons.AutoMirrored.Rounded.VolumeUp,
                                containerColor = palette.heroAccent,
                                contentColor = palette.onHeroAccent,
                                onClick = {
                                    audioSolved = 0
                                    audioActive = true
                                    nextAudioQuestion()
                                },
                                testTag = "start_audio_drill_btn",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    CleanCard(contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "DIFFICULTY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SegmentedControl(
                                options = listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD),
                                selected = audioDifficulty,
                                labelFor = { it.label },
                                onSelect = {
                                    SoundEffectEngine.playTap()
                                    audioDifficulty = it
                                }
                            )
                            Text(
                                text = "DISPLAY MODE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SegmentedControl(
                                options = listOf(true, false),
                                selected = eyesFreeHidden,
                                labelFor = { if (it) "Eyes-Free (Hidden)" else "Audio + Visual" },
                                onSelect = {
                                    SoundEffectEngine.playTap()
                                    eyesFreeHidden = it
                                }
                            )
                        }
                    }
                    }
                } else {
                    val targetStr = audioQuestion.correctAnswer.toString()
                    ObsidianHeroCard(
                        glowColor = when (audioFeedback) {
                            true -> palette.success
                            false -> palette.coral
                            null -> palette.emerald
                        },
                        contentPadding = PaddingValues(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SOLVED: $audioSolved",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.heroAccent
                                )
                                Surface(
                                    onClick = ::finishAudioSession,
                                    shape = RoundedCornerShape(50),
                                    color = palette.heroSurfaceElevated
                                ) {
                                    Text(
                                        text = "Finish",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.heroInk,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val showText = !ttsReady || !eyesFreeHidden || peekEquation || audioFeedback != null
                                if (showText) {
                                    Text(
                                        text = audioQuestion.expression,
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.heroInk,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    Surface(
                                        onClick = { speakQuestion(audioQuestion) },
                                        shape = CircleShape,
                                        color = palette.heroSurfaceElevated,
                                        border = BorderStroke(1.dp, palette.heroAccent.copy(alpha = 0.45f)),
                                        modifier = Modifier.size(84.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = "Replay spoken question",
                                                tint = palette.heroAccent,
                                                modifier = Modifier.size(38.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Tap speaker to replay",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.heroMutedInk
                                    )
                                }

                                Text(
                                    text = audioInput.ifEmpty { "—" },
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = when (audioFeedback) {
                                        true -> palette.success
                                        false -> palette.coral
                                        null -> palette.heroAccent
                                    }
                                )

                                if (audioFeedback == false) {
                                    Text(
                                        text = "${audioQuestion.expression} = ${audioQuestion.correctAnswer}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = palette.amber
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    onClick = { speakQuestion(audioQuestion) },
                                    shape = RoundedCornerShape(50),
                                    color = palette.heroSurfaceElevated
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = null,
                                            tint = palette.heroInk,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text("Repeat", color = palette.heroInk, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (eyesFreeHidden) {
                                    Surface(
                                        onClick = { peekEquation = !peekEquation },
                                        shape = RoundedCornerShape(50),
                                        color = palette.heroSurfaceElevated
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                if (peekEquation) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = null,
                                                tint = palette.heroInk,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                if (peekEquation) "Hide" else "Peek",
                                                color = palette.heroInk,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CleanSpeedNumpad(
                        onDigit = { d ->
                            if (audioFeedback != null || audioInput.length >= 6) return@CleanSpeedNumpad
                            val next = audioInput + d
                            audioInput = next
                            if (profile.autoSubmitEnabled) {
                                if (next == targetStr) {
                                    audioFeedback = true
                                    audioSolved++
                                    SoundEffectEngine.playCorrect(audioSolved)
                                } else if (next.length >= targetStr.length) {
                                    audioFeedback = false
                                    onPractice()
                                    SoundEffectEngine.playWrong()
                                }
                            }
                        },
                        onBackspace = { if (audioFeedback == null && audioInput.isNotEmpty()) audioInput = audioInput.dropLast(1) },
                        onClear = { if (audioFeedback == null) audioInput = "" },
                        onSubmit = {
                            if (audioFeedback == null && audioInput.isNotEmpty()) {
                                val ok = audioInput == targetStr
                                audioFeedback = ok
                                if (ok) {
                                    audioSolved++
                                    SoundEffectEngine.playCorrect(audioSolved)
                                } else {
                                    onPractice()
                                    SoundEffectEngine.playWrong()
                                }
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
internal fun AudioAdvance(feedback: Boolean?, active: Boolean, lifecycle: Lifecycle, advance: () -> Unit) {
    val currentAdvance by androidx.compose.runtime.rememberUpdatedState(advance)
    LaunchedEffect(feedback, active, lifecycle) {
        if (!active || feedback == null) return@LaunchedEffect
        var advanced = false
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!advanced) {
                delay(if (feedback) 650L else 1300L)
                if (lifecycle.currentState == Lifecycle.State.RESUMED) {
                    advanced = true
                    currentAdvance()
                }
            }
        }
    }
}
