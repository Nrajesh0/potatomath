package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.data.model.CompanionVoice
import com.example.data.model.GameCatalog
import com.example.data.model.MascotDefinition
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.ui.components.AppTabHeader
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CoinsChip
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.PipMood
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingsGearButton
import com.example.ui.components.StoreHeaderButton
import com.example.ui.components.UnifiedStatusPill
import com.example.ui.theme.BricolageFontFamily
import com.example.util.formatCompactCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay

@Composable
fun VaultProfileScreen(
    profile: UserProfileEntity,
    unlockedRewardIds: Set<String>,
    todayEpochDay: Long = 0L,
    requestedCategory: RewardCategory? = null,
    onConsumeRequestedCategory: () -> Unit = {},
    canLaunchThemeGuide: Boolean = false,
    onOpenThemeGuide: () -> Unit = {},
    onOpenAureliaBannerPreview: () -> Unit = {},
    journalAccount: String = "guest",
    onBuyOrEquipMascot: (MascotDefinition) -> Unit,
    onBuyOrEquipReward: (RewardItem) -> Unit,
    onBuyStreakFreeze: () -> Unit,
    onBuyPrestigeStar: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onOpenStore: () -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current
    var selectedCategory by rememberSaveable { mutableStateOf(RewardCategory.MASCOT) }
    var gearSlot by rememberSaveable { mutableStateOf(RewardCategory.HAT) }
    var ownedOnly by rememberSaveable { mutableStateOf(false) }
    var preview by remember(selectedCategory, ownedOnly, profile.equippedMascotId) {
        mutableStateOf<RewardItem?>(null)
    }
    var profileId by rememberSaveable(journalAccount) { mutableStateOf<String?>(null) }
    var lockedOnly by rememberSaveable { mutableStateOf(false) }
    var showRio by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(requestedCategory) {
        if (requestedCategory != null) {
            profileId = null
            showRio = false
            lockedOnly = false
            ownedOnly = false
            preview = null
            if (requestedCategory in gearSlots) gearSlot = requestedCategory
            selectedCategory = requestedCategory
            onConsumeRequestedCategory()
        }
    }
    var equipNonce by remember { mutableIntStateOf(0) }
    var trickNonce by remember { mutableIntStateOf(0) }
    var lastEquippedLabel by remember { mutableStateOf<String?>(null) }
    val equipScale = remember { Animatable(1f) }
    val equipSweep = remember { Animatable(1f) }
    var showNameDialog by remember { mutableStateOf(false) }
    var nameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }

    LaunchedEffect(equipNonce) {
        if (equipNonce <= 0) return@LaunchedEffect
        equipSweep.snapTo(0f)
        equipScale.snapTo(0.88f)
        equipScale.animateTo(
            targetValue = 1.06f,
            animationSpec = tween(140, easing = FastOutSlowInEasing)
        )
        equipScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium)
        )
    }

    LaunchedEffect(equipNonce) {
        if (equipNonce <= 0) return@LaunchedEffect
        equipSweep.snapTo(0f)
        equipSweep.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        delay(1250L)
        lastEquippedLabel = null
    }

    val activeMascot = GameCatalog.getMascotById(profile.equippedMascotId)
    val (bondLevel, _) = GameCatalog.calculateMascotBond(profile.mascotBondXp)
    val claims = rememberBondClaims(journalAccount, unlockedRewardIds, bondLevel)
    val hasLandscape = claims.unlocked(activeMascot.id, bondLevel, LANDSCAPE_LEVEL)
    val giftReady = claims.ready(activeMascot.id, bondLevel)
    var showBondRewards by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showBondRewards) BondRewardsDialog(activeMascot.id, activeMascot.name, profile.mascotBondXp, claims) {
        showBondRewards = false
    }
    val rawMascotAccent = Color(activeMascot.accentHex)
    val equippedTitle = preview?.takeIf { it.category == RewardCategory.TITLE }?.name
        ?: GameCatalog.rewards.firstOrNull { it.id == profile.equippedTitleId }?.name ?: "Spark Rookie"
    val feed = com.example.data.model.CompanionFeed.current.value
    val available = remember(feed, unlockedRewardIds, profile.frostEventFirstSeenEpochDay, todayEpochDay,
        GameCatalog.isRioEventActive, GameCatalog.isAkariEventActive) {
        GameCatalog.mascots.filter { mascot ->
            GameCatalog.isMascotVisibleInShop(
                mascot = mascot,
                isOwned = unlockedRewardIds.contains(mascot.id),
                firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
                todayEpochDay = todayEpochDay
            )
        }
    }
    fun owned(id: String) = id == "mascot_pip" || id in unlockedRewardIds
    val visibleMascots = available.filter {
        when {
            ownedOnly -> owned(it.id)
            lockedOnly -> !owned(it.id)
            else -> true
        }
    }
    val aureliaShowcaseMascots = remember(visibleMascots, unlockedRewardIds) {
        visibleMascots.filter {
            com.example.BuildConfig.DEVELOPER_FEATURES && it.id == GameCatalog.AURELIA_MASCOT_ID &&
                !owned(it.id)
        }
    }
    val promoLimitedMascots = remember(visibleMascots, unlockedRewardIds) {
        visibleMascots.filter {
            it.isLimitedTime && !it.isTrial &&
                (!com.example.BuildConfig.DEVELOPER_FEATURES || (
                it.id != GameCatalog.AURELIA_MASCOT_ID &&
                it.id != GameCatalog.CINDERELLA_MASCOT_ID &&
                it.id != GameCatalog.WUKONG_MASCOT_ID)) &&
                !unlockedRewardIds.contains(it.id)
        }
    }
    val cinderellaShowcaseMascots = remember(visibleMascots, unlockedRewardIds) {
        visibleMascots.filter {
            !it.isTrial &&
                com.example.BuildConfig.DEVELOPER_FEATURES && it.id == GameCatalog.CINDERELLA_MASCOT_ID &&
                !unlockedRewardIds.contains(it.id)
        }
    }
    val wukongShowcaseMascots = remember(visibleMascots, unlockedRewardIds) {
        visibleMascots.filter {
            !it.isTrial &&
                com.example.BuildConfig.DEVELOPER_FEATURES && it.id == GameCatalog.WUKONG_MASCOT_ID &&
                !unlockedRewardIds.contains(it.id)
        }
    }
    val gridMascotPairs = remember(
        visibleMascots,
        aureliaShowcaseMascots,
        promoLimitedMascots,
        cinderellaShowcaseMascots,
        wukongShowcaseMascots
    ) {
        val showcaseMascotIds = (aureliaShowcaseMascots + promoLimitedMascots + cinderellaShowcaseMascots + wukongShowcaseMascots)
            .map { it.id }
            .toSet()
        visibleMascots.filterNot { it.id in showcaseMascotIds || it.id == GameCatalog.RUNE_MASCOT_ID }.chunked(2)
    }
    val filteredRewards = remember(feed,
        ownedOnly,
        selectedCategory,
        profile.equippedMascotId,
        unlockedRewardIds,
        profile.frostEventFirstSeenEpochDay,
        todayEpochDay
    ) {
        val visible = GameCatalog.rewards.filter { reward ->
            reward.category == selectedCategory &&
                (!ownedOnly || reward.id in unlockedRewardIds) &&
                GameCatalog.showInStudio(reward, activeMascot) &&
                GameCatalog.isRewardVisibleInShop(
                    item = reward,
                    unlockedRewardIds = unlockedRewardIds,
                    firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
                    todayEpochDay = todayEpochDay
                )
        }
        if (selectedCategory != RewardCategory.THEME) visible else
            visible.sortedBy { theme ->
                when (theme.exclusiveMascotId) {
                    null -> 0
                    activeMascot.id -> 1
                    else -> 2 + GameCatalog.mascots.indexOfFirst { it.id == theme.exclusiveMascotId }
                }
            }
    }

    var ambientSeed by remember { mutableIntStateOf(profile.totalSolved % 5) }
    var studioSpeech by remember(activeMascot.id, profile.displayName) {
        mutableStateOf(
            CompanionVoice.studioGreeting(
                mascotId = activeMascot.id,
                userName = profile.displayName
            )
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, activeMascot.id, profile.displayName, trickNonce, equipNonce) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(10_500L)
                ambientSeed++
                studioSpeech = CompanionVoice.ambientThought(
                    mascotId = activeMascot.id,
                    userName = profile.displayName,
                    seed = ambientSeed,
                    inStudio = true
                )
            }
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { nameDraft = profile.displayName; showNameDialog = false },
            title = { Text("Edit nickname") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { if (it.length <= 20) nameDraft = it },
                    singleLine = true,
                    label = { Text("Nickname") },
                    isError = !safeNickname(nameDraft),
                    supportingText = { Text(if (safeNickname(nameDraft)) "Rivals friends see the first word. Leave blank for Speedster." else "Leave out contact details and links.") }
                )
            },
            confirmButton = {
                TextButton(enabled = safeNickname(nameDraft), onClick = {
                    onUpdateDisplayName(nameDraft)
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { nameDraft = profile.displayName; showNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val selected = available.firstOrNull { it.id == profileId }
    if (selected != null && owned(selected.id)) {
        CompanionJournal(profile, selected, journalAccount, claims, modifier) { profileId = null }
        return
    }
    val upcoming = GameCatalog.RIO_MASCOT_ID !in unlockedRewardIds && feed.mode(GameCatalog.RIO_MASCOT_ID) == "soon"
    var launchMascot by remember { mutableStateOf<MascotDefinition?>(null) }
    launchMascot?.let {
        LimitedLaunchDialog(it, dawn = !palette.isDark, preview = false, close = { launchMascot = null })
    }
    if (showRio && upcoming) RioTeaserDialog { showRio = false }
    val studioMotion = com.example.ui.components.rememberIsLifecycleStarted() &&
        !com.example.ui.components.LocalBatterySaver.current && !showBondRewards &&
        !showNameDialog && launchMascot == null && selected == null && !(showRio && upcoming)
    // Read scroll state inside lazy items, so the whole screen is not invalidated.
    val previewMotion = remember(listState, studioMotion) {
        androidx.compose.runtime.derivedStateOf { studioMotion && !listState.isScrollInProgress }
    }
    if (selected != null) LockedCompanionPreview(selected) { profileId = null }
    AtmosphericScreenCanvas(scrollState = listState, modifier = modifier, auraColor = rawMascotAccent) {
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
                    title = "Studio",
                    subtitle = "Companion & Collectibles",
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

            // Companion stage card
            item {
                ObsidianHeroCard(
                    glowColor = rawMascotAccent,
                    secondaryGlowColor = if (activeMascot.id == "mascot_pip") palette.sky else null,
                    contentPadding = PaddingValues(0.dp), animateStoryArt = !hasLandscape && previewMotion.value
                ) {
                    val landscape = hasLandscape
                    Box(if (landscape) Modifier.fillMaxWidth().background(Color(0xff10152d))
                        .testTag("studio_living_landscape") else Modifier.fillMaxWidth()) {
                        if (landscape) CompanionLandscape(activeMascot.id, companionClock(listState, studioMotion), banner = false)
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Top metadata row: Editable Name Pill + Bond Badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { showNameDialog = true },
                                    modifier = Modifier.weight(1f, fill = false),
                                    shape = RoundedCornerShape(50),
                                    color = palette.heroSurfaceElevated,
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = profile.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = palette.heroInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit nickname",
                                            tint = palette.heroMutedInk,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = palette.heroSurfaceElevated,
                                    onClick = { showBondRewards = true },
                                    modifier = Modifier.testTag("studio_bond_rewards"),
                                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (giftReady) GiftDot(Modifier.padding(start = 8.dp))
                                        Text(
                                        text = "BOND LV $bondLevel ›",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.6.sp
                                        ),
                                        color = if (palette.isSpatialGlass) palette.heroAccent else Color(0xFFFDE047),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            // Radial Spotlight Stage for Mascot
                            Box(
                                modifier = Modifier
                                    .size(212.dp)
                                    .drawWithCache {
                                        val spotlightBrush = Brush.radialGradient(
                                            colors = listOf(
                                                rawMascotAccent.copy(alpha = 0.40f),
                                                rawMascotAccent.copy(alpha = 0.10f),
                                                Color.Transparent
                                            )
                                        )
                                        onDrawBehind {
                                            drawCircle(brush = spotlightBrush)
                                        }
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        trickNonce++
                                        if (profile.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        SoundEffectEngine.playMascotJoy(trickNonce, activeMascot.id)
                                        studioSpeech = CompanionVoice.playfulReply(
                                            mascotId = activeMascot.id,
                                            userName = profile.displayName,
                                            nonce = trickNonce
                                        )
                                    }
                                    .testTag("studio_mascot_tap"),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val sweep = equipSweep.value
                                    if (sweep < 0.99f) {
                                        val cx = size.width * 0.5f
                                        val cy = size.height * 0.54f
                                        val fade = (1f - sweep).coerceIn(0f, 1f)
                                        val r = size.minDimension * (0.24f + sweep * 0.25f)
                                        drawCircle(
                                            color = rawMascotAccent.copy(alpha = 0.72f * fade),
                                            radius = r,
                                            center = Offset(cx, cy),
                                            style = Stroke(width = (3.dp.toPx() * fade).coerceAtLeast(1f))
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        val s = equipScale.value
                                        scaleX = s
                                        scaleY = s
                                    }
                                ) {
                                    MascotAvatar2D(
                                        mascotId = profile.equippedMascotId,
                                        mood = PipMood.IDLE,
                                        hatId = preview?.takeIf { it.category == RewardCategory.HAT }?.id ?: profile.equippedHatId,
                                        colorId = preview?.takeIf { it.category == RewardCategory.COLOR }?.id ?: profile.equippedColorId,
                                        fxId = preview?.takeIf { it.category == RewardCategory.FX }?.id ?: profile.equippedFxId,
                                        size = 204.dp,
                                        animated = studioMotion,
                                        reactionNonce = 0,
                                        trickNonce = trickNonce
                                    )
                                }
                            }

                            AnimatedContent(
                                targetState = lastEquippedLabel,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith
                                        (fadeOut(tween(180)) + scaleOut(targetScale = 0.92f))
                                },
                                label = "studio_equipped_badge"
                            ) { badge ->
                                if (badge != null) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = palette.heroAccent,
                                        modifier = Modifier.padding(top = 8.dp)
                                    ) {
                                        Text(
                                            text = "Equipped · $badge",
                                            color = palette.onHeroAccent,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                }
                            }

                            Text(
                                text = "${activeMascot.name} · $equippedTitle",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = BricolageFontFamily),
                                color = palette.heroInk,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(4.dp))

                            val metaSummary = buildString {
                                append(activeMascot.perkLabel)
                                append(" · ")
                                append("${profile.streakFreezes} Shields")
                                if (profile.prestigeStars > 0) {
                                    append(" · ★${profile.prestigeStars}")
                                }
                            }
                            Text(
                                text = metaSummary,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = palette.heroAccent,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(10.dp))

                            val trial = preview
                            if (trial != null) {
                                TextButton(
                                    onClick = { preview = null },
                                    modifier = Modifier.testTag("vault_undo_preview")
                                ) {
                                    Text("Trying ${trial.name} · Undo", color = palette.heroAccent)
                                }
                            } else AnimatedContent(
                                targetState = studioSpeech,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                label = "studio_speech_anim"
                            ) { line ->
                                Text(
                                    text = "“$line”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.heroMutedInk,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "studio_gallery") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) { SectionHeader(title = "Gallery") }
                        if (selectedCategory == RewardCategory.MASCOT) {
                            CompanionFilter(ownedOnly, lockedOnly, available.count { owned(it.id) }, available.size) { filter ->
                                ownedOnly = filter == 1
                                lockedOnly = filter == 2
                            }
                        } else if (selectedCategory != RewardCategory.BOOST) {
                            FilterChip(
                                selected = ownedOnly,
                                onClick = { ownedOnly = !ownedOnly },
                                label = { Text(if (ownedOnly) "✓ Owned only" else "Owned only") },
                                modifier = Modifier.testTag("vault_owned_only")
                            )
                        }
                    }
                    val sections = listOf(RewardCategory.MASCOT, gearSlot, RewardCategory.THEME, RewardCategory.BOOST)
                    GalleryChips(
                        labels = listOf("Companions", "Gear", "Themes", "Boosts"),
                        tags = listOf("mascot", "gear", "theme", "boost"),
                        selectedIndex = sections.indexOf(selectedCategory)
                    ) {
                        lockedOnly = false
                        selectedCategory = sections[it]
                    }
                    if (selectedCategory in gearSlots) {
                        GalleryChips(
                            labels = gearSlots.map { it.label },
                            tags = gearSlots.map { it.name.lowercase() },
                            selectedIndex = gearSlots.indexOf(selectedCategory)
                        ) {
                            gearSlot = gearSlots[it]
                            selectedCategory = gearSlot
                        }
                    }
                }
            }

            // FEATURED LIMITED-TIME SHOWCASES + 2-COLUMN VISUAL COLLECTIBLE GRID: MASCOTS
            if (selectedCategory == RewardCategory.MASCOT) {
                if (upcoming && !ownedOnly) {
                    item(key = "rio_coming_soon") { RioTeaser { showRio = true } }
                }
                if (!ownedOnly) {
                    items(GameCatalog.mascots.filter { it.isLimitedTime && it.id != GameCatalog.RIO_MASCOT_ID &&
                        !owned(it.id) && feed.mode(it.id) == "soon" }, key = { "soon_" + it.id }) { mascot ->
                        LimitedBanner(mascot.id, !palette.isDark, "Preview", offer = "Coming soon", animated = previewMotion.value) {
                            launchMascot = mascot
                        }
                    }
                }
                if (visibleMascots.isEmpty()) item {
                    Text(if (lockedOnly) "All available companions unlocked." else "No companions in this view.")
                }
                if (GameCatalog.isAureliaEventActive) {
                    val (calMonth, calDay, calHour) = GameCatalog.currentCalendarDateTime()
                    val aureliaDaysLeft = GameCatalog.aureliaBannerDaysRemaining(calMonth, calDay, calHour)
                    items(aureliaShowcaseMascots, key = { "aurelia_${it.id}" }) { mascot ->
                        val unlocked = unlockedRewardIds.contains(mascot.id)
                        val equipped = profile.equippedMascotId == mascot.id
                        LimitedSunLanternShowcaseCard(
                            mascot = mascot,
                            unlocked = unlocked,
                            equipped = equipped,
                            daysLeft = aureliaDaysLeft,
                            sparkCoins = profile.sparkCoins,
                            hapticsEnabled = profile.hapticsEnabled,
                            onOpenBannerPreview = onOpenAureliaBannerPreview,
                            onBuyOrEquip = {
                                val canProceed = unlocked || profile.sparkCoins >= mascot.costCoins || mascot.costCoins == 0
                                if (canProceed) {
                                    lastEquippedLabel = mascot.name
                                    equipNonce++
                                }
                                onBuyOrEquipMascot(mascot)
                            }
                        )
                        TextButton(onClick = { launchMascot = mascot }, modifier = Modifier.fillMaxWidth()) {
                            Text("View launch banner · Keep forever, unlock gear later")
                        }
                    }
                }

                items(promoLimitedMascots, key = { "limited_${it.id}" }) { mascot ->
                    val unlocked = unlockedRewardIds.contains(mascot.id)
                    val equipped = profile.equippedMascotId == mascot.id
                    val daysLeft = GameCatalog.limitedEventDaysRemaining(
                        firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
                        todayEpochDay = todayEpochDay,
                        durationDays = mascot.limitedDurationDays
                    )
                    if (feed.mode(mascot.id) == "live") {
                        val end = feed.rows.getValue(mascot.id).end
                        val remaining = ((end - System.currentTimeMillis()).coerceAtLeast(0L) + 86399999L) / 86400000L
                        LimitedBanner(mascot.id, !palette.isDark, "View launch banner",
                            offer = "$remaining days left · ${mascot.costCoins} coins", animated = previewMotion.value) { launchMascot = mascot }
                        androidx.compose.material3.Button(onClick = { onBuyOrEquipMascot(mascot) },
                            modifier = Modifier.fillMaxWidth().testTag("unlock_" + mascot.id)) {
                            Text("Unlock ${mascot.name} · ${mascot.costCoins} coins")
                        }
                        Text("Keep forever. Unlock gear after the event ends.", style = MaterialTheme.typography.bodySmall)
                        return@items
                    }
                    LimitedFrostShowcaseCard(
                        mascot = mascot,
                        unlocked = unlocked,
                        equipped = equipped,
                        daysLeft = daysLeft,
                        sparkCoins = profile.sparkCoins,
                        hapticsEnabled = profile.hapticsEnabled,
                        onBuyOrEquip = {
                            val canProceed = unlocked || profile.sparkCoins >= mascot.costCoins || mascot.costCoins == 0
                            if (canProceed) {
                                lastEquippedLabel = mascot.name
                                equipNonce++
                            }
                            onBuyOrEquipMascot(mascot)
                        }
                    )
                    TextButton(onClick = { launchMascot = mascot }, modifier = Modifier.fillMaxWidth()) {
                        Text("View launch banner · Keep forever, unlock gear later")
                    }
                }

                if (GameCatalog.isCinderellaEventActive) {
                    items(cinderellaShowcaseMascots, key = { "showcase_${it.id}" }) { mascot ->
                        val unlocked = unlockedRewardIds.contains(mascot.id)
                        val equipped = profile.equippedMascotId == mascot.id
                        CinderellaShowcaseCard(
                            mascot = mascot,
                            unlocked = unlocked,
                            equipped = equipped,
                            sparkCoins = profile.sparkCoins,
                            hapticsEnabled = profile.hapticsEnabled,
                            onBuyOrEquip = {
                                val canProceed = unlocked || profile.sparkCoins >= mascot.costCoins || mascot.costCoins == 0
                                if (canProceed) {
                                    lastEquippedLabel = mascot.name
                                    equipNonce++
                                }
                                onBuyOrEquipMascot(mascot)
                            }
                        )
                        TextButton(onClick = { launchMascot = mascot }, modifier = Modifier.fillMaxWidth()) {
                            Text("View launch banner · Keep forever, unlock gear later")
                        }
                    }
                }

                visibleMascots.firstOrNull { it.id == GameCatalog.RUNE_MASCOT_ID }?.let { rune ->
                    item(key = "rune_moon") {
                        val equipped = profile.equippedMascotId == rune.id
                        RuneBanner(dawn = false, action = if (equipped) "Equipped" else "Equip Rune") {
                            if (!equipped) {
                                lastEquippedLabel = rune.name
                                equipNonce++
                                onBuyOrEquipMascot(rune)
                            } else trickNonce++
                        }
                        TextButton(onClick = { profileId = rune.id },
                            modifier = Modifier.fillMaxWidth().testTag("companion_card_" + rune.id)) {
                            Text("Rune’s profile and gifts")
                            if (claims.ready(rune.id, bondLevel)) GiftDot(Modifier.padding(start = 8.dp))
                        }
                    }
                }

                if (GameCatalog.isWukongEventActive) {
                    items(wukongShowcaseMascots, key = { "showcase_${it.id}" }) { mascot ->
                        val unlocked = unlockedRewardIds.contains(mascot.id)
                        val equipped = profile.equippedMascotId == mascot.id
                        WukongShowcaseCard(
                            mascot = mascot,
                            unlocked = unlocked,
                            equipped = equipped,
                            sparkCoins = profile.sparkCoins,
                            hapticsEnabled = profile.hapticsEnabled,
                            onBuyOrEquip = {
                                val canProceed = unlocked || profile.sparkCoins >= mascot.costCoins || mascot.costCoins == 0
                                if (canProceed) {
                                    lastEquippedLabel = mascot.name
                                    equipNonce++
                                }
                                onBuyOrEquipMascot(mascot)
                            }
                        )
                        TextButton(onClick = { launchMascot = mascot }, modifier = Modifier.fillMaxWidth()) {
                            Text("View launch banner · Keep forever, unlock gear later")
                        }
                    }
                }

                items(
                    items = gridMascotPairs,
                    key = { pair -> "mascot_row_${pair.joinToString("_") { it.id }}" }
                ) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { mascot ->
                            val unlocked = owned(mascot.id)
                            val equipped = profile.equippedMascotId == mascot.id
                            val rawAccent = Color(mascot.accentHex)

                            CleanCard(
                                borderColor = if (equipped) palette.emerald else Color.Unspecified,
                                contentPadding = PaddingValues(15.dp),
                                modifier = Modifier.weight(1f).testTag("companion_card_" + mascot.id),
                                onClick = { profileId = mascot.id }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(rawAccent.copy(alpha = if (palette.isDark) 0.18f else 0.11f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val isLimitedCharacter = mascot.isLimitedTime ||
                                            mascot.isTrial ||
                                            mascot.id == GameCatalog.FROST_QUEEN_MASCOT_ID ||
                                            mascot.id == GameCatalog.AURELIA_MASCOT_ID ||
                                            mascot.id == GameCatalog.CINDERELLA_MASCOT_ID
                                        MascotAvatar2D(
                                            mascotId = mascot.id,
                                            mood = PipMood.IDLE,
                                            hatId = "hat_none",
                                            colorId = "color_default",
                                            fxId = "fx_none",
                                            size = 76.dp,
                                            animated = previewMotion.value && (equipped || isLimitedCharacter)
                                        )
                                        if (unlocked && claims.ready(mascot.id, bondLevel)) {
                                            GiftDot(Modifier.align(Alignment.TopEnd).padding(7.dp)
                                                .testTag("gift_dot_" + mascot.id))
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = mascot.name,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = BricolageFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = mascot.perkLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.emeraldDeep,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // The entire card opens details. Keep the action below independent.
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            if (unlocked) "View profile" else "Preview",
                                            modifier = Modifier.weight(1f, fill = false),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary)
                                    }

                                    when {
                                        equipped -> ActiveTag(modifier = Modifier.fillMaxWidth())
                                        unlocked -> ChunkyButton(
                                            text = "Equip",
                                            height = 38.dp,
                                            onClick = {
                                                lastEquippedLabel = mascot.name
                                                equipNonce++
                                                onBuyOrEquipMascot(mascot)
                                            },
                                            testTag = "equip_${mascot.id}",
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        else -> {
                                            val canAfford = profile.sparkCoins >= mascot.costCoins
                                            val btnLabel = if (mascot.costCoins == 0) "Try" else "${mascot.costCoins}c"
                                            val btnBg = if (mascot.costCoins == 0) palette.emerald else if (canAfford) palette.amber else palette.subtleSurface
                                            ChunkyButton(
                                                text = btnLabel,
                                                containerColor = btnBg,
                                                contentColor = if (canAfford || mascot.costCoins == 0) palette.contentColorFor(btnBg) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                height = 38.dp,
                                                onClick = {
                                                    if (canAfford || mascot.costCoins == 0) {
                                                        lastEquippedLabel = mascot.name
                                                        equipNonce++
                                                    }
                                                    onBuyOrEquipMascot(mascot)
                                                },
                                                testTag = "buy_${mascot.id}",
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else if (selectedCategory == RewardCategory.BOOST) {
                item(key = "boost_streak_freeze") {
                    val atMax = profile.streakFreezes >= GameCatalog.STREAK_FREEZE_MAX
                    val canAfford = profile.sparkCoins >= GameCatalog.STREAK_FREEZE_COST && !atMax
                    CleanCard(contentPadding = PaddingValues(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.skySoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.AcUnit,
                                        contentDescription = null,
                                        tint = palette.skyDeep,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Streak Freeze (${profile.streakFreezes}/${GameCatalog.STREAK_FREEZE_MAX})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Protects your streak if you miss a day",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            ChunkyButton(
                                text = if (atMax) "Max" else "${GameCatalog.STREAK_FREEZE_COST}c",
                                containerColor = if (canAfford) palette.emerald else palette.subtleSurface,
                                contentColor = if (canAfford) palette.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                height = 40.dp,
                                onClick = onBuyStreakFreeze,
                                testTag = "buy_streak_freeze",
                                modifier = Modifier.width(86.dp)
                            )
                        }
                    }
                }

                item(key = "boost_prestige_star") {
                    val canAfford = profile.sparkCoins >= GameCatalog.PRESTIGE_STAR_COST
                    CleanCard(contentPadding = PaddingValues(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.amberSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = if (palette.isDark) palette.amber else palette.amberDeep,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (profile.prestigeStars > 0) "Mastery Star (★${profile.prestigeStars})" else "Mastery Star",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Prestige badge + 60 Bond XP",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            ChunkyButton(
                                text = "${GameCatalog.PRESTIGE_STAR_COST}c",
                                containerColor = if (canAfford) palette.amber else palette.subtleSurface,
                                contentColor = if (canAfford) palette.onAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                height = 40.dp,
                                onClick = onBuyPrestigeStar,
                                testTag = "buy_prestige_star",
                                modifier = Modifier.width(86.dp)
                            )
                        }
                    }
                }
            } else {
                if (selectedCategory == RewardCategory.THEME && canLaunchThemeGuide) {
                    item(key = "theme_guide_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Full-app UI themes live here — preview and switch anytime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onOpenThemeGuide()
                                },
                                shape = RoundedCornerShape(50),
                                color = palette.emeraldSoft,
                                border = BorderStroke(0.9.dp, palette.emerald.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("vault_open_theme_guide")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = null,
                                        tint = palette.emeraldDeep,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Theme Guide",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.emeraldDeep
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedCategory == RewardCategory.COLOR) {
                    item(key = "active_mascot_coats_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeMascot.name}'s Coats",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Saved per buddy · Switch mascot for their looks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    selectedCategory = RewardCategory.MASCOT
                                },
                                shape = RoundedCornerShape(50),
                                color = palette.subtleSurface,
                                border = BorderStroke(0.9.dp, palette.border.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("vault_switch_buddy_coats")
                            ) {
                                Text(
                                    text = "Switch Buddy",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                val resetId = GameCatalog.gearResetId(selectedCategory)
                val currentGear = when (selectedCategory) {
                    RewardCategory.HAT -> profile.equippedHatId
                    RewardCategory.COLOR -> profile.equippedColorId
                    RewardCategory.FX -> profile.equippedFxId
                    else -> null
                }
                if (activeMascot.isLimitedTime && resetId != null && currentGear != resetId) {
                    item(key = "clear_gear_$resetId") {
                        TextButton(onClick = {
                            preview = null
                            onBuyOrEquipReward(GameCatalog.rewards.first { it.id == resetId })
                        }) {
                            Text(when (selectedCategory) {
                                RewardCategory.HAT -> "Remove hat"
                                RewardCategory.COLOR -> "Restore original coat"
                                else -> "Remove effect"
                            })
                        }
                    }
                }
                if (filteredRewards.isEmpty()) {
                    item {
                        Text(
                            text = if (ownedOnly) "No owned items here yet. Turn off Owned only to browse." else "No items available yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(filteredRewards, key = { _, reward -> "studio_reward_${reward.id}" }) { index, item ->
                    if (item.category == RewardCategory.THEME && item.exclusiveMascotId != null &&
                        filteredRewards.getOrNull(index - 1)?.exclusiveMascotId != item.exclusiveMascotId) {
                        val owner = GameCatalog.getMascotById(requireNotNull(item.exclusiveMascotId))
                        Text(owner.name + " · Themes", style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                    }
                    val unlocked = unlockedRewardIds.contains(item.id)
                    val equipped = profile.equippedHatId == item.id ||
                        profile.equippedColorId == item.id ||
                        profile.equippedFxId == item.id ||
                        profile.equippedThemeId == item.id ||
                        profile.equippedTitleId == item.id
                    val swatch = Color(item.accentHex)
                    val exclusiveMascot = item.exclusiveMascotId?.let { GameCatalog.getMascotById(it) }
                    val lockedByMascot = exclusiveMascot != null &&
                        !unlockedRewardIds.contains(exclusiveMascot.id) &&
                        !unlockedRewardIds.contains(item.id)

                    CleanCard(
                        borderColor = if (equipped) palette.emerald else Color.Unspecified,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val isFrostExclusive = item.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID
                            val isCinderellaExclusive = item.exclusiveMascotId == GameCatalog.CINDERELLA_MASCOT_ID
                            val isAureliaExclusive = item.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID
                            val isRuneExclusive = item.exclusiveMascotId == GameCatalog.RUNE_MASCOT_ID
                            val isReiExclusive = item.exclusiveMascotId == GameCatalog.REI_MASCOT_ID
                            val isVespaExclusive = item.exclusiveMascotId == GameCatalog.VESPA_MASCOT_ID
                            val isRioExclusive = item.exclusiveMascotId == GameCatalog.RIO_MASCOT_ID
                            val isAkariExclusive = item.exclusiveMascotId == GameCatalog.AKARI_MASCOT_ID
                            val isWukongExclusive = item.exclusiveMascotId == GameCatalog.WUKONG_MASCOT_ID
                            val isThemeCategory = item.category == RewardCategory.THEME
                            val isFullAppTheme = isThemeCategory && item.id != GameCatalog.DEFAULT_THEME_ID
                            val previewShape = RoundedCornerShape(18.dp)
                            val previewModifier = when {
                                item.id == GameCatalog.FROST_THEME_GLACIER_ID -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFFCFBFF), Color(0xFFEDEEFF), Color(0xFFC6D0FF))
                                        )
                                    )
                                    .border(
                                        width = 1.1.dp,
                                        brush = Brush.linearGradient(
                                            listOf(Color.White, Color(0xFF38BDF8).copy(alpha = 0.72f))
                                        ),
                                        shape = previewShape
                                    )
                                item.id == GameCatalog.CINDERELLA_THEME_GLASS_SLIPPER_ID -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFFFFFFF), Color(0xFFDBEAFE))
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.linearGradient(
                                            listOf(Color.White, Color(0xFF93C5FD).copy(alpha = 0.65f))
                                        ),
                                        shape = previewShape
                                    )
                                item.id == GameCatalog.RUNE_DAWN -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFFFFF4F8), Color(0xFFF4C5DC)))
                                )
                                isRuneExclusive -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFF120D26), Color(0xFF593789)))
                                )
                                item.id == GameCatalog.REI_DAWN -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFFF5F1FF), Color(0xFFCEBFFF)))
                                )
                                isReiExclusive -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFF081426), Color(0xFF164362)))
                                )
                                item.id == GameCatalog.VESPA_DAWN -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFFE4FFF3), Color(0xFF80EDCE)))
                                )
                                isVespaExclusive -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFF180C2D), Color(0xFF631555)))
                                )
                                item.id == GameCatalog.RIO_DAWN -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFFFFF4CB), Color(0xFF7BDDEB)))
                                )
                                isRioExclusive -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFF061335), Color(0xFF174E90)))
                                )
                                item.id == GameCatalog.AKARI_DAWN -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFFFFF5DF), Color(0xFFFFB5C6)))
                                )
                                isAkariExclusive -> Modifier.size(80.dp).clip(previewShape).background(
                                    Brush.linearGradient(listOf(Color(0xFF251333), Color(0xFF893650)))
                                )
                                item.id == GameCatalog.WUKONG_THEME_HEAVEN_HAVOC_ID -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF1A080C), Color(0xFF54141D), Color(0xFF9A3412))
                                        )
                                    )
                                    .border(
                                        width = 1.1.dp,
                                        brush = Brush.linearGradient(
                                            listOf(Color(0xFFFBBF24), Color(0xFFFB7185).copy(alpha = 0.75f))
                                        ),
                                        shape = previewShape
                                    )
                                item.id == GameCatalog.WUKONG_THEME_HUAGUOSHAN_ID -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFECFDF5), Color(0xFFD1FAE5), Color(0xFFFEF3C7))
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.linearGradient(
                                            listOf(Color(0xFF10B981).copy(alpha = 0.55f), Color(0xFFF59E0B).copy(alpha = 0.55f))
                                        ),
                                        shape = previewShape
                                    )
                                isFrostExclusive -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(Color(0xFF101440))
                                isCinderellaExclusive -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(Color(0xFF0A1636))
                                    .border(
                                        width = 1.dp,
                                        color = Color(0xFFFDE68A).copy(alpha = 0.36f),
                                        shape = previewShape
                                    )
                                isWukongExclusive -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(Color(0xFF230B10))
                                    .border(
                                        width = 1.dp,
                                        color = Color(0xFFFBBF24).copy(alpha = 0.42f),
                                        shape = previewShape
                                    )
                                isAureliaExclusive -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(Color(0xFF1F1135))
                                else -> Modifier
                                    .size(80.dp)
                                    .clip(previewShape)
                                    .background(palette.subtleSurface)
                                    .border(
                                        width = 1.dp,
                                        color = palette.border.copy(alpha = 0.48f),
                                        shape = previewShape
                                    )
                            }
                            Box(
                                modifier = previewModifier,
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.category == RewardCategory.HAT ||
                                    item.category == RewardCategory.FX ||
                                    item.category == RewardCategory.COLOR ||
                                    isThemeCategory
                                ) {
                                    MascotAvatar2D(
                                        mascotId = exclusiveMascot?.id ?: profile.equippedMascotId,
                                        mood = PipMood.IDLE,
                                        hatId = if (item.category == RewardCategory.HAT) item.id else "hat_none",
                                        colorId = if (item.category == RewardCategory.COLOR) item.id else "color_default",
                                        fxId = when {
                                            item.category == RewardCategory.FX -> item.id
                                            isFullAppTheme -> item.id
                                            else -> "fx_none"
                                        },
                                        size = 64.dp,
                                        animated = previewMotion.value && (equipped ||
                                        (isFrostExclusive || isCinderellaExclusive || isAureliaExclusive || isWukongExclusive || isAkariExclusive || isRioExclusive || isRuneExclusive || isReiExclusive || isVespaExclusive))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                    )
                                }
                                if (item.isGift) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFF5EEAD4),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "FREE GIFT",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 9.sp
                                            ),
                                            color = Color(0xFF042320),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else if (isFullAppTheme) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (item.costGems > 0) {
                                            Color(0xFF38BDF8)
                                        } else when {
                                            isFrostExclusive -> Color(0xFF67E8F9)
                                            isCinderellaExclusive -> Color(0xFFFDE68A)
                                            isWukongExclusive -> Color(0xFFFBBF24)
                                            else -> Color(0xFFFBBF24)
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = if (item.costGems > 0) "UI · GEM" else "APP UI",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 9.sp
                                            ),
                                            color = if (item.costGems > 0) {
                                                Color(0xFF041629)
                                            } else when {
                                                isFrostExclusive -> Color(0xFF041629)
                                                isCinderellaExclusive -> Color(0xFF221703)
                                                isWukongExclusive -> Color(0xFF230A06)
                                                else -> Color(0xFF251202)
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else if (item.costGems > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFF38BDF8),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "GEM",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 9.sp
                                            ),
                                            color = Color(0xFF041629),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Start,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (lockedByMascot) {
                                        "Needs ${exclusiveMascot.name}"
                                    } else item.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Start,
                                    maxLines = 2,
                                    minLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(
                                modifier = Modifier.widthIn(max = 104.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (!isThemeCategory && !equipped && !lockedByMascot) {
                                    val trying = preview?.id == item.id
                                    TextButton(
                                        onClick = {
                                            preview = if (trying) null else item
                                            if (!trying) scope.launch { listState.animateScrollToItem(1) }
                                        },
                                        modifier = Modifier.testTag("try_${item.id}")
                                    ) {
                                        Text(if (trying) "Undo" else "Try on")
                                    }
                                }
                                when {
                                    lockedByMascot -> {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = palette.subtleSurface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Lock,
                                                    contentDescription = "Mascot locked",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (item.isGift) "Gift w/ ${exclusiveMascot.name}" else "Locked",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    equipped -> ActiveTag(modifier = Modifier.fillMaxWidth())
                                    unlocked -> ChunkyButton(
                                        text = if (isThemeCategory) "Apply" else "Equip",
                                        height = 38.dp,
                                        onClick = {
                                            lastEquippedLabel = item.name
                                            equipNonce++
                                            studioSpeech = CompanionVoice.outfitReaction(
                                                mascotId = activeMascot.id,
                                                itemName = item.name,
                                                nonce = equipNonce
                                            )
                                            preview = null
                                            onBuyOrEquipReward(item)
                                        },
                                        testTag = "equip_${item.id}",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    else -> {
                                        val isGemPriced = item.costGems > 0
                                        val isFreeItem = item.costCoins == 0 && item.costGems == 0
                                        val canAfford = if (isGemPriced) {
                                            profile.sparkGems >= item.costGems
                                        } else {
                                            profile.sparkCoins >= item.costCoins
                                        }
                                        val btnLabel = when {
                                            item.isGift && isFreeItem -> "Claim Free"
                                            isFreeItem -> "Try"
                                            isGemPriced -> formatCompactCurrency(item.costGems)
                                            else -> "${formatCompactCurrency(item.costCoins)}c"
                                        }
                                        val itemBg = when {
                                            isFreeItem -> palette.emerald
                                            isGemPriced && canAfford -> Color(0xFF0284C7)
                                            canAfford -> palette.amber
                                            else -> palette.subtleSurface
                                        }
                                        val itemContent = when {
                                            isGemPriced && canAfford -> Color.White
                                            canAfford || isFreeItem -> palette.contentColorFor(itemBg)
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        ChunkyButton(
                                            text = btnLabel,
                                            containerColor = itemBg,
                                            contentColor = itemContent,
                                            leadingIcon = if (isGemPriced) Icons.Rounded.Diamond else null,
                                            height = 38.dp,
                                            onClick = {
                                                if (canAfford || isFreeItem) {
                                                    lastEquippedLabel = item.name
                                                    equipNonce++
                                                    studioSpeech = CompanionVoice.outfitReaction(
                                                        mascotId = activeMascot.id,
                                                        itemName = item.name,
                                                        nonce = equipNonce
                                                    )
                                                }
                                                preview = null
                                                onBuyOrEquipReward(item)
                                            },
                                            testTag = "buy_${item.id}",
                                            modifier = Modifier.fillMaxWidth()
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

private val gearSlots = listOf(
    RewardCategory.HAT, RewardCategory.COLOR, RewardCategory.FX, RewardCategory.TITLE
)

@Composable
private fun GalleryChips(
    labels: List<String>,
    tags: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val fill = if (palette.isSpatialGlass && palette.dockActiveBg != Color.Unspecified) {
        palette.dockActiveBg
    } else palette.heroSurface
    val ink = if (palette.isSpatialGlass && palette.dockActiveInk != Color.Unspecified) {
        palette.dockActiveInk
    } else palette.heroInk
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < (320 * fontScale).dp) 2 else 4
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.indices.chunked(columns).forEach { indices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    indices.forEach { index ->
                        val active = selectedIndex == index
                        Surface(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onSelect(index)
                            },
                            shape = RoundedCornerShape(50),
                            color = when {
                                active -> fill
                                palette.isSpatialGlass -> palette.glassCardSurface
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = if (active) null else BorderStroke(0.8.dp, palette.border.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(if (tags.first() == "mascot" && columns == 4 && index == 0) 1.6f else 1f)
                                .testTag("vault_cat_${tags[index]}")
                                .semantics { selected = active }
                        ) {
                            Text(
                                text = labels[index],
                                color = if (active) ink else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 11.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
