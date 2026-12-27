package com.example.ui.screens

import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.audio.SoundEffectEngine
import com.example.data.local.UserProfileEntity
import com.example.data.model.CompanionVoice
import com.example.data.model.GameCatalog
import com.example.data.model.MascotDefinition
import com.example.ui.components.*
import com.example.ui.theme.LocalNumSparkPalette

@Composable
internal fun CompanionJournal(
    profile: UserProfileEntity,
    mascot: MascotDefinition,
    account: String,
    claims: BondClaims,
    modifier: Modifier = Modifier,
    close: () -> Unit
) {
    BackHandler(onBack = close)
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("companion_journal", 0) }
    val id = mascot.id
    val accent = Color(mascot.accentHex)
    val equipped = profile.equippedMascotId == id
    val titles = remember(id) { companionTitles(id) }
    val bondXp = rememberBonds(profile.mascotBonds).bondXp(id)
    val (level, progress) = GameCatalog.calculateMascotBond(bondXp)
    var showRewards by rememberSaveable { mutableStateOf(false) }
    if (showRewards) BondRewardsDialog(id, mascot.name, bondXp, claims) { showRewards = false }
    val gifts = remember(id) { bondGifts(id) }
    val ring = claims.unlocked(id, level, RING_LEVEL)
    val readyCount = gifts.count { it.level <= level && !claims.unlocked(id, level, it.level) }
    val key = "$account:$id"
    var pinned by remember(key) { mutableIntStateOf(prefs.getInt("$key:pin", 0)) }
    var framed by remember(key) { mutableStateOf(prefs.getBoolean("$key:frame", true)) }
    var motion by remember(key) { mutableStateOf(prefs.getBoolean("$key:motion", true)) }
    val selectedTitle = titles.getOrNull(pinned)?.takeIf { claims.unlocked(id, level, it.level) } ?: titles.firstOrNull()
    var launch by remember(key) { mutableStateOf(false) }
    if (launch) LimitedLaunchDialog(mascot, dawn = !LocalNumSparkPalette.current.isDark,
        preview = true, close = { launch = false })
    var trick by remember(id) { mutableIntStateOf(0) }
    val palette = LocalNumSparkPalette.current
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val animate = !showRewards && !launch && motion && !LocalBatterySaver.current && rememberIsLifecycleStarted()
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    AtmosphericScreenCanvas(scrollState = list, modifier = modifier, auraColor = accent) {
        LazyColumn(
            state = list, modifier = Modifier.fillMaxSize().statusBarsPadding().widthIn(max = 580.dp).testTag("journal_list"),
            contentPadding = PaddingValues(18.dp, 12.dp, 18.dp, 128.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close, modifier = Modifier.testTag("journal_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to Studio")
                    }
                    Text("Companion profile", style = type.titleLarge, modifier = Modifier.padding(start = 8.dp))
                }
            }
            item {
                ObsidianHeroCard(glowColor = accent, animateStoryArt = animate, contentPadding = PaddingValues(16.dp)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
                            val clock = companionClock(list, animate && framed)
                            if (framed) OrbitArt(clock, palette.heroAccent, Modifier.matchParentSize().testTag("profile_orbit"))
                            Surface(
                                shape = CircleShape, color = if (framed) accent.copy(alpha = .12f) else Color.Transparent,
                                border = if (framed && !ring) BorderStroke(2.dp, accent.copy(alpha = .8f)) else null,
                                modifier = Modifier.testTag("journal_play")
                                    .then(if (framed && ring) Modifier.signatureRing(id, accent, clock) else Modifier)
                                    .clickable(role = Role.Button, onClickLabel = "Play") {
                                    trick++
                                    SoundEffectEngine.playMascotJoy(trick, id)
                                }.semantics { contentDescription = "Play with " + mascot.name }
                            ) {
                                key(id, animate) {
                                    MascotAvatar2D(mascotId = id, size = 166.dp, animated = animate,
                                        hatId = if (equipped) profile.equippedHatId else "hat_none",
                                        colorId = if (equipped) profile.equippedColorId else "color_default",
                                        fxId = if (equipped) profile.equippedFxId else "fx_none",
                                        trickNonce = if (animate) trick else 0)
                                }
                            }
                        }
                        Text(mascot.name, style = type.headlineSmall, color = palette.heroInk)
                        if (selectedTitle != null) {
                            Surface(color = palette.heroAccent.copy(alpha = .14f), shape = CircleShape) {
                                Text(selectedTitle.name, style = type.labelLarge, color = palette.heroAccent,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).testTag("profile_title"))
                            }
                        }
                        Text(mascot.speciesLabel, style = type.bodyMedium, color = palette.heroMutedInk)
                        Text(if (trick == 0) mascot.personality else CompanionVoice.playfulReply(
                            mascotId = id, userName = profile.displayName, nonce = trick),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = palette.heroInk, style = type.bodyMedium)
                        Text(mascot.perkLabel, style = type.labelLarge, color = palette.heroAccent)

                    }
                }
            }
            item {
                CleanCard(modifier = Modifier.fillMaxWidth().testTag("profile_bond_rewards"),
                    onClick = { showRewards = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Bond gifts · Lv $level", style = type.titleLarge)
                        if (readyCount > 0) GiftDot()
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Rounded.ChevronRight, null)
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp))
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(bondXpLabel(bondXp), style = type.labelLarge, color = colors.onSurfaceVariant)
                        Text(when (readyCount) {
                            0 -> "View gifts"
                            1 -> "1 gift ready"
                            else -> "$readyCount gifts ready"
                        }, style = type.labelLarge, color = colors.primary)
                    }
                }
            }
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Profile appearance", style = type.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    AppearanceSwitch("Orbit frame", "profile_frame", framed) {
                        framed = it
                        prefs.edit().putBoolean("$key:frame", it).apply()
                    }
                    AppearanceSwitch("Animated portrait", "profile_motion", motion) {
                        motion = it
                        prefs.edit().putBoolean("$key:motion", it).apply()
                    }
                    if (motion && LocalBatterySaver.current) Text("Battery saver pauses animations.", style = type.bodySmall)
                    Text("Applies to this companion’s profile on this device.", style = type.bodySmall,
                        color = colors.onSurfaceVariant)
                }
            }
            if (titles.isNotEmpty()) item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text(mascot.name + "’s titles", style = type.titleLarge)
                    Text("Choose a title to display below " + mascot.name + "’s name.",
                        style = type.bodyMedium, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    titles.forEachIndexed { index, entry ->
                        val locked = !claims.unlocked(id, level, entry.level)
                        val active = entry == selectedTitle
                        Surface(shape = MaterialTheme.shapes.medium,
                            color = if (active) colors.primaryContainer else Color.Transparent,
                            contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                .testTag("profile_title_$index")
                                .selectable(selected = active, enabled = !locked, role = Role.RadioButton) {
                                    pinned = index
                                    prefs.edit().putInt("$key:pin", index).apply()
                                    scope.launch { list.animateScrollToItem(0) }
                                }) {
                            Row(Modifier.heightIn(min = 50.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (locked) Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp))
                                else RadioButton(selected = active, onClick = null)
                                Text(entry.name, style = type.titleSmall, modifier = Modifier.weight(1f))
                                if (locked) Text(if (entry.level <= level) "See bond gifts" else "Lv " + entry.level, style = type.labelMedium)
                                else if (active) Text("Selected", style = type.labelMedium)
                            }
                        }
                    }
                }
            }
            if (mascot.isLimitedTime) item {
                OutlinedButton(onClick = { launch = true }, modifier = Modifier.fillMaxWidth().testTag("profile_launch")) {
                    Text("View launch banner")
                }
            }

        }
    }
}

@Composable
private fun AppearanceSwitch(label: String, tag: String, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(tag)
        .toggleable(value = enabled, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f).padding(end = 10.dp))
        Switch(checked = enabled, onCheckedChange = null)
    }
}
