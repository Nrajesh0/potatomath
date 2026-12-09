package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val choreographyScratchPath = Path()

/**
 * Mascot-specific particle bursts accompanying each tap animation.
 */
internal fun DrawScope.drawMascotTrickBurst(
    mascotId: String,
    trickIndex: Int,
    bp: Float,
    w: Float,
    h: Float
) {
    if (bp >= 0.99f) return
    val cx = w * 0.5f
    val alpha = (1f - bp).coerceIn(0f, 1f)

    when (mascotId) {
        "mascot_pip" -> {
            drawCircle(
                color = Color(0xFFFBBF24).copy(alpha = alpha * 0.65f),
                radius = w * (0.20f + bp * 0.30f),
                center = Offset(cx, h * 0.52f),
                style = Stroke(width = (w * 0.026f * alpha).coerceAtLeast(1f))
            )
            val cols = listOf(Color(0xFFFBBF24), Color(0xFF2ED48F), Color(0xFF38BDF8))
            for (i in 0 until 6) {
                val angle = (i / 6.0) * 2.0 * PI + bp * 0.55 + trickIndex * 0.4
                val dist = w * (0.20f + bp * 0.29f)
                val sx = cx + (cos(angle) * dist).toFloat()
                val sy = h * 0.48f + (sin(angle) * dist * 0.85f).toFloat()
                drawStarSpark(Offset(sx, sy), w * 0.050f * alpha, cols[i % cols.size].copy(alpha = alpha))
            }
        }

        "mascot_mochi" -> {
            val heartCol = Color(0xFFF472B6).copy(alpha = alpha)
            val puffCol = Color(0xFFFCE7F3).copy(alpha = alpha * 0.9f)
            if (trickIndex % 2 == 1) {
                listOf(-0.24f to 0.02f, 0.0f to -0.10f, 0.24f to 0.04f).forEach { (dxF, dyF) ->
                    val hx = cx + w * dxF * (0.65f + bp * 0.55f)
                    val hy = h * (0.36f + dyF - bp * 0.25f)
                    val hr = w * 0.044f * (0.75f + bp * 0.30f)
                    drawCircle(heartCol, hr, Offset(hx - hr * 0.52f, hy))
                    drawCircle(heartCol, hr, Offset(hx + hr * 0.52f, hy))
                    val hp = choreographyScratchPath.apply {
                        reset()
                        moveTo(hx - hr * 1.40f, hy + hr * 0.28f)
                        lineTo(hx, hy + hr * 1.75f)
                        lineTo(hx + hr * 1.40f, hy + hr * 0.28f)
                        close()
                    }
                    drawPath(hp, heartCol)
                }
            } else {
                for (i in 0 until 7) {
                    val angle = (i / 7.0) * 2.0 * PI + bp * 0.45
                    val dist = w * (0.19f + bp * 0.28f)
                    val sx = cx + (cos(angle) * dist).toFloat()
                    val sy = h * 0.46f + (sin(angle) * dist * 0.80f).toFloat()
                    drawCircle(if (i % 2 == 0) heartCol else puffCol, w * 0.042f * alpha, Offset(sx, sy))
                }
            }
        }

        "mascot_kibo" -> {
            drawCircle(
                color = Color(0xFFF59E0B).copy(alpha = alpha * 0.72f),
                radius = w * (0.22f + bp * 0.26f),
                center = Offset(cx, h * 0.48f),
                style = Stroke(width = (w * 0.020f * alpha).coerceAtLeast(1f))
            )
            val cols = listOf(Color(0xFFFBBF24), Color(0xFF38BDF8), Color(0xFFFDE047))
            for (i in 0 until 6) {
                val angle = (i / 6.0) * 2.0 * PI - bp * 0.5
                val dist = w * (0.21f + bp * 0.26f)
                val sx = cx + (cos(angle) * dist).toFloat()
                val sy = h * 0.44f + (sin(angle) * dist * 0.85f).toFloat()
                drawStarSpark(Offset(sx, sy), w * 0.054f * alpha, cols[i % cols.size].copy(alpha = alpha))
            }
        }


        "mascot_bloop" -> {
            val px = (w / 18f).coerceAtLeast(1.5f)
            if (trickIndex % 4 == 2) {
                val half = w * (0.14f + bp * 0.32f)
                drawRect(
                    color = Color(0xFFA3E635).copy(alpha = alpha * 0.85f),
                    topLeft = Offset(cx - half, h * 0.44f - half),
                    size = Size(half * 2f, half * 2f),
                    style = Stroke(width = (px * 0.55f).coerceAtLeast(1.2f))
                )
            }
            val pixelColors = listOf(Color(0xFF06B6D4), Color(0xFFA3E635), Color(0xFFFDE047), Color(0xFFEC4899))
            for (i in 0 until 8) {
                val angle = (i / 8.0) * 2.0 * PI + trickIndex * 0.3
                val dist = w * (0.22f + bp * 0.27f)
                val sx = cx + (cos(angle) * dist).toFloat()
                val sy = h * 0.48f + (sin(angle) * dist * 0.85f).toFloat()
                drawRect(
                    color = pixelColors[i % pixelColors.size].copy(alpha = alpha),
                    topLeft = Offset(sx - px * 0.55f, sy - px * 0.55f),
                    size = Size(px * 1.15f, px * 1.15f)
                )
            }
        }

        "mascot_astro" -> {
            drawCircle(
                color = Color(0xFF22D3EE).copy(alpha = alpha * 0.72f),
                radius = w * (0.22f + bp * 0.28f),
                center = Offset(cx, h * 0.50f),
                style = Stroke(width = (w * 0.022f * alpha).coerceAtLeast(1f))
            )
            val glowCols = listOf(Color(0xFF22D3EE), Color(0xFFFF7EB6), Color(0xFFA855F7), Color(0xFFFDE047))
            for (i in 0 until 7) {
                val angle = (i / 7.0) * 2.0 * PI + bp * 0.9
                val dist = w * (0.21f + bp * 0.28f)
                val sx = cx + (cos(angle) * dist).toFloat()
                val sy = h * 0.47f + (sin(angle) * dist * 0.85f).toFloat()
                if (i % 2 == 0) {
                    drawCircle(
                        color = glowCols[i % glowCols.size].copy(alpha = alpha),
                        radius = w * 0.044f * alpha,
                        center = Offset(sx, sy),
                        style = Stroke(width = (w * 0.014f).coerceAtLeast(1f))
                    )
                } else {
                    drawStarSpark(Offset(sx, sy), w * 0.052f * alpha, glowCols[i % glowCols.size].copy(alpha = alpha))
                }
            }
        }

        "mascot_frost_queen" -> {
            val center = Offset(cx, h * 0.48f)
            val prismCols = listOf(Color.White, Color(0xFF67E8F9), Color(0xFFF472B6), Color(0xFFA78BFA), Color(0xFF5EEAD4))
            when (trickIndex % 8) {
                0 -> {
                    for (arm in 0..1) {
                        val sweepStart = (bp * 360f + arm * 180f) % 360f
                        val r = w * (0.24f + bp * 0.24f)
                        drawArc(
                            color = (if (arm == 0) Color(0xFF67E8F9) else Color(0xFFF472B6)).copy(alpha = alpha * 0.88f),
                            startAngle = sweepStart,
                            sweepAngle = 128f,
                            useCenter = false,
                            topLeft = Offset(cx - r, center.y - r * 0.86f),
                            size = Size(r * 2f, r * 1.72f),
                            style = Stroke(width = (w * 0.024f * alpha).coerceAtLeast(1.1f), cap = StrokeCap.Round)
                        )
                    }
                    for (i in 0 until 6) {
                        val a = (i / 6.0) * 2.0 * PI + bp * 3.8
                        val dist = w * (0.21f + bp * 0.27f)
                        drawFacetedPrism(
                            center = Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist * 0.86f).toFloat()),
                            radius = w * 0.052f * alpha,
                            rotationDeg = (bp * 220f + i * 60f) % 360f,
                            alpha = alpha
                        )
                    }
                }
                1 -> {
                    val mandalaR = w * (0.18f + bp * 0.30f)
                    drawAuroraPrismMandala(
                        center = center,
                        radius = mandalaR,
                        rotationDeg = bp * 95f,
                        primaryColor = Color(0xFF67E8F9).copy(alpha = alpha * 0.82f),
                        accentColor = Color(0xFFF472B6).copy(alpha = alpha * 0.72f),
                        strokeWidth = (w * 0.015f * alpha).coerceAtLeast(0.95f)
                    )
                    for (i in 0 until 8) {
                        val a = i * (PI / 4.0) - bp * 0.7
                        val sx = cx + (cos(a) * mandalaR * 1.05f).toFloat()
                        val sy = center.y + (sin(a) * mandalaR * 1.05f).toFloat()
                        drawStarSpark(Offset(sx, sy), w * 0.052f * alpha, prismCols[i % prismCols.size].copy(alpha = alpha))
                    }
                }
                2 -> {
                    for (i in 0 until 10) {
                        val t = (bp * 1.4f - i * 0.08f).coerceIn(0f, 1f)
                        val figA = t * 2.0 * PI
                        val sx = cx + (sin(figA) * w * 0.36f).toFloat()
                        val sy = center.y + (sin(figA * 2.0) * h * 0.16f).toFloat()
                        val r = w * 0.038f * alpha * (1f - i * 0.05f).coerceAtLeast(0.35f)
                        drawFacetedPrism(
                            center = Offset(sx, sy),
                            radius = r,
                            rotationDeg = bp * 180f + i * 28f,
                            alpha = alpha * 0.90f
                        )
                    }
                }
                3 -> {
                    val ringR = w * (0.20f + bp * 0.32f)
                    drawCircle(
                        color = Color(0xFF67E8F9).copy(alpha = alpha * 0.88f),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = (w * 0.024f * alpha).coerceAtLeast(1.1f))
                    )
                    drawCircle(
                        color = Color(0xFFF472B6).copy(alpha = alpha * 0.65f),
                        radius = w * (0.13f + bp * 0.24f),
                        center = center,
                        style = Stroke(width = (w * 0.015f * alpha).coerceAtLeast(0.9f))
                    )
                    for (i in 0 until 8) {
                        val a = (i / 8.0) * 2.0 * PI + bp * 0.9
                        val dist = w * (0.19f + bp * 0.31f)
                        val sx = cx + (cos(a) * dist).toFloat()
                        val sy = center.y + (sin(a) * dist * 0.88f).toFloat()
                        drawFacetedPrism(
                            center = Offset(sx, sy),
                            radius = w * 0.054f * (0.45f + alpha * 0.65f),
                            rotationDeg = (bp * 170f + i * 45f) % 360f,
                            alpha = alpha
                        )
                    }
                }
                4 -> {
                    // Twin refracting spectrum prism beams rising symmetrically
                    val rise = (bp * 2.1f).coerceAtMost(1f)
                    val baseY = h * 0.84f
                    val beamH = h * 0.56f * rise
                    listOf(w * 0.19f, w * 0.81f).forEachIndexed { idx, xPos ->
                        drawLine(
                            color = (if (idx == 0) Color(0xFF67E8F9) else Color(0xFFC4B5FD)).copy(alpha = alpha * 0.78f),
                            start = Offset(xPos, baseY),
                            end = Offset(xPos, baseY - beamH),
                            strokeWidth = (w * 0.044f * alpha).coerceAtLeast(2f),
                            cap = StrokeCap.Round
                        )
                        drawFacetedPrism(
                            center = Offset(xPos, baseY - beamH),
                            radius = w * 0.070f * alpha,
                            rotationDeg = bp * 160f * (if (idx == 0) 1f else -1f),
                            alpha = alpha
                        )
                        drawStarSpark(
                            Offset(xPos, baseY - beamH - h * 0.05f),
                            w * 0.052f * alpha,
                            Color.White.copy(alpha = alpha)
                        )
                    }
                }
                5 -> {
                    val ribbonCols = listOf(Color(0xFF2DD4BF), Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFFF472B6))
                    ribbonCols.forEachIndexed { rIdx, col ->
                        val yBase = h * (0.14f + rIdx * 0.08f)
                        val wavePath = choreographyScratchPath.apply {
                            reset()
                            moveTo(w * 0.08f, yBase + sin((bp * 4f + rIdx).toDouble()).toFloat() * h * 0.05f)
                            cubicTo(
                                w * 0.34f, yBase - h * 0.10f * sin((bp * 3.5f + rIdx).toDouble()).toFloat(),
                                w * 0.66f, yBase + h * 0.10f * cos((bp * 3.5f + rIdx).toDouble()).toFloat(),
                                w * 0.92f, yBase - sin((bp * 4f + rIdx).toDouble()).toFloat() * h * 0.05f
                            )
                        }
                        drawPath(
                            path = wavePath,
                            color = col.copy(alpha = alpha * 0.82f),
                            style = Stroke(width = (w * 0.026f * alpha).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                        )
                    }
                    for (i in 0 until 6) {
                        val sx = w * (0.16f + i * 0.135f)
                        val sy = h * (0.14f + ((i % 3) * 0.08f) + bp * 0.10f)
                        drawStarSpark(Offset(sx, sy), w * 0.044f * alpha, Color.White.copy(alpha = alpha * 0.9f))
                    }
                }
                6 -> {
                    for (i in 0 until 9) {
                        val xFrac = 0.14f + (i / 8f) * 0.72f
                        val fallOffset = (i % 3) * 0.10f
                        val sy = h * (0.08f + fallOffset + bp * 0.64f)
                        val sway = sin((bp * 6.0 + i * 1.1)).toFloat() * w * 0.045f
                        val pt = Offset(w * xFrac + sway, sy)
                        if (i % 2 == 0) {
                            drawStarSpark(pt, w * 0.048f * alpha, prismCols[i % prismCols.size].copy(alpha = alpha))
                        } else {
                            drawFacetedPrism(
                                center = pt,
                                radius = w * 0.044f * alpha,
                                rotationDeg = bp * 190f + i * 40f,
                                alpha = alpha * 0.92f
                            )
                        }
                    }
                }
                else -> {
                    val hexR = w * (0.16f + bp * 0.34f)
                    drawAuroraPrismMandala(
                        center = center,
                        radius = hexR,
                        rotationDeg = (bp * 120f) % 360f,
                        primaryColor = Color(0xFF67E8F9).copy(alpha = alpha * 0.88f),
                        accentColor = Color(0xFFF472B6).copy(alpha = alpha * 0.76f),
                        strokeWidth = (w * 0.018f * alpha).coerceAtLeast(1f)
                    )
                    for (i in 0 until 12) {
                        val a = (i / 12.0) * 2.0 * PI + bp * 0.75
                        val dist = w * (0.18f + bp * 0.35f)
                        val sx = cx + (cos(a) * dist).toFloat()
                        val sy = center.y + (sin(a) * dist).toFloat()
                        if (i % 3 == 0) {
                            drawFacetedPrism(
                                center = Offset(sx, sy),
                                radius = w * 0.046f * alpha,
                                rotationDeg = bp * 200f + i * 30f,
                                alpha = alpha
                            )
                        } else {
                            drawStarSpark(Offset(sx, sy), w * 0.040f * alpha, prismCols[i % prismCols.size].copy(alpha = alpha))
                        }
                    }
                }
            }
        }

        "mascot_aurelia" -> {
            val center = Offset(cx, h * 0.48f)
            val blossomCols = listOf(Color(0xFFFDE047), Color(0xFFFB7185), Color(0xFFFFFBEB), Color(0xFFF59E0B))
            val wingFlap = 0.24f + 0.76f * kotlin.math.abs(sin(bp * 18f))
            when (trickIndex % 8) {
                0 -> {
                    // Flapping golden solar butterflies fluttering upward from Aurelia's Sun-Lotus!
                    for (i in 0 until 4) {
                        val bx = cx + (i - 1.5f) * w * 0.21f + sin(bp * 6f + i * 1.2f) * w * 0.04f
                        val by = h * (0.64f - bp * (0.50f + (i % 2) * 0.08f))
                        drawSolarButterfly(
                            center = Offset(bx, by),
                            sizeUnit = w * (0.068f - (i % 2) * 0.008f),
                            wingFlap = wingFlap,
                            headingDeg = -18f + (i - 1.5f) * 14f,
                            primaryColor = if (i % 2 == 0) Color(0xFFFBBF24) else Color(0xFFFB7185),
                            accentColor = Color(0xFFFFFBEB),
                            alpha = alpha
                        )
                    }
                    drawStarSpark(Offset(cx, h * (0.36f - bp * 0.20f)), w * 0.056f * alpha, Color(0xFFFDE047).copy(alpha = alpha))
                }
                1 -> {
                    // Blooming Golden Sun-Lotus concentric ripple wave
                    val poolY = h * 0.86f
                    for (ring in 0..2) {
                        val rx = w * (0.18f + bp * 0.28f + ring * 0.07f)
                        val ry = rx * 0.26f
                        drawOval(
                            color = (if (ring % 2 == 0) Color(0xFFFDE047) else Color(0xFFFB7185)).copy(alpha = alpha * (0.78f - ring * 0.18f)),
                            topLeft = Offset(cx - rx, poolY - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = (w * 0.018f * alpha).coerceAtLeast(1f))
                        )
                    }
                    for (i in 0 until 8) {
                        val a = (i / 8.0) * PI
                        val dist = w * (0.14f + bp * 0.30f)
                        drawStarSpark(
                            Offset(cx + (cos(a) * dist).toFloat(), poolY - (sin(a) * dist * 0.85f).toFloat()),
                            w * 0.054f * alpha,
                            if (i % 2 == 0) Color(0xFFFFF7AD).copy(alpha = alpha) else Color(0xFFFB7185).copy(alpha = alpha)
                        )
                    }
                }
                2 -> {
                    // Flowing Solstice Silk Ribbons & Blossom Petals
                    val ribbonCols = listOf(Color(0xFFFB7185), Color(0xFFFBBF24), Color(0xFFF97316))
                    ribbonCols.forEachIndexed { rIdx, col ->
                        val yBase = h * (0.34f + rIdx * 0.11f)
                        val ribbonPath = choreographyScratchPath.apply {
                            reset()
                            moveTo(w * 0.12f, yBase + sin((bp * 4f + rIdx).toDouble()).toFloat() * h * 0.05f)
                            cubicTo(
                                w * 0.36f, yBase - h * 0.12f * sin((bp * 3.5f + rIdx).toDouble()).toFloat(),
                                w * 0.64f, yBase + h * 0.12f * cos((bp * 3.5f + rIdx).toDouble()).toFloat(),
                                w * 0.88f, yBase - sin((bp * 4f + rIdx).toDouble()).toFloat() * h * 0.05f
                            )
                        }
                        drawPath(
                            path = ribbonPath,
                            color = col.copy(alpha = alpha * 0.84f),
                            style = Stroke(width = (w * 0.028f * alpha).coerceAtLeast(1.3f), cap = StrokeCap.Round)
                        )
                    }
                    for (i in 0 until 5) {
                        val a = (i / 5.0) * 2.0 * PI + bp * 3.2
                        val dist = w * (0.22f + bp * 0.26f)
                        drawMiniWildflower(
                            center = Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist * 0.85f).toFloat()),
                            radius = w * 0.036f * alpha,
                            petalColor = blossomCols[i % blossomCols.size],
                            alpha = alpha
                        )
                    }
                }
                3 -> {
                    // Crowned Sunfinch golden songbird sparkle & spiral blossoms
                    for (i in 0 until 7) {
                        val a = i * 1.15 + bp * 4.2
                        val rad = w * (0.16f + (i / 7f) * 0.24f)
                        val py = h * (0.76f - bp * 0.56f - i * 0.03f)
                        if (i % 3 == 0) {
                            drawSolarButterfly(
                                center = Offset(cx + (cos(a) * rad).toFloat(), py),
                                sizeUnit = w * 0.050f * alpha,
                                wingFlap = wingFlap,
                                headingDeg = -20f + i * 15f,
                                primaryColor = Color(0xFFFBBF24),
                                accentColor = Color(0xFFFB7185),
                                alpha = alpha
                            )
                        } else {
                            drawMiniWildflower(
                                center = Offset(cx + (cos(a) * rad).toFloat(), py),
                                radius = w * 0.035f * alpha,
                                petalColor = blossomCols[i % blossomCols.size],
                                alpha = alpha
                            )
                        }
                    }
                }
                4 -> {
                    // Orbiting twin golden solar butterflies circling her Sun-Lotus
                    val r = w * (0.30f + bp * 0.14f)
                    drawOval(
                        color = Color(0xFFFDE68A).copy(alpha = alpha * 0.52f),
                        topLeft = Offset(cx - r, center.y - r * 0.45f),
                        size = Size(r * 2f, r * 0.90f),
                        style = Stroke(width = (w * 0.016f * alpha).coerceAtLeast(0.9f))
                    )
                    for (k in 0..1) {
                        val a = bp * 2.0 * PI + k * PI
                        drawSolarButterfly(
                            center = Offset(cx + (cos(a) * r).toFloat(), center.y + (sin(a) * r * 0.45f).toFloat()),
                            sizeUnit = w * 0.068f,
                            wingFlap = wingFlap,
                            headingDeg = (cos(a) * 28f).toFloat(),
                            primaryColor = if (k == 0) Color(0xFFFBBF24) else Color(0xFFFB7185),
                            accentColor = Color(0xFFFFFBEB),
                            alpha = alpha
                        )
                    }
                }
                5 -> {
                    for (i in 0 until 7) {
                        val px = w * (0.12f + i * 0.125f) + sin(bp * 4f + i) * w * 0.04f
                        val py = h * (0.32f + sin(i * 1.1f + bp * 3f) * 0.16f - bp * 0.12f)
                        drawMiniWildflower(
                            center = Offset(px, py),
                            radius = w * 0.034f * alpha,
                            petalColor = blossomCols[i % blossomCols.size],
                            alpha = alpha
                        )
                    }
                    drawStarSpark(Offset(w * 0.18f, h * (0.28f - bp * 0.12f)), w * 0.052f * alpha, Color(0xFFFDE047).copy(alpha = alpha))
                    drawStarSpark(Offset(w * 0.82f, h * (0.24f - bp * 0.12f)), w * 0.050f * alpha, Color(0xFFFB7185).copy(alpha = alpha))
                }
                6 -> {
                    drawBloomingSunLotus(
                        center = center,
                        radius = w * (0.20f + bp * 0.30f),
                        bloomOpen = 0.85f + bp * 0.35f,
                        rotationDeg = bp * 85f,
                        alpha = alpha * 0.72f
                    )
                    for (i in 0 until 6) {
                        val a = (i / 6.0) * 2.0 * PI - bp * 1.5
                        val dist = w * (0.22f + bp * 0.26f)
                        drawStarSpark(
                            Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist).toFloat()),
                            w * 0.048f * alpha,
                            blossomCols[i % blossomCols.size].copy(alpha = alpha)
                        )
                    }
                }
                else -> {
                    // Grand Solstice Finale: Expanding Blooming Sun-Lotus + 4 Flapping Solar Butterflies
                    drawBloomingSunLotus(
                        center = center,
                        radius = w * (0.20f + bp * 0.32f),
                        bloomOpen = 0.90f + bp * 0.25f,
                        rotationDeg = bp * 110f,
                        alpha = alpha * 0.68f
                    )
                    for (i in 0 until 4) {
                        val lx = w * (0.16f + i * 0.22f) + sin(bp * 5f + i) * w * 0.04f
                        val ly = h * (0.70f - bp * (0.48f + (i % 2) * 0.14f))
                        drawSolarButterfly(
                            center = Offset(lx, ly),
                            sizeUnit = w * 0.062f,
                            wingFlap = wingFlap,
                            headingDeg = -18f + i * 10f,
                            primaryColor = if (i % 2 == 0) Color(0xFFFBBF24) else Color(0xFFFB7185),
                            accentColor = Color(0xFFFFFBEB),
                            alpha = alpha
                        )
                    }
                    for (i in 0 until 8) {
                        val a = (i / 8.0) * 2.0 * PI + bp * 0.9
                        val dist = w * (0.20f + bp * 0.32f)
                        drawStarSpark(
                            Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist).toFloat()),
                            w * 0.048f * alpha,
                            blossomCols[i % blossomCols.size].copy(alpha = alpha)
                        )
                    }
                }
            }
        }

        "mascot_cinderella" -> {
            val center = Offset(cx, h * 0.46f)
            val gold = Color(0xFFFDE68A)
            val sapphire = Color(0xFF93C5FD)
            when (trickIndex % 8) {
                0 -> {
                    drawCircle(
                        color = gold.copy(alpha = alpha * 0.74f),
                        radius = w * (0.20f + bp * 0.34f),
                        center = center,
                        style = Stroke(width = (w * 0.022f * alpha).coerceAtLeast(1f))
                    )
                    for (i in 0 until 8) {
                        val a = (i / 8.0) * 2.0 * PI + bp * 1.4
                        val dist = w * (0.22f + bp * 0.30f)
                        drawStarSpark(
                            Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist * 0.90f).toFloat()),
                            w * 0.048f * alpha,
                            if (i % 2 == 0) gold.copy(alpha = alpha) else sapphire.copy(alpha = alpha)
                        )
                    }
                }
                4 -> {
                    // Twin Golden Shooting Comets streaking diagonally across the cosmos!
                    val glideX = cx + (-0.36f + bp * 0.74f) * w
                    drawShootingComet(
                        head = Offset(glideX, h * (0.34f - bp * 0.14f)),
                        tailLength = w * 0.34f,
                        angleDeg = -22f,
                        alpha = alpha
                    )
                    drawShootingComet(
                        head = Offset(w - glideX, h * (0.76f - bp * 0.16f)),
                        tailLength = w * 0.28f,
                        angleDeg = 160f,
                        alpha = alpha * 0.88f
                    )
                    for (i in 0 until 6) {
                        val a = (i / 6.0) * 2.0 * PI + bp * 1.5
                        val dist = w * (0.22f + bp * 0.28f)
                        drawStarSpark(
                            Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist * 0.85f).toFloat()),
                            w * 0.042f * alpha,
                            if (i % 2 == 0) gold.copy(alpha = alpha) else Color.White.copy(alpha = alpha)
                        )
                    }
                }
                1, 6 -> {
                    // Orbiting Twin Glowing Golden Lunar Crescents
                    for (k in 0..1) {
                        val a = bp * 1.8 * PI + k * PI
                        val sx = cx + (cos(a) * w * (0.24f + bp * 0.16f)).toFloat()
                        val sy = center.y + (sin(a) * h * 0.16f).toFloat()
                        drawLunarCrescent(
                            center = Offset(sx, sy),
                            radius = w * 0.075f,
                            rotationDeg = -22f + bp * 60f * (if (k == 0) 1f else -1f),
                            alpha = alpha
                        )
                    }
                    for (i in 0 until 6) {
                        val a = (i / 6.0) * 2.0 * PI - bp
                        val dist = w * (0.18f + bp * 0.28f)
                        drawStarSpark(
                            Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist).toFloat()),
                            w * 0.044f * alpha,
                            if (i % 2 == 0) Color.White.copy(alpha = alpha) else sapphire.copy(alpha = alpha)
                        )
                    }
                }
                2, 5 -> {
                    // Swirling Nebula Star-Orrery Arcs
                    for (ring in 0..2) {
                        val arcR = w * (0.18f + bp * 0.28f + ring * 0.06f)
                        drawArc(
                            color = (when (ring) {
                                0 -> gold
                                1 -> sapphire
                                else -> Color.White
                            }).copy(alpha = alpha * 0.86f),
                            startAngle = -145f + bp * 130f + ring * 52f,
                            sweepAngle = 128f,
                            useCenter = false,
                            topLeft = Offset(cx - arcR, center.y - arcR * 0.85f),
                            size = Size(arcR * 2f, arcR * 1.70f),
                            style = Stroke(width = (w * (0.022f - ring * 0.004f) * alpha).coerceAtLeast(1.0f), cap = StrokeCap.Round)
                        )
                    }
                    for (i in 0 until 7) {
                        val a = (i / 7.0) * 2.0 * PI + bp * 1.6
                        val dist = w * (0.19f + bp * 0.30f)
                        drawStarSpark(
                            Offset(cx + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist).toFloat()),
                            w * 0.050f * alpha,
                            if (i % 2 == 0) gold.copy(alpha = alpha) else Color.White.copy(alpha = alpha)
                        )
                    }
                }
                else -> {
                    // Grand Starlight Constellation Supernova + Ascending Golden Crescent Moon
                    drawCircle(
                        color = sapphire.copy(alpha = alpha * 0.45f),
                        radius = w * (0.24f + bp * 0.38f),
                        center = center,
                        style = Stroke(width = (w * 0.014f * alpha).coerceAtLeast(0.9f))
                    )
                    drawConstellationChartMandala(
                        center = center,
                        radius = w * (0.20f + bp * 0.34f),
                        phase = bp * 3f,
                        goldColor = gold.copy(alpha = alpha * 0.92f),
                        accentColor = sapphire.copy(alpha = alpha * 0.86f),
                        strokeWidth = (w * 0.018f * alpha).coerceAtLeast(1f)
                    )
                    drawLunarCrescent(
                        center = Offset(cx, h * (0.24f - bp * 0.14f)),
                        radius = w * 0.082f,
                        rotationDeg = -18f,
                        alpha = alpha
                    )
                }
            }
        }

        else -> {
            val cols = listOf(Color(0xFFFBBF24), Color(0xFF38BDF8), Color(0xFF22C977), Color(0xFFEC4899))
            for (i in 0 until 6) {
                val angle = (i / 6.0) * 2.0 * PI
                val dist = w * (0.20f + bp * 0.28f)
                drawStarSpark(
                    Offset(cx + (cos(angle) * dist).toFloat(), h * 0.48f + (sin(angle) * dist * 0.85f).toFloat()),
                    w * 0.05f * alpha,
                    cols[i % cols.size].copy(alpha = alpha)
                )
            }
        }
    }
}
