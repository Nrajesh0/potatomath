package com.example.ui.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser

// One last style per existing artwork path. Animated colors cannot grow the cache.
internal class MascotPath(data: String) {
    val path = PathParser().parsePathString(data).toPath()
    private var top = Color.Unspecified
    private var bottom = Color.Unspecified
    private var start = 0
    private var end = 0
    private var fill: Brush? = null
    private var outline: Stroke? = null

    fun gradient(a: Color, b: Color, y: Int, z: Int): Brush {
        val previous = fill
        if (previous != null && top == a && bottom == b && start == y && end == z) return previous
        top = a
        bottom = b
        start = y
        end = z
        return Brush.verticalGradient(listOf(a, b), y.toFloat(), z.toFloat()).also { fill = it }
    }

    fun stroke(width: Float, cap: StrokeCap = StrokeCap.Butt): Stroke {
        val previous = outline
        if (previous != null && previous.width == width && previous.cap == cap) return previous
        return Stroke(width, cap = cap, join = StrokeJoin.Round).also { outline = it }
    }
}
