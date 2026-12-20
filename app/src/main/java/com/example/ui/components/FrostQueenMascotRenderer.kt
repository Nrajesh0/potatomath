package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Shared prism shapes, equipment and atmospheric effects.
private val frostScratchPathA = Path()
private val frostScratchPathB = Path()
private val frostScratchPathC = Path()


/**
 * Draws a luminous 3D-shaded octahedral diamond prism with refracting spectrum facets.
 */
internal fun DrawScope.drawFacetedPrism(
    center: Offset,
    radius: Float,
    rotationDeg: Float = 0f,
    primaryColor: Color = Color(0xFF5EEAD4),
    highlightColor: Color = Color.White,
    alpha: Float = 1f,
    spectrumAccent: Color = Color(0xFFA78BFA)
) {
    if (radius <= 0.6f || alpha <= 0.01f) return
    rotate(degrees = rotationDeg, pivot = center) {
        val top = Offset(center.x, center.y - radius * 1.32f)
        val bot = Offset(center.x, center.y + radius * 1.32f)
        val left = Offset(center.x - radius * 0.78f, center.y)
        val right = Offset(center.x + radius * 0.78f, center.y)
        val innerLeft = Offset(center.x - radius * 0.24f, center.y - radius * 0.14f)
        val innerRight = Offset(center.x + radius * 0.24f, center.y + radius * 0.14f)

        // Left lit prism facet
        val leftFacet = frostScratchPathA.apply {
            rewind()
            moveTo(top.x, top.y)
            lineTo(left.x, left.y)
            lineTo(bot.x, bot.y)
            lineTo(innerLeft.x, innerLeft.y)
            close()
        }
        drawPath(leftFacet, highlightColor.copy(alpha = 0.92f * alpha))

        // Right refracted spectrum facet
        val rightFacet = frostScratchPathB.apply {
            rewind()
            moveTo(top.x, top.y)
            lineTo(right.x, right.y)
            lineTo(bot.x, bot.y)
            lineTo(innerRight.x, innerRight.y)
            close()
        }
        drawPath(rightFacet, spectrumAccent.copy(alpha = 0.80f * alpha))

        // Central translucent crystal core diamond
        val core = frostScratchPathC.apply {
            rewind()
            moveTo(top.x, top.y)
            lineTo(innerRight.x, innerRight.y)
            lineTo(bot.x, bot.y)
            lineTo(innerLeft.x, innerLeft.y)
            close()
        }
        drawPath(core, primaryColor.copy(alpha = 0.88f * alpha))

        // Crisp diamond facet outline & ridge glint
        val outline = frostScratchPathA.apply {
            rewind()
            moveTo(top.x, top.y)
            lineTo(right.x, right.y)
            lineTo(bot.x, bot.y)
            lineTo(left.x, left.y)
            close()
        }
        drawPath(
            path = outline,
            color = highlightColor.copy(alpha = 0.94f * alpha),
            style = Stroke(width = (radius * 0.11f).coerceAtLeast(0.8f), join = StrokeJoin.Round)
        )
        drawLine(
            color = highlightColor.copy(alpha = 0.78f * alpha),
            start = left,
            end = right,
            strokeWidth = (radius * 0.08f).coerceAtLeast(0.65f)
        )
    }
}

/**
 * Draws a luminous 8-point geometric Aurora Prism Mandala with nested spectrum rings and diamond petals.
 */
internal fun DrawScope.drawAuroraPrismMandala(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    primaryColor: Color,
    accentColor: Color,
    strokeWidth: Float
) {
    if (radius <= 2f) return
    val baseRad = Math.toRadians(rotationDeg.toDouble())

    // Outer & inner geometric spectrum rings
    drawCircle(
        color = accentColor.copy(alpha = (accentColor.alpha * 0.55f).coerceIn(0f, 1f)),
        radius = radius * 0.84f,
        center = center,
        style = Stroke(width = strokeWidth * 0.85f)
    )
    drawCircle(
        color = primaryColor.copy(alpha = (primaryColor.alpha * 0.75f).coerceIn(0f, 1f)),
        radius = radius * 0.50f,
        center = center,
        style = Stroke(width = strokeWidth * 0.90f)
    )

    // Interlocking rotated squares forming an 8-point prismatic star lattice
    for (sq in 0 until 2) {
        val sqAngle = baseRad + sq * (PI / 4.0)
        val sqPath = frostScratchPathA.apply { rewind() }
        for (corner in 0 until 4) {
            val a = sqAngle + corner * (PI / 2.0)
            val px = center.x + (cos(a) * radius * 0.76f).toFloat()
            val py = center.y + (sin(a) * radius * 0.76f).toFloat()
            if (corner == 0) sqPath.moveTo(px, py) else sqPath.lineTo(px, py)
        }
        sqPath.close()
        drawPath(
            path = sqPath,
            color = if (sq == 0) primaryColor else accentColor,
            style = Stroke(width = strokeWidth * 0.88f, join = StrokeJoin.Round)
        )
    }

    // 8 radiating crystal light rays tipped with micro diamonds
    for (i in 0 until 8) {
        val a = baseRad + i * (PI / 4.0)
        val cosA = cos(a).toFloat()
        val sinA = sin(a).toFloat()
        val tipR = if (i % 2 == 0) radius else radius * 0.74f
        drawLine(
            color = if (i % 2 == 0) primaryColor else accentColor,
            start = Offset(center.x + cosA * radius * 0.16f, center.y + sinA * radius * 0.16f),
            end = Offset(center.x + cosA * tipR, center.y + sinA * tipR),
            strokeWidth = strokeWidth * (if (i % 2 == 0) 1.0f else 0.75f),
            cap = StrokeCap.Round
        )
    }

    // Center diamond prism jewel
    drawFacetedPrism(
        center = center,
        radius = (radius * 0.16f).coerceAtLeast(strokeWidth * 2.2f),
        rotationDeg = rotationDeg,
        primaryColor = primaryColor,
        highlightColor = Color.White,
        alpha = primaryColor.alpha.coerceIn(0.35f, 1f),
        spectrumAccent = accentColor
    )
}

/**
 * Legacy helper name retained for API compatibility: renders a crisp 8-ray geometric Star-Prism
 * compass instead of a snowflake so zero frost/snowflake motifs appear anywhere.
 */
internal fun DrawScope.drawFractalSnowflake(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color,
    strokeWidth: Float,
    detailed: Boolean = true
) {
    if (radius <= 0.5f) return
    drawFacetedPrism(
        center = center,
        radius = radius * 0.72f,
        rotationDeg = rotationDeg,
        primaryColor = color,
        highlightColor = Color.White,
        alpha = color.alpha.coerceIn(0.2f, 1f),
        spectrumAccent = Color(0xFFA78BFA)
    )
    if (detailed) {
        drawCircle(
            color = color.copy(alpha = (color.alpha * 0.65f).coerceIn(0f, 1f)),
            radius = radius * 0.92f,
            center = center,
            style = Stroke(width = strokeWidth * 0.85f)
        )
    }
}

/**
 * Freya Exclusive Hat ("hat_frost_tiara"): Prism Crown — sculpted iridescent spectrum tiara
 * with glowing central aurora crystal & hovering spinning diamond prism!
 */
internal fun DrawScope.drawFrostQueenTiara(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float,
) {
    val tw = bodyW * 0.74f
    val th = h * 0.17f
    val baseY = headTop + h * 0.032f
    val strokeW = (w * 0.011f).coerceAtLeast(0.9f)

    // Iridescent spectrum halo behind central prism spire
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF34D399).copy(alpha = 0.44f),
                Color(0xFFA78BFA).copy(alpha = 0.28f),
                Color.Transparent
            ),
            center = Offset(cx, baseY - th * 0.72f),
            radius = tw * 0.46f
        ),
        radius = tw * 0.46f,
        center = Offset(cx, baseY - th * 0.72f)
    )

    // 5-Spire Sculpted Prismatic Crown Silhouette
    val tiaraPath = frostScratchPathA.apply {
        rewind()
        moveTo(cx - tw * 0.48f, baseY)
        lineTo(cx - tw * 0.52f, baseY - th * 0.52f)
        lineTo(cx - tw * 0.31f, baseY - th * 0.24f)
        lineTo(cx - tw * 0.22f, baseY - th * 0.82f)
        lineTo(cx - tw * 0.09f, baseY - th * 0.42f)
        lineTo(cx, baseY - th * 1.18f)
        lineTo(cx + tw * 0.09f, baseY - th * 0.42f)
        lineTo(cx + tw * 0.22f, baseY - th * 0.82f)
        lineTo(cx + tw * 0.31f, baseY - th * 0.24f)
        lineTo(cx + tw * 0.52f, baseY - th * 0.52f)
        lineTo(cx + tw * 0.48f, baseY)
        quadraticTo(cx, baseY + h * 0.018f, cx - tw * 0.48f, baseY)
        close()
    }
    drawPath(
        path = tiaraPath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF34D399), Color.White, Color(0xFF38BDF8), Color(0xFFA78BFA)),
            start = Offset(cx - tw * 0.5f, baseY - th),
            end = Offset(cx + tw * 0.5f, baseY)
        )
    )
    drawPath(
        path = tiaraPath,
        color = Color(0xFF4F46E5).copy(alpha = 0.80f),
        style = Stroke(width = strokeW, join = StrokeJoin.Round)
    )

    // Central faceted aurora prism gem
    val gemY = baseY - th * 0.44f
    drawFacetedPrism(
        center = Offset(cx, gemY),
        radius = w * 0.028f,
        rotationDeg = 0f,
        primaryColor = Color(0xFF38BDF8),
        highlightColor = Color.White,
        alpha = 1f,
        spectrumAccent = Color(0xFFF472B6)
    )

    // Side prism jewels + hovering apex prism crystal
    drawCircle(Color(0xFF34D399), w * 0.014f, Offset(cx - tw * 0.22f, baseY - th * 0.48f))
    drawCircle(Color(0xFFF472B6), w * 0.014f, Offset(cx + tw * 0.22f, baseY - th * 0.48f))
    drawFacetedPrism(
        center = Offset(cx, baseY - th * 1.24f),
        radius = w * 0.032f,
        rotationDeg = 0f,
        primaryColor = Color(0xFF34D399),
        highlightColor = Color.White,
        alpha = 0.95f,
        spectrumAccent = Color(0xFFA78BFA)
    )
}

/**
 * Freya Exclusive Live FX ("fx_borealis_flurry") — Back Undulating Rainbow Aurora Ribbons.
 */
internal fun DrawScope.drawFrostBlizzardFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float,
) {
    val sway = sin(phase) * w * 0.065f
    val sway2 = cos(phase * 1.3f) * w * 0.055f
    val ribbonA = frostScratchPathC.apply {
        rewind()
        moveTo(cx - w * 0.46f, cy + h * 0.16f)
        cubicTo(
            cx - w * 0.24f + sway, cy - h * 0.34f,
            cx + w * 0.20f - sway, cy - h * 0.38f,
            cx + w * 0.48f, cy - h * 0.06f
        )
    }
    drawPath(
        path = ribbonA,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF34D399).copy(alpha = 0.48f),
                Color(0xFF38BDF8).copy(alpha = 0.56f),
                Color(0xFFA78BFA).copy(alpha = 0.52f),
                Color(0xFFF472B6).copy(alpha = 0.38f),
                Color.Transparent
            ),
            startX = cx - w * 0.48f,
            endX = cx + w * 0.48f
        ),
        style = Stroke(width = w * 0.092f, cap = StrokeCap.Round)
    )
    val ribbonB = frostScratchPathB.apply {
        rewind()
        moveTo(cx - w * 0.42f, cy - h * 0.02f)
        cubicTo(
            cx - w * 0.14f - sway2, cy + h * 0.26f,
            cx + w * 0.24f + sway2, cy + h * 0.18f,
            cx + w * 0.44f, cy - h * 0.22f
        )
    }
    drawPath(
        path = ribbonB,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFA78BFA).copy(alpha = 0.38f),
                Color(0xFF34D399).copy(alpha = 0.42f),
                Color.Transparent
            ),
            startX = cx - w * 0.44f,
            endX = cx + w * 0.44f
        ),
        style = Stroke(width = w * 0.054f, cap = StrokeCap.Round)
    )
}

/**
 * Freya Exclusive Live FX ("fx_borealis_flurry") — Foreground Floating Iridescent Diamond Prisms.
 */
internal fun DrawScope.drawFrostBlizzardFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    val twoPi = (2.0 * PI).toFloat()
    val cols = listOf(Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFFF472B6))
    for (i in 0 until 4) {
        val progress = ((phase / twoPi) + i * 0.25f) % 1f
        val x = w * (0.12f + i * 0.25f) + sin(phase * 1.4f + i * 1.5f) * w * 0.055f
        val y = h * (0.86f - progress * 0.76f)
        val alpha = (sin(progress * PI).toFloat() * 0.92f).coerceIn(0f, 0.95f)
        val r = w * (0.042f - (i % 2) * 0.008f)
        drawFacetedPrism(
            center = Offset(x, y),
            radius = r,
            rotationDeg = (phase * 57.3f * (if (i % 2 == 0) 1f else -1f) + i * 40f) % 360f,
            primaryColor = cols[i % cols.size],
            highlightColor = Color.White,
            alpha = alpha,
            spectrumAccent = cols[(i + 2) % cols.size]
        )
    }
}

/**
 * Freya Exclusive Hat ("hat_frost_veil_crown"): Borealis Halo — floating iridescent aurora ribbon
 * arch crowned with 3 glowing faceted diamond prisms.
 */
internal fun DrawScope.drawSnowflakeCoronetHat(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float
) {
    val archW = bodyW * 0.84f
    val baseY = headTop + h * 0.028f
    val archPeakY = headTop - h * 0.060f

    // Floating iridescent spectrum ring behind the prisms
    drawOval(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFFF472B6)),
            startX = cx - archW * 0.42f,
            endX = cx + archW * 0.42f
        ),
        topLeft = Offset(cx - archW * 0.42f, archPeakY - h * 0.068f),
        size = Size(archW * 0.84f, h * 0.062f),
        style = Stroke(width = (w * 0.015f).coerceAtLeast(1.1f))
    )

    // Delicate silver-spectrum headband filigree arc
    val archPath = frostScratchPathA.apply {
        rewind()
        moveTo(cx - archW * 0.46f, baseY + h * 0.016f)
        quadraticTo(cx, archPeakY - h * 0.012f, cx + archW * 0.46f, baseY + h * 0.016f)
    }
    drawPath(
        path = archPath,
        color = Color(0xFFE0F2FE),
        style = Stroke(width = (w * 0.020f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
    )

    val sideLeft = Offset(cx - archW * 0.29f, baseY - h * 0.026f)
    val sideRight = Offset(cx + archW * 0.29f, baseY - h * 0.026f)
    val centerApex = Offset(cx, archPeakY - h * 0.026f)

    drawFacetedPrism(sideLeft, w * 0.036f, -18f, Color(0xFF34D399), Color.White, 0.96f, Color(0xFF38BDF8))
    drawFacetedPrism(sideRight, w * 0.036f, 18f, Color(0xFFF472B6), Color.White, 0.96f, Color(0xFFA78BFA))
    drawFacetedPrism(centerApex, w * 0.052f, 0f, Color(0xFF38BDF8), Color.White, 1f, Color(0xFFA78BFA))
}

/**
 * Freya Exclusive Live FX ("fx_glacier_prisms") — Back Rotating Aurora Prism Resonance Mandala.
 */
internal fun DrawScope.drawGlacierPalaceFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float,
) {
    val pulse = 0.92f + 0.08f * sin(phase * 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF34D399).copy(alpha = 0.26f),
                Color(0xFF38BDF8).copy(alpha = 0.18f),
                Color(0xFFA78BFA).copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = w * 0.48f
        ),
        radius = w * 0.48f,
        center = Offset(cx, cy),
        alpha = pulse
    )
    drawAuroraPrismMandala(
        center = Offset(cx, cy),
        radius = w * 0.44f * pulse,
        rotationDeg = (phase * 26f) % 360f,
        primaryColor = Color(0xFF67E8F9).copy(alpha = 0.56f),
        accentColor = Color(0xFFA78BFA).copy(alpha = 0.48f),
        strokeWidth = (w * 0.011f).coerceAtLeast(0.95f)
    )
}

/**
 * Freya Exclusive Live FX ("fx_glacier_prisms") — Foreground Orbiting Rainbow Octahedron Prisms.
 */
internal fun DrawScope.drawGlacierPalaceFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    val cx = w * 0.5f
    val cy = h * 0.52f
    val cols = listOf(Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFFF472B6), Color(0xFFFDE047))
    for (i in 0 until 5) {
        val a = phase + i * (2f * PI.toFloat() / 5f)
        val x = cx + cos(a) * w * 0.42f
        val y = cy + sin(a) * h * 0.24f
        val depthAlpha = (0.55f + 0.45f * sin(a)).coerceIn(0.25f, 1f)
        val r = w * (0.032f + 0.012f * depthAlpha)
        drawFacetedPrism(
            center = Offset(x, y),
            radius = r,
            rotationDeg = (phase * 64f + i * 72f) % 360f,
            primaryColor = cols[i % cols.size],
            highlightColor = Color.White,
            alpha = depthAlpha,
            spectrumAccent = cols[(i + 1) % cols.size]
        )
    }
}

/**
 * Freya crest motif: delegates to the geometric Aurora Prism Mandala.
 */
internal fun DrawScope.drawRoyalSnowflakeCrest(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    primaryColor: Color,
    accentColor: Color,
    strokeWidth: Float
) {
    drawAuroraPrismMandala(
        center = center,
        radius = radius,
        rotationDeg = rotationDeg,
        primaryColor = primaryColor,
        accentColor = accentColor,
        strokeWidth = strokeWidth
    )
}

/**
 * Freya prism spire motif: shaded translucent 3D refracting prism cluster.
 */
internal fun DrawScope.drawSculptedIceSpireCluster(
    baseCenter: Offset,
    width: Float,
    height: Float,
    litFacetColor: Color,
    shadowFacetColor: Color
) {
    if (width <= 6f || height <= 6f) return

    fun drawPrismPillar(cx: Float, baseY: Float, pillarW: Float, pillarH: Float) {
        val halfW = pillarW * 0.5f
        val shoulderY = baseY - pillarH * 0.72f
        val apexY = baseY - pillarH

        val leftFacet = frostScratchPathA.apply {
            rewind()
            moveTo(cx - halfW, baseY)
            lineTo(cx - halfW * 0.86f, shoulderY)
            lineTo(cx, apexY)
            lineTo(cx, baseY)
            close()
        }
        drawPath(path = leftFacet, color = litFacetColor)

        val rightFacet = frostScratchPathB.apply {
            rewind()
            moveTo(cx, baseY)
            lineTo(cx, apexY)
            lineTo(cx + halfW * 0.86f, shoulderY)
            lineTo(cx + halfW, baseY)
            close()
        }
        drawPath(path = rightFacet, color = shadowFacetColor)
    }

    drawPrismPillar(
        cx = baseCenter.x - width * 0.28f,
        baseY = baseCenter.y,
        pillarW = width * 0.26f,
        pillarH = height * 0.62f
    )
    drawPrismPillar(
        cx = baseCenter.x + width * 0.28f,
        baseY = baseCenter.y,
        pillarW = width * 0.26f,
        pillarH = height * 0.68f
    )
    drawPrismPillar(
        cx = baseCenter.x,
        baseY = baseCenter.y,
        pillarW = width * 0.34f,
        pillarH = height
    )
}

