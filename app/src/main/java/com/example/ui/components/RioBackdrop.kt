package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.*

@Composable
internal fun RioBackdrop(night: Boolean, modifier: Modifier, phase: State<Float>? = null) {
    // Retain the city and rails on their own display list. Only the light layer reads the clock.
    Box(modifier) {
        Box(
            Modifier.matchParentSize().graphicsLayer().drawWithCache {
                val skyline = RioSky(size.width, size.height, night)
                onDrawBehind { with(skyline) { paintSky() } }
            }
        )
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            drawRioLights(phase?.value ?: .25f, night)
        }
    }
}

internal class RioSky(val w: Float, val h: Float, val night: Boolean) {
    private val warm = if (night) Color(0xFFFF9233) else Color(0xFFFF713D)
    private val cool = if (night) Color(0xFF16EDFF) else Color(0xFF00889A)
    private val sun = Offset(.81f * w, .19f * h)
    private val radius = .19f * min(w, h).coerceAtLeast(1f)
    private val glow =
        Brush.radialGradient(listOf(warm.copy(alpha = .32f), Color.Transparent), sun, radius * 2.1f)
    private val disc =
        Brush.verticalGradient(listOf(Color(0xFFFFDA63), warm), sun.y - radius, sun.y + radius)
    private val horizon =
        Path().apply {
            if (!night) {
                // Boardwalk supports and the rippling waterline.
                moveTo(0f, .73f * h)
                for (i in 0..7) {
                    val x = i * w / 8
                    cubicTo(
                        x + w * .038f,
                        .68f * h,
                        x + w * .085f,
                        .78f * h,
                        x + w * .125f,
                        .73f * h,
                    )
                }
                lineTo(w, h)
                lineTo(0f, h)
                close()
                for (i in 0..8) {
                    val x = (i + .25f) * w / 9
                    addRect(androidx.compose.ui.geometry.Rect(x, .65f * h, x + .016f * w, .73f * h))
                }
            } else
                for (i in 0..17) {
                    val x = i * w / 18
                    val top = h * (.84f - .015f * ((i * 7) % 11))
                    addRect(androidx.compose.ui.geometry.Rect(x, top, x + w * .052f, h))
                    if (i % 3 == 1)
                        addRect(
                            androidx.compose.ui.geometry.Rect(
                                x + .02f * w,
                                top - .045f * h,
                                x + .024f * w,
                                top,
                            )
                        )
                }
        }
    private val rails =
        Path().apply {
            moveTo(-.1f * w, .83f * h)
            cubicTo(.29f * w, 1.02f * h, .68f * w, .86f * h, 1.1f * w, .52f * h)
        }
    private val stroke = Stroke(radius * .043f)
    private val halo = Stroke(radius * .17f)

    fun DrawScope.paintSky() {
        drawCircle(glow, radius * 2.1f, sun)
        drawCircle(disc, radius, sun, alpha = if (night) .28f else .46f)
        drawPath(horizon, cool, alpha = if (night) .074f else .12f)
        if (night) {
            for (i in 0..17) {
                val y = h * (.84f - .015f * ((i * 7) % 11))
                for (j in 1..3) drawLine(
                    if (i % 3 == 0) warm else cool,
                    Offset((i + .2f) * w / 18, y + j * h * .023f),
                    Offset((i + .55f) * w / 18, y + j * h * .023f),
                    radius * .025f,
                    alpha = .22f,
                )
            }
        } else {
            drawLine(
                cool,
                Offset(0f, .675f * h),
                Offset(w, .675f * h),
                radius * .055f,
                alpha = .18f,
            )
            for (i in 0..6) {
                val x = w * (.73f + .033f * sin(i * 2f))
                val y = h * (.755f + i * .032f)
                drawLine(
                    warm,
                    Offset(x, y),
                    Offset(x + w * (.16f - .014f * i), y),
                    radius * .04f,
                    StrokeCap.Round,
                    alpha = .29f,
                )
            }
        }
        for (i in 0..1) translate(0f, i * .024f * h) {
            val c = if (i == 0) cool else warm
            drawPath(rails, c, alpha = .05f, style = halo)
            drawPath(rails, c, alpha = .34f, style = stroke)
        }
    }
}

internal fun DrawScope.drawRioLights(phase: Float, night: Boolean) {
    val w = size.width
    val h = size.height
    val unit = min(w, h)
    for (i in 0..13) {
        val t = (phase * (2 + i % 3) + i * .618034f) % 1f
        val x = w * (if (i % 2 == 0) t else 1 - t)
        val y = h * (.08f + (i * 7 % 13) * .063f)
        val tone =
            if (i % 3 == 0) Color(0xFFFF9834)
            else if (night) Color(0xFF81F6FF) else Color(0xFF047F99)
        drawLine(
            tone,
            Offset(x, y),
            Offset(x + unit * .038f, y - unit * .012f),
            unit * .004f,
            StrokeCap.Round,
            alpha = .48f * sin(t * PI.toFloat()).coerceAtLeast(0f),
        )
    }
}
