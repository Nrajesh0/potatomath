package com.example.league

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.PipMood
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.components.ObsidianHeroCard
import androidx.compose.animation.AnimatedContent
import kotlin.math.*

internal val ink = Color(0xff10122a)
internal val slate = Color(0xff202440)
internal val haze = Color(0xffbcc4e4)
internal val lime = Color(0xffc3f77a)
internal val pink = Color(0xffff9eab)
internal val metals = listOf(Color(0xffffac77),Color(0xffcaf0ff),Color(0xffffd062),
    Color(0xff54efbb),Color(0xff68aeff),Color(0xffc6a9ff),Color(0xffff8ee9))

@Composable internal fun Label(value:String, size:Int=15, color:Color=Color.White, modifier:Modifier=Modifier, lines:Int=2) {
    Text(value,modifier,color=color,fontSize=size.sp,lineHeight=(size+4).sp,fontFamily=OutfitFontFamily,
        fontWeight=if(size>=18) FontWeight.ExtraBold else FontWeight.SemiBold,maxLines=lines,overflow=TextOverflow.Ellipsis)
}

// The crest is drawn at its final density, including the small league rail.
@Composable internal fun Crest(tier:Int, diameter:Dp, unlocked:Boolean=true, celebrate:Boolean=false) {
    val color = if(unlocked) metals[tier] else Color(0xff777e9d)
    val entrance = remember(tier,celebrate) { Animatable(if(celebrate) .62f else 1f) }
    LaunchedEffect(tier,celebrate) { entrance.animateTo(1f,spring(dampingRatio=.47f)) }
    Box(Modifier.size(diameter).semantics { contentDescription = tiers[tier]+if(unlocked) "" else ", locked" }
        .graphicsLayer { scaleX=entrance.value;scaleY=entrance.value },contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val d=size.minDimension
            fun point(x:Float,y:Float)=Offset(x*d,y*d)
            fun polygon(points:List<Offset>)=Path().apply {
                moveTo(points[0].x,points[0].y)
                for (p in points.drop(1)) lineTo(p.x,p.y)
                close()
            }
            val tip=point(.5f,.95f)
            val a=point(.12f,.23f);val b=point(.5f,.055f);val c=point(.88f,.23f)
            val e=point(.82f,.68f);val f=point(.18f,.68f)
            val outer=polygon(listOf(a,b,c,e,tip,f))
            drawPath(outer,Brush.linearGradient(listOf(Color.White,color,lerp(color,ink,.54f),color)))
            drawPath(polygon(listOf(a,b,center,f)),Color.White.copy(.26f))
            drawPath(polygon(listOf(f,center,tip)),color.copy(.84f))
            drawPath(polygon(listOf(center,c,e,tip)),ink.copy(.23f))
            drawPath(outer,color,style=Stroke(d*.019f))
            val inside=polygon(listOf(point(.22f,.29f),point(.5f,.16f),point(.78f,.29f),
                point(.72f,.62f),point(.5f,.8f),point(.28f,.62f)))
            drawPath(inside,Brush.verticalGradient(listOf(lerp(ink,color,.52f),ink)))
            drawPath(inside,Color.White.copy(.48f),style=Stroke(.012f*d))
            if(diameter>50.dp) {
                for(side in listOf(-1,1)) for(n in 0..3) {
                    val x=.5f+side*(.44f-.014f*n*n)
                    rotate(side*(26f+13*n),point(x,.5f+n*.095f)) {
                        drawOval(color,point(x-.02f,.43f+n*.095f),androidx.compose.ui.geometry.Size(.04f*d,.135f*d))
                    }
                }
            }
            if(tier==6 && unlocked) drawPath(polygon(listOf(point(.28f,.14f),point(.26f,.015f),point(.4f,.09f),
                point(.5f,0f),point(.6f,.09f),point(.74f,.015f),point(.72f,.14f))),metals[2])
        }
        val symbol=when {
            !unlocked -> Icons.Rounded.Lock
            tier==0 -> Icons.Rounded.Eco
            tier==1 -> Icons.Rounded.Bolt
            tier==2 -> Icons.Rounded.Star
            tier==3 -> Icons.Rounded.Spa
            tier==4 -> Icons.Rounded.AutoAwesome
            tier==5 -> Icons.Rounded.Diamond
            else -> Icons.Rounded.EmojiEvents
        }
        Icon(symbol,null,Modifier.offset(y=diameter*(-.045f)).size(diameter*.37f),tint=color)
    }
}

@Composable internal fun LeagueShortcut(client: LeagueClient?, open:()->Unit) {
    val board=client?.snapshot?.collectAsState()?.value?.board.orEmpty()
    val tier=board.num("tier")
    val rank=board.num("rank")
    Surface(onClick=open,shape=RoundedCornerShape(24.dp),color=ink,modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.background(Brush.horizontalGradient(listOf(metals[tier].copy(.17f),Color.Transparent)))
            .padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Crest(tier,52.dp)
            Column(Modifier.weight(1f)) {
                Label("Potato League",19)
                Label(if(rank==0) "Turn practice into a weekly climb" else
                    "${tiers[tier]}  ·  #$rank  ·  ${board.me().num("xp")} XP",14,metals[tier])
            }
            Icon(Icons.Rounded.ChevronRight,"Open league",tint=Color.White)
        }
    }
}

@Composable internal fun Stat(value:String,size:Int,color:Color,modifier:Modifier=Modifier) {
    Text(value,modifier,color=color,fontFamily=JetBrainsMonoFontFamily,fontWeight=FontWeight.SemiBold,
        fontSize=size.sp,lineHeight=(size+3).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
}

private fun movement(delta:Int) = if(delta>0) "↑$delta" else "↓${-delta}"

@Composable internal fun PlayerRow(row:Data,rank:Int,previous:Int?,modifier:Modifier=Modifier) {
    val p=LocalNumSparkPalette.current
    val q=MaterialTheme.colorScheme
    val mine=row["mine"]==true
    val delta=(previous?:rank)-rank
    val fg=if(mine) p.emeraldDeep else q.onSurface
    val xp by animateIntAsState(row.num("xp"),tween(620),label="Weekly XP")
    val ribbon=row.num("podium")
    val frame=if(ribbon in 1..3) Modifier.border(2.dp,metals[3-ribbon],CircleShape) else Modifier
    Row(modifier.fillMaxWidth().background(if(mine) p.emeraldSoft else Color.Transparent,RoundedCornerShape(17.dp))
        .heightIn(min=68.dp).padding(horizontal=14.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Box(Modifier.widthIn(min=24.dp),contentAlignment=Alignment.Center) {
            Stat(rank.toString(),15,if(mine) fg else q.onSurfaceVariant)
        }
        MascotAvatar2D(row.str("face"),mood=when {
            mine && delta>0 -> PipMood.CHEER
            rank==1 && xp>0 -> PipMood.VICTORY
            else -> PipMood.IDLE
        },size=42.dp,animated=false,modifier=frame)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Label(row.str("name"),16,fg,Modifier.weight(1f,fill=false))
                if(mine && delta!=0) Stat(movement(delta),12,if(delta>0) p.successDeep else q.error)
            }
            val title=when(ribbon) { 1->"Champion";2->"Pace setter";3->"Rising star";else->"" }
            if(row["simulated"]==true || row.str("key").startsWith("pace-")) Stat("SIMULATED",10,q.onSurfaceVariant)
            else if(mine || title.isNotEmpty()) Stat(listOfNotNull(if(mine) "YOU" else null,title.takeIf { it.isNotEmpty() }).joinToString(" · "),10,fg)
        }
        Stat("$xp XP",14,fg)
    }
}

@Composable internal fun LeagueHero(b:Data,position:Int,previous:Int?) {
    val p=LocalNumSparkPalette.current
    val tier=b.num("tier")
    val me=b.me()
    val target=b.num("target")
    val xp=me.num("xp")
    val projected=(b["next"] as? Number)?.toInt() ?: tier
    val delta=(previous?:position)-position
    val ahead=b.rows().firstOrNull { position>1 && it.num("eligibleRank")==position-1 }
    val heading=when {
        xp==0 -> "Practice to start scoring"
        projected>tier && tier<tiers.lastIndex -> "On track for ${tiers[tier+1]}"
        projected<tier -> "In the drop zone"
        target>xp && tier<tiers.lastIndex -> "${target-xp} XP to ${tiers[tier+1]}"
        ahead!=null -> "${ahead.num("xp")-xp+1} XP to pass ${ahead.str("name")}"
        else -> "You’re leading the group"
    }
    val goal=if(target>0 && tier<tiers.lastIndex) target else ahead?.num("xp")?.plus(1) ?: xp
    val progress by animateFloatAsState((xp.toFloat()/goal.coerceAtLeast(1)).coerceIn(0f,1f),tween(650),label="Weekly progress")
    ObsidianHeroCard(animateStoryArt=false,contentPadding=PaddingValues(20.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact=maxWidth<310.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale>1.15f
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Stat("ELIGIBLE RANK",12,p.heroMutedInk)
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        AnimatedContent(position,label="Group rank") { rank ->
                            Label(if(rank>0) "#$rank" else "—",if(compact) 40 else 60,p.heroInk,lines=1)
                        }
                        if(delta!=0 && position>0) {
                            val color=if(delta>0) p.success else pink
                            Surface(shape=CircleShape,color=color.copy(.18f)) {
                                Stat(movement(delta),15,color,Modifier.padding(horizontal=9.dp,vertical=5.dp))
                            }
                        }
                    }
                    Label(heading,16,if(projected<tier) pink else p.heroInk,lines=3)
                }
                Box(Modifier.size(if(compact) 80.dp else 112.dp).semantics {
                    contentDescription=if(goal>0) "$xp of $goal XP" else "$xp XP"
                },contentAlignment=Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke=Stroke(7.dp.toPx(),cap=StrokeCap.Round)
                        drawCircle(p.heroInk.copy(.12f),style=stroke)
                        drawArc(p.heroAccent,-90f,360f*progress,false,style=stroke)
                    }
                    MascotAvatar2D(me.str("face").ifBlank { "mascot_pip" },
                        mood=if(delta>0) PipMood.CHEER else PipMood.IDLE,size=if(compact) 56.dp else 80.dp)
                }
            }
        }
    }
}
