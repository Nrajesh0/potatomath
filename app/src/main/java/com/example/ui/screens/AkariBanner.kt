package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GameCatalog
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.drawFestival

@Composable
internal fun AkariBanner(dawn: Boolean, action: String, onClick: () -> Unit) {
    val ink = if (dawn) Color(0xFF4E1634) else Color(0xFFFFF4DA)
    val accent = if (dawn) Color(0xFF9F194A) else Color(0xFFFFCF88)
    val stops = if (dawn) listOf(Color(0xFFFFF7E7), Color(0xFFFFBCCF))
        else listOf(Color(0xFF21112E), Color(0xFF852642))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(stops)).clickable(onClick = onClick)) {
        Canvas(Modifier.matchParentSize()) { drawFestival(0.25f, night = !dawn) }
        Row(Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("LANTERN FESTIVAL", color = accent, fontSize = 10.sp,
                    letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                Text(if (dawn) "Sakura Dawn" else "Akari", color = ink, fontSize = 23.sp,
                    fontWeight = FontWeight.Black)
                Text(if (dawn) "Two themes, from dusk to first light." else "Keeper of Wishes · Nine-tailed fox",
                    color = ink, fontSize = 13.sp, lineHeight = 17.sp)
                Text(action, color = stops.first(), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(accent, RoundedCornerShape(50)).padding(12.dp, 5.dp))
            }
            MascotAvatar2D(mascotId = GameCatalog.AKARI_MASCOT_ID, size = 136.dp,
                hatId = if (dawn) "hat_akari_sakura" else "hat_akari_moon",
                colorId = if (dawn) "color_akari_plum" else "color_default",
                fxId = if (dawn) "fx_akari_fireflies" else "fx_akari_lanterns")
        }
    }
}
