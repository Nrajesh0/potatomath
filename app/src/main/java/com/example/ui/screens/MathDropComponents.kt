package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SoundEffectEngine
import com.example.ui.components.LocalCalculatorNumpadLayout
import com.example.ui.theme.OutfitFontFamily
import java.text.NumberFormat

internal val DropInk = Color(0xFF101113)
internal val DropLime = Color(0xFFC2FE57)
internal val DropIce = Color(0xFF8EEAFF)
internal val DropRed = Color(0xFFFF6275)
internal val DropGold = Color(0xFFFFD359)
// This asset has one weight. Let Compose synthesize bold for the moving numerals.
private val DropDigits = FontFamily(Font(R.font.outfit))
private val Muted = Color(0xFFBFC1CC)

@Composable
internal fun DropHeader(score: Int, best: Int, lives: Int, onPause: () -> Unit) {
    val numbers = remember { NumberFormat.getIntegerInstance() }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            DropLabel(numbers.format(score), 36, Color.White)
            DropLabel("BEST  ${numbers.format(maxOf(score, best))}", 12, Muted)
        }
        Row(Modifier.semantics { contentDescription = "$lives of $DROP_MAX_LIVES lives" }) {
            repeat(DROP_MAX_LIVES) { i ->
                Icon(
                    if (i < lives) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    null, Modifier.size(21.dp),
                    tint = if (i < lives) DropRed else Color(0xFF817984)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(48.dp).testTag("game_pause_button")
                .background(Color(0xFF2A2B30), CircleShape)
                .clickable(role = Role.Button) {
                    SoundEffectEngine.playPause()
                    onPause()
                },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Pause, "Pause game", tint = Color.White) }
    }
}

// Measure only on a new label or a change in available space, never on a falling frame.
@Composable
private fun DropLabel(value: String, size: Int, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val style = TextStyle(fontFamily = DropDigits, fontSize = size.sp, fontWeight = FontWeight.Bold)
        val scale = remember(value, style, constraints, measurer) {
            val bounds = measurer.measure(value, style, softWrap = false).size
            minOf(1f, constraints.maxWidth.toFloat() / bounds.width, constraints.maxHeight.toFloat() / bounds.height)
        }
        Text(value, color = color, style = style.copy(fontSize = (size * scale).sp), maxLines = 1, softWrap = false)
    }
}

@Composable
internal fun DropBackdrop(frozen: Boolean) {
    val top by animateColorAsState(if (frozen) Color(0xFF164366) else Color(0xFF24242E), tween(200), label = "sky")
    val bottom by animateColorAsState(if (frozen) Color(0xFF102536) else Color(0xFF17181D), tween(200), label = "floor")
    val laser = if (frozen) DropIce else DropRed
    Box(Modifier.fillMaxSize().drawWithCache {
        val y = size.height - 30.dp.toPx()
        val field = Brush.verticalGradient(listOf(top, bottom))
        val glow = Brush.verticalGradient(listOf(Color.Transparent, laser.copy(alpha = .14f)), y - 32.dp.toPx(), y)
        val dots = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 7.dp.toPx()))
        val lane = size.width / 3
        onDrawBehind {
            drawRect(field)
            drawRect(glow, size = Size(size.width, y))
            for (i in 1..2) {
                drawLine(Color.White.copy(alpha = .18f), Offset(lane * i, 12.dp.toPx()),
                    Offset(lane * i, y), 1.dp.toPx(), pathEffect = dots)
            }
            drawLine(laser, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
            if (!frozen) for (i in 0..2) {
                for (j in -4..4) {
                    val x = lane * (i + .5f) + j * 6.dp.toPx()
                    drawLine(laser, Offset(x, y + 16.dp.toPx()), Offset(x + 3.dp.toPx(), y + 10.dp.toPx()), 1.dp.toPx())
                }
            }
        }
    })
}

@Composable
internal fun DropTile(
    expression: String, heart: Boolean, golden: Boolean, danger: Boolean, frozen: Boolean,
    modifier: Modifier
) {
    val base = when {
        heart -> Color(0xFFFFA4CF)
        golden -> DropGold
        frozen -> DropIce
        danger -> DropRed
        else -> Color(0xFFD4D1FC)
    }
    val tint by animateColorAsState(base, tween(160), label = "tile")
    Box(
        modifier.drawWithCache {
            val radius = CornerRadius(16.dp.toPx())
            val face = Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(tint, Color.White, .55f), tint))
            val trail = Brush.verticalGradient(listOf(Color.Transparent, tint.copy(alpha = .18f)), -38.dp.toPx(), 0f)
            val glow = Brush.radialGradient(
                listOf(tint.copy(alpha = .25f), Color.Transparent), Offset(size.width / 2, size.height / 2), size.width * .68f
            )
            val lip = 3.dp.toPx()
            onDrawBehind {
                drawCircle(glow, radius = size.width * .68f)
                drawRect(trail, Offset(6.dp.toPx(), -38.dp.toPx()), Size(size.width - 12.dp.toPx(), 38.dp.toPx()))
                if (!frozen) {
                    for (side in 0..1) {
                        val x = if (side == 0) 12.dp.toPx() else size.width - 12.dp.toPx()
                        drawLine(tint.copy(alpha = .4f), Offset(x, -18.dp.toPx()), Offset(x, 0f), 1.dp.toPx())
                    }
                }
                drawRoundRect(androidx.compose.ui.graphics.lerp(tint, DropInk, .32f), cornerRadius = radius)
                drawRoundRect(face, size = Size(size.width, size.height - lip), cornerRadius = radius)
            }
        }.padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        val special = heart || golden
        if (special) {
            Row(Modifier.align(Alignment.TopCenter), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (heart) Icons.Rounded.Favorite else Icons.Rounded.AcUnit, null, Modifier.size(12.dp), tint = DropInk)
                Text(if (heart) " +1 LIFE" else " FREEZE", color = DropInk, fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
            }
        }
        DropLabel(expression, 22, DropInk, Modifier.padding(top = if (special) 12.dp else 0.dp, bottom = 2.dp))
    }
}

@Composable
internal fun DropCountdown(tenths: IntState, modifier: Modifier) {
    val ticks = tenths.intValue
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.AcUnit, null, Modifier.size(16.dp), tint = DropIce)
        Text("  Frozen  ${ticks / 10}.${ticks % 10}s", color = DropIce, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun DropStreak(combo: Int, correction: String?, frozen: Boolean, modifier: Modifier) {
    val accent = if (frozen) DropIce else DropLime
    val multiplier = dropMultiplier(combo)
    val segments = if (combo < 5) 5 else 7
    val filled = if (combo < 5) combo else combo - 5
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DropLabel(correction ?: "$combo in a row", 16, if (correction == null) Color.White else DropRed,
                Modifier.weight(1f).padding(end = 4.dp))
            DropLabel("$multiplier×", 14, DropInk, Modifier.background(accent, CircleShape).padding(horizontal = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(segments) { i ->
                Box(Modifier.weight(1f).height(4.dp).background(if (i < filled) accent else Color(0xFF414247), CircleShape))
            }
        }
    }
}

@Composable
internal fun DropAnswer(input: String, frozen: Boolean, modifier: Modifier) {
    val accent = if (frozen) DropIce else DropLime
    Box(modifier.fillMaxHeight().background(Color(0xFF222327), RoundedCornerShape(18.dp)).padding(5.dp),
        contentAlignment = Alignment.Center) {
        DropLabel(input.ifEmpty { "Type answer" }, if (input.isEmpty()) 16 else 28, if (input.isEmpty()) Muted else accent)
    }
}

@Composable
internal fun DropKeypad(frozen: Boolean, haptics: Boolean, onKey: (String) -> Unit) {
    val calculator = LocalCalculatorNumpadLayout.current
    val feedback = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(4) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { col ->
                    val key = when {
                        row == 3 -> when (col) { 0 -> "clear"; 1 -> "0"; else -> "backspace" }
                        else -> ((if (calculator) 2 - row else row) * 3 + col + 1).toString()
                    }
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val scale by animateFloatAsState(if (pressed) .95f else 1f, tween(70), label = "key")
                    val action = key.length > 1
                    val accent = if (frozen) DropIce else DropLime
                    val fill = if (action) Color(0xFF212226) else Color(0xFF303135)
                    Box(
                        Modifier.weight(1f).height(52.dp).testTag("numpad_$key")
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .background(if (pressed) Color(0xFF46484F) else fill, RoundedCornerShape(18.dp))
                            .clickable(source, indication = null, role = Role.Button) {
                                if (haptics) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onKey(key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (key == "backspace") {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.cd_backspace), tint = accent)
                        } else {
                            Text(if (action) "C" else key, color = if (action) accent else Color.White,
                                fontFamily = OutfitFontFamily, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DropLayout(
    header: @Composable () -> Unit,
    arena: @Composable () -> Unit,
    controls: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("math_drop_screen")
    ) {
        val spacing = Arrangement.spacedBy(8.dp)
        if (maxWidth > maxHeight && maxWidth >= 540.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = spacing) {
                Column(Modifier.weight(1.25f), verticalArrangement = spacing) {
                    header()
                    Box(Modifier.weight(1f)) { arena() }
                }
                Column(Modifier.weight(1f).align(Alignment.CenterVertically), verticalArrangement = spacing, content = controls)
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = spacing) {
                header()
                Box(Modifier.weight(1f)) { arena() }
                controls()
            }
        }
    }
}
