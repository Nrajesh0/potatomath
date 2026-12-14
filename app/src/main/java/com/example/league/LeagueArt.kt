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
    val rank=board.rows().indexOfFirst { it["mine"]==true }+1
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

@Composable internal fun PlayerRow(row:Data,rank:Int,previous:Int?,modifier:Modifier=Modifier) {
    val mine = row["mine"]==true
    val delta = (previous?:rank)-rank
    val accent=when(rank) {1->metals[2];2->metals[1];3->metals[0];else->haze}
    val xp by animateIntAsState(row.num("xp"),tween(620),label="Weekly XP")
    val lift = remember { Animatable(0f) }
    LaunchedEffect(delta) {
        if(delta>0 && mine) { lift.snapTo(.12f); lift.animateTo(0f,spring()) }
    }
    Row(modifier.fillMaxWidth().background(if(mine) lime else slate,RoundedCornerShape(20.dp))
        .padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(29.dp).background(if(rank<=3) accent else Color.Transparent,CircleShape),contentAlignment=Alignment.Center) {
            Label(rank.toString(),16,if(mine || rank<=3) ink else haze)
        }
        val ribbon=row.num("podium")
        val frame=if(ribbon in 1..3) Modifier.border(2.dp,metals[3-ribbon],CircleShape).background(ink.copy(.28f),CircleShape) else Modifier
        Box(frame,contentAlignment=Alignment.TopCenter) {
            MascotAvatar2D(row.str("face"),mood=if(mine && delta>0) PipMood.CHEER else PipMood.IDLE,
                size=44.dp,animated=mine,modifier=Modifier.graphicsLayer { scaleX=1+lift.value;scaleY=1+lift.value })
            if((rank==1 && row.num("xp")>0) || row["champion"]==true)
                Icon(Icons.Rounded.WorkspacePremium,if(rank==1) "Leader" else "Last week’s winner",
                    Modifier.offset(y=(-8).dp).size(20.dp).background(ink,CircleShape),tint=metals[2])
        }
        Column(Modifier.weight(1f)) {
            Label(row.str("name"),16,if(mine) ink else Color.White,lines=1)
            val title=when(ribbon) { 1->"Champion";2->"Pace setter";3->"Rising star";else->"" }
            if(mine || title.isNotEmpty()) Label(listOfNotNull(if(mine) "YOU" else null,title.takeIf { it.isNotEmpty() }).joinToString(" · "),11,if(mine) ink else haze)
        }
        if(delta!=0) Label(if(delta>0) "▲$delta" else "▼${-delta}",12,if(mine) ink else if(delta>0) lime else pink)
        Label("$xp XP",15,if(mine) ink else accent)
    }
}

@Composable internal fun LeagueHero(b:Data) {
    val tier=b.num("tier")
    val accent=metals[tier]
    val target=b.num("target")
    val xp=b.me().num("xp")
    val rank=b.num("rank")
    val projected=(b["next"] as? Number)?.toInt() ?: tier
    val raised=projected>tier && tier<tiers.lastIndex
    val heading=when {
        xp==0 -> "Complete practice to start scoring"
        raised -> "On track for ${tiers[tier+1]}"
        projected<tier -> "In the drop zone"
        tier==6 && rank==1 -> "You’re defending the crown"
        target>xp && tier<6 -> "${target-xp} XP to ${tiers[tier+1]}"
        rank==1 -> "You’re leading the group"
        else -> "Holding your place in ${tiers[tier]}"
    }
    Column(Modifier.fillMaxWidth().background(Brush.radialGradient(listOf(accent.copy(.18f),Color.Transparent))),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.SpaceEvenly,
            verticalAlignment=Alignment.CenterVertically) {
            tiers.indices.forEach { i -> Crest(i,if(i==tier) 46.dp else 29.dp,i<=b.num("highest")) }
        }
        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                repeat(32) { i ->
                    val theta=2*PI*i/32
                    val radius=size.height*(.5f+(i%5)*.07f)
                    val at=center+Offset((cos(theta)*radius*1.4).toFloat(),(sin(theta)*radius*.64).toFloat())
                    drawCircle(accent.copy(.24f+.12f*(i%5)),(1+i%2).dp.toPx(),at)
                }
            }
            Crest(tier,112.dp,celebrate=true)
        }
        Label(tiers[tier]+" League",28,accent)
        Label(heading,16,if(projected<tier) pink else lime)
        if(target>0 && tier<6) {
            val progress by animateFloatAsState((xp.toFloat()/target).coerceIn(0f,1f),tween(650),label="Promotion")
            Box(Modifier.widthIn(max=310.dp).fillMaxWidth(.86f).height(7.dp).background(slate,CircleShape)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(lime,CircleShape))
            }
            Label("$xp / $target XP  ·  Weekly target",13,haze)
        }
        val i=b.rows().indexOfFirst { it["mine"]==true }
        if(i>0) {
            val next=b.rows()[i-1]
            Label("${next.num("xp")-xp+1} XP to pass ${next.str("name")}",14,haze)
        }
    }
}
