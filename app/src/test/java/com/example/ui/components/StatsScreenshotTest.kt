package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.local.PracticeDay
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
@Config(sdk = [34], qualifiers = "w390dp-h740dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StatsScreenshotTest {
    @get:Rule val ui = createComposeRule()
    @Test fun light() = render("speed", false)
    @Test fun dark() = render("accuracy", true)
    @Test @Config(sdk=[34], qualifiers="w320dp-h680dp-port-xhdpi")
    fun compact() = render("questions", false)
    private fun render(name:String, dark:Boolean) {
        lateinit var host: View
        val days = (0..179).filter { it % 13 != 3 }.map {
            val count = 35L + (it * 31 % 55)
            PracticeDay(20810L - it, count, count - (it * 7 % 13), 2L, 45.0 - (it * 5 % 16))
        }
        ui.setContent {
            host = LocalView.current
            NumSparkTheme(surfaceThemeId = SurfaceThemePreset.entries.first { it.isDark == dark }.id) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(18.dp)) { PracticeTrendsCard(days, 20810L) }
                }
            }
        }
        if (dark) {
            ui.onNodeWithTag("period_30").performClick()
            ui.onNodeWithTag("trend_ACCURACY").performClick()
        }
        if (name == "questions") {
            ui.onNodeWithTag("period_90").performClick()
            ui.onNodeWithTag("trend_VOLUME").performClick()
        }
        ui.mainClock.advanceTimeBy(1000)
        ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            val dir = File("build/stats-previews").apply { mkdirs() }
            File(dir, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
        }
    }
}