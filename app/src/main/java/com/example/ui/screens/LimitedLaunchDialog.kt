package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GameCatalog
import com.example.data.model.MascotDefinition
import com.example.ui.components.LocalBatterySaver
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily

private fun launchLine(id: String) = when (id) {
    GameCatalog.FROST_QUEEN_MASCOT_ID -> "Race the northern lights with Orbit."
    GameCatalog.CINDERELLA_MASCOT_ID -> "One last dance before the stars fade."
    GameCatalog.AURELIA_MASCOT_ID -> "Send a wish into the solstice sky."
    GameCatalog.WUKONG_MASCOT_ID -> "Catch the first cloud over the summit."
    GameCatalog.REI_MASCOT_ID -> "Follow Dot beyond the eclipse."
    GameCatalog.VESPA_MASCOT_ID -> "Take the inside line with Zip."
    GameCatalog.RIO_MASCOT_ID -> "Skate the neon coast with Cap."
    GameCatalog.AKARI_MASCOT_ID -> "Follow the lanterns through the cherry blossoms."
    else -> "Meet your new companion."
}

@Composable
internal fun LimitedLaunchDialog(
    mascot: MascotDefinition, dawn: Boolean, preview: Boolean, close: () -> Unit,
    openStudio: (() -> Unit)? = null
) {
    val id = mascot.id
    val art = remember(id, dawn) { bannerLook(id, dawn) }
    val ink = if (dawn) Color(0xff141629) else Color.White
    val animate = rememberIsLifecycleStarted() && !LocalBatterySaver.current
    var trick by remember(id) { mutableIntStateOf(0) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)
                .widthIn(max = 410.dp).fillMaxWidth().testTag("launch_$id"),
            color = art.base, contentColor = ink, shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, art.accent.copy(alpha = .5f))
        ) {
            Box {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1.15f).clipToBounds(),
                        contentAlignment = Alignment.Center) {
                        val avatarSize = maxWidth * .68f
                        Canvas(Modifier.matchParentSize()) {
                            drawEdition(id, dawn, art, poster = true)
                            drawRect(Brush.verticalGradient(.62f to Color.Transparent, 1f to art.base))
                        }
                        Box(Modifier.size(avatarSize).clickable(enabled = animate,
                            onClickLabel = "Play with " + mascot.name) { trick++ }) {
                            key(id, animate) {
                                MascotAvatar2D(mascotId = id, size = avatarSize, animated = animate,
                                    hatId = art.hat, colorId = art.coat, fxId = art.fx, trickNonce = trick)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(art.edition, color = art.accent, style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFontFamily, textAlign = TextAlign.Center)
                        Text(art.name, style = MaterialTheme.typography.headlineLarge,
                            fontFamily = BricolageFontFamily, textAlign = TextAlign.Center)
                        Text(launchLine(id), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                        Surface(shape = RoundedCornerShape(18.dp), color = art.accent.copy(alpha = .10f),
                            contentColor = ink, modifier = Modifier.padding(vertical = 6.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Unlock once. Keep forever.", color = art.accent,
                                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                                Text(if (id == GameCatalog.FROST_QUEEN_MASCOT_ID)
                        "Play 15 days in a row to claim Freya free, or unlock her now for 6,000 coins and claim them back when you reach day 15."
                    else "You can keep unlocking exclusive gear even after the event ends.",
                                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                            }
                        }
                        Button(onClick = openStudio ?: close, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = art.accent, contentColor = art.base)) {
                            Text(if (openStudio != null) "Open Studio" else if (preview) "Close preview" else "Back to Studio")
                        }
                    }
                }
                FilledIconButton(onClick = close, modifier = Modifier.align(Alignment.TopEnd)
                    .padding(8.dp).testTag("launch_close"),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = art.base, contentColor = ink)) {
                    Icon(Icons.Rounded.Close, "Close banner")
                }
            }
        }
    }
}
