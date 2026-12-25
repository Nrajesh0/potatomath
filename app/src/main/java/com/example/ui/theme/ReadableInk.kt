package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Use the theme's preferred ink when it is readable on the resolved opaque surface. */
internal fun Color.readableInk(preferred: Color): Color {
    val bg = luminance()
    val ink = preferred.copy(alpha = 1f)
    val fg = ink.luminance()
    if ((maxOf(bg, fg) + .05f) / (minOf(bg, fg) + .05f) >= 4.5f) return ink
    return if (bg > .179f) Color.Black else Color.White
}
