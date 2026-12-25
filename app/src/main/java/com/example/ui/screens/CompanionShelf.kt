package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MascotDefinition
import com.example.ui.components.MascotAvatar2D

@Composable
internal fun CompanionFilter(owned: Boolean, locked: Boolean, count: Int, total: Int, choose: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val labels = listOf("All · $count/$total", "Owned", "Locked")
    Box {
        OutlinedButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Text(labels[if (owned) 1 else if (locked) 2 else 0] + " ▾")
        }
        DropdownMenu(expanded, { expanded = false }) {
            labels.forEachIndexed { index, label ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    expanded = false
                    choose(index)
                })
            }
        }
    }
}

@Composable
private fun RioArtwork(modifier: Modifier) {
    Image(painterResource(R.drawable.companion_rio_teaser), "Rio and Cap", modifier)
}

@Composable
internal fun RioTeaser(open: () -> Unit) {
    val id = com.example.data.model.GameCatalog.RIO_MASCOT_ID
    val art = remember { bannerLook(id, false) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .testTag("rio_upcoming").clickable(onClickLabel = "Preview Rio", onClick = open)) {
        Spacer(Modifier.matchParentSize().drawBehind { drawEdition(id, false, art) })
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text("COMING SOON", color = art.accent, style = MaterialTheme.typography.labelSmall)
                Text("Rio & Cap", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text("Preview ›", color = Color(0xFFFFCB87), style = MaterialTheme.typography.labelLarge)
            }
            RioArtwork(Modifier.size(105.dp))
        }
    }
}

@Composable
internal fun RioTeaserDialog(close: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text("Rio & Cap") }, text = {
        Column {
            RioArtwork(Modifier.fillMaxWidth().height(210.dp))
            Text("Coming soon to Studio. Look out for Rio’s skates and Cap’s neon trail.")
            Text("Once unlocked, Rio stays yours. You can unlock gear after the event ends.")
        }
    }, confirmButton = { TextButton(onClick = close, modifier = Modifier.testTag("rio_close")) { Text("Close") } })
}

@Composable
internal fun LockedCompanionPreview(mascot: MascotDefinition, close: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(mascot.name) }, text = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MascotAvatar2D(mascotId = mascot.id, size = 168.dp, animated = true)
            Text(mascot.personality)
            Text(mascot.perkLabel, style = MaterialTheme.typography.titleSmall)
            Text("Unlock this companion to choose a profile title.")
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Close") } })
}
