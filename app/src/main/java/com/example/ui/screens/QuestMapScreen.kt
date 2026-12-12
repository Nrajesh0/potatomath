package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.QuestProgressEntity
import com.example.data.model.ChapterChest
import com.example.data.model.GameCatalog
import com.example.data.model.QuestCampaignCatalog
import com.example.data.model.QuestNode
import com.example.ui.components.AnimatedQuestChest
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChapterAtlasModalSheet
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.QuestChapterHeaderBanner
import com.example.ui.components.QuestChapterMeta
import com.example.ui.components.QuestChestOpeningOverlay
import com.example.ui.components.QuestChestState
import com.example.ui.components.QuestPathConnector
import com.example.ui.components.QuestStageBriefingSheet
import com.example.ui.components.QuestStageNodeRow
import com.example.ui.components.SettingsGearButton
import com.example.ui.components.StickyChapterNavigatorBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun QuestMapScreen(
    questProgress: Map<String, QuestProgressEntity>,
    claimedChestIds: Set<String>,
    equippedMascotId: String,
    equippedHatId: String,
    equippedColorId: String,
    equippedFxId: String,
    onStartQuest: (QuestNode) -> Unit,
    onClaimChest: (ChapterChest) -> Unit,
    onOpenSettings: () -> Unit,
    recentQuestClearId: String? = null,
    onConsumeRecentQuestClear: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val nodes = GameCatalog.activeQuestNodes
    val chestsByChapter = remember { GameCatalog.activeChapterChests.associateBy { it.chapter } }
    val activeNodeIds = remember(nodes) { nodes.map { it.id }.toSet() }
    val totalStars = remember(questProgress, activeNodeIds) {
        questProgress.entries.sumOf { (id, entity) -> if (id in activeNodeIds) entity.starsEarned else 0 }
    }
    val maxStars = nodes.size * 3

    var selectedNode by remember { mutableStateOf<QuestNode?>(null) }
    var showAtlasSheet by remember { mutableStateOf(false) }
    var openingChest by remember { mutableStateOf<Triple<ChapterChest, Color, Color>?>(null) }
    val lockedChestShakes = remember { mutableStateMapOf<String, Int>() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentRank = remember(totalStars) { QuestCampaignCatalog.rankForStars(totalStars) }

    val starsByNodeId = remember(questProgress) {
        questProgress.mapValues { it.value.starsEarned }
    }
    val unlockedChapters = remember(starsByNodeId) {
        QuestCampaignCatalog.computeUnlockedChapters(starsByNodeId)
    }
    val unlockedNodeIds = remember(starsByNodeId) {
        QuestCampaignCatalog.computeUnlockedNodeIds(starsByNodeId)
    }

    fun isNodeUnlocked(index: Int): Boolean = nodes[index].id in unlockedNodeIds

    val frontierIndex = remember(nodes, questProgress, unlockedChapters, unlockedNodeIds) {
        val highestUnlockedCh = unlockedChapters.maxOrNull() ?: 1
        val inHighest = nodes.indexOfFirst { n ->
            n.chapter == highestUnlockedCh && n.id in unlockedNodeIds && (questProgress[n.id]?.starsEarned ?: 0) == 0
        }
        if (inHighest >= 0) {
            inHighest
        } else {
            val anyOpenUncleared = nodes.indexOfFirst { n ->
                n.id in unlockedNodeIds && (questProgress[n.id]?.starsEarned ?: 0) == 0
            }
            if (anyOpenUncleared >= 0) anyOpenUncleared else nodes.lastIndex
        }
    }
    val frontierNode = nodes[frontierIndex]

    val chapterMetas = remember(nodes, questProgress, claimedChestIds, unlockedChapters) {
        val grouped = nodes.withIndex().groupBy { it.value.chapter }
        val starsByChapter = grouped.mapValues { (_, indexedNodes) ->
            indexedNodes.sumOf { questProgress[it.value.id]?.starsEarned ?: 0 }
        }
        grouped.entries.sortedBy { it.key }.map { (ch, indexedNodes) ->
            val first = indexedNodes.first()
            val earned = starsByChapter[ch] ?: 0
            val cleared = indexedNodes.count { (questProgress[it.value.id]?.starsEarned ?: 0) > 0 }
            val unlocked = ch in unlockedChapters
            val chestId = chestsByChapter[ch]?.chestId
            QuestChapterMeta(
                chapter = ch,
                name = first.value.chapterName,
                arcName = first.value.arcName,
                difficultyLabel = indexedNodes.last().value.difficulty.label,
                startIndex = first.index,
                stageCount = indexedNodes.size,
                clearedStages = cleared,
                earnedStars = earned,
                maxStars = indexedNodes.size * 3,
                unlocked = unlocked,
                chestClaimed = chestId != null && claimedChestIds.contains(chestId),
                unlockStarsRequired = QuestCampaignCatalog.starsRequiredForChapter(ch),
                prevChapterStars = starsByChapter[ch - 1] ?: 0,
                prevChapterUnlocked = ch == 1 || (ch - 1) in unlockedChapters,
                nextChapterStarsRequired = QuestCampaignCatalog.starsToUnlockNextChapter(ch),
                nextChapterUnlocked = (ch + 1) in unlockedChapters
            )
        }
    }

    val readyChests = remember(chapterMetas, chestsByChapter, claimedChestIds) {
        chapterMetas.mapNotNull { meta ->
            val chest = chestsByChapter[meta.chapter] ?: return@mapNotNull null
            if (!claimedChestIds.contains(chest.chestId) && meta.earnedStars >= chest.requiredStars) {
                meta to chest
            } else null
        }
    }

    val stageInChapterIndex = remember(nodes) {
        var curCh = -1
        var count = 0
        IntArray(nodes.size) { i ->
            val ch = nodes[i].chapter
            if (ch != curCh) {
                curCh = ch
                count = 0
            } else {
                count++
            }
            count
        }
    }

    val offsetForStage: (Int) -> androidx.compose.ui.unit.Dp = remember(stageInChapterIndex) {
        { idx ->
            when (stageInChapterIndex[idx] % 4) {
                0 -> (-36).dp
                1 -> 30.dp
                2 -> 40.dp
                else -> (-10).dp
            }
        }
    }

    val chapterThemes = remember(palette) {
        listOf(
            palette.emerald to palette.emeraldDeep,
            palette.sky to palette.skyDeep,
            palette.indigo to palette.indigoDeep,
            palette.amber to palette.amberDeep,
            palette.coral to palette.coralDeep
        )
    }

    // Smart jump avoids slow multi-second animated scrolling across 170 items
    fun jumpToListIndex(targetItemIndex: Int) {
        val current = listState.firstVisibleItemIndex
        val distance = kotlin.math.abs(current - targetItemIndex)
        scope.launch {
            if (distance > 14) {
                listState.scrollToItem(targetItemIndex.coerceAtLeast(0))
            } else {
                listState.animateScrollToItem(targetItemIndex.coerceAtLeast(0))
            }
        }
    }

    // Sync top chapter indicator dynamically with scrolled position
    val visibleChapter by remember {
        derivedStateOf {
            val firstIdx = (listState.firstVisibleItemIndex - 1).coerceIn(0, nodes.lastIndex)
            nodes[firstIdx].chapter
        }
    }
    val showStickyChapterBar by remember {
        derivedStateOf { listState.firstVisibleItemIndex >= 1 }
    }
    val showReturnToFrontier by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex >= 1 && visibleChapter != frontierNode.chapter
        }
    }

    // Post-quest map progression animation state (dotted line fill + spark -> next node unlock bloom)
    var animatingClearedIndex by remember { mutableIntStateOf(-1) }
    var animatingNextIndex by remember { mutableIntStateOf(-1) }
    val pathFillAnim = remember { Animatable(1f) }
    val nextUnlockScale = remember { Animatable(1f) }
    val nextUnlockBurst = remember { Animatable(0f) }

    // Scroll straight to the player's active frontier on first visit if they've progressed past Ch 1
    var didInitialAutoScroll by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!didInitialAutoScroll && recentQuestClearId == null && frontierIndex >= 4) {
            didInitialAutoScroll = true
            listState.scrollToItem((1 + frontierIndex - 1).coerceAtLeast(1))
        } else {
            didInitialAutoScroll = true
        }
    }

    // Choreographed map advance when returning after clearing a quest stage
    LaunchedEffect(recentQuestClearId) {
        val clearedId = recentQuestClearId ?: return@LaunchedEffect
        val clearedIdx = nodes.indexOfFirst { it.id == clearedId }
        if (clearedIdx < 0) {
            onConsumeRecentQuestClear()
            return@LaunchedEffect
        }
        val nextIdx = (clearedIdx + 1).takeIf {
            it < nodes.size && nodes[it].id in unlockedNodeIds
        } ?: -1

        animatingClearedIndex = clearedIdx
        animatingNextIndex = nextIdx
        pathFillAnim.snapTo(0f)
        nextUnlockScale.snapTo(if (nextIdx >= 0) 0.84f else 1f)
        nextUnlockBurst.snapTo(0f)

        // Frame cleared node and next node in view
        val targetScrollIdx = (1 + clearedIdx).coerceAtLeast(1)
        val dist = kotlin.math.abs(listState.firstVisibleItemIndex - targetScrollIdx)
        if (dist > 10) {
            listState.scrollToItem((targetScrollIdx - 1).coerceAtLeast(0))
        }
        listState.animateScrollToItem((targetScrollIdx - 1).coerceAtLeast(0))

        // Pause briefly on the newly cleared node before animating the path
        delay(220L)

        // Fill the connecting path toward the next node
        if (nextIdx >= 0) {
            pathFillAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
            )
            // Trigger unlock pop as the path reaches the next stage
            SoundEffectEngine.playTierUp()
            launch {
                nextUnlockScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch {
                nextUnlockBurst.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing)
                )
            }
            delay(180L)
            // Gently glide down to center the newly unlocked next stage
            if (nodes[nextIdx].chapter != nodes[clearedIdx].chapter) {
                listState.animateScrollToItem((1 + nextIdx).coerceAtLeast(1))
            }
            delay(460L)
        } else {
            delay(300L)
        }

        animatingClearedIndex = -1
        animatingNextIndex = -1
        onConsumeRecentQuestClear()
    }

    AtmosphericScreenCanvas(scrollState = listState, modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.example.ui.components.AppTabHeader(
                        title = "Quests",
                        subtitle = "${currentRank.title} · ★ $totalStars/$maxStars",
                        onTitleClick = {
                            SoundEffectEngine.playTap()
                            showAtlasSheet = true
                        },
                        trailing = {
                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    showAtlasSheet = true
                                },
                                shape = RoundedCornerShape(50),
                                color = if (palette.isSpatialGlass) palette.glassCardSurface else MaterialTheme.colorScheme.surface,
                                border = if (palette.isSpatialGlass) {
                                    BorderStroke(
                                        1.dp,
                                        Brush.linearGradient(listOf(palette.glassRimTop, palette.glassRimBottom))
                                    )
                                } else {
                                    BorderStroke(1.dp, palette.border)
                                },
                                shadowElevation = if (palette.isDark || palette.isSpatialGlass) 0.dp else 1.5.dp,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 38.dp)
                                    .testTag("quest_open_atlas_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Map,
                                        contentDescription = "Open Chapter Campaign Atlas",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Ch $visibleChapter/${QuestCampaignCatalog.activeMaxChapter}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            SettingsGearButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onOpenSettings()
                                }
                            )
                        }
                    )

                    // Only shown when a milestone chest is actually unlocked & ready to claim
                    val firstReady = readyChests.firstOrNull()
                    if (firstReady != null) {
                        val (readyMeta, readyChest) = firstReady
                        Surface(
                            onClick = {
                                SoundEffectEngine.playTap()
                                val targetItemIdx = 1 + readyMeta.startIndex + readyMeta.stageCount - 1
                                jumpToListIndex(targetItemIdx)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.amberSoft,
                            border = BorderStroke(1.2.dp, palette.amber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("quest_ready_chest_pill")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CardGiftcard,
                                        contentDescription = "Ready milestone chest",
                                        tint = palette.amberDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (readyChests.size > 1) {
                                            "${readyChests.size} Chests Ready · Jump to Ch ${readyMeta.chapter}"
                                        } else {
                                            val gemTag = if (readyChest.rewardGems > 0) " · +${readyChest.rewardGems} Gems" else ""
                                            "Chest Ready · ${readyChest.chapterName} (+${readyChest.rewardCoins}c$gemTag)"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = palette.amberDeep,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Jump to chest",
                                    tint = palette.amberDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(nodes, key = { _, n -> n.id }) { index, node ->
                val isFirstInChapter = index == 0 || nodes[index - 1].chapter != node.chapter
                val isLastInChapter = index == nodes.lastIndex || nodes[index + 1].chapter != node.chapter
                val (chapterFill, chapterDeep) = chapterThemes[(node.chapter - 1) % chapterThemes.size]
                val unlocked = isNodeUnlocked(index)
                val progress = questProgress[node.id]
                val stars = progress?.starsEarned ?: 0
                val isCurrentFrontier = index == frontierIndex && unlocked && stars == 0
                val meta = chapterMetas[node.chapter - 1]
                val offsetDp = offsetForStage(index)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isFirstInChapter) {
                        Spacer(Modifier.height(6.dp))
                        QuestChapterHeaderBanner(
                            meta = meta,
                            fillColor = chapterFill,
                            deepColor = chapterDeep,
                            onClick = { showAtlasSheet = true }
                        )
                        Spacer(Modifier.height(18.dp))
                    } else {
                        val prevOffset = offsetForStage(index - 1)
                        val isAnimatingConnector = index == animatingNextIndex
                        val prevStageCleared = (questProgress[nodes[index - 1].id]?.starsEarned ?: 0) > 0
                        val connectorLit = unlocked && prevStageCleared
                        QuestPathConnector(
                            fromOffset = prevOffset,
                            toOffset = offsetDp,
                            activeColor = chapterFill,
                            isLit = connectorLit,
                            fillProgress = when {
                                isAnimatingConnector -> pathFillAnim.value
                                connectorLit -> 1f
                                else -> 0f
                            },
                            showTravellingSpark = isAnimatingConnector
                        )
                        Spacer(Modifier.height(4.dp))
                    }

                    val isAnimatingNext = index == animatingNextIndex
                    QuestStageNodeRow(
                        node = node,
                        unlocked = unlocked,
                        stars = stars,
                        isCurrentFrontier = isCurrentFrontier,
                        offsetDp = offsetDp,
                        chapterFill = chapterFill,
                        equippedMascotId = equippedMascotId,
                        equippedHatId = equippedHatId,
                        equippedColorId = equippedColorId,
                        equippedFxId = equippedFxId,
                        justCleared = index == animatingClearedIndex,
                        unlockPopScale = if (isAnimatingNext) nextUnlockScale.value else 1f,
                        unlockBurstProgress = if (isAnimatingNext) nextUnlockBurst.value else 0f,
                        onSelect = {
                            SoundEffectEngine.playTap()
                            selectedNode = node
                        }
                    )

                    // Chapter Milestone Treasure Chest at the end of every chapter
                    if (isLastInChapter) {
                        val chest = chestsByChapter[node.chapter]
                        if (chest != null) {
                            Spacer(Modifier.height(14.dp))
                            val chStars = meta.earnedStars
                            val claimed = claimedChestIds.contains(chest.chestId)
                            val ready = !claimed && chStars >= chest.requiredStars
                            val chestState = when {
                                claimed -> QuestChestState.CLAIMED
                                ready -> QuestChestState.READY
                                else -> QuestChestState.LOCKED
                            }
                            val shakeNonce = lockedChestShakes[chest.chestId] ?: 0
                            val starProgress by animateFloatAsState(
                                targetValue = (chStars.toFloat() / chest.requiredStars.coerceAtLeast(1)).coerceIn(0f, 1f),
                                animationSpec = tween(durationMillis = 480),
                                label = "chest_star_progress_${chest.chestId}"
                            )
                            val handleOpenChest = {
                                onClaimChest(chest)
                                openingChest = Triple(chest, chapterFill, chapterDeep)
                            }

                            CleanCard(
                                borderColor = when {
                                    ready -> palette.amber
                                    claimed -> palette.success.copy(alpha = 0.55f)
                                    else -> palette.border
                                },
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .testTag("quest_chest_card_${chest.chestId}")
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        enabled = !claimed
                                    ) {
                                        if (ready) {
                                            handleOpenChest()
                                        } else {
                                            SoundEffectEngine.playTap()
                                            lockedChestShakes[chest.chestId] = shakeNonce + 1
                                        }
                                    }
                            ) {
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
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    when {
                                                        ready -> palette.amberSoft
                                                        claimed -> palette.successSoft
                                                        else -> palette.subtleSurface
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AnimatedQuestChest(
                                                state = chestState,
                                                accentColor = chapterFill,
                                                accentDeep = chapterDeep,
                                                shakeNonce = shakeNonce,
                                                size = 58.dp
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = chest.chapterName,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = if (chest.rewardGems > 0) {
                                                    "+${chest.rewardCoins}c · +${chest.rewardGems} Gems · +${chest.rewardXp} XP"
                                                } else {
                                                    "+${chest.rewardCoins} coins · +${chest.rewardXp} XP"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (ready) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(palette.subtleSurface)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxHeight()
                                                            .fillMaxWidth(starProgress)
                                                            .clip(RoundedCornerShape(50))
                                                            .background(
                                                                when {
                                                                    claimed -> palette.success
                                                                    ready -> palette.amber
                                                                    else -> chapterFill
                                                                }
                                                            )
                                                    )
                                                }
                                                Text(
                                                    text = if (claimed) "Claimed" else "$chStars/${chest.requiredStars}★",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = when {
                                                        claimed -> palette.successDeep
                                                        ready -> palette.amberDeep
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    when {
                                        claimed -> Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.successSoft
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Opened chest",
                                                    tint = palette.success,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Opened",
                                                    color = palette.successDeep,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }
                                        ready -> ChunkyButton(
                                            text = "Open",
                                            containerColor = palette.amber,
                                            lipColor = palette.amberLip,
                                            contentColor = palette.onAmber,
                                            height = 48.dp,
                                            testTag = "open_${chest.chestId}",
                                            onClick = handleOpenChest,
                                            modifier = Modifier.width(88.dp)
                                        )
                                        else -> Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.subtleSurface
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Lock,
                                                    contentDescription = "Locked chest",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "${chest.requiredStars}★",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

            if (!QuestCampaignCatalog.SEASON_2_ENABLED) {
                item(key = "season_2_coming_soon_banner") {
                    Season2ComingSoonBanner(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                }
            }
        }

        // Floating Sticky Chapter Dock (prev/next chapter + tap to open 5-Arc Atlas anywhere on map)
        AnimatedVisibility(
            visible = showStickyChapterBar,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            val stickyMeta = chapterMetas[(visibleChapter - 1).coerceIn(0, chapterMetas.lastIndex)]
            val (sFill, sDeep) = chapterThemes[(stickyMeta.chapter - 1) % chapterThemes.size]
            StickyChapterNavigatorBar(
                meta = stickyMeta,
                totalChapters = chapterMetas.size,
                chapterFill = sFill,
                chapterDeep = sDeep,
                onPrevChapter = {
                    val prev = chapterMetas[(stickyMeta.chapter - 2).coerceAtLeast(0)]
                    jumpToListIndex(1 + prev.startIndex)
                },
                onNextChapter = {
                    val next = chapterMetas[stickyMeta.chapter.coerceAtMost(chapterMetas.lastIndex)]
                    jumpToListIndex(1 + next.startIndex)
                },
                onOpenAtlas = { showAtlasSheet = true }
            )
        }

        // Floating pill to jump back to the active stage while browsing other chapters
        AnimatedVisibility(
            visible = showReturnToFrontier,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 102.dp)
        ) {
            val (fFill, _) = chapterThemes[(frontierNode.chapter - 1) % chapterThemes.size]
            Surface(
                onClick = {
                    SoundEffectEngine.playTap()
                    jumpToListIndex(1 + frontierIndex)
                },
                shape = RoundedCornerShape(50),
                color = fFill,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("quest_floating_return_frontier")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Jump back to active stage",
                        tint = palette.contentColorFor(fFill),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Stage ${frontierNode.stageNumber}",
                        color = palette.contentColorFor(fFill),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }
        }

        val activeOpening = openingChest
        if (activeOpening != null) {
            QuestChestOpeningOverlay(
                chest = activeOpening.first,
                accentColor = activeOpening.second,
                accentDeep = activeOpening.third,
                onDismiss = { openingChest = null }
            )
        }
    }

    if (showAtlasSheet) {
        ChapterAtlasModalSheet(
            chapterMetas = chapterMetas,
            activeChapter = frontierNode.chapter,
            frontierNode = frontierNode,
            totalStars = totalStars,
            maxStars = maxStars,
            chapterThemes = chapterThemes,
            onContinueFrontier = {
                showAtlasSheet = false
                jumpToListIndex(1 + frontierIndex)
            },
            onSelectChapter = { meta ->
                showAtlasSheet = false
                jumpToListIndex(1 + meta.startIndex)
            },
            onDismiss = { showAtlasSheet = false }
        )
    }

    val active = selectedNode
    if (active != null) {
        val (chFill, chDeep) = chapterThemes[(active.chapter - 1) % chapterThemes.size]
        val activeIndex = nodes.indexOfFirst { it.id == active.id }.coerceAtLeast(0)
        val activeUnlocked = isNodeUnlocked(activeIndex)
        val lockedReason = if (!activeUnlocked) {
            QuestCampaignCatalog.lockedReasonForNode(active, starsByNodeId)
        } else null
        QuestStageBriefingSheet(
            node = active,
            previousProgress = questProgress[active.id],
            isUnlocked = activeUnlocked,
            lockedReason = lockedReason,
            chapterFill = chFill,
            chapterDeep = chDeep,
            onDismiss = { selectedNode = null },
            onStart = { nodeToStart ->
                selectedNode = null
                onStartQuest(nodeToStart)
            }
        )
    }
}

@Composable
private fun Season2ComingSoonBanner(
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    com.example.ui.components.ObsidianHeroCard(
        glowColor = palette.indigo,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        modifier = modifier.testTag("quest_season_2_coming_soon_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFC4B5FD),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Season 2 · Ch 13–20",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.heroInk
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = palette.indigo.copy(alpha = 0.26f),
                border = BorderStroke(0.8.dp, Color(0xFFC4B5FD).copy(alpha = 0.45f))
            ) {
                Text(
                    text = "SOON",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    ),
                    color = Color(0xFFE0E7FF),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

