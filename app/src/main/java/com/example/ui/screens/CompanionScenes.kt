package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.ui.components.LocalBatterySaver
import com.example.ui.components.rememberIsLifecycleStarted
import kotlin.math.*

private const val TURN = 6.2831855f

// Share one clock between the banner and badge. Drawing reads the phase directly.
@Composable
internal fun companionClock(list: LazyListState, enabled: Boolean = true): State<Float> {
    val active = rememberIsLifecycleStarted() && !LocalBatterySaver.current && enabled &&
        !list.isScrollInProgress
    if (!active) return remember { mutableFloatStateOf(0f) }
    val clock = rememberInfiniteTransition(label = "Companion sky")
    return clock.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "Orbital phase"
    )
}

private data class Sky(val top: Color, val glow: Color, val light: Color, val peaks: Boolean)

private fun skyFor(id: String): Sky = when (id) {
    GameCatalog.FROST_QUEEN_MASCOT_ID -> Sky(Color(0xff091537), Color(0xff285dac), Color(0xff5ef9e7), true)
    "mascot_mochi", GameCatalog.AKARI_MASCOT_ID -> Sky(Color(0xff45224a), Color(0xffc45d88), Color(0xffffd3af), true)
    "mascot_kibo", GameCatalog.CINDERELLA_MASCOT_ID -> Sky(Color(0xff161738), Color(0xff614891), Color(0xffffe5a0), true)
    "mascot_astro", GameCatalog.REI_MASCOT_ID -> Sky(Color(0xff151445), Color(0xff5646be), Color(0xff68fff5), true)
    GameCatalog.AURELIA_MASCOT_ID, GameCatalog.WUKONG_MASCOT_ID -> Sky(Color(0xff492149), Color(0xffcf584c), Color(0xffffcf54), true)
    GameCatalog.RIO_MASCOT_ID, GameCatalog.VESPA_MASCOT_ID, "mascot_bloop" ->
        Sky(Color(0xff111344), Color(0xff453097), Color(0xff69f9ff), false)
    else -> Sky(Color(0xff20164a), Color(0xffad477e), Color(0xffffc25a), false)
}

@Composable
internal fun CompanionLandscape(id: String, phase: State<Float>, banner: Boolean, blend: Boolean = false) {
    val sky = remember(id) { skyFor(id) }
    Box(Modifier.fillMaxWidth().height(if (blend) 148.dp else if (banner) 88.dp else 308.dp).clipToBounds()) {
        // Keep the skyline geometry out of the animation loop.
        Spacer(Modifier.matchParentSize().drawWithCache {
            val w = size.width
            val h = size.height
            val night = Color(0xff10152d)
            val gradient = Brush.verticalGradient(listOf(sky.top, sky.glow, sky.light), endY = h * .86f)
            val moon = Offset(w * (if (banner) .77f else .21f), h * .32f)
            val r = min(h * .14f, w * .088f)
            val halo = Brush.radialGradient(listOf(Color(0x99fff5be), Color.Transparent), moon, r * 2.6f)
            val layers = List(3) { layer ->
                val shape = Path()
                val details = Path()
                for (n in -1..(if (sky.peaks) 7 else 21)) {
                    if (sky.peaks) {
                        val x = w * (n * .18f + .04f * layer)
                        val y = h * (.39f + .113f * layer + .10f * sin(n * 3.7f + layer * 12f))
                        shape.moveTo(x, y)
                        shape.lineTo(x + w * .32f, h)
                        shape.lineTo(x - w * .27f, h)
                        shape.close()
                        details.moveTo(x, y)
                        details.lineTo(x+w*.07f, y+(h-y)*.22f)
                        details.lineTo(x+w*.018f, y+h*.044f)
                        details.lineTo(x+w*.035f, y+h*.116f)
                        details.lineTo(x-w*.024f, y+h*.066f)
                        details.lineTo(x-w*.06f, y+(h-y)*.23f)
                        details.close()
                    } else {
                        val x = w * (n * .052f - .02f * layer)
                        val y = h * (.34f + .14f * layer + .22f * abs(sin(n * 17.3f + layer)))
                        shape.addRect(Rect(x,y,x+w*.055f,h))
                        if (n%3 == 0) shape.addRect(Rect(x+w*.02f,y-.08f*h,x+w*.025f,h))
                        for (k in 1..7) for (j in 1..3) if ((j*7+k+n)%4 != 0) {
                            val left = x+j*.013f*w
                            val top = y+k*8.dp.toPx()
                            if (top < h) details.addRect(Rect(left,top,left+2.dp.toPx(),top+3.dp.toPx()))
                        }
                    }
                }
                shape to details
            }
            val fade = Brush.verticalGradient(listOf(Color.Transparent,night),h*.55f,h)
            onDrawBehind {
                drawRect(gradient)
                drawCircle(halo,r*2.6f,moon)
                drawCircle(Color(0xfffff4cf),r,moon)
                layers.forEachIndexed { index, (shape, details) ->
                    drawPath(shape,lerp(sky.glow,night,.44f+index*.22f))
                    drawPath(details,if(sky.peaks) Color.White.copy(alpha=.55f-index*.16f) else sky.light.copy(alpha=.6f))
                }
                if (!banner) drawRect(fade)
            }
        })
        Canvas(Modifier.matchParentSize()) {
            val t = phase.value*TURN
            val w = size.width
            val h = size.height
            for (n in 0..72) {
                val u = n / 72f
                val y = h*(.17f+.09f*sin(u*7f+.7f*sin(t))+.042f*sin(u*11f+cos(t)))
                val length = h*(.19f+.13f*cos(u*16f+t))
                drawLine(sky.light.copy(alpha=.055f+.034f*sin(11f*u+t)),Offset(u*w,y),
                    Offset(u*w-length*.45f,y+length),strokeWidth=w*.025f,cap=StrokeCap.Round)
            }
            for (n in 1..38) {
                val x = ((n*37)%101)/101f
                val y = ((n*29)%61)/100f
                val b = .5f+.5f*cos(n+t*2f)
                drawCircle(Color.White.copy(alpha=.28f+.62f*b),(.45f+b*.78f).dp.toPx(),Offset(w*x,h*y))
            }
            val f = (phase.value*2f)%1f
            val pos = Offset(w*(.90f-.82f*f),h*(.02f+.34f*f))
            drawLine(Color.White.copy(alpha=.8f*sin(f*3.14159f)),pos,pos+Offset(.068f*w,-.03f*h),1.dp.toPx())
        }
        if (blend) Spacer(Modifier.matchParentSize().background(
            Brush.verticalGradient(0f to Color.Transparent, .34f to Color.Transparent, .72f to sky.top.copy(alpha = .92f), 1f to sky.top)
        ))
    }
}

@Composable
internal fun HomeLandscape(id: String, phase: State<Float>, modifier: Modifier) {
    val sky = skyFor(id)
    Box(modifier.testTag("home_companion_banner").background(
        Brush.verticalGradient(0f to sky.top, .45f to sky.top, 1f to lerp(sky.top, sky.glow, .22f))
    )) {
        CompanionLandscape(id, phase, banner = true, blend = true)
    }
}

internal fun Modifier.signatureRing(id: String, accent: Color, phase: State<Float>): Modifier =
    drawWithCache {
        val sky = skyFor(id)
        val brush = Brush.sweepGradient(listOf(accent, sky.light, Color.White, sky.glow, accent))
        val width = 3.dp.toPx()
        val radius = size.minDimension / 2 - width / 2
        onDrawWithContent {
            drawContent()
            drawCircle(brush, radius, style = Stroke(width))
            badgeSpark(phase.value)
        }
    }

private fun DrawScope.badgeSpark(t: Float) {
    val p = center + Offset(cos(t*TURN),sin(t*TURN))*(size.minDimension/2-2.dp.toPx())
    drawCircle(Color.White,2.2.dp.toPx(),p)
    drawLine(Color.White,p-Offset(0f,6.dp.toPx()),p+Offset(0f,6.dp.toPx()),1.dp.toPx())
    drawLine(Color.White,p-Offset(5.dp.toPx(),0f),p+Offset(5.dp.toPx(),0f),1.dp.toPx())
}

@Composable
internal fun OrbitArt(phase: State<Float>, tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        val r = min(size.width*.38f, size.height*.48f)
        drawCircle(tint.copy(alpha=.33f),r,style=Stroke(1.dp.toPx()))
        rotate(-19f) {
            val rx = size.width*.47f
            val ry = r*.34f
            drawOval(tint.copy(alpha=.48f),center-Offset(rx,ry),Size(rx*2,ry*2),style=Stroke(1.dp.toPx()))
            val a = phase.value*TURN
            val p = center+Offset(rx*cos(a),ry*sin(a))
            drawCircle(tint.copy(alpha=.21f),10.dp.toPx(),p)
            drawCircle(Color.White,3.dp.toPx(),p)
        }
        for (i in 0..11) {
            val a = phase.value*TURN + TURN*i/12
            val p = center+Offset(r*cos(a),r*sin(a))
            drawCircle(tint,1.5.dp.toPx(),p)
            if (i%4 == 0) {
                drawCircle(tint.copy(alpha=.23f),10.dp.toPx(),p)
                drawLine(Color.White,p-Offset(0f,7.dp.toPx()),p+Offset(0f,7.dp.toPx()),2.dp.toPx())
                drawLine(Color.White,p-Offset(5.dp.toPx(),0f),p+Offset(5.dp.toPx(),0f),2.dp.toPx())
            }
        }
    }
}
