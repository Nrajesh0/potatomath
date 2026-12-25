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
class ProfileScreenshotTest {
    @get:Rule val ui = createComposeRule()
    @Test fun banner() = render(0)
    @Test fun orbit() = render(1)
    @Test fun panorama() = render(2)

    private fun render(style:Int) {
        lateinit var host: View
        val pick = androidx.compose.runtime.mutableStateOf("mascot_frost_queen")
        val ids = setOf("mascot_pip", GameCatalog.FROST_QUEEN_MASCOT_ID)
        ui.mainClock.autoAdvance = false
        PortraitSample.style=style
        ui.setContent {
            host = LocalView.current
            NumSparkTheme(surfaceThemeId = SurfaceThemePreset.entries.first { it.isDark }.id) {
                Surface(Modifier.fillMaxSize()) {
                    androidx.compose.runtime.key(pick.value) {
                        CompanionJournal(
                            UserProfileEntity(displayName = "Rajesh", mascotBondXp = 543, soundEnabled = false, equippedMascotId=pick.value),
                            GameCatalog.mascots.filter { it.id in ids }, "sample"
                        ) {}
                    }
                }
            }
        }
        for (who in listOf("freya","rook")) {
            ui.runOnIdle { pick.value=if(who=="freya") GameCatalog.FROST_QUEEN_MASCOT_ID else "mascot_pip" }
            ui.mainClock.advanceTimeBy(800)
            val dir=File("build/loops/$who$style").apply { mkdirs() }
            val bitmap=Bitmap.createBitmap(780,1560,Bitmap.Config.ARGB_8888)
            for (frame in 0 until 72) {
                ui.runOnIdle { PortraitSample.phase=frame/72f }
                ui.mainClock.advanceTimeBy(56,ignoreFrameDuration=true)
                ui.runOnIdle {
                    check(host.width==780 && host.height==1560) { "Size ${host.width} by ${host.height}" }
                    host.draw(Canvas(bitmap))
                    File(dir,"$frame.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                }
            }
            bitmap.recycle()
        }
    }
}
