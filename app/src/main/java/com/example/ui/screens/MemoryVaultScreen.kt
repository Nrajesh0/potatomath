package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.MemoryFactEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.FactMasteryTier
import com.example.data.model.MemoryCatalog
import com.example.data.model.MemoryDeckType
import com.example.data.model.MemoryFactItem
import com.example.data.model.TableTierGroup
import com.example.domain.ActiveGameClock
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanSpeedNumpad
import com.example.ui.components.CompactTablePickerCard
import com.example.ui.components.CustomTableDrillRequest
import com.example.ui.components.CustomTablePracticeSheet
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.QuickReferenceModalSheet
import com.example.ui.components.ResultMetric
import com.example.ui.components.SectionHeader
import com.example.ui.components.TableGlanceStudyCard
import com.example.ui.components.UnifiedResultSummaryScaffold
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay
import java.util.Locale

private enum class VaultMode { BROWSE, DRILL, SUMMARY }

@Composable
fun MemoryVaultScreen(
    profile: UserProfileEntity,
    memoryFacts: Map<String, MemoryFactEntity>,
    onRecordFactAttempt: (factKey: String, deckId: String, isCorrect: Boolean, responseMs: Long) -> Unit,
    onGrantBonus: (coins: Int, xp: Int, solved: Int, workoutBit: Int, toast: String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var selectedDeck by remember { mutableStateOf(MemoryDeckType.SQUARES) }
    var selectedTableTier by remember { mutableStateOf(TableTierGroup.EXAM) }
    var selectedTableBase by remember { mutableIntStateOf(12) }
    var showCustomTablesSheet by remember { mutableStateOf(false) }
    var activeTableDrillRequest by remember { mutableStateOf<CustomTableDrillRequest?>(null) }
    var mode by remember { mutableStateOf(VaultMode.BROWSE) }
    var inspectedFact by remember { mutableStateOf<MemoryFactItem?>(null) }
    var showRefSheet by remember { mutableStateOf(false) }

    // Drill state
    var queue by remember { mutableStateOf<List<MemoryFactItem>>(emptyList()) }
    var drillIdx by remember { mutableIntStateOf(0) }
    var typedInput by remember { mutableStateOf("") }
    val drillClock = remember { ActiveGameClock() }
    val isLifecycleStarted = rememberIsLifecycleStarted()
    var questionShownAt by remember { mutableLongStateOf(0L) }
    var feedbackCorrect by remember { mutableStateOf<Boolean?>(null) }
    var drillCorrect by remember { mutableIntStateOf(0) }
    var drillInstantCount by remember { mutableIntStateOf(0) }
    var drillTotalMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(mode, isLifecycleStarted) {
        drillClock.setPaused(mode != VaultMode.DRILL || !isLifecycleStarted)
    }

    BackHandler {
        if (mode != VaultMode.BROWSE) {
            feedbackCorrect = null
            mode = VaultMode.BROWSE
        } else {
            onBack()
        }
    }

    fun launchQueue(nextQueue: List<MemoryFactItem>) {
        if (nextQueue.isEmpty()) return
        queue = nextQueue
        drillIdx = 0
        typedInput = ""
        feedbackCorrect = null
        drillCorrect = 0
        drillInstantCount = 0
        drillTotalMs = 0L
        drillClock.reset()
        questionShownAt = 0L
        mode = VaultMode.DRILL
        SoundEffectEngine.playSprintStart()
    }

    fun startDrill(deck: MemoryDeckType) {
        activeTableDrillRequest = null
        launchQueue(MemoryCatalog.buildDrillQueue(deck, memoryFacts, count = 12))
    }

    fun startCustomTableDrill(request: CustomTableDrillRequest) {
        activeTableDrillRequest = request
        val nextQueue = MemoryCatalog.buildCustomTablesDrillQueue(
            selectedBases = request.bases,
            progressMap = memoryFacts,
            count = request.questionCount,
            ordered = request.ordered,
            includeTrivialEnds = request.includeTrivialEnds
        )
        launchQueue(nextQueue)
    }

    fun handleDrillAnswer(item: MemoryFactItem, isCorrect: Boolean) {
        val elapsed = (drillClock.elapsedMs() - questionShownAt).coerceIn(200L, 12_000L)
        onRecordFactAttempt(item.key, item.deck.id, isCorrect, elapsed)
        feedbackCorrect = isCorrect
        if (isCorrect) {
            drillCorrect++
            if (elapsed <= 1750L) drillInstantCount++
            drillTotalMs += elapsed
            SoundEffectEngine.playCorrect(drillCorrect)
        } else {
            SoundEffectEngine.playWrong()
        }
    }

    LaunchedEffect(feedbackCorrect, drillIdx, mode) {
        if (mode != VaultMode.DRILL) return@LaunchedEffect
        val fb = feedbackCorrect ?: return@LaunchedEffect
        delay(if (fb) 480L else 1250L)
        if (mode != VaultMode.DRILL) return@LaunchedEffect
        if (drillIdx + 1 < queue.size) {
            drillIdx++
            typedInput = ""
            feedbackCorrect = null
            questionShownAt = drillClock.elapsedMs()
        } else {
            if (drillCorrect > 0) {
                val coins = (drillCorrect * 2 + drillInstantCount).coerceAtLeast(8)
                val xp = (drillCorrect * 4 + 12)
                onGrantBonus(coins, xp, drillCorrect, 2, null)
                SoundEffectEngine.playVictory()
            }
            feedbackCorrect = null
            mode = VaultMode.SUMMARY
        }
    }

    if (showRefSheet) {
        QuickReferenceModalSheet(onDismiss = { showRefSheet = false })
    }

    if (showCustomTablesSheet) {
        CustomTablePracticeSheet(
            initialBase = selectedTableBase,
            memoryFacts = memoryFacts,
            onStartCustomDrill = { req ->
                showCustomTablesSheet = false
                startCustomTableDrill(req)
            },
            onDismiss = { showCustomTablesSheet = false }
        )
    }

    if (mode == VaultMode.SUMMARY) {
        val avgSec = if (drillCorrect > 0) (drillTotalMs.toDouble() / drillCorrect) / 1000.0 else 0.0
        val acc = if (queue.isNotEmpty()) ((drillCorrect * 100) / queue.size) else 0
        val tableReq = activeTableDrillRequest
        val summaryTitle = tableReq?.title?.uppercase() ?: selectedDeck.label.uppercase()
        UnifiedResultSummaryScaffold(
            kicker = "MEMORY VAULT · $summaryTitle",
            headline = if (acc >= 85) "Recall Locked In" else "Drill Complete",
            heroGlow = if (drillCorrect > 0) palette.emerald else palette.coral,
            heroValue = "$drillCorrect/${queue.size}",
            heroValueLabel = "RECALLED",
            leadingBadge = {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = palette.heroAccent,
                    modifier = Modifier.size(30.dp)
                )
            },
            metrics = listOf(
                ResultMetric("ACC", "$acc%"),
                ResultMetric("INSTANT", "$drillInstantCount"),
                ResultMetric("PACE", String.format(Locale.US, "%.1fs", avgSec))
            ),
            primaryActionLabel = if (tableReq != null) "Practice Again" else "Drill 12 More",
            primaryActionIcon = Icons.Rounded.Refresh,
            primaryActionColor = palette.emerald,
            primaryActionContentColor = palette.onAccent,
            onPrimaryAction = {
                if (tableReq != null) startCustomTableDrill(tableReq)
                else startDrill(selectedDeck)
            },
            secondaryActionLabel = if (selectedDeck == MemoryDeckType.TABLES) "Tables" else "Grid",
            onSecondaryAction = { mode = VaultMode.BROWSE },
            showConfetti = acc >= 75,
            confettiKey = drillCorrect + drillInstantCount + 1,
            modifier = modifier
        )
        return
    }

    AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.emerald) {
        when (mode) {
            VaultMode.BROWSE -> {
                val isTablesDeck = selectedDeck == MemoryDeckType.TABLES
                val deckFacts = remember(selectedDeck, selectedTableBase) {
                    if (isTablesDeck) MemoryCatalog.factsForTable(selectedTableBase, includeTrivial = false)
                    else MemoryCatalog.factsForDeck(selectedDeck)
                }
                val instantCount = remember(deckFacts, memoryFacts) {
                    deckFacts.count { MemoryCatalog.classifyMastery(memoryFacts[it.key]) == FactMasteryTier.INSTANT }
                }
                var reviewTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(deckFacts, memoryFacts, isLifecycleStarted) {
                    while (isLifecycleStarted) {
                        val now = System.currentTimeMillis()
                        reviewTime = now
                        val next = deckFacts.minOfOrNull { fact ->
                            memoryFacts[fact.key]?.nextReviewAtMillis?.takeIf { it > now } ?: Long.MAX_VALUE
                        } ?: break
                        if (next == Long.MAX_VALUE) break
                        delay((next - now).coerceIn(1L, 60_000L))
                    }
                }
                val dueCount = remember(deckFacts, memoryFacts, reviewTime) {
                    deckFacts.count {
                        memoryFacts[it.key]?.let { record -> MemoryCatalog.isDue(record, reviewTime) } == true
                    }
                }
                val masteryPct = ((instantCount * 100f) / deckFacts.size.coerceAtLeast(1)).toInt()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .testTag("memory_vault_screen"),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Top Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        onBack()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("memory_vault_back")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Column {
                                    Text(
                                        text = "MUSCLE MEMORY",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = palette.emeraldDeep
                                    )
                                    Text(
                                        text = "Memory Vault",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    showRefSheet = true
                                },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, palette.border),
                                shadowElevation = if (palette.isDark) 0.dp else 1.dp,
                                modifier = Modifier.testTag("open_ref_sheet_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.MenuBook,
                                        contentDescription = "Quick reference sheet",
                                        tint = palette.emeraldDeep,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Sheet",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Deck Pill Selector
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(MemoryDeckType.entries) { deck ->
                                val isSel = deck == selectedDeck
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        selectedDeck = deck
                                        inspectedFact = null
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (isSel) palette.heroSurface else MaterialTheme.colorScheme.surface,
                                    border = if (isSel) null else BorderStroke(1.dp, palette.border),
                                    shadowElevation = if (palette.isDark || isSel) 0.dp else 1.dp,
                                    modifier = Modifier.testTag("memory_deck_${deck.id.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = deck.shortLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSel) palette.heroAccent else palette.emeraldDeep
                                        )
                                        Text(
                                            text = deck.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSel) palette.heroInk else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Obsidian Mastery Hero Stage
                    item {
                        ObsidianHeroCard(
                            glowColor = palette.emerald,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (isTablesDeck) "TABLE OF $selectedTableBase" else selectedDeck.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = palette.heroAccent
                                    )
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = "$masteryPct%",
                                            style = MaterialTheme.typography.displayMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 40.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = palette.heroInk
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "instant",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.heroMutedInk,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isTablesDeck) {
                                            "$instantCount/${deckFacts.size} core (×2–9) instant · $dueCount due"
                                        } else {
                                            "$instantCount/${deckFacts.size} instant (≤1.75s) · $dueCount due now"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.heroMutedInk
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.heroSurfaceElevated,
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
                                ) {
                                    Text(
                                        text = if (isTablesDeck) "${selectedTableBase}×" else selectedDeck.shortLabel,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.heroAccent,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            LinearProgressIndicator(
                                progress = { (instantCount.toFloat() / deckFacts.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = palette.heroAccent,
                                trackColor = Color.White.copy(alpha = 0.12f),
                                strokeCap = StrokeCap.Round,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                            Spacer(Modifier.height(16.dp))

                            if (isTablesDeck) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ChunkyButton(
                                        text = "Practice ${selectedTableBase}×",
                                        leadingIcon = Icons.Rounded.PlayArrow,
                                        containerColor = palette.heroAccent,
                                        contentColor = palette.onHeroAccent,
                                        onClick = {
                                            startCustomTableDrill(
                                                CustomTableDrillRequest(
                                                    bases = setOf(selectedTableBase),
                                                    ordered = false,
                                                    includeTrivialEnds = false,
                                                    questionCount = 8,
                                                    title = "Table of $selectedTableBase"
                                                )
                                            )
                                        },
                                        testTag = "start_memory_drill_btn",
                                        modifier = Modifier.weight(1.25f)
                                    )
                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            showCustomTablesSheet = true
                                        },
                                        shape = RoundedCornerShape(20.dp),
                                        color = palette.heroSurfaceElevated,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .height(50.dp)
                                            .testTag("hero_custom_tables_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = "Custom practice",
                                                tint = palette.heroAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Custom",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = palette.heroInk
                                            )
                                        }
                                    }
                                }
                            } else {
                                ChunkyButton(
                                    text = "Start Spaced Drill (12 Facts)",
                                    leadingIcon = Icons.Rounded.PlayArrow,
                                    containerColor = palette.heroAccent,
                                    contentColor = palette.onHeroAccent,
                                    onClick = { startDrill(selectedDeck) },
                                    testTag = "start_memory_drill_btn",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (isTablesDeck) {
                        // Compact Organized Table Picker (Core 2-11, Exam 12-19, Pro 20-25)
                        item(key = "tables_compact_picker") {
                            CompactTablePickerCard(
                                selectedTier = selectedTableTier,
                                selectedBase = selectedTableBase,
                                memoryFacts = memoryFacts,
                                onSelectTier = { tier ->
                                    selectedTableTier = tier
                                    if (selectedTableBase !in tier.bases) {
                                        selectedTableBase = tier.bases.first()
                                    }
                                },
                                onSelectBase = { base -> selectedTableBase = base }
                            )
                        }

                        // Compact 2-Column Glance & Memorize Study Sheet + Custom Practice Actions
                        item(key = "tables_glance_study_card") {
                            TableGlanceStudyCard(
                                tableBase = selectedTableBase,
                                memoryFacts = memoryFacts,
                                onStartOrderedDrill = {
                                    startCustomTableDrill(
                                        CustomTableDrillRequest(
                                            bases = setOf(selectedTableBase),
                                            ordered = true,
                                            includeTrivialEnds = true,
                                            questionCount = 10,
                                            title = "Table of $selectedTableBase (In Order)"
                                        )
                                    )
                                },
                                onStartShuffleDrill = {
                                    startCustomTableDrill(
                                        CustomTableDrillRequest(
                                            bases = setOf(selectedTableBase),
                                            ordered = false,
                                            includeTrivialEnds = false,
                                            questionCount = 8,
                                            title = "Table of $selectedTableBase"
                                        )
                                    )
                                },
                                onOpenCustomPractice = { showCustomTablesSheet = true }
                            )
                        }
                    } else {
                        // Inspected Fact Flashcard Pill (when user taps any heatmap tile)
                        val preview = inspectedFact
                        if (preview != null) {
                            item {
                                val rec = memoryFacts[preview.key]
                                CleanCard(
                                    containerColor = palette.emeraldSoft,
                                    contentPadding = PaddingValues(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${preview.gridLabel} = ${preview.answerDisplay}",
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = palette.emeraldDeep
                                            )
                                            if (preview.memoryCue.isNotBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = preview.memoryCue,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (rec != null && rec.attempts > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Text(
                                                    text = String.format(Locale.US, "%.1fs avg", rec.avgResponseMs / 1000.0),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Heatmap Legend + Grid
                        item {
                            SectionHeader(
                                title = "Speed Mastery Grid",
                                trailing = {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LegendDot("Fast", palette.success)
                                        LegendDot("Slow", if (palette.isDark) palette.amber else palette.amberDeep)
                                        LegendDot("Miss", palette.coral)
                                    }
                                }
                            )
                        }

                        val cols = if (selectedDeck == MemoryDeckType.FRACTIONS) 4 else 5
                        val rows = deckFacts.chunked(cols)
                        items(rows) { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { fact ->
                                    val tier = MemoryCatalog.classifyMastery(memoryFacts[fact.key])
                                    val isInspected = inspectedFact?.key == fact.key
                                    val tileBg = when (tier) {
                                        FactMasteryTier.INSTANT -> palette.successSoft
                                        FactMasteryTier.HESITANT -> palette.amberSoft
                                        FactMasteryTier.NEEDS_WORK -> palette.coralSoft
                                        FactMasteryTier.UNSEEN -> if (palette.isSpatialGlass) palette.glassCardSurface else MaterialTheme.colorScheme.surface
                                    }
                                    val tileInk = when (tier) {
                                        FactMasteryTier.INSTANT -> palette.successDeep
                                        FactMasteryTier.HESITANT -> palette.amberDeep
                                        FactMasteryTier.NEEDS_WORK -> palette.coralDeep
                                        FactMasteryTier.UNSEEN -> MaterialTheme.colorScheme.onSurface
                                    }
                                    val tileBorder = when {
                                        isInspected -> BorderStroke(1.8.dp, palette.emerald)
                                        tier == FactMasteryTier.INSTANT -> BorderStroke(1.dp, palette.success.copy(alpha = 0.35f))
                                        tier == FactMasteryTier.HESITANT -> BorderStroke(1.dp, palette.amber.copy(alpha = 0.40f))
                                        tier == FactMasteryTier.NEEDS_WORK -> BorderStroke(1.dp, palette.coral.copy(alpha = 0.40f))
                                        else -> BorderStroke(1.dp, palette.border)
                                    }
                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            inspectedFact = if (isInspected) null else fact
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = tileBg,
                                        border = tileBorder,
                                        shadowElevation = if (palette.isDark) 0.dp else 1.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = fact.gridLabel,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                ),
                                                color = tileInk,
                                                maxLines = 1
                                            )
                                            if (tier != FactMasteryTier.UNSEEN) {
                                                Text(
                                                    text = fact.answerDisplay,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = tileInk.copy(alpha = 0.78f),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            VaultMode.DRILL -> {
                val item = queue.getOrNull(drillIdx)
                if (item != null) {
                    val mcqOptions = remember(item.key) {
                        if (item.numericAnswer == null) {
                            (listOf(item.answerDisplay) + item.distractors).shuffled()
                        } else emptyList()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 580.dp)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top Progress Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    SoundEffectEngine.playTap()
                                    feedbackCorrect = null
                                    mode = VaultMode.BROWSE
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Exit drill")
                            }
                            LinearProgressIndicator(
                                progress = { (drillIdx + 1).toFloat() / queue.size.coerceAtLeast(1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = palette.emerald,
                                trackColor = palette.subtleSurface,
                                strokeCap = StrokeCap.Round,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                            Text(
                                text = "${drillIdx + 1}/${queue.size}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        // Obsidian Prompt Stage
                        ObsidianHeroCard(
                            glowColor = when (feedbackCorrect) {
                                true -> palette.success
                                false -> palette.coral
                                null -> palette.emerald
                            },
                            contentPadding = PaddingValues(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = activeTableDrillRequest?.title?.uppercase() ?: item.deck.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 1.sp
                                    ),
                                    color = palette.heroAccent
                                )
                                Spacer(Modifier.height(16.dp))
                                AnimatedContent(
                                    targetState = item.prompt,
                                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                                    label = "mem_prompt"
                                ) { prompt ->
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 48.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.heroInk,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                                if (item.numericAnswer != null) {
                                    Text(
                                        text = typedInput.ifEmpty { "—" },
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = when (feedbackCorrect) {
                                            true -> palette.success
                                            false -> palette.coral
                                            null -> palette.heroAccent
                                        }
                                    )
                                }
                                if (feedbackCorrect == false) {
                                    Spacer(Modifier.height(14.dp))
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.heroSurfaceElevated
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Answer: ${item.answerDisplay}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = palette.amber
                                            )
                                            if (item.memoryCue.isNotBlank()) {
                                                Text(
                                                    text = item.memoryCue,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.heroMutedInk,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        if (item.numericAnswer != null) {
                            val targetStr = item.numericAnswer.toString()
                            CleanSpeedNumpad(
                                onDigit = { d ->
                                    if (feedbackCorrect != null || typedInput.length >= 6) return@CleanSpeedNumpad
                                    val next = typedInput + d
                                    typedInput = next
                                    if (profile.autoSubmitEnabled) {
                                        if (next == targetStr) {
                                            handleDrillAnswer(item, true)
                                        } else if (next.length >= targetStr.length) {
                                            handleDrillAnswer(item, false)
                                        }
                                    }
                                },
                                onBackspace = {
                                    if (feedbackCorrect == null && typedInput.isNotEmpty()) {
                                        typedInput = typedInput.dropLast(1)
                                    }
                                },
                                onClear = { if (feedbackCorrect == null) typedInput = "" },
                                onSubmit = {
                                    if (feedbackCorrect == null && typedInput.isNotEmpty()) {
                                        handleDrillAnswer(item, typedInput == targetStr)
                                    }
                                },
                                autoSubmitEnabled = profile.autoSubmitEnabled,
                                hapticsEnabled = profile.hapticsEnabled
                            )
                        } else {
                            // 2x2 Tactile MCQ Grid for Fraction ↔ Percentage deck
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                mcqOptions.chunked(2).forEach { rowOpts ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowOpts.forEach { opt ->
                                            val isAns = opt == item.answerDisplay
                                            val bg = when {
                                                feedbackCorrect != null && isAns -> palette.successSoft
                                                feedbackCorrect == false -> MaterialTheme.colorScheme.surface
                                                else -> MaterialTheme.colorScheme.surface
                                            }
                                            Surface(
                                                onClick = {
                                                    if (feedbackCorrect == null) {
                                                        handleDrillAnswer(item, isAns)
                                                    }
                                                },
                                                shape = RoundedCornerShape(22.dp),
                                                color = bg,
                                                border = if (feedbackCorrect != null && isAns) {
                                                    BorderStroke(1.5.dp, palette.success)
                                                } else {
                                                    BorderStroke(1.dp, palette.border)
                                                },
                                                shadowElevation = if (palette.isDark) 0.dp else 1.dp,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(74.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = opt,
                                                        style = MaterialTheme.typography.titleLarge.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (feedbackCorrect != null && isAns) palette.successDeep
                                                        else MaterialTheme.colorScheme.onSurface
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

            VaultMode.SUMMARY -> Unit
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
