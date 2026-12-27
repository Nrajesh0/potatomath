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
internal fun BondGiftCard(id: String, gift: BondGift, level: Int, claims: BondClaims,
    prefix: String = "bond_reward_") {
    val claimed = claims.unlocked(id, level, gift.level)
    val ready = !claimed && gift.level <= level
    val tag = prefix + gift.level
    var celebrate by rememberSaveable(claims.key, id, gift.level) { mutableStateOf(false) }
    if (celebrate && claimed) ClaimedGift(id, gift) { celebrate = false }
    val shape = RoundedCornerShape(20.dp)
    val status = when {
        ready -> "Tap to claim"
        !claimed -> "Locked · Lv ${gift.level}"
        gift.level == 1 -> "✓ Starter title"
        else -> "✓ Claimed"
    }
    val action = if (!ready) Modifier else Modifier.clickable(
        role = Role.Button, onClickLabel = "Claim ${gift.title}"
    ) {
        if (claims.claim(id, level, gift.level)) celebrate = true
    }
    Column(Modifier.fillMaxWidth().clip(shape).background(ink)
        .border(if (ready) 2.dp else 1.dp, if (ready) gold else Color.White.copy(alpha = .18f), shape)
        .testTag(tag + "_card").then(action)) {
        GiftIllustration(id, gift, false)
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("BOND LV ${gift.level}", color = gold, style = MaterialTheme.typography.labelMedium)
            if (gift.level == RING_LEVEL || gift.level == LANDSCAPE_LEVEL)
                Text(gift.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(gift.detail, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD7D6EA))
            if (ready) {
                Row(Modifier.fillMaxWidth().background(gold, CircleShape).padding(10.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    GiftDot()
                    Spacer(Modifier.width(8.dp))
                    Text(status, color = ink, fontWeight = FontWeight.Bold, modifier = Modifier.testTag(tag))
                }
            } else Text(status, color = if (claimed) Color(0xFF8DEBC4) else Color(0xFFC9C7DD),
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag(tag))
        }
    }
}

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
    Box(Modifier.fillMaxWidth().heightIn(min = if (expanded) 166.dp else 118.dp)
        .background(Brush.radialGradient(listOf(sky.glow.copy(alpha = .65f), sky.top)))
        .semantics { contentDescription = "${GameCatalog.getMascotById(id).name} · ${gift.title}" },
        contentAlignment = Alignment.Center) {
        if (landscape) {
            Box(Modifier.fillMaxWidth().height(if (expanded) 172.dp else 132.dp), contentAlignment = Alignment.BottomCenter) {
                CompanionLandscape(id, phase.asState(), banner = true, blend = true)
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
            if (gift.level == RING_LEVEL) {
                val size = if (expanded) 132.dp else 92.dp
                Box(Modifier.size(size).signatureRing(id, Color(mascot.accentHex), phase.asState()),
                    contentAlignment = Alignment.Center) {
                    MascotAvatar2D(mascotId = id, size = size * .86f, animated = motion)
                }
            } else {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    MascotAvatar2D(mascotId = id, size = if (expanded) 96.dp else 62.dp, animated = motion)
                    Surface(shape = CircleShape, color = ink, border = BorderStroke(1.dp, gold)) {
                        Text(gift.title, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            color = gold, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                    }
                }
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
                    GiftIllustration(id, gift, true)
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(GameCatalog.getMascotById(id).name + " · Bond Lv " + gift.level,
                            color = gold, style = MaterialTheme.typography.labelLarge)
                        Text(gift.title, color = Color.White, style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center, modifier = Modifier.testTag("claimed_gift_name"))
                        Text(when (gift.level) {
                            RING_LEVEL -> "Your signature ring is ready. Equip this companion to see it on Home."
                            LANDSCAPE_LEVEL -> skyFor(id).title + " appears on Home and Studio when this companion is equipped."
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
