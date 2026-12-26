package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ResultMetric(
    val label: String,
    val value: String,
    val accentColor: Color? = null
)

data class ResultRewardPill(
    val text: String,
    val icon: ImageVector,
    val tint: Color
)

/**
 * Formats an animated hero value smoothly from 0 -> target when the leading token is an integer
 * (supports plain integers like "480", comma-formatted integers like "1,250", or ratios like "12/12").
 */
private fun formatRollingHeroValue(raw: String, progress: Float): String {
    if (progress >= 0.999f || raw.isBlank()) return raw
    val match = Regex("^([0-9][0-9,]*)(.*)$").find(raw.trim()) ?: return raw
    val numToken = match.groupValues[1]
    val suffix = match.groupValues[2]
    val target = numToken.replace(",", "").toIntOrNull() ?: return raw
    if (target <= 0) return raw
    val current = (target * progress).roundToInt().coerceIn(0, target)
    val formatted = if (numToken.contains(",")) {
        java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(current)
    } else {
        current.toString()
    }
    return "$formatted$suffix"
}

/**
 * Unified end-screen layout shared across every mode (Quests, Sprints, Exam Blitz,
 * Warm-Up, Memory Vault, Mistake Redemption, Arcade, Duels).
 *
 * Uses one-shot spring/tween entrance animations with no idle infinite loops:
 * - Hero card springs in with a one-shot sheen sweep on victory
 * - Score rolls from 0 to target
 * - Earned stars animate in sequentially
 * - Reward pills and metric cells stagger into place
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun UnifiedResultSummaryScaffold(
    kicker: String,
    headline: String,
    heroGlow: Color,
    metrics: List<ResultMetric>,
    primaryActionLabel: String,
    primaryActionColor: Color,
    primaryActionContentColor: Color,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String,
    onSecondaryAction: () -> Unit,
    modifier: Modifier = Modifier,
    heroValue: String = "",
    heroValueLabel: String = "SCORE",
    subtitle: String? = null,
    starsEarned: Int? = null,
    bannerText: String? = null,
    bannerColor: Color? = null,
    rewards: List<ResultRewardPill> = emptyList(),
    leadingBadge: (@Composable () -> Unit)? = null,
    heroCenterOverride: (@Composable ColumnScope.() -> Unit)? = null,
    supportingContent: (@Composable ColumnScope.() -> Unit)? = null,
    primaryActionIcon: ImageVector? = null,
    primaryActionTag: String = "summary_primary_action",
    secondaryActionTag: String = "summary_secondary_action",
    onShare: (() -> Unit)? = null,
    shareTag: String = "summary_share_button",
    showConfetti: Boolean = false,
    confettiKey: Int = 1
) {
    val palette = LocalNumSparkPalette.current

    // One-shot celebration choreography animatables (all stop cleanly after <1.2s)
    val heroEnter = remember(confettiKey, heroValue, headline) { Animatable(0f) }
    val scoreRoll = remember(confettiKey, heroValue) { Animatable(0f) }
    val sheenProgress = remember(confettiKey, showConfetti) { Animatable(0f) }
    val badgeHalo = remember(confettiKey, showConfetti) { Animatable(0f) }
    val rewardsEnter = remember(confettiKey, rewards.size) { Animatable(0f) }
    val metricsEnter = remember(confettiKey, metrics.size) { Animatable(0f) }
    val footerEnter = remember(confettiKey) { Animatable(0f) }
    val starScales = remember(confettiKey, starsEarned) {
        List(3) { Animatable(0f) }
    }
    val starHalos = remember(confettiKey, starsEarned) {
        List(3) { Animatable(0f) }
    }

    LaunchedEffect(confettiKey, heroValue, headline, starsEarned, showConfetti) {
        heroEnter.snapTo(0f)
        scoreRoll.snapTo(0f)
        sheenProgress.snapTo(0f)
        badgeHalo.snapTo(0f)
        rewardsEnter.snapTo(0f)
        metricsEnter.snapTo(0f)
        footerEnter.snapTo(0f)
        starScales.forEach { it.snapTo(0f) }
        starHalos.forEach { it.snapTo(0f) }

        launch {
            heroEnter.animateTo(
                1f,
                spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            delay(90L)
            scoreRoll.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        }
        if (showConfetti || (starsEarned != null && starsEarned > 0)) {
            launch {
                delay(180L)
                sheenProgress.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
            }
            launch {
                delay(140L)
                badgeHalo.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
            }
        }
        if (starsEarned != null) {
            for (i in 0 until 3) {
                val earned = (i + 1) <= starsEarned
                launch {
                    delay(240L + i * 190L)
                    if (earned) {
                        launch {
                            starScales[i].animateTo(
                                1f,
                                spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                        starHalos[i].animateTo(1f, tween(480, easing = FastOutSlowInEasing))
                    } else {
                        starScales[i].animateTo(1f, tween(220))
                    }
                }
            }
        }
        launch {
            delay(280L)
            rewardsEnter.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
            )
        }
        launch {
            delay(220L)
            metricsEnter.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180L)
            footerEnter.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        }
    }

    val displayedHeroValue = formatRollingHeroValue(heroValue, scoreRoll.value)

    AtmosphericScreenCanvas(modifier = modifier, auraColor = heroGlow) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val stacked = maxWidth < 360.dp || LocalDensity.current.fontScale > 1.2f
            val scrollActions = stacked || maxHeight < 400.dp
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 540.dp)
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .then(if (scrollActions) Modifier.verticalScroll(scroll) else Modifier)
            ) {
                // Scrollable Body (centered vertically when content fits comfortably)
                Column(
                    modifier = Modifier
                        .then(if (scrollActions) Modifier else Modifier.weight(1f).verticalScroll(scroll))
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 1. SIGNATURE OBSIDIAN RESULT HERO WITH ONE-SHOT VICTORY SHEEN
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val t = heroEnter.value
                                val s = 0.93f + 0.07f * t
                                scaleX = s
                                scaleY = s
                                alpha = t.coerceIn(0f, 1f)
                                translationY = (1f - t) * 28f
                            }
                            .clip(RoundedCornerShape(28.dp))
                            .drawWithContent {
                                drawContent()
                                val p = sheenProgress.value
                                if (p > 0.01f && p < 0.99f) {
                                    val sweepX = size.width * (-0.35f + 1.75f * p)
                                    val bandW = size.width * 0.42f
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.White.copy(alpha = 0.13f),
                                                heroGlow.copy(alpha = 0.10f),
                                                Color.Transparent
                                            ),
                                            start = Offset(sweepX - bandW, 0f),
                                            end = Offset(sweepX + bandW, size.height)
                                        )
                                    )
                                }
                            }
                    ) {
                        ObsidianHeroCard(
                            glowColor = heroGlow,
                            cornerRadius = 28.dp,
                            contentPadding = PaddingValues(22.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Header Row: Mascot/Icon Pod + Kicker + Headline
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (leadingBadge != null) {
                                        Box(
                                            modifier = Modifier.size(64.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            // One-shot expanding celebration halo behind mascot/badge
                                            val haloT = badgeHalo.value
                                            if (haloT > 0.01f && haloT < 0.99f) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(60.dp)
                                                        .graphicsLayer {
                                                            val s = 0.92f + haloT * 0.42f
                                                            scaleX = s
                                                            scaleY = s
                                                            alpha = (1f - haloT) * 0.48f
                                                        }
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(heroGlow)
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(60.dp)
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(palette.heroSurfaceElevated)
                                                    .drawWithCache {
                                                        val glowBrush = Brush.radialGradient(
                                                            colors = listOf(heroGlow.copy(alpha = 0.36f), Color.Transparent)
                                                        )
                                                        onDrawBehind {
                                                            drawCircle(brush = glowBrush)
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                leadingBadge()
                                            }
                                        }
                                        Spacer(Modifier.width(14.dp))
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = kicker.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                letterSpacing = 0.8.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = palette.heroAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = headline,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = palette.heroInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!subtitle.isNullOrBlank()) {
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.heroMutedInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Celebratory Staggered Star Showcase Row (for Quests)
                                if (starsEarned != null) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = palette.heroSurfaceElevated.copy(alpha = 0.85f),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (starsEarned > 0) palette.amber.copy(alpha = 0.32f)
                                            else Color.White.copy(alpha = 0.08f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp, horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            for (idx in 0 until 3) {
                                                val sNum = idx + 1
                                                val earned = sNum <= starsEarned
                                                val scale = starScales[idx].value
                                                val halo = starHalos[idx].value
                                                val starSize = if (idx == 1) 38.dp else 32.dp
                                                Box(
                                                    modifier = Modifier
                                                        .padding(horizontal = 8.dp)
                                                        .size(44.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (earned && halo > 0.01f && halo < 0.99f) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .graphicsLayer {
                                                                    val hs = 0.7f + halo * 0.95f
                                                                    scaleX = hs
                                                                    scaleY = hs
                                                                    alpha = (1f - halo) * 0.55f
                                                                }
                                                                .clip(CircleShape)
                                                                .background(palette.amber)
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = if (earned) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                        contentDescription = if (earned) "Star $sNum earned" else "Star $sNum empty",
                                                        tint = if (earned) palette.amber else Color.White.copy(alpha = 0.22f),
                                                        modifier = Modifier
                                                            .size(starSize)
                                                            .graphicsLayer {
                                                                scaleX = scale.coerceAtLeast(0.01f)
                                                                scaleY = scale.coerceAtLeast(0.01f)
                                                                rotationZ = if (earned) (1f - scale) * -18f else 0f
                                                            }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Focal Metric OR Custom Center Scoreboard (for Duels)
                                if (heroCenterOverride != null) {
                                    heroCenterOverride()
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Column {
                                            Text(
                                                text = heroValueLabel.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    letterSpacing = 0.8.sp
                                                ),
                                                color = palette.heroMutedInk
                                            )
                                            Text(
                                                text = displayedHeroValue,
                                                style = MaterialTheme.typography.displayLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 44.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = palette.heroInk
                                            )
                                        }

                                        if (rewards.isNotEmpty()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.graphicsLayer {
                                                    val r = rewardsEnter.value
                                                    scaleX = 0.85f + 0.15f * r
                                                    scaleY = 0.85f + 0.15f * r
                                                    alpha = r.coerceIn(0f, 1f)
                                                }
                                            ) {
                                                rewards.forEach { pill ->
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = palette.heroSurfaceElevated,
                                                        border = BorderStroke(0.9.dp, pill.tint.copy(alpha = 0.34f))
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = pill.icon,
                                                                contentDescription = null,
                                                                tint = pill.tint,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                            Text(
                                                                text = pill.text,
                                                                style = MaterialTheme.typography.labelMedium.copy(
                                                                    fontFamily = JetBrainsMonoFontFamily,
                                                                    fontWeight = FontWeight.Bold
                                                                ),
                                                                color = palette.heroInk
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (rewards.isNotEmpty()) {
                                    LocalRewardActivity.current?.let { open ->
                                        androidx.compose.material3.TextButton(onClick = open) {
                                            Text("Saved on device · View reward history", color = palette.heroInk,
                                                style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }

                                // Optional Single Callout Banner (Level Up / New Best / Next Star)
                                if (!bannerText.isNullOrBlank()) {
                                    val bColor = bannerColor ?: palette.amber
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = bColor.copy(alpha = 0.16f),
                                        border = BorderStroke(0.8.dp, bColor.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = bannerText,
                                            color = bColor,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                        )
                                    }
                                }

                                // Crisp Elevated Glass Telemetry Cells
                                if (metrics.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                val m = metricsEnter.value
                                                alpha = m.coerceIn(0f, 1f)
                                                translationY = (1f - m) * 16f
                                            },
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        metrics.forEach { metric ->
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = palette.heroSurfaceElevated.copy(alpha = 0.78f),
                                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f)),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 6.dp, vertical = 10.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = metric.value,
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = metric.accentColor ?: palette.heroInk,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = metric.label.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontSize = 9.5.sp,
                                                            letterSpacing = 0.5.sp
                                                        ),
                                                        color = palette.heroMutedInk,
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

                    // 2. OPTIONAL SUPPORTING CONTENT (Collapsible Mistakes / Compact Goal Status)
                    if (supportingContent != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val m = metricsEnter.value
                                    alpha = m.coerceIn(0f, 1f)
                                    translationY = (1f - m) * 14f
                                }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                supportingContent()
                            }
                        }
                    }
                }

                // Keep all actions reachable when the footer would crowd out the result.
                FlowRow(
                    maxItemsInEachRow = if (stacked) 1 else 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val f = footerEnter.value
                            alpha = f.coerceIn(0f, 1f)
                            translationY = (1f - f) * 20f
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChunkyButton(
                        text = primaryActionLabel,
                        leadingIcon = primaryActionIcon,
                        containerColor = primaryActionColor,
                        contentColor = primaryActionContentColor,
                        onClick = {
                            SoundEffectEngine.playTap()
                            onPrimaryAction()
                        },
                        testTag = primaryActionTag,
                        wrapLabel = true,
                        modifier = if (stacked) Modifier.fillMaxWidth() else Modifier.weight(1f)
                    )
                    ChunkyButton(
                        text = secondaryActionLabel,
                        containerColor = palette.subtleSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            SoundEffectEngine.playTap()
                            onSecondaryAction()
                        },
                        testTag = secondaryActionTag,
                        wrapLabel = true,
                        modifier = if (stacked) Modifier.fillMaxWidth() else Modifier.weight(0.58f)
                    )
                    if (onShare != null) {
                        Surface(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onShare()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, palette.border),
                            shadowElevation = if (palette.isDark) 0.dp else 1.dp,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag(shareTag)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share result",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (showConfetti) {
                ConfettiBurstOverlay(triggerKey = confettiKey)
            }
        }
    }
}

internal val LocalRewardActivity = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }
