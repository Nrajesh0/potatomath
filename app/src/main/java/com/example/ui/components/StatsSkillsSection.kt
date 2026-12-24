package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.SoundEffectEngine
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.OperationStatEntity
import com.example.data.model.FactMasteryTier
import com.example.data.model.GameMode
import com.example.data.model.MemoryCatalog
import com.example.data.model.MemoryDeckType
import com.example.data.model.OperationType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import java.util.Locale
import kotlin.math.roundToInt

data class StatsModeRecordRow(
    val mode: GameMode,
    val bestScore: Int,
    val runCount: Int,
    val bestAccuracy: Int,
    val bestQpm: Double
)

@Composable
fun StatsOperationSkillMapCard(
    coreOps: List<OperationType>,
    masteryOps: List<OperationType>,
    statsMap: Map<String, OperationStatEntity>,
    strongestOp: OperationType?,
    weakestOp: OperationType,
    onTrainOperation: (OperationType) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current

    fun opColor(op: OperationType): Color = when (op) {
        OperationType.ADD -> palette.emerald
        OperationType.SUB -> palette.sky
        OperationType.MUL -> palette.indigo
        OperationType.DIV -> palette.amber
        OperationType.SQUARES -> palette.coral
        OperationType.PERCENT -> palette.emerald
        OperationType.ROOTS_CUBES -> palette.indigo
        OperationType.MISSING -> palette.sky
        else -> palette.amber
    }

    fun opTextColor(op: OperationType): Color = when (op) {
        OperationType.ADD -> palette.emeraldDeep
        OperationType.SUB -> palette.skyDeep
        OperationType.MUL -> palette.indigoDeep
        OperationType.DIV -> palette.amberDeep
        OperationType.SQUARES -> palette.coralDeep
        OperationType.PERCENT -> palette.emeraldDeep
        OperationType.ROOTS_CUBES -> palette.indigoDeep
        OperationType.MISSING -> palette.skyDeep
        else -> palette.amberDeep
    }

    val radarAxes = coreOps.map { op ->
        val stat = statsMap[op.name]
        val isTested = stat != null && stat.totalAttempts > 0
        val masteryFrac = if (stat != null && stat.totalAttempts > 0) {
            val accFrac = (stat.correctAttempts.toFloat() / stat.totalAttempts.toFloat()).coerceIn(0f, 1f)
            val avgMs = (stat.totalResponseMs.toFloat() / stat.totalAttempts.toFloat()).coerceAtLeast(300f)
            val speedFrac = (1f - ((avgMs - 1500f) / 7600f)).coerceIn(0.15f, 1f)
            (accFrac * 0.70f + speedFrac * 0.30f).coerceIn(0f, 1f)
        } else 0f
        RadarAxisPoint(
            symbol = op.symbol,
            label = op.label,
            valueFraction = masteryFrac,
            accent = opColor(op),
            textAccent = opTextColor(op),
            isTested = isTested
        )
    }

    CleanCard(
        contentPadding = PaddingValues(18.dp),
        modifier = modifier.testTag("stats_skill_map_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Operation Mastery",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "All time · Accuracy, seconds per answer and attempts",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (strongestOp != null && weakestOp != OperationType.MIXED && strongestOp != weakestOp) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.successSoft,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Strongest · ${strongestOp.label}",
                        color = palette.successDeep,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.amberSoft,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Focus · ${weakestOp.label}",
                        color = palette.amberDeep,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        SkillRadarChart(axes = radarAxes)
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = palette.border.copy(alpha = 0.55f))
        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            masteryOps.forEach { op ->
                val stat = statsMap[op.name]
                val attempts = stat?.totalAttempts ?: 0
                val acc = if (stat != null && attempts > 0) ((stat.correctAttempts * 100.0) / attempts).roundToInt() else 0
                val avgSec = if (stat != null && attempts > 0) (stat.totalResponseMs / attempts) / 1000.0 else 0.0
                val accent = opColor(op)
                val accentDeep = opTextColor(op)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (attempts > 0) accent.copy(alpha = 0.14f) else palette.subtleSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = op.symbol,
                            color = if (attempts > 0) accentDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = op.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (attempts > 0) {
                                    "$acc% · ${String.format(Locale.US, "%.1fs", avgSec)} · ${attempts}q"
                                } else {
                                    "Not tested"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = if (attempts > 0 && acc < 80) palette.coralDeep else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (acc / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = accent,
                            trackColor = palette.subtleSurface,
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onTrainOperation(op)
                        },
                        shape = RoundedCornerShape(50),
                        color = palette.subtleSurface,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 36.dp)
                            .testTag("drill_op_${op.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Drill",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Memory Vault spaced-repetition recall breakdown across all 5 decks + Mistake Notebook status.
 */
@Composable
fun StatsMemoryAndMistakesCards(
    memoryFacts: Map<String, MemoryFactEntity>,
    mistakes: List<MistakeRecordEntity>,
    onOpenMemoryVault: () -> Unit,
    onOpenMistakeNotebook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val deckSummaries = remember(memoryFacts) {
        MemoryDeckType.entries.map { deck ->
            val items = MemoryCatalog.factsForDeck(deck)
            val instantCount = items.count { item ->
                MemoryCatalog.classifyMastery(memoryFacts[item.key]) == FactMasteryTier.INSTANT
            }
            val practicedCount = items.count { item ->
                (memoryFacts[item.key]?.attempts ?: 0) > 0
            }
            Triple(deck, instantCount, items.size to practicedCount)
        }
    }
    val activeMistakes = remember(mistakes) { mistakes.count { !it.mastered } }
    val masteredMistakes = remember(mistakes) { mistakes.count { it.mastered } }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CleanCard(
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.testTag("stats_memory_mastery_card")
        ) {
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
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = palette.indigo,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Memory Vault Recall",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Instant recall mastery (<1.75s streak)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onOpenMemoryVault()
                    },
                    shape = RoundedCornerShape(50),
                    color = palette.indigoSoft,
                    modifier = Modifier.testTag("stats_open_memory_vault")
                ) {
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.indigoDeep,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                deckSummaries.forEachIndexed { idx, (deck, instant, counts) ->
                    val (total, practiced) = counts
                    val deckColor = when (idx % 5) {
                        0 -> palette.emerald
                        1 -> palette.indigo
                        2 -> palette.sky
                        3 -> palette.amber
                        else -> palette.coral
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${deck.shortLabel}  ${deck.label}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$instant/$total instant" + if (practiced > instant) " · $practiced seen" else "",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (instant.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = deckColor,
                            trackColor = palette.subtleSurface,
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    }
                }
            }
        }

        // Mistake Redemption Card
        CleanCard(
            borderColor = if (activeMistakes > 0) palette.coral.copy(alpha = 0.4f) else Color.Unspecified,
            contentPadding = PaddingValues(16.dp),
            onClick = {
                SoundEffectEngine.playTap()
                onOpenMistakeNotebook()
            },
            modifier = Modifier.testTag("stats_mistake_notebook_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (activeMistakes > 0) palette.coralSoft else palette.successSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (activeMistakes > 0) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.CheckCircle,
                            contentDescription = "Mistake Notebook",
                            tint = if (activeMistakes > 0) palette.coral else palette.success,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (activeMistakes > 0) "$activeMistakes Active Mistakes" else "Mistake Notebook Clear",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (masteredMistakes > 0) {
                                "$masteredMistakes redeemed so far · Tap to review"
                            } else if (activeMistakes > 0) {
                                "Drill missed expressions until they stick"
                            } else {
                                "Missed questions are saved here automatically"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open Mistake Notebook",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun StatsPersonalRecordsCarousel(
    modeRecordList: List<StatsModeRecordRow>,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = "Personal Records")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(modeRecordList, key = { it.mode.name }) { rec ->
                val accent = when (rec.mode) {
                    GameMode.SPEED_DRILL -> palette.emerald
                    GameMode.QUEST -> palette.amber
                    GameMode.BOT_DUEL -> palette.coral
                    GameMode.DAILY_CHALLENGE -> palette.indigo
                    else -> palette.sky
                }
                CleanCard(
                    contentPadding = PaddingValues(15.dp),
                    modifier = Modifier.width(158.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (rec.runCount > 0) accent else palette.border)
                        )
                        Text(
                            text = "${rec.runCount} ${if (rec.runCount == 1) "run" else "runs"}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (rec.bestScore > 0) "${rec.bestScore}" else "—",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = rec.mode.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (rec.runCount > 0) {
                            "${rec.bestAccuracy}% · ${String.format(Locale.US, "%.1f", rec.bestQpm)} QPM"
                        } else {
                            "No runs yet"
                        },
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
}
