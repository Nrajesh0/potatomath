package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.MemoryFactEntity
import com.example.data.model.FactMasteryTier
import com.example.data.model.MemoryCatalog
import com.example.data.model.MemoryFactItem
import com.example.data.model.TableTierGroup
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette

data class CustomTableDrillRequest(
    val bases: Set<Int>,
    val ordered: Boolean,
    val includeTrivialEnds: Boolean,
    val questionCount: Int,
    val title: String
)

/**
 * Compact, thoughtfully organized Tables picker:
 * Groups tables 2..25 into 3 clean tiers (Core 2-11, Exam 12-19, Pro 20-25)
 * with live per-table mastery indicator dots so learners can pick any single table in one tap.
 */
@Composable
fun CompactTablePickerCard(
    selectedTier: TableTierGroup,
    selectedBase: Int,
    memoryFacts: Map<String, MemoryFactEntity>,
    onSelectTier: (TableTierGroup) -> Unit,
    onSelectBase: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current

    CleanCard(
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pick a Table",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = BricolageFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Compact 3-tier segmented pill strip
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.subtleSurface
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TableTierGroup.entries.forEach { tier ->
                            val isSel = tier == selectedTier
                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onSelectTier(tier)
                                },
                                shape = RoundedCornerShape(50),
                                color = if (isSel) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isSel && !palette.isDark) 1.dp else 0.dp,
                                modifier = Modifier.testTag("table_tier_${tier.name.lowercase()}")
                            ) {
                                Text(
                                    text = tier.rangeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Compact numbered chips (5 per row for Core 2-11, 4 per row for Exam 12-19, 6/3 for Pro 20-25)
            val cols = when (selectedTier) {
                TableTierGroup.CORE -> 5
                TableTierGroup.EXAM -> 4
                TableTierGroup.PRO -> 3
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                selectedTier.bases.chunked(cols).forEach { rowBases ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowBases.forEach { base ->
                            val isSelected = base == selectedBase
                            val coreFacts = remember(base) { MemoryCatalog.factsForTable(base, includeTrivial = false) }
                            val instantCount = coreFacts.count {
                                MemoryCatalog.classifyMastery(memoryFacts[it.key]) == FactMasteryTier.INSTANT
                            }
                            val attemptedCount = coreFacts.count { (memoryFacts[it.key]?.attempts ?: 0) > 0 }
                            val statusColor = when {
                                instantCount == coreFacts.size -> palette.success
                                attemptedCount > 0 -> palette.amber
                                else -> Color.Transparent
                            }

                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    onSelectBase(base)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) palette.heroSurface else palette.subtleSurface,
                                border = if (isSelected) BorderStroke(1.2.dp, palette.heroAccent.copy(alpha = 0.7f))
                                else BorderStroke(0.8.dp, palette.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("select_table_$base")
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = "${base}×",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isSelected) palette.heroInk else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.align(Alignment.Center),
                                        maxLines = 1
                                    )
                                    if (statusColor != Color.Transparent) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 5.dp)
                                                .size(width = 16.dp, height = 3.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(statusColor)
                                        )
                                    }
                                }
                            }
                        }
                        repeat(cols - rowBases.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact 2-column Glance & Memorize Study Sheet for the selected table (×1..×5 | ×6..×10).
 * Supports a 1-tap Self-Test mode (Hide Answers -> tap any row to peek) and displays
 * mental-math shortcut cues when tapping any row.
 */
@Composable
fun TableGlanceStudyCard(
    tableBase: Int,
    memoryFacts: Map<String, MemoryFactEntity>,
    onStartOrderedDrill: () -> Unit,
    onStartShuffleDrill: () -> Unit,
    onOpenCustomPractice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val fullFacts = remember(tableBase) { MemoryCatalog.factsForTable(tableBase, includeTrivial = true) }
    var hideAnswers by remember(tableBase) { mutableStateOf(false) }
    var revealedKeys by remember(tableBase, hideAnswers) { mutableStateOf(emptySet<String>()) }
    var activeCueFact by remember(tableBase) { mutableStateOf<MemoryFactItem?>(null) }

    CleanCard(
        contentPadding = PaddingValues(16.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Card Header: Table Title + Glance/Quiz Eye Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Table of $tableBase",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hideAnswers) "Tap any row to reveal answer" else "Glance to memorize · tap row for trick",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        hideAnswers = !hideAnswers
                    },
                    shape = RoundedCornerShape(50),
                    color = if (hideAnswers) palette.emeraldSoft else palette.subtleSurface,
                    border = BorderStroke(
                        1.dp,
                        if (hideAnswers) palette.emerald.copy(alpha = 0.55f) else palette.border
                    ),
                    modifier = Modifier.testTag("toggle_table_hide_answers")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (hideAnswers) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (hideAnswers) "Show answers" else "Hide answers to self-test",
                            tint = if (hideAnswers) palette.emeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (hideAnswers) "Show" else "Hide",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hideAnswers) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Balanced 2-Column Compact Study Grid (×1..×5 on left, ×6..×10 on right — 5 crisp rows)
            AnimatedContent(
                targetState = tableBase,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                label = "table_study_grid"
            ) { currentBase ->
                val itemsForBase = remember(currentBase) {
                    MemoryCatalog.factsForTable(currentBase, includeTrivial = true)
                }
                val leftCol = itemsForBase.take(5)
                val rightCol = itemsForBase.drop(5)

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (rowIdx in 0 until 5) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOfNotNull(leftCol.getOrNull(rowIdx), rightCol.getOrNull(rowIdx)).forEach { fact ->
                                val tier = MemoryCatalog.classifyMastery(memoryFacts[fact.key])
                                val isRevealed = !hideAnswers || fact.key in revealedKeys
                                val isCueActive = activeCueFact?.key == fact.key
                                val dotColor = when (tier) {
                                    FactMasteryTier.INSTANT -> palette.success
                                    FactMasteryTier.HESITANT -> palette.amber
                                    FactMasteryTier.NEEDS_WORK -> palette.coral
                                    FactMasteryTier.UNSEEN -> palette.border
                                }
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        if (hideAnswers) {
                                            revealedKeys = if (fact.key in revealedKeys) {
                                                revealedKeys - fact.key
                                            } else {
                                                revealedKeys + fact.key
                                            }
                                        }
                                        activeCueFact = if (isCueActive) null else fact
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isCueActive) palette.emeraldSoft else palette.subtleSurface,
                                    border = BorderStroke(
                                        width = if (isCueActive) 1.3.dp else 0.8.dp,
                                        color = if (isCueActive) palette.emerald else palette.border.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("table_row_${fact.key}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Text(
                                                text = fact.gridLabel,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        if (isRevealed) {
                                            Text(
                                                text = fact.answerDisplay,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                ),
                                                color = if (isCueActive) palette.emeraldDeep else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(0.8.dp, palette.border)
                                            ) {
                                                Text(
                                                    text = "?",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = palette.emeraldDeep,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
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

            // Contextual Mental Math Trick Footer (shown when tapping any row)
            val cueFact = activeCueFact
            if (cueFact != null && cueFact.memoryCue.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.emeraldSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = palette.emeraldDeep,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${cueFact.gridLabel} = ${cueFact.answerDisplay}  ·  ${cueFact.memoryCue}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.emeraldDeep,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.border.copy(alpha = 0.65f))

            // Quick Practice Actions right beneath the table you just studied
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onStartOrderedDrill()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = palette.subtleSurface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_table_ordered_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "In Order",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onStartShuffleDrill()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = palette.emeraldSoft,
                    border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_table_shuffle_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = palette.emeraldDeep,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Shuffle ×2–9",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.emeraldDeep,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onOpenCustomPractice()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = palette.heroSurface,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("open_custom_tables_sheet_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Custom table practice",
                            tint = palette.heroAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Custom",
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

/**
 * Custom Tables Practice Modal Bottom Sheet:
 * Multi-select any tables (2..25), apply quick presets (Current, Weakest, 12-15, 16-19, 20-25),
 * choose In Order vs Spaced Shuffle, Core (×2-×9) vs Full (×1-×10), and question count.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomTablePracticeSheet(
    initialBase: Int,
    memoryFacts: Map<String, MemoryFactEntity>,
    onStartCustomDrill: (CustomTableDrillRequest) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedBases by remember(initialBase) { mutableStateOf(setOf(initialBase)) }
    var orderedMode by remember { mutableStateOf(false) }
    var includeTrivialEnds by remember { mutableStateOf(false) }
    var questionCount by remember { mutableIntStateOf(12) } // 0 = All

    val perTableFacts = if (includeTrivialEnds) 10 else 8
    val totalPoolSize = selectedBases.size * perTableFacts
    val effectiveCount = if (questionCount == 0) totalPoolSize else questionCount.coerceAtMost(totalPoolSize)

    val weakestBases = remember(memoryFacts) {
        MemoryCatalog.allTableBases
            .filter { base ->
                val facts = MemoryCatalog.factsForTable(base, includeTrivial = false)
                val instant = facts.count {
                    MemoryCatalog.classifyMastery(memoryFacts[it.key]) == FactMasteryTier.INSTANT
                }
                instant < facts.size
            }
            .sortedBy { base ->
                val facts = MemoryCatalog.factsForTable(base, includeTrivial = false)
                facts.count {
                    MemoryCatalog.classifyMastery(memoryFacts[it.key]) == FactMasteryTier.INSTANT
                }
            }
            .take(4)
            .toSet()
            .ifEmpty { setOf(13, 14, 17, 19) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CUSTOM PRACTICE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.emeraldDeep
                    )
                    Text(
                        text = "Mix Your Tables",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.emeraldSoft
                ) {
                    Text(
                        text = "${selectedBases.size} selected",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.emeraldDeep,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Quick Selection Presets
            val presets = listOf(
                "Only ${initialBase}×" to setOf(initialBase),
                "Weakest 4" to weakestBases,
                "12–15" to (12..15).toSet(),
                "16–19" to (16..19).toSet(),
                "20–25" to (20..25).toSet(),
                "2–11" to (2..11).toSet()
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Select",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                presets.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { (label, presetSet) ->
                            val isExact = selectedBases == presetSet
                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    selectedBases = presetSet
                                },
                                shape = RoundedCornerShape(50),
                                color = if (isExact) palette.heroSurface else palette.subtleSurface,
                                border = BorderStroke(0.9.dp, if (isExact) palette.heroAccent else palette.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isExact) palette.heroInk else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Compact 6-Column Multi-Select Grid for All Tables 2..25
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tap Tables to Include (2–25)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MemoryCatalog.allTableBases.chunked(6).forEach { rowBases ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowBases.forEach { base ->
                            val isSel = base in selectedBases
                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    selectedBases = if (isSel) {
                                        if (selectedBases.size > 1) selectedBases - base else selectedBases
                                    } else {
                                        selectedBases + base
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) palette.emerald else palette.subtleSurface,
                                border = BorderStroke(
                                    width = if (isSel) 1.2.dp else 0.8.dp,
                                    color = if (isSel) palette.emeraldDeep else palette.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("custom_table_chip_$base")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$base",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isSel) palette.onAccent else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Order & Multiplier Range Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Order",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SegmentedControl(
                        options = listOf(false, true),
                        selected = orderedMode,
                        labelFor = { if (it) "In Order" else "Shuffled" },
                        onSelect = { orderedMode = it }
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Multipliers",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SegmentedControl(
                        options = listOf(false, true),
                        selected = includeTrivialEnds,
                        labelFor = { if (it) "×1–10" else "×2–9" },
                        onSelect = { includeTrivialEnds = it }
                    )
                }
            }

            // Question Count Pills
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Questions",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val countOptions = listOf(10 to "10", 12 to "12", 20 to "20", 0 to "All ($totalPoolSize)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    countOptions.forEach { (value, label) ->
                        val isSel = questionCount == value
                        Surface(
                            onClick = {
                                SoundEffectEngine.playTap()
                                questionCount = value
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) palette.heroSurface else palette.subtleSurface,
                            border = BorderStroke(0.9.dp, if (isSel) palette.heroAccent else palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isSel) palette.heroInk else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Launch CTA
            val sortedList = selectedBases.sorted()
            val drillTitle = when {
                sortedList.size == 1 -> "Table of ${sortedList.first()}"
                sortedList.size <= 3 -> "Tables ${sortedList.joinToString(", ")}"
                else -> "Custom Tables (${sortedList.size})"
            }
            ChunkyButton(
                text = "Start Practice ($effectiveCount Facts)",
                leadingIcon = Icons.Rounded.PlayArrow,
                containerColor = palette.emerald,
                contentColor = palette.onAccent,
                height = 50.dp,
                onClick = {
                    onStartCustomDrill(
                        CustomTableDrillRequest(
                            bases = selectedBases,
                            ordered = orderedMode,
                            includeTrivialEnds = includeTrivialEnds,
                            questionCount = questionCount,
                            title = drillTitle
                        )
                    )
                },
                testTag = "start_custom_tables_drill_btn",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
