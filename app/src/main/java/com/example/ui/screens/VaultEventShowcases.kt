package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.model.MascotDefinition
import com.example.ui.components.ChunkyButton
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette

@Composable
internal fun ActiveTag(modifier: Modifier = Modifier) {
    val palette = LocalNumSparkPalette.current
    Surface(
        shape = RoundedCornerShape(50),
        color = palette.emeraldSoft,
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = palette.emeraldDeep,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "Active",
                color = palette.emeraldDeep,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
internal fun LimitedFrostShowcaseCard(
    mascot: MascotDefinition,
    unlocked: Boolean,
    equipped: Boolean,
    daysLeft: Int,
    sparkCoins: Int,
    hapticsEnabled: Boolean,
    onBuyOrEquip: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var previewTrickNonce by remember { mutableIntStateOf(0) }
    val canAfford = sparkCoins >= mascot.costCoins

    val borderColor = when {
        equipped -> Color(0xFF67E8F9)
        unlocked -> Color(0xFF38BDF8).copy(alpha = 0.72f)
        else -> Color(0xFF7DD3FC).copy(alpha = 0.58f)
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF07162A),
        border = BorderStroke(if (equipped) 1.6.dp else 1.1.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("limited_showcase_${mascot.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val bgGradient = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF071529),
                            Color(0xFF0D2745),
                            Color(0xFF14385A)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                    val auroraGlow = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.28f),
                            Color(0xFF2DD4BF).copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.54f),
                        radius = size.width * 0.56f
                    )
                    val topRightShimmer = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFA5F3FC).copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.14f),
                        radius = size.width * 0.42f
                    )
                    onDrawBehind {
                        drawRect(brush = bgGradient)
                        drawRect(brush = auroraGlow)
                        drawRect(brush = topRightShimmer)
                    }
                }
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF0E3456),
                        border = BorderStroke(0.8.dp, Color(0xFF67E8F9).copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFF67E8F9),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (unlocked) "LIMITED · OWNED FOREVER" else "LIMITED · ${daysLeft}D LEFT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = Color(0xFFE0F2FE),
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF0F3C4C),
                        border = BorderStroke(0.8.dp, Color(0xFF2DD4BF).copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = mascot.perkLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFF5EEAD4),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF081B33))
                                .drawWithCache {
                                    val halo = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF67E8F9).copy(alpha = 0.34f),
                                            Color(0xFF38BDF8).copy(alpha = 0.10f),
                                            Color.Transparent
                                        )
                                    )
                                    onDrawBehind {
                                        drawCircle(brush = halo)
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    previewTrickNonce++
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    SoundEffectEngine.playMascotJoy(previewTrickNonce, mascot.id)
                                }
                                .testTag("limited_preview_tap_${mascot.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            MascotAvatar2D(
                                mascotId = mascot.id,
                                mood = PipMood.IDLE,
                                hatId = "hat_frost_tiara",
                                colorId = "color_default",
                                fxId = "fx_frost_blizzard",
                                size = 108.dp,
                                animated = true,
                                trickNonce = previewTrickNonce
                            )
                        }
                        Text(
                            text = "Tap to cast",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7DD3FC).copy(alpha = 0.85f)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = mascot.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = mascot.speciesLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = Color(0xFF67E8F9),
                            maxLines = 1
                        )
                        Text(
                            text = if (unlocked) {
                                "Yours forever · Aurora Night UI included in Studio → Themes + Prism Glass UI, prism crowns & aurora gowns."
                            } else {
                                "30-day event · Keep forever + Aurora Night UI theme included on unlock!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFBAE6FD).copy(alpha = 0.88f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(2.dp))

                        when {
                            equipped -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF0E475B),
                                    border = BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF67E8F9),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Active Companion",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                            unlocked -> {
                                ChunkyButton(
                                    text = "Select ${mascot.name}",
                                    containerColor = Color(0xFF38BDF8),
                                    contentColor = Color(0xFF041426),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "equip_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            else -> {
                                ChunkyButton(
                                    text = "Unlock · 6,000c",
                                    containerColor = if (canAfford) Color(0xFF67E8F9) else Color(0xFF173654),
                                    contentColor = if (canAfford) Color(0xFF041629) else Color(0xFFBAE6FD),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "buy_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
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
internal fun LimitedSunLanternShowcaseCard(
    mascot: MascotDefinition,
    unlocked: Boolean,
    equipped: Boolean,
    daysLeft: Int,
    sparkCoins: Int,
    hapticsEnabled: Boolean,
    onOpenBannerPreview: () -> Unit,
    onBuyOrEquip: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var previewTrickNonce by remember { mutableIntStateOf(0) }
    val canAfford = sparkCoins >= mascot.costCoins
    val formattedCost = remember(mascot.costCoins) { "%,d".format(mascot.costCoins) }

    val badgeLabel = when {
        unlocked -> "LIMITED · OWNED FOREVER"
        com.example.data.model.GameCatalog.AURELIA_ENFORCE_SCHEDULE_DATES -> "LIMITED · ${daysLeft}D LEFT"
        else -> "LIMITED · ${com.example.data.model.GameCatalog.AURELIA_EVENT_DATE_LABEL}"
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF1F1135),
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.linearGradient(
                listOf(Color(0xFFFDE68A), Color(0xFFC084FC), Color(0xFFF59E0B))
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("limited_showcase_${mascot.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF1A0E2E), Color(0xFF2D164D), Color(0xFF3A1D42))
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFF59E0B).copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.65f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFDE047),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = Color(0xFFFFFBEB),
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onOpenBannerPreview()
                        },
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFA855F7).copy(alpha = 0.30f),
                        border = BorderStroke(0.8.dp, Color(0xFFFDE68A).copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("preview_banner_${mascot.id}")
                    ) {
                        Text(
                            text = "View Banner",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFFFFFBEB),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFF59E0B).copy(alpha = 0.28f),
                                            Color(0xFF6D28D9).copy(alpha = 0.24f),
                                            Color(0xFF140A24)
                                        )
                                    )
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    previewTrickNonce++
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    SoundEffectEngine.playMascotJoy(previewTrickNonce, mascot.id)
                                }
                                .testTag("limited_preview_tap_${mascot.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            MascotAvatar2D(
                                mascotId = mascot.id,
                                mood = PipMood.IDLE,
                                hatId = "hat_sun_diadem",
                                colorId = "color_default",
                                fxId = "fx_sky_lanterns",
                                size = 108.dp,
                                animated = true,
                                trickNonce = previewTrickNonce
                            )
                        }
                        Text(
                            text = "Tap to dance",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A).copy(alpha = 0.88f)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = mascot.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = "${mascot.speciesLabel} · ${mascot.perkLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp
                            ),
                            color = Color(0xFFFCD34D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (unlocked) {
                                "Yours forever · Unlock her 2 exclusive UI Themes in Studio → Themes + solstice crowns & blossom gowns."
                            } else {
                                "Limited banner · Keep forever + 2 exclusive Full-App UI Themes in Studio!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF3E8FF).copy(alpha = 0.90f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(2.dp))

                        when {
                            equipped -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF4C1D95),
                                    border = BorderStroke(1.dp, Color(0xFFFCD34D).copy(alpha = 0.78f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE047),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Active Companion",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                            unlocked -> {
                                ChunkyButton(
                                    text = "Select ${mascot.name}",
                                    containerColor = Color(0xFFFBBF24),
                                    contentColor = Color(0xFF2E1065),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "equip_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            else -> {
                                ChunkyButton(
                                    text = "Unlock · ${formattedCost}c",
                                    containerColor = if (canAfford) Color(0xFFFBBF24) else Color(0xFF341B59),
                                    contentColor = if (canAfford) Color(0xFF2E1065) else Color(0xFFFDE68A),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "buy_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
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
internal fun CinderellaShowcaseCard(
    mascot: MascotDefinition,
    unlocked: Boolean,
    equipped: Boolean,
    sparkCoins: Int,
    hapticsEnabled: Boolean,
    onBuyOrEquip: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var previewTrickNonce by remember { mutableIntStateOf(0) }
    val canAfford = sparkCoins >= mascot.costCoins

    val borderColor = when {
        equipped -> Color(0xFFFDE68A)
        unlocked -> Color(0xFF60A5FA).copy(alpha = 0.78f)
        else -> Color(0xFFFBBF24).copy(alpha = 0.56f)
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF061026),
        border = BorderStroke(if (equipped) 1.6.dp else 1.1.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cinderella_showcase_${mascot.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val bgGradient = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF060F26),
                            Color(0xFF0D214F),
                            Color(0xFF17316B)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                    val ballroomGlow = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF60A5FA).copy(alpha = 0.28f),
                            Color(0xFFFBBF24).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.54f),
                        radius = size.width * 0.58f
                    )
                    val chandelierShimmer = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFDE68A).copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.90f, size.height * 0.14f),
                        radius = size.width * 0.44f
                    )
                    onDrawBehind {
                        drawRect(brush = bgGradient)
                        drawRect(brush = ballroomGlow)
                        drawRect(brush = chandelierShimmer)
                    }
                }
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF132652),
                        border = BorderStroke(0.8.dp, Color(0xFFFDE68A).copy(alpha = 0.62f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "STARLIGHT COSMOS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = Color(0xFFFFFBEB),
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF15315E),
                        border = BorderStroke(0.8.dp, Color(0xFF60A5FA).copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = mascot.perkLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFFBAE6FD),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0A1636))
                                .drawWithCache {
                                    val halo = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFDE68A).copy(alpha = 0.28f),
                                            Color(0xFF60A5FA).copy(alpha = 0.16f),
                                            Color.Transparent
                                        )
                                    )
                                    onDrawBehind {
                                        drawCircle(brush = halo)
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    previewTrickNonce++
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    SoundEffectEngine.playMascotJoy(previewTrickNonce, mascot.id)
                                }
                                .testTag("cinderella_preview_tap_${mascot.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            MascotAvatar2D(
                                mascotId = mascot.id,
                                mood = PipMood.IDLE,
                                hatId = "hat_glass_tiara",
                                colorId = "color_default",
                                fxId = "fx_fairy_godmother",
                                size = 108.dp,
                                animated = true,
                                trickNonce = previewTrickNonce
                            )
                        }
                        Text(
                            text = "Tap to starcast",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A).copy(alpha = 0.88f)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = mascot.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = mascot.speciesLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = Color(0xFFFDE68A),
                            maxLines = 1
                        )
                        Text(
                            text = if (unlocked) {
                                "Yours forever · Unlock her 2 exclusive UI Themes in Studio → Themes + lunar tiaras & starlight gowns."
                            } else {
                                "Limited event · Keep forever + 2 exclusive Full-App UI Themes in Studio!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFDBEAFE).copy(alpha = 0.90f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(2.dp))

                        when {
                            equipped -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF173566),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.78f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Active Companion",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                            unlocked -> {
                                ChunkyButton(
                                    text = "Select ${mascot.name}",
                                    containerColor = Color(0xFF60A5FA),
                                    contentColor = Color(0xFF041226),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "equip_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            else -> {
                                ChunkyButton(
                                    text = "Unlock · 5,500c",
                                    containerColor = if (canAfford) Color(0xFFFDE68A) else Color(0xFF172C57),
                                    contentColor = if (canAfford) Color(0xFF221703) else Color(0xFFBAE6FD),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "buy_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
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
internal fun WukongShowcaseCard(
    mascot: MascotDefinition,
    unlocked: Boolean,
    equipped: Boolean,
    sparkCoins: Int,
    hapticsEnabled: Boolean,
    onBuyOrEquip: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var previewTrickNonce by remember { mutableIntStateOf(0) }
    val canAfford = sparkCoins >= mascot.costCoins
    val borderColor = when {
        equipped -> Color(0xFFFBBF24)
        unlocked -> Color(0xFFF59E0B).copy(alpha = 0.72f)
        else -> Color(0xFFFB7185).copy(alpha = 0.65f)
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF1A0A0E),
        border = BorderStroke(if (equipped) 1.6.dp else 1.1.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wukong_showcase_${mascot.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val bgGradient = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF16080B),
                            Color(0xFF330F17),
                            Color(0xFF4C151F)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                    val imperialAura = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFBBF24).copy(alpha = 0.30f),
                            Color(0xFFEF4444).copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.54f),
                        radius = size.width * 0.58f
                    )
                    val templeGoldShimmer = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFDE68A).copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.90f, size.height * 0.14f),
                        radius = size.width * 0.44f
                    )
                    onDrawBehind {
                        drawRect(brush = bgGradient)
                        drawRect(brush = imperialAura)
                        drawRect(brush = templeGoldShimmer)
                    }
                }
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF3B1219),
                        border = BorderStroke(0.8.dp, Color(0xFFFBBF24).copy(alpha = 0.72f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "HAVOC IN HEAVEN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = Color(0xFFFEF3C7),
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF45161F),
                        border = BorderStroke(0.8.dp, Color(0xFFFB7185).copy(alpha = 0.58f))
                    ) {
                        Text(
                            text = mascot.perkLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFFFDE68A),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF230B10))
                                .drawWithCache {
                                    val halo = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFBBF24).copy(alpha = 0.34f),
                                            Color(0xFFDC2626).copy(alpha = 0.18f),
                                            Color.Transparent
                                        )
                                    )
                                    onDrawBehind {
                                        drawCircle(brush = halo)
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    previewTrickNonce++
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    SoundEffectEngine.playMascotJoy(previewTrickNonce, mascot.id)
                                }
                                .testTag("wukong_preview_tap_${mascot.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            MascotAvatar2D(
                                mascotId = mascot.id,
                                mood = PipMood.IDLE,
                                hatId = "hat_phoenix_crown",
                                colorId = "color_default",
                                fxId = "fx_ruyi_orbit",
                                size = 108.dp,
                                animated = true,
                                trickNonce = previewTrickNonce
                            )
                        }
                        Text(
                            text = "Tap to spin staff",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A).copy(alpha = 0.90f)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = mascot.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = mascot.speciesLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = Color(0xFFFBBF24),
                            maxLines = 1
                        )
                        Text(
                            text = if (unlocked) {
                                "Yours forever · Unlock his 2 Journey to the West UI Themes in Studio → Themes + Phoenix Crown & Ruyi Aura."
                            } else {
                                "Limited legend · Keep forever + 2 exclusive Full-App UI Themes in Studio!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFEE2E2).copy(alpha = 0.90f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(2.dp))

                        when {
                            equipped -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF47151F),
                                    border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.82f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFFFBBF24),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Active Companion",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                            unlocked -> {
                                ChunkyButton(
                                    text = "Select ${mascot.name}",
                                    containerColor = Color(0xFFF59E0B),
                                    contentColor = Color(0xFF1F0A06),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "equip_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            else -> {
                                ChunkyButton(
                                    text = "Unlock · 5,500c",
                                    containerColor = if (canAfford) Color(0xFFFBBF24) else Color(0xFF3E141C),
                                    contentColor = if (canAfford) Color(0xFF210B05) else Color(0xFFFDE68A),
                                    height = 40.dp,
                                    onClick = onBuyOrEquip,
                                    testTag = "buy_${mascot.id}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

