package com.example.league
import androidx.compose.runtime.Composable
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.ui.components.*
import com.example.ui.theme.*

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import com.example.ui.theme.NumSparkTheme
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w412dp-h892dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LeagueScreenTest {
    @get:Rule val ui=createComposeRule()
    @Test fun home()=render(0,"light_paper")
    @Test fun compact()=render(1,"dark_obsidian")
    @Test fun podium()=render(2,"light_mist")
    @Test fun climb()=render(3,"dark_navy")
    private fun render(n:Int,theme:String) {
        assumeTrue(System.getenv("LEAGUE_PREVIEWS")=="true")
        lateinit var host:View
        ui.mainClock.autoAdvance=false
        ui.setContent {
            host=LocalView.current
            NumSparkTheme(surfaceThemeId=theme) { Concept(n) }
        }
        ui.mainClock.advanceTimeBy(1200)
        ui.waitForIdle()
        ui.runOnIdle {
            val image=Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
            host.draw(Canvas(image))
            val folder=File("build/league-previews").apply { mkdirs() }
            File(folder,"$n.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG,100,it)) }
            image.recycle()
        }
    }
}

private val names=listOf("Aarav","Kavya","Mango Wizard","Dev","Tara","Meera","Isha","Arjun","Priya","Vihaan")
private val pts=listOf(910,815,720,625,530,495,450,375,335,290)
private val avatars=listOf("pip","mochi","astro","kibo","bloop","mochi","kibo","pip","astro","bloop")

@Composable private fun Word(v:String,sz:Int,c:Color,mono:Boolean=false) {
    Text(v,color=c,fontFamily=if(mono) JetBrainsMonoFontFamily else OutfitFontFamily,
        fontSize=sz.sp,lineHeight=(sz+3).sp,letterSpacing=if(sz>30) (-1.7).sp else 0.sp,
        fontWeight=if(sz>=17) FontWeight.ExtraBold else FontWeight.SemiBold,maxLines=1)
}
@Composable private fun Avatar(i:Int,d:Int) {
    MascotAvatar2D("mascot_"+avatars[i],mood=if(i==0) PipMood.VICTORY else PipMood.IDLE,size=d.dp,animated=false)
}
@Composable private fun Concept(n:Int) {
    val p=LocalNumSparkPalette.current
    val q=MaterialTheme.colorScheme
    val fg=q.onSurface
    val muted=q.onSurfaceVariant
    val accent=if(n==3 || n==2) p.successDeep else p.emeraldDeep
    Surface(color=q.background,modifier=Modifier.fillMaxSize()) {
        AtmosphericScreenCanvas(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal=18.dp).padding(top=14.dp,bottom=20.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp)) {
                if(n==0 || n==2) AppTabHeader("Potato League","Gold  ·  4 days left",trailing={
                    Row(horizontalArrangement=Arrangement.spacedBy(14.dp)){
                        Icon(Icons.Rounded.EmojiEvents,"Prizes",tint=p.amberDeep)
                        Icon(Icons.Rounded.Info,"Rules",tint=muted)
                    }
                }) else Row(Modifier.fillMaxWidth().height(46.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Icon(Icons.Rounded.ArrowBack,"Back",tint=fg)
                    Word("Potato League",21,fg)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.EmojiEvents,"Prizes",tint=p.amber)
                    Icon(Icons.Rounded.Info,"Rules",tint=muted)
                }
                when(n) {
                    0 -> ObsidianHeroCard(animateStoryArt=false,contentPadding=PaddingValues(20.dp)) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                Word("YOUR RANK",12,p.heroMutedInk,true)
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    Word("#3",60,p.heroInk)
                                    Surface(shape=CircleShape,color=p.success.copy(.18f)) {
                                        Box(Modifier.padding(horizontal=10.dp,vertical=5.dp)){ Word("↑ 3",15,p.success,true) }
                                    }
                                }
                                Word("80 XP to Emerald",16,p.heroInk)
                            }
                            Box(Modifier.size(112.dp),contentAlignment=Alignment.Center){
                                Canvas(Modifier.fillMaxSize()){
                                    val stroke=Stroke(7.dp.toPx(),cap=StrokeCap.Round)
                                    drawCircle(p.heroInk.copy(.12f),style=stroke)
                                    drawArc(p.heroAccent,-90f,324f,false,style=stroke)
                                }
                                Avatar(2,80)
                            }
                        }
                    }
                    1 -> {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom){
                            Column(Modifier.weight(1f)) {
                                Word("GOLD LEAGUE",12,p.amber,true)
                                Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                    Word("720",62,fg);Box(Modifier.padding(bottom=8.dp)){Word("XP",20,muted,true)}
                                }
                            }
                            Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(7.dp)){
                                Word("4d 0h left",13,muted,true)
                                Word("80 XP to Emerald",16,p.success)
                            }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            repeat(40){ i-> Box(Modifier.weight(1f).height(if(i%5==0) 24.dp else 16.dp)
                                .background(if(i<36) p.success else p.heroSurfaceElevated,RoundedCornerShape(2.dp))) }
                        }
                    }
                    2 -> {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            for(i in listOf(1,0,2)){
                                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                                    if(i==0)Icon(Icons.Rounded.EmojiEvents,null,tint=p.amberDeep)
                                    Avatar(i,if(i==0) 94 else 75)
                                    val bg=when(i){0->p.amberSoft;1->q.surface;else->p.emerald}
                                    val c=if(i==2)p.onAccent else fg
                                    Column(Modifier.fillMaxWidth().height((116-i*12).dp).background(bg,RoundedCornerShape(21.dp)),
                                        verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                                        Word("#${i+1}",23,c);Word(if(i==2)"You  ↑3" else names[i],16,c)
                                        Word("${pts[i]} XP",13,c,true)
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Word("80 XP to Emerald",15,accent)
                            Box(Modifier.weight(1f).height(7.dp).background(p.successSoft,CircleShape)){
                                Box(Modifier.fillMaxHeight().fillMaxWidth(.9f).background(p.success,CircleShape))
                            }
                        }
                    }
                    else -> {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Word("Gold League",32,fg);Spacer(Modifier.weight(1f));Word("4d left",14,muted,true)
                        }
                        CleanCard(contentPadding=PaddingValues(16.dp)) {
                            Word("NEXT OVERTAKE",12,accent,true)
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly,modifier=Modifier.fillMaxWidth()) {
                                Column(horizontalAlignment=Alignment.CenterHorizontally) { Avatar(2,66);Word("You  ·  #3",15,fg) }
                                Column(horizontalAlignment=Alignment.CenterHorizontally){
                                    Word("96 XP",26,fg)
                                    Word("to pass Kavya",13,muted)
                                }
                                Column(horizontalAlignment=Alignment.CenterHorizontally) { Avatar(1,66);Word("Kavya  ·  #2",15,fg) }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Word(if(n==2)"Chasing the podium" else "Standings",20,fg)
                    Spacer(Modifier.weight(1f));Word("Just now",12,muted)
                    Spacer(Modifier.width(8.dp));Icon(Icons.Rounded.Refresh,null,tint=muted,modifier=Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f).fillMaxWidth().background(if(n==1 || n==3) Color.Transparent else q.surface,
                    RoundedCornerShape(24.dp)).verticalScroll(rememberScrollState())) {
                    for(i in (if(n==2) 3 else 0)..9) {
                        val self=i==2
                        val bg=if(self) (if(n==3)p.success.copy(.15f) else p.emeraldSoft) else Color.Transparent
                        Row(Modifier.fillMaxWidth().height(if(n==1)64.dp else 68.dp).background(bg,RoundedCornerShape(17.dp))
                            .padding(horizontal=if(n==1 || n==3)8.dp else 14.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            Box(Modifier.width(24.dp),contentAlignment=Alignment.Center){
                                Word("${i+1}",15,if(self)accent else muted,true)
                            }
                            Avatar(i,42)
                            Column(Modifier.weight(1f)){
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    Word(names[i],16,if(self)accent else fg)
                                    if(self) Word("↑3",12,p.successDeep,true)
                                }
                                if(n==1) Box(Modifier.fillMaxWidth().padding(top=6.dp).height(3.dp).background(q.surfaceVariant,CircleShape)) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(pts[i]/910f).background(if(self)p.success else p.emerald,CircleShape))
                                } else if(self) Word("YOU",10,accent,true)
                            }
                            Word("${pts[i]} XP",14,if(self)accent else fg,true)
                        }
                        if(i!=1 && !self) HorizontalDivider(Modifier.padding(start=76.dp,end=16.dp),color=muted.copy(.11f))
                    }
                }
                if(n==3) Word("80 XP to Emerald   ·   720 / 800",14,p.success,true)
                ChunkyButton("Play sprint  ·  60s",{},Modifier.fillMaxWidth(),leadingIcon=Icons.Rounded.Bolt)
            }
        }
    }
}
