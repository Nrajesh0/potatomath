package com.example.ui.components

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.DailyMissionEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette

private data class MilestoneChestSpec(
    val tier: Int,
    val title: String,
    val shortLabel: String,
    val requiredSteps: Int,
    val coins: Int,
    val xp: Int
)

private val dailyMilestoneChests = listOf(
    MilestoneChestSpec(1, "Bronze Pouch", "Bronze", 1, 30, 35),
    MilestoneChestSpec(2, "Silver Crate", "Silver", 2, 50, 60),
    MilestoneChestSpec(3, "Royal Chest", "Royal", 3, 100, 100)
)

@Composable
fun StreakDailyPulseCard(
    profile: UserProfileEntity,
    heatmapActivity: Map<Long, Int>,
    todayEpochDay: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val todaySolved = heatmapActivity[todayEpochDay] ?: 0
    val goalTarget = GameCatalog.dailyGoalSolvedTarget(profile.dailyGoalMinutes)
    val goalFraction by animateFloatAsState(
        targetValue = (todaySolved.toFloat() / goalTarget.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "daily_goal_ring"
    )
    val goalMet = todaySolved >= goalTarget

    val last7Days = (6 downTo 0).map { offset ->
        val day = todayEpochDay - offset
        val letter = weekdayInitialForStatsDay(day)
        val active = (heatmapActivity[day] ?: 0) > 0 ||
            (offset == 0 && profile.lastPlayedEpochDay == todayEpochDay && profile.currentStreak > 0)
        Triple(day, letter, active)
    }

    CleanCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("streak_daily_pulse_card"),
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(62.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = palette.subtleSurface
                val ringColor = if (goalMet) palette.success else palette.emerald
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 6.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = (360f * goalFraction).coerceAtLeast(if (todaySolved > 0) 14f else 0f),
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$todaySolved",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "/$goalTarget",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Streak flame",
                            tint = palette.amber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (profile.currentStreak > 0) "${profile.currentStreak}-Day Streak" else "Start a Streak",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AcUnit,
                            contentDescription = "Streak shields",
                            tint = palette.skyDeep,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${profile.streakFreezes}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.skyDeep
                        )
                    }
                }

                Text(
                    text = if (goalMet) {
                        "Daily ${profile.dailyGoalMinutes}m goal met · Best ${profile.bestStreak}d"
                    } else {
                        "${(goalTarget - todaySolved).coerceAtLeast(0)} questions left for your ${profile.dailyGoalMinutes}m goal"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            last7Days.forEach { (epochDay, dayLetter, isActive) ->
                val isToday = epochDay == todayEpochDay
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isActive -> palette.amberSoft
                            isToday -> palette.emeraldSoft
                            else -> palette.subtleSurface
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Active day",
                                    tint = palette.amber,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else if (isToday) {
                                Text(
                                    text = "•",
                                    color = palette.emeraldDeep,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                    Text(
                        text = dayLetter,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isToday) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
