package com.example.ui.components

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.*

internal enum class RuneTrick(val duration: Int) {
    PEEK(3000), EARS(3200), GIFT(3800), CHASE(4000),
    SHELTER(3800), HOWL(4000), GUARDIAN(6800), NEST(4400)
}
internal enum class RuneMood { IDLE, FOCUS, VICTORY, OOPS, FEVER }
private val ink = Color(0xFF151321)
private val violet = Color(0xFFC894FF)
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


internal class RuneArt(
    val sheet: ImageBitmap, val pack: ImageBitmap, val guardian: ImageBitmap, val hat: String, color: String, val fx: String
) {
    val dye = when(color) {
        "color_dev_rune_ice" -> Color(0xff50bfff)
        "color_dev_rune_sun" -> Color(0xffff9161)
        "color_dev_rune_iris" -> Color(0xffb69bff)
        else -> null
    }?.let { ColorFilter.tint(it.copy(.58f), BlendMode.SrcAtop) }

    // The ear pivots sit inside the hood seam, clear of the hair and eyelids.
    val ears = listOf(
        Path().apply {
            moveTo(50f,12f); lineTo(279f,12f); lineTo(279f,113f)
            quadraticTo(159f,179f,48f,309f); close()
        },
        Path().apply {
            moveTo(352f,12f); lineTo(576f,12f); lineTo(576f,308f)
            quadraticTo(491f,207f,352f,112f); close()
        }
    )
    val gleam = Path().apply {
        moveTo(0f,-1f)
        quadraticTo(.06f,-.1f,.78f,0f)
        quadraticTo(.08f,.11f,0f,1f)
        quadraticTo(-.08f,.11f,-.78f,0f)
        quadraticTo(-.06f,-.1f,0f,-1f)
        close()
    }
    val knees = listOf(797f,1081f).map { x ->
        Path().apply {
            moveTo(x-125,1040f)
            lineTo(x+125,1040f)
            lineTo(x+108,926f)
            cubicTo(x+92,809f,x-89,809f,x-108,926f)
            close()
        }
    }
    val elbows = listOf(178f,442f).map { x ->
        Path().apply {
            moveTo(x-104,1190f); lineTo(x+104,1190f); lineTo(x+78,930f)
            cubicTo(x+76,826f,x-78,826f,x-78,930f); close()
        }
    }
    val lids = listOf(257f,398f).map { x ->
        Path().apply {
            moveTo(x-52,413f)
            quadraticTo(x,383f,x+51,415f)
            quadraticTo(x+46,470f,x,462f)
            quadraticTo(x-47,469f,x-52,413f)
        }
    }
}

private const val turn = 6.2831855f
private fun ray(angle: Float,r: Float) = Offset(cos(angle)*r,sin(angle)*r)
private fun Offset.swivel(degrees: Float): Offset {
    val a=degrees*turn/360
    return Offset(x*cos(a)-y*sin(a),x*sin(a)+y*cos(a))
}
private fun DrawScope.part(image: ImageBitmap,x:Int,y:Int,w:Int,h:Int,dye:ColorFilter?=null,alpha:Float=1f) {
    drawImage(image, IntOffset(x,y),IntSize(w,h),IntOffset(x,y),IntSize(w,h),
        alpha=alpha.coerceIn(0f,1f),colorFilter=dye,filterQuality=FilterQuality.Low)
}
private fun DrawScope.glow(p:Offset,r:Float,c:Color) {
    if(r>1) drawCircle(Brush.radialGradient(listOf(c,Color.Transparent),p,r),r,p)
}
private fun DrawScope.star(p:Offset,r:Float,c:Color) {
    if(r<.1f) return
    drawLine(c,p-Offset(0f,r),p+Offset(0f,r),r*.22f,StrokeCap.Round)
    drawLine(c,p-Offset(r*.72f,0f),p+Offset(r*.72f,0f),r*.24f,StrokeCap.Round)
}
private fun DrawScope.gleam(a:RuneArt,p:Offset,r:Float,c:Color) {
    if(r<.1f) return
    translate(p.x,p.y) { scale(r,r,Offset.Zero) { drawPath(a.gleam,c) } }
}
private fun DrawScope.heart(p:Offset,r:Float,alpha:Float) {
    if(alpha<=0) return
    val c=Color(0xffff9fc7).copy(alpha.coerceIn(0f,1f))
    drawLine(c,p-Offset(r*.44f,r*.36f),p+Offset(0f,r*.32f),r,StrokeCap.Round)
    drawLine(c,p+Offset(r*.44f,-r*.36f),p+Offset(0f,r*.32f),r,StrokeCap.Round)
}

// Each channel resolves back to the continuously running idle clock.
private class RuneAct(val t:Float,val move:RuneTrick?,val u:Float,val mood:RuneMood) {
    fun beat(id:RuneTrick,vararg keys:Float)=if(move==id) curve(u,*keys) else 0f
    val breath=sin(turn*t/3)
    val sway=sin(turn*t/6)
    val hide=beat(RuneTrick.PEEK,0f,0f,.15f,.2f,.31f,1f,.5f,.94f,.67f,.52f,.86f,-.05f,1f,0f)
    val wave=beat(RuneTrick.PEEK,.49f,0f,.71f,1f,.82f,.95f,.99f,0f)
    val tickle=beat(RuneTrick.EARS,0f,0f,.23f,1f,.41f,.76f,.59f,1f,.79f,.64f,1f,0f)
    val startle=beat(RuneTrick.EARS,.22f,0f,.285f,1f,.35f,0f,.55f,0f,.615f,1f,.711f,0f)
    val gift=beat(RuneTrick.GIFT,0f,0f,.12f,.09f,.35f,.95f,.47f,.79f,.59f,1f,.81f,.76f,1f,0f)
    val light=beat(RuneTrick.GIFT,.25f,0f,.44f,.8f,.57f,1f,.78f,.78f,.91f,0f)
    val chase=beat(RuneTrick.CHASE,0f,0f,.19f,1f,.82f,1f,1f,0f)
    val run=chase*sin(turn*u*1.5f)
    val shield=beat(RuneTrick.SHELTER,0f,0f,.21f,.18f,.35f,1f,.72f,1f,.86f,.42f,1f,0f)
    val howl=beat(RuneTrick.HOWL,0f,0f,.2f,.16f,.38f,1f,.58f,.96f,.75f,.18f,.9f,.05f,1f,0f)
    val gather=beat(RuneTrick.GUARDIAN,0f,0f,.205f,1f,.33f,.14f,.85f,.18f,1f,0f)
    val wolf=beat(RuneTrick.GUARDIAN,.245f,0f,.351f,.91f,.41f,1f,.71f,1f,.82f,0f)
    val cast=beat(RuneTrick.GUARDIAN,.175f,0f,.27f,.32f,.354f,1f,.42f,.92f,.55f,1f,.69f,.4f,.82f,0f)
    val stride=beat(RuneTrick.GUARDIAN,.15f,0f,.238f,.64f,.335f,1f,.736f,1f,.926f,0f)
    val plant=beat(RuneTrick.GUARDIAN,.22f,0f,.274f,1f,.354f,0f,.75f,0f,.81f,.72f,.92f,0f)
    val impact=beat(RuneTrick.GUARDIAN,.406f,0f,.467f,1f,.52f,-.28f,.6f,0f)
    val trust=beat(RuneTrick.GUARDIAN,.568f,0f,.706f,1f,.827f,0f)
    val sleep=beat(RuneTrick.NEST,0f,0f,.27f,.53f,.47f,1f,.73f,.99f,.92f,.13f,1f,0f)
    val cuddle=maxOf(sleep,shield*.66f)
    val smile=maxOf(wave,howl*.85f,tickle*.65f,light,if(mood==RuneMood.VICTORY) 1f else 0f)
    val blink=1-abs(t%3-1.7f).up(.012f,.105f)
    val shut=maxOf(blink,gather.up(.58f,.98f),trust.up(.74f,1f),hide.up(.66f,.96f),howl.up(.57f,.91f),sleep.up(.41f,.73f),
        startle,if(mood==RuneMood.VICTORY) 1f else 0f)
    val bob=sin(turn*t/2)
    val look=trust+run*1.3f+gift-.86f*tickle*cos(turn*u)-cast*.76f+wave*.55f
    val tilt=-6f+12*gather-9*cast+19*trust+6*impact+3*sway+11*hide+9*wave-11*tickle*cos(turn*u)+8*run+9*gift+21*sleep+8*wolf
    // Transfer weight before the reach. Delay the upper body on takeoff and landing.
    val flinch=beat(RuneTrick.EARS,.12f,0f,.26f,1f,.45f,-.17f,.6f,-1f,.76f,.25f,1f,0f)
    val wind=beat(RuneTrick.GIFT,0f,0f,.21f,1f,.41f,0f,.53f,.32f,.64f,-.44f,.87f,0f)
    val brace=beat(RuneTrick.SHELTER,0f,0f,.19f,1f,.36f,.23f,.53f,.48f,.83f,.25f,1f,0f)
    val inhale=beat(RuneTrick.HOWL,0f,0f,.23f,1f,.37f,0f,.65f,0f,.77f,.58f,1f,0f)
    val load=beat(RuneTrick.CHASE,.02f,0f,.234f,1f,.33f,0f,.63f,0f,.695f,1f,.927f,.04f,1f,0f)
    val flight=((u-.33f)/.30f).coerceIn(0f,1f)
    val leap=if(move==RuneTrick.CHASE) 4*flight*(1-flight) else 0f
    val reach=beat(RuneTrick.CHASE,.06f,0f,.17f,-1f,.32f,.35f,.61f,1f,.79f,.55f,.93f,-.1f,1f,0f)
    val shift=7*sway+27*wave-18*hide+32*flinch+26*gift-37*wind+29*reach-
        22*brace+16*sleep-24*gather-23*cast+31*trust+22*impact
    val lean=1.2f*breath+4*wave-3*hide+7*flinch+6*gift-9*wind+11*reach-
        5*brace+4*sleep-7*cast+8*trust+5*impact+4*gather
    val dip=beat(RuneTrick.EARS,.28f,0f,.397f,1f,.52f,0f,.63f,0f,.782f,1f,1f,0f)
    val compression=16*hide+14*dip+19*wind.coerceAtLeast(0f)+26*load+20*brace+
        13*inhale+15*gather+16*plant+14*impact+9*trust+33*sleep
    val zoom=1-.12f*leap-.389f*stride-.06f*startle-.055f*howl
    val ground=Offset(-204*stride,712f-23*stride)
    val pivot=ground+Offset(shift+48*leap,compression-427-174*leap-73*startle)*zoom
    val torso=Offset(0f,6*breath+14*gather-12*cast+11*hide-11*howl+8*inhale+9*load+6*brace)
    val collar=Offset(9*look,-306f+14*hide+9*sleep-12*howl+8*load+7*dip+10*impact)
    fun world(v:Offset)=pivot+(torso+v.swivel(lean))*zoom
    fun head(v:Offset)=world(collar+v.swivel(tilt)*1.23f)
}

private fun DrawScope.portrait(a:RuneArt,m:RuneAct)=with(m) {
    val anchor=Offset(319f,541f)
    translate(collar.x-anchor.x,collar.y-anchor.y) {
        rotate(tilt,anchor) {
            scale(1.23f,1.23f,anchor) {
                for(i in 0..1) {
                    val s=2*i-1f
                    val twitch=curve((t+i*.28f)%6,0f,0f,2.2f,0f,2.33f,9f,2.52f,-4f,2.8f,0f)
                    val angle=s*(twitch*.77f+hide*6+sleep*7+tickle*(6+5*sin(u*turn*5+i))-howl*4)
                    val base=Offset(315+s*96,152f)
                    // Leave an overlapping root beneath the moving ear.
                    rotate(s*45f,base) {
                        drawOval(Color(0xff4b285e),base-Offset(83f,23f),Size(166f,52f))
                    }
                    rotate(angle,base) {
                        clipPath(a.ears[i]) { part(a.sheet,if(i==0) 26 else 366,12,237,306,a.dye) }
                    }
                }
                part(a.sheet,245,92,138,74)
                clipPath(a.ears[0],ClipOp.Difference) {
                    clipPath(a.ears[1],ClipOp.Difference) { part(a.sheet,18,12,590,580) }
                }
                for(i in 0..1) {
                    val s=2*i-1f
                    val eye=Offset(if(i==0)257f else 398f,432f)
                    val lid=maxOf(shut,if(i==0) wave.up(.6f,1f) else 0f)
                    if(lid>0) {
                        clipPath(a.lids[i]) {
                            drawRect(Brush.verticalGradient(listOf(Color(0xffffe5e4),Color(0xffffedef)),395f,464f),
                                Offset(eye.x-60f,387f),Size(120f,81*lid))
                        }
                        drawArc(ink.copy(lid.up(.02f,.25f)),12f,156f,false,eye-Offset(39f,43-25*lid),
                            Size(78f,29f),style=Stroke(5.5f,cap=StrokeCap.Round))
                    }
                    if(cast>0 || mood==RuneMood.FEVER) {
                        val f=(1-lid)*maxOf(cast,if(mood==RuneMood.FEVER)1f else 0f)
                        glow(eye,49f,violet.copy(.6f*f))
                        star(eye,19*f,Color.White)
                    }
                    val blush=maxOf(hide,wave,smile*.6f)
                    if(blush>0) glow(eye+Offset(16*s,39f),41f,Color(0xffff789d).copy(.45f*blush))
                    if(look!=0f && lid<.2f) drawCircle(Color.White,4f,eye+Offset(look*10,9f))
                }
                val gap=maxOf(startle,howl,cast*.7f,gift*.36f,if(mood==RuneMood.OOPS) .8f else 0f)
                if(gap>.025f) {
                    drawOval(Color(0xff873854),Offset(312-6*gap,489-15*gap),Size(32+12*gap,6+31*gap))
                    drawOval(Color(0xffffa0b2),Offset(317f,493f),Size(22f,13*gap))
                } else if(smile>.1f) {
                    drawArc(Color(0xff853b55).copy(smile),7f,166f,false,Offset(308f,484f),Size(41f,18f),style=Stroke(3f))
                }
                if(a.hat=="hat_dev_rune_moon") drawArc(gold,50f,251f,false,Offset(288f,104f),Size(49f,44f),style=Stroke(9f,cap=StrokeCap.Round))
                if(a.hat=="hat_dev_rune_star") {
                    star(Offset(130f,267f),27f,gold)
                    star(Offset(154f,234f),16f,Color.White)
                }
            }
        }
    }
}

// Forearms pivot about the elbow, never about the portrait. The hand follows
// the cuff and opens only after the sleeve has cleared the chest.
private class RuneGesture(m:RuneAct,val side:Float) {
    val shoulder:Offset
    val elbow:Offset
    val cuff:Offset
    val upper:Float
    val lower:Float
    val wrist:Float
    val spread:Float
    val curl:Float
    val pointing=0f
    val show:Float
    init {
        with(m) {
            val right=side>0
            val hello=if(right) wave else 0f
            val offer=if(right) gift else 0f
            val protect=if(right) 0f else cast
            val racing=beat(RuneTrick.CHASE,.1f,0f,.25f,.49f,.39f,1f,.67f,.88f,.8f,.46f,.97f,0f)*(.86f+side*.14f*reach)
            val pet=if(right) 0f else tickle
            val sweep=sin(turn*u*3)
            val salute=if(right) trust else 0f
            val drawBack=if(right) cast else 0f
            val raise=hello+pet+howl
            upper=side*(-10-4*breath-44*raise-52*offer-56*racing-64*protect-39*drawBack-43*salute-38*cuddle+6*hide)
            lower=side*(151+2*bob+raise*48+offer*92+protect*124-38*drawBack+59*salute+racing*119-
                29*cuddle+13*hide+4*startle+hello*12*sweep+pet*7*cos(turn*u*4))
            shoulder=Offset(side*115,-251f-21*raise-33*hide)
            elbow=shoulder+Offset(0f,154f).swivel(upper)
            cuff=elbow+Offset(0f,231f).swivel(lower)
            wrist=lower+side*(hello*23*sin(turn*u*4-.7f)-14*offer+-4*protect+11*run+13*pet)
            show=maxOf(salute,hello,offer,pet,protect,racing,howl,cuddle*.56f).up(.08f,.93f)
            spread=(.1f+hello*.68f+racing*.59f+protect*.86f).coerceIn(0f,1f)
            curl=(.89f-.79f*show+.34f*cuddle).coerceIn(0f,1f)
        }
    }
}
private fun DrawScope.hand(g: RuneGesture) = with(g) {
    val line = Color(0xff552f34)
    val shadow = Color(0xffe99e8c)
    val basePoint=cuff+Offset(0f,-41f*(1-show)).swivel(lower)
    translate(basePoint.x,basePoint.y) {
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

private fun DrawScope.arm(a:RuneArt,g:RuneGesture,front:Boolean) = with(g) {
    val left=side<0
    val x=if(left) 178f else 442f
    val src=if(left) 62 else 336
    if(front) hand(g)
    translate(elbow.x-x,elbow.y-916f) {
        val joint=Offset(x,916f)
        if(front) {
            rotate(lower,joint) {
                scale(.93f,.895f,joint) {
                    clipPath(a.elbows[if(left) 0 else 1]) { part(a.sheet,src,840,220,349,a.dye) }
                }
            }
        } else {
            rotate(upper,joint) {
                drawCircle(Color(0xff432158),70f,joint)
                part(a.sheet,src,683,220,258,a.dye)
            }
        }
    }
}

private fun DrawScope.leg(a:RuneArt,m:RuneAct,s:Float)=with(m) {
    val x=if(s<0) 797f else 1081f
    val src=if(s<0) 667 else 964
    val knee=Offset(x,892f)
    val hip=Offset(x,700f)
    // Solve both joints from a planted ankle in ground space. Only airborne
    // poses release the foot, with the trailing knee tucked higher.
    val dx=s*10-shift+(if(s<0) -57 else 20)*leap+s*12*startle
    val dy=263-compression-(if(s<0) 62 else 23)*leap-14*startle
    val upper=192*.81f
    val lower=136*.81f
    val distance=hypot(dx,dy).coerceAtMost(upper+lower)
    fun joint(a:Float,b:Float)=acos(((distance*distance+a*a-b*b)/(2*distance*a)).coerceIn(-1f,1f))
    val axis=atan2(-dx,dy)
    val thigh=(axis-s*joint(upper,lower))*360/turn
    val shin=(axis+s*joint(lower,upper))*360/turn
    translate(s*85-x,-700f) {
        scale(.81f,.81f,hip) {
            rotate(thigh,hip) {
                drawCircle(Color(0xff261a32),82f,knee)
                part(a.sheet,src,650,248,265)
                rotate(shin-thigh,knee) {
                    clipPath(a.knees[if(s<0) 0 else 1]) { part(a.sheet,src,824,248,211) }
                    rotate(-shin+leap*(s*14-9)+s*7*startle,Offset(x,1028f)) {
                        part(a.sheet,src,1024,248,209)
                    }
                }
            }
        }
    }
}

private fun DrawScope.body(a:RuneArt,m:RuneAct,left:RuneGesture,right:RuneGesture)=with(m) {
    translate(pivot.x,pivot.y) {
        scale(zoom,zoom,Offset.Zero) {
            drawOval(Color(0xff271d35),Offset(-123f,-32f),Size(246f,122f))
            leg(a,m,1f)
            leg(a,m,-1f)
            translate(torso.x,torso.y) {
                rotate(lean,Offset.Zero) {
                    arm(a,left,false)
                    arm(a,right,false)
                    scale(1f+.017f*bob, .92f-.018f*breath,Offset(0f,-275f)) {
                        translate(-944f,-465f) { part(a.sheet,736,71,416,480,a.dye) }
                    }
                    portrait(a,m)
                    arm(a,left,true)
                    arm(a,right,true)
                    if(light>0) glow(right.cuff,163f,gold.copy(light*.34f))
                }
            }
        }
    }
}

private fun DrawScope.wisp(a:RuneArt,m:RuneAct,g:RuneGesture)=with(m) {
    val s=g.side
    val left=s<0
    val rest=Offset(s*(509+37*sin(t*turn/4+s)),39*s+65*sin(t*turn/3+s))
    val circle=Offset(556*cos(u*turn*1.5f)*s, -142+341*sin(u*turn*1.5f)*s)
    val ear=head(Offset(s*194,-456f))+Offset(s*98,-25+38*startle)
    val nest=world(Offset(s*78,-219f+8*s*bob))
    val cheek=head(Offset(s*201,-90f))

    val launch=beat(RuneTrick.GIFT,.42f,0f,.65f,1f,.88f,0f)

    val fade=beat(RuneTrick.GUARDIAN,.218f,0f,.27f,1f,.793f,1f,.858f,0f)
    val bounce=beat(RuneTrick.HOWL,.38f,0f,.51f,1f,.71f,.82f,.91f,0f)
    val p=when(move) {
        RuneTrick.PEEK -> rest+(cheek-rest)*hide*.92f
        RuneTrick.EARS -> rest+(ear-rest)*tickle*(if(left) .95f else .86f)
        RuneTrick.GIFT -> rest+Offset(-s*74,-223*launch+28*bob)*gift
        RuneTrick.CHASE -> rest+(circle-rest)*chase
        RuneTrick.GUARDIAN -> summonPoint(rest,s,u)
        RuneTrick.HOWL -> rest+Offset(49*s,-240+56*sin(u*turn*4+s))*bounce
        RuneTrick.SHELTER,RuneTrick.NEST -> rest+(nest-rest)*cuddle.up(0f,.68f)
        else -> rest
    }
    if(move==RuneTrick.GUARDIAN && u in .06f..0.94f && fade<1f) {
        var last = p
        repeat(13) { i ->
            val v=(u-(i+1)*.004f).coerceAtLeast(0f)
            val point=summonPoint(rest,s,v)
            val a=(1-i/13f)*(1-fade)
            drawLine(violet.copy(.5f*a),last,point,37*a,StrokeCap.Round)
            drawLine(Color.White.copy(.83f*a),last,point,9*a,StrokeCap.Round)
            last=point
        }
    }
    val f=1-fade
    if(f<.01f) return@with
    val r=(.79f+.045f*bob-.14f*cuddle+.09f*bounce)*f
    glow(p,158*r,violet.copy(.44f))
    val x=if(left) 171f else 466f
    translate(p.x-x,p.y-161f) {
        val center=Offset(x,161f)
        rotate(10*sin(t*turn/3+s)+s*14*chase+10*startle,center) {
            scale(r,r,center) {
                part(a.pack,if(left) 12 else 339,0,290,343)
            }
        }
    }
    if(bounce>0) star(p+Offset(s*96,-72f),36*bounce,gold)
    if(sleep>.6f) heart(p+Offset(s*61,-95f),23f,sleep.up(.6f,1f))
}

// A single path drives both the spirits and their trailing lights. They meet
// at the crest of the hood, then spiral back out when the guardian bows.
private fun summonPoint(rest: Offset, side: Float, u: Float): Offset {
    val f = curve(u,0f,0f,.085f,.24f,.269f,1f,.796f,1f,.965f,0f)
    val angle = f*turn*.83f + if(side<0) 3.14159f else 0f
    val center = Offset(0f, -80f-365*f)
    val radius = (1-f*f)*546
    return rest + (center + Offset(radius*cos(angle),radius*.52f*sin(angle))-rest)*f.up(0f,.29f)
}

private fun DrawScope.guardian(a:RuneArt,m:RuneAct,hand:RuneGesture)=with(m) {
    if(move!=RuneTrick.GUARDIAN) return@with
    val fuse = beat(RuneTrick.GUARDIAN,.16f,0f,.262f,1f,.357f,0f,.75f,0f,.81f,.89f,.91f,0f)
    val source = Offset(0f,-445f)
    glow(source,310*fuse,Color(0xffcba1ff).copy(fuse))
    gleam(a,source,178*fuse,Color.White)
    if(wolf<=.001f) return@with

    // The moon and orbit expand ahead of the silhouette.
    val moon=Offset(30f,-245f)
    val ring=wolf.up(0f,.82f)
    glow(moon,792*ring,Color(0xff8d4df9).copy(.76f*ring))
    drawCircle(Color(0xffbe85ff).copy(.32f*ring),477*ring,moon)
    drawCircle(Color(0xffefd9ff).copy(.8f*ring),479*ring,moon,style=Stroke(5f))
    repeat(32) { i ->
        val angle=i*turn/32+u*1.7f
        val p=moon+ray(angle,510*ring)
        if(i%4==0) gleam(a,p,30*ring,gold)
        else drawCircle(violet,4*ring,p)
    }

    val brace=curve(u,.26f,0f,.38f,.84f,.48f,1f,.66f,1f,.8f,0f)
    val bow=curve(u,.58f,0f,.691f,1f,.718f,1f,.809f,0f)
    val impact=curve(u,.42f,0f,.47f,1f,.56f,0f)
    val body=Offset(26f+46*brace, -314+193*brace+26*impact+12*bob)
    // Place the mane behind the forelegs, with a slower counter-rotation.
    translate(body.x-902,body.y-300) {
        val root=Offset(902f,300f)
        rotate(-13+6*breath+17*bow,root) {
            val size=wolf*(1.53f+.075f*bob)
            scale(size,size,root) { part(a.guardian,544,0,710,588,alpha=wolf) }
        }
    }

    for (side in listOf(-1f,1f)) {
        val time=u-if(side<0) .056f else 0f
        val plant=curve(time,.311f,0f,.376f,.61f,.405f,1f,.45f,.98f,.64f,.99f,.756f,0f)
        if(plant<=0) continue
        val contact=(time-.404f).up(0f,.144f)
        val shoulder=body+Offset(225*side,4f)
        val at=Offset(side*538,510f)
        val paw=shoulder+(at-shoulder)*plant+Offset(side*82,-220f)*sin(plant*3.14159f)
        val length=(paw-shoulder).getDistance()
        val angle=atan2(shoulder.x-paw.x,paw.y-shoulder.y)*360/turn+side*16
        val x=if(side<0) 346f else 904f
        val pivot=Offset(x,703f)
        val foot=Offset(paw.x,524f)
        drawOval(ink.copy(.68f*plant),foot-Offset(209f,40f),Size(418f,80f))
        if(contact>0 && contact<1) {
            val radius=210*contact
            drawOval(violet.copy(1-contact),foot-Offset(radius,radius*.32f),
                Size(radius*2,radius*.64f),style=Stroke(11f*(1-contact)))
            repeat(9) { i ->
                val p=foot+Offset((i-4)*56*contact,-sin(3.14159f*contact)*(80+i%4*41))
                gleam(a,p,19*(1-contact),Color.White)
            }
        }
        translate(shoulder.x-x,shoulder.y-pivot.y) {
            rotate(angle,pivot) {
                val size=length/527f
                scale(size,size,pivot) {
                    part(a.guardian,if(side<0) 34 else 774,590,440,664,alpha=plant.up(0f,.6f))
                }
            }
        }
    }

    val restFace=Offset(92+89*brace-134*bow,-425+51*brace+47*impact+161*bow+11*bob)
    val size=wolf*(1.22f+.14f*impact-.17f*bow)
    // Match the nose to the raised fingers as Rune leans in for the nuzzle.
    val angle=-9+10*brace-17*bow+2*bob
    val fingers=world(hand.cuff+Offset(0f,78f).swivel(hand.wrist))
    val nuzzle=fingers-Offset(-61f,228f).swivel(angle)*size
    val face=restFace+(nuzzle-restFace)*bow
    val anchor=Offset(264f,277f)
    translate(face.x-anchor.x,face.y-anchor.y) {
        rotate(angle,anchor) {
            scale(size,size,anchor) {
                part(a.guardian,0,0,540,574,alpha=wolf)
                val intensity=wolf*(1-.8f*bow)
                for(eye in listOf(Offset(165f,365f),Offset(316f,358f))) {
                    glow(eye,95+38*impact,Color(0xffef75ff).copy(.61f*intensity))
                    val d=Offset(120*impact,0f)
                    drawLine(Color.White.copy(impact),eye-d,eye+d,4f)
                }
                gleam(a,Offset(230f,299f),wolf*(45+15*bob+45*impact),Color.White)
            }
        }
    }
    repeat(21) { i ->
        val f=(u*2+i*.414f)%1
        val p=Offset((i*373%1370)-685f+39*sin(f*turn),573-1276*f)
        val r=wolf*(13+i%4*4)*sin(f*3.14159f)
        rotate(i*31+f*90,p) { gleam(a,p,r,if(i%3==0) gold else violet) }
    }
}

internal fun DrawScope.drawRune(art:RuneArt,t:Float,move:RuneTrick?,u:Float,mood:RuneMood) {
    val m=RuneAct(t,move,u,mood)
    val unit=size.minDimension/1600
    val left=RuneGesture(m,-1f)
    val right=RuneGesture(m,1f)
    translate(center.x,center.y) {
        scale(unit,unit,Offset.Zero) {
            with(m) {
                drawOval(ink.copy(.46f-.32f*leap),ground+Offset(-253f,-41f)*zoom,Size(506f*zoom,72f*zoom))
                if(art.fx=="fx_dev_rune_dust") repeat(25) {
                    star(Offset(it*499%1220-610f,630f-(it*197+t*105)%1260),9+5*sin(t*turn+it),violet)
                }
                if(art.fx=="fx_dev_rune_paws") repeat(8) {
                    val p=Offset((if(it%2==0) -1 else 1)*488f,630f-(it*163+t*105)%1260)
                    drawCircle(violet.copy(.42f),27f,p)
                    repeat(3) { j -> drawCircle(violet.copy(.56f),11f,p+ray(4f+j*.7f,44f)) }
                }
                guardian(art,m,right)
                if(shield>0) {
                    val radius=676*shield
                    drawCircle(Brush.radialGradient(listOf(Color.Transparent,violet.copy(.24f)),Offset.Zero,radius),radius,Offset.Zero)
                    drawCircle(violet.copy(shield),radius,Offset.Zero,style=Stroke(10f))
                    repeat(16) { star(ray(it*turn/16+u*2,radius),32*shield,Color.White) }
                }
                if(howl>0) repeat(3) {
                    val f=((u*3+it/3f)%1f)
                    drawCircle(violet.copy((1-f)*howl),160+560*f,Offset(0f,-153f),style=Stroke(14*(1-f)))
                }
                val behind=sin(u*turn*1.5f)
                if(chase>0) wisp(art,m,if(behind>0) left else right)
                body(art,m,left,right)
                if(chase<=0 || behind<=0) wisp(art,m,left)
                if(chase<=0 || behind>0) wisp(art,m,right)
                if(light>0) {
                    val from=world(right.cuff+Offset(65f,-108f))
                    val fly=u.up(.48f,.85f)
                    val target=Offset(543f,-285f)
                    val point=from+(target-from)*fly-Offset(0f,552*fly*(1-fly))
                    glow(point,172*light,gold.copy(.75f))
                    rotate(180*fly,point) { gleam(art,point,95*light,gold); gleam(art,point,60*light,Color.White) }
                }
                if(wave>0) heart(Offset(457f,-460f-83*wave),54*wave,wave)
            }
        }
    }
}
