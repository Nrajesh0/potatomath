package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.data.model.Difficulty
import com.example.domain.Rational
import com.example.domain.Target24Engine
import com.example.domain.Target24Op
import com.example.domain.Target24Step
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.PipMood
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette

private data class Target24Tile(
    val id: Int,
    val value: Rational,
    val isDerived: Boolean = false
)

private data class Target24Snapshot(
    val tiles: List<Target24Tile>,
    val steps: List<Target24Step>
)

@Composable
fun Target24GameScreen(
    onPractice: () -> Unit,
    initialDifficulty: Difficulty,
    profile: UserProfileEntity,
    onGrantBonus: (coins: Int, xp: Int, solved: Int, workoutBit: Int, toast: String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current

    BackHandler(onBack = onBack)

    val normalizedInitial = remember(initialDifficulty) {
        if (initialDifficulty == Difficulty.EXPERT) Difficulty.HARD else initialDifficulty
    }
    var difficulty by remember { mutableStateOf(normalizedInitial) }
    var puzzle by remember { mutableStateOf(Target24Engine.generatePuzzle(normalizedInitial)) }
    var tiles by remember {
        mutableStateOf(
            puzzle.numbers.mapIndexed { idx, num -> Target24Tile(id = idx, value = Rational.of(num)) }
        )
    }
    var nextTileId by remember { mutableIntStateOf(10) }
    var selectedTileId by remember { mutableStateOf<Int?>(null) }
    var selectedOp by remember { mutableStateOf<Target24Op?>(null) }
    var stepHistory by remember { mutableStateOf<List<Target24Step>>(emptyList()) }
    var undoStack by remember { mutableStateOf<List<Target24Snapshot>>(emptyList()) }

    var solvedCount by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var isSolved by remember { mutableStateOf(false) }
    var usedHintThisPuzzle by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isStatusError by remember { mutableStateOf(false) }
    var reactionNonce by remember { mutableIntStateOf(0) }

    fun loadNewPuzzle(targetDiff: Difficulty, resetStreak: Boolean) {
        val prevSig = puzzle.numbers.sorted().joinToString(",")
        val fresh = Target24Engine.generatePuzzle(targetDiff, avoidSignature = prevSig)
        difficulty = targetDiff
        puzzle = fresh
        tiles = fresh.numbers.mapIndexed { idx, num -> Target24Tile(id = idx, value = Rational.of(num)) }
        nextTileId = 10
        selectedTileId = null
        selectedOp = null
        stepHistory = emptyList()
        undoStack = emptyList()
        isSolved = false
        usedHintThisPuzzle = false
        statusBanner = null
        isStatusError = false
        if (resetStreak) streak = 0
    }

    fun resetCurrentPuzzle() {
        if (isSolved) return
        SoundEffectEngine.playTap()
        tiles = puzzle.numbers.mapIndexed { idx, num -> Target24Tile(id = idx, value = Rational.of(num)) }
        nextTileId = 10
        selectedTileId = null
        selectedOp = null
        stepHistory = emptyList()
        undoStack = emptyList()
        isSolved = false
        statusBanner = null
        isStatusError = false
    }

    fun undoLastStep() {
        if (undoStack.isEmpty() || isSolved) return
        SoundEffectEngine.playTap()
        val prev = undoStack.last()
        undoStack = undoStack.dropLast(1)
        tiles = prev.tiles
        stepHistory = prev.steps
        selectedTileId = null
        selectedOp = null
        statusBanner = null
        isStatusError = false
    }

    fun requestHint() {
        if (isSolved) return
        SoundEffectEngine.playTap()
        val solutionFromHere = Target24Engine.findSolutionSteps(
            values = tiles.map { it.value },
            target = puzzle.target,
            allowFractions = puzzle.allowFractions
        )
        if (solutionFromHere != null && solutionFromHere.isNotEmpty()) {
            usedHintThisPuzzle = true
            val firstMove = solutionFromHere.first()
            statusBanner = "Hint: Try ${firstMove.format()}"
            isStatusError = false
        } else {
            statusBanner = "No path left from these numbers — tap Undo or Reset!"
            isStatusError = true
            SoundEffectEngine.playWrong()
        }
    }

    fun handleTileTap(tapped: Target24Tile) {
        if (isSolved || tiles.none { it === tapped }) return
        val firstId = selectedTileId
        val op = selectedOp

        // Deselect if tapping the already-selected tile
        if (firstId == tapped.id) {
            SoundEffectEngine.playTap()
            selectedTileId = null
            selectedOp = null
            return
        }

        // Select first tile (or switch first tile if no operator chosen yet)
        if (firstId == null || op == null) {
            SoundEffectEngine.playTap()
            selectedTileId = tapped.id
            statusBanner = null
            isStatusError = false
            return
        }

        // Perform merge: firstTile (op) tapped
        val firstTile = tiles.firstOrNull { it.id == firstId } ?: return
        val result = op.apply(firstTile.value, tapped.value, allowFractions = puzzle.allowFractions)
        if (result == null) {
            SoundEffectEngine.playWrong()
            if (profile.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            statusBanner = when {
                op == Target24Op.DIV && tapped.value.num == 0 -> "Cannot divide by zero!"
                op == Target24Op.DIV && !puzzle.allowFractions ->
                    "${firstTile.value.format()} ÷ ${tapped.value.format()} isn't a whole number (switch to Pro 24 for fractions)."
                else -> "That calculation overflows — try another pair!"
            }
            isStatusError = true
            selectedOp = null
            return
        }

        // Save snapshot for Undo
        undoStack = undoStack + Target24Snapshot(tiles = tiles, steps = stepHistory)
        val step = Target24Step(firstTile.value, op, tapped.value, result)
        val newTile = Target24Tile(id = nextTileId++, value = result, isDerived = true)
        val remaining = tiles.filter { it.id != firstTile.id && it.id != tapped.id } + newTile

        tiles = remaining
        stepHistory = stepHistory + step
        selectedTileId = null
        selectedOp = null
        statusBanner = null
        isStatusError = false

        if (remaining.size == 1) {
            if (result.matchesInt(puzzle.target)) {
                isSolved = true
                solvedCount++
                streak++
                reactionNonce++
                SoundEffectEngine.playCorrect()
                if (profile.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val baseCoins = when (difficulty) {
                    Difficulty.EASY -> 15
                    Difficulty.MEDIUM -> 25
                    Difficulty.HARD, Difficulty.EXPERT -> 35
                }
                val streakBonus = (streak - 1).coerceAtMost(5) * 3
                val coinsAwarded = (if (usedHintThisPuzzle) baseCoins / 2 else baseCoins) + streakBonus
                val xpAwarded = when (difficulty) {
                    Difficulty.EASY -> 20
                    Difficulty.MEDIUM -> 35
                    Difficulty.HARD, Difficulty.EXPERT -> 50
                }
                statusBanner = "Solved! +$coinsAwarded Coins · +$xpAwarded XP"
                isStatusError = false
                onGrantBonus(coinsAwarded, xpAwarded, 1, 4, null)
            } else {
                onPractice()
                SoundEffectEngine.playWrong()
                statusBanner = "Reached ${result.format()} instead of ${puzzle.target} — tap Undo or Reset!"
                isStatusError = true
            }
        } else {
            SoundEffectEngine.playTap()
            // Auto-select the newly merged tile for smooth chaining
            selectedTileId = newTile.id
        }
    }

    val isDeadEndSingle = !isSolved && tiles.size == 1 && !tiles.first().value.matchesInt(puzzle.target)
    val mascotMood = when {
        isSolved -> PipMood.CHEER
        isDeadEndSingle || isStatusError -> PipMood.OOPS
        streak >= 3 -> PipMood.FEVER
        else -> PipMood.FOCUSED
    }

    AtmosphericScreenCanvas(modifier = modifier, auraColor = palette.amber) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .testTag("target_24_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .testTag("target_24_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Games Hub",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column {
                        Text(
                            text = "Target 24",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Equation Builder",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (streak > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.amberSoft
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Solve streak",
                                    tint = palette.amberDeep,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$streak",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = palette.amberDeep
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.emeraldSoft
                    ) {
                        Text(
                            text = "$solvedCount solved",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.emeraldDeep,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Difficulty Selector
            SegmentedControl(
                options = listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD),
                selected = difficulty,
                labelFor = {
                    when (it) {
                        Difficulty.EASY -> "Easy"
                        Difficulty.MEDIUM -> "Classic 24"
                        Difficulty.HARD, Difficulty.EXPERT -> "Pro 24"
                    }
                },
                tagFor = { "target_24_diff_${it.name.lowercase()}" },
                onSelect = { chosen ->
                    if (chosen != difficulty) {
                        SoundEffectEngine.playTap()
                        loadNewPuzzle(chosen, resetStreak = false)
                    }
                }
            )

            // Obsidian Target Hero Card
            ObsidianHeroCard(
                glowColor = if (isSolved) palette.emerald else palette.amber,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.heroSurfaceElevated,
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f))
                            ) {
                                Text(
                                    text = if (puzzle.allowFractions) "MAKE TARGET · FRACTIONS OK" else "MAKE TARGET · WHOLE NUMBERS",
                                    color = palette.heroAccent,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.6.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${puzzle.target}",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 48.sp
                                    ),
                                    color = palette.heroInk,
                                    modifier = Modifier.testTag("target_24_goal_value")
                                )
                                Text(
                                    text = if (isSolved) "PERFECT!" else "using all 4 tiles",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSolved) palette.heroAccent else palette.heroMutedInk,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }
                        }

                        MascotAvatar2D(
                            mascotId = profile.equippedMascotId,
                            mood = mascotMood,
                            hatId = profile.equippedHatId,
                            colorId = profile.equippedColorId,
                            fxId = profile.equippedFxId,
                            size = 64.dp,
                            reactionNonce = reactionNonce
                        )
                    }

                    // Equation Construction Trail
                    if (stepHistory.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stepHistory.forEach { step ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.heroSurfaceElevated
                                ) {
                                    Text(
                                        text = step.format(),
                                        color = palette.heroInk,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Tap a number, pick + − × ÷, then tap a second number to combine.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.heroMutedInk
                        )
                    }
                }
            }

            // Inline Feedback / Hint Banner
            statusBanner?.let { msg ->
                val bannerBg = when {
                    isSolved -> palette.emeraldSoft
                    isStatusError -> palette.coralSoft
                    else -> palette.skySoft
                }
                val bannerFg = when {
                    isSolved -> palette.emeraldDeep
                    isStatusError -> palette.coralDeep
                    else -> palette.skyDeep
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_24_status_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = bannerBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isSolved) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = bannerFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            color = bannerFg,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            // 2x2 Tactile Number Tile Grid
            CleanCard(
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val rows = tiles.chunked(2)
                    rows.forEachIndexed { rIdx, rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTiles.forEachIndexed { cIdx, tile ->
                                val isSelected = tile.id == selectedTileId
                                val tileBg by animateColorAsState(
                                    targetValue = when {
                                        isSolved -> palette.emeraldSoft
                                        isSelected -> palette.emerald
                                        tile.isDerived -> palette.amberSoft
                                        else -> palette.subtleSurface
                                    },
                                    animationSpec = tween(140),
                                    label = "tile_bg_${tile.id}"
                                )
                                val tileBorder = when {
                                    isSolved -> palette.emerald
                                    isSelected -> palette.emeraldDeep
                                    tile.isDerived -> palette.amber
                                    else -> palette.border
                                }
                                val tileFg = when {
                                    isSolved -> palette.emeraldDeep
                                    isSelected -> palette.onAccent
                                    tile.isDerived -> palette.amberDeep
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 86.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable(enabled = !isSolved) { handleTileTap(tile) }
                                        .testTag("target_24_tile_${rIdx * 2 + cIdx}"),
                                    shape = RoundedCornerShape(20.dp),
                                    color = tileBg,
                                    border = BorderStroke(if (isSelected) 2.2.dp else 1.2.dp, tileBorder)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = tile.value.format(),
                                            color = tileFg,
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = if (tile.value.isWholeNumber) 32.sp else 25.sp
                                            ),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (rowTiles.size == 1 && tiles.size > 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    // Active expression preview line
                    val chosenFirst = tiles.firstOrNull { it.id == selectedTileId }
                    val previewText = when {
                        isSolved -> "Equation complete!"
                        chosenFirst != null && selectedOp != null ->
                            "${chosenFirst.value.format()} ${selectedOp!!.symbol} ?  (tap a second tile)"
                        chosenFirst != null ->
                            "${chosenFirst.value.format()}  (pick an operator below)"
                        else -> "Select your first number tile"
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Operator Selector Row (+ - x ÷)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Target24Op.entries.forEach { op ->
                    val enabled = !isSolved && selectedTileId != null && tiles.size > 1
                    val isPicked = selectedOp == op
                    val opBg by animateColorAsState(
                        targetValue = when {
                            isPicked -> palette.amber
                            enabled -> MaterialTheme.colorScheme.surface
                            else -> palette.subtleSurface.copy(alpha = 0.65f)
                        },
                        animationSpec = tween(120),
                        label = "op_bg_${op.name}"
                    )
                    val opFg = when {
                        isPicked -> palette.onAmber
                        enabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .semantics { contentDescription = op.spokenLabel }
                            .clickable(enabled = enabled) {
                                SoundEffectEngine.playTap()
                                selectedOp = if (selectedOp == op) null else op
                            }
                            .testTag("target_24_op_${op.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        color = opBg,
                        border = BorderStroke(
                            width = if (isPicked) 2.dp else 1.2.dp,
                            color = if (isPicked) palette.amberDeep else palette.border
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = op.symbol,
                                color = opFg,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                        }
                    }
                }
            }

            // Primary Next Puzzle CTA when solved
            if (isSolved) {
                ChunkyButton(
                    text = "Next Puzzle",
                    onClick = {
                        SoundEffectEngine.playTap()
                        loadNewPuzzle(difficulty, resetStreak = false)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_24_next_btn")
                )
            }

            // Utility Strip: Undo | Reset | Hint | Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Target24ActionChip(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = "Undo",
                    enabled = undoStack.isNotEmpty() && !isSolved,
                    onClick = ::undoLastStep,
                    testTag = "target_24_undo_btn",
                    modifier = Modifier.weight(1f)
                )
                Target24ActionChip(
                    icon = Icons.Rounded.Refresh,
                    label = "Reset",
                    enabled = stepHistory.isNotEmpty() && !isSolved,
                    onClick = ::resetCurrentPuzzle,
                    testTag = "target_24_reset_btn",
                    modifier = Modifier.weight(1f)
                )
                Target24ActionChip(
                    icon = Icons.Rounded.Lightbulb,
                    label = "Hint",
                    enabled = !isSolved,
                    onClick = ::requestHint,
                    testTag = "target_24_hint_btn",
                    modifier = Modifier.weight(1f)
                )
                Target24ActionChip(
                    icon = Icons.Rounded.SkipNext,
                    label = "Skip",
                    enabled = true,
                    onClick = {
                        SoundEffectEngine.playTap()
                        loadNewPuzzle(difficulty, resetStreak = !isSolved)
                    },
                    testTag = "target_24_skip_btn",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun Target24ActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val fg = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.border.copy(alpha = if (enabled) 0.9f else 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
