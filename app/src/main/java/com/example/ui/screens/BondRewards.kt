package com.example.ui.screens

import com.example.data.local.MascotBonds
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
    add(BondGift(LANDSCAPE_LEVEL, skyFor(id).title, "Animated background for Home and Studio"))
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

    fun initialize(owned: Set<String>, levelFor: (String) -> Int) {
        if (prefs.contains(key)) return
        val previous = owned.filter { it.startsWith("mascot_") }.flatMap { id ->
            bondGifts(id).filter { it.level in 2..levelFor(id) }.map { "$id:${it.level}" }
        }.toSet()
        prefs.edit().putStringSet(key, previous).apply()
        refresh()
    }

    fun unlocked(id: String, level: Int, required: Int) =
        level >= required && (required == 1 || "$id:$required" in saved)

    fun ready(id: String, level: Int) = bondGifts(id).any {
        it.level <= level && !unlocked(id, level, it.level)
    }

    fun claim(id: String, level: Int, required: Int): Boolean {
        if (required !in 2..level || bondGifts(id).none { it.level == required }) return false
        val current = read()
        val token = "$id:$required"
        if (token in current) return false
        prefs.edit().putStringSet(key, current + token).apply()
        refresh()
        return true
    }
}

@Composable
internal fun rememberBonds(raw: String) = remember(raw) { MascotBonds.decode(raw) }

internal fun Map<String, Int>.bondXp(id: String) = get(MascotBonds.key(id)) ?: 0

internal fun Map<String, Int>.bondLevel(id: String) =
    com.example.data.model.GameCatalog.calculateMascotBond(bondXp(id)).first

@Composable
internal fun rememberBondClaims(account: String, owned: Set<String>, bonds: Map<String, Int>): BondClaims {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("companion_journal", 0) }
    val claims = remember(prefs, account) {
        val store = BondClaims(prefs, account).also {
            if (!prefs.contains(it.key)) {
                // Preserve automatic unlocks on upgrades. A fresh installation
                // follows explicit claim rules even when restoring high bond XP.
                @Suppress("DEPRECATION")
                val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
                it.initialize(owned + "mascot_pip") { id ->
                    if (pkg.firstInstallTime < pkg.lastUpdateTime) bonds.bondLevel(id) else 1
                }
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

internal fun bondXpLabel(xp: Int) = if (xp >= 720) "Maximum bond"
    else "${xp.coerceAtLeast(0) % 80} / 80 XP"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BondRewardsDialog(id: String, name: String, xp: Int, claims: BondClaims, close: () -> Unit) {
    val (level, progress) = com.example.data.model.GameCatalog.calculateMascotBond(xp)
    val gifts = remember(id) { bondGifts(id) }
    val next = gifts.firstOrNull { it.level > level }
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        modifier = Modifier.testTag("bond_rewards")
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$name’s bond gifts", style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = close, modifier = Modifier.testTag("close_rewards")) {
                    Icon(Icons.Rounded.Close, "Close bond gifts")
                }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 20.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Level $level", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(bondXpLabel(xp), modifier = Modifier.testTag("bond_xp"), style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp))
                Spacer(Modifier.height(10.dp))
                val info = if (next != null) {
                    val current = xp.coerceAtLeast(0)
                    "${80 - current % 80} XP to level ${level + 1}\nNext gift · ${next.title} in ${(next.level - 1) * 80 - current} XP"
                } else if (claims.ready(id, level)) "Gifts ready to claim" else "All gifts collected"
                Text(info, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                gifts.forEach {
                    HorizontalDivider(color = colors.outlineVariant)
                    BondGiftRow(id, it, level, claims)
                }
                Text("Equip $name to earn bond XP. Each companion has their own level. Gifts are claimed on this device.",
                    modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
            }
        }
    }
}
