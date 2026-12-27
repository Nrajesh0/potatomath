package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cloud.GiftInbox
import com.example.cloud.InboxGift
import com.example.ui.components.ChunkyButton
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import java.text.DateFormat
import java.util.Date

@Composable
internal fun GiftBanner(count: Int, open: () -> Unit) {
    val palette = LocalNumSparkPalette.current
    ObsidianHeroCard(
        modifier = Modifier.fillMaxWidth().testTag("gift_banner"),
        glowColor = palette.amber, cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp),
        animateStoryArt = false, onClick = open
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Parcel(Modifier.size(46.dp))
            Column(Modifier.weight(1f)) {
                Text(when (count) {
                    0 -> "A gift just arrived!"
                    1 -> "1 gift ready to claim"
                    else -> "$count gifts ready to claim"
                }, color = palette.heroInk, fontFamily = NunitoFontFamily, fontWeight = FontWeight.ExtraBold)
                Text("Open Gift Inbox", color = palette.heroMutedInk, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = palette.heroInk)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GiftInboxSheet(
    inbox: GiftInbox,
    gifts: List<InboxGift>,
    account: String,
    availability: String?,
    onRefresh: () -> Unit,
    onClaim: (InboxGift) -> Unit,
    onDismiss: () -> Unit
) {
    val ready = gifts.count { it.claimable }
    val collected = gifts.count { it.status == "claimed" }
    var readyOnly by remember(account) { mutableStateOf(false) }
    val filtered = readyOnly && ready > 0
    LaunchedEffect(ready, inbox.notice) {
        if (ready == 0 || inbox.notice != null) readyOnly = false
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Gift Inbox", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                    fontFamily = NunitoFontFamily, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = onRefresh, enabled = !inbox.loading && availability == null) {
                    Icon(Icons.Rounded.Refresh, "Refresh gifts")
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close inbox") }
            }
            Text(account, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (gifts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !filtered, onClick = { readyOnly = false },
                        label = { Text("All (${gifts.size})") })
                    FilterChip(selected = filtered, enabled = ready > 0, onClick = { readyOnly = true },
                        label = { Text("Ready ($ready)") },
                        leadingIcon = { Icon(Icons.Rounded.CardGiftcard, null, Modifier.size(18.dp)) })
                }
                if (!filtered && collected > 0) Text("$collected collected",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            if (inbox.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            val info = availability ?: inbox.error ?: inbox.notice ?: when {
                inbox.claiming != null -> "Confirming your gift…"
                inbox.loading -> "Checking for gifts…"
                else -> null
            }
            if (info != null) {
                Text(info, Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (inbox.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
            if (gifts.isEmpty() && !inbox.loading && info == null) {
                Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Parcel(Modifier.size(92.dp))
                    Text("No gifts right now", Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold)
                    Text("Check back for new rewards.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                items(if (filtered) gifts.filter { it.claimable } else gifts, key = { it.id }) { gift ->
                    GiftCard(gift, enabled = !inbox.loading && availability == null && inbox.error == null,
                        claiming = inbox.claiming == gift.id, onClaim = { onClaim(gift) })
                }
            }
        }
    }
}

@Composable
private fun GiftCard(gift: InboxGift, enabled: Boolean, claiming: Boolean, onClaim: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val received = gift.status == "claimed"
    // Only celebrate a confirmed transition on this card, never a historical receipt.
    val progress = remember(gift.id) { Animatable(if (received) 1f else 0f) }
    var pending by remember(gift.id) { mutableStateOf(false) }
    LaunchedEffect(claiming, received, enabled) {
        if (claiming) pending = true
        if (received) {
            if (pending) {
                pending = false
                progress.animateTo(1f, tween(1100, easing = LinearEasing))
            } else progress.snapTo(1f)
        } else if (!claiming && enabled) pending = false
    }
    Surface(shape = RoundedCornerShape(26.dp), color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.fillMaxWidth().background(Brush.linearGradient(
                if (received) listOf(Color(0xFF103B40), Color(0xFF205753))
                else listOf(Color(0xFF211C4D), Color(0xFF503794))
            )).padding(horizontal = 14.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (received && progress.value == 1f) {
                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(36.dp), tint = Color(0xFF9DF9CF))
                } else Parcel(Modifier.size(68.dp)) { progress.value }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(if (received) "COLLECTED" else if (gift.claimable) "READY TO CLAIM" else "GIFT", color = Color(0xFFFFE5A5),
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(gift.title, fontFamily = NunitoFontFamily, fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
            }
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (gift.message.isNotBlank()) Text(gift.message, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.graphicsLayer {
                    val t = ((progress.value - .22f) / .62f).coerceIn(0f, 1f)
                    val bounce = sin(t * Math.PI).toFloat()
                    translationY = -8.dp.toPx() * bounce
                    scaleX = 1f + .04f * bounce
                    scaleY = scaleX
                }) {
                    if (gift.coins > 0) RewardTile(gift.coins, if (gift.coins == 1) "coin" else "coins", true)
                    if (gift.gems > 0) RewardTile(gift.gems, if (gift.gems == 1) "gem" else "gems", false)
                }
                if (gift.itemId.isNotEmpty()) Text(gift.itemName, fontWeight = FontWeight.Bold)
                Text(when {
                    received && gift.automatic -> "Added automatically"
                    received -> "Claimed"
                    gift.status == "owned" -> "Already in your collection"
                    gift.status == "blocked" -> "Check your wallet and sync to receive this gift."
                    else -> "Ends " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                        .format(Date(gift.expiresAt))
                }, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                if (gift.claimable) ChunkyButton(text = if (claiming) "Claiming…" else "Claim gift",
                    onClick = { pending = true; onClaim() }, enabled = enabled && !claiming,
                    testTag = "claim_${gift.id}", modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RowScope.RewardTile(amount: Number, unit: String, gold: Boolean) {
    Surface(Modifier.weight(1f), shape = RoundedCornerShape(16.dp),
        color = if (gold) Color(0xFFFFEDBE) else Color(0xFFE5DFFF),
        contentColor = if (gold) Color(0xFF62400B) else Color(0xFF392777)) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(java.text.NumberFormat.getIntegerInstance().format(amount), style = MaterialTheme.typography.titleLarge,
                fontFamily = NunitoFontFamily, fontWeight = FontWeight.ExtraBold)
            Text(unit, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Parcel(modifier: Modifier, fraction: () -> Float = { 0f }) {
    Canvas(modifier) {
        val u = size.minDimension / 100f
        val t = fraction()
        val lift = ((t - .14f) * 4f).coerceIn(0f, 1f)
        val burst = ((t - .21f) / .79f).coerceIn(0f, 1f)
        val gold = Color(0xFFFFD36A)
        val coral = Color(0xFFFF667E)
        fun box(x: Float, y: Float, w: Float, h: Float, color: Color) =
            drawRoundRect(color, Offset(x*u,y*u), Size(w*u,h*u), CornerRadius(4*u))
        drawCircle(gold.copy(alpha = .13f), 42*u)
        repeat(14) { i ->
            val angle = 2 * Math.PI * i / 14
            val radius = 23 + 24 * burst
            val point = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius*u)
            val alpha = if (i % 3 == 0) .85f else sin(Math.PI * burst).toFloat().coerceIn(0f,1f)
            rotate(45f + burst * 135f, point) {
                drawRect((if (i%2==0) gold else Color.White).copy(alpha = alpha),
                    point - Offset(2*u,2*u), Size(4*u,4*u))
            }
        }
        box(23f,46f,54f,36f,Color(0xFFBF385F))
        box(23f,44f,50f,35f,coral)
        box(44f,45f,12f,37f,gold)
        rotate(-14f*lift + if (t < .14f) 5f*sin(t*90f) else 0f,center) {
            val y = 36f - 15f*lift
            box(18f,y,64f,14f,Color(0xFFFF93A0))
            box(43f,y,14f,14f,gold)
            for (x in listOf(41f,59f)) drawCircle(gold,8*u,Offset(x*u,(y-4)*u))
            drawCircle(Color(0xFFFFAD39),5*u,Offset(50*u,y*u))
        }
        if (lift > 0f) {
            val ink = Color.White.copy(alpha = lift)
            drawLine(ink,Offset(39*u,42*u),Offset(47*u,49*u),4*u)
            drawLine(ink,Offset(47*u,49*u),Offset(62*u,34*u),4*u)
        }
    }
}
