package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.example.ui.theme.readableInk
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.SoundEffectEngine
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import java.util.Locale
import kotlin.math.roundToInt

enum class StatsRunFilter(val label: String) {
    ALL("All"),
    QUESTS("Quests"),
    SPRINTS("Sprints"),
    ARCADE("Arcade"),
    DUELS("Duels")
}

@Composable
fun StatsRecentSummaryStrip(
    sessions: List<SessionHistoryEntity>,
    modifier: Modifier = Modifier
) {
    val totalRuns = sessions.size
    val avgAcc = remember(sessions) {
        if (sessions.isEmpty()) 0 else sessions.map { it.accuracyPercent }.average().roundToInt()
    }
    val avgQpm = remember(sessions) {
        if (sessions.isEmpty()) 0.0 else sessions.map { it.qpm }.average()
    }
    val bestStreak = remember(sessions) {
        sessions.maxOfOrNull { it.maxCombo } ?: 0
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HistoryStatMiniPill("RUNS", "$totalRuns", Modifier.weight(1f))
        HistoryStatMiniPill("AVG ACC", if (totalRuns > 0) "$avgAcc%" else "—", Modifier.weight(1f))
        HistoryStatMiniPill("AVG QPM", if (totalRuns > 0) String.format(Locale.US, "%.1f", avgQpm) else "—", Modifier.weight(1f))
        HistoryStatMiniPill("BEST COMBO", if (bestStreak > 0) "${bestStreak}×" else "—", Modifier.weight(1f))
    }
}

@Composable
private fun HistoryStatMiniPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    CleanCard(
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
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

@Composable
fun StatsActivityHeatmapCard(
    heatmapActivity: Map<Long, Int>,
    todayEpochDay: Long,
    activeDaysLast35: Int,
    bestStreak: Int,
    selectedHeatmapDay: Long?,
    onSelectDay: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val startDay = todayEpochDay - 34L

    CleanCard(
        contentPadding = PaddingValues(18.dp),
        modifier = modifier.testTag("stats_heatmap_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "35-Day Activity",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$activeDaysLast35 active days · Best streak ${bestStreak}d",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (col in 0 until 7) {
                Text(
                    text = weekdayInitialForStatsDay(startDay + col),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in 0 until 5) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (col in 0 until 7) {
                        val day = startDay + (row * 7 + col)
                        val count = heatmapActivity[day] ?: 0
                        val isToday = day == todayEpochDay
                        val isSelected = selectedHeatmapDay == day
                        val cellColor = when {
                            count >= 80 -> palette.emerald
                            count >= 40 -> palette.emerald.copy(alpha = 0.72f)
                            count >= 15 -> palette.emerald.copy(alpha = 0.45f)
                            count > 0 -> palette.emerald.copy(alpha = 0.24f)
                            else -> palette.subtleSurface
                        }
                        Surface(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onSelectDay(if (selectedHeatmapDay == day) null else day)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.38f),
                            shape = RoundedCornerShape(6.dp),
                            color = cellColor,
                            border = when {
                                isSelected -> BorderStroke(1.8.dp, palette.amber)
                                isToday -> BorderStroke(1.4.dp, palette.emeraldDeep)
                                else -> null
                            }
                        ) {}
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedHeatmapDay != null) {
                val cnt = heatmapActivity[selectedHeatmapDay] ?: 0
                Text(
                    text = "${formatStatsEpochDayLabel(selectedHeatmapDay, todayEpochDay)} · $cnt solved",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(
                    text = "Tap any day to inspect",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(5.dp))
                listOf(
                    palette.subtleSurface,
                    palette.emerald.copy(alpha = 0.24f),
                    palette.emerald.copy(alpha = 0.48f),
                    palette.emerald.copy(alpha = 0.75f),
                    palette.emerald
                ).forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(11.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(swatch)
                    )
                }
                Spacer(Modifier.width(5.dp))
                Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun StatsRecentSessionsBlock(
    selectedFilter: StatsRunFilter,
    onSelectFilter: (StatsRunFilter) -> Unit,
    filteredRuns: List<SessionHistoryEntity>,
    todayEpochDay: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = "Recent Sessions")

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(StatsRunFilter.entries) { filter ->
                val selected = selectedFilter == filter
                val scheme = MaterialTheme.colorScheme
                val surface = (if (selected) scheme.primary else scheme.surface).copy(alpha = 1f)
                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onSelectFilter(filter)
                    },
                    shape = RoundedCornerShape(50),
                    color = surface,
                    border = if (selected) null else BorderStroke(1.dp, scheme.outline.copy(alpha = .35f)),
                    shadowElevation = if (selected || palette.isDark) 0.dp else 1.dp,
                    modifier = Modifier.testTag("runs_filter_${filter.name.lowercase()}")
                        .semantics { this.selected = selectedFilter == filter }
                ) {
                    Text(
                        text = filter.label,
                        color = surface.readableInk(if (selected) scheme.onPrimary else scheme.onSurface),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                    )
                }
            }
        }

        if (filteredRuns.isEmpty()) {
            CleanCard(contentPadding = PaddingValues(28.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Analytics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "No sessions yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Complete a sprint, quest, or arcade run to see your history here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val itemsToShow = filteredRuns.take(8)
            CleanCard(contentPadding = PaddingValues(0.dp)) {
                itemsToShow.forEachIndexed { idx, session ->
                    val modeEnum = GameMode.entries.firstOrNull { it.name == session.mode }
                    val questNode = session.questNodeId?.let { GameCatalog.getQuestById(it) }
                    val titleLabel = when {
                        questNode != null -> "Stage ${questNode.stageNumber} · ${questNode.title}"
                        else -> modeEnum?.label ?: session.mode
                    }
                    val dayTag = formatStatsEpochDayLabel(session.epochDay, todayEpochDay)
                    val diffLabel = session.difficulty.lowercase().replaceFirstChar { it.uppercase() }

                    val (badgeIcon, badgeBg, badgeFg) = when {
                        session.mode == GameMode.QUEST.name -> Triple(Icons.Rounded.Map, palette.amberSoft, palette.amberDeep)
                        session.mode == GameMode.BOT_DUEL.name -> Triple(Icons.Rounded.SmartToy, palette.coralSoft, palette.coralDeep)
                        session.mode == GameMode.DAILY_CHALLENGE.name -> Triple(Icons.Rounded.EmojiEvents, palette.indigoSoft, palette.indigoDeep)
                        session.mode.startsWith("ARCADE_") -> Triple(Icons.Rounded.Extension, palette.skySoft, palette.skyDeep)
                        else -> Triple(Icons.Rounded.Bolt, palette.emeraldSoft, palette.emeraldDeep)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = titleLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = if (questNode != null) "Ch ${questNode.chapter}" else diffLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (session.botName != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (session.wonBotMatch) palette.successSoft else palette.coralSoft
                                    ) {
                                        Text(
                                            text = if (session.wonBotMatch) "W" else "L",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = if (session.wonBotMatch) palette.successDeep else palette.coralDeep,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${session.accuracyPercent}% · ${String.format(Locale.US, "%.1f", session.qpm)} QPM · ${session.maxCombo}× · $dayTag",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${session.score}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${session.correctCount}/${session.totalAnswered}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (idx < itemsToShow.lastIndex) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
