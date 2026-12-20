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
import androidx.compose.runtime.Composable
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
            Icon(Icons.Rounded.CardGiftcard, null, Modifier.size(32.dp), tint = palette.amber)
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
            Text(account, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            if (inbox.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            val info = availability ?: inbox.error ?: inbox.notice
            if (info != null) {
                Text(info, Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (inbox.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
            if (gifts.isEmpty() && !inbox.loading && info == null) {
                Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.CardGiftcard, null, Modifier.size(50.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("No gifts right now", Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold)
                    Text("Check back for new rewards.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                items(gifts, key = { it.id }) { gift ->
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
    Surface(shape = RoundedCornerShape(22.dp),
        color = if (gift.claimable) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (gift.claimable) colors.onPrimaryContainer else colors.onSurface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (received) Icons.Rounded.CheckCircle else Icons.Rounded.CardGiftcard, null)
                Text(gift.title, fontFamily = NunitoFontFamily, fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge)
            }
            if (gift.message.isNotBlank()) Text(gift.message, style = MaterialTheme.typography.bodyMedium)
            val rewards = buildList {
                if (gift.coins > 0) add(if (gift.coins == 1) "1 coin" else "${gift.coins} coins")
                if (gift.gems > 0) add(if (gift.gems == 1) "1 gem" else "${gift.gems} gems")
                if (gift.itemId.isNotEmpty()) add(gift.itemName)
            }
            Surface(color = colors.surface, contentColor = colors.onSurface, shape = RoundedCornerShape(14.dp)) {
                Text(rewards.joinToString("   +   "), Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    fontWeight = FontWeight.Bold)
            }
            Text(when {
                received && gift.automatic -> "Added automatically"
                received -> "Claimed"
                gift.status == "owned" -> "Already in your collection"
                gift.status == "blocked" -> "Check your wallet and sync to receive this gift."
                else -> "Ends " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(Date(gift.expiresAt))
            }, style = MaterialTheme.typography.labelLarge)
            if (gift.claimable) ChunkyButton(text = if (claiming) "Claiming…" else "Claim gift",
                onClick = onClaim, enabled = enabled, testTag = "claim_${gift.id}", modifier = Modifier.fillMaxWidth())
        }
    }
}
