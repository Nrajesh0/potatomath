package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.*
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.ui.screens.*
import com.example.ui.theme.NumSparkTheme
import com.example.ui.theme.SurfaceThemePreset
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h780dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrganizeScreenshotTest {
    @get:Rule val ui = createComposeRule()
    @Test fun screens() {
        lateinit var host: View
        val ids = listOf("mascot_pip",GameCatalog.FROST_QUEEN_MASCOT_ID,"mascot_mochi","mascot_kibo","mascot_astro")
        var id by mutableStateOf(ids.first())
        var hat by mutableStateOf("hat_none")
        var fx by mutableStateOf("fx_none")
        var mode by mutableIntStateOf(0)
        val dir = File("build/pieces").apply { mkdirs() }
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            NumSparkTheme {
                val who=GameCatalog.getMascotById(id)
                key(id,mode,hat,fx) {
                    when(mode) {
                        0 -> Surface(Modifier.fillMaxSize()) {
                            Box {
                                VaultProfileScreen(
                                    profile=UserProfileEntity(displayName="Rajesh", mascotBondXp=543, sparkCoins=1650, sparkGems=15, streakFreezes=2,
                                        equippedMascotId=id,equippedHatId=hat,equippedFxId=fx,soundEnabled=false,hapticsEnabled=false),
                                    unlockedRewardIds=ids.toSet(),onBuyOrEquipMascot={},onBuyOrEquipReward={},
                                    onBuyStreakFreeze={},onBuyPrestigeStar={},onUpdateDisplayName={},onOpenSettings={})
                            }
                        }
                        1 -> Box(Modifier.size(104.dp).testTag("frame")) {
                            MascotAvatar2D(mascotId=id,size=104.dp,animated=false)
                        }
                        2 -> Box(Modifier.width(354.dp).testTag("frame")) {
                            DesignHero(who,journalPages(id).first().keepsake)
                        }
                        3 -> Box(Modifier.width(390.dp).testTag("frame")) {
                            com.example.ui.FloatingCapsuleDock("vault") {}
                        }
                    }
                }
            }
        }
        fun waitFrame() {
            ui.mainClock.advanceTimeBy(720)
            ui.waitForIdle()
        }
        fun grab(name:String, tag:String="frame", header:Boolean=false) {
            val rect=ui.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            val w=if(header) 780 else rect.width.toInt()
            val h=if(header) rect.top.toInt() else rect.height.toInt()
            ui.runOnIdle {
                val bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
                val canvas=Canvas(bmp)
                if(!header) canvas.translate(-rect.left,-rect.top)
                host.draw(canvas)
                val out=File(dir,"$name.png")
                out.parentFile?.mkdirs()
                out.outputStream().use { check(bmp.compress(Bitmap.CompressFormat.PNG,100,it)) }
                bmp.recycle()
            }
        }
        waitFrame()
        grab("header","actual_stage",true)
        for((n,who) in ids.withIndex()){
            ui.runOnIdle { id=who; mode=1;hat="hat_none";fx="fx_none" }
            waitFrame()
            grab("face$n")
            ui.runOnIdle { mode=2;PortraitSample.style=1;PortraitSample.phase=.15f }
            waitFrame()
            grab("orbit$n")
            if(n==4)continue
            ui.runOnIdle { mode=0 }
            waitFrame()
            grab("idle$n","actual_stage")
            ui.onNodeWithTag("studio_mascot_tap").performClick()
            for(frame in 0 until 32){
                ui.runOnIdle { PortraitSample.phase=frame/32f }
                ui.mainClock.advanceTimeBy(72,ignoreFrameDuration=true)
                grab("tap$n/$frame","actual_stage")
            }
            ui.runOnIdle { hat=if(n==1)"hat_frost_tiara" else "hat_headphones" }
            waitFrame()
            grab("hat$n","actual_stage")
            ui.runOnIdle { hat="hat_none";fx=if(n==1)"fx_glacier_prisms" else "fx_orbit" }
            waitFrame()
            grab("fx$n","actual_stage")
        }
        ui.runOnIdle { mode=3 }
        waitFrame()
        grab("dock")
    }
}
