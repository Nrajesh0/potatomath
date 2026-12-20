package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.example.ui.components.ThemeAtmosphereBackdrop
import com.example.ui.components.drawFestival
import com.example.ui.theme.AppThemeAtmosphere
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h892dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeBackdropTest {
    @get:Rule val ui = createComposeRule()

    @Test fun everyBackdropRespondsToPhaseAfterSwitchingThemes() {
        lateinit var host: View
        val theme = mutableStateOf(AppThemeAtmosphere.NONE)
        val phase = mutableFloatStateOf(0f)
        ui.setContent {
            host = LocalView.current
            Box(Modifier.size(180.dp, 320.dp).background(Color.Black)) {
                ThemeAtmosphereBackdrop(theme.value, phaseState = phase)
            }
        }
        for (atmosphere in AppThemeAtmosphere.entries) {
            if (atmosphere == AppThemeAtmosphere.NONE) continue
            ui.runOnIdle { theme.value = atmosphere }
            val first = frame(host, phase, 0.14f)
            val second = frame(host, phase, 0.63f)
            assertTrue("Static backdrop: $atmosphere", !first.contentEquals(second))
        }
    }

    @Test fun festivalOnSoftwareCanvasMatchesDirectPaintingAcrossFramesAndThemeChanges() {
        lateinit var host: View
        val night = mutableStateOf(true)
        val direct = mutableStateOf(false)
        val phase = mutableFloatStateOf(0f)
        ui.setContent {
            host = LocalView.current
            Box(Modifier.size(280.dp, 480.dp).background(Color.Black)) {
                if (direct.value) {
                    Box(Modifier.matchParentSize().drawBehind { drawFestival(phase.floatValue, night.value) })
                } else {
                    ThemeAtmosphereBackdrop(
                        if (night.value) AppThemeAtmosphere.AKARI_NIGHT else AppThemeAtmosphere.AKARI_DAWN,
                        phaseState = phase
                    )
                }
            }
        }
        val times = listOf(0.14f, 0.63f)
        for (dark in listOf(true, false)) {
            ui.runOnIdle { night.value = dark; direct.value = false }
            val cached = times.map { frame(host, phase, it) }
            assertTrue("Phase must advance the artwork", !cached[0].contentEquals(cached[1]))
            ui.runOnIdle { direct.value = true }
            times.forEachIndexed { index, t ->
                val reference = frame(host, phase, t)
                var intensity = 0L
                var difference = 0L
                for (i in reference.indices) {
                    for (shift in 0..16 step 8) {
                        val channel = (reference[i] ushr shift) and 255
                        intensity += channel
                        difference += abs(channel - ((cached[index][i] ushr shift) and 255))
                    }
                }
                // Allow small rounding differences when composing the pulsing glow.
                assertTrue("night=$dark phase=$t RGB error=$difference / $intensity",
                    intensity > 0 && difference < intensity * 0.02)
            }
        }
    }

    private fun frame(host: View, phase: androidx.compose.runtime.MutableFloatState, t: Float): IntArray {
        ui.runOnIdle { phase.floatValue = t }
        return ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            val pixels = IntArray(host.width * host.height)
            bitmap.getPixels(pixels, 0, host.width, 0, 0, host.width, host.height)
            bitmap.recycle()
            pixels
        }
    }
}
