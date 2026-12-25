package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal const val RING_LEVEL = 3
internal const val LANDSCAPE_LEVEL = 10

internal data class BondGift(val level: Int, val title: String, val detail: String)

internal fun bondGifts(id: String): List<BondGift> = buildList {
    journalPages(id).forEachIndexed { index, chapter ->
        add(BondGift(chapter.level, chapter.keepsake, "Story ${index + 1} · Pin this keepsake to the profile"))
    }
    add(BondGift(RING_LEVEL, "Signature ring", "A custom portrait ring on Home and this profile"))
    add(BondGift(LANDSCAPE_LEVEL, "Living landscape", "An animated background for Home and Studio"))
}.sortedBy { it.level }

@Composable
internal fun BondRewardsDialog(id: String, name: String, xp: Int, close: () -> Unit) {
    val (level, progress) = com.example.data.model.GameCatalog.calculateMascotBond(xp)
    val gifts = bondGifts(id)
    val next = gifts.firstOrNull { it.level > level }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.testTag("bond_rewards"),
        title = { Text("Bond rewards · Lv $level") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (next == null) "All of ${name}’s rewards unlocked" else
                    "Next · ${next.title} in ${(next.level - 1) * 80 - xp.coerceAtLeast(0)} Bond XP",
                    style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text("Bond is shared. These rewards unlock automatically for $name. Levels between gifts build toward the next one.",
                    style = MaterialTheme.typography.bodySmall)
                gifts.forEach { gift ->
                    val earned = gift.level <= level
                    val scheme = MaterialTheme.colorScheme
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(if (earned) scheme.primary else scheme.surfaceVariant, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Text(gift.level.toString(), color = if (earned) scheme.onPrimary else scheme.onSurfaceVariant,
                                style = MaterialTheme.typography.titleSmall)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(gift.title, style = MaterialTheme.typography.titleMedium)
                            Text(gift.detail, style = MaterialTheme.typography.bodySmall)
                            Text(if (earned) "✓ Unlocked" else "Locked · Lv ${gift.level}",
                                style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
                                modifier = Modifier.testTag("bond_reward_" + gift.level))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close, modifier = Modifier.testTag("close_rewards")) { Text("Done") } }
    )
}
