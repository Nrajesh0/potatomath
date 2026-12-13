package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.data.model.ExamPracticeProblem
import com.example.data.model.ExamTrickLesson
import com.example.data.model.ExamTricksCatalog
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class DojoStage { LIST, WALKTHROUGH, PRACTICE }

@Composable
fun ExamDojoScreen(
    profile: UserProfileEntity,
    onCompleteLesson: (lessonId: String, title: String, rewardCoins: Int, rewardXp: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current
    val completedIds = remember(profile.completedLessonIds) {
        ExamTricksCatalog.parseCompletedIds(profile.completedLessonIds)
    }

    var selectedTag by remember { mutableStateOf("All") }
    var activeLesson by remember { mutableStateOf<ExamTrickLesson?>(null) }
    var stage by remember { mutableStateOf(DojoStage.LIST) }

    // Walkthrough state
    var stepIndex by remember { mutableIntStateOf(0) }

    // Practice state (4 problems to lock in the trick)
    val practiceTotal = 4
    var practiceIndex by remember { mutableIntStateOf(0) }
    var practiceProblem by remember { mutableStateOf<ExamPracticeProblem?>(null) }
    var typedInput by remember { mutableStateOf("") }
    var showHint by remember { mutableStateOf(false) }
    var feedbackState by remember { mutableStateOf<Boolean?>(null) }
    var mascotNonce by remember { mutableIntStateOf(0) }
    val rng = remember { Random.Default }
    val usedPracticeExpressions = remember { mutableSetOf<String>() }

    fun nextUniquePractice(lesson: ExamTrickLesson): ExamPracticeProblem {
        var candidate = lesson.generatePractice(rng)
        repeat(30) {
            if (!usedPracticeExpressions.contains(candidate.expression)) {
                usedPracticeExpressions.add(candidate.expression)
                return candidate
            }
            candidate = lesson.generatePractice(rng)
        }
        usedPracticeExpressions.add(candidate.expression)
        return candidate
    }

    fun openLesson(lesson: ExamTrickLesson) {
        SoundEffectEngine.playLessonStep()
        activeLesson = lesson
        stepIndex = 0
        stage = DojoStage.WALKTHROUGH
    }

    fun startPractice(lesson: ExamTrickLesson) {
        SoundEffectEngine.playTap()
        usedPracticeExpressions.clear()
        practiceIndex = 0
        typedInput = ""
        showHint = false
        feedbackState = null
        practiceProblem = nextUniquePractice(lesson)
        stage = DojoStage.PRACTICE
    }

    BackHandler {
        when (stage) {
            DojoStage.LIST -> onBack()
            DojoStage.WALKTHROUGH -> {
                stage = DojoStage.LIST
                activeLesson = null
            }
            DojoStage.PRACTICE -> {
                stage = DojoStage.WALKTHROUGH
            }
        }
    }

    LaunchedEffect(feedbackState) {
        if (feedbackState != null) {
            delay(360L)
            feedbackState = null
        }
    }

    AtmosphericScreenCanvas(
        modifier = modifier.testTag("exam_dojo_screen"),
        auraColor = palette.emerald
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 18.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = {
                            SoundEffectEngine.playTap()
                            when (stage) {
                                DojoStage.LIST -> onBack()
                                DojoStage.WALKTHROUGH -> {
                                    stage = DojoStage.LIST
                                    activeLesson = null
                                }
                                DojoStage.PRACTICE -> stage = DojoStage.WALKTHROUGH
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("exam_dojo_back_btn")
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
                            text = when (stage) {
                                DojoStage.LIST -> "Exam Dojo"
                                DojoStage.WALKTHROUGH -> activeLesson?.title ?: "Lesson"
                                DojoStage.PRACTICE -> "Lock-In Drill · ${practiceIndex + 1}/$practiceTotal"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (stage) {
                                DojoStage.LIST -> "Competitive math shortcuts"
                                DojoStage.WALKTHROUGH -> activeLesson?.examTag ?: ""
                                DojoStage.PRACTICE -> activeLesson?.title ?: ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Surface(shape = RoundedCornerShape(10.dp), color = palette.emeraldSoft) {
                    Text(
                        text = "${completedIds.size}/${ExamTricksCatalog.lessons.size}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = palette.emeraldDeep,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            when (stage) {
                DojoStage.LIST -> {
                    val tags = listOf("All", "Core", "Tactical", "Master", "CAT / GMAT", "SSC / QUANT", "OLYMPIAD")
                    val filtered = remember(selectedTag) {
                        when (selectedTag) {
                            "All" -> ExamTricksCatalog.lessons
                            "Core", "Tactical", "Master" -> ExamTricksCatalog.lessons.filter { it.tier.label == selectedTag }
                            else -> ExamTricksCatalog.lessons.filter { it.examTag == selectedTag }
                        }
                    }
                    val masteryFrac = completedIds.size.toFloat() / ExamTricksCatalog.lessons.size.coerceAtLeast(1)

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Mastery Hero Banner
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = if (palette.isSpatialGlass) palette.glassCardSurface else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.2.dp, palette.emerald.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    palette.emerald.copy(alpha = if (palette.isDark) 0.18f else 0.10f),
                                                    palette.indigo.copy(alpha = if (palette.isDark) 0.12f else 0.05f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                        .padding(16.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            MascotAvatar2D(
                                                mascotId = profile.equippedMascotId,
                                                mood = PipMood.FOCUSED,
                                                hatId = profile.equippedHatId,
                                                colorId = profile.equippedColorId,
                                                fxId = profile.equippedFxId,
                                                size = 64.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Competitive Speed Vault",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = BricolageFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Master all ${ExamTricksCatalog.lessons.size} shortcuts (60–145 Coins by tier).",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { masteryFrac },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = palette.emerald,
                                            trackColor = palette.subtleSurface,
                                            strokeCap = StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }

                        // Filter chips
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(tags) { tag ->
                                    val isSel = selectedTag == tag
                                    val chipSelBg = if (palette.isSpatialGlass && palette.dockActiveBg != Color.Unspecified) {
                                        palette.dockActiveBg
                                    } else palette.heroSurface
                                    val chipSelInk = if (palette.isSpatialGlass && palette.dockActiveInk != Color.Unspecified) {
                                        palette.dockActiveInk
                                    } else palette.heroInk
                                    val chipUnselBg = if (palette.isSpatialGlass) palette.glassCardSurface else MaterialTheme.colorScheme.surface
                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            selectedTag = tag
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = if (isSel) chipSelBg else chipUnselBg,
                                        border = if (isSel) null else BorderStroke(1.dp, palette.border),
                                        shadowElevation = if (palette.isDark || palette.isSpatialGlass || isSel) 0.dp else 1.dp,
                                        modifier = Modifier.testTag("dojo_filter_${tag.lowercase().replace(" ", "_")}")
                                    ) {
                                        Text(
                                            text = tag,
                                            color = if (isSel) chipSelInk else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Lesson cards
                        items(filtered, key = { it.id }) { lesson ->
                            val isMastered = completedIds.contains(lesson.id)
                            val lessonAccent = Color(lesson.accentHex)
                            val darkSafeAccent = Color(
                                red = lessonAccent.red * 0.42f + 0.58f,
                                green = lessonAccent.green * 0.42f + 0.58f,
                                blue = lessonAccent.blue * 0.42f + 0.58f
                            )
                            Surface(
                                onClick = { openLesson(lesson) },
                                shape = RoundedCornerShape(22.dp),
                                color = if (palette.isSpatialGlass) palette.glassCardSurface else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isMastered) 1.4.dp else 1.dp,
                                    color = if (isMastered) palette.success.copy(alpha = 0.55f) else palette.border
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dojo_lesson_${lesson.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = lessonAccent.copy(alpha = if (palette.isDark) 0.24f else 0.14f)
                                            ) {
                                                Text(
                                                    text = lesson.examTag,
                                                    color = if (palette.isDark) darkSafeAccent else palette.indigoDeep,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            val tierCol = Color(lesson.tier.accentHex)
                                            val darkSafeTier = Color(
                                                red = tierCol.red * 0.42f + 0.58f,
                                                green = tierCol.green * 0.42f + 0.58f,
                                                blue = tierCol.blue * 0.42f + 0.58f
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = tierCol.copy(alpha = if (palette.isDark) 0.24f else 0.14f)
                                            ) {
                                                Text(
                                                    text = lesson.tier.label,
                                                    color = if (palette.isDark) darkSafeTier else MaterialTheme.colorScheme.onSurface,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (palette.isSpatialGlass) palette.glassSubtleSurface else palette.subtleSurface
                                            ) {
                                                Text(
                                                    text = lesson.speedGainLabel,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        if (isMastered) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Mastered",
                                                tint = palette.success,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MonetizationOn,
                                                    contentDescription = null,
                                                    tint = if (palette.isDark) palette.amber else palette.amberDeep,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "+${lesson.rewardCoins}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.ExtraBold
                                                    ),
                                                    color = palette.amberDeep
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = lesson.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = lesson.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = palette.subtleSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = lesson.exampleProblem,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = palette.emeraldDeep,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                DojoStage.WALKTHROUGH -> {
                    val lesson = activeLesson ?: return@Column
                    val totalSteps = lesson.steps.size
                    val currentStep = lesson.steps[stepIndex.coerceIn(0, totalSteps - 1)]

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Formula Banner
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.skySoft,
                                border = BorderStroke(1.dp, palette.sky.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "FORMULA · ${lesson.tier.label.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = palette.skyDeep
                                        )
                                        Text(
                                            text = "+${lesson.rewardCoins} Coins",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = palette.amberDeep
                                        )
                                    }
                                    Text(
                                        text = lesson.formula,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Step progress indicators
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repeat(totalSteps) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (idx <= stepIndex) palette.emerald else palette.subtleSurface
                                            )
                                    )
                                }
                            }

                            // Animated Step Card
                            AnimatedContent(
                                targetState = stepIndex,
                                transitionSpec = {
                                    (slideInHorizontally { it / 3 } + fadeIn(tween(220))) togetherWith
                                        (slideOutHorizontally { -it / 3 } + fadeOut(tween(160)))
                                },
                                label = "dojo_step_card"
                            ) { idx ->
                                val s = lesson.steps[idx]
                                CleanCard(
                                    borderColor = palette.emerald.copy(alpha = 0.35f),
                                    contentPadding = PaddingValues(20.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = palette.emeraldSoft) {
                                        Text(
                                            text = "STEP ${idx + 1} OF $totalSteps",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = palette.emeraldDeep,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = s.stepTitle,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = palette.subtleSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = s.mathDisplay,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 18.sp
                                            ),
                                            color = palette.emeraldDeep,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = palette.amber,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Text(
                                            text = s.takeaway,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Step Controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (stepIndex > 0) {
                                ChunkyButton(
                                    text = "Prev",
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    lipColor = palette.border,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        stepIndex--
                                    },
                                    testTag = "dojo_prev_step_btn",
                                    modifier = Modifier.weight(0.4f)
                                )
                            }
                            if (stepIndex < totalSteps - 1) {
                                ChunkyButton(
                                    text = "Next Step",
                                    leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                    onClick = {
                                        SoundEffectEngine.playLessonStep()
                                        stepIndex++
                                    },
                                    testTag = "dojo_next_step_btn",
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                ChunkyButton(
                                    text = "Practice 4 Drills",
                                    leadingIcon = Icons.Rounded.PlayArrow,
                                    onClick = { startPractice(lesson) },
                                    testTag = "dojo_start_practice_btn",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                DojoStage.PRACTICE -> {
                    val lesson = activeLesson ?: return@Column
                    val prob = practiceProblem ?: return@Column
                    val stageBorder by animateColorAsState(
                        targetValue = when (feedbackState) {
                            true -> palette.success
                            false -> palette.coral
                            null -> palette.border
                        },
                        animationSpec = tween(160),
                        label = "dojo_prac_border"
                    )

                    fun checkSubmission(candidate: String, autoCheck: Boolean) {
                        if (stage != DojoStage.PRACTICE || practiceProblem !== prob) return
                        val parsed = candidate.toIntOrNull() ?: return
                        if (parsed == prob.answer) {
                            feedbackState = true
                            mascotNonce++
                            SoundEffectEngine.playCorrect(practiceIndex + 1)
                            if (profile.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            typedInput = ""
                            showHint = false
                            if (practiceIndex + 1 >= practiceTotal) {
                                onCompleteLesson(lesson.id, lesson.title, lesson.rewardCoins, lesson.rewardXp)
                                stage = DojoStage.LIST
                                activeLesson = null
                            } else {
                                practiceIndex++
                                practiceProblem = nextUniquePractice(lesson)
                            }
                        } else if (!autoCheck || candidate.length >= prob.answer.toString().length) {
                            feedbackState = false
                            showHint = true
                            SoundEffectEngine.playWrong()
                            typedInput = ""
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Progress pips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repeat(practiceTotal) { i ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                when {
                                                    i < practiceIndex -> palette.emerald
                                                    i == practiceIndex -> palette.sky
                                                    else -> palette.subtleSurface
                                                }
                                            )
                                    )
                                }
                            }

                            MascotAvatar2D(
                                mascotId = profile.equippedMascotId,
                                mood = when (feedbackState) {
                                    true -> PipMood.CHEER
                                    false -> PipMood.OOPS
                                    null -> PipMood.FOCUSED
                                },
                                hatId = profile.equippedHatId,
                                colorId = profile.equippedColorId,
                                fxId = profile.equippedFxId,
                                size = 76.dp,
                                reactionNonce = mascotNonce
                            )

                            CleanCard(
                                borderColor = stageBorder,
                                cornerRadius = 26.dp,
                                contentPadding = PaddingValues(vertical = 22.dp, horizontal = 18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = prob.expression,
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.subtleSurface,
                                        border = BorderStroke(1.2.dp, palette.emerald.copy(alpha = 0.45f)),
                                        modifier = Modifier.width(160.dp)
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

                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            showHint = !showHint
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = palette.amberSoft,
                                        modifier = Modifier.testTag("dojo_hint_toggle")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Rounded.Lightbulb, null, tint = palette.amber, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = if (showHint) prob.stepHint else "Show Shortcut Hint",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = palette.amberDeep
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        CleanSpeedNumpad(
                            onDigit = { d ->
                                if (typedInput.length < 6) {
                                    SoundEffectEngine.playTap()
                                    val next = typedInput + d
                                    typedInput = next
                                    if (profile.autoSubmitEnabled && next.length >= prob.answer.toString().length) {
                                        checkSubmission(next, autoCheck = true)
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
                            onSubmit = { checkSubmission(typedInput, autoCheck = false) },
                            autoSubmitEnabled = profile.autoSubmitEnabled,
                            hapticsEnabled = profile.hapticsEnabled
                        )
                    }
                }
            }
        }
    }
}
