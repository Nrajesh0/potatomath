package com.example.ui.components

import com.example.data.repository.streakAfterPractice
import com.example.data.repository.canClaimStreak
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.DailyMissionEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.dailyMilestoneChests
import com.example.data.model.GameCatalog
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette

@Composable
fun StreakDailyPulseCard(
    profile: UserProfileEntity,
    heatmapActivity: Map<Long, Int>,
    todayEpochDay: Long,
    onPractice: () -> Unit = {},
    progress: com.example.data.repository.FreyaProgress = com.example.data.repository.FreyaProgress(),
    freyaOwned: Boolean = false,
    onClaimFreya: () -> Unit = {},
    onStudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val claimedToday = !profile.canClaimStreak(todayEpochDay)
    val projectedStreak = if (claimedToday) maxOf(1, profile.currentStreak)
        else profile.streakAfterPractice(todayEpochDay).days
    val cycleSize = GameCatalog.streakCalendarRewards.size
    val activeCycleDay = ((projectedStreak - 1) % cycleSize) + 1
    val cycleOffset = projectedStreak - activeCycleDay
    val todayReward = GameCatalog.streakRewardForStreak(projectedStreak)
    val isGemReward = todayReward.gems > 0
    val accentColor = if (isGemReward) Color(0xFF38BDF8) else Color(0xFFF59E0B)
    val accentGlow = if (isGemReward) Color(0xFF0EA5E9) else Color(0xFFFB923C)

    val claimText = if (claimedToday) "Done" else "Practice"
    val activeDays = if (claimedToday) projectedStreak else projectedStreak - 1
    val nextMilestone = remember(activeDays, profile.claimedStreakMilestones) {
        val claimed = profile.claimedStreakMilestones.split(',').mapNotNull { it.trim().toIntOrNull() }
        GameCatalog.streakMilestones.firstOrNull { it.streakDays > activeDays && it.streakDays !in claimed }
    }

    // 2026 Fluid Motion Drivers (lifecycle-gated & read only in draw/graphicsLayer phases)
    val shouldAnimate = rememberIsLifecycleStarted() && !claimedToday
    val flamePulseState: State<Float>
    val shimmerSweepState: State<Float>
    if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "streak_card_motion")
        flamePulseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "streak_flame_pulse"
        )
        shimmerSweepState = infinite.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, delayMillis = 600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "streak_shimmer"
        )
    } else {
        flamePulseState = remember { mutableFloatStateOf(0.35f) }
        shimmerSweepState = remember { mutableFloatStateOf(-0.35f) }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed && !claimedToday) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "streak_press_scale"
    )

    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        shape = cardShape,
        color = palette.heroSurface,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (claimedToday) 0.25f else 0.55f),
                    Color.White.copy(alpha = 0.12f),
                    accentGlow.copy(alpha = 0.28f)
                )
            )
        ),
        shadowElevation = if (palette.isDark) 0.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(cardShape)

            .testTag("streak_daily_pulse_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val auraCenter = Offset(size.width * 0.12f, size.height * 0.35f)
                    val baseAuraRadius = (size.width * 0.39f).coerceAtLeast(1f)
                    val auraBrush = Brush.radialGradient(
                        colors = listOf(
                            accentGlow.copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        center = auraCenter,
                        radius = baseAuraRadius
                    )
                    val sweepHalfW = (size.width * 0.28f).coerceAtLeast(1f)
                    val shimmerBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.065f),
                            Color.Transparent
                        ),
                        startX = -sweepHalfW,
                        endX = sweepHalfW
                    )
                    onDrawBehind {
                        val flamePulse = flamePulseState.value
                        // Ambient radial ember/crystal aura behind the flame
                        drawCircle(
                            brush = auraBrush,
                            center = auraCenter,
                            radius = size.width * (0.34f + flamePulse * 0.05f),
                            alpha = (0.72f + flamePulse * 0.28f).coerceIn(0f, 1f)
                        )

                        // Subtle 2026 liquid glass shimmer sweep while reward is unclaimed
                        if (!claimedToday) {
                            val sweepCenterX = size.width * shimmerSweepState.value
                            translate(left = sweepCenterX) {
                                drawRect(
                                    brush = shimmerBrush,
                                    topLeft = Offset(-sweepHalfW, 0f),
                                    size = androidx.compose.ui.geometry.Size(sweepHalfW * 2f, size.height)
                                )
                            }
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("home_streak_reward_strip")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Row: Kinetic Flame + Streak Day + Spring Claim Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Breathing halo ring
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .graphicsLayer {
                                        val flamePulse = flamePulseState.value
                                        val s = 0.94f + flamePulse * 0.16f
                                        scaleX = s
                                        scaleY = s
                                        alpha = 0.35f + (1f - flamePulse) * 0.25f
                                    }
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.26f))
                            )
                            Surface(
                                shape = CircleShape,
                                color = accentColor.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = "Streak flame",
                                        tint = accentColor,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                val flamePulse = flamePulseState.value
                                                val s = 1.0f + flamePulse * 0.10f
                                                scaleX = s
                                                scaleY = s
                                                rotationZ = (flamePulse - 0.5f) * 6f
                                            }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "$activeDays-Day Streak",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = BricolageFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = palette.heroInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (claimedToday) {
                                    "Day $projectedStreak complete"
                        } else {
                            "Play for " + listOfNotNull(
                                "+${todayReward.coins} coins".takeIf { todayReward.coins > 0 },
                                "+${todayReward.gems} gems".takeIf { todayReward.gems > 0 }
                            ).joinToString(" & ")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.heroMutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    // Animated Kinetic Claim CTA
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            claimedToday -> palette.heroSurfaceElevated
                            else -> accentColor
                        },
                        border = if (claimedToday) {
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        } else null,
                        modifier = Modifier
                            .graphicsLayer {
                                if (!claimedToday) {
                                    val s = 1f + flamePulseState.value * 0.03f
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                            .clip(RoundedCornerShape(14.dp))
                        .clickable(interactionSource = interactionSource, indication = ripple(color = accentColor),
                            enabled = !claimedToday, onClick = onPractice)
                        .testTag("streak_practice_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (claimedToday) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = palette.emerald,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isGemReward) Icons.Rounded.Diamond else Icons.Rounded.MonetizationOn,
                                    contentDescription = null,
                                    tint = if (isGemReward) Color(0xFF041629) else Color(0xFF1F1503),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = claimText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = when {
                                    claimedToday -> palette.heroInk
                                    isGemReward -> Color(0xFF041629)
                                    else -> Color(0xFF1F1503)
                                },
                                maxLines = 1
                            )
                        }
                    }
                }

                // Bottom Row: Connected 7-Day Milestone Step Rail
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val railProgress = (activeCycleDay - 1).toFloat() / (cycleSize - 1).coerceAtLeast(1)
                    // Track behind nodes
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(railProgress)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(palette.emerald, accentColor)
                                    )
                                )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GameCatalog.streakCalendarRewards.forEach { reward ->
                            val isDone = reward.dayInCycle < activeCycleDay || (claimedToday && reward.dayInCycle <= activeCycleDay)
                            val isCurrent = !claimedToday && reward.dayInCycle == activeCycleDay
                            val hasGems = reward.gems > 0
                            val nodeColor = when {
                                isDone -> palette.emerald
                                isCurrent -> accentColor
                                hasGems -> Color(0xFF38BDF8).copy(alpha = 0.22f)
                                else -> palette.heroSurfaceElevated
                            }
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = CircleShape,
                                    color = nodeColor,
                                    border = BorderStroke(
                                        width = if (isCurrent) 1.5.dp else 1.dp,
                                        color = when {
                                            isCurrent -> Color.White.copy(alpha = 0.88f)
                                            isDone -> palette.emerald.copy(alpha = 0.6f)
                                            hasGems -> Color(0xFF38BDF8).copy(alpha = 0.45f)
                                            else -> Color.White.copy(alpha = 0.12f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .size(if (isCurrent) 30.dp else 26.dp)
                                        .graphicsLayer {
                                            if (isCurrent) {
                                                val s = 1f + flamePulseState.value * 0.08f
                                                scaleX = s
                                                scaleY = s
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when {
                                            isDone -> Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color(0xFF042318),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            hasGems -> Icon(
                                                imageVector = Icons.Rounded.Diamond,
                                                contentDescription = null,
                                                tint = if (isCurrent) Color(0xFF041629) else Color(0xFF7DD3FC),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            else -> Icon(
                                                imageVector = Icons.Rounded.MonetizationOn,
                                                contentDescription = null,
                                                tint = if (isCurrent) Color(0xFF1F1503) else Color(0xFFFBBF24),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    GameCatalog.streakCalendarRewards.forEach { reward ->
                        val day = cycleOffset + reward.dayInCycle
                        Text(
                            text = day.toString(),
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (day == projectedStreak) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (day == projectedStreak) palette.heroInk else palette.heroMutedInk,
                            maxLines = 1
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(palette.heroSurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null,
                        modifier = Modifier.size(20.dp), tint = palette.heroAccent)
                    Column(Modifier.weight(1f)) {
                        if (nextMilestone != null) {
                            Text("Next milestone · Day ${nextMilestone.streakDays}",
                                style = MaterialTheme.typography.labelMedium, color = palette.heroMutedInk)
                            val freeze = nextMilestone.bonusFreezes
                            Text("${nextMilestone.gems} gems" + if (freeze > 0) " + $freeze streak freeze" else "",
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                color = palette.heroInk)
                        } else {
                            Text("Milestones complete · Daily rewards continue",
                                style = MaterialTheme.typography.labelMedium, color = palette.heroInk)
                        }
                    }
                }
                FreyaStreakReward(progress, freyaOwned, onClaimFreya, onStudio)
            }
        }
    }
}

@Composable
fun FreyaStreakReward(
    progress: com.example.data.repository.FreyaProgress,
    owned: Boolean,
    onClaim: () -> Unit,
    onStudio: () -> Unit
) {
    val ice = Color(0xFF83EDFF)
    val ready = progress.earnedDay != null
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF122142), Color(0xFF203A68))))
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(when {
                    progress.claimed -> "Freya unlocked"
                    owned -> "6,000 coins"
                    ready -> "Freya is ready!"
                    else -> "Unlock Freya"
                }, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                if (progress.claimed) {
                    androidx.compose.material3.TextButton(onClick = onStudio) {
                        Text("View in Studio →", color = ice)
                    }
                } else {
                    Text(when {
                        ready && owned -> "Keep Freya and collect your coins."
                        ready -> "15 days of practice complete."
                        owned -> "You own Freya! Play 15 days in a row for coins."
                        else -> "Play 15 days in a row for free, or buy Freya in Studio."
                    }, color = Color(0xFFD2DEF1), style = MaterialTheme.typography.bodySmall)
                }
            }
            MascotAvatar2D(mascotId = GameCatalog.FROST_QUEEN_MASCOT_ID, mood = PipMood.CHEER,
                hatId = "hat_none", colorId = "color_default", fxId = "fx_none", size = 80.dp, animated = false)
        }
        if (!progress.claimed) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(15) { index ->
                    Box(Modifier.weight(1f).height(6.dp).clip(CircleShape)
                        .background(if (index < progress.days) ice else Color.White.copy(alpha = 0.18f)))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${progress.days} / 15 days", color = ice, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (ready) {
                    Surface(onClick = onClaim, shape = CircleShape, color = ice,
                        modifier = Modifier.testTag("claim_freya")) {
                        Text(if (owned) "Claim 6,000 coins" else "Claim Freya",
                            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            color = Color(0xFF102144), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                } else {
                    val left = 15 - progress.days
                    Text(if (left == 1) "1 more day" else "$left more days",
                        color = Color(0xFFD2DEF1), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun UnifiedDailyGoalsCard(
    profile: UserProfileEntity,
    dailyMissions: List<DailyMissionEntity>,
    claimedChestIds: Set<String>,
    todayEpochDay: Long,
    onStartSprint: () -> Unit,
    onOpenGamesTab: () -> Unit,
    onClaimMission: (DailyMissionEntity) -> Unit,
    onClaimDailyChest: (tier: Int, title: String, coins: Int, xp: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val mask = if (profile.dailyWorkoutEpochDay == todayEpochDay) profile.dailyWorkoutStepsMask else 0
    val workoutCompletedCount = listOf((mask and 1) != 0, (mask and 2) != 0, (mask and 4) != 0).count { it }
    val missionCompletedCount = dailyMissions.count { it.currentCount >= it.targetCount }
    val totalMilestones = maxOf(workoutCompletedCount, missionCompletedCount).coerceIn(0, 3)

    val railProgress by animateFloatAsState(
        targetValue = totalMilestones / 3f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chest_rail"
    )

    val anyChestReady = dailyMilestoneChests.any { chest ->
        val chestKey = "daily_milestone_${todayEpochDay}_${chest.tier}"
        totalMilestones >= chest.requiredSteps && !claimedChestIds.contains(chestKey)
    }
    val isStarted = rememberIsLifecycleStarted()
    val readyScaleState = if (anyChestReady && isStarted) {
        val pulseInf = rememberInfiniteTransition(label = "chest_pulse")
        pulseInf.animateFloat(
            initialValue = 1f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "ready_chest_scale"
        )
    } else null

    CleanCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_workout_chests_card"),
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Daily Chests",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$totalMilestones / 3",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { railProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = palette.amber,
            trackColor = palette.subtleSurface,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            dailyMilestoneChests.forEach { chest ->
                val chestKey = "daily_milestone_${todayEpochDay}_${chest.tier}"
                val isClaimed = claimedChestIds.contains(chestKey)
                val isUnlocked = totalMilestones >= chest.requiredSteps
                val isReady = isUnlocked && !isClaimed

                Surface(
                    onClick = {
                        if (isReady) {
                            onClaimDailyChest(chest.tier, chest.title, chest.coins, chest.xp)
                        } else {
                            SoundEffectEngine.playTap()
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = when {
                        isReady -> palette.amberSoft
                        isClaimed -> palette.successSoft
                        else -> palette.subtleSurface
                    },
                    border = if (isReady) BorderStroke(1.2.dp, palette.amber) else null,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val s = if (isReady) (readyScaleState?.value ?: 1f) else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .testTag("daily_chest_${chest.tier}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isClaimed -> Icons.Rounded.CheckCircle
                                isReady -> Icons.Rounded.LockOpen
                                else -> Icons.Rounded.CardGiftcard
                            },
                            contentDescription = chest.title,
                            tint = when {
                                isReady -> palette.amberDeep
                                isClaimed -> palette.successDeep
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isReady) "Open" else chest.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                isReady -> palette.amberDeep
                                isClaimed -> palette.successDeep
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                        Text(
                            text = if (isClaimed) "Done" else "+${chest.coins}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (dailyMissions.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
            Spacer(Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                dailyMissions.forEachIndexed { idx, mission ->
                    val completed = mission.currentCount >= mission.targetCount
                    val progress = (mission.currentCount.toFloat() / mission.targetCount.toFloat()).coerceIn(0f, 1f)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mission.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (completed) palette.amber else palette.emerald,
                                trackColor = palette.subtleSurface,
                                strokeCap = StrokeCap.Round,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = "${mission.currentCount}/${mission.targetCount} · +${mission.rewardCoins}c · +${mission.rewardXp} XP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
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
                                modifier = Modifier.width(82.dp)
                            )
                            else -> Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    if (mission.missionType == "PLAY_ARCADE_OR_QUEST") {
                                        onOpenGamesTab()
                                    } else {
                                        onStartSprint()
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = palette.subtleSurface,
                                modifier = Modifier.testTag("go_${mission.missionType}")
                            ) {
                                Text(
                                    text = "Go",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    if (idx < dailyMissions.lastIndex) {
                        HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}
