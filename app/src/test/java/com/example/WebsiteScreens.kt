package com.example
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.repository.NumSparkRepository
import com.example.ui.components.UnlockCelebrationOverlay
import com.example.ui.screens.*
import com.example.ui.theme.NumSparkTheme
import com.example.viewmodel.*
import java.io.File
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w390dp-h844dp-port-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WebsiteScreens {
 @get:Rule val ui = createComposeRule()
 @Test fun train() = show("train")
 @Test fun quests() = show("quests")
 @Test fun games() = show("games")
 @Test fun studio() = show("studio")
 @Test fun stats() = show("stats")
 @Test fun mathdrop() = show("mathdrop")
 @Test fun sprint() = show("sprint")
 @Test fun freya() = show("freya")
 private fun show(name:String) {
    val p=UserProfileEntity(displayName="Alex",totalSolved=120,totalCorrect=110,bestQpm=24.0,bestScore=1260,currentStreak=4,bestStreak=4)
    val m=p.equippedMascotId
    val h=p.equippedHatId
    val c=p.equippedColorId
    val f=p.equippedFxId
    val day=java.time.LocalDate.now().toEpochDay()
    val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),NumSparkDatabase::class.java).allowMainThreadQueries().build()
    val vm=GameSessionViewModel(NumSparkRepository(db.numSparkDao()))
    lateinit var host: View
    ui.mainClock.autoAdvance=false
    if(name=="sprint") ui.runOnUiThread { vm.startSession(GameMode.SPEED_DRILL,Difficulty.EASY,120,OperationType.MIXED,true) }
    ui.setContent {
      host=LocalView.current
      NumSparkTheme {
       Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when(name) {
          "train" -> HomeScreen(profile=p,quickConfig=QuickDrillConfig(),dailyMissions=emptyList(),weeklyMissions=emptyList(),operationStats=emptyList(),heatmapActivity=emptyMap(),claimedChestIds=emptySet(),completedLessonCount=0,totalLessonCount=50,todayEpochDay=day,showStreakReward=false,onClaimStreakReward={},onOpenSettings={},onSelectDifficulty={},onSelectDuration={},onSelectOperation={},onStartSpeedDrill={},onStartSurvival={},onStartDailyChallenge={},onStartSmartDrill={},onOpenExamDojo={},onOpenCustomLab={},onOpenGamesTab={},onClaimDailyChest={_,_,_,_->},onHighFiveMascot={},onClaimMission={})
          "quests" -> QuestMapScreen(emptyMap(),emptySet(),m,h,c,f,{},{},{})
          "games" -> GamesHubScreen(profile=p,modeRecords=emptyMap(),onOpenBotArena={},onLaunchMathDrop={},onLaunchTrueFalse={},onLaunchTargetMatrix={},onLaunchOperatorRush={},onLaunchSplitDuel={},onOpenSettings={})
          "stats" -> StatsScreen(profile=p,recentSessions=emptyList(),modeRecords=emptyMap(),operationStats=emptyList(),heatmapActivity=mapOf(day to 30),todayEpochDay=day,onTrainOperation={},onOpenSettings={})
          "studio","freya" -> VaultProfileScreen(p,setOf(m,h,c,f),day,onBuyOrEquipMascot={},onBuyOrEquipReward={},onBuyStreakFreeze={},onBuyPrestigeStar={},onUpdateDisplayName={},onOpenSettings={})
          "mathdrop" -> MathDropGameScreen(Difficulty.MEDIUM,2450,m,h,c,f,false,false,{},{},{_,_,_,_,_,_,_,_,_,_,_->},{})
          "sprint" -> GamePlayScreen(viewModel=vm,highScore=1260,soundEnabled=false,hapticsEnabled=false,equippedMascotId=m,equippedHatId=h,equippedColorId=c,equippedFxId=f,onToggleSound={},onToggleHaptics={},onExit={},onPlayAgain={})
        }
        if(name=="freya") UnlockCelebrationOverlay(UnlockCelebrationEvent("freya","Freya","Frost Queen","Limited Edition",mascotId=GameCatalog.FROST_QUEEN_MASCOT_ID,hatId=h,colorId=c,fxId=f,accentHex=0xFF38BDF8,isMascot=true),false,{})
       }
      }
    }
    ui.mainClock.advanceTimeBy(when(name){"mathdrop"->7900L;"sprint"->5300L;else->1500L})
    ui.waitForIdle()
    ui.runOnIdle {
      val bitmap=Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
      host.draw(Canvas(bitmap))
      File("build/website").mkdirs()
      File("build/website/$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
      bitmap.recycle()
    }
    db.close()
 }
}
