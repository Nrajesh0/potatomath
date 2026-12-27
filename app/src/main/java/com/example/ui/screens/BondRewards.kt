package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal const val RING_LEVEL = 3
internal const val LANDSCAPE_LEVEL = 10

internal data class BondGift(val level: Int, val title: String, val detail: String)

internal fun bondGifts(id: String): List<BondGift> = buildList {
    companionTitles(id).forEach { title ->
        add(BondGift(title.level, title.name, "Companion title · Show it below their name"))
    }
    add(BondGift(RING_LEVEL, "Signature ring", "A custom portrait ring on Home and this profile"))
    add(BondGift(LANDSCAPE_LEVEL, "Living landscape", "${skyFor(id).title} · Animated background for Home and Studio"))
}.sortedBy { it.level }

// The starter title is always available. Later gifts are cosmetic journal
// preferences, scoped like the pinned title, never currency or shop ownership.
internal class BondClaims(
    private val prefs: android.content.SharedPreferences,
    account: String,
    private val observed: MutableState<Set<String>>? = null
) {
    val key = "$account:bond-gifts-v1"
    private val saved get() = observed?.value ?: read()
    fun snapshot() = read()
    private fun read() = prefs.getStringSet(key, emptySet())?.toSet().orEmpty()
    fun refresh() { observed?.value = read() }

    fun initialize(owned: Set<String>, level: Int) {
        if (prefs.contains(key)) return
        val previous = owned.filter { it.startsWith("mascot_") }.flatMap { id ->
            bondGifts(id).filter { it.level in 2..level }.map { "$id:${it.level}" }
        }.toSet()
        prefs.edit().putStringSet(key, previous).apply()
        refresh()
    }

    fun unlocked(id: String, level: Int, required: Int) =
        level >= required && (required == 1 || "$id:$required" in saved)

    fun ready(id: String, level: Int) = bondGifts(id).any {
        it.level <= level && !unlocked(id, level, it.level)
    }

    fun claim(id: String, level: Int, required: Int) {
        if (required !in 2..level || bondGifts(id).none { it.level == required }) return
        val current = read()
        val token = "$id:$required"
        if (token !in current) prefs.edit().putStringSet(key, current + token).apply()
        refresh()
    }
}

@Composable
internal fun rememberBondClaims(account: String, owned: Set<String>, level: Int): BondClaims {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("companion_journal", 0) }
    val claims = remember(prefs, account) {
        val store = BondClaims(prefs, account).also {
            if (!prefs.contains(it.key)) {
                // Preserve automatic unlocks on upgrades. A fresh installation
                // follows explicit claim rules even when restoring high bond XP.
                @Suppress("DEPRECATION")
                val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
                it.initialize(owned + "mascot_pip", if (pkg.firstInstallTime < pkg.lastUpdateTime) level else 1)
            }
        }
        BondClaims(prefs, account, mutableStateOf(store.snapshot()))
    }
    DisposableEffect(claims) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == claims.key || key == null) claims.refresh()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        claims.refresh()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return claims
}

@Composable
internal fun GiftDot(modifier: Modifier = Modifier) {
    Box(modifier.size(12.dp).background(Color(0xFFE32646), CircleShape)
        .border(1.5.dp, Color.White, CircleShape)
        .semantics { contentDescription = "Bond gift ready to claim" })
}

@Composable
internal fun BondRewardsDialog(id: String, name: String, xp: Int, claims: BondClaims, close: () -> Unit) {
    val (level, progress) = com.example.data.model.GameCatalog.calculateMascotBond(xp)
    val gifts = remember(id) { bondGifts(id) }
    val next = gifts.firstOrNull { it.level > level }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.testTag("bond_rewards"),
        title = { Text("$name · Bond Lv $level") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(when {
                    next != null -> "Next · ${next.title} in ${(next.level - 1) * 80 - xp.coerceAtLeast(0)} Bond XP"
                    claims.ready(id, level) -> "Maximum bond · Gifts ready to claim"
                    else -> "All gifts collected"
                }, style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text("Practice with any companion to grow your shared bond. Claim each companion’s gifts on this device.",
                    style = MaterialTheme.typography.bodySmall)
                gifts.forEach { BondGiftRow(id, it, level, claims) }
            }
        },
        confirmButton = { TextButton(onClick = close, modifier = Modifier.testTag("close_rewards")) { Text("Done") } }
    )
}

@Composable
internal fun BondGiftRow(id: String, gift: BondGift, level: Int, claims: BondClaims, prefix: String = "bond_reward_") {
    val claimed = claims.unlocked(id, level, gift.level)
    val ready = !claimed && gift.level <= level
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = MaterialTheme.shapes.medium,
            color = if (ready) scheme.primary else scheme.surfaceVariant) {
            Text("Lv ${gift.level}", style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(gift.title, style = MaterialTheme.typography.titleMedium)
            Text(gift.detail, style = MaterialTheme.typography.bodySmall)
            if (ready) {
                Button(onClick = { claims.claim(id, level, gift.level) },
                    modifier = Modifier.testTag(prefix + gift.level).semantics {
                        contentDescription = "Claim ${gift.title}"
                    }) { Text("Claim") }
            } else Text(when {
                !claimed -> "Locked · Lv ${gift.level}"
                gift.level == 1 -> "✓ Starter title"
                else -> "✓ Claimed"
            }, style = MaterialTheme.typography.labelMedium,
                color = if (claimed) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.testTag(prefix + gift.level))
        }
    }
}
