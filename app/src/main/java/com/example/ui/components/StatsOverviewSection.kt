package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.cloud.CloudUiState
import com.example.cloud.WeeklyLeaderboardEntry
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.data.model.OperationType
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class StatsTrendMetric(val label: String, val unit: String) {
    SPEED("Speed", " QPM"),
    ACCURACY("Accuracy", "%"),
    SCORE("Score", " pts")
}

data class StatsMilestoneBadge(
    val title: String,
    val subtitle: String,
    val progress: Float,
    val unlocked: Boolean,
    val icon: ImageVector,
    val accent: Color
)

data class StatsOverviewData(
    val profile: UserProfileEntity,
    val overallAcc: Int,
    val brainScore: Int,
    val rankLabel: String,
    val speedIdx: Int,
    val accIdx: Int,
    val eloIdx: Int,
    val streakIdx: Int,
    val botDuelRuns: Int,
    val strongestOp: OperationType?,
    val weakestOp: OperationType,
    val solvedToday: Int,
    val dailyGoalTarget: Int,
    val questStars: Int,
    val maxQuestStars: Int,
    val unlockedChaptersCount: Int,
    val totalChaptersCount: Int,
    val campaignRankTitle: String,
    val memoryMasteredCount: Int,
    val memoryTotalTrackedCount: Int,
    val completedDojoLessons: Int,
    val totalDojoLessons: Int,
    val activeMistakesCount: Int,
    val heatmapActivity: Map<Long, Int>,
    val todayEpochDay: Long,
    val trendValues: List<Float>,
    val trendLabels: List<String>,
    val trendDelta: Double,
    val bestComboEver: Int
)

internal fun formatStatsEpochDayLabel(epochDay: Long, todayEpochDay: Long): String {
    val diff = todayEpochDay - epochDay
    return when {
        diff == 0L -> "Today"
        diff == 1L -> "Yesterday"
        diff in 2L..6L -> "${diff}d ago"
        else -> {
            val utc = TimeZone.getTimeZone("UTC")
            val cal = Calendar.getInstance(utc).apply { timeInMillis = epochDay * 86_400_000L }
            SimpleDateFormat("MMM d", Locale.US).apply { timeZone = utc }.format(cal.time)
        }
    }
}

internal fun weekdayInitialForStatsDay(epochDay: Long): String {
    val utc = TimeZone.getTimeZone("UTC")
    val cal = Calendar.getInstance(utc).apply { timeInMillis = epochDay * 86_400_000L }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "M"
        Calendar.TUESDAY -> "T"
        Calendar.WEDNESDAY -> "W"
        Calendar.THURSDAY -> "T"
        Calendar.FRIDAY -> "F"
        Calendar.SATURDAY -> "S"
        else -> "S"
    }
}

@Composable
fun StatsSpeedIndexHeroCard(
    data: StatsOverviewData,
    showBreakdown: Boolean,
    onToggleBreakdown: () -> Unit,
    onTrainOperation: (OperationType) -> Unit,
    onOpenMistakeNotebook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val prioritizeMistakes = data.activeMistakesCount >= 3

    ObsidianHeroCard(
        glowColor = palette.heroAccent,
        contentPadding = PaddingValues(18.dp),
        modifier = modifier.testTag("stats_speed_index_hero")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.heroAccent)
                    )
                    Text(
                        text = "SPEED INDEX · LV ${data.profile.level}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.heroMutedInk
                    )
                }

                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onToggleBreakdown()
                    },
                    shape = RoundedCornerShape(50),
                    color = palette.heroSurfaceElevated,
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 32.dp)
                        .testTag("stats_index_breakdown_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Split",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.heroInk
                        )
                        Icon(
                            imageVector = if (showBreakdown) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Toggle index breakdown",
                            tint = palette.heroMutedInk,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Speed index gauge and summary cells
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpeedIndexGauge(
                    score = data.brainScore,
                    rankLabel = data.rankLabel,
                    size = 122.dp,
                    onDark = true
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatsDarkTelemetryTile("SOLVED", "${data.profile.totalSolved}", Modifier.weight(1f))
                        StatsDarkTelemetryTile(
                            "ACCURACY",
                            if (data.profile.totalSolved > 0) "${data.overallAcc}%" else "—",
                            Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatsDarkTelemetryTile(
                            "PEAK QPM",
                            String.format(Locale.US, "%.1f", data.profile.bestQpm),
                            Modifier.weight(1f)
                        )
                        StatsDarkTelemetryTile(
                            "QUEST ★",
                            "${data.questStars}/${data.maxQuestStars}",
                            Modifier.weight(1f),
                            valueColor = if (data.questStars > 0) palette.amber else palette.heroInk
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showBreakdown) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.heroSurfaceElevated,
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatsIndexPillarBar("Speed (QPM)", data.speedIdx, 350, palette.heroAccent)
                        StatsIndexPillarBar("Accuracy", data.accIdx, 250, palette.success)
                        StatsIndexPillarBar(
                            label = if (data.botDuelRuns > 0) "Arena ELO (${data.profile.botElo})" else "Arena ELO (play 1 duel)",
                            value = data.eloIdx,
                            max = 250,
                            color = palette.amber
                        )
                        StatsIndexPillarBar("Daily Streak (${data.profile.bestStreak}d best)", data.streakIdx, 150, palette.coral)
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val insightTitle = when {
                        prioritizeMistakes -> "${data.activeMistakesCount} saved mistakes waiting"
                        data.strongestOp != null && data.weakestOp != OperationType.MIXED && data.strongestOp != data.weakestOp ->
                            "Focus: ${data.weakestOp.label} · Top: ${data.strongestOp.label}"
                        data.profile.totalSolved == 0 -> "Calibrate your Speed Index"
                        else -> "Next focus: ${data.weakestOp.label}"
                    }
                    val insightSub = when {
                        prioritizeMistakes -> "Redeem weak spots to boost accuracy"
                        data.profile.totalSolved == 0 -> "Complete a quick 60s sprint to start"
                        else -> "60s targeted speed drill"
                    }
                    Text(
                        text = insightTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = BricolageFontFamily),
                        color = palette.heroInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = insightSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.heroMutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                ChunkyButton(
                    text = if (prioritizeMistakes) "Fix" else "Train",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    containerColor = if (prioritizeMistakes) palette.amber else palette.heroAccent,
                    contentColor = if (prioritizeMistakes) palette.onAmber else palette.onHeroAccent,
                    height = 42.dp,
                    horizontalPadding = 16.dp,
                    onClick = {
                        SoundEffectEngine.playTap()
                        if (prioritizeMistakes) onOpenMistakeNotebook() else onTrainOperation(data.weakestOp)
                    },
                    testTag = "stats_train_weakest_btn",
                    modifier = Modifier.widthIn(min = 100.dp)
                )
            }
        }
    }
}

/**
 * Today's Daily Goal progress bar paired with an interactive 7-Day Activity Bar Chart.
 */
@Composable
fun StatsWeeklyPulseCard(
    solvedToday: Int,
    dailyGoalTarget: Int,
    currentStreak: Int,
    heatmapActivity: Map<Long, Int>,
    todayEpochDay: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val goalFraction by animateFloatAsState(
        targetValue = (solvedToday.toFloat() / dailyGoalTarget.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "daily_goal_frac"
    )
    val goalMet = solvedToday >= dailyGoalTarget

    val last7Days = remember(heatmapActivity, todayEpochDay) {
        (6L downTo 0L).map { offset ->
            val day = todayEpochDay - offset
            day to (heatmapActivity[day] ?: 0)
        }
    }
    val weeklyTotal = remember(last7Days) { last7Days.sumOf { it.second } }
    val maxDayCount = remember(last7Days, dailyGoalTarget) {
        maxOf(last7Days.maxOfOrNull { it.second } ?: 0, dailyGoalTarget, 10)
    }
    var inspectedDay by remember(todayEpochDay) { mutableStateOf<Long?>(null) }

    CleanCard(
        contentPadding = PaddingValues(18.dp),
        modifier = modifier.testTag("stats_weekly_pulse_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Today & 7-Day Rhythm",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val selectedDay = inspectedDay
                val caption = if (selectedDay != null) {
                    val cnt = heatmapActivity[selectedDay] ?: 0
                    "${formatStatsEpochDayLabel(selectedDay, todayEpochDay)} · $cnt solved"
                } else {
                    "$weeklyTotal solved in 7 days · ${if (currentStreak > 0) "${currentStreak}d streak" else "Start a streak today"}"
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (inspectedDay != null) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (goalMet) palette.successSoft else palette.subtleSurface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (goalMet) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Daily goal complete",
                            tint = palette.success,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "$solvedToday/$dailyGoalTarget",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (goalMet) palette.successDeep else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.subtleSurface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(goalFraction)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = if (goalMet) {
                                listOf(palette.success, palette.emerald)
                            } else {
                                listOf(palette.emerald, palette.sky)
                            }
                        )
                    )
            )
        }

        Spacer(Modifier.height(16.dp))

        // Interactive 7-day vertical bar columns
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            last7Days.forEach { (day, count) ->
                val isToday = day == todayEpochDay
                val isSelected = inspectedDay == day
                val barFrac by animateFloatAsState(
                    targetValue = if (count > 0) (count.toFloat() / maxDayCount.toFloat()).coerceIn(0.14f, 1f) else 0.08f,
                    animationSpec = tween(420, easing = FastOutSlowInEasing),
                    label = "day_bar_$day"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            SoundEffectEngine.playTap()
                            inspectedDay = if (inspectedDay == day) null else day
                        }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .fillMaxHeight(barFrac)
                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(
                                    when {
                                        isSelected -> palette.amber
                                        isToday && count > 0 -> palette.emerald
                                        count >= dailyGoalTarget -> palette.emerald.copy(alpha = 0.78f)
                                        count > 0 -> palette.sky.copy(alpha = 0.65f)
                                        else -> palette.subtleSurface
                                    }
                                )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = weekdayInitialForStatsDay(day),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (isToday || isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = when {
                            isSelected -> palette.amberDeep
                            isToday -> palette.emeraldDeep
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

/**
 * 3-card snapshot connecting Quests, Memory Vault, and Dojo/Mistakes directly from Stats.
 */
@Composable
fun StatsJourneySnapshotStrip(
    data: StatsOverviewData,
    onOpenQuests: () -> Unit,
    onOpenMemoryVault: () -> Unit,
    onOpenMistakeNotebook: () -> Unit,
    onOpenExamDojo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        JourneyMiniCard(
            title = "Quests",
            value = "${data.questStars}★",
            caption = "Ch ${data.unlockedChaptersCount}/${data.totalChaptersCount}",
            icon = Icons.Rounded.Map,
            accent = palette.amber,
            accentSoft = palette.amberSoft,
            accentDeep = palette.amberDeep,
            onClick = onOpenQuests,
            testTag = "stats_jump_quests",
            modifier = Modifier.weight(1f)
        )
        JourneyMiniCard(
            title = "Memory",
            value = "${data.memoryMasteredCount}",
            caption = if (data.memoryTotalTrackedCount > 0) "instant" else "vault",
            icon = Icons.Rounded.Psychology,
            accent = palette.indigo,
            accentSoft = palette.indigoSoft,
            accentDeep = palette.indigoDeep,
            onClick = onOpenMemoryVault,
            testTag = "stats_jump_memory",
            modifier = Modifier.weight(1f)
        )
        if (data.activeMistakesCount > 0) {
            JourneyMiniCard(
                title = "Mistakes",
                value = "${data.activeMistakesCount}",
                caption = "to fix",
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                accent = palette.coral,
                accentSoft = palette.coralSoft,
                accentDeep = palette.coralDeep,
                onClick = onOpenMistakeNotebook,
                testTag = "stats_jump_mistakes",
                modifier = Modifier.weight(1f)
            )
        } else {
            JourneyMiniCard(
                title = "Dojo",
                value = "${data.completedDojoLessons}/${data.totalDojoLessons}",
                caption = "tricks",
                icon = Icons.Rounded.School,
                accent = palette.sky,
                accentSoft = palette.skySoft,
                accentDeep = palette.skyDeep,
                onClick = onOpenExamDojo,
                testTag = "stats_jump_dojo",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun JourneyMiniCard(
    title: String,
    value: String,
    caption: String,
    icon: ImageVector,
    accent: Color,
    accentSoft: Color,
    accentDeep: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    CleanCard(
        contentPadding = PaddingValues(13.dp),
        onClick = {
            SoundEffectEngine.playTap()
            onClick()
        },
        modifier = modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentDeep,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.ExtraBold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = "$title · $caption",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatsProgressionCard(
    selectedMetric: StatsTrendMetric,
    onSelectMetric: (StatsTrendMetric) -> Unit,
    values: List<Float>,
    labels: List<String>,
    delta: Double,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val trendColor = when (selectedMetric) {
        StatsTrendMetric.SPEED -> palette.emerald
        StatsTrendMetric.ACCURACY -> palette.sky
        StatsTrendMetric.SCORE -> if (palette.isDark) palette.amber else palette.amberDeep
    }

    CleanCard(
        contentPadding = PaddingValues(18.dp),
        modifier = modifier.testTag("stats_progression_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = trendColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Progression",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (values.size >= 2) {
                val positive = delta >= 0.0
                val deltaStr = if (selectedMetric == StatsTrendMetric.SPEED) {
                    String.format(Locale.US, "%s%.1f%s", if (positive) "+" else "", delta, selectedMetric.unit)
                } else {
                    String.format(Locale.US, "%s%d%s", if (positive) "+" else "", delta.roundToInt(), selectedMetric.unit)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (positive) palette.successSoft else palette.coralSoft
                ) {
                    Text(
                        text = deltaStr,
                        color = if (positive) palette.successDeep else palette.coralDeep,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        SegmentedControl(
            options = StatsTrendMetric.entries,
            selected = selectedMetric,
            labelFor = { it.label },
            tagFor = { "trend_metric_${it.name.lowercase()}" },
            onSelect = {
                SoundEffectEngine.playTap()
                onSelectMetric(it)
            }
        )

        Spacer(Modifier.height(12.dp))

        PerformanceTrendChart(
            values = values,
            lineColor = trendColor,
            unitSuffix = selectedMetric.unit,
            labels = labels,
            isDecimalMetric = selectedMetric == StatsTrendMetric.SPEED
        )
    }
}

@Composable
fun StatsMilestonesGrid(
    data: StatsOverviewData,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val milestones = remember(
        data.profile.totalSolved,
        data.profile.bestQpm,
        data.overallAcc,
        data.bestComboEver,
        data.profile.bestStreak,
        data.questStars,
        data.memoryMasteredCount,
        data.completedDojoLessons
    ) {
        listOf(
            StatsMilestoneBadge(
                title = "Fast Ignition",
                subtitle = "Solve 50 problems",
                progress = (data.profile.totalSolved / 50f).coerceIn(0f, 1f),
                unlocked = data.profile.totalSolved >= 50,
                icon = Icons.Rounded.Bolt,
                accent = palette.emerald
            ),
            StatsMilestoneBadge(
                title = "Star Voyager",
                subtitle = "Earn 50 Quest ★",
                progress = (data.questStars / 50f).coerceIn(0f, 1f),
                unlocked = data.questStars >= 50,
                icon = Icons.Rounded.Star,
                accent = palette.amber
            ),
            StatsMilestoneBadge(
                title = "Speed Demon",
                subtitle = "Reach 25+ QPM",
                progress = (data.profile.bestQpm.toFloat() / 25f).coerceIn(0f, 1f),
                unlocked = data.profile.bestQpm >= 25.0,
                icon = Icons.Rounded.Speed,
                accent = palette.sky
            ),
            StatsMilestoneBadge(
                title = "Sniper Focus",
                subtitle = "92%+ overall acc",
                progress = if (data.profile.totalSolved >= 20) (data.overallAcc / 92f).coerceIn(0f, 1f) else (data.profile.totalSolved / 20f) * 0.4f,
                unlocked = data.profile.totalSolved >= 20 && data.overallAcc >= 92,
                icon = Icons.Rounded.TrackChanges,
                accent = palette.emerald
            ),
            StatsMilestoneBadge(
                title = "Combo Royalty",
                subtitle = "Hit a 15× streak",
                progress = (data.bestComboEver / 15f).coerceIn(0f, 1f),
                unlocked = data.bestComboEver >= 15,
                icon = Icons.Rounded.LocalFireDepartment,
                accent = palette.coral
            ),
            StatsMilestoneBadge(
                title = "Instant Recall",
                subtitle = "Master 25 Memory facts",
                progress = (data.memoryMasteredCount / 25f).coerceIn(0f, 1f),
                unlocked = data.memoryMasteredCount >= 25,
                icon = Icons.Rounded.AutoAwesome,
                accent = palette.indigo
            ),
            StatsMilestoneBadge(
                title = "7-Day Cadence",
                subtitle = "7-day daily streak",
                progress = (data.profile.bestStreak / 7f).coerceIn(0f, 1f),
                unlocked = data.profile.bestStreak >= 7,
                icon = Icons.Rounded.EmojiEvents,
                accent = palette.amber
            ),
            StatsMilestoneBadge(
                title = "500 Club",
                subtitle = "Solve 500 problems",
                progress = (data.profile.totalSolved / 500f).coerceIn(0f, 1f),
                unlocked = data.profile.totalSolved >= 500,
                icon = Icons.Rounded.WorkspacePremium,
                accent = palette.emerald
            )
        )
    }

    val unlockedCount = milestones.count { it.unlocked }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "Milestones",
            trailing = {
                Text(
                    text = "$unlockedCount / ${milestones.size}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            milestones.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { badge ->
                        CleanCard(
                            modifier = Modifier.weight(1f),
                            borderColor = if (badge.unlocked) badge.accent.copy(alpha = 0.45f) else Color.Unspecified,
                            contentPadding = PaddingValues(15.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (badge.unlocked) badge.accent.copy(alpha = 0.16f)
                                            else palette.subtleSurface
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = badge.icon,
                                        contentDescription = null,
                                        tint = if (badge.unlocked) badge.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (badge.unlocked) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Unlocked",
                                        tint = palette.success,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${(badge.progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = badge.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = badge.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(9.dp))
                            LinearProgressIndicator(
                                progress = { badge.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (badge.unlocked) palette.success else badge.accent,
                                trackColor = palette.subtleSurface,
                                strokeCap = StrokeCap.Round,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsIndexPillarBar(
    label: String,
    value: Int,
    max: Int,
    color: Color
) {
    val palette = LocalNumSparkPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.heroInk
            )
            Text(
                text = "$value / $max",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = palette.heroMutedInk
            )
        }
        LinearProgressIndicator(
            progress = { (value.toFloat() / max.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = Color.White.copy(alpha = 0.12f),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun StatsDarkTelemetryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null
) {
    val palette = LocalNumSparkPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.heroSurfaceElevated,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    letterSpacing = 0.5.sp,
                    fontSize = 10.sp
                ),
                color = palette.heroMutedInk,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor ?: palette.heroInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean, compact Streak & 7-Day Cycle card for Stats Overview.
 */
@Composable
fun StatsStreakRewardsAndMilestonesCard(
    profile: UserProfileEntity,
    solvedToday: Int = 0,
    dailyGoalTarget: Int = 25,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val cycleDay = if (profile.currentStreak <= 0) 0 else ((profile.currentStreak - 1) % 7) + 1
    val claimedMilestones = remember(profile.claimedStreakMilestones) {
        profile.claimedStreakMilestones.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    CleanCard(
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.testTag("stats_streak_rewards_card")
    ) {
        // Single header line: Streak count + Today's Goal + Freezes pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = palette.amber,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "${profile.currentStreak}d Streak",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = BricolageFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "· $solvedToday/$dailyGoalTarget today",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = palette.skySoft
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = null,
                        tint = palette.skyDeep,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${profile.streakFreezes}/${GameCatalog.STREAK_FREEZE_MAX}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.skyDeep
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Compact 1-line 7-day cycle pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            GameCatalog.streakCalendarRewards.forEach { dayReward ->
                val isCompleted = cycleDay >= dayReward.dayInCycle
                val isCurrent = cycleDay == dayReward.dayInCycle
                val isGemDay = dayReward.gems > 0
                val pillBg = when {
                    isCurrent && isGemDay -> palette.skySoft
                    isCurrent -> palette.amberSoft
                    isCompleted -> palette.successSoft
                    isGemDay -> palette.skySoft.copy(alpha = 0.45f)
                    else -> palette.subtleSurface
                }
                val pillBorder = when {
                    isCurrent -> BorderStroke(1.2.dp, if (isGemDay) palette.sky else palette.amber)
                    else -> null
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = pillBg,
                    border = pillBorder
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "D${dayReward.dayInCycle}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isGemDay) "+${dayReward.gems}G" else "+${dayReward.coins}c",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = when {
                                isCompleted -> palette.successDeep
                                isGemDay -> palette.skyDeep
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Single compact row of lifetime Streak Gem Milestones (14d / 30d / 60d / 100d)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GameCatalog.streakMilestones.forEach { ms ->
                val isClaimed = ms.streakDays.toString() in claimedMilestones || profile.bestStreak >= ms.streakDays
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isClaimed) palette.successSoft else palette.subtleSurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ms.streakDays}d · +${ms.gems}G",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isClaimed) palette.successDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dedicated top-level Leaderboard tab content in StatsScreen (`StatsSection.LEADERBOARD`).
 * Streams live weekly rankings from Firestore when signed in, or prompts Google Sign-In when offline.
 */
@Composable
fun StatsLeaderboardSection(
    profile: UserProfileEntity,
    weeklyXp: Int = 0,
    currentUserUid: String? = null,
    weeklyLeaderboardEnabled: Boolean = false,
    leaderboardState: CloudUiState<List<WeeklyLeaderboardEntry>> = CloudUiState.Loading,
    onPublishScore: () -> Unit = {},
    onOpenAuth: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current

    if (!weeklyLeaderboardEnabled) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .testTag("stats_online_leagues_card"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ObsidianHeroCard(
                glowColor = palette.sky,
                contentPadding = PaddingValues(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.heroAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.heroAccent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = palette.heroAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "COMING SOON",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.heroAccent
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        palette.sky.copy(alpha = 0.22f),
                                        palette.emerald.copy(alpha = 0.08f),
                                        Color.Transparent
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        MascotAvatar2D(
                            mascotId = profile.equippedMascotId,
                            mood = PipMood.CHEER,
                            hatId = profile.equippedHatId,
                            colorId = profile.equippedColorId,
                            fxId = profile.equippedFxId,
                            size = 82.dp,
                            animated = true
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Weekly Global Leagues",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = palette.heroInk,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Live weekly divisions, verified speed runs, and Sunday league prizes are launching soon. Everything you play offline is already counted locally!",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.heroMutedInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 310.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.07f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "YOUR LOCAL WEEKLY PACE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = palette.heroAccent
                                )
                                Text(
                                    text = "$weeklyXp Weekly XP · Peak ${String.format(Locale.US, "%.1f", profile.bestQpm)} QPM",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = palette.heroInk
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = palette.amber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            CleanCard(contentPadding = PaddingValues(18.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "What's Launching",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LeaderboardPreviewRow(
                        icon = Icons.Rounded.EmojiEvents,
                        tint = palette.amberDeep,
                        title = "Weekly Skill Divisions",
                        subtitle = "Match against players with a similar QPM pace every Monday."
                    )
                    LeaderboardPreviewRow(
                        icon = Icons.Rounded.Speed,
                        tint = palette.skyDeep,
                        title = "Verified Ranked Challenges",
                        subtitle = "Anti-cheat timed sprints keep every weekly board fair."
                    )
                    LeaderboardPreviewRow(
                        icon = Icons.Rounded.Diamond,
                        tint = palette.emeraldDeep,
                        title = "Sunday League Rewards",
                        subtitle = "Top finishers unlock bonus Coins and Gems each week."
                    )
                }
            }
        }
        return
    }

    if (currentUserUid == null) {
        CleanCard(
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
            modifier = modifier
                .fillMaxWidth()
                .testTag("stats_online_leagues_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    palette.sky.copy(alpha = 0.18f),
                                    palette.emerald.copy(alpha = 0.06f),
                                    Color.Transparent
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    MascotAvatar2D(
                        mascotId = profile.equippedMascotId,
                        mood = PipMood.CHEER,
                        hatId = profile.equippedHatId,
                        colorId = profile.equippedColorId,
                        fxId = profile.equippedFxId,
                        size = 92.dp,
                        animated = true
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Weekly Global League",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Sign in with Google to compete on live weekly XP & QPM rankings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 280.dp)
                    )
                }

                Spacer(Modifier.height(2.dp))

                ChunkyButton(
                    text = "Sign In with Google",
                    containerColor = palette.emerald,
                    contentColor = palette.contentColorFor(palette.emerald),
                    height = 44.dp,
                    horizontalPadding = 22.dp,
                    onClick = {
                        SoundEffectEngine.playTap()
                        onOpenAuth()
                    },
                    testTag = "leaderboard_connect_account_btn"
                )
            }
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ObsidianHeroCard(
            glowColor = palette.heroAccent,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stats_online_leagues_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    MascotAvatar2D(
                        mascotId = profile.equippedMascotId,
                        mood = PipMood.CHEER,
                        hatId = profile.equippedHatId,
                        colorId = profile.equippedColorId,
                        fxId = profile.equippedFxId,
                        size = 46.dp,
                        animated = true
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "WEEKLY GLOBAL LEAGUE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.0.sp
                            ),
                            color = palette.heroAccent
                        )
                        Text(
                            text = "${profile.displayName} · $weeklyXp Weekly XP",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = palette.heroInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = String.format(Locale.US, "Peak %.1f QPM · ELO %d", profile.bestQpm, profile.botElo),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.heroMutedInk
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                ChunkyButton(
                    text = "Sync",
                    leadingIcon = Icons.Rounded.Refresh,
                    containerColor = palette.heroAccent,
                    contentColor = palette.onHeroAccent,
                    height = 38.dp,
                    horizontalPadding = 12.dp,
                    onClick = {
                        SoundEffectEngine.playTap()
                        onPublishScore()
                    },
                    testTag = "leaderboard_publish_btn"
                )
            }
        }

        when (leaderboardState) {
            is CloudUiState.Idle,
            is CloudUiState.Loading -> {
                CleanCard(contentPadding = PaddingValues(28.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = palette.emerald, modifier = Modifier.size(28.dp))
                        Text(
                            text = "Loading weekly standings...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is CloudUiState.Error -> {
                CleanCard(contentPadding = PaddingValues(22.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = leaderboardState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.coralDeep,
                            textAlign = TextAlign.Center
                        )
                        ChunkyButton(
                            text = "Retry",
                            height = 40.dp,
                            onClick = onPublishScore,
                            testTag = "leaderboard_retry_btn"
                        )
                    }
                }
            }

            is CloudUiState.Success -> {
                val entries = leaderboardState.data
                if (entries.isEmpty()) {
                    CleanCard(contentPadding = PaddingValues(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = palette.skyDeep,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Be first on this week's board!",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = BricolageFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            ChunkyButton(
                                text = "Post My Score",
                                height = 40.dp,
                                onClick = onPublishScore,
                                testTag = "leaderboard_post_first_btn"
                            )
                        }
                    }
                } else {
                    CleanCard(contentPadding = PaddingValues(vertical = 8.dp, horizontal = 14.dp)) {
                        entries.forEachIndexed { index, entry ->
                            val rank = index + 1
                            val isMe = entry.userId == currentUserUid
                            val rankColor = when (rank) {
                                1 -> palette.amberDeep
                                2 -> palette.skyDeep
                                3 -> palette.coralDeep
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isMe) palette.emeraldSoft.copy(alpha = 0.55f) else Color.Transparent)
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("leaderboard_row_$rank"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "#$rank",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = rankColor,
                                    modifier = Modifier.width(34.dp)
                                )
                                MascotAvatar2D(
                                    mascotId = entry.equippedMascotId,
                                    mood = if (rank <= 3) PipMood.CHEER else PipMood.IDLE,
                                    hatId = entry.equippedHatId,
                                    colorId = entry.equippedColorId,
                                    size = 36.dp,
                                    animated = false
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = entry.displayName.ifBlank { "Speedster" },
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (isMe) FontWeight.ExtraBold else FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isMe) {
                                            Text(
                                                text = "YOU",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 9.sp
                                                ),
                                                color = palette.emeraldDeep
                                            )
                                        }
                                        if (entry.prestigeStars > 0) {
                                            Text(
                                                text = "★${entry.prestigeStars}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = palette.amberDeep
                                            )
                                        }
                                    }
                                    Text(
                                        text = String.format(Locale.US, "%.1f QPM · %d ELO", entry.bestQpm, entry.botElo),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${entry.weeklyXp} XP",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = if (isMe) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (index < entries.lastIndex) {
                                HorizontalDivider(
                                    color = palette.border.copy(alpha = 0.3f),
                                    thickness = 0.7.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardPreviewRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}




