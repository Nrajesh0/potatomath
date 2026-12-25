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
    @Test fun iceAndGlass() = screens(0)
    @Test fun bloomAndSummit() = screens(2)
    @Test fun spaceAndRace() = screens(4)
    @Test fun neonAndBlossom() = screens(6)
    @Test fun offers() = screens(8)
    @Test fun narrow() = screens(10)
    private fun screens(index: Int) {
        lateinit var host: View
        val ids = GameCatalog.mascots.filter { it.isLimitedTime }.map { it.id }
        check(ids.size == 8)
        val dir = File("build/organize-previews").apply { mkdirs() }
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            NumSparkTheme {
                CompositionLocalProvider(LocalDeveloperBannerPreview provides true) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            if (index == 10) {
                                CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides
                                    androidx.compose.ui.unit.Density(2f,1.3f)) {
                                    Column(Modifier.width(284.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                        for(i in listOf(0,5,7)) LimitedBanner(ids[i],false,"Open Studio",animated=false) {}
                                    }
                                }
                            } else if (index < 8) {
                                for (id in ids.drop(index).take(2)) {
                                    for (dawn in listOf(false,true)) key(id,dawn) {
                                        LimitedBanner(id,dawn,"Open Studio",animated=false) {}
                                    }
                                }
                            } else {
                                LimitedBanner(ids[0],false,"Open Studio",offer="6,000 coins · 21d left",animated=false) {}
                                LimitedBanner(ids[2],true,"Open Studio",offer="5,500 coins · 12d left",animated=false) {}
                                RioTeaser {}
                                LimitedShelf(GameCatalog.mascots.filter { it.isLimitedTime },false) {}
                            }
                        }
                    }
                }
            }
        }
        fun shot(name: String) {
            ui.mainClock.advanceTimeBy(350)
            ui.runOnIdle {
                val bmp=Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
                host.draw(Canvas(bmp))
                File(dir,"$name.jpg").outputStream().use { Bitmap.createScaledBitmap(bmp,390,844,true).compress(Bitmap.CompressFormat.JPEG,88,it) }
                File(dir,"$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG,100,it) }
            }
        }
        shot("set$index")
    }
}
