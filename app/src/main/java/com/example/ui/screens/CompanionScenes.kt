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

internal enum class BondWorld(val title: String, top: Long, glow: Long, light: Long) {
    RUN("Ember Ridge", 0xff231538, 0xffba4665, 0xffffbf62),
    CLOUD("Peach Cloud Sea", 0xff462864, 0xffdd739d, 0xffffddbc),
    OWL("Brass Observatory", 0xff121a38, 0xff306375, 0xffffd57d),
    REEF("Glow Reef", 0xff051837, 0xff075687, 0xff48ffe3),
    PIXEL("Arcade Afterglow", 0xff1d103e, 0xff8231ba, 0xffff659d),
    ICE("Northern Passage", 0xff091537, 0xff285dac, 0xff5ef9e7),
    PINES("Whispering Pines", 0xff140f30, 0xff754eae, 0xff9df1ff),
    LOTUS("Solstice Garden", 0xff551943, 0xffe65b55, 0xffffdd72),
    SAGE("Cloudbound Peaks", 0xff312343, 0xffab4038, 0xffffbc49),
    VOID("Event Horizon", 0xff090728, 0xff492799, 0xff68fff5),
    TRACK("Midnight Apex", 0xff101335, 0xff30268e, 0xffbcff68),
    ROOF("Neon Overpass", 0xff111344, 0xff3d3bd5, 0xff35fbff),
    WISH("Lantern Grove", 0xff421638, 0xffa03254, 0xffffa965);

    val top = Color(top)
    val glow = Color(glow)
    val light = Color(light)
}

internal fun skyFor(id: String): BondWorld = when (id) {
    "mascot_mochi" -> BondWorld.CLOUD
    "mascot_kibo" -> BondWorld.OWL
    "mascot_astro" -> BondWorld.REEF
    "mascot_bloop" -> BondWorld.PIXEL
    GameCatalog.FROST_QUEEN_MASCOT_ID -> BondWorld.ICE
    GameCatalog.RUNE_MASCOT_ID -> BondWorld.PINES
    GameCatalog.AURELIA_MASCOT_ID -> BondWorld.LOTUS
    GameCatalog.WUKONG_MASCOT_ID -> BondWorld.SAGE
    GameCatalog.REI_MASCOT_ID -> BondWorld.VOID
    GameCatalog.VESPA_MASCOT_ID -> BondWorld.TRACK
    GameCatalog.RIO_MASCOT_ID -> BondWorld.ROOF
    GameCatalog.AKARI_MASCOT_ID -> BondWorld.WISH
    else -> BondWorld.RUN
}

// Static illustrations have their own draw node. Only the particle layer reads the clock.
private fun DrawScope.paintWorld(sky: BondWorld, banner: Boolean) {
    val w = size.width
    val h = size.height
    val unit = min(h, w * .58f)
    val ink = Color(0xff10132c)
    val gold = Color(0xffffdc98)
    val light = sky.light
    val focus = Offset(w * (if (banner) .78f else .22f), h * .30f)
    val r = unit * .126f
    fun point(x: Float, y: Float) = Offset(x*w, y*h)
    fun glow(p: Offset, radius: Float, color: Color) {
        drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), p, radius), radius, p)
    }
    fun oval(p: Offset, rx: Float, ry: Float, color: Color) {
        drawOval(color, p - Offset(rx, ry), Size(rx*2, ry*2))
    }
    fun polygon(color: Color, a: Offset, b: Offset, c: Offset, d: Offset? = null, e: Offset? = null) {
        drawPath(Path().apply {
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(c.x, c.y)
            if (d != null) lineTo(d.x, d.y)
            if (e != null) lineTo(e.x, e.y)
            close()
        }, color)
    }
    drawRect(Brush.verticalGradient(listOf(sky.top, sky.glow, light), endY = h*.87f))
    glow(focus, r*3.3f, light.copy(alpha=.47f))
    when (sky) {
        BondWorld.VOID -> rotate(-19f, focus) {
            for (i in 1..6) {
                val rx = r*(1.6f+i*.32f)
                val ry = r*(.16f+i*.064f)
                drawOval(light.copy(alpha=.72f-i*.10f), focus-Offset(rx,ry), Size(2*rx,2*ry), style=Stroke(.9.dp.toPx()))
            }
            drawCircle(light, r*1.12f, focus)
            drawCircle(Color(0xff100525), r*1.04f, focus)
            oval(focus, r*2.65f, r*.12f, light)
            oval(focus, r*2.1f, r*.045f, Color.White)
            drawCircle(gold, r*.14f, focus+Offset(-1.86f*r,-.36f*r))
        }
        BondWorld.CLOUD -> {
            drawCircle(gold, r, focus)
            for (layer in 0..2) for (i in -1..12) {
                val p = point(i*.09f, .52f+.14f*layer+.09f*sin(i*1.52f+layer))
                val c = lerp(light, sky.glow, layer*.34f)
                oval(p, .11f*w, h*.145f, c)
                oval(p-Offset(.018f*w,.08f*h), .045f*w, .11f*h, c)
            }
        }
        BondWorld.REEF -> {
            for (i in 0..7) {
                val x = i*.18f
                polygon(light.copy(alpha=.10f), point(x,0f), point(x+.045f,0f), point(x-.12f,.8f), point(x-.26f,.8f))
            }
            for (i in 0..6) {
                val p = point(.067f+i*.146f,.23f+.22f*abs(sin(i*4f)))
                val a = r*(.28f+.16f*(i%3))
                glow(p, a*2.5f, light.copy(alpha=.54f))
                for (j in -2..2) drawLine(light.copy(alpha=.68f),p+Offset(j*a*.36f,0f),p+Offset((j*.36f-.3f)*a,a*(1.9f-.35f*abs(j))),1.dp.toPx())
                drawArc(light,180f,180f,true,p-Offset(a,a),Size(2*a,2*a))
            }
        }
        BondWorld.OWL -> {
            for (i in 1..3) drawCircle(gold.copy(alpha=.65f), r*i*.67f, focus, style=Stroke(.7.dp.toPx()))
            for (i in 0..35) rotate(i*10f,focus) {
                drawLine(gold,focus+Offset(0f,-2*r),focus+Offset(0f,if(i%3==0) -1.77f*r else -1.91f*r),1.dp.toPx())
            }
            drawCircle(gold, r*.29f, focus)
            drawCircle(gold, r*.14f, focus+Offset(.8f*r,-1.07f*r))
            val dome = point(if(banner) .26f else .78f,.53f)
            drawCircle(ink, r*1.43f, dome)
            drawRect(ink,dome-Offset(1.5f*r,0f),Size(3*r,h))
            drawLine(ink,dome,dome+Offset(1.66f*r,-1.65f*r),r*.44f)
            for(i in -2..2) drawLine(gold,dome+Offset(i*.52f*r,0f),dome+Offset(i*.52f*r,.44f*r),.14f*r)
        }
        BondWorld.LOTUS -> {
            for (i in 0..23) rotate(i*15f,focus) {
                drawLine(light.copy(alpha=.36f),focus,focus+Offset(0f,-r*2.2f),1.dp.toPx())
            }
            drawCircle(gold,r,focus)
            for (i in 0..5) {
                val base = point(.06f+.18f*i,.57f+.09f*cos(i*2f))
                for (j in -3..3) rotate(j*23f,base) {
                    val len = r*(1.56f-.19f*abs(j))
                    oval(base-Offset(0f,len*.5f),r*.26f,len*.5f,lerp(light,sky.glow,abs(j)*.23f))
                }
                oval(base,r*.9f,r*.09f,gold)
            }
        }
        BondWorld.WISH -> {
            val branch = Path().apply {
                moveTo(0f,h*.03f)
                quadraticTo(w*.48f,h*.38f,w,0f)
            }
            drawPath(branch,ink,style=Stroke(2.dp.toPx()))
            for(i in 0..8) {
                val x = .056f+.112f*i
                val p = point(x,.25f+.16f*abs(sin(i*7f)))
                val a = r*(.27f+.07f*(i%3))
                drawLine(ink,point(x,.03f*(1-x)+.72f*x*(1-x)),p,1.dp.toPx())
                drawLine(gold,p,p+Offset(0f,2*a),1.dp.toPx())
                glow(p,3*a,light.copy(alpha=.65f))
                drawRoundRect(Color(0xffff5147),p-Offset(a,a*1.3f),Size(2*a,2.6f*a),CornerRadius(a*.8f))
                oval(p,a*.6f,a*1.18f,gold)
                for(j in listOf(-1,1)) drawLine(ink,p+Offset(-.61f*a,j*1.28f*a),p+Offset(.61f*a,j*1.28f*a),2.dp.toPx())
            }
        }
        BondWorld.TRACK -> {
            val track = Path().apply {
                moveTo(w*.15f,h*1.2f)
                cubicTo(-w*.1f,h*.27f,w*1.21f,h*.65f,w*.72f,h*.17f)
            }
            for ((width,c) in listOf(.19f to sky.glow, .151f to light, .128f to ink, .009f to Color.White)) {
                drawPath(track,c,style=Stroke(width*h))
            }
            for (i in 0..3) {
                val p = point(.08f+i*.065f,.27f)
                val end = p+Offset(.06f*h,0f)
                drawLine(light,p-Offset(0f,.06f*h),end,3.dp.toPx())
                drawLine(light,p+Offset(0f,.06f*h),end,3.dp.toPx())
            }
        }
        BondWorld.PIXEL, BondWorld.ROOF -> {
            val pixel = sky == BondWorld.PIXEL
            if (pixel) {
                for(i in -6..6) {
                    val dx = sqrt(49f-i*i)*r*.21f
                    drawRect(lerp(gold,light,(i+6)/12f),focus+Offset(-dx,i*.21f*r),Size(2*dx,r*.16f))
                }
                for(i in -6..6) drawLine(light.copy(alpha=.5f),point(.5f,.45f),point(.5f+i*.22f,1f),1.dp.toPx())
            } else {
                for (i in 0..4) drawLine(if(i%2==0) light else Color(0xffff58bb),
                    point(.33f,.52f+i*.031f),point(1f,.01f+i*.035f),h*.024f)
            }
            for(i in 0..20) {
                val x = i*.05f
                val y = if(pixel) .37f+((i*7)%5)*.05f else .32f+.27f*abs(sin(i*3.8f))
                drawRect(ink,point(x,y),Size(w*.048f,h*.42f))
                for(j in 1..4) drawRect(light.copy(alpha=.72f),point(x+.008f,y+j*.046f),Size(w*.023f,h*.014f))
            }
            if(!pixel) {
                drawLine(ink,point(0f,.48f),point(1f,.64f),h*.09f)
                drawLine(light,point(0f,.435f),point(1f,.595f),2.dp.toPx())
            }
        }
        BondWorld.PINES -> {
            glow(focus, r * 2.5f, sky.glow)
            drawCircle(gold, r, focus)
            drawCircle(sky.top, r * .88f, focus + Offset(.32f*r, -.18f*r))
            for (layer in 0..2) {
                val pine = lerp(sky.glow, ink, .48f + .24f * layer)
                for (i in -1..16) {
                    val x = i / 15f + .019f * layer
                    val y = .41f + .14f * layer + .10f * sin(i * 2.3f + layer)
                    val half = .044f + .012f * layer
                    drawRect(pine, point(x - half, y + .23f), Size(half * w * 2f, h))
                    for (tier in 0..2) {
                        val top = y + tier * .078f
                        val span = half * (.55f + .24f * tier)
                        polygon(pine, point(x, top), point(x - span, top + .17f), point(x + span, top + .17f))
                    }
                }
            }
            for (i in 1..9) {
                val wisp = point(i * .1f, .65f + .17f * sin(i * 4.1f))
                glow(wisp, 9.dp.toPx(), sky.light)
                drawCircle(sky.light, 1.6.dp.toPx(), wisp)
            }
        }
        BondWorld.ICE, BondWorld.SAGE, BondWorld.RUN -> {
            drawCircle(gold,r,focus)
            for (layer in 0..2) {
                val c = lerp(sky.glow,ink,.42f+.22f*layer)
                for (i in -1..7) {
                    val x = i*.17f+.052f*layer
                    val y = .34f+.14f*layer+.098f*sin(i*3.7f+layer*12f)
                    when (sky) {
                        BondWorld.ICE -> {
                            polygon(c,point(x,y),point(x+.3f,1f),point(x-.27f,1f))
                            polygon(Color.White.copy(alpha=.62f-.14f*layer),point(x,y),point(x+.061f,y+.136f),
                                point(x+.01f,y+.069f),point(x-.02f,y+.106f),point(x-.054f,y+.134f))
                        }
                        BondWorld.SAGE -> {
                            drawRoundRect(c,point(x-.05f,y),Size(w*.105f,h),CornerRadius(r*.44f))
                            oval(point(x,y+.127f),w*.09f,r*.19f,gold.copy(alpha=.56f))
                            oval(point(x+.017f,y+.11f),w*.034f,r*.32f,gold.copy(alpha=.58f))
                        }
                        else -> {
                            drawRect(c,point(x-.09f,y+.13f),Size(.2f*w,h))
                            for(j in 0..3) {
                                val u = x+j*.044f
                                val v = y+.08f*sin(i*7f+j)
                                for(k in 0..2) polygon(c,point(u,v+k*.07f),
                                    point(u-.025f-k*.009f,v+.13f+k*.07f),point(u+.025f+k*.009f,v+.13f+k*.07f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompanionLandscape(id: String, phase: State<Float>, banner: Boolean, blend: Boolean = false) {
    val sky = skyFor(id)
    Box(Modifier.fillMaxWidth().height(if (blend) 148.dp else if (banner) 88.dp else 308.dp).clipToBounds()) {
        Canvas(Modifier.matchParentSize().graphicsLayer { }) { paintWorld(sky, banner) }
        Canvas(Modifier.matchParentSize()) {
            val t = phase.value*TURN
            val w = size.width
            val h = size.height
            val sinTime = sin(t)
            if (sky == BondWorld.ICE) {
                val cosTime = cos(t)
                for (n in 0..72) {
                    val u = n / 72f
                    val y = h*(.17f+.09f*sin(u*7f+.7f*sinTime)+.042f*sin(u*11f+cosTime))
                    val length = h*(.19f+.13f*cos(u*16f+t))
                    drawLine(sky.light.copy(alpha=.055f+.034f*sin(11f*u+t)),Offset(u*w,y),
                        Offset(u*w-length*.45f,y+length),strokeWidth=w*.025f,cap=StrokeCap.Round)
                }
            }
            val bubble = if (sky == BondWorld.REEF) Stroke(.65.dp.toPx()) else null
            for(n in 1..32) {
                val x = w*((n*37)%101)/101f
                val y = h*((n*29)%61)/100f
                val b = .5f+.5f*cos(n+t*2f)
                val c = sky.light.copy(alpha=.24f+.69f*b)
                val p = Offset(x+.014f*w*sin(t+n),y+.045f*h*cos(t+n))
                val a = (1.1f+b).dp.toPx()
                when(sky) {
                    BondWorld.REEF -> drawCircle(c, a*1.5f, p, style=checkNotNull(bubble))
                    BondWorld.PIXEL -> drawRect(c, Offset(x,y), Size(a*2,a*2))
                    BondWorld.TRACK, BondWorld.ROOF, BondWorld.RUN ->
                        drawLine(c,p,p+Offset(w*.034f*b,-h*.009f),a*.62f)
                    BondWorld.LOTUS, BondWorld.WISH -> rotate(n*43f+36f*sinTime,p) {
                        drawOval(c,p-Offset(a*1.6f,a),Size(3.2f*a,2*a))
                    }
                    BondWorld.VOID -> {
                        val angle = n*2.4f+t
                        val radius = min(h,w*.58f)*(.215f+.019f*(n%8))
                        val center = Offset(w*(if(banner) .78f else .22f),h*.30f)
                        rotate(-19f,center) {
                            drawCircle(c,a*.62f,center+Offset(radius*cos(angle),radius*.2f*sin(angle)))
                        }
                    }
                    else -> drawCircle(c,a*.63f,p)
                }
            }
        }
        if (!banner) Spacer(Modifier.matchParentSize().background(
            Brush.verticalGradient(.55f to Color.Transparent, 1f to Color(0xff10152d))
        ))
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
        val ring = Stroke(width)
        val radius = size.minDimension / 2 - width / 2
        onDrawWithContent {
            drawContent()
            drawCircle(brush, radius, style = ring)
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
