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
import com.example.ui.components.RioBackdrop

@Composable
internal fun RioBanner(dawn: Boolean, action: String, onClick: () -> Unit) {
    val ink = if (dawn) Color(0xFF0A213C) else Color(0xFFF1FCFF)
    val accent = if (dawn) Color(0xFF005469) else Color(0xFF62F8FF)
    val stops =
        if (dawn) listOf(Color(0xFFFFF4CB), Color(0xFF8DEAF4))
        else listOf(Color(0xFF080E2C), Color(0xFF154589))
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(stops))
            .clickable(onClick = onClick)
    ) {
        RioBackdrop(!dawn, Modifier.matchParentSize())
        Row(
            Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "NEON OVERPASS",
                    color = accent,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (dawn) "Sunrise Boardwalk" else "Rio",
                    color = ink,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    if (dawn) "Switch from rooftop lights to sunrise by the sea."
                    else "Rooftop Rider · Rio & Cap",
                    color = ink,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                )
                Text(
                    action,
                    color = stops.first(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier =
                        Modifier.background(accent, RoundedCornerShape(50)).padding(12.dp, 5.dp),
                )
            }
            MascotAvatar2D(
                mascotId = GameCatalog.RIO_MASCOT_ID,
                size = 136.dp,
                hatId = if (dawn) "hat_rio_crown" else "hat_rio_bolt",
                colorId = if (dawn) "color_rio_coral" else "color_default",
                fxId = if (dawn) "fx_rio_comets" else "fx_rio_equalizer",
            )
        }
    }
}
