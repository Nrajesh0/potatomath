package com.example.rivals

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.ui.components.LocalBatterySaver
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.components.rememberIsLifecycleStarted
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.*

internal val Night = Color(0xff0d1021)
internal val Panel = Color(0xff1b2039)
internal val Mist = Color(0xffbac2df)
internal val Mint = Color(0xff64f6d5)
internal val Peach = Color(0xffffa57e)
internal val Gold = Color(0xffffdb70)
internal val Iris = Color(0xffb8aaff)
internal val Line = Color.White.copy(alpha = .13f)

@Composable
internal fun Caption(value: String, color: Color = Mist) {
    Text(value, color = color, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold,
        letterSpacing = 1.35.sp, fontSize = 11.sp, lineHeight = 16.sp)
}

@Composable
internal fun Headline(value: String, size: Int = 25, color: Color = Color.White) {
    Text(value, color = color, fontFamily = OutfitFontFamily, fontWeight = FontWeight.ExtraBold,
        fontSize = size.sp, lineHeight = (size+4).sp, letterSpacing = (-.6).sp)
}

@Composable
internal fun RivalButton(
    label: String, icon: ImageVector, modifier: Modifier = Modifier, tint: Color = Mint,
    enabled: Boolean = true, onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .955f else 1f, spring(stiffness = 550f), label = "press")
    val dark = tint == Panel
    Surface(onClick, modifier.graphicsLayer { scaleX = scale; scaleY = scale }
        .heightIn(min = 52.dp), enabled = enabled, shape = RoundedCornerShape(18.dp),
        color = if (enabled) tint else Panel, interactionSource = interaction,
        border = if (dark || !enabled) BorderStroke(1.dp, Line) else null,
        contentColor = if (!enabled) Mist else if (dark) Color.White else Night) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(label, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
internal fun RoundAction(icon: ImageVector, label: String, color: Color = Color.White, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(48.dp).background(Panel, CircleShape).border(1.dp,Line,CircleShape)) {
        Icon(icon, label, tint = color)
    }
}

// A split arena made of two spotlights, a perspective floor and orbiting sparks.
// The frame clock is read inside the draw pass, so it never recomposes the lobby.
@Composable
internal fun Arena(modifier: Modifier = Modifier, celebrate: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    val motion = !LocalBatterySaver.current && rememberIsLifecycleStarted()
    // Settle after the entrance instead of redrawing every idle frame.
    val orbit = remember { Animatable(.35f) }
    LaunchedEffect(motion) {
        if (motion && orbit.value < .5f) orbit.animateTo(.5f, tween(1260, easing = LinearEasing))
    }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(celebrate, motion) {
        if (celebrate && motion) burst.animateTo(1f, tween(2700, easing = LinearEasing))
    }
    val shape = RoundedCornerShape(28.dp)
    Box(modifier.clip(shape).background(Color(0xff181935)).border(1.dp,Line,shape)) {
        Spacer(Modifier.matchParentSize().drawWithCache {
            val w = size.width
            val h = size.height
            val beams = listOf(Mint, Peach).mapIndexed { i, color ->
                Brush.radialGradient(listOf(color.copy(.43f),Color.Transparent),
                    Offset(w * if (i == 0) .17f else .83f,h*.45f), max(w*.52f,1f))
            }
            val floor = Brush.verticalGradient(listOf(Color.Transparent,Night.copy(.86f)),h*.45f,h)
            val seam = Path().apply {
                moveTo(.56f*w,0f); lineTo(.46f*w,.5f*h); lineTo(.53f*w,.5f*h); lineTo(.42f*w,h)
            }
            onDrawBehind {
                beams.forEach { drawRect(it) }
                drawRect(floor)
                for (i in -8..8) drawLine(Color.White.copy(.07f), Offset(.5f*w,h*.59f), Offset(w*(.5f+i*.16f),h))
                for (i in 1..6) {
                    val y = h*(.59f+i*i*.012f)
                    drawLine(Color.White.copy(.075f),Offset(0f,y),Offset(w,y))
                }
                drawPath(seam,Color.White.copy(.12f),style = Stroke(10.dp.toPx()))
                drawPath(seam,Color.White.copy(.6f),style = Stroke(1.dp.toPx()))
                val t = orbit.value
                repeat(26) { i ->
                    val x = ((i*.618f+t*.08f)%1f)*w
                    val y = (1f-(i*.371f+t)%1f)*h
                    val r = (1+i%3)*.85f*density
                    val c = Color.White.copy(.24f + .25f * (1f + sin(6.283f*t+i)))
                    drawLine(c, Offset(x-r,y),Offset(x+r,y),density)
                    drawLine(c, Offset(x,y-r),Offset(x,y+r),density)
                }
                if (celebrate && burst.value < 1f && motion) repeat(62) { i ->
                    val p = burst.value
                    val x = ((i*.618f)%1f)*w + sin(15*p+i)*w*.055f
                    val y = (p*(1.35f+i%4*.14f)-.1f-i%5*.1f)*h
                    val color = when(i%4) { 0 -> Peach; 1 -> Mint; 2 -> Iris; else -> Gold }
                    drawLine(color,Offset(x,y),Offset(x+cos(i+20*p)*8*density,y+4*density),3*density)
                }
            }
        })
        content()
    }
}

@Composable
internal fun RivalFace(mine: Boolean, diameter: Dp, mood: PipMood = PipMood.IDLE, mascot: String = "", animateFace: Boolean = true) {
    val color = if (mine) Mint else Peach
    Box(Modifier.size(diameter).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val d = size.minDimension
            drawCircle(color.copy(.13f), d*.46f)
            drawArc(color.copy(.65f), if (mine) 133f else -64f, 111f, false,
                Offset(.04f*d,.04f*d), Size(.92f*d,.92f*d), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            drawOval(Night.copy(.52f), Offset(.12f*d,.83f*d), Size(.76f*d,.13f*d))
            drawOval(color, Offset(.12f*d,.83f*d), Size(.76f*d,.13f*d),style = Stroke(1.5.dp.toPx()))
        }
        val visibleMascot = when {
            mascot.isBlank() -> if (mine) "mascot_pip" else "mascot_mochi"
            !mine && com.example.data.model.GameCatalog.isDeveloperMascot(mascot) -> "mascot_pip"
            !com.example.data.model.GameCatalog.isMascotEnabled(mascot) -> "mascot_pip"
            else -> mascot
        }
        MascotAvatar2D(visibleMascot, mood = mood, size = diameter*.96f,
            animated = diameter >= 70.dp && animateFace && !LocalBatterySaver.current, modifier = Modifier.graphicsLayer { rotationZ = if (mine) 7f else -7f })
    }
}

@Composable
internal fun FaceOff(size: Dp, mine: String, peer: String, center: @Composable () -> Unit = {
    Box(Modifier.size(48.dp).graphicsLayer { rotationZ = -9f }.background(Gold,CircleShape),
        contentAlignment = Alignment.Center) { Headline("VS",22,Night) }
}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        RivalFace(true,size,PipMood.FOCUSED,mine)
        center()
        RivalFace(false,size,PipMood.FOCUSED,peer)
    }
}

@Composable
fun RivalsCard(entry: RivalsEntry, mascot: String) {
    val open = entry.open
    val action = if (open != null) Modifier.clickable(role = Role.Button, onClick = open)
        else Modifier.semantics { disabled() }
    Arena(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).then(action)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Caption("ONLINE   /   1V1",Mint)
                Headline("Potato Rivals",26)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.label, color = if (open == null) Mist else Color.White, fontWeight = FontWeight.Bold)
                    if (open != null) Icon(Icons.Rounded.ChevronRight,null,tint = Mint)
                }
            }
            Box(Modifier.width(116.dp).height(98.dp)) {
                Box(Modifier.align(Alignment.TopEnd)) { RivalFace(false,74.dp) }
                Box(Modifier.align(Alignment.BottomStart)) { RivalFace(true,80.dp,PipMood.CHEER,mascot, animateFace = false) }
            }
        }
    }
}

@Composable
fun RivalsAccessDialog(
    online: Boolean, guest: Boolean, mascot: String,
    signUp: () -> Unit, signIn: () -> Unit, splitDuel: () -> Unit, dismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = dismiss) {
        Arena(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Caption("POTATO RIVALS", Mint)
                    RoundAction(Icons.Rounded.Close, "Close", onClick = dismiss)
                }
                FaceOff(72.dp, mascot, "")
                Headline(if (online) "Play a friend online" else "You’re offline", 23)
                Text(when {
                    !guest && !online -> "Reconnect to play a friend online. You can still play together on this phone."
                    !online -> "Online duels need an internet connection and a verified account. Play together on this phone while offline."
                    guest -> "Use a verified account to add a friend and send a challenge. Rivals is currently invite-only."
                    else -> "Verify your email to challenge a friend."
                }, color = Mist, fontFamily = OutfitFontFamily, fontSize = 15.sp, lineHeight = 21.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (online && guest) {
                    RivalButton("Create account", Icons.Rounded.Person, Modifier.fillMaxWidth(), onClick = signUp)
                    RivalButton("Sign in", Icons.Rounded.ChevronRight, Modifier.fillMaxWidth(), Panel, onClick = signIn)
                } else if (online) {
                    RivalButton("Verify email", Icons.Rounded.ChevronRight, Modifier.fillMaxWidth(), onClick = signIn)
                } else {
                    RivalButton("Split-Screen Duel", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth(), onClick = splitDuel)
                }
                TextButton(onClick = dismiss) { Text("Back to games", color = Mint) }
            }
        }
    }
}
