package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

@Composable
internal fun ReiBackdrop(night: Boolean, modifier: Modifier, phase: State<Float>? = null) {
    Box(modifier) {
        ReiSky(night, Modifier.matchParentSize())
        // Only the orbiting lights redraw with the shared theme clock.
        if (phase != null) Canvas(Modifier.matchParentSize()) {
            val turn = phase.value * (2 * Math.PI).toFloat()
            val sun = Offset(size.width * .78f, size.height * .29f)
            val r = size.minDimension
            val light = if (night) Color(0xFFAAFFF8) else Color(0xFF6233BA)
            rotate(-24f, sun) {
                repeat(4) { i ->
                    val angle = turn * (4 - i) + i * 1.7f
                    val half = orbitRadii(r, i)
                    val point = sun + Offset(half.x * cos(angle), half.y * sin(angle))
                    drawCircle(light.copy(alpha = .18f), r * .019f, point)
                    drawCircle(light, r * .008f, point)
                }
            }
        }
    }
}

private fun orbitRadii(r: Float, index: Int) =
    Offset(r * (.22f + index * .16f), r * (.052f + index * .044f))

@Composable
private fun ReiSky(night: Boolean, modifier: Modifier) {
    Canvas(modifier.graphicsLayer()) {
        val tint = if (night) Color(0xFF55F8EF) else Color(0xFF6233BA)
        val sun = Offset(size.width * .78f, size.height * .29f)
        val r = size.minDimension
        drawCircle(Brush.radialGradient(listOf(tint.copy(.24f), Color.Transparent), sun, r*.55f), r*.55f, sun)
        repeat(52) {
            val point = Offset(size.width * (it*37%53)/53, size.height * (it*79%101)/101)
            drawCircle(tint.copy(.34f), r*(.002f + it%3*.001f), point)
        }
        rotate(-24f, sun) {
            repeat(4) {
                val half = orbitRadii(r, it)
                drawOval(tint.copy(.22f), sun-half, Size(half.x*2,half.y*2),style=Stroke(r*.003f))
            }
        }
    }
}

internal fun DrawScope.drawReiOrbit(angle: Float) {
    val r = size.minDimension
    rotate(angle) {
        repeat(3) {
            rotate(it*60f) {
                val half = Offset(.44f*r, .16f*r)
                drawOval(Color(0x995AFCEF), center-half, Size(half.x*2,half.y*2),style=Stroke(r*.006f))
                drawCircle(Color.White, r*.014f,center+Offset(half.x,0f))
            }
        }
    }
}
