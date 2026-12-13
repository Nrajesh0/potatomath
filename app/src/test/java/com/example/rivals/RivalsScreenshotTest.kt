package com.example.rivals

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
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

    @Test fun portrait() = render(listOf(
        Scene("01-lobby", lobby),
        Scene("02-add-friend", lobby, page = "add"),
        Scene("03-request", lobby + ("friends" to listOf(mapOf("code" to friend,"status" to "received")))),
        Scene("04-challenge", lobby, page = friend),
        Scene("05-invitation", duel, "invited", seconds = 72),
        Scene("06-countdown", duel, "countdown", seconds = 4),
        Scene("07-duel", duel, "playing", seconds = 36),
        Scene("08-results", duel, "result"),
        Scene("09-no-friends", lobby + ("friends" to emptyList<Map<String,String>>())),
        Scene("10-waiting", duel, "waiting", seconds = 64)
    ))

    @Test @Config(qualifiers = "w892dp-h412dp-land-xhdpi", sdk = [34])
    fun landscape() = render(listOf(Scene("11-landscape", duel, "playing", seconds = 36)))

    private fun render(scenes: List<Scene>) {
        assumeTrue(System.getenv("RIVALS_PREVIEWS") == "true")
        val folder = File("build/rivals-previews").apply { mkdirs() }
        val current = mutableStateOf(scenes.first())
        lateinit var host: View
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            val scene = current.value
            key(scene.name) {
                val deadline = remember { SystemClock.elapsedRealtime() + scene.seconds * 1000L }
                NumSparkTheme {
                    RivalScreen(scene.data + ("phase" to scene.phase), deadline, false, "",
                        scene.phase, scene.page, {}, {}, { _, _ -> }, {}, {})
                }
            }
        }
        for (scene in scenes) {
            ui.runOnUiThread { current.value = scene }
            ui.mainClock.advanceTimeBy(760)
            ui.waitForIdle()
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
}
