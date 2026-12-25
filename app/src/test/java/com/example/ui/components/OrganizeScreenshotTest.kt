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
        var profile by mutableStateOf(UserProfileEntity(displayName="Rajesh", mascotBondXp=720, sparkCoins=1650, sparkGems=15, streakFreezes=2,
            equippedMascotId=id,soundEnabled=false,hapticsEnabled=false))
        val ids = setOf("mascot_pip",id,"mascot_mochi","mascot_kibo","mascot_astro")
        var mode by mutableIntStateOf(0)
        val dir = File("build/organize-previews").apply { mkdirs() }
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            NumSparkTheme(equippedThemeId = if(mode == 4) GameCatalog.FROST_THEME_GLACIER_ID else if(mode == 3) GameCatalog.FROST_THEME_BOREALIS_ID else GameCatalog.DEFAULT_THEME_ID) {
                Surface(Modifier.fillMaxSize()) {
                    when(mode) {
                        0 -> VaultProfileScreen(profile=profile,unlockedRewardIds=ids,onBuyOrEquipMascot={},onBuyOrEquipReward={},
                            onBuyStreakFreeze={},onBuyPrestigeStar={},onUpdateDisplayName={},onOpenSettings={})
                        1 -> CompanionJournal(profile,GameCatalog.getMascotById(id),"sample") {}
                        3, 4 -> Column {
                            var selected by remember { mutableStateOf(StatsRunFilter.ALL) }
                            StatsRecentSessionsBlock(selected, { selected = it }, emptyList(), 20700L)
                            GamesHubScreen(profile = profile, modeRecords = emptyMap(), onOpenBotArena = {},
                                onLaunchMathDrop = {}, onLaunchTrueFalse = {}, onLaunchTargetMatrix = {},
                                onLaunchOperatorRush = {}, onLaunchSplitDuel = {}, onOpenSettings = {})
                        }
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
        shot("studio")
        ui.runOnIdle { mode=1 }
        shot("orbit")
        ui.runOnIdle { mode=2 }
        shot("home")
        ui.runOnIdle { profile = profile.copy(mascotBondXp = 159) }
        shot("default")
        ui.onNodeWithTag("home_companion_banner").assertDoesNotExist()
        ui.runOnIdle { profile = profile.copy(mascotBondXp = 160) }
        shot("ring")
        ui.onNodeWithTag("home_companion_banner").assertDoesNotExist()
        for (index in 3..4) {
            ui.runOnIdle { mode=index }
            ui.mainClock.advanceTimeBy(800)
            ui.onNode(hasScrollToIndexAction() and
                androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))
                .performScrollToNode(hasTestTag("game_card_target_24"))
            ui.onNodeWithTag("runs_filter_sprints").performClick()
            shot("contrast$index")
        }
    }
}
