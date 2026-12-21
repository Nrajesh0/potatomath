package com.example.ui.components

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.*

internal enum class ReiTrick(val duration: Int) {
    SERIOUSLY(3000), FLOAT(3600), MARBLE(3600), STOP(4000),
    BREAK(3600), PORTAL(3600), SINGULARITY(4600), SLEEP(4200)
}
internal enum class ReiMood { IDLE, FOCUS, VICTORY, OOPS, FEVER }
private val ink = Color(0xFF151321)
private val mint = Color(0xFF65FFEC)
private val skin = Color(0xFFFFD6C2)
private val gold = Color(0xFFFFCE74)
private fun Float.up(a: Float, b: Float): Float {
    val f = ((this - a) / (b - a)).coerceIn(0f, 1f)
    return f * f * (3 - 2 * f)
}

// Natural cubic-like interpolation between acting beats, with a quiet start and end.
private fun curve(t: Float, vararg k: Float): Float {
    if (t <= k[0]) return k[1]
    for (i in 2 until k.size step 2) if (t < k[i]) {
        val dt = k[i] - k[i - 2]
        val s = (t - k[i - 2]) / dt
        fun tangent(j: Int): Float {
            if (j == 0 || j == k.size - 2) return 0f
            val l = (k[j + 1] - k[j - 1]) / (k[j] - k[j - 2])
            val r = (k[j + 3] - k[j + 1]) / (k[j + 2] - k[j])
            return if (l * r <= 0) 0f else 2 * l * r / (l + r)
        }
        return k[i - 1] +
            (k[i + 1] - k[i - 1]) * s * s * (3 - 2 * s) +
            dt * s * (1 - s) * ((1 - s) * tangent(i - 2) - s * tangent(i))
    }
    return k.last()
}


internal class ReiArt(val sheet: ImageBitmap, val hat: String, color: String, val fx: String) {
    val dye = when (color) {
        "color_dev_rei_ice" -> Color(0xff92deff)
        "color_dev_rei_sun" -> Color(0xffffb486)
        "color_dev_rei_iris" -> Color(0xffcdb4ff)
        else -> null
    }?.let { ColorFilter.tint(it, BlendMode.Modulate) }
    // Overlapping round joint masks keep the elbow silhouette continuous.
    val upperArm = listOf(172f,460f).map { x ->
        Path().apply {
            moveTo(x-100,700f)
            lineTo(x+100,700f)
            lineTo(x+75,891f)
            cubicTo(x+75,988f,x-75,988f,x-75,891f)
            close()
        }
    }
    val forearm = listOf(172f,460f).map { x ->
        Path().apply {
            moveTo(x-100,1178f)
            lineTo(x+100,1178f)
            lineTo(x+78,910f)
            cubicTo(x+78,818f,x-78,818f,x-78,910f)
            close()
        }
    }
    val sweater = Path().apply {
        moveTo(835f, 130f)
        lineTo(1061f, 130f)
        lineTo(1070f, 295f)
        cubicTo(1077f,390f,1124f,436f,1086f,480f)
        lineTo(1083f,525f)
        lineTo(804f,525f)
        lineTo(805f,477f)
        cubicTo(777f,439f,821f,367f,829f,298f)
        close()
    }
}

private const val turn = 6.2831855f
private fun ray(a: Float, r: Float) = Offset(cos(a)*r, sin(a)*r)
private fun DrawScope.star(p: Offset, r: Float, c: Color) {
    drawLine(c, p-Offset(0f,r), p+Offset(0f,r), r*.23f, StrokeCap.Round)
    drawLine(c, p-Offset(r*.72f,0f), p+Offset(r*.72f,0f), r*.24f, StrokeCap.Round)
}
private fun DrawScope.orbit(p: Offset, w: Float, h: Float, c: Color, stroke: Float) {
    drawOval(c,p-Offset(w,h),Size(w*2,h*2),style=Stroke(stroke))
}
private fun DrawScope.marble(p: Offset, r: Float, time: Float) {
    if (r < 1f) return
    drawCircle(Brush.radialGradient(listOf(mint.copy(.65f),Color.Transparent),p,r*2),r*2,p)
    rotate(-24f+6*sin(time*turn/3),p) {
        orbit(p,r*1.62f,r*.39f,mint,r*.096f)
        orbit(p,r*1.82f,r*.45f,mint.copy(.42f),r*.024f)
        drawCircle(mint,r,p)
        drawCircle(Brush.radialGradient(listOf(Color(0xff33495e),Color(0xff030513),Color(0xff091023)),p-ray(1f,r*.55f),r*1.2f),r*.96f,p)
        drawCircle(Color.White,r*.12f,p-Offset(.4f*r,.66f*r))
        drawArc(Color.White,0f,180f,false,p-Offset(1.62f*r,.39f*r),Size(3.24f*r,.78f*r),style=Stroke(r*.052f))
        star(p+Offset(1.62f*r*cos(turn*time),.39f*r*sin(turn*time)),r*.17f,mint)
    }
}

// Acting beats have individual attack, follow-through and settle times.
private class Pose(val t: Float, val move: ReiTrick?, val u: Float, val mood: ReiMood) {
    fun beat(id: ReiTrick, vararg points: Float) = if (move==id) curve(u,*points) else 0f
    val breathe = sin(t*turn/3)
    val sway = sin(t*turn/6)
    val drowsy = curve(t%12,0f,0f,6.3f,0f,7.45f,1f,7.74f,.85f,8.02f,-.21f,8.56f,0f,12f,0f) *
        (if(move==null) 1f else 1-u.up(0f,.14f)+u.up(.87f,1f))
    val hipShift = 14*sway + 9*drowsy
    val nudge = beat(ReiTrick.SERIOUSLY,.12f,0f,.21f,1f,.29f,0f,.36f,1f,.47f,0f)
    val flick = beat(ReiTrick.SERIOUSLY,.31f,0f,.49f,.71f,.56f,.58f,.63f,1f,.92f,0f)
    val glare = beat(ReiTrick.SERIOUSLY,.13f,0f,.23f,.8f,.3f,.24f,.38f,1f,.66f,.85f,.91f,0f)
    val snap = beat(ReiTrick.STOP,.02f,0f,.16f,.68f,.21f,1f,.36f,0f)
    val stretch = beat(ReiTrick.STOP,.53f,0f,.71f,1f,.79f,.96f,.98f,0f)
    val freeze = beat(ReiTrick.STOP,.19f,0f,.28f,1f,.74f,1f,.91f,0f)
    val roll = beat(ReiTrick.MARBLE,.24f,0f,.32f,1f,.45f,0f)
    val caught = beat(ReiTrick.MARBLE,.58f,0f,.66f,1f,.79f,0f)
    val cross = beat(ReiTrick.FLOAT,.25f,0f,.48f,1f,.64f,1f,.81f,0f)
    val flinch = beat(ReiTrick.BREAK,.46f,0f,.56f,1f,.65f,.66f,.9f,0f)
    val landing = beat(ReiTrick.PORTAL,.77f,0f,.88f,1f,.96f,-.08f,1f,0f)
    val drift = beat(ReiTrick.FLOAT,0f,0f,.12f,0f,.42f,1f,.65f,.93f,.89f,0f,1f,0f)
    val toss = beat(ReiTrick.MARBLE,0f,0f,.08f,0f,.2f,.21f,.36f,1f,.42f,.96f,.49f,1.04f,.58f,.9f,.67f,1f,.83f,.2f,.96f,0f)
    val yawn = beat(ReiTrick.STOP,0f,0f,.16f,.04f,.42f,1f,.65f,.91f,.91f,0f)
    val poke = beat(ReiTrick.BREAK,0f,0f,.17f,.6f,.26f,1f,.36f,.56f,.45f,1f,.57f,.33f,.76f,.24f,.94f,0f)
    val fracture = beat(ReiTrick.BREAK,.44f,0f,.53f,1f,.73f,1f,.93f,0f)
    val gate = beat(ReiTrick.PORTAL,0f,0f,.23f,1f,.7f,1f,.88f,0f)
    val spin = beat(ReiTrick.PORTAL,.13f,0f,.34f,58f,.52f,184f,.75f,345f,.84f,360f)
    val fall = beat(ReiTrick.PORTAL,.31f,0f,.68f,1f)
    val nova = beat(ReiTrick.SINGULARITY,0f,0f,.22f,.12f,.47f,1f,.68f,.97f,.79f,0f)
    val reach = beat(ReiTrick.SINGULARITY,.08f,0f,.33f,.62f,.58f,.7f,.69f,.53f,.77f,1f,.96f,0f)
    val recoil = beat(ReiTrick.SINGULARITY,.67f,0f,.77f,1f,.85f,-.23f,.98f,0f)
    val spark = beat(ReiTrick.SINGULARITY,.74f,0f,.79f,1f,.92f,0f)
    val nap = beat(ReiTrick.SLEEP,0f,0f,.13f,.03f,.43f,1f,.72f,.98f,.98f,0f)
    val lift = drift+gate+nap+nova*.85f
    val bend = when(move) {
        ReiTrick.PORTAL -> beat(ReiTrick.PORTAL,0f,0f,.1f,1f,.26f,0f,.78f,0f,.88f,2.1f,1f,0f)
        ReiTrick.FLOAT, ReiTrick.SLEEP ->
            curve(u,0f,0f,.1f,1f,.23f,0f,.79f,0f,.91f,.8f,1f,0f)
        else -> 0f
    }
    val lean = -1.7f*sway + 2*drowsy + -5*flick + 2*nudge - 8*flinch + 8*toss - 6*yawn + 17*poke - 5*reach + 9*recoil + breathe*1.1f
    val tilt = spin + 1.5f*landing - (51+5*breathe)*drift - 62*nap + 3*nova
    val look = beat(ReiTrick.MARBLE,0f,0f,.18f,1f,.75f,1f,.98f,0f) +
        beat(ReiTrick.BREAK,0f,0f,.14f,1f,.75f,.83f,.96f,0f)
    val nod = 8*drowsy + 2*sway + 5*glare + 6*nudge - 8*flinch + 5*caught + look*7 - 9*yawn + 14*nap - 7*drift - 9*reach + 5*bend
    val phase = t*turn/6
    val orbitPoint = Offset(501*cos(phase)+23*sin(phase*3),36+129*sin(phase)+30*sin(phase*4))
    val zoom = 1-.25f*gate-.17f*drift-.12f*nap-.08f*nova
    val offset = Offset(77*drift+75*nap-86*poke,-62*lift+17*lift*breathe)
    fun local(point: Offset): Offset {
        val hip = Offset(hipShift,242+12*bend+62*landing+7*breathe+6*drowsy)
        return ((point-offset).swivel(-tilt)/zoom-hip).swivel(-lean)
    }
    fun world(point: Offset): Offset {
        val hip = Offset(hipShift,242+12*bend+62*landing+7*breathe+6*drowsy)
        return offset + (hip+point.swivel(lean)).swivel(tilt)*zoom
    }
    val shut = maxOf(drowsy.up(.22f,.83f), nap, (yawn*1.48f).coerceAtMost(1f),
        1-(abs(t%3-1.65f)).up(.016f,.104f),if(mood==ReiMood.VICTORY) 1f else 0f)
}

private fun DrawScope.sprite(a: ReiArt,x:Int,y:Int,w:Int,h:Int,dye:Boolean=false) {
    drawImage(a.sheet,IntOffset(x,y),IntSize(w,h),IntOffset(x,y),IntSize(w,h),
        colorFilter=if(dye) a.dye else null,filterQuality=FilterQuality.Low)
}

private fun DrawScope.face(a: ReiArt, m: Pose) = with(m) {
    // Work in portrait coordinates, with the pivot immediately under the chin.
    translate(-365f+look*13, -577f) {
        rotate(nod+1.6f*breathe,Offset(365f,577f)) {
            // The crown and the two flyaways settle independently. Keep the
            // portrait below the hairline at its original scale.
            val wind = 2*sin(t*turn/3-.7f) + 6*gate - 4*drift + 6*recoil
            rotate(wind,Offset(370f,126f)) { sprite(a,280,8,200,127) }
            sprite(a,20,107,260,485)
            sprite(a,280,126,200,466)
            sprite(a,480,107,198,485)
            val rim = Color(0xff393045)
            for(side in listOf(-1f,1f)) {
                val x = if(side<0) 95f else 608f
                val flutter = 11*sin(t*turn/2+side)+wind*2-38*nova
                val lock = Path().apply {
                    moveTo(x,326f)
                    quadraticTo(x+side*18,410f+flutter,x+side*79,356f+flutter)
                    quadraticTo(x+side*21,423f+flutter,x-side*10,350f)
                }
                drawPath(lock,rim)
                drawPath(lock,if(nova>.1f) mint.copy(nova*.65f) else ink,style=Stroke(2f))
            }
            for (s in listOf(-1f,1f)) {
                val eye = Offset(368f+s*83,470f)
                val closed = maxOf(shut,if(s<0) (glare*1.42f).coerceAtMost(1f) else 0f)
                if (closed>0) {
                    val mask = Path().apply {
                        moveTo(eye.x-60,434f)
                        lineTo(eye.x+60,434f)
                        quadraticTo(eye.x+59,504f,eye.x+23,505f)
                        lineTo(eye.x-28,505f)
                        quadraticTo(eye.x-58,506f,eye.x-60,434f)
                    }
                    val lid = 432f+75f*closed
                    clipRect(eye.x-64f,430f,eye.x+64f,lid) {
                        drawPath(mask,Brush.verticalGradient(listOf(Color(0xffffd7c9),Color(0xffffdfd2)),438f,505f))
                    }
                    drawArc(ink.copy(closed.up(.04f,.22f)),12f,156f,false,eye-Offset(46f,46f-27*closed),Size(92f,32f),style=Stroke(8f,cap=StrokeCap.Round))
                }
                if(nova>0 || mood==ReiMood.FEVER) {
                    val f = (if(mood==ReiMood.FEVER) 1f else nova)*(1-closed)
                    drawCircle(mint.copy(.4f*f),31f,eye)
                    star(eye,24*f,Color.White.copy(f))
                }
            }
            if(flinch>0f) {
                for(s in listOf(-1f,1f))
                    drawOval(Color(0xffff6579).copy(.26f*flinch), Offset(329+s*98,501f),Size(74f,29f))
            }
            val gap = maxOf(flinch*.54f,yawn,glare*.3f,gate*.48f,if(mood==ReiMood.OOPS) .6f else 0f)
            if(gap>.01f) {
                drawOval(Color(0xff773748),Offset(357f-12*gap,524f-17*gap),Size(26+24*gap,5+39*gap))
                drawCircle(Color(0xffed9291),8*gap,Offset(370f,527+12*gap))
            }
            if(a.hat=="hat_dev_rei_star") {
                star(Offset(151f,330f),46f,gold)
                star(Offset(201f,296f),26f,Color.White)
            }
            if(a.hat=="hat_dev_rei_orbit") {
                orbit(Offset(352f,91f),206f,45f,mint,7f)
                drawCircle(gold,20f,Offset(352+206*cos(t*turn/3),91+45*sin(t*turn/3)))
            }
        }
    }
}

private fun DrawScope.leg(a: ReiArt, m: Pose, s: Float) = with(m) {
    val x = if(s<0) 790 else 1080
    val src = if(s<0) 690 else 981
    val knee = Offset(x.toFloat(),890f)
    val hip = Offset(x.toFloat(),700f)
    val thigh = -s*18*landing + hipShift*.11f -s*(7+11*bend) - drift*(68+16*s+7*breathe) - nap*(94+10*s) - gate*(31+s*38) - nova*(14+s*10)
    val shin = 42*s*cross - s*3*landing + hipShift*.114f + s*(4+11*bend) + drift*(24+18*s-10*breathe) + nap*42 + gate*36 + nova*12
    translate(s*82-x, -700f) {
        rotate(thigh,hip) {
            drawCircle(Color(0xff262332),80f,knee)
            sprite(a,src,660,200,244)
            rotate(shin-thigh,knee) {
                sprite(a,src,888,200,218)
                rotate(-s*19*landing,Offset(x.toFloat(),1101f)) {
                    scale(1.095f,1.04f,Offset(x.toFloat(),1100f)) {
                        sprite(a,src,1098,200,139)
                    }
                }
            }
        }
    }
}

private fun DrawScope.shatter(origin: Offset, f: Float) {
    repeat(8) { i ->
        var p = origin
        repeat(5) { j ->
            val angle = i*turn/8 + sin(i+j*4f)*.5f
            val q = p + ray(angle,(if(i in 3..5) 29f else 58f)*f)
            drawLine(Color(0xffb480ff).copy(.46f*f),p,q,19f)
            drawLine(Color.White.copy(f),p,q,5f)
            if(j==2) drawLine(Color(0xffe7c7ff).copy(f),q,q+ray(angle+1,52*f),6f)
            p=q
        }
    }
    star(origin,62*f,Color.White)
}

// Angles are measured from the hanging arm. The elbow leads, then the wrist
// turns and the fingers open. Keep the hand anchored to the end of the cuff.
private fun Offset.swivel(degrees: Float): Offset {
    val a = degrees * turn / 360
    return Offset(x*cos(a)-y*sin(a), x*sin(a)+y*cos(a))
}

private class Gesture(m: Pose, val side: Float) {
    val right = side > 0
    val upper: Float
    val lower: Float
    val wrist: Float
    val free: Float
    val curl: Float
    val spread: Float
    val pointing: Float
    val shoulder: Offset
    val elbow: Offset
    val cuff: Offset
    val tip: Offset

    init {
        with(m) {
            val sign = side
            val liftHand = if (right) toss + poke else 0f
            val cover = if (right) yawn else 0f
            val cast = if (right) 0f else reach
            val shrug = if (right) 0f else flick+snap
            val pull = if (right) 0f else recoil
            val extension = if(right) 0f else stretch
            val active = maxOf(extension,liftHand, cover, cast, nap, gate, drift, shrug).coerceAtMost(1f)
            free = active.up(.004f,.43f)
            val out = free * (1-active)
            // The wrist trails the elbow before the fingertip locks to its target.
            val lag = when (move) {
                ReiTrick.MARBLE -> if (right) curve(u,.14f,0f,.25f,21f,.36f,0f,.68f,0f,.8f,-13f,.9f,0f) else 0f
                ReiTrick.BREAK -> if (right) curve(u,0f,0f,.15f,16f,.36f,-9f,.44f,0f,.66f,0f,.76f,-14f,.84f,0f) else 0f
                ReiTrick.STOP -> if (right) curve(u,.1f,0f,.28f,-19f,.42f,0f,.68f,0f,.8f,12f,.91f,0f) else 0f
                else -> sign*out*15
            }
            val release = beat(ReiTrick.MARBLE,.39f,0f,.5f,1f,.62f,0f)
            val follow = beat(ReiTrick.BREAK,.16f,0f,.26f,1f,.35f,0f,.45f,1f,.55f,0f)
            val wind = beat(ReiTrick.PORTAL,.2f,0f,.42f,1f,.64f,-1f,.79f,0f)
            val rest = nap * (if(right) 1f else nap)
            upper = -sign*(13 + breathe + 17*out + 86*drift + 61*gate +
                39*rest + 34*liftHand + 39*cast + 35*shrug + 121*extension) +
                29*cover + 12*wind + 14*pull - (if(right) 10*follow else 0f)
            lower = sign*(12 + 2*breathe - 11*out - 203*drift - 105*gate +
                (if(right) 103 else 47)*rest - 157*cast + 39*pull - 126*shrug - 173*extension) +
                150*cover + 20*wind - (if(right) 154*toss - 23*roll + 9*release + 106*poke + 14*follow else 0f)
            wrist = lower + lag + sign*(12*out + 18*drift + 11*gate + 16*rest +
                33*cast - 33*pull - 24*shrug) +
                (if(right) -38*toss + 10*release + 8*poke - 10*follow else 0f)
            pointing = maxOf(liftHand.up(.24f,.84f)*(1-roll),shrug.up(.68f,1f))
            curl = (.36f + .6f*pointing + .96f*pull + .35f*drift + .32f*shrug -
                .32f*gate - .29f*cover - .25f*cast - .21f*shrug).coerceIn(0f,1f)
            spread = (.15f + .85f*gate + .62f*cast + .48f*shrug - .7f*pull).coerceIn(0f,1f)
            shoulder = Offset(119*sign, -230 - 26*cover - 14*shrug - 25*out)
            elbow = shoulder + Offset(0f,122f).swivel(upper)
            cuff = elbow + Offset(0f,161f).swivel(lower)
            tip = cuff + Offset(-22*sign,103f).swivel(wrist)
        }
    }
}

// Draw the palm and tapered fingers as a continuous silhouette, then add
// interior knuckles. Local +Y runs from the cuff toward the fingertips.
private fun DrawScope.hand(g: Gesture) = with(g) {
    val line = Color(0xff552f34)
    val shadow = Color(0xffe99e8c)
    translate(cuff.x,cuff.y) {
        rotate(wrist,Offset.Zero) {
            scale(side,1f,Offset.Zero) {
                fun digit(i: Int, outline: Boolean) {
                    val index = i==0
                    val bend = if(index) curl*(1-pointing) else curl
                    val x = -22f + i*15
                    val a = Offset(x,43f)
                    val length = when(i) { 0 -> 53f+7*pointing; 1 -> 57f; 2 -> 51f; else -> 40f }
                    val fan = spread*(i-1.5f)*11*(if(index) 1-pointing else 1f)
                    val joint = a + Offset(fan*.6f,length*(.53f-.32f*bend))
                    val end = a + Offset(fan-4*bend,length*(1-.92f*bend))
                    val width = (if(i==3) 13f else 15f) + if(outline) 5f else 0f
                    val c = if(outline) line else lerp(skin,shadow,bend*.38f)
                    drawLine(c,a,joint,width,StrokeCap.Round)
                    drawLine(c,joint,end,width-1,StrokeCap.Round)
                    if(!outline && i>0) {
                        drawLine(shadow,a-Offset(7f,-7f),end-Offset(7f,0f),1.8f,StrokeCap.Round)
                    }
                }
                fun palm(outline: Boolean) {
                    val c = if(outline) line else skin
                    val k = if(outline) 5f else 0f
                    drawLine(c,Offset(0f,-7f),Offset(0f,26f),50f+k,StrokeCap.Round)
                    drawLine(c,Offset(-5f,28f),Offset(5f,28f),57f+k,StrokeCap.Round)
                    for(i in 3 downTo 0) digit(i,outline)
                    val base = Offset(-24f,12f)
                    val knuckle = Offset(-42f-9*spread,27f)
                    val end = Offset(-47f+29*curl-16*spread,49f-8*curl)
                    drawLine(c,base,knuckle,23f+k,StrokeCap.Round)
                    drawLine(c,knuckle,end,20f+k,StrokeCap.Round)
                    if(!outline) drawLine(shadow,knuckle+Offset(9f,0f),end+Offset(8f,0f),2.3f)
                }
                palm(true)
                palm(false)
            }
        }
    }
}

private fun DrawScope.sleeve(a: ReiArt, g: Gesture, upperPart: Boolean) = with(g) {
    val x = if(right) 460f else 172f
    val src = if(right) 371 else 70
    val index = if(right) 1 else 0
    translate(elbow.x-x,elbow.y-901f) {
        val pivot = Offset(x,901f)
        rotate(if(upperPart) upper else lower,pivot) {
            if(upperPart) {
                clipPath(a.upperArm[index]) { sprite(a,src,711,190,245,true) }
            } else {
                clipPath(a.forearm[index]) { sprite(a,src,825,190,239,true) }
            }
        }
    }
}

private fun DrawScope.forearm(a: ReiArt, g: Gesture) {
    // A pocket opening stays put as the hand withdraws.
    if(g.free < 1f) {
        val edge = Offset(119*g.side,83f)
        val angle = 18f*g.side
        rotate(angle,edge) {
            clipRect(-800f,-900f,800f,edge.y+150*g.free) {
                rotate(-angle,edge) { hand(g) }
            }
            val seam = Offset(43f,0f)
            drawLine(ink.copy(1-g.free),edge-seam,edge+seam,9f,StrokeCap.Round)
            drawLine(Color(0xff514861).copy(1-g.free),edge-seam+Offset(0f,6f),edge+seam+Offset(0f,6f),4f)
        }
    } else hand(g)
    sleeve(a,g,false)
}

private fun DrawScope.character(a: ReiArt,m: Pose) = with(m) {
    val left = Gesture(m,-1f)
    val right = Gesture(m,1f)
    translate(hipShift,242f+12*bend+62*landing) {
        drawOval(Color(0xff2b2636),Offset(-145f,-45f),Size(290f,160f))
        scale(1f,.895f,Offset.Zero) {
            leg(a,m,-1f)
            leg(a,m,1f)
        }
        translate(0f,7*breathe+6*drowsy) {
            rotate(lean,Offset.Zero) {
                sleeve(a,left,true)
                sleeve(a,right,true)
                drawRoundRect(skin,Offset(-48f,-359f),Size(96f,93f),CornerRadius(34f))
                scale(1.045f+.016f*sin(t*turn/3-.6f),1f-.024f*breathe-.046f*lift,Offset(0f,-300f)) {
                    translate(-950f,-459f) {
                        clipPath(a.sweater) {
                            sprite(a,715,131,470,398,true)
                            val hue = when {
                                yawn>0 -> gold
                                fracture>0 -> Color(0xffcd86ff)
                                else -> mint
                            }
                            val light = maxOf(yawn,fracture,nova,gate,nap,toss*.62f)
                            if(light>0) {
                                val source = Offset(if(nap>0) 820f else 1090f,350f)
                                drawCircle(Brush.radialGradient(listOf(hue.copy(.47f*light),Color.Transparent),source,221f),221f,source)
                            }
                        }
                    }
                }
                if(nap>0) {
                    val cuddle = nap.up(0f,.68f)
                    val from = local(orbitPoint)
                    val target = Offset(-42f,-196f+8*breathe)
                    val center = from*(1-cuddle)+target*cuddle-Offset(0f,322*cuddle*(1-cuddle))
                    marble(center,56+78*nap,t)
                }
                if(move==ReiTrick.FLOAT) {
                    forearm(a,left)
                    forearm(a,right)
                }
                translate(0f,-327f) { scale(1.16f,1.13f,Offset.Zero) { face(a,m) } }
                if(move!=ReiTrick.FLOAT) {
                    forearm(a,left)
                    forearm(a,right)
                }
                
            }
        }
    }
}

private fun DrawScope.scene(a: ReiArt,m: Pose) = with(m) {
    if(a.fx=="fx_dev_rei_dust") repeat(25) {
        star(Offset(it*499%1220-610f,630f-(it*197+t*105)%1260),9+5*sin(t*turn+it),mint)
    }
    if(a.fx=="fx_dev_rei_rings") repeat(2) {
        val f=(t*.5f+it*.5f)%1
        orbit(Offset(0f,624f),160+370*f,30+80*f,Color(0xffc0abff).copy(1-f),5f)
    }
    drawOval(ink.copy(.5f-.4f*lift),Offset(-246f,690f),Size(492f,63f))
    if(freeze>0) {
        val c=Offset(0f,-133f)
        val r=565*freeze
        // The field arrests just after the snap and accelerates out of it.
        val clockTime = min(u,.23f) + max(0f,u-.74f)
        repeat(27) {
            val x = 44f*(it*17%29)-610
            val y = (it*217f + 1470*clockTime)%1370-685
            star(Offset(x,y),freeze*(9+it%4*4),gold)
        }
        for (i in 0..1) {
            val angle = clockTime*(if(i==0) 8f else 18f) - 1f
            drawLine(gold.copy(freeze),c,c+ray(angle,r*(.74f+.17f*i)),8f)
        }
        orbit(c,r,r,gold.copy(freeze),10f)
        orbit(c,r*.93f,r*.93f,gold.copy(freeze),4f)
        repeat(60) {
            val angle=it*turn/60 + (1-freeze)*.5f
            drawLine(gold.copy(freeze),c+ray(angle,r*.99f),c+ray(angle,r*(if(it%5==0) .8f else .91f)),if(it%5==0) 14f else 4f)
        }
        repeat(12) { star(c+ray(turn*it/12,610f),25*freeze,gold) }
    }
    val palm = Gesture(m,-1f)
    val palmWorld = m.world(palm.cuff + Offset(0f,48f).swivel(palm.wrist))
    val returnDot = beat(ReiTrick.SINGULARITY,.765f,1f,.82f,1f,.98f,0f)
    val collapse = beat(ReiTrick.SINGULARITY,.6f,0f,.78f,1f,.93f,1f,1f,0f)
    val gather = nova.up(0f,.49f)
    val approach = orbitPoint*(1-gather) + Offset(140f,-128f)*gather
    val hole = approach*(1-collapse) + palmWorld*collapse
    if(nova>0) {
        marble(hole,56+329*nova,t)
        repeat(23) {
            val angle=it*2.4f+t*turn*.5f
            val p=hole+ray(angle,(390+((it*67f + (1-u)*1060)%236))*nova)
            if(it%5==0) orbit(hole,(400+it*8)*nova,(227+it*9)*nova,mint.copy(.21f*nova),4f)
            drawLine(mint.copy(nova),p,p+ray(angle+1.6f,70*nova),7f)
        }
    }
    if (spark > 0f) {
        val flash = hole
        val radius = 562f * (u-.74f)/.18f
        orbit(flash,radius,radius,mint.copy(spark*.62f),14*spark)
        repeat(16) { i ->
            star(flash+ray(i*turn/16,radius*(.75f+.09f*(i%4))),27*spark,Color.White)
        }
    }
    if(gate>0) for (side in listOf(-1,1)) {
        val p=Offset(0f,side*645f)
        drawOval(ink,p-Offset(491*gate,61*gate),Size(982*gate,122*gate))
        orbit(p,490*gate,61*gate,mint,17*gate)
        orbit(p,540*gate,86*gate,mint.copy(.42f),6*gate)
    }
    if(drift>0) repeat(9) {
        val p=Offset((if(it%2==0) -1 else 1)*(474f+it*20),620-drift*(170+it*114+40*sin(it+t*turn/3)))
        rotate(t*90+it*54f,p) {
            drawRoundRect(Color(0xffa6bedb).copy(drift),p-Offset(17f,17f),Size(34f,34f),CornerRadius(6f))
        }
    }
    val phase=t*turn/6
    val companion = when {
        nap>0 || nova>0 -> 0f
        else -> 1-maxOf(gate,poke,spark)
    }
    val orbitPoint = m.orbitPoint
    val capture = beat(ReiTrick.MARBLE,.08f,0f,.37f,1f,.68f,1f,.96f,0f)
    val tease = beat(ReiTrick.SERIOUSLY,0f,0f,.16f,1f,.76f,1f,1f,0f)
    val dot = if(returnDot>0) palmWorld*returnDot+orbitPoint*(1-returnDot) else if (tease > 0f) {
        val cheek = world(Offset(-222f,-388f))
        val tap = cheek + Offset(-94f*(1-nudge),-30f*(1-nudge))
        val handoff = u.up(.38f,.58f)
        val contact = world(palm.tip) + Offset(-46f,-15f)
        val hit = tap*(1-handoff)+contact*handoff
        val fly = (u-.61f).coerceAtLeast(0f)
        val rebound = Offset(-278f*fly.up(0f,.16f),-1230*fly+3590*fly*fly)
        orbitPoint*(1-tease)+(hit+rebound)*tease
    } else if (capture > 0) {
        val hand = Gesture(m,1f)
        val finger = world(hand.tip + Offset(54*roll,-18*roll).swivel(hand.wrist))
        val tossHeight = beat(ReiTrick.MARBLE,.44f,0f,.54f,136f,.66f,0f)
        val goal = finger - Offset(0f,62+tossHeight)
        orbitPoint + (goal-orbitPoint)*capture - Offset(0f,520*capture*(1-capture))
    } else orbitPoint
    val front = sin(phase)>=0 || tease>.1f || capture>.12f || move==ReiTrick.SLEEP
    if(!front) marble(dot,56*companion,t)
    val zoom=m.zoom
    fun DrawScope.pass(y: Float) {
        translate(offset.x,y+offset.y) {
            rotate(tilt,Offset.Zero) {
                scale(zoom,zoom,Offset.Zero) { character(a,m) }
            }
        }
    }
    if(gate>0) {
        val edge=800-155*gate
        clipRect(-800f,-edge,800f,edge) {
            if(fall<1f) pass(1290*fall)
            if(fall>0f) pass(1290*(fall-1))
        }
    } else pass(0f)
    if (move==ReiTrick.BREAK) {
        // The fracture stays on the glass as the hand recoils.
        val contactTime = if(u<.36f) .26f else .45f
        val contact = Pose(t+(contactTime-u)*ReiTrick.BREAK.duration/1000,move,contactTime,mood)
        val origin = contact.world(Gesture(contact,1f).tip)
        val knock = beat(ReiTrick.BREAK,.24f,0f,.26f,1f,.36f,0f,.43f,0f,.46f,1f,.54f,0f)
        if(knock>0) orbit(origin,85*(1-knock),85*(1-knock),Color.White.copy(knock),7f)
        if(fracture>0) {
            shatter(origin,fracture)
            repeat(12) {
                val age=(u-.46f).coerceAtLeast(0f)
                val p=origin+ray(it*2.4f,age*713)+Offset(0f,age*age*1600)
                rotate(it*61+age*410,p) {
                    drawRect(Color(0xffb8a4ff).copy(fracture*.87f),p,Size(12f,32f))
                }
            }
        }
    }
    if(snap>0) star(world(palm.tip),snap*snap*93,gold)
    if(tease>0 || capture>0) {
        val speed = maxOf(beat(ReiTrick.SERIOUSLY,.59f,0f,.69f,1f,.83f,0f),
            beat(ReiTrick.MARBLE,.44f,0f,.5f,1f,.55f,0f))
        if(speed>0) repeat(6) {
            val trail = if(tease>0) Offset(30f,16f) else Offset(1f,21f)
            drawCircle(mint.copy(speed*(6-it)*.075f),speed*(23-it*3),dot+trail*(it+1f))
        }
    }
    if(front) marble(dot,56*companion,t)
    if(nap>0) repeat(3) {
        val p=Offset(-550f+it*83,-338f-it*73+breathe*22)
        val d=Offset(24*nap,0f)
        val h=Offset(0f,48*nap)
        drawLine(mint,p-d,p+d,10*nap)
        drawLine(mint,p+d,p-d+h,10*nap)
        drawLine(mint,p-d+h,p+d+h,10*nap)
    }
}

internal fun DrawScope.drawRei(art: ReiArt,t: Float,move: ReiTrick?,u: Float,mood: ReiMood) {
    val unit=size.minDimension/1600
    translate(center.x,center.y) {
        scale(unit,unit,Offset.Zero) { scene(art,Pose(t,move,u,mood)) }
    }
}
