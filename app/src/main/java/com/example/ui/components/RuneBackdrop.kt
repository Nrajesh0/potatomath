package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.State
import kotlin.math.sin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

@Composable
internal fun RuneBackdrop(night: Boolean, modifier: Modifier, phase: State<Float>? = null) {
    Box(modifier) {
        RuneSky(night, Modifier.matchParentSize())
        // The forest stays cached. Only the floating lights follow the theme clock.
        if (phase != null) Canvas(Modifier.matchParentSize()) {
            val time = phase.value
            val unit = size.minDimension
            val light = if (night) Color(0xffffdfa0) else Color(0xffab427c)
            repeat(16) { i ->
                val progress = (time + i * .381966f) % 1f
                val pulse = sin(progress * Math.PI.toFloat())
                val x = (i * 11 % 17 + 1) / 18f
                val point = Offset(
                    size.width * x + unit * .036f * sin(progress * 6.2831855f + i),
                    size.height * (.98f - progress * (.4f + .15f * (i % 4))),
                )
                val radius = unit * (.003f + .001f * (i % 3))
                drawCircle(light.copy(alpha = .13f * pulse), radius * 3f, point)
                drawCircle(light.copy(alpha = .78f * pulse), radius, point)
            }
        }
    }
}

@Composable
private fun RuneSky(night: Boolean, modifier: Modifier) {
    Box(modifier.graphicsLayer().drawWithCache {
        val w = size.width
        val h = size.height
        val unit = size.minDimension.coerceAtLeast(1f)
        val sky = if (night) Color(0xffc592ff) else Color(0xffff95aa)
        val ink = if (night) Color(0xff130f29) else Color(0xff8a537a)
        val moon = Offset(.81f*w, .23f*h)
        val halo = Brush.radialGradient(listOf(sky.copy(.45f),Color.Transparent),moon,.46f*unit)
        val pines = Path().apply {
            repeat(28) { i ->
                val x = i*w/27
                val y = h - unit*(.1f + .013f*(i*17%13))
                repeat(3) { j ->
                    val branch = y + unit*.038f*j
                    val span = unit*(.035f+.014f*j)
                    moveTo(x,branch)
                    lineTo(x-span,branch+.091f*unit)
                    lineTo(x+span,branch+.091f*unit)
                    close()
                }
                addRect(Rect(x-unit*.008f,y+.12f*unit,x+unit*.008f,h))
            }
        }
        onDrawBehind {
            drawCircle(halo,.46f*unit,moon)
            drawCircle(Color(0xffffe9cf).copy(.74f),.104f*unit,moon)
            repeat(39) {
                val p = Offset(w*(it*19%41)/41f,h*(it*29%43)/43f)
                drawCircle(sky.copy(.65f),unit*(.002f+it%3*.001f),p)
            }
            drawPath(pines,ink.copy(.38f))
        }
    })
}

internal fun DrawScope.drawRuneReveal(angle: Float) {
    val r = size.minDimension
    rotate(angle) {
        repeat(8) {
            rotate(it*45f) {
                val p = center + Offset(r*.4f,0f)
                drawCircle(Color(0xffcc9bff),r*.024f,p)
                repeat(3) { j ->
                    drawCircle(Color(0xffffdfb1),r*.01f,p+Offset(r*.034f,(j-1)*r*.024f))
                }
            }
        }
    }
}
