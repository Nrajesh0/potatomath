package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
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
internal fun JournalEntry(count: Int, level: Int, open: () -> Unit) {
    CleanCard(
        modifier = Modifier.fillMaxWidth().testTag("studio_journal"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onClick = open
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("Companion journal", style = MaterialTheme.typography.titleMedium)
                Text("$count " + (if (count == 1) "companion" else "companions") + " · Bond Lv $level",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
        }
    }
}

@Composable
internal fun CompanionJournal(
    profile: UserProfileEntity,
    roster: List<MascotDefinition>,
    account: String,
    modifier: Modifier = Modifier,
    close: () -> Unit
) {
    BackHandler(onBack = close)
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("companion_journal", 0) }
    var selection by rememberSaveable(account) { mutableStateOf(profile.equippedMascotId) }
    val mascot = roster.firstOrNull { it.id == selection } ?: roster.first()
    val id = mascot.id
    val accent = Color(mascot.accentHex)
    val equipped = profile.equippedMascotId == id
    val pages = remember(id) { journalPages(id) }
    val (level, progress) = GameCatalog.calculateMascotBond(profile.mascotBondXp)
    val key = "$account:$id"
    var pinned by remember(key) { mutableIntStateOf(prefs.getInt("$key:pin", 0)) }
    var framed by remember(key) { mutableStateOf(prefs.getBoolean("$key:frame", true)) }
    var motion by remember(key) { mutableStateOf(prefs.getBoolean("$key:motion", true)) }
    val earned = pages.getOrNull(pinned)?.takeIf { it.level <= level } ?: pages.firstOrNull()
    var page by rememberSaveable(key, level) { mutableIntStateOf(0) }
    val current = pages.getOrNull(page)?.takeIf { it.level <= level } ?: pages.firstOrNull()
    var trick by remember(id) { mutableIntStateOf(0) }
    val palette = LocalNumSparkPalette.current
    val list = rememberLazyListState()
    val strip = rememberLazyListState(initialFirstVisibleItemIndex = roster.indexOf(mascot))
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    AtmosphericScreenCanvas(scrollState = list, modifier = modifier, auraColor = accent) {
        LazyColumn(
            state = list, modifier = Modifier.fillMaxSize().widthIn(max = 580.dp).testTag("journal_list"),
            contentPadding = PaddingValues(18.dp, 4.dp, 18.dp, 128.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close, modifier = Modifier.testTag("journal_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to Studio")
                    }
                    Text("Companion journal", style = type.titleLarge)
                }
            }
            item {
                LazyRow(state = strip, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("journal_roster")) {
                    items(roster, key = { it.id }) { friend ->
                        FilterChip(
                            selected = id == friend.id, onClick = { selection = friend.id },
                            modifier = Modifier.testTag("journal_pick_" + friend.id),
                            leadingIcon = {
                                if (id == friend.id) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                                else MascotAvatar2D(mascotId = friend.id, size = 32.dp, animated = false)
                            }, label = { Text(friend.name) }
                        )
                    }
                }
            }
            item {
                ObsidianHeroCard(glowColor = accent, contentPadding = PaddingValues(16.dp)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(mascot.name, style = type.headlineSmall, color = palette.heroInk)
                        Text(mascot.speciesLabel, style = type.bodyMedium, color = palette.heroMutedInk)
                        Surface(
                            shape = CircleShape, color = if (framed) accent.copy(alpha = .12f) else Color.Transparent,
                            border = if (framed) BorderStroke(2.dp, accent.copy(alpha = .8f)) else null,
                            modifier = Modifier.testTag("journal_play").clickable(role = Role.Button, onClickLabel = "Play") {
                                trick++
                                SoundEffectEngine.playMascotJoy(trick, id)
                            }.semantics { contentDescription = "Play with " + mascot.name }
                        ) {
                            key(id) {
                                MascotAvatar2D(mascotId = id, size = 158.dp, animated = motion,
                                    hatId = if (equipped) profile.equippedHatId else "hat_none",
                                    colorId = if (equipped) profile.equippedColorId else "color_default",
                                    fxId = if (equipped) profile.equippedFxId else "fx_none",
                                    trickNonce = if (motion) trick else 0)
                            }
                        }
                        Text(if (trick == 0) mascot.personality else CompanionVoice.playfulReply(
                            mascotId = id, userName = profile.displayName, nonce = trick),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = palette.heroInk, style = type.bodyMedium)
                        Text(mascot.perkLabel, style = type.labelLarge, color = palette.heroAccent)
                        if (earned != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, null, Modifier.size(18.dp), tint = palette.heroAccent)
                                Text(" " + earned.keepsake, color = palette.heroInk, style = type.labelLarge,
                                    modifier = Modifier.testTag("journal_pin_label"))
                            }
                        }
                    }
                }
            }
            item {
                CleanCard {
                    Text("Shared bond · Lv $level", style = type.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text(if (level == 10) "Maximum bond reached" else
                        "Practice with any companion to grow your bond. ${80 - profile.mascotBondXp.coerceAtLeast(0) % 80} XP to Lv ${level + 1}.",
                        style = type.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            if (current != null) item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text(mascot.name + "’s story", style = type.titleLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pages.forEachIndexed { index, entry ->
                            val locked = level < entry.level
                            FilterChip(selected = entry == current, enabled = !locked,
                                onClick = { page = index }, label = { Text(if (locked) "Lv ${entry.level}" else "${index + 1}") },
                                leadingIcon = if (locked) {{ Icon(Icons.Rounded.Lock, null, Modifier.size(15.dp)) }} else null,
                                modifier = Modifier.testTag("journal_chapter_$index").semantics {
                                    contentDescription = if (locked) "Chapter ${index+1} unlocks at level ${entry.level}" else "Chapter ${index+1}"
                                })
                        }
                    }
                    Text(current.keepsake, style = type.titleMedium)
                    Text(current.story, style = type.bodyMedium)
                    TextButton(enabled = current != earned, modifier = Modifier.testTag("journal_pin"), onClick = {
                        pinned = pages.indexOf(current)
                        prefs.edit().putInt("$key:pin", pinned).apply()
                    }) { Text(if (current == earned) "★ Pinned to profile" else "Pin keepsake") }
                }
            }
            item {
                CleanCard {
                    Text("Profile appearance", style = type.titleMedium)
                    FilterChip(selected = framed, onClick = {
                        framed = !framed
                        prefs.edit().putBoolean("$key:frame", framed).apply()
                    }, label = { Text(if (framed) "✓ Accent frame" else "Accent frame") })
                    FilterChip(selected = motion, onClick = {
                        motion = !motion
                        prefs.edit().putBoolean("$key:motion", motion).apply()
                    }, label = { Text(if (motion) "✓ Animated portrait" else "Animated portrait") })
                    Text("Pins and appearance are saved on this device.", style = type.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
