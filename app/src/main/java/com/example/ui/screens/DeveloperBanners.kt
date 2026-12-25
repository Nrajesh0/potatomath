package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.GameCatalog
import com.example.ui.components.LimitedAureliaPromoDialog
import com.example.ui.components.LimitedFrostPromoDialog
import com.example.ui.components.MascotAvatar2D

/** Local previews only. No exposure counters, inventory writes or purchase callbacks. */
@Composable
internal fun DeveloperBanners(modifier: Modifier = Modifier, close: () -> Unit) {
    if (!BuildConfig.DEVELOPER_FEATURES) return
    BackHandler(onBack = close)
    val roster = remember { GameCatalog.mascots.sortedBy { it.id != GameCatalog.RIO_MASCOT_ID } }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var dawn by rememberSaveable { mutableStateOf(false) }
    var launch by remember { mutableStateOf(false) }
    var teaser by remember { mutableStateOf(false) }
    val mascot = roster.getOrElse(index) { roster.first() }
    val id = mascot.id
    val list = rememberLazyListState()
    fun move(step: Int) {
        launch = false
        teaser = false
        index = (index + step + roster.size) % roster.size
    }
    LaunchedEffect(id) { list.scrollToItem(0) }
    CompositionLocalProvider(com.example.ui.components.LocalDeveloperBannerPreview provides true) {
        Surface(modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = close) { Text("‹ Settings") }
                    Text("Banner gallery", style = MaterialTheme.typography.titleLarge)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { move(-1) }) { Text("Previous") }
                    Text("${mascot.name} · ${index + 1}/${roster.size}", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { move(1) }, modifier = Modifier.testTag("banner_next")) { Text("Next") }
                }
                LazyColumn(state = list, verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 128.dp)) {
                    if (!mascot.isLimitedTime) item(key = "skyline_$id") {
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), contentAlignment = Alignment.CenterStart) {
                            CompanionLandscape(id, companionClock(list), banner = true)
                            key(id) { MascotAvatar2D(mascotId = id, size = 88.dp, animated = true) }
                        }
                    }
                    if (mascot.isLimitedTime) item(key = "edition_$id") {
                        LimitedBanner(id, dawn, if (dawn) "View night" else "View dawn") { dawn = !dawn }
                    }
                    if (id == GameCatalog.RIO_MASCOT_ID) item { RioTeaser { teaser = true } }
                    if (mascot.isLimitedTime) item {
                        OutlinedButton(onClick = { launch = true }, modifier = Modifier.fillMaxWidth()
                            .testTag("preview_launch_$id")) { Text("Preview launch popup") }
                    }
                    if (!mascot.isLimitedTime || id in listOf(GameCatalog.FROST_QUEEN_MASCOT_ID,
                        GameCatalog.CINDERELLA_MASCOT_ID, GameCatalog.AURELIA_MASCOT_ID, GameCatalog.WUKONG_MASCOT_ID)) item(key = id) {
                        if (mascot.isLimitedTime) Text("Event preview · Sample dates", style = MaterialTheme.typography.labelMedium)
                        when (id) {
                            GameCatalog.FROST_QUEEN_MASCOT_ID ->
                                LimitedFrostShowcaseCard(mascot, true, true, 30, 0, false) {}
                            GameCatalog.AURELIA_MASCOT_ID ->
                                LimitedSunLanternShowcaseCard(mascot, true, true, 30, 0, false, { launch = true }) {}
                            GameCatalog.CINDERELLA_MASCOT_ID ->
                                CinderellaShowcaseCard(mascot, true, true, 0, false) {}
                            GameCatalog.WUKONG_MASCOT_ID ->
                                WukongShowcaseCard(mascot, true, true, 0, false) {}
                            else -> if (!mascot.isLimitedTime) Box(Modifier.clip(RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                                CompanionLandscape(id, companionClock(list), banner = false)
                                MascotAvatar2D(mascotId = id, size = 204.dp, animated = true)
                            }
                        }
                    }

                }
            }
        }
    }
    if (teaser) RioTeaserDialog { teaser = false }
    if (launch) CompositionLocalProvider(com.example.ui.components.LocalDeveloperBannerPreview provides true) {
        val dismiss = { launch = false }
        if (id == GameCatalog.FROST_QUEEN_MASCOT_ID) {
            LimitedFrostPromoDialog(visible = true, daysLeft = 30, hapticsEnabled = false, onOpenStudio = dismiss, onDismiss = dismiss)
        } else if (id == GameCatalog.AURELIA_MASCOT_ID) {
            LimitedAureliaPromoDialog(visible = true, daysLeft = 30, hapticsEnabled = false, onOpenStudio = dismiss, onDismiss = dismiss)
        } else {
            LimitedLaunchDialog(mascot, dawn, preview = true, close = dismiss)
        }
    }
}
