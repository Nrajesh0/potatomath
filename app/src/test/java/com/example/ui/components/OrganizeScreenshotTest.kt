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
    @Test fun render() {
        lateinit var host: View
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            NumSparkTheme {
                RioAvatar(PipMood.IDLE,"hat_none","color_default","fx_none",0,0,false,Modifier.size(260.dp))
            }
        }
        ui.mainClock.advanceTimeBy(600)
        ui.runOnIdle {
            val bmp=Bitmap.createBitmap(520,520,Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bmp))
            val dir=File("build/pieces").apply { mkdirs() }
            File(dir,"rio.png").outputStream().use { check(bmp.compress(Bitmap.CompressFormat.PNG,100,it)) }
        }
    }
}
