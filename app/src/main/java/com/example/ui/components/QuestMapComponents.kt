package com.example.ui.components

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.QuestProgressEntity
import com.example.data.model.GameCatalog
import com.example.data.model.QuestCampaignCatalog
import com.example.data.model.QuestNode
import com.example.data.model.QuestRuleType
import com.example.data.model.QuestTipKind
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily

data class QuestChapterMeta(
    val chapter: Int,
    val name: String,
    val arcName: String,
    val difficultyLabel: String,
    val startIndex: Int,
    val stageCount: Int,
    val clearedStages: Int,
    val earnedStars: Int,
    val maxStars: Int,
    val unlocked: Boolean,
    val chestClaimed: Boolean,
    val unlockStarsRequired: Int = 0,
    val prevChapterStars: Int = 0,
    val prevChapterUnlocked: Boolean = true,
    val nextChapterStarsRequired: Int = 0,
    val nextChapterUnlocked: Boolean = false
)

/**
 * Compact Campaign Rank progression strip motivating long-term star grinding from Beginner to Pro.
 */
@Composable
fun QuestCampaignRankBanner(
    totalStars: Int,
    maxStars: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val rank = remember(totalStars) { QuestCampaignCatalog.rankForStars(totalStars) }
    val nextStars = rank.nextRankStars
    val rankFraction by animateFloatAsState(
        targetValue = if (nextStars == null) {
            1f
        } else {
            val span = (nextStars - rank.minStars).coerceAtLeast(1)
            ((totalStars - rank.minStars).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        },
        animationSpec = tween(420),
        label = "campaign_rank_progress"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.subtleSurface,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quest_campaign_rank_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Campaign rank",
                        tint = palette.amber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = rank.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (nextStars != null && rank.nextRankTitle != null) {
                        "${(nextStars - totalStars).coerceAtLeast(0)}★ to ${rank.nextRankTitle}"
                    } else {
                        "MAX RANK · $totalStars/$maxStars★"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.amberDeep
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.border.copy(alpha = 0.65f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(rankFraction)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(palette.emerald, palette.amber)
                            )
                        )
                )
            }
        }
    }
}

/**
 * Floating sticky chapter navigation bar shown while scrolling deep into the 20-chapter
 * campaign: quick prev/next chapter buttons + tap center to open the 5-Arc Atlas.
 */
@Composable
fun StickyChapterNavigatorBar(
    meta: QuestChapterMeta,
    totalChapters: Int,
    chapterFill: Color,
    chapterDeep: Color,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenAtlas: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val hasPrev = meta.chapter > 1
    val hasNext = meta.chapter < totalChapters

    Surface(
        shape = RoundedCornerShape(50),
        color = if (palette.isSpatialGlass) palette.heroSurface else palette.dockSurface,
        border = BorderStroke(
            1.dp,
            if (palette.isSpatialGlass && palette.heroRimTop != Color.Unspecified) {
                palette.heroRimTop
            } else {
                Color.White.copy(alpha = 0.16f)
            }
        ),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("quest_sticky_chapter_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = {
                    if (hasPrev) {
                        SoundEffectEngine.playTap()
                        onPrevChapter()
                    }
                },
                enabled = hasPrev,
                shape = CircleShape,
                color = if (hasPrev) palette.heroSurfaceElevated else Color.Transparent,
                modifier = Modifier
                    .size(42.dp)
                    .testTag("quest_sticky_prev_ch")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous chapter",
                        tint = if (hasPrev) palette.heroInk else palette.heroMutedInk.copy(alpha = 0.35f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        SoundEffectEngine.playTap()
                        onOpenAtlas()
                    }
                    .defaultMinSize(minHeight = 42.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("quest_sticky_open_atlas"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(chapterFill)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CH ${meta.chapter}/$totalChapters · ${meta.arcName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                letterSpacing = 0.5.sp
                            ),
                            color = palette.heroMutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = meta.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.heroInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${meta.earnedStars}/${meta.maxStars}★",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color(0xFFFDE047)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Open Chapter Atlas",
                        tint = palette.heroMutedInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                onClick = {
                    if (hasNext) {
                        SoundEffectEngine.playTap()
                        onNextChapter()
                    }
                },
                enabled = hasNext,
                shape = CircleShape,
                color = if (hasNext) palette.heroSurfaceElevated else Color.Transparent,
                modifier = Modifier
                    .size(42.dp)
                    .testTag("quest_sticky_next_ch")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next chapter",
                        tint = if (hasNext) palette.heroInk else palette.heroMutedInk.copy(alpha = 0.35f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Curved S-path connector linking stage N-1's offset to stage N's offset inside a chapter.
 * Renders crisp rounded dots when locked, a luminous filled rail when unlocked, and supports
 * an animated dotted-line fill (`fillProgress` 0f..1f) with a travelling glow spark when
 * advancing from a newly cleared quest to the next stage.
 */
@Composable
fun QuestPathConnector(
    fromOffset: Dp,
    toOffset: Dp,
    activeColor: Color,
    isLit: Boolean,
    fillProgress: Float = if (isLit) 1f else 0f,
    showTravellingSpark: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val unlitColor = palette.border.copy(alpha = if (palette.isDark) 0.92f else 0.95f)
    val clampedFill = fillProgress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .drawWithCache {
                val centerX = size.width / 2f
                val startX = centerX + fromOffset.toPx()
                val endX = centerX + toOffset.toPx()
                val h = size.height

                val fullPath = Path().apply {
                    moveTo(startX, 0f)
                    cubicTo(
                        startX, h * 0.56f,
                        endX, h * 0.44f,
                        endX, h
                    )
                }
                val pathMeasure = PathMeasure().apply { setPath(fullPath, false) }
                val totalLen = pathMeasure.length
                val partialPath = Path()

                val dotStroke = Stroke(
                    width = 3.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(1.5.dp.toPx(), 8.5.dp.toPx()),
                        0f
                    )
                )
                val glowStroke = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                val mainStroke = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round)
                val coreStroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                val glowColor = activeColor.copy(alpha = 0.24f)
                val lineColor = activeColor.copy(alpha = 0.88f)
                val coreHighlight = Color.White.copy(alpha = 0.34f)
                val sparkOuterR = 10.dp.toPx()
                val sparkMidR = 5.dp.toPx()
                val sparkCoreR = 2.6.dp.toPx()

                onDrawBehind {
                    // Always draw the crisp dotted track beneath when not yet 100% filled
                    if (clampedFill < 0.995f) {
                        drawPath(path = fullPath, color = unlitColor, style = dotStroke)
                    }

                    if (clampedFill >= 0.995f) {
                        drawPath(path = fullPath, color = glowColor, style = glowStroke)
                        drawPath(path = fullPath, color = lineColor, style = mainStroke)
                        drawPath(path = fullPath, color = coreHighlight, style = coreStroke)
                    } else if (clampedFill > 0.01f && totalLen > 0f) {
                        val stopDist = totalLen * clampedFill
                        partialPath.reset()
                        pathMeasure.getSegment(0f, stopDist, partialPath, true)
                        drawPath(path = partialPath, color = glowColor, style = glowStroke)
                        drawPath(path = partialPath, color = lineColor, style = mainStroke)
                        drawPath(path = partialPath, color = coreHighlight, style = coreStroke)

                        if (showTravellingSpark) {
                            val tip = pathMeasure.getPosition(stopDist)
                            drawCircle(
                                color = activeColor.copy(alpha = 0.34f),
                                radius = sparkOuterR,
                                center = tip
                            )
                            drawCircle(
                                color = activeColor,
                                radius = sparkMidR,
                                center = tip
                            )
                            drawCircle(
                                color = Color.White,
                                radius = sparkCoreR,
                                center = tip
                            )
                        }
                    }
                }
            }
    )
}

/**
 * Chapter header card with accent rail, typography hierarchy, and star meter.
 */
@Composable
fun QuestChapterHeaderBanner(
    meta: QuestChapterMeta,
    fillColor: Color,
    deepColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val showNextGateBar = meta.unlocked && !meta.nextChapterUnlocked && meta.nextChapterStarsRequired > 0
    val barTargetFraction = when {
        showNextGateBar -> (meta.earnedStars.toFloat() / meta.nextChapterStarsRequired.coerceAtLeast(1)).coerceIn(0f, 1f)
        meta.unlocked -> (meta.earnedStars.toFloat() / meta.maxStars.coerceAtLeast(1)).coerceIn(0f, 1f)
        meta.prevChapterUnlocked && meta.unlockStarsRequired > 0 ->
            (meta.prevChapterStars.toFloat() / meta.unlockStarsRequired.coerceAtLeast(1)).coerceIn(0f, 1f)
        else -> 0f
    }
    val masteryFraction by animateFloatAsState(
        targetValue = barTargetFraction,
        animationSpec = tween(420),
        label = "ch_mastery_${meta.chapter}"
    )
    val chapterNumLabel = meta.chapter.toString().padStart(2, '0')
    val clickHandler = if (onClick != null) {
        {
            SoundEffectEngine.playTap()
            onClick()
        }
    } else null

    if (meta.unlocked) {
        ObsidianHeroCard(
            modifier = modifier,
            glowColor = fillColor,
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            onClick = clickHandler
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = chapterNumLabel,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 54.sp,
                        letterSpacing = (-2).sp
                    ),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.align(Alignment.TopEnd)
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(fillColor)
                                )
                                Text(
                                    text = "CH $chapterNumLabel · ${meta.arcName.uppercase()} · ${meta.difficultyLabel.uppercase()}",
                                    color = palette.heroMutedInk,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.6.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = meta.name,
                                color = palette.heroInk,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.heroSurfaceElevated,
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = palette.amber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${meta.earnedStars}/${meta.maxStars}",
                                    color = palette.heroInk,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.14f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(masteryFraction)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (showNextGateBar) palette.amber else fillColor)
                                )
                            }
                            Text(
                                text = if (showNextGateBar) {
                                    "${meta.earnedStars}/${meta.nextChapterStarsRequired}★"
                                } else {
                                    "${meta.clearedStages}/${meta.stageCount} cleared"
                                },
                                color = if (showNextGateBar) Color(0xFFFDE047) else palette.heroMutedInk,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (showNextGateBar) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }

                        val gateCaption = when {
                            showNextGateBar -> {
                                val remaining = (meta.nextChapterStarsRequired - meta.earnedStars).coerceAtLeast(0)
                                "${meta.clearedStages}/${meta.stageCount} cleared · $remaining★ more to unlock Ch ${meta.chapter + 1}"
                            }
                            meta.nextChapterStarsRequired > 0 && meta.nextChapterUnlocked ->
                                "${meta.clearedStages}/${meta.stageCount} cleared · Ch ${meta.chapter + 1} unlocked"
                            else ->
                                "${meta.clearedStages}/${meta.stageCount} cleared · Unlocks 2 stages ahead"
                        }
                        Text(
                            text = gateCaption,
                            color = if (showNextGateBar) palette.heroInk.copy(alpha = 0.88f) else palette.heroMutedInk,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        CleanCard(
            modifier = modifier.fillMaxWidth(),
            borderColor = if (palette.isDark) Color.Unspecified else palette.border.copy(alpha = 0.85f),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            onClick = clickHandler
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.subtleSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chapterNumLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${meta.arcName.uppercase()} · ${meta.difficultyLabel.uppercase()}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.5.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = meta.name,
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (meta.prevChapterUnlocked) palette.amberSoft else palette.subtleSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked chapter",
                                tint = if (meta.prevChapterUnlocked) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (meta.prevChapterUnlocked) {
                                    "${meta.prevChapterStars}/${meta.unlockStarsRequired}★"
                                } else {
                                    "${meta.unlockStarsRequired}★ Ch ${meta.chapter - 1}"
                                },
                                color = if (meta.prevChapterUnlocked) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                if (meta.prevChapterUnlocked && meta.unlockStarsRequired > 0) {
                    val remaining = (meta.unlockStarsRequired - meta.prevChapterStars).coerceAtLeast(0)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(palette.subtleSurface)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(masteryFraction)
                                    .clip(RoundedCornerShape(50))
                                    .background(palette.amber)
                            )
                        }
                        Text(
                            text = "Earn $remaining more ★ in Ch ${meta.chapter - 1} to unlock all ${meta.stageCount} stages",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (meta.unlockStarsRequired > 0) {
                    Text(
                        text = "Earn ${meta.unlockStarsRequired}★ in Ch ${meta.chapter - 1} to unlock all ${meta.stageCount} stages",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Tactile 3D quest disc with frontier pulse halo, 3-star golden ring, boss crown tag,
 * concept micro-badge, and companion mascot cheer.
 */
@Composable
fun QuestStageNodeRow(
    node: QuestNode,
    unlocked: Boolean,
    stars: Int,
    isCurrentFrontier: Boolean,
    offsetDp: Dp,
    chapterFill: Color,
    equippedMascotId: String,
    equippedHatId: String,
    equippedColorId: String,
    equippedFxId: String,
    onSelect: () -> Unit,
    justCleared: Boolean = false,
    unlockPopScale: Float = 1f,
    unlockBurstProgress: Float = 0f,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val isStarted = rememberIsLifecycleStarted()
    val clearedPop = remember(node.id, justCleared) { Animatable(if (justCleared) 0.78f else 1f) }
    LaunchedEffect(justCleared) {
        if (justCleared) {
            clearedPop.snapTo(0.80f)
            clearedPop.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
    }
    val pulseScaleState: androidx.compose.runtime.State<Float> = if (isCurrentFrontier && isStarted) {
        val inf = rememberInfiniteTransition(label = "frontier_halo_${node.id}")
        inf.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "halo_scale"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isCurrentFrontier && offsetDp >= 0.dp) {
            MascotAvatar2D(
                mascotId = equippedMascotId,
                mood = PipMood.CHEER,
                hatId = equippedHatId,
                colorId = equippedColorId,
                fxId = equippedFxId,
                size = 64.dp,
                modifier = Modifier.offset(x = offsetDp - 14.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(x = offsetDp)
                .defaultMinSize(minWidth = 88.dp)
                .testTag("quest_node_${node.id}")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onSelect() }
        ) {
            if (isCurrentFrontier) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (node.isBoss) palette.amber else chapterFill
                ) {
                    Text(
                        text = if (node.isBoss) "BOSS NEXT" else "UP NEXT",
                        color = palette.contentColorFor(if (node.isBoss) palette.amber else chapterFill),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
            } else if (node.isBoss && unlocked) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.amberSoft
                ) {
                    Text(
                        text = "BOSS",
                        color = palette.amberDeep,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            val discSize = if (node.isBoss) 80.dp else 70.dp
            val lipDepth = 6.dp
            val faceColor = when {
                !unlocked -> palette.subtleSurface
                node.isBoss -> palette.amber
                else -> chapterFill
            }
            val lipColor = when {
                !unlocked -> palette.border
                node.isBoss -> palette.amberLip
                else -> palette.lipColorFor(faceColor)
            }
            val discIconTint = palette.contentColorFor(faceColor)

            Box(
                modifier = Modifier
                    .size(discSize + 14.dp, discSize + lipDepth + 8.dp)
                    .graphicsLayer {
                        val combinedScale = (if (justCleared) clearedPop.value else 1f) * unlockPopScale
                        scaleX = combinedScale
                        scaleY = combinedScale
                    },
                contentAlignment = Alignment.Center
            ) {
                // One-shot expanding unlock bloom ring when path spark reaches this newly unlocked node
                if (unlockBurstProgress > 0.01f && unlockBurstProgress < 0.99f) {
                    Box(
                        modifier = Modifier
                            .size(discSize + 8.dp)
                            .graphicsLayer {
                                val bs = 0.85f + unlockBurstProgress * 0.82f
                                scaleX = bs
                                scaleY = bs
                                alpha = (1f - unlockBurstProgress) * 0.65f
                            }
                            .clip(CircleShape)
                            .background(faceColor)
                    )
                }

                // Frontier breathing pulse ring OR 3★ golden halo
                if (isCurrentFrontier) {
                    Box(
                        modifier = Modifier
                            .size(discSize + 10.dp)
                            .graphicsLayer {
                                val s = pulseScaleState.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(faceColor.copy(alpha = 0.22f))
                    )
                } else if (stars >= 3) {
                    Box(
                        modifier = Modifier
                            .size(discSize + 9.dp)
                            .clip(CircleShape)
                            .background(palette.amber.copy(alpha = 0.22f))
                    )
                }

                // 3D Disc body + lip
                Box(modifier = Modifier.size(discSize, discSize + lipDepth)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(discSize)
                            .clip(CircleShape)
                            .background(lipColor)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(discSize)
                            .clip(CircleShape)
                            .background(faceColor),
                        contentAlignment = Alignment.Center
                    ) {
                        // Top specular sheen arc
                        if (unlocked) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawArc(
                                    color = Color.White.copy(alpha = 0.22f),
                                    startAngle = 205f,
                                    sweepAngle = 130f,
                                    useCenter = false,
                                    topLeft = Offset(size.width * 0.12f, size.height * 0.10f),
                                    size = androidx.compose.ui.geometry.Size(size.width * 0.76f, size.height * 0.48f),
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }

                        when {
                            !unlocked -> Icon(
                                Icons.Rounded.Lock,
                                contentDescription = "Locked stage",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(24.dp)
                            )
                            node.isBoss -> Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = "Boss stage",
                                tint = discIconTint,
                                modifier = Modifier.size(32.dp)
                            )
                            stars > 0 -> Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Completed stage",
                                tint = discIconTint,
                                modifier = Modifier.size(30.dp)
                            )
                            else -> Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Play stage",
                                tint = discIconTint,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    // Compact stage number pill anchored bottom-right
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.2.dp, if (unlocked) faceColor else palette.border),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 3.dp, y = (-1).dp)
                    ) {
                        Text(
                            text = "${node.stageNumber}",
                            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (s in 1..3) {
                    Icon(
                        imageVector = if (s <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = null,
                        tint = if (s <= stars) palette.amber else palette.border,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            Text(
                text = node.title,
                color = if (unlocked) MaterialTheme.colorScheme.onBackground
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            val topicBit = node.conceptTag.ifBlank { node.ruleType.badge }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.subtleSurface
            ) {
                Text(
                    text = "$topicBit · ${node.operation.symbol}",
                    color = if (unlocked) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        if (isCurrentFrontier && offsetDp < 0.dp) {
            MascotAvatar2D(
                mascotId = equippedMascotId,
                mood = PipMood.CHEER,
                hatId = equippedHatId,
                colorId = equippedColorId,
                fxId = equippedFxId,
                size = 64.dp,
                modifier = Modifier.offset(x = offsetDp + 14.dp)
            )
        }
    }
}

/**
 * Interactive 20-Chapter / 5-Arc Atlas modal for instant navigation across 170 stages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterAtlasModalSheet(
    chapterMetas: List<QuestChapterMeta>,
    activeChapter: Int,
    frontierNode: QuestNode,
    totalStars: Int,
    maxStars: Int,
    chapterThemes: List<Pair<Color, Color>>,
    onContinueFrontier: () -> Unit,
    onSelectChapter: (QuestChapterMeta) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val (fFill, fDeep) = chapterThemes[(frontierNode.chapter - 1) % chapterThemes.size]

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Campaign Atlas",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "20 Chapters · 5 Learning Arcs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val clearedCh = chapterMetas.count { it.clearedStages >= it.stageCount }
                Surface(shape = RoundedCornerShape(50), color = palette.amberSoft) {
                    Text(
                        text = "$clearedCh / ${chapterMetas.size} done",
                        color = palette.amberDeep,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Campaign Rank Progress Card (organized neatly inside the Atlas drawer)
            QuestCampaignRankBanner(
                totalStars = totalStars,
                maxStars = maxStars
            )

            Spacer(Modifier.height(8.dp))

            // Quick-Continue Active Stage Row
            Surface(
                onClick = {
                    SoundEffectEngine.playTap()
                    onContinueFrontier()
                },
                shape = RoundedCornerShape(14.dp),
                color = fFill.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, fFill.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("atlas_continue_frontier")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "UP NEXT · CHAPTER ${frontierNode.chapter}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            color = fDeep
                        )
                        Text(
                            text = "Stage ${frontierNode.stageNumber}: ${frontierNode.title}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = fFill
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Jump to active stage",
                                tint = palette.contentColorFor(fFill),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Jump",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = palette.contentColorFor(fFill)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Arc section filter chips (Season 1 = Arcs I–III; Season 2 unlocks Arcs IV–V)
            val arcFilters = remember(chapterMetas.size) {
                buildList {
                    add(0 to "All (${chapterMetas.size})")
                    add(1 to "Arc I · Ch 1–4")
                    add(2 to "Arc II · Ch 5–8")
                    add(3 to "Arc III · Ch 9–12")
                    if (QuestCampaignCatalog.SEASON_2_ENABLED) {
                        add(4 to "Arc IV · Ch 13–16")
                        add(5 to "Arc V · Ch 17–20")
                    }
                }
            }
            var selectedArc by remember { mutableIntStateOf(0) }
            val filteredMetas = remember(chapterMetas, selectedArc) {
                if (selectedArc == 0) {
                    chapterMetas
                } else {
                    val startCh = (selectedArc - 1) * 4 + 1
                    val endCh = selectedArc * 4
                    chapterMetas.filter { it.chapter in startCh..endCh }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(arcFilters, key = { it.first }) { (arcIdx, label) ->
                    val isSelected = selectedArc == arcIdx
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            selectedArc = arcIdx
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) palette.emerald else palette.subtleSurface,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("atlas_arc_filter_$arcIdx")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) palette.contentColorFor(palette.emerald) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 390.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredMetas, key = { it.chapter }) { meta ->
                    val (chFill, chDeep) = chapterThemes[(meta.chapter - 1) % chapterThemes.size]
                    val isCurrent = meta.chapter == activeChapter
                    val isDone = meta.earnedStars >= meta.maxStars
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onSelectChapter(meta)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isCurrent) chFill.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) chFill else palette.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("atlas_chapter_${meta.chapter}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (meta.unlocked) chFill else palette.subtleSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${meta.chapter}",
                                        color = if (meta.unlocked) palette.contentColorFor(chFill) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = meta.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isCurrent) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = chFill.copy(alpha = 0.2f)) {
                                                Text(
                                                    text = "ACTIVE",
                                                    color = chDeep,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 11.sp
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    val atlasSubtitle = when {
                                        meta.unlocked && !meta.nextChapterUnlocked && meta.nextChapterStarsRequired > 0 ->
                                            "${meta.arcName} · ${meta.earnedStars}/${meta.nextChapterStarsRequired}★ for Ch ${meta.chapter + 1}"
                                        meta.unlocked ->
                                            "${meta.arcName} · ${meta.clearedStages}/${meta.stageCount} stages"
                                        meta.prevChapterUnlocked && meta.unlockStarsRequired > 0 ->
                                            "${meta.arcName} · ${meta.prevChapterStars}/${meta.unlockStarsRequired}★ in Ch ${meta.chapter - 1}"
                                        meta.unlockStarsRequired > 0 ->
                                            "${meta.arcName} · Need ${meta.unlockStarsRequired}★ in Ch ${meta.chapter - 1}"
                                        else ->
                                            "${meta.arcName} · ${meta.stageCount} stages"
                                    }
                                    Text(
                                        text = atlasSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${meta.earnedStars}/${meta.maxStars}★",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (meta.earnedStars > 0) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                when {
                                    isDone -> Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Mastered",
                                        tint = palette.success,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    !meta.unlocked -> Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = "Locked",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!QuestCampaignCatalog.SEASON_2_ENABLED && selectedArc == 0) {
                    item(key = "atlas_season_2_teaser") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.indigoSoft,
                            border = BorderStroke(1.dp, palette.indigo.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("atlas_season_2_teaser")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(palette.indigo),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Season 2 coming soon",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Season 2 · Coming Soon",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "New worlds & bosses brewing ✨",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

/**
 * Minimal, first-glance Stage Briefing sheet:
 * - Zone 1: Clean left-aligned stage title & subtitle (no pill clutter)
 * - Zone 2: High-contrast Obsidian Insight card (structured fact chips for Recall, bold formula-first for Shortcuts)
 * - Zone 3: Single compact 3-column goal strip + 1-line 3★ benchmark + full-width launch button
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestStageBriefingSheet(
    node: QuestNode,
    previousProgress: QuestProgressEntity?,
    isUnlocked: Boolean = true,
    lockedReason: String? = null,
    chapterFill: Color,
    chapterDeep: Color,
    onDismiss: () -> Unit,
    onStart: (QuestNode) -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val assistActive = node.assistEligible &&
        (previousProgress?.starsEarned ?: 0) == 0 &&
        (previousProgress?.consecutiveFailures ?: 0) >= 3
    val displayNode = remember(node, assistActive) { node.withAdaptiveAssist(assistActive) }
    val threeStarTarget = node.threeStarTarget
    val threeStarAcc = node.threeStarAccuracy
    val accent = if (node.isBoss) palette.amber else chapterFill

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Subtle handle bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.border)
            )

            // ZONE 1: Calm Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val kicker = buildString {
                        if (!isUnlocked) append("LOCKED · ")
                        if (node.isBoss) append("BOSS · ")
                        append("STAGE ${node.stageNumber} · CH ${node.chapter} · ${node.durationSeconds}S")
                    }
                    Text(
                        text = kicker,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (node.isBoss) palette.amberDeep else chapterDeep
                    )
                    Text(
                        text = node.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = node.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (previousProgress != null && previousProgress.starsEarned > 0) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (s in 1..3) {
                            Icon(
                                imageVector = if (s <= previousProgress.starsEarned) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = null,
                                tint = if (s <= previousProgress.starsEarned) palette.amber else palette.border,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // ZONE 2: First-Glance Recall Sheet or Shortcut (Single High-Contrast Focal Card)
            if (node.tipKind != QuestTipKind.NONE && (node.exampleWalkthrough.isNotBlank() || node.learningTip.isNotBlank())) {
                val isRecall = node.tipKind == QuestTipKind.RECALL
                val insightGlow = if (isRecall) palette.indigo else palette.sky
                ObsidianHeroCard(
                    glowColor = insightGlow,
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isRecall) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = palette.heroAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isRecall) {
                                    "MEMORIZE FIRST"
                                } else {
                                    "SHORTCUT · ${node.conceptTag.ifBlank { "TIP" }.uppercase()}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.heroAccent
                            )
                        }

                        if (isRecall && node.exampleWalkthrough.isNotBlank()) {
                            // Structured 2-column scannable fact grid for instant visual grasping
                            val facts = remember(node.exampleWalkthrough) {
                                node.exampleWalkthrough.split("·").map { it.trim() }.filter { it.isNotEmpty() }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                facts.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { fact ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = palette.heroSurfaceElevated,
                                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.10f)),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = fact,
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = palette.heroInk,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                        if (pair.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            // Formula-first visual anchor for mental shortcuts
                            if (node.exampleWalkthrough.isNotBlank()) {
                                Text(
                                    text = node.exampleWalkthrough,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.heroInk
                                )
                            }
                            if (node.learningTip.isNotBlank()) {
                                Text(
                                    text = node.learningTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.heroMutedInk
                                )
                            }
                        }
                    }
                }
            }

            // ZONE 3: Single Clean 3-Column Target Bar + Quiet 3★ Footnote
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (assistActive) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.skySoft,
                        border = BorderStroke(1.dp, palette.sky.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("briefing_adaptive_assist_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.skyDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Adaptive Assist Active · Easier numbers & targets after 3 tries",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.skyDeep
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StageBriefSpec(
                            "GOAL",
                            "${displayNode.targetCorrect} solved",
                            if (assistActive) palette.skyDeep else MaterialTheme.colorScheme.onSurface
                        )
                        StageBriefSpec(
                            "ACCURACY",
                            "≥${displayNode.targetAccuracy}%",
                            if (assistActive) palette.skyDeep else MaterialTheme.colorScheme.onSurface
                        )
                        if (displayNode.targetCombo > 0) {
                            StageBriefSpec(
                                "STREAK",
                                "${displayNode.targetCombo}×",
                                if (assistActive) palette.skyDeep else palette.amberDeep
                            )
                        } else {
                            val reward = if ((previousProgress?.starsEarned ?: 0) > 0) {
                                "+${GameCatalog.questReplayCoins(node.rewardCoins)}c"
                            } else {
                                "+${node.rewardCoins}c"
                            }
                            StageBriefSpec("REWARD", reward, palette.emeraldDeep)
                        }
                    }
                }

                Text(
                    text = "3★ Master: $threeStarTarget solved · $threeStarAcc% acc",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Launch CTA
            if (isUnlocked) {
                val btnFace = accent
                val btnLip = if (node.isBoss) palette.amberLip else palette.lipColorFor(chapterFill)
                val btnFg = if (node.isBoss) palette.onAmber else palette.contentColorFor(chapterFill)
                ChunkyButton(
                    text = "Start Stage",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    containerColor = btnFace,
                    lipColor = btnLip,
                    contentColor = btnFg,
                    onClick = { onStart(node) },
                    testTag = "launch_quest_stage_button",
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.subtleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("locked_quest_stage_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked stage",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = lockedReason
                                ?: "Earn ${QuestCampaignCatalog.starsRequiredForChapter(node.chapter)}★ in Ch ${(node.chapter - 1).coerceAtLeast(1)} to unlock",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StageBriefSpec(label: String, value: String, color: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

