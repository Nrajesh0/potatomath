package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadableInkTest {
    @Test fun lightDarkAndMidtoneSurfacesAlwaysHaveReadableLabels() {
        for (v in 0..255) {
            val surface = Color(v, v, v)
            for (preferred in listOf(Color.White, Color.Black, Color(0xfff2ac29), surface)) {
                val bg = surface.luminance()
                val fg = surface.readableInk(preferred).luminance()
                assertTrue((maxOf(bg, fg) + .05f) / (minOf(bg, fg) + .05f) >= 4.5f)
            }
        }
    }
}
