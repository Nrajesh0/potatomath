package com.example.league

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsNotEnabled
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
    private val board:Data=mapOf(
        "joined" to true, "tier" to 2, "highest" to 2, "next" to 2, "rewards" to true, "target" to 800, "rank" to 1,
        "simulated" to 19, "humanCount" to 1, "week" to 5, "ends" to 348000000L,
        "entries" to listOf("Aarav","Kavya","Mango Wizard","Dev","Tara","Rohan","Priya","Kiran").mapIndexed { i,n ->
            mapOf("name" to n,"face" to listOf("mascot_pip","mascot_mochi","mascot_astro")[i%3],
                "key" to "test$i","mine" to (i==2),"xp" to 910-95*i)
        }
    )
    @Test fun closedLeagueShowsPreviewWithoutSprintOrEnrollment() {
        lateinit var host:View
        ui.mainClock.autoAdvance=false
        ui.setContent {
            host=LocalView.current
            NumSparkTheme {
                com.example.ui.components.StatsLeaderboardSection(
                    profile=com.example.data.local.UserProfileEntity(),
                    weeklyLeaderboardEnabled=false, emailVerified=true, currentUserUid="tester",
                    checkAvailability={ "Closed" })
            }
        }
        ui.mainClock.advanceTimeBy(600)
        ui.onNodeWithText("COMING SOON").assertIsDisplayed()
        ui.onNodeWithText("Potato League").assertIsDisplayed()
        ui.onNodeWithTag("leaderboard_start_btn").assertDoesNotExist()
        ui.onNodeWithText("Join league").assertDoesNotExist()
        if(System.getenv("LEAGUE_PREVIEWS")=="true") save(host,"closed")
    }
    @Test fun rankedProgressSeparatesPendingPracticeAndEligibleRank() {
        val snapshot=Snapshot(board + mapOf("practiceCap" to 2000,"practiceToday" to 200,
            "sprintCap" to 1000,"sprintToday" to 350),checked=SystemClock.elapsedRealtime(),pending=2)
        ui.mainClock.autoAdvance=false
        ui.setContent {
            NumSparkTheme { LeagueContent(snapshot,"",{},{}) { _,_ -> } }
        }
        ui.mainClock.advanceTimeBy(1200)
        ui.onNodeWithText("#1").assertIsDisplayed()
        ui.onNodeWithText("1800 XP left today").assertIsDisplayed()
        ui.onNodeWithText("650 XP left today").assertIsDisplayed()
        ui.onNodeWithText("Pending uploads · 2. XP is confirmed after sync.").assertIsDisplayed()
    }

    @Test fun standings()=render("standings",board,"Standings")
    @Test fun join()=render("join",mapOf("joined" to false,"ends" to 5000000L,
        "choices" to listOf("Mango Wizard","Aarav","Priya","Isha")),"Join league")
    @Test @Config(sdk=[34],qualifiers="w360dp-h720dp-port-xhdpi")
    fun promotion()=render("promotion",board+mapOf("tier" to 3,"next" to 4,"highest" to 3,"target" to 0),"On track for Sapphire")

    private fun render(name:String,data:Data,expected:String) {
        assumeTrue(System.getenv("LEAGUE_PREVIEWS")=="true")
        var submitted:Pair<String,String>?=null
        lateinit var host:View
        ui.mainClock.autoAdvance=false
        val snapshot=Snapshot(data,mapOf("test2" to 6),SystemClock.elapsedRealtime())
        ui.setContent {
            host=LocalView.current
            NumSparkTheme(surfaceThemeId=if(name=="promotion") "dark_navy" else "light_paper") { LeagueContent(snapshot,"",{},{} ) { action,value -> submitted=action to value } }
        }
        ui.mainClock.advanceTimeBy(1200)
        ui.waitForIdle()
        ui.onNodeWithText(expected).assertIsDisplayed()
        if(name=="join") {
            ui.onNodeWithText("Join league").assertIsNotEnabled()
            ui.onNodeWithText("Nickname").performTextInput("Caf\u00e9")
            ui.mainClock.advanceTimeBy(400)
            ui.onNodeWithText("Join league").assertIsNotEnabled()
            ui.onNodeWithText("Nickname").performTextReplacement("Orbit_42")
            ui.mainClock.advanceTimeBy(400)
            ui.onNodeWithText("Join league").performClick()
            ui.runOnIdle { check(submitted==("join" to "Orbit_42")) }
        }
        if (name=="standings") {
            ui.onNodeWithText("Includes simulated players").assertIsDisplayed()
            ui.onNodeWithText("Overall #3 · 1 scoring player").assertIsDisplayed()
            ui.onNodeWithText("80 XP to Emerald").assertIsDisplayed()
            ui.onNodeWithText("#1").assertIsDisplayed()
            ui.onNodeWithText("720 XP").assertIsDisplayed()
        }
        save(host,name)
        if(name=="standings") {
            ui.onNodeWithText("Mango Wizard").performClick()
            ui.mainClock.advanceTimeBy(1000)
            ui.onNodeWithText("Nickname").performTextReplacement("Neha04")
            ui.mainClock.advanceTimeBy(400)
            ui.onNodeWithText("Save nickname").performClick()
            ui.runOnIdle { check(submitted==("rename" to "Neha04")) }
        }
    }

    private fun save(host:View,name:String) {
        ui.runOnIdle {
            val image=Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
            host.draw(Canvas(image))
            val folder=File("build/league-previews").apply { mkdirs() }
            File(folder,"$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG,100,it)) }
            image.recycle()
        }
    }
}
