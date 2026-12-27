package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.GameCatalog
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.LocalBatterySaver
import com.example.ui.components.MascotAvatar2D

private val gold = Color(0xFFFFD981)
private val ink = Color(0xFF17152B)

@Composable
internal fun BondGiftRow(id: String, gift: BondGift, level: Int, claims: BondClaims) {
    val claimed = claims.unlocked(id, level, gift.level)
    val ready = !claimed && gift.level <= level
    val tag = "bond_reward_" + gift.level
    var celebrate by rememberSaveable(claims.key, id, gift.level) { mutableStateOf(false) }
    if (celebrate && claimed) ClaimedGift(id, gift) { celebrate = false }
    fun collect() {
        if (ready && claims.claim(id, level, gift.level)) celebrate = true
    }
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 8.dp).testTag(tag + "_row"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(12.dp),
            color = if (level >= gift.level) colors.primaryContainer else colors.surfaceVariant) {
            Box(Modifier.sizeIn(minWidth = 32.dp, minHeight = 32.dp), contentAlignment = Alignment.Center) {
                Text(gift.level.toString(), style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.semantics { contentDescription = "Level ${gift.level}" })
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(gift.title, style = MaterialTheme.typography.titleMedium)
            Text(when {
                ready && gift.hasPreview -> "Tap image to claim"
                ready -> "Companion title"
                !claimed -> "Locked · Lv ${gift.level}"
                gift.level == 1 -> "Starter title"
                else -> "✓ Claimed"
            }, style = MaterialTheme.typography.bodySmall, color = when {
                ready -> colors.primary
                claimed -> if (colors.surface.luminance() > .5f) Color(0xFF167054) else Color(0xFF87DBBC)
                else -> colors.onSurfaceVariant
            }, modifier = Modifier.testTag(tag))
        }
        if (gift.hasPreview) {
            val ring = gift.level == RING_LEVEL
            val shape = if (ring) CircleShape else RoundedCornerShape(12.dp)
            val action = if (ready) Modifier.clickable(role = Role.Button,
                onClickLabel = "Claim ${gift.title}", onClick = ::collect) else Modifier
            Box {
                Box(Modifier.size(if (ring) 54.dp else 82.dp, if (ring) 54.dp else 48.dp)
                    .clip(shape).then(if (ready) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                    .testTag(tag + "_image").then(action)) {
                    GiftIllustration(id, gift, false)
                }
                if (ready) GiftDot(Modifier.align(Alignment.TopEnd))
            }
        } else if (ready) {
            Button(onClick = ::collect, modifier = Modifier.testTag(tag + "_claim")
                .semantics { contentDescription = "Claim ${gift.title}" },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) { Text("Claim") }
        }
    }
}

private val BondGift.hasPreview get() = level == RING_LEVEL || level == LANDSCAPE_LEVEL

// Still thumbnails reuse the actual companion artwork. Only the opened gift moves.
@Composable
private fun GiftIllustration(id: String, gift: BondGift, expanded: Boolean) {
    val sky = skyFor(id)
    val motion = expanded && !LocalBatterySaver.current
    val phase = remember(id, gift.level) { Animatable(.88f) }
    LaunchedEffect(motion) {
        if (motion) phase.animateTo(1.88f, tween(2600))
    }
    val landscape = gift.level == LANDSCAPE_LEVEL
    Box(Modifier.fillMaxWidth().heightIn(min = if (expanded) 166.dp else 48.dp)
        .background(Brush.radialGradient(listOf(sky.glow.copy(alpha = .65f), sky.top)))
        .semantics { contentDescription = "${GameCatalog.getMascotById(id).name} · ${gift.title}" },
        contentAlignment = Alignment.Center) {
        if (landscape) {
            Box(Modifier.fillMaxWidth().height(if (expanded) 172.dp else 48.dp), contentAlignment = Alignment.BottomCenter) {
                CompanionLandscape(id, phase.asState(), banner = true, blend = expanded)
            }
        } else {
            Canvas(Modifier.matchParentSize()) {
                for (i in 1..18) {
                    val p = Offset(size.width * ((i * 47) % 101) / 101f, size.height * ((i * 31) % 97) / 97f)
                    val r = if (i % 3 == 0) 3.dp.toPx() else 1.dp.toPx()
                    val c = sky.light.copy(alpha = .78f)
                    drawLine(c, p - Offset(r, 0f), p + Offset(r, 0f), 1.dp.toPx())
                    drawLine(c, p - Offset(0f, r), p + Offset(0f, r), 1.dp.toPx())
                }
            }
            val mascot = GameCatalog.getMascotById(id)
            val size = if (expanded) 132.dp else 54.dp
            Box(Modifier.size(size).signatureRing(id, Color(mascot.accentHex), phase.asState()),
                contentAlignment = Alignment.Center) {
                MascotAvatar2D(mascotId = id, size = size * .86f, animated = motion)
            }
        }
    }
}

@Composable
private fun ClaimedGift(id: String, gift: BondGift, close: () -> Unit) {
    val motion = !LocalBatterySaver.current
    val scale = remember { Animatable(if (motion) .86f else 1f) }
    LaunchedEffect(motion) {
        if (motion) scale.animateTo(1f, tween(260)) else scale.snapTo(1f)
    }
    Dialog(onDismissRequest = close) {
        Surface(modifier = Modifier.fillMaxWidth().graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }.testTag("gift_claimed"), shape = RoundedCornerShape(26.dp),
            color = ink, border = BorderStroke(2.dp, gold)) {
            Box {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Gift claimed!", style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = gold, modifier = Modifier.padding(18.dp))
                    if (gift.hasPreview) GiftIllustration(id, gift, true)
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(GameCatalog.getMascotById(id).name + " · Bond Lv " + gift.level,
                            color = gold, style = MaterialTheme.typography.labelLarge)
                        Text(gift.title, color = Color.White, style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center, modifier = Modifier.testTag("claimed_gift_name"))
                        Text(when (gift.level) {
                            RING_LEVEL -> "Your signature ring is ready. Equip this companion to see it on Home."
                            LANDSCAPE_LEVEL -> "This landscape appears on Home and Studio when this companion is equipped."
                            else -> "Select this title in the companion profile to display it under their name."
                        }, color = Color(0xFFD7D6EA), style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center)
                        Button(onClick = close, modifier = Modifier.fillMaxWidth().testTag("gift_continue"),
                            colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = ink)) {
                            Text("Continue", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (motion) ConfettiBurstOverlay(gift.level, Modifier.matchParentSize())
            }
        }
    }
}
