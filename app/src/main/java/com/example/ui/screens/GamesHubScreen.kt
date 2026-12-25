package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.readableInk
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.local.ModeRecordSummary
import com.example.data.local.UserProfileEntity
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.ui.components.AppTabHeader
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.BotAvatar2D
import com.example.ui.components.CleanCard
import com.example.ui.components.UnifiedStatusPill
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SettingsGearButton
import com.example.ui.components.StoreHeaderButton
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette

@Composable
fun GamesHubScreen(
    onRivals: (() -> Unit)? = null,
    profile: UserProfileEntity,
    modeRecords: Map<String, ModeRecordSummary>,
    onOpenBotArena: () -> Unit,
    onLaunchMathDrop: (Difficulty) -> Unit,
    onLaunchTrueFalse: (Difficulty) -> Unit,
    onLaunchTargetMatrix: (Difficulty) -> Unit,
    onLaunchOperatorRush: (Difficulty) -> Unit,
    onLaunchTarget24: (Difficulty) -> Unit = {},
    onLaunchSplitDuel: () -> Unit,
    onOpenExamElimination: () -> Unit = {},
    onOpenWorkingMemory: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var selectedDifficulty by remember { mutableStateOf(Difficulty.EASY) }

    val bestDrop = modeRecords[GameMode.ARCADE_DROP.name]?.bestScore ?: 0
    val bestTf = modeRecords[GameMode.ARCADE_TRUE_FALSE.name]?.bestScore ?: 0
    val bestMatrix = modeRecords[GameMode.ARCADE_MATRIX.name]?.bestScore ?: 0
    val bestOp = modeRecords[GameMode.ARCADE_OPERATOR.name]?.bestScore ?: 0

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    AtmosphericScreenCanvas(scrollState = listState, modifier = modifier, auraColor = palette.sky) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .testTag("games_hub_screen"),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            item {
                AppTabHeader(
                    title = "Games",
                    subtitle = "Arcade & Head-to-Head",
                    trailing = {
                        UnifiedStatusPill(
                            coins = profile.sparkCoins,
                            gems = profile.sparkGems,
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenStore()
                            }
                        )
                        StoreHeaderButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenStore()
                            }
                        )
                        SettingsGearButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenSettings()
                            }
                        )
                    }
                )
            }

            if (onRivals != null) item { com.example.rivals.RivalsCard(onRivals, profile.equippedMascotId) }

            // Capsule Difficulty Selector
            item {
                SegmentedControl(
                    options = listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD),
                    selected = selectedDifficulty,
                    labelFor = { it.label },
                    tagFor = { "arcade_diff_${it.name.lowercase()}" },
                    onSelect = {
                        SoundEffectEngine.playTap()
                        selectedDifficulty = it
                    }
                )
            }

            // Featured: Math Drop
            item {
                ObsidianHeroCard(
                    glowColor = palette.sky,
                    onClick = {
                        SoundEffectEngine.playTap()
                        onLaunchMathDrop(selectedDifficulty)
                    },
                    contentPadding = PaddingValues(20.dp),
                    modifier = Modifier.testTag("game_card_math_drop")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.heroSurfaceElevated,
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
                            ) {
                                Text(
                                    text = "FEATURED · 3 LIVES",
                                    color = palette.heroAccent,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.7.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "Math Drop",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = BricolageFontFamily
                                ),
                                color = palette.heroInk
                            )
                            Text(
                                text = "Clear falling equations before they hit the laser line.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.heroMutedInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = palette.heroAccent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = palette.onHeroAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Play",
                                            color = palette.onHeroAccent,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = palette.amber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (bestDrop > 0) "$bestDrop" else "New",
                                        color = palette.heroMutedInk,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(14.dp))

                        LiveAnimatedDropThumbnail(
                            emerald = palette.heroAccent,
                            amber = palette.amber,
                            sky = palette.sky,
                            modifier = Modifier.size(width = 92.dp, height = 122.dp)
                        )
                    }
                }
            }

            // Bot Arena spotlight
            item {
                CleanCard(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onOpenBotArena()
                    },
                    containerColor = palette.emeraldSoft,
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("game_card_bot_arena")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                BotAvatar2D(accentColor = palette.emerald, variantIndex = 1, size = 46.dp)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "RANKED ARENA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = palette.emeraldDeep
                                )
                                Text(
                                    text = "Bot Arena",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "6 adaptive AI rivals",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${profile.botElo}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ELO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.emeraldDeep
                                )
                            }
                        }
                    }
                }
            }

            // Quick Arcade grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Quick Arcade")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArcadeBentoTile(
                            title = "True / False",
                            subtitle = "Spot sneaky decoys",
                            metaText = if (bestTf > 0) "BEST $bestTf" else "3 LIVES",
                            icon = Icons.Rounded.CheckCircle,
                            iconTint = palette.successDeep,
                            iconBg = palette.successSoft,
                            motifGlyph = "✓×",
                            testTag = "game_card_true_false",
                            onClick = {
                                SoundEffectEngine.playTap()
                                onLaunchTrueFalse(selectedDifficulty)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeBentoTile(
                            title = "Target Matrix",
                            subtitle = "3×3 pair scanner",
                            metaText = if (bestMatrix > 0) "BEST $bestMatrix" else "60S GRID",
                            icon = Icons.Rounded.GridView,
                            iconTint = palette.amberDeep,
                            iconBg = palette.amberSoft,
                            motifGlyph = "3×3",
                            testTag = "game_card_target_matrix",
                            onClick = {
                                SoundEffectEngine.playTap()
                                onLaunchTargetMatrix(selectedDifficulty)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Operator Rush wide tile
                    CleanCard(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onLaunchOperatorRush(selectedDifficulty)
                        },
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_card_operator_rush")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(palette.subtleSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Calculate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Operator Rush",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontSize = 17.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Pick +, −, ×, ÷ at top speed · ${if (bestOp > 0) "Best $bestOp" else "60s rush"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "+−×÷",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.emeraldDeep
                            )
                        }
                    }

                    // Target 24 puzzle card
                    val scheme = MaterialTheme.colorScheme
                    val card = lerp(scheme.surface.copy(alpha = 1f), palette.amber.copy(alpha = 1f),
                        if (palette.isDark) .12f else .09f)
                    val badge = palette.amber.copy(alpha = 1f)
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onLaunchTarget24(selectedDifficulty)
                        },
                        color = card,
                        shape = RoundedCornerShape(26.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, badge.copy(alpha = .44f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_card_target_24")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(badge),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Extension,
                                        contentDescription = null,
                                        tint = badge.readableInk(palette.onAmber),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Target 24",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontSize = 17.sp
                                        ),
                                        color = card.readableInk(scheme.onSurface)
                                    )
                                    Text(
                                        text = "Use all four numbers to make 24",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = card.readableInk(scheme.onSurfaceVariant),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = badge
                            ) {
                                Text(
                                    text = "= 24",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = badge.readableInk(palette.onAmber),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Skill labs
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Skill Labs")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArcadeBentoTile(
                            title = "Exam MCQ",
                            subtitle = "Unit digit & approx",
                            metaText = "60S BLITZ",
                            icon = Icons.Rounded.Bolt,
                            iconTint = palette.amberDeep,
                            iconBg = palette.amberSoft,
                            motifGlyph = "≈%",
                            testTag = "game_card_exam_elimination",
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenExamElimination()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeBentoTile(
                            title = "Flash & Audio",
                            subtitle = "Anzan & eyes-free",
                            metaText = "MEMORY LAB",
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            iconTint = palette.skyDeep,
                            iconBg = palette.skySoft,
                            motifGlyph = "⚡",
                            testTag = "game_card_working_memory",
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenWorkingMemory()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. TWO-TONE SPLIT-SCREEN 2P PARTY CARD
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Local 2-Player")
                    CleanCard(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onLaunchSplitDuel()
                        },
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_card_split_duel")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                // Visual P1 / P2 split badge
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .height(46.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(26.dp)
                                            .fillMaxSize()
                                            .background(palette.emerald),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "1",
                                            color = palette.onAccent,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(26.dp)
                                            .fillMaxSize()
                                            .background(palette.amber),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "2",
                                            color = palette.onAmber,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Split-Screen Duel",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontSize = 17.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "1v1 face-to-face on one screen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 5. TELEMETRY SUMMARY STRIP
            item {
                val totalArcadeRuns = remember(modeRecords) {
                    modeRecords.entries
                        .filter { (mode, _) -> mode.startsWith("ARCADE_") || mode == GameMode.BOT_DUEL.name }
                        .sumOf { it.value.runCount }
                }
                val topArcadeScore = maxOf(bestDrop, bestTf, bestMatrix, bestOp)
                CleanCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArcadeFooterStat("RUNS", "$totalArcadeRuns", Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(30.dp)
                                .background(palette.border.copy(alpha = 0.55f))
                        )
                        ArcadeFooterStat("TOP SCORE", if (topArcadeScore > 0) "$topArcadeScore" else "—", Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(30.dp)
                                .background(palette.border.copy(alpha = 0.55f))
                        )
                        ArcadeFooterStat("ARENA ELO", "${profile.botElo}", Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArcadeFooterStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ArcadeBentoTile(
    title: String,
    subtitle: String,
    metaText: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    motifGlyph: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CleanCard(
        onClick = onClick,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.testTag(testTag)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = motifGlyph,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                modifier = Modifier.align(Alignment.TopEnd)
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = BricolageFontFamily,
                            fontSize = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = metaText,
                    color = iconTint,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LiveAnimatedDropThumbnail(
    emerald: Color,
    amber: Color,
    sky: Color,
    modifier: Modifier = Modifier
) {
    val isStarted = rememberIsLifecycleStarted()
    val fallState: androidx.compose.runtime.State<Float> = if (isStarted) {
        val inf = rememberInfiniteTransition(label = "drop_thumb")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "drop_fall"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.2f) }
    }

    val palette = LocalNumSparkPalette.current
    val laneLine = Color.White.copy(alpha = 0.10f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = palette.heroSurfaceElevated,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(9.dp)) {
            val fall = fallState.value
            val w = size.width
            val h = size.height
            val colW = w / 3f
            drawLine(laneLine, Offset(colW, 0f), Offset(colW, h * 0.88f), 1.5f)
            drawLine(laneLine, Offset(colW * 2f, 0f), Offset(colW * 2f, h * 0.88f), 1.5f)

            val y1 = ((fall + 0.05f) % 1f) * h * 0.68f
            val y2 = ((fall + 0.42f) % 1f) * h * 0.68f
            val y3 = ((fall + 0.72f) % 1f) * h * 0.68f

            drawRoundRect(sky, Offset(2f, y1), Size(colW - 4f, h * 0.20f), CornerRadius(6f, 6f))
            drawRoundRect(emerald, Offset(colW + 2f, y2), Size(colW - 4f, h * 0.20f), CornerRadius(6f, 6f))
            drawRoundRect(amber, Offset(colW * 2f + 2f, y3), Size(colW - 4f, h * 0.20f), CornerRadius(6f, 6f))
            drawLine(palette.coral, Offset(0f, h * 0.90f), Offset(w, h * 0.90f), 3.2f)
        }
    }
}

@Composable
internal fun CaptureTargetCard() {
    val palette = LocalNumSparkPalette.current
    val selectedDifficulty = Difficulty.EASY
    val onLaunchTarget24: (Difficulty) -> Unit = {}
                    // Target 24 puzzle card
                    val scheme = MaterialTheme.colorScheme
                    val card = lerp(scheme.surface.copy(alpha = 1f), palette.amber.copy(alpha = 1f),
                        if (palette.isDark) .12f else .09f)
                    val badge = palette.amber.copy(alpha = 1f)
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onLaunchTarget24(selectedDifficulty)
                        },
                        color = card,
                        shape = RoundedCornerShape(26.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, badge.copy(alpha = .44f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_card_target_24")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(badge),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Extension,
                                        contentDescription = null,
                                        tint = badge.readableInk(palette.onAmber),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Target 24",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = BricolageFontFamily,
                                            fontSize = 17.sp
                                        ),
                                        color = card.readableInk(scheme.onSurface)
                                    )
                                    Text(
                                        text = "Use all four numbers to make 24",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = card.readableInk(scheme.onSurfaceVariant),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = badge
                            ) {
                                Text(
                                    text = "= 24",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = badge.readableInk(palette.onAmber),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
}
