package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.BotOpponent
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.ui.components.ThemeAtmosphereBackdrop
import com.example.ui.components.BotAvatar2D
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.theme.AppThemeAtmosphere
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)

@Composable
fun BotArenaScreen(
    profile: UserProfileEntity,
    botRecord: com.example.data.local.ModeRecordSummary?,
    beatenBotNames: Set<String>,
    todayEpochDay: Long,
    onChallengeBot: (BotOpponent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val palette = LocalNumSparkPalette.current
    val wins = botRecord?.wonCount ?: 0
    val losses = ((botRecord?.runCount ?: 0) - wins).coerceAtLeast(0)
    val beatenTodayIds = if (profile.dailyBotWinsEpochDay == todayEpochDay && profile.dailyBotWinsIds.isNotBlank()) {
        profile.dailyBotWinsIds.split(",").toSet()
    } else emptySet()

    val rankTitle = when {
        profile.botElo >= 2200 -> "Apex Grandmaster"
        profile.botElo >= 1800 -> "Diamond Nova"
        profile.botElo >= 1450 -> "Gold Prism"
        profile.botElo >= 1150 -> "Silver Volt"
        else -> "Spark Challenger"
    }

    val botColors = listOf(
        palette.emerald,
        palette.sky,
        palette.indigo,
        palette.amber,
        palette.coral,
        palette.amberDeep
    )
    val botTextColors = listOf(
        palette.emeraldDeep,
        palette.skyDeep,
        palette.indigoDeep,
        palette.amberDeep,
        palette.coralDeep,
        palette.amberDeep
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        if (palette.atmosphere != AppThemeAtmosphere.NONE) {
            ThemeAtmosphereBackdrop(atmosphere = palette.atmosphere)
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bot_arena_back")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Games",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Bot Duel Arena",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "1v1 real-time offline speed duels",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Rank Card with Active Mascot
            item {
                CleanCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MascotAvatar2D(
                            mascotId = profile.equippedMascotId,
                            mood = PipMood.FOCUSED,
                            hatId = profile.equippedHatId,
                            colorId = profile.equippedColorId,
                            fxId = profile.equippedFxId,
                            size = 76.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.indigoSoft
                            ) {
                                Text(
                                    text = rankTitle,
                                    color = palette.indigoDeep,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${profile.botElo}",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ELO  ·  ${wins}W ${losses}L",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Ranked Opponents",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                )
            }

            itemsIndexed(GameCatalog.bots, key = { _, b -> b.id }) { idx, bot ->
                val accent = botColors[idx % botColors.size]
                val textAccent = botTextColors[idx % botTextColors.size]
                val beaten = beatenBotNames.contains(bot.name)
                val dailyClaimed = beatenTodayIds.contains(bot.id) || beatenTodayIds.size >= GameCatalog.BOT_DAILY_FIRST_WIN_CAP
                val repeatCoins = GameCatalog.botRepeatCoins(bot.rewardCoins)

                CleanCard(contentPadding = PaddingValues(15.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BotAvatar2D(
                                accentColor = accent,
                                variantIndex = idx,
                                size = 54.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = bot.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = accent.copy(alpha = if (palette.isDark) 0.22f else 0.13f)
                                    ) {
                                        Text(
                                            text = bot.playStyle.badge,
                                            color = if (palette.isDark) Color.White else textAccent,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = palette.subtleSurface
                                    ) {
                                        Text(
                                            text = "ELO ${bot.elo}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            ChunkyButton(
                                text = "Duel",
                                containerColor = palette.emerald,
                                lipColor = palette.accentLip,
                                contentColor = palette.onAccent,
                                height = 40.dp,
                                onClick = { onChallengeBot(bot) },
                                testTag = "challenge_bot_${bot.id}",
                                modifier = Modifier.width(78.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${bot.difficulty.label} · ${String.format(Locale.US, "~%.1fs/q", bot.avgSecondsPerQuestion)} · ${bot.durationSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (!dailyClaimed) {
                                    val suffix = if (beaten) " · Beaten" else ""
                                    "+${bot.rewardCoins} daily$suffix"
                                } else {
                                    val suffix = if (beaten) " · Beaten" else ""
                                    "+$repeatCoins repeat$suffix"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (!dailyClaimed) palette.amberDeep else MaterialTheme.colorScheme.onSurfaceVariant,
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
