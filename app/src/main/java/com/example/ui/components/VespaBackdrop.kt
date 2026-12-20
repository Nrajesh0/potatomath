package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

@Composable
internal fun VespaBackdrop(night: Boolean, modifier: Modifier, phase: State<Float>? = null) {
    // Keep the track, floodlights and checkered kerb off the animation clock.
    Box(modifier) {
        Box(
            Modifier.matchParentSize().graphicsLayer().drawWithCache {
                val w = size.width
                val h = size.height
                val unit = min(w, h).coerceAtLeast(1f)
                val line = if (night) Color(0xFFFF559E) else Color(0xFF00836A)
                val trim = if (night) Color(0xFF68FFDB) else Color(0xFFE04280)
                val sun = Offset(.81f * w, .23f * h)
                val glow =
                    Brush.radialGradient(
                        listOf(trim.copy(alpha = .26f), Color.Transparent),
                        sun,
                        .52f * unit,
                    )
                val bend =
                    Path().apply {
                        moveTo(-.1f * w, .99f * h)
                        cubicTo(.36f * w, .66f * h, .92f * w, .98f * h, 1.1f * w, .47f * h)
                    }
                val road = Stroke(.26f * unit)
                val stripe = Stroke(.016f * unit)
                val dashes =
                    Stroke(
                        .012f * unit,
                        pathEffect =
                            PathEffect.dashPathEffect(floatArrayOf(unit * .07f, unit * .045f)),
                    )
                onDrawBehind {
                    drawCircle(glow, .52f * unit, sun)
                    for (i in 0..3) drawCircle(
                        trim.copy(alpha = .18f),
                        unit * (.115f + i * .023f),
                        sun,
                        style = Stroke(unit * .006f),
                    )
                    drawPath(bend, line.copy(alpha = .13f), style = road)
                    drawPath(bend, trim.copy(alpha = .54f), style = dashes)
                    for (s in listOf(-1, 1)) translate(0f, s * unit * .114f) {
                        drawPath(bend, line.copy(alpha = .44f), style = stripe)
                    }
                    val tile = unit * .036f
                    for (i in 0..10) for (j in 0..2) if ((i + j) % 2 == 0)
                        drawRect(
                            line.copy(alpha = .28f),
                            Offset(w - (i + 1) * tile, h - (j + 1) * tile),
                            Size(tile, tile),
                        )
                }
            }
        )
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            drawCircuitLights(phase?.value ?: .28f, night)
        }
    }
}

internal fun DrawScope.drawCircuitLights(phase: Float, night: Boolean) {
    val u = min(size.width, size.height)
    for (i in 0..11) {
        val t = (phase * (2 + i % 3) + .618034f * i) % 1f
        val start = Offset(t * size.width, size.height * (.15f + .068f * i) - .13f * u * t)
        val color =
            if (i % 3 == 0) Color(0xFFFF458A)
            else if (night) Color(0xFF60FFDC) else Color(0xFF007A69)
        drawLine(
            color,
            start,
            start + Offset(.085f * u, -.02f * u),
            .006f * u,
            StrokeCap.Round,
            alpha = .6f * sin(t * PI.toFloat()).coerceAtLeast(0f),
        )
    }
}
