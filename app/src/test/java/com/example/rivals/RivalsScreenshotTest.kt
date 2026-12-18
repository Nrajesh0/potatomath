package com.example.rivals

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import com.example.ui.theme.NumSparkTheme
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Only the CI preview job opts in. No authentication, invitations or live data.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h892dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RivalsScreenshotTest {
    @get:Rule val ui = createComposeRule()

    private val friend = "654321"
    private val lobby = mapOf(
        "rewards" to true, "rewardCount" to 1, "rewardDays" to 2,
        "enabled" to true, "code" to "123456", "alerts" to true,
        "friends" to listOf(mapOf("code" to friend,"status" to "friend"))
    )
    private val duel = lobby + mapOf(
        "id" to "demo", "opponent" to friend, "mode" to "Mixed", "level" to "Medium",
        "score" to 12, "rival" to 9, "index" to 9,
        "question" to "12 × 7", "options" to listOf(82, 85, 84, 86)
    )
    private data class Scene(val name: String, val data: StateMap, val phase: String = "",
                             val page: String = "", val seconds: Int = 0)

    @Test fun lobbyScreen() = render(Scene("01-lobby", lobby))
    @Test fun addFriend() = render(Scene("02-add-friend", lobby, page = "add"))
    @Test fun request() = render(Scene("03-request", lobby + ("friends" to listOf(mapOf("code" to friend,"status" to "received")))))
    @Test fun challenge() = render(Scene("04-challenge", lobby, page = friend))
    @Test fun invitation() = render(Scene("05-invitation", duel, "invited", seconds = 72))
    @Test fun countdown() = render(Scene("06-countdown", duel, "countdown", seconds = 4))
    @Test fun duelScreen() = render(Scene("07-duel", duel, "playing", seconds = 36))
    @Test fun results() = render(Scene("08-results", duel + mapOf("reason" to "earned","xp" to 35,"coins" to 20), "result"))
    @Test fun emptyLobby() = render(Scene("09-no-friends", lobby + ("friends" to emptyList<Map<String,String>>())))
    @Test fun waiting() = render(Scene("10-waiting", duel, "waiting", seconds = 64))
    @Test fun readiness() = render(Scene("12-ready", duel, "ready", seconds = 22))
    @Test fun history() = render(Scene("13-history", duel + ("history" to listOf(duel)), page = "history"))

    @Test @Config(qualifiers = "w892dp-h412dp-land-xhdpi", sdk = [34])
    fun landscape() = render(Scene("11-landscape", duel, "playing", seconds = 36))

    private fun render(scene: Scene) {
        assumeTrue(System.getenv("RIVALS_PREVIEWS") == "true")
        val folder = File("build/rivals-previews").apply { mkdirs() }
        lateinit var host: View
        val actions = mutableListOf<Pair<String, Any?>>()
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            val deadline = remember { SystemClock.elapsedRealtime() + scene.seconds * 1000L }
            NumSparkTheme {
                RivalScreen(scene.data + ("phase" to scene.phase), deadline, false, "",
                    scene.phase, scene.page, {}, {}, { action, data -> actions.add(action to data["code"]) }, {}, {})
            }
        }
        ui.mainClock.advanceTimeBy(760)
        ui.waitForIdle()
        if (scene.name == "03-request") {
            ui.onNodeWithText("Accept").performScrollTo()
            ui.mainClock.advanceTimeBy(400)
            ui.onNodeWithText("Accept").assertIsDisplayed().performClick()
            ui.runOnIdle { check(actions.single() == ("accept" to friend)) }
        }
        if (scene.name == "01-lobby") ui.onNodeWithText("Add friend").assertIsDisplayed()
        if (scene.name == "01-lobby") ui.onNodeWithText("DAILY DUELS  1/3").assertIsDisplayed()
        if (scene.name == "08-results") ui.onNodeWithText("+35 XP  ·  +20 coins").assertIsDisplayed()
        ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            File(folder, scene.name + ".png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.recycle()
        }
    }
}
