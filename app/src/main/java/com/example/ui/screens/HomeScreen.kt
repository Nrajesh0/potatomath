package com.example.ui.screens

import com.example.data.repository.canClaimStreak
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.audio.SoundEffectEngine
import com.example.data.local.DailyMissionEntity
import com.example.data.local.OperationStatEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.CompanionVoice
import com.example.data.model.Difficulty
import com.example.data.model.GameCatalog
import com.example.data.model.OperationType
import com.example.ui.components.AppTabHeader
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.drawLunarSky
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.PipMood
import com.example.ui.components.QuickReferenceModalSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SettingsGearButton
import com.example.ui.components.StoreHeaderButton
import com.example.ui.components.StreakDailyPulseCard
import com.example.ui.components.UnifiedDailyGoalsCard
import com.example.ui.components.UnifiedStatusPill
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.viewmodel.QuickDrillConfig
import kotlinx.coroutines.delay

private enum class GoalsTab(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    giftShortcut: (@Composable () -> Unit)? = null,
    leagueShortcut: (@Composable () -> Unit)? = null,
    backupStatus: (@Composable () -> Unit)? = null,
    profile: UserProfileEntity,
    quickConfig: QuickDrillConfig,
    dailyMissions: List<DailyMissionEntity>,
    weeklyMissions: List<DailyMissionEntity>,
    operationStats: List<OperationStatEntity>,
    heatmapActivity: Map<Long, Int>,
    claimedChestIds: Set<String>,
    completedLessonCount: Int,
    totalLessonCount: Int,
    todayEpochDay: Long,
    showStreakReward: Boolean,
    onClaimStreakReward: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onSelectOperation: (OperationType) -> Unit,
    onStartSpeedDrill: () -> Unit,
    onStartSurvival: () -> Unit,
    onStartDailyChallenge: () -> Unit,
    onStartSmartDrill: (OperationType) -> Unit,
    onOpenExamDojo: () -> Unit,
    onOpenCustomLab: () -> Unit,
    onOpenGamesTab: () -> Unit,
    onOpenStudioTab: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenMemoryVault: () -> Unit = {},
    onOpenMistakeNotebook: () -> Unit = {},
    onStartDailyWarmup: () -> Unit = {},
    unlockedRewardIds: Set<String> = emptySet(),
    masteredMemoryCount: Int = 0,
    activeMistakeCount: Int = 0,
    onClaimDailyChest: (tier: Int, title: String, coins: Int, xp: Int) -> Unit,
    onHighFiveMascot: () -> Unit,
    onClaimMission: (DailyMissionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current
    val (level, _) = GameCatalog.calculateLevelFromXp(profile.xp)
    val (bondLevel, bondProgress) = GameCatalog.calculateMascotBond(profile.mascotBondXp)
    val equippedTitle = GameCatalog.rewards.firstOrNull { it.id == profile.equippedTitleId }?.name ?: "Spark Rookie"
    val activeMascot = GameCatalog.getMascotById(profile.equippedMascotId)
    var showBondRewards by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showBondRewards) BondRewardsDialog(activeMascot.id, activeMascot.name, profile.mascotBondXp) {
        showBondRewards = false
    }
    val rawMascotAccent = Color(activeMascot.accentHex)
    val dailyGiftReady = profile.lastMascotGiftDay != todayEpochDay

    val smartTargetOp = remember(operationStats) {
        val eligible = operationStats.filter { it.totalAttempts >= 3 }
        val weakest = eligible.minWithOrNull(
            compareBy<OperationStatEntity> { it.correctAttempts.toDouble() / it.totalAttempts.coerceAtLeast(1) }
                .thenByDescending { it.totalResponseMs.toDouble() / it.totalAttempts.coerceAtLeast(1) }
        )
        OperationType.entries.firstOrNull { it.name == weakest?.operation } ?: OperationType.MIXED
    }

    var ambientSeed by remember { mutableIntStateOf(profile.totalSolved % 5) }
    var trickNonce by remember { mutableIntStateOf(0) }
    var speechLine by remember(activeMascot.id, profile.displayName) {
        mutableStateOf(
            CompanionVoice.homeGreeting(
                mascotId = activeMascot.id,
                userName = profile.displayName,
                streak = profile.currentStreak,
                totalSolved = profile.totalSolved
            )
        )
    }
    var selectedGoalsTab by remember { mutableStateOf(GoalsTab.DAILY) }
    var showSprintSetupSheet by remember { mutableStateOf(false) }
    var showQuickRefSheet by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, activeMascot.id, profile.displayName, trickNonce) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(11_000L)
                ambientSeed++
                speechLine = CompanionVoice.ambientThought(
                    mascotId = activeMascot.id,
                    userName = profile.displayName,
                    seed = ambientSeed,
                    inStudio = false
                )
            }
        }
    }

    val dailyReadyCount = dailyMissions.count { !it.claimed && it.currentCount >= it.targetCount }
    val weeklyReadyCount = weeklyMissions.count { !it.claimed && it.currentCount >= it.targetCount }

    fun triggerCompanionReaction() {
        trickNonce++
        if (profile.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        SoundEffectEngine.playMascotJoy(trickNonce, activeMascot.id)
        speechLine = CompanionVoice.playfulReply(
            mascotId = activeMascot.id,
            userName = profile.displayName,
            nonce = trickNonce
        )
    }

    if (showSprintSetupSheet) {
        SprintSetupModalSheet(
            quickConfig = quickConfig,
            onSelectDuration = onSelectDuration,
            onSelectDifficulty = onSelectDifficulty,
            onSelectOperation = onSelectOperation,
            onStart = {
                showSprintSetupSheet = false
                onStartSpeedDrill()
            },
            onDismiss = { showSprintSetupSheet = false }
        )
    }

    if (showQuickRefSheet) {
        QuickReferenceModalSheet(onDismiss = { showQuickRefSheet = false })
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    AtmosphericScreenCanvas(scrollState = listState, modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            item {
                AppTabHeader(
                    title = "Hi, ${profile.displayName}",
                    subtitle = "Lv $level · $equippedTitle",
                    trailing = {
                        UnifiedStatusPill(
                            coins = profile.sparkCoins,
                            gems = profile.sparkGems,
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenStore()
                            }
                        )
                        StoreHeaderButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenStore()
                            }
                        )
                        SettingsGearButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenSettings()
                            }
                        )
                    }
                )
            }

            if (backupStatus != null) item(key = "backup_status") { backupStatus() }
            if (giftShortcut != null) item(key = "gifts") { giftShortcut() }
            if (leagueShortcut != null) item(key = "league") { leagueShortcut() }

            // Hero companion and speed sprint card
            item {
                ObsidianHeroCard(
                    glowColor = rawMascotAccent,
                    secondaryGlowColor = if (activeMascot.id == "mascot_pip") palette.sky else null,
                    contentPadding = PaddingValues(0.dp), animateStoryArt = bondLevel < LANDSCAPE_LEVEL
                ) {
                    val landscape = bondLevel >= LANDSCAPE_LEVEL
                    val ring = bondLevel >= RING_LEVEL
                    val bannerClock = companionClock(listState, ring)
                    Box(Modifier.fillMaxWidth()) {
                        if (landscape) HomeLandscape(activeMascot.id, bannerClock, Modifier.matchParentSize())
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (landscape) 38.dp else 18.dp),
                                verticalAlignment = if (landscape) Alignment.Top else Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(if (ring) 104.dp else 86.dp)
                                        .then(if (ring) Modifier.signatureRing(activeMascot.id, rawMascotAccent, bannerClock)
                                            else Modifier.clip(RoundedCornerShape(24.dp)).background(palette.heroSurfaceElevated)
                                                .background(Brush.radialGradient(listOf(rawMascotAccent.copy(alpha = .35f), Color.Transparent))))
                                        .testTag("home_mascot_avatar")
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { triggerCompanionReaction() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        if (ring) Modifier.size(100.dp).background(palette.heroSurface, RoundedCornerShape(50)) else Modifier.size(86.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        MascotAvatar2D(
                                            mascotId = profile.equippedMascotId,
                                            mood = PipMood.IDLE,
                                            hatId = profile.equippedHatId,
                                            colorId = profile.equippedColorId,
                                            fxId = profile.equippedFxId,
                                            size = if (ring) 96.dp else 78.dp,
                                            trickNonce = trickNonce
                                        )
                                    }
                                }

                                Spacer(Modifier.width(10.dp))

                                Column(
                                    modifier = Modifier.weight(1f).padding(top = if (landscape) 58.dp else 0.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = activeMascot.name,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = BricolageFontFamily
                                            ),
                                            color = palette.heroInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            onClick = {
                                                triggerCompanionReaction()
                                                onHighFiveMascot()
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = if (dailyGiftReady) palette.amber else palette.heroSurfaceElevated,
                                            modifier = Modifier.testTag("companion_high_five_btn")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.WavingHand,
                                                    contentDescription = "High-five mascot",
                                                    tint = if (dailyGiftReady) Color(0xFF1F1503) else palette.heroInk,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (dailyGiftReady) "+25" else "Cheer",
                                                    color = if (dailyGiftReady) Color(0xFF1F1503) else palette.heroInk,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = if (dailyGiftReady) JetBrainsMonoFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }

                                    AnimatedContent(
                                        targetState = speechLine,
                                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                        label = "speech_anim"
                                    ) { line ->
                                        Text(
                                            text = "“$line”",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.heroMutedInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().testTag("home_bond_rewards")
                                            .clickable(onClickLabel = "View bond rewards") { showBondRewards = true }
                                            .padding(vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LinearProgressIndicator(
                                            progress = { bondProgress },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = palette.heroAccent,
                                            trackColor = Color.White.copy(alpha = 0.14f),
                                            strokeCap = StrokeCap.Round,
                                            gapSize = 0.dp,
                                            drawStopIndicator = {}
                                        )
                                        Text(
                                            text = "Bond $bondLevel ›",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            color = palette.heroMutedInk
                                        )
                                    }
                                }
                            }

                            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
                                Spacer(Modifier.height(16.dp))
                                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                                Spacer(Modifier.height(14.dp))

                                // Live Speed Sprint Control Deck inside Hero
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        DarkGlassChip(
                                            text = "${quickConfig.durationSeconds / 60} min",
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                showSprintSetupSheet = true
                                            }
                                        )
                                        DarkGlassChip(
                                            text = quickConfig.difficulty.label,
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                showSprintSetupSheet = true
                                            }
                                        )
                                        DarkGlassChip(
                                            text = quickConfig.operation.label,
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                showSprintSetupSheet = true
                                            }
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            showSprintSetupSheet = true
                                        },
                                        shape = CircleShape,
                                        color = palette.heroSurfaceElevated,
                                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("customize_sprint_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = "Customize sprint",
                                                tint = palette.heroInk,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(14.dp))

                                ChunkyButton(
                                    text = "Start Speed Sprint",
                                    leadingIcon = Icons.Rounded.PlayArrow,
                                    containerColor = palette.heroAccent,
                                    contentColor = palette.onHeroAccent,
                                    height = 52.dp,
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        onStartSpeedDrill()
                                    },
                                    testTag = "start_speed_drill_button",
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(Modifier.height(10.dp))

                                // Sleek secondary dark-glass row: One-Tap 3-Min Warm-Up + Quick Reference Sheet
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            onStartDailyWarmup()
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = palette.heroSurfaceElevated,
                                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("start_daily_warmup_pill")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.Bolt,
                                                contentDescription = null,
                                                tint = palette.amber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "3-Min Warm-Up",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = palette.heroInk,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            showQuickRefSheet = true
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = palette.heroSurfaceElevated,
                                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f)),
                                        modifier = Modifier.testTag("home_quick_sheet_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.MenuBook,
                                                contentDescription = "Quick reference sheet",
                                                tint = palette.heroAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Cheat Sheet",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = palette.heroInk,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1A. 30-DAY LIMITED FROST EVENT BANNER (Shown while active & unowned)
            val frostOwned = unlockedRewardIds.contains(GameCatalog.FROST_QUEEN_MASCOT_ID)
            val frostDaysLeft = GameCatalog.limitedEventDaysRemaining(
                firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
                todayEpochDay = todayEpochDay
            )
            if (!frostOwned && frostDaysLeft > 0) {
                item(key = "home_limited_frost_event") {
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onOpenStudioTab()
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF07162A),
                        border = BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.52f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_limited_frost_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawWithCache {
                                    val bg = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFF090A30),
                                            Color(0xFF252358),
                                            Color(0xFF143B62)
                                        )
                                    )
                                    val glow = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF38BDF8).copy(alpha = 0.28f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.14f, size.height * 0.5f),
                                        radius = size.width * 0.36f
                                    )
                                    onDrawBehind {
                                        drawRect(brush = bg)
                                        drawRect(brush = glow)
                                        drawLunarSky(0.22f, night = true, banner = true)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(86.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MascotAvatar2D(
                                    mascotId = GameCatalog.FROST_QUEEN_MASCOT_ID,
                                    mood = PipMood.IDLE,
                                    hatId = "hat_none",
                                    colorId = "color_default",
                                    fxId = "fx_none",
                                    size = 86.dp,
                                    animated = true
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFF67E8F9),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "LIMITED · ${frostDaysLeft}D LEFT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = Color(0xFF67E8F9),
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "Freya · Lunar Rider",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "6,000c · Meet Orbit in Studio",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBAE6FD).copy(alpha = 0.86f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF143C5E),
                                border = BorderStroke(0.8.dp, Color(0xFF67E8F9).copy(alpha = 0.4f)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Preview Freya in Studio",
                                        tint = Color(0xFFE0F2FE),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1A-2. LIMITED EDITION AURELIA BANNER (Shown Dec 15 8 AM – Jan 15 while not yet owned)
            val aureliaOwned = unlockedRewardIds.contains(GameCatalog.AURELIA_MASCOT_ID)
            val (aureliaMonth, aureliaDay, aureliaHour) = GameCatalog.currentCalendarDateTime()
            val aureliaDaysLeft = GameCatalog.aureliaBannerDaysRemaining(aureliaMonth, aureliaDay, aureliaHour)
            if (GameCatalog.isAureliaBannerOpenNow(aureliaMonth, aureliaDay, aureliaHour) && !aureliaOwned) {
                item(key = "home_limited_aurelia") {
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onOpenStudioTab()
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF1F1135),
                        border = BorderStroke(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(Color(0xFFFDE68A).copy(alpha = 0.72f), Color(0xFFC084FC).copy(alpha = 0.65f))
                            )
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_limited_aurelia_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawWithCache {
                                    val bg = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFF1A0E2E),
                                            Color(0xFF2D164D),
                                            Color(0xFF3A1D42)
                                        )
                                    )
                                    val glow = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFF59E0B).copy(alpha = 0.28f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.14f, size.height * 0.5f),
                                        radius = size.width * 0.36f
                                    )
                                    onDrawBehind {
                                        drawRect(brush = bg)
                                        drawRect(brush = glow)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF140A24)),
                                contentAlignment = Alignment.Center
                            ) {
                                MascotAvatar2D(
                                    mascotId = GameCatalog.AURELIA_MASCOT_ID,
                                    mood = PipMood.IDLE,
                                    hatId = "hat_sun_diadem",
                                    colorId = "color_default",
                                    fxId = GameCatalog.AURELIA_THEME_LANTERN_NIGHT_ID,
                                    size = 52.dp,
                                    animated = true
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE047),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (GameCatalog.AURELIA_ENFORCE_SCHEDULE_DATES) {
                                            "LIMITED EVENT · ${aureliaDaysLeft}D LEFT"
                                        } else {
                                            "LIMITED EVENT · ${GameCatalog.AURELIA_EVENT_DATE_LABEL}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = Color(0xFFFDE68A),
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "Aurelia · Solstice Blossom",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "5,500 Coins · +25% Rewards + 2 Exclusive UI Themes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE9D5FF).copy(alpha = 0.90f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF4C1D95),
                                border = BorderStroke(0.8.dp, Color(0xFFFDE68A).copy(alpha = 0.55f)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Try Aurelia free in Studio",
                                        tint = Color(0xFFFFFBEB),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showStreakReward && profile.canClaimStreak(todayEpochDay)) {
                item(key = "home_streak_reward_bar") {
                    StreakDailyPulseCard(
                        profile = profile,
                        heatmapActivity = heatmapActivity,
                        todayEpochDay = todayEpochDay,
                        onClaimReward = onClaimStreakReward
                    )
                }
            }

            // Training mode grid
            item {
                val todayMedal = if (profile.dailyChallengeDay == todayEpochDay) profile.dailyChallengeMedal else ""
                val todayBest = if (profile.dailyChallengeDay == todayEpochDay) profile.dailyChallengeBestScore else 0
                val dailyTrailing = when (todayMedal) {
                    "DIAMOND" -> "Diamond"
                    "GOLD" -> "Gold"
                    "SILVER" -> "Silver"
                    "BRONZE" -> "Bronze"
                    else -> if (todayBest > 0) "Best $todayBest" else "2m Seed"
                }
                val dojoFrac = (completedLessonCount.toFloat() / totalLessonCount.coerceAtLeast(1)).coerceIn(0f, 1f)

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Training Deck")

                    // Top row: Exam Dojo tall card paired with Memory Vault & Mistakes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Exam Dojo
                        CleanCard(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenExamDojo()
                            },
                            containerColor = palette.emeraldSoft,
                            contentPadding = PaddingValues(18.dp),
                            modifier = Modifier
                                .weight(1.06f)
                                .fillMaxHeight()
                                .testTag("open_exam_dojo_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.emerald),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.School,
                                            contentDescription = null,
                                            tint = palette.onAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = palette.emeraldDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "$completedLessonCount/$totalLessonCount",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 26.sp
                                        ),
                                        color = palette.emeraldDeep
                                    )
                                    Text(
                                        text = "Exam Dojo",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Speed shortcuts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { dojoFrac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = palette.emerald,
                                        trackColor = if (palette.isSpatialGlass) palette.glassSubtleSurface else palette.subtleSurface,
                                        strokeCap = StrokeCap.Round,
                                        gapSize = 0.dp,
                                        drawStopIndicator = {}
                                    )
                                }
                            }
                        }

                        // Right Column: Memory Vault + Mistake Queue (High-Impact Muscle Memory)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CompactModeBentoTile(
                                title = "Memory Vault",
                                meta = if (masteredMemoryCount > 0) "$masteredMemoryCount instant" else "x², x³, %",
                                icon = Icons.Rounded.GridView,
                                iconTint = palette.skyDeep,
                                iconBg = palette.skySoft,
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onOpenMemoryVault()
                                },
                                testTag = "open_memory_vault_card",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                            CompactModeBentoTile(
                                title = "Mistakes",
                                meta = if (activeMistakeCount > 0) "$activeMistakeCount to fix" else "All clear",
                                icon = Icons.Rounded.Bookmark,
                                iconTint = palette.coral,
                                iconBg = palette.coralSoft,
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onOpenMistakeNotebook()
                                },
                                testTag = "open_mistake_notebook_card",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }

                    // Middle row: Endless and Gauntlet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CompactModeBentoTile(
                            title = "Endless",
                            meta = "3 lives",
                            icon = Icons.Rounded.Favorite,
                            iconTint = palette.coral,
                            iconBg = palette.coralSoft,
                            onClick = {
                                SoundEffectEngine.playTap()
                                onStartSurvival()
                            },
                            testTag = "start_survival_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        CompactModeBentoTile(
                            title = "Gauntlet",
                            meta = dailyTrailing,
                            icon = Icons.Rounded.EmojiEvents,
                            iconTint = palette.amberDeep,
                            iconBg = palette.amberSoft,
                            onClick = {
                                SoundEffectEngine.playTap()
                                onStartDailyChallenge()
                            },
                            testTag = "start_daily_challenge_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    // Bottom row: Custom Lab and Weak-Spot Fix
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CleanCard(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenCustomLab()
                            },
                            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_custom_lab_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.subtleSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Custom Lab",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Ranges & ops",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        CleanCard(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onStartSmartDrill(smartTargetOp)
                            },
                            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("smart_drill_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.emeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TrackChanges,
                                        contentDescription = null,
                                        tint = palette.emeraldDeep,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (smartTargetOp == OperationType.MIXED) "60s Warm-Up"
                                        else "Fix ${smartTargetOp.label}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Smart drill",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.emeraldDeep,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. GOALS & CHESTS
            if (dailyMissions.isNotEmpty() || weeklyMissions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(
                            title = if (selectedGoalsTab == GoalsTab.DAILY) "Today's Goals" else "Weekly Grind",
                            trailing = {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (palette.isSpatialGlass) palette.glassSubtleSurface else palette.subtleSurface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        GoalsTab.entries.forEach { tab ->
                                            val isSel = selectedGoalsTab == tab
                                            val hasReady = (tab == GoalsTab.DAILY && dailyReadyCount > 0) ||
                                                (tab == GoalsTab.WEEKLY && weeklyReadyCount > 0)
                                            Surface(
                                                onClick = {
                                                    SoundEffectEngine.playTap()
                                                    selectedGoalsTab = tab
                                                },
                                                shape = RoundedCornerShape(50),
                                                color = if (isSel) {
                                                    if (palette.isSpatialGlass) palette.glassCardSurface else MaterialTheme.colorScheme.surface
                                                } else Color.Transparent,
                                                modifier = Modifier.testTag("goals_tab_${tab.name.lowercase()}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        text = tab.label,
                                                        color = if (isSel) MaterialTheme.colorScheme.onSurface
                                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        maxLines = 1
                                                    )
                                                    if (hasReady) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(palette.amber)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        )

                        if (selectedGoalsTab == GoalsTab.DAILY) {
                            UnifiedDailyGoalsCard(
                                profile = profile,
                                dailyMissions = dailyMissions,
                                claimedChestIds = claimedChestIds,
                                todayEpochDay = todayEpochDay,
                                onStartSprint = onStartSpeedDrill,
                                onOpenGamesTab = onOpenGamesTab,
                                onClaimMission = onClaimMission,
                                onClaimDailyChest = onClaimDailyChest
                            )
                        } else {
                            CleanCard(contentPadding = PaddingValues(0.dp)) {
                                weeklyMissions.forEachIndexed { idx, mission ->
                                    val completed = mission.currentCount >= mission.targetCount
                                    val progress = (mission.currentCount.toFloat() / mission.targetCount.toFloat()).coerceIn(0f, 1f)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 15.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = mission.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(7.dp))
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(50)),
                                                color = if (completed) palette.amber else palette.emerald,
                                                trackColor = palette.subtleSurface,
                                                strokeCap = StrokeCap.Round,
                                                gapSize = 0.dp,
                                                drawStopIndicator = {}
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "${mission.currentCount}/${mission.targetCount} · +${mission.rewardCoins}c · +${mission.rewardXp} XP",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(14.dp))
                                        when {
                                            mission.claimed -> Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Goal claimed",
                                                tint = palette.success,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            completed -> ChunkyButton(
                                                text = "Claim",
                                                containerColor = palette.amber,
                                                contentColor = palette.onAmber,
                                                height = 38.dp,
                                                onClick = {
                                                    SoundEffectEngine.playVictory()
                                                    onClaimMission(mission)
                                                },
                                                testTag = "claim_${mission.missionType}",
                                                modifier = Modifier.width(86.dp)
                                            )
                                            else -> Text(
                                                text = "${(progress * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (idx < weeklyMissions.lastIndex) {
                                        HorizontalDivider(
                                            color = palette.border.copy(alpha = 0.45f),
                                            modifier = Modifier.padding(horizontal = 18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DarkGlassChip(
    text: String,
    onClick: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = palette.heroSurfaceElevated,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Text(
            text = text,
            color = palette.heroInk,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun CompactModeBentoTile(
    title: String,
    meta: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    CleanCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 14.dp),
        modifier = modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = BricolageFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SprintSetupModalSheet(
    quickConfig: QuickDrillConfig,
    onSelectDuration: (Int) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onSelectOperation: (OperationType) -> Unit,
    onStart: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sprint Setup",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Configure duration, difficulty, and operation focus",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Duration",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SegmentedControl(
                    options = GameCatalog.timedDurationsSeconds,
                    selected = quickConfig.durationSeconds,
                    labelFor = { "${it / 60} min" },
                    tagFor = { "duration_$it" },
                    onSelect = {
                        SoundEffectEngine.playTap()
                        onSelectDuration(it)
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Difficulty",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SegmentedControl(
                    options = Difficulty.entries,
                    selected = quickConfig.difficulty,
                    labelFor = { it.label },
                    tagFor = { "diff_${it.name.lowercase()}" },
                    onSelect = {
                        SoundEffectEngine.playTap()
                        onSelectDifficulty(it)
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Focus Operation",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OperationType.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { op ->
                                val selected = quickConfig.operation == op
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        onSelectOperation(op)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) palette.emerald else palette.subtleSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("op_${op.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = op.symbol,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (selected) palette.onAccent else palette.emeraldDeep
                                        )
                                        Text(
                                            text = op.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) palette.onAccent else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            ChunkyButton(
                text = "Launch ${quickConfig.durationSeconds / 60}m ${quickConfig.operation.label}",
                leadingIcon = Icons.Rounded.PlayArrow,
                height = 52.dp,
                onClick = {
                    SoundEffectEngine.playTap()
                    onStart()
                },
                testTag = "sheet_start_sprint_btn",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
