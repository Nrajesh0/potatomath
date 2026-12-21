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
import com.example.ui.components.ReiBackdrop

@Composable
internal fun ReiBanner(dawn: Boolean, action: String, onClick: () -> Unit) {
    val ink = if (dawn) Color(0xFF0A213C) else Color(0xFFF1FCFF)
    val accent = if (dawn) Color(0xFF483577) else Color(0xFF71FFDB)
    val stops =
        if (dawn) listOf(Color(0xFFF5F1FF), Color(0xFFCEBFFF))
        else listOf(Color(0xFF081426), Color(0xFF164362))
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(stops))
            .clickable(onClick = onClick)
    ) {
        ReiBackdrop(!dawn, Modifier.matchParentSize())
        Row(
            Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "THE COSMIC ANOMALY",
                    color = accent,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (dawn) "Daybreak" else "Rei",
                    color = ink,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    if (dawn) "Explore Daybreak and Event Horizon with Rei and Dot."
                    else "Rei & Dot · Event Horizon",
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
                mascotId = GameCatalog.REI_MASCOT_ID,
                size = 154.dp,
                hatId = "hat_none",
                colorId = if (dawn) "color_dev_rei_iris" else "color_default",
                fxId = "fx_dev_rei_dust",
            )
        }
    }
}
