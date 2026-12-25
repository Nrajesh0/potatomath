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
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrganizeScreenshotTest {
    @get:Rule val ui = createComposeRule()
    @Test fun screens() {
        lateinit var host: View
        val id = GameCatalog.FROST_QUEEN_MASCOT_ID
        val profile = UserProfileEntity(displayName="Rajesh", mascotBondXp=720, sparkCoins=1650, sparkGems=15, streakFreezes=2,
            equippedMascotId=id,soundEnabled=false,hapticsEnabled=false)
        val ids = setOf("mascot_pip",id,"mascot_mochi","mascot_kibo","mascot_astro")
        var mode by mutableIntStateOf(0)
        val dir = File("build/organize-previews").apply { mkdirs() }
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            NumSparkTheme {
                Surface(Modifier.fillMaxSize()) {
                    when(mode) {
                        0 -> VaultProfileScreen(profile=profile,unlockedRewardIds=ids,onBuyOrEquipMascot={},onBuyOrEquipReward={},
                            onBuyStreakFreeze={},onBuyPrestigeStar={},onUpdateDisplayName={},onOpenSettings={})
                        1 -> CompanionJournal(profile,GameCatalog.getMascotById(id),"sample") {}
                        3 -> DeveloperBanners {}
                        else -> HomeScreen(profile=profile,quickConfig=com.example.viewmodel.QuickDrillConfig(),
                            unlockedRewardIds=ids,dailyMissions=emptyList(),weeklyMissions=emptyList(),operationStats=emptyList(),heatmapActivity=emptyMap(),
                            claimedChestIds=emptySet(),completedLessonCount=4,totalLessonCount=25,todayEpochDay=20700L,showStreakReward=false,
                            onClaimStreakReward={},onOpenSettings={},onSelectDifficulty={},onSelectDuration={},onSelectOperation={},
                            onStartSpeedDrill={},onStartSurvival={},onStartDailyChallenge={},onStartSmartDrill={},onOpenExamDojo={},
                            onOpenCustomLab={},onOpenGamesTab={},onClaimDailyChest={_,_,_,_->},onHighFiveMascot={},onClaimMission={})
                    }
                }
            }
        }
        fun shot(name: String) {
            ui.mainClock.advanceTimeBy(1200)
            ui.runOnIdle {
                val bmp=Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
                host.draw(Canvas(bmp))
                File(dir,"$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG,100,it) }
            }
        }
        shot("studio-landscape")
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("rio_upcoming"))
        shot("gallery")
        ui.runOnIdle { mode=1 }
        shot("orbit")
        ui.runOnIdle { mode=2 }
        shot("home-banner")
        ui.runOnIdle { mode=3 }
        shot("developer-gallery")
        ui.onNodeWithTag("banner_next").performClick()
        shot("next")
    }
}
