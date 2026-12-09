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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ella ("mascot_cinderella") Starlight Weaver Canvas renderer:
 * - Preserved honey-blonde coiffure, coiled chignon, pearl drop earrings, and royal sapphire eyes
 * - Delicate golden crescent-star filigree circlet and lunar crescent pendant
 * - Celestial Star-Nebula Velvet Gown with translucent starry flutter sleeves and stitched constellations
 * - Raised palm conjuring a floating golden crescent moon, orbiting star-orrery & shooting comet ribbon
 */
private val cindyScratchPathA = Path()
private val cindyScratchPathB = Path()
private val cindyScratchPathC = Path()

private val CINDY_HAIR_COLORS = listOf(
    Color(0xFFFFF8D6),
    Color(0xFFF6C654),
    Color(0xFFD98A22),
    Color(0xFFA85F10)
)
private val CINDY_BUN_COLORS = listOf(
    Color(0xFFFFF6CC),
    Color(0xFFF2BC46),
    Color(0xFFC97818)
)
private val CINDY_SKIN_COLORS = listOf(
    Color(0xFFFFF8F3),
    Color(0xFFFFEFE6),
    Color(0xFFF3CFC0)
)
private val CINDY_BLUSH_COLORS = listOf(
    Color(0xFFF472B6).copy(alpha = 0.38f),
    Color(0xFFF472B6).copy(alpha = 0.14f),
    Color.Transparent
)
private val CINDY_IRIS_COLORS = listOf(
    Color(0xFF1E3A8A),
    Color(0xFF2563EB),
    Color(0xFF60A5FA),
    Color(0xFFBAE6FD)
)
private val CINDY_GLOVE_COLORS = listOf(
    Color(0xFFFFFFFF),
    Color(0xFFF1F7FF),
    Color(0xFFDCEAFB)
)
private val CINDY_SLIPPER_COLORS = listOf(
    Color.White.copy(alpha = 0.96f),
    Color(0xFFBAE6FD).copy(alpha = 0.86f),
    Color(0xFF60A5FA).copy(alpha = 0.68f)
)
private val CINDY_TIARA_COLORS = listOf(
    Color.White,
    Color(0xFFE0F2FE),
    Color(0xFF60A5FA)
)
private val CINDY_TIARA_HALO_COLORS = listOf(
    Color(0xFFFDE68A).copy(alpha = 0.54f),
    Color(0xFF93C5FD).copy(alpha = 0.34f),
    Color.Transparent
)
private val CINDY_FAIRY_RIBBON_COLORS = listOf(
    Color.Transparent,
    Color(0xFFFDE68A).copy(alpha = 0.62f),
    Color(0xFF93C5FD).copy(alpha = 0.56f),
    Color(0xFFFFFFFF).copy(alpha = 0.52f),
    Color.Transparent
)
private val CINDY_MIDNIGHT_HALO_COLORS = listOf(
    Color(0xFFFDE68A).copy(alpha = 0.24f),
    Color(0xFF3B82F6).copy(alpha = 0.18f),
    Color.Transparent
)
private val CINDY_FAIRY_SPARK_COLORS = listOf(
    Color(0xFFFEF08A),
    Color.White,
    Color(0xFFBAE6FD),
    Color(0xFFFDE68A)
)

/**
 * Per-mascot draw-phase Brush cache storing canonical-origin gradients keyed by canvas size
 * so 60–120fps animations avoid native Skia shader churn and per-frame allocations.
 */
internal class CinderellaBrushCache(val coat: MascotCoatColors) {
    private val champagneGold = Color(0xFFFDE68A)
    private val crystalMist = Color(0xFFF4F9FF)

    val groundColorsIdle = listOf(
        coat.body.copy(alpha = 0.36f),
        champagneGold.copy(alpha = 0.22f),
        Color.Transparent
    )
    val auraColorsIdle = listOf(
        coat.body.copy(alpha = 0.22f),
        champagneGold.copy(alpha = 0.15f),
        coat.accent.copy(alpha = 0.08f),
        Color.Transparent
    )
    val gownColors = listOf(coat.belly, coat.body, coat.shade)
    val pannierColors = listOf(
        Color.White.copy(alpha = 0.96f),
        crystalMist.copy(alpha = 0.84f),
        coat.belly.copy(alpha = 0.52f)
    )
    val pleatHighlightColors = listOf(
        Color.White.copy(alpha = 0.44f),
        champagneGold.copy(alpha = 0.16f),
        Color.White.copy(alpha = 0.05f)
    )
    val berthaColors = listOf(
        Color.White.copy(alpha = 0.96f),
        crystalMist.copy(alpha = 0.88f),
        coat.belly.copy(alpha = 0.58f)
    )
    val wandOrbColorsIdle = listOf(
        Color.White.copy(alpha = 0.95f),
        champagneGold.copy(alpha = 0.54f),
        coat.body.copy(alpha = 0.26f),
        Color.Transparent
    )
    val wandOrbColorsActive = listOf(
        Color.White.copy(alpha = 0.99f),
        champagneGold.copy(alpha = 0.78f),
        coat.body.copy(alpha = 0.40f),
        Color.Transparent
    )
    val fairyRibbonColors = listOf(
        champagneGold.copy(alpha = 0.92f),
        Color.White.copy(alpha = 0.78f),
        coat.body.copy(alpha = 0.50f),
        Color.Transparent
    )

    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedHeadR = -1f
    private var cachedTiaraW = -1f
    private var cachedTiaraH = -1f

    lateinit var groundBrushIdle: Brush
    lateinit var auraBrushIdle: Brush
    lateinit var wandOrbBrushIdle: Brush
    lateinit var wandOrbBrushActive: Brush
    lateinit var eyeIrisBrush: Brush
    lateinit var blushBrush: Brush
    lateinit var fairyRibbonBrush: Brush
    lateinit var midnightHaloBrush: Brush

    lateinit var backHairBrush: Brush
    lateinit var chignonBrush: Brush
    lateinit var faceBrush: Brush
    lateinit var bangsBrush: Brush

    lateinit var tiaraHaloBrush: Brush
    lateinit var tiaraBrush: Brush

    fun ensureSizeBrushes(w: Float, h: Float) {
        if (w == cachedW && h == cachedH) return
        cachedW = w
        cachedH = h
        groundBrushIdle = Brush.radialGradient(
            colors = groundColorsIdle,
            center = Offset.Zero,
            radius = (w * 0.40f).coerceAtLeast(1f)
        )
        auraBrushIdle = Brush.radialGradient(
            colors = auraColorsIdle,
            center = Offset.Zero,
            radius = (w * 0.46f).coerceAtLeast(1f)
        )
        wandOrbBrushIdle = Brush.radialGradient(
            colors = wandOrbColorsIdle,
            center = Offset.Zero,
            radius = (w * 0.145f).coerceAtLeast(1f)
        )
        wandOrbBrushActive = Brush.radialGradient(
            colors = wandOrbColorsActive,
            center = Offset.Zero,
            radius = (w * 0.185f).coerceAtLeast(1f)
        )
        val eyeR = (w * 0.046f).coerceAtLeast(1f)
        eyeIrisBrush = Brush.verticalGradient(
            colors = CINDY_IRIS_COLORS,
            startY = -eyeR * 0.88f,
            endY = eyeR * 0.88f
        )
        blushBrush = Brush.radialGradient(
            colors = CINDY_BLUSH_COLORS,
            center = Offset.Zero,
            radius = (w * 0.056f).coerceAtLeast(1f)
        )
        fairyRibbonBrush = Brush.horizontalGradient(
            colors = CINDY_FAIRY_RIBBON_COLORS,
            startX = -w * 0.46f,
            endX = w * 0.46f
        )
        midnightHaloBrush = Brush.radialGradient(
            colors = CINDY_MIDNIGHT_HALO_COLORS,
            center = Offset.Zero,
            radius = (w * 0.47f).coerceAtLeast(1f)
        )
    }

    fun ensureHeadBrushes(headR: Float) {
        if (abs(headR - cachedHeadR) < 0.0005f) return
        cachedHeadR = headR
        backHairBrush = Brush.radialGradient(
            colors = CINDY_HAIR_COLORS,
            center = Offset(-headR * 0.18f, -headR * 0.32f),
            radius = (headR * 1.38f).coerceAtLeast(1f)
        )
        chignonBrush = Brush.radialGradient(
            colors = CINDY_BUN_COLORS,
            center = Offset(-headR * 0.14f, -headR * 0.20f),
            radius = (headR * 0.72f).coerceAtLeast(1f)
        )
        faceBrush = Brush.radialGradient(
            colors = CINDY_SKIN_COLORS,
            center = Offset(0f, -headR * 0.10f),
            radius = (headR * 1.15f).coerceAtLeast(1f)
        )
        bangsBrush = Brush.verticalGradient(
            colors = CINDY_HAIR_COLORS,
            startY = -headR * 1.18f,
            endY = headR * 0.56f
        )
    }

    fun ensureTiaraBrushes(tw: Float, th: Float, h: Float) {
        if (abs(tw - cachedTiaraW) < 0.0005f && h == cachedTiaraH) return
        cachedTiaraW = tw
        cachedTiaraH = h
        tiaraHaloBrush = Brush.radialGradient(
            colors = CINDY_TIARA_HALO_COLORS,
            center = Offset(0f, -th * 0.72f),
            radius = (tw * 0.52f).coerceAtLeast(1f)
        )
        tiaraBrush = Brush.verticalGradient(
            colors = CINDY_TIARA_COLORS,
            startY = -th * 1.24f,
            endY = h * 0.02f
        )
    }
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t
private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(lerpFloat(a.x, b.x, t), lerpFloat(a.y, b.y, t))

internal fun DrawScope.drawCinderellaMascot(
    coat: MascotCoatColors,
    mood: PipMood,
    effectiveHat: String,
    isBlinking: Boolean,
    breath: Float,
    fxPhase: Float,
    jumpVal: Float,
    shiftX: Float,
    tiltDeg: Float,
    scaleX: Float,
    scaleY: Float,
    extraPose: Float,
    isTrickExcited: Boolean,
    w: Float,
    h: Float,
    cinderellaCache: CinderellaBrushCache? = null
) {
    val cache = cinderellaCache?.also { it.ensureSizeBrushes(w, h) }
    val isHappy = mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER
    val isFever = mood == PipMood.FEVER

    val gownPrimary = coat.body
    val gownDeep = coat.shade
    val gownLight = coat.belly
    val champagneGold = Color(0xFFFDE68A)
    val richGold = Color(0xFFF59E0B)
    val hairHighlight = Color(0xFFFFF8D6)
    val hairShade = Color(0xFFB46914)
    val skinLight = Color(0xFFFFF6F0)
    val skinShade = Color(0xFFF0C7B5)
    val velvetBlack = Color(0xFF121726)
    val inkDeep = Color(0xFF15224A)
    val contourW = (w * 0.0095f).coerceAtLeast(0.85f)

    // Regal 3/4 ballroom waltz hover, poise tilt & silk dress lag
    val hoverSpeed = if (isHappy || isTrickExcited) 1.28f else 1.0f
    val floatX = sin(fxPhase * 0.62f * hoverSpeed) * w * 0.015f
    val floatY = -sin(fxPhase * 1.08f * hoverSpeed) * h * 0.018f - h * 0.010f
    val poiseTilt = sin(fxPhase * 0.80f * hoverSpeed) * 2.2f

    val cx = w * 0.5f + floatX + shiftX * w
    val dy = floatY - jumpVal * h * 0.082f
    val squashX = (1f + (breath - 0.5f) * 0.014f - jumpVal * 0.020f) * scaleX
    val squashY = (1f - (breath - 0.5f) * 0.014f + jumpVal * 0.024f) * scaleY

    // Secondary fabric lag from horizontal glide or tilt momentum
    val velocityLag = (-shiftX * 0.34f - (tiltDeg / 360f) * 0.14f).coerceIn(-0.08f, 0.08f) * w

    // Ground floor reflection and midnight crest aura
    val shScale = (1f - jumpVal * 0.18f - (-floatY / h).coerceAtLeast(0f) * 0.80f).coerceIn(0.48f, 1f)
    val groundY = h * 0.916f
    if (cache != null && extraPose <= 0.001f) {
        translate(left = cx, top = groundY) {
            scale(scale = shScale, pivot = Offset.Zero) {
                drawOval(
                    brush = cache.groundBrushIdle,
                    topLeft = Offset(-w * 0.37f, -h * 0.042f),
                    size = Size(w * 0.74f, h * 0.084f)
                )
            }
        }
    } else {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    gownPrimary.copy(alpha = 0.36f + extraPose * 0.22f),
                    champagneGold.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(cx, groundY),
                radius = w * 0.40f * shScale
            ),
            topLeft = Offset(cx - w * 0.37f * shScale, groundY - h * 0.042f * shScale),
            size = Size(w * 0.74f * shScale, h * 0.084f * shScale)
        )
    }
    drawOval(
        color = champagneGold.copy(alpha = 0.42f + extraPose * 0.34f),
        topLeft = Offset(cx - w * 0.26f * shScale, groundY - h * 0.019f * shScale),
        size = Size(w * 0.52f * shScale, h * 0.038f * shScale),
        style = Stroke(width = (w * 0.0075f).coerceAtLeast(0.75f))
    )

    val auraCenter = Offset(cx, h * 0.50f + dy)
    val auraR = w * (0.46f + extraPose * 0.08f + sin(fxPhase) * 0.014f)
    if (cache != null && extraPose <= 0.001f) {
        val auraScale = auraR / (w * 0.46f)
        translate(left = auraCenter.x, top = auraCenter.y) {
            scale(scale = auraScale, pivot = Offset.Zero) {
                drawCircle(brush = cache.auraBrushIdle, radius = w * 0.46f, center = Offset.Zero)
            }
        }
    } else {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    gownPrimary.copy(alpha = 0.22f + extraPose * 0.20f),
                    champagneGold.copy(alpha = 0.15f + extraPose * 0.12f),
                    coat.accent.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = auraCenter,
                radius = auraR
            ),
            radius = auraR,
            center = auraCenter
        )
    }

    if (extraPose > 0.06f || isHappy) {
        val chartAlpha = (0.24f + extraPose * 0.44f + if (isFever) 0.16f else 0f).coerceIn(0f, 0.76f)
        drawConstellationChartMandala(
            center = auraCenter,
            radius = w * (0.38f + extraPose * 0.06f),
            phase = fxPhase,
            goldColor = champagneGold.copy(alpha = chartAlpha),
            accentColor = gownLight.copy(alpha = chartAlpha * 0.85f),
            strokeWidth = (w * 0.009f).coerceAtLeast(0.85f)
        )
    }

    rotate(degrees = tiltDeg + poiseTilt, pivot = Offset(cx, h * 0.54f + dy)) {
        val headR = w * 0.184f * ((squashX + squashY) * 0.5f)
        cache?.ensureHeadBrushes(headR)
        val headCenterY = h * 0.312f + dy
        val headTop = headCenterY - headR
        val chinY = headCenterY + headR * 0.96f
        val shoulderY = chinY + h * 0.044f
        val waistY = shoulderY + h * 0.118f * squashY
        val hemY = h * 0.862f + dy * 0.60f

        // 1. Modern Voluminous Loose Honey-Gold Blowout Waves (replaces top chignon bun updo!)
        val waveSwayL = sin(fxPhase * 1.18f) * w * (0.015f + extraPose * 0.014f)
        val waveSwayR = cos(fxPhase * 1.24f + 0.8f) * w * (0.015f + extraPose * 0.014f)
        val hairBottomY = waistY + h * 0.150f

        // Flowing multi-tier honey-blonde loose wave cascade behind head, shoulders & back
        val looseCascade = cindyScratchPathA.apply {
            rewind()
            moveTo(cx, headTop - headR * 0.14f)
            // Right crown lift into lush outward S-wave
            cubicTo(
                cx + headR * 1.14f, headTop - headR * 0.05f,
                cx + headR * 1.32f, headCenterY + headR * 0.48f,
                cx + headR * 1.18f + waveSwayR * 0.4f, shoulderY + h * 0.045f
            )
            cubicTo(
                cx + headR * 1.42f + waveSwayR, waistY - h * 0.010f,
                cx + headR * 1.28f + waveSwayR * 1.15f, hairBottomY - h * 0.030f,
                cx + headR * 0.90f + waveSwayR, hairBottomY
            )
            // Scalloped blowout curl tips across the lower back
            quadraticTo(
                cx + headR * 0.44f + waveSwayR * 0.5f, hairBottomY + h * 0.034f,
                cx + (waveSwayL + waveSwayR) * 0.35f, hairBottomY + h * 0.014f
            )
            quadraticTo(
                cx - headR * 0.44f + waveSwayL * 0.5f, hairBottomY + h * 0.034f,
                cx - headR * 0.90f + waveSwayL, hairBottomY
            )
            // Left outer S-wave cascade up to crown
            cubicTo(
                cx - headR * 1.28f + waveSwayL * 1.15f, hairBottomY - h * 0.030f,
                cx - headR * 1.42f + waveSwayL, waistY - h * 0.010f,
                cx - headR * 1.18f + waveSwayL * 0.4f, shoulderY + h * 0.045f
            )
            cubicTo(
                cx - headR * 1.32f, headCenterY + headR * 0.48f,
                cx - headR * 1.14f, headTop - headR * 0.05f,
                cx, headTop - headR * 0.14f
            )
            close()
        }
        drawPath(
            path = looseCascade,
            brush = Brush.verticalGradient(
                colors = CINDY_HAIR_COLORS,
                startY = headTop - headR * 0.14f,
                endY = hairBottomY + h * 0.03f
            )
        )
        // Warm golden ribbon highlights & depth folds along her loose back waves
        for (side in listOf(-1f, 1f)) {
            val sw = if (side < 0f) waveSwayL else waveSwayR
            val waveRib = cindyScratchPathB.apply {
                rewind()
                moveTo(cx + side * headR * 0.94f, headCenterY + headR * 0.32f)
                cubicTo(
                    cx + side * headR * 1.22f + sw * 0.5f, shoulderY + h * 0.038f,
                    cx + side * headR * 1.00f + sw * 0.8f, waistY + h * 0.018f,
                    cx + side * headR * 0.76f + sw, hairBottomY - h * 0.015f
                )
            }
            drawPath(
                path = waveRib,
                color = hairHighlight.copy(alpha = 0.48f),
                style = Stroke(width = (w * 0.015f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
            )
        }
        drawPath(
            path = looseCascade,
            color = hairShade.copy(alpha = 0.74f),
            style = Stroke(width = contourW * 0.90f, join = StrokeJoin.Round)
        )

        // Gilded Starlight Ballet Slippers peeking beneath the front cosmos hem
        val footWave = sin(fxPhase * 1.4f) * h * 0.008f * (0.55f + extraPose)
        val shoeY = hemY + h * (0.016f + (jumpVal + extraPose) * 0.014f)
        for (side in listOf(-1f, 1f)) {
            val sx = cx + side * w * 0.068f + velocityLag * 0.25f
            val sy = shoeY + (if (side < 0f) footWave else -footWave - h * 0.004f)
            drawOval(
                color = richGold,
                topLeft = Offset(sx - w * 0.036f, sy - h * 0.015f),
                size = Size(w * 0.072f, h * 0.032f)
            )
            drawOval(
                color = champagneGold,
                topLeft = Offset(sx - w * 0.028f, sy - h * 0.012f),
                size = Size(w * 0.056f, h * 0.022f)
            )
            drawStarSpark(Offset(sx + side * w * 0.012f, sy - h * 0.004f), w * 0.012f, Color.White)
        }

        // Celestial Star-Nebula Velvet Gown (square-neck bodice, scalloped moon-cloud overskirt & constellation skirt)
        val skirtFlare = 1f + jumpVal * 0.070f + extraPose * 0.095f
        val skirtW = w * 0.300f * squashX * skirtFlare
        val gownSway = sin(fxPhase * 1.25f) * w * (0.014f + extraPose * 0.020f) + velocityLag
        val hemLift = jumpVal * h * 0.020f + extraPose * h * 0.014f
        val skirtBotY = hemY - hemLift

        // Main sweeping cosmos velvet skirt & tailored square-neck constellation bodice
        val gownPath = cindyScratchPathA.apply {
            rewind()
            moveTo(cx - w * 0.098f * squashX, shoulderY + h * 0.012f)
            lineTo(cx + w * 0.098f * squashX, shoulderY + h * 0.012f)
            quadraticTo(cx + w * 0.074f * squashX, (shoulderY + waistY) * 0.54f, cx + w * 0.070f * squashX, waistY)
            cubicTo(
                cx + skirtW * 0.64f + gownSway * 0.35f, waistY + (skirtBotY - waistY) * 0.34f,
                cx + skirtW * 1.00f + gownSway, skirtBotY - h * 0.070f,
                cx + skirtW + gownSway, skirtBotY - h * 0.006f
            )
            quadraticTo(cx + gownSway * 0.55f, skirtBotY + h * 0.036f, cx - skirtW + gownSway, skirtBotY - h * 0.006f)
            cubicTo(
                cx - skirtW * 1.00f + gownSway, skirtBotY - h * 0.070f,
                cx - skirtW * 0.64f + gownSway * 0.35f, waistY + (skirtBotY - waistY) * 0.34f,
                cx - w * 0.070f * squashX, waistY
            )
            quadraticTo(cx - w * 0.074f * squashX, (shoulderY + waistY) * 0.54f, cx - w * 0.098f * squashX, shoulderY + h * 0.012f)
            close()
        }
        drawPath(
            path = gownPath,
            brush = Brush.verticalGradient(
                colors = listOf(gownDeep, gownPrimary, Color(0xFF1E1B4B)),
                startY = shoulderY,
                endY = skirtBotY + h * 0.03f
            )
        )

        // Luminous starry nebula gradient shimmer in lower skirt
        val nebulaGlow = cindyScratchPathB.apply {
            rewind()
            moveTo(cx - skirtW * 0.68f + gownSway * 0.8f, skirtBotY - h * 0.02f)
            quadraticTo(cx + gownSway * 0.5f, waistY + (skirtBotY - waistY) * 0.42f, cx + skirtW * 0.68f + gownSway * 0.8f, skirtBotY - h * 0.02f)
            quadraticTo(cx + gownSway * 0.5f, skirtBotY + h * 0.03f, cx - skirtW * 0.68f + gownSway * 0.8f, skirtBotY - h * 0.02f)
            close()
        }
        drawPath(
            path = nebulaGlow,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    gownLight.copy(alpha = 0.24f),
                    champagneGold.copy(alpha = 0.22f)
                ),
                startY = waistY + (skirtBotY - waistY) * 0.40f,
                endY = skirtBotY + h * 0.03f
            )
        )

        // Golden Constellation Lines & Twinkling Stars embroidered across the cosmos skirt
        val starPts = listOf(
            Offset(cx - skirtW * 0.44f + gownSway * 0.72f, skirtBotY - h * 0.070f),
            Offset(cx - skirtW * 0.16f + gownSway * 0.66f, skirtBotY - h * 0.105f),
            Offset(cx + skirtW * 0.14f + gownSway * 0.66f, skirtBotY - h * 0.064f),
            Offset(cx + skirtW * 0.42f + gownSway * 0.74f, skirtBotY - h * 0.096f),
            Offset(cx + skirtW * 0.02f + gownSway * 0.70f, skirtBotY - h * 0.022f)
        )
        for (idx in 0 until starPts.size - 1) {
            drawLine(
                color = champagneGold.copy(alpha = 0.48f),
                start = starPts[idx],
                end = starPts[idx + 1],
                strokeWidth = (w * 0.0065f).coerceAtLeast(0.65f),
                cap = StrokeCap.Round
            )
        }
        starPts.forEachIndexed { i, pt ->
            val tw = 0.62f + 0.38f * sin(fxPhase * 2.4f + i * 1.3f)
            drawStarSpark(pt, w * 0.017f * tw, champagneGold.copy(alpha = 0.92f * tw))
        }

        // Scalloped translucent Moon-Cloud Overskirt draping from the gilded empire waist (NO hip panniers!)
        val overDrop = (skirtBotY - waistY) * 0.44f
        val overskirt = cindyScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.072f * squashX, waistY)
            lineTo(cx + w * 0.072f * squashX, waistY)
            cubicTo(
                cx + skirtW * 0.56f + gownSway * 0.35f, waistY + overDrop * 0.42f,
                cx + skirtW * 0.74f + gownSway * 0.55f, waistY + overDrop * 0.86f,
                cx + skirtW * 0.62f + gownSway * 0.55f, waistY + overDrop * 0.94f
            )
            // Three graceful celestial crescent-wave scallops across the overskirt hem
            quadraticTo(cx + skirtW * 0.30f + gownSway * 0.45f, waistY + overDrop * 1.15f, cx + skirtW * 0.14f + gownSway * 0.38f, waistY + overDrop * 0.76f)
            quadraticTo(cx + gownSway * 0.35f, waistY + overDrop * 1.18f, cx - skirtW * 0.14f + gownSway * 0.38f, waistY + overDrop * 0.76f)
            quadraticTo(cx - skirtW * 0.30f + gownSway * 0.45f, waistY + overDrop * 1.15f, cx - skirtW * 0.62f + gownSway * 0.55f, waistY + overDrop * 0.94f)
            cubicTo(
                cx - skirtW * 0.74f + gownSway * 0.55f, waistY + overDrop * 0.86f,
                cx - skirtW * 0.56f + gownSway * 0.35f, waistY + overDrop * 0.42f,
                cx - w * 0.072f * squashX, waistY
            )
            close()
        }
        drawPath(
            path = overskirt,
            brush = Brush.verticalGradient(
                colors = listOf(
                    gownLight.copy(alpha = 0.72f),
                    gownPrimary.copy(alpha = 0.58f),
                    Color(0xFF818CF8).copy(alpha = 0.32f)
                ),
                startY = waistY,
                endY = waistY + overDrop * 1.18f
            )
        )
        drawPath(
            path = overskirt,
            color = champagneGold.copy(alpha = 0.82f),
            style = Stroke(width = (w * 0.0095f).coerceAtLeast(0.85f), join = StrokeJoin.Round)
        )

        // Crisp gown contour + gilded hem border
        drawPath(
            path = gownPath,
            color = Color(0xFF0F172A).copy(alpha = 0.78f),
            style = Stroke(width = contourW * 0.95f, join = StrokeJoin.Round)
        )

        // Gilded Square-Neck Bodice Trim & Starlight Waist Sash with Lunar Crescent Clasp
        val squareNeck = cindyScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.088f * squashX, shoulderY + h * 0.014f)
            lineTo(cx - w * 0.072f * squashX, shoulderY + h * 0.044f)
            lineTo(cx + w * 0.072f * squashX, shoulderY + h * 0.044f)
            lineTo(cx + w * 0.088f * squashX, shoulderY + h * 0.014f)
        }
        drawPath(
            path = squareNeck,
            color = champagneGold,
            style = Stroke(width = (w * 0.012f).coerceAtLeast(1.0f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Curved golden starlight sash & crescent buckle at waist
        val waistArc = cindyScratchPathC.apply {
            rewind()
            moveTo(cx - w * 0.072f * squashX, waistY)
            quadraticTo(cx, waistY + h * 0.016f, cx + w * 0.072f * squashX, waistY)
        }
        drawPath(
            path = waistArc,
            color = richGold,
            style = Stroke(width = (w * 0.018f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        )
        drawPath(
            path = waistArc,
            color = champagneGold,
            style = Stroke(width = (w * 0.009f).coerceAtLeast(0.85f), cap = StrokeCap.Round)
        )
        drawLunarCrescent(
            center = Offset(cx, waistY + h * 0.012f),
            radius = w * 0.022f,
            rotationDeg = 20f,
            color = Color.White,
            glowAlpha = 0.40f
        )

        // Neck & Golden Chain with Hanging Lunar Crescent Pendant (replaces black velvet choker)
        val neckPath = cindyScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.025f, chinY - h * 0.012f)
            lineTo(cx + w * 0.025f, chinY - h * 0.012f)
            cubicTo(
                cx + w * 0.028f, shoulderY - h * 0.004f,
                cx + w * 0.070f, shoulderY + h * 0.010f,
                cx + w * 0.082f, shoulderY + h * 0.022f
            )
            quadraticTo(cx, shoulderY + h * 0.040f, cx - w * 0.082f, shoulderY + h * 0.022f)
            cubicTo(
                cx - w * 0.070f, shoulderY + h * 0.010f,
                cx - w * 0.028f, shoulderY - h * 0.004f,
                cx - w * 0.025f, chinY - h * 0.012f
            )
            close()
        }
        drawPath(neckPath, skinLight)
        drawOval(
            color = skinShade.copy(alpha = 0.50f),
            topLeft = Offset(cx - w * 0.025f, chinY - h * 0.010f),
            size = Size(w * 0.050f, h * 0.020f)
        )
        val chainY = lerpFloat(chinY, shoulderY, 0.58f)
        val chainArc = cindyScratchPathC.apply {
            rewind()
            moveTo(cx - w * 0.032f, chainY - h * 0.004f)
            quadraticTo(cx, chainY + h * 0.014f, cx + w * 0.032f, chainY - h * 0.004f)
        }
        drawPath(
            path = chainArc,
            color = champagneGold,
            style = Stroke(width = (w * 0.008f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
        )
        drawLunarCrescent(
            center = Offset(cx, chainY + h * 0.015f),
            radius = w * 0.014f,
            rotationDeg = -25f,
            color = champagneGold,
            glowAlpha = 0.35f
        )

        // Graceful bare arms with translucent Starry Flutter Sleeves & golden wrist bangles (NO opera gloves!)
        val castLift = (if (isHappy || isTrickExcited) 1f else extraPose).coerceIn(0f, 1f)
        val leftShoulder = Offset(cx - w * 0.098f * squashX, shoulderY + h * 0.018f)
        val rightShoulder = Offset(cx + w * 0.098f * squashX, shoulderY + h * 0.018f)

        val idleLeftHand = Offset(
            cx - w * 0.194f + sin(fxPhase) * w * 0.010f + gownSway * 0.35f,
            waistY + h * 0.052f - sin(fxPhase * 1.2f) * h * 0.010f
        )
        val castLeftHand = Offset(
            cx - w * 0.228f - cos(fxPhase * 1.3f) * w * 0.015f,
            shoulderY - h * (0.068f + sin(fxPhase * 1.5f) * 0.016f)
        )
        val leftHandPos = lerpOffset(idleLeftHand, castLeftHand, castLift)
        val leftElbowCtrl = lerpOffset(
            Offset(cx - w * 0.172f, shoulderY + h * 0.072f),
            Offset(cx - w * 0.196f, shoulderY + h * 0.012f),
            castLift
        )
        val leftArmCurve = cindyScratchPathB.apply {
            rewind()
            moveTo(leftShoulder.x, leftShoulder.y)
            quadraticTo(leftElbowCtrl.x, leftElbowCtrl.y, leftHandPos.x, leftHandPos.y)
        }
        drawPath(leftArmCurve, skinShade, style = Stroke(width = w * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(leftArmCurve, skinLight, style = Stroke(width = w * 0.020f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Golden star bangle near left wrist
        val leftWrist = lerpOffset(leftElbowCtrl, leftHandPos, 0.80f)
        drawCircle(champagneGold, w * 0.013f, leftWrist)
        drawCircle(skinLight, w * 0.016f, leftHandPos)

        // Right arm: poised upward cradling her floating Golden Crescent Moon & Star-Orrery!
        val orreryArcX = sin(fxPhase * 1.12f) * w * 0.016f
        val orreryArcY = cos(fxPhase * 1.12f) * h * 0.012f
        val rightHandPos = Offset(
            lerpFloat(cx + w * 0.214f, cx + w * 0.242f, castLift) + orreryArcX,
            lerpFloat(shoulderY + h * 0.008f, shoulderY - h * 0.068f, castLift) + orreryArcY
        )
        val rightElbowCtrl = Offset(
            cx + w * 0.180f,
            shoulderY + h * (0.074f - castLift * 0.036f)
        )
        val rightArmCurve = cindyScratchPathB.apply {
            rewind()
            moveTo(rightShoulder.x, rightShoulder.y)
            quadraticTo(rightElbowCtrl.x, rightElbowCtrl.y, rightHandPos.x, rightHandPos.y)
        }
        drawPath(rightArmCurve, skinShade, style = Stroke(width = w * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(rightArmCurve, skinLight, style = Stroke(width = w * 0.020f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val rightWrist = lerpOffset(rightElbowCtrl, rightHandPos, 0.80f)
        drawCircle(champagneGold, w * 0.013f, rightWrist)
        drawCircle(skinLight, w * 0.016f, rightHandPos)

        // Translucent Starry Chiffon Flutter Sleeves draping delicately off both shoulders
        fun drawStarryFlutterSleeve(side: Float) {
            val sx = cx + side * w * 0.094f * squashX
            val sy = shoulderY + h * 0.014f
            val flutter = sin(fxPhase * 1.6f + side) * w * 0.012f
            val sleeve = cindyScratchPathA.apply {
                rewind()
                moveTo(sx - side * w * 0.014f, sy - h * 0.006f)
                cubicTo(
                    sx + side * w * 0.048f, sy - h * 0.018f,
                    sx + side * w * 0.092f + flutter, sy + h * 0.032f,
                    sx + side * w * 0.064f + flutter, sy + h * 0.072f
                )
                quadraticTo(
                    sx + side * w * 0.028f, sy + h * 0.048f,
                    sx - side * w * 0.008f, sy + h * 0.028f
                )
                close()
            }
            drawPath(
                path = sleeve,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        gownLight.copy(alpha = 0.82f),
                        Color(0xFF818CF8).copy(alpha = 0.56f),
                        Color(0xFF312E81).copy(alpha = 0.34f)
                    ),
                    startY = sy - h * 0.018f,
                    endY = sy + h * 0.075f
                )
            )
            drawPath(
                path = sleeve,
                color = champagneGold.copy(alpha = 0.80f),
                style = Stroke(width = contourW * 0.72f, join = StrokeJoin.Round)
            )
            drawStarSpark(Offset(sx + side * w * 0.042f, sy + h * 0.026f), w * 0.013f, Color.White)
        }
        drawStarryFlutterSleeve(-1f)
        drawStarryFlutterSleeve(1f)

        // NEW SIGNATURE POWER: Floating Golden Crescent Moon, Spinning Star-Orrery & Shooting Comet Trail!
        val orreryCenter = Offset(
            rightHandPos.x + w * 0.048f,
            rightHandPos.y - h * (0.095f + sin(fxPhase * 1.9f) * 0.014f)
        )
        val orreryR = w * (0.082f + extraPose * 0.032f + if (isFever) 0.016f else 0f)
        // Soft golden-indigo cosmic glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    champagneGold.copy(alpha = if (isHappy || isFever) 0.68f else 0.48f),
                    Color(0xFF818CF8).copy(alpha = 0.30f),
                    Color.Transparent
                ),
                center = orreryCenter,
                radius = orreryR * 1.95f
            ),
            radius = orreryR * 1.95f,
            center = orreryCenter
        )
        // Twin tilted golden astrolabe orbit rings rotating live around the crescent
        rotate(degrees = (fxPhase * 34f) % 360f, pivot = orreryCenter) {
            drawOval(
                color = champagneGold.copy(alpha = 0.76f),
                topLeft = Offset(orreryCenter.x - orreryR * 1.28f, orreryCenter.y - orreryR * 0.44f),
                size = Size(orreryR * 2.56f, orreryR * 0.88f),
                style = Stroke(width = (w * 0.010f).coerceAtLeast(0.85f))
            )
        }
        rotate(degrees = -(fxPhase * 28f + 52f) % 360f, pivot = orreryCenter) {
            drawOval(
                color = Color(0xFF93C5FD).copy(alpha = 0.68f),
                topLeft = Offset(orreryCenter.x - orreryR * 1.10f, orreryCenter.y - orreryR * 0.38f),
                size = Size(orreryR * 2.20f, orreryR * 0.76f),
                style = Stroke(width = (w * 0.0085f).coerceAtLeast(0.75f))
            )
        }
        // Central glowing sculpted Golden Lunar Crescent hovering above her open palm!
        drawLunarCrescent(
            center = orreryCenter,
            radius = orreryR * 0.74f,
            rotationDeg = -22f + sin(fxPhase * 1.4f) * 14f,
            color = champagneGold,
            glowAlpha = 0.65f
        )
        // Orbiting miniature golden star planetoid
        val planetAngle = fxPhase * 2.1f
        val planetPos = Offset(
            orreryCenter.x + cos(planetAngle) * orreryR * 1.18f,
            orreryCenter.y + sin(planetAngle) * orreryR * 0.48f
        )
        drawStarSpark(planetPos, w * 0.024f, Color.White)

        // Secondary twin comet flare above left palm during cheers/victory/fever/tricks!
        if (castLift > 0.25f) {
            val leftCometPos = Offset(leftHandPos.x - w * 0.032f, leftHandPos.y - h * 0.068f)
            drawShootingComet(
                head = leftCometPos,
                tailDirDeg = 135f + sin(fxPhase * 2f) * 18f,
                length = w * 0.14f * castLift,
                headRadius = w * 0.036f * castLift,
                goldColor = champagneGold.copy(alpha = castLift),
                trailColor = Color(0xFF93C5FD).copy(alpha = castLift * 0.80f)
            )
        }

        // Sweeping Golden Shooting Comet Arc soaring smoothly from her Star-Orrery over her crown
        val ribbonWave = sin(fxPhase * 1.55f) * w * 0.038f
        val cometArc = cindyScratchPathC.apply {
            rewind()
            moveTo(orreryCenter.x, orreryCenter.y)
            cubicTo(
                orreryCenter.x + w * 0.080f, orreryCenter.y - h * 0.105f + ribbonWave,
                cx + w * 0.20f, headTop - h * 0.055f - ribbonWave,
                cx - w * 0.08f, headTop - h * 0.115f + ribbonWave * 0.35f
            )
        }
        drawPath(
            path = cometArc,
            brush = Brush.linearGradient(
                colors = listOf(
                    champagneGold.copy(alpha = 0.92f),
                    Color.White.copy(alpha = 0.80f),
                    Color(0xFF818CF8).copy(alpha = 0.52f),
                    Color.Transparent
                ),
                start = orreryCenter,
                end = Offset(cx - w * 0.08f, headTop - h * 0.115f)
            ),
            style = Stroke(width = (w * (0.015f + extraPose * 0.011f)).coerceAtLeast(1.1f), cap = StrokeCap.Round)
        )

        // 2. Modern Stylish Front-Draped Loose Honey-Gold S-Wave Locks over Shoulders
        fun drawFrontHoneyWaveLock(side: Float) {
            val lockSway = sin(fxPhase * 1.32f + side * 0.85f) * w * (0.012f + extraPose * 0.012f)
            val startX = cx + side * headR * 0.86f
            val startY = headCenterY + headR * 0.24f
            val endY = waistY + h * 0.042f
            val lockPath = cindyScratchPathB.apply {
                rewind()
                moveTo(startX - side * w * 0.022f, startY)
                cubicTo(
                    startX + side * w * 0.056f, shoulderY - h * 0.008f,
                    startX + side * w * 0.014f + lockSway * 0.5f, shoulderY + h * 0.068f,
                    startX + side * w * 0.040f + lockSway, endY
                )
                quadraticTo(
                    startX + side * w * 0.006f + lockSway, endY + h * 0.020f,
                    startX - side * w * 0.018f + lockSway * 0.8f, endY - h * 0.008f
                )
                cubicTo(
                    startX - side * w * 0.036f + lockSway * 0.4f, shoulderY + h * 0.056f,
                    startX - side * w * 0.004f, shoulderY + h * 0.002f,
                    startX - side * w * 0.022f, startY
                )
                close()
            }
            drawPath(
                path = lockPath,
                brush = Brush.verticalGradient(
                    colors = CINDY_HAIR_COLORS,
                    startY = startY,
                    endY = endY + h * 0.02f
                )
            )
            val highlightCurve = cindyScratchPathC.apply {
                rewind()
                moveTo(startX + side * w * 0.008f, startY + h * 0.016f)
                quadraticTo(
                    startX + side * w * 0.032f + lockSway * 0.4f,
                    shoulderY + h * 0.038f,
                    startX + side * w * 0.016f + lockSway * 0.8f,
                    endY - h * 0.020f
                )
            }
            drawPath(
                path = highlightCurve,
                color = hairHighlight.copy(alpha = 0.82f),
                style = Stroke(width = (w * 0.010f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
            )
            drawPath(
                path = lockPath,
                color = hairShade.copy(alpha = 0.72f),
                style = Stroke(width = contourW * 0.78f, join = StrokeJoin.Round)
            )
        }
        drawFrontHoneyWaveLock(-1f)
        drawFrontHoneyWaveLock(1f)

        // Face, pearl earrings, and sapphire eyes
        // Twin Pearl Drop Earrings (gold stud + luminous pearl drop)
        for (earSide in listOf(-1f, 1f)) {
            val ex = cx + earSide * headR * 0.89f
            val ey = headCenterY + headR * 0.25f
            drawCircle(champagneGold, w * 0.008f, Offset(ex, ey - w * 0.008f))
            drawCircle(Color.White, w * 0.013f, Offset(ex, ey + w * 0.006f))
            drawCircle(gownLight.copy(alpha = 0.65f), w * 0.013f, Offset(ex, ey + w * 0.006f), style = Stroke(contourW * 0.45f))
        }

        // Tapered Heart-Oval Face Contour
        if (cache != null) {
            translate(left = cx, top = headCenterY) {
                val facePath = cindyScratchPathA.apply {
                    rewind()
                    val fLeft = -headR * 0.86f
                    val fRight = headR * 0.86f
                    val fTop = -headR * 0.86f
                    val fBot = headR * 0.96f
                    moveTo(0f, fTop)
                    cubicTo(headR * 0.60f, fTop, fRight, -headR * 0.24f, fRight, headR * 0.22f)
                    cubicTo(fRight, fBot - headR * 0.22f, headR * 0.32f, fBot, 0f, fBot)
                    cubicTo(-headR * 0.32f, fBot, fLeft, fBot - headR * 0.22f, fLeft, headR * 0.22f)
                    cubicTo(fLeft, -headR * 0.24f, -headR * 0.60f, fTop, 0f, fTop)
                    close()
                }
                drawPath(path = facePath, brush = cache.faceBrush)
                drawPath(
                    path = facePath,
                    color = Color(0xFFD4A28F).copy(alpha = 0.65f),
                    style = Stroke(width = contourW * 0.78f)
                )
            }
        } else {
            val facePath = cindyScratchPathA.apply {
                rewind()
                val fLeft = cx - headR * 0.86f
                val fRight = cx + headR * 0.86f
                val fTop = headCenterY - headR * 0.86f
                val fBot = headCenterY + headR * 0.96f
                moveTo(cx, fTop)
                cubicTo(cx + headR * 0.60f, fTop, fRight, headCenterY - headR * 0.24f, fRight, headCenterY + headR * 0.22f)
                cubicTo(fRight, fBot - headR * 0.22f, cx + headR * 0.32f, fBot, cx, fBot)
                cubicTo(cx - headR * 0.32f, fBot, fLeft, fBot - headR * 0.22f, fLeft, headCenterY + headR * 0.22f)
                cubicTo(fLeft, headCenterY - headR * 0.24f, cx - headR * 0.60f, fTop, cx, fTop)
                close()
            }
            drawPath(
                path = facePath,
                brush = Brush.radialGradient(
                    colors = CINDY_SKIN_COLORS,
                    center = Offset(cx, headCenterY - headR * 0.10f),
                    radius = headR * 1.15f
                )
            )
            drawPath(
                path = facePath,
                color = Color(0xFFD4A28F).copy(alpha = 0.65f),
                style = Stroke(width = contourW * 0.78f)
            )
        }

        val eyeY = headCenterY + headR * 0.12f
        val eyeX = headR * 0.38f
        val leftEye = Offset(cx - eyeX, eyeY)
        val rightEye = Offset(cx + eyeX, eyeY)

        // Airbrushed soft-rose cheeks (radial gradient glow rather than solid ovals)
        val blushR = w * 0.056f
        val blushAlpha = if (isHappy) 1.0f else 0.70f
        if (cache != null) {
            translate(left = leftEye.x - headR * 0.12f, top = eyeY + headR * 0.28f) {
                drawCircle(brush = cache.blushBrush, radius = blushR, center = Offset.Zero, alpha = blushAlpha)
            }
            translate(left = rightEye.x + headR * 0.12f, top = eyeY + headR * 0.28f) {
                drawCircle(brush = cache.blushBrush, radius = blushR, center = Offset.Zero, alpha = blushAlpha)
            }
        } else {
            drawCircle(
                brush = Brush.radialGradient(CINDY_BLUSH_COLORS, Offset(leftEye.x - headR * 0.12f, eyeY + headR * 0.28f), blushR),
                radius = blushR,
                center = Offset(leftEye.x - headR * 0.12f, eyeY + headR * 0.28f),
                alpha = blushAlpha
            )
            drawCircle(
                brush = Brush.radialGradient(CINDY_BLUSH_COLORS, Offset(rightEye.x + headR * 0.12f, eyeY + headR * 0.28f), blushR),
                radius = blushR,
                center = Offset(rightEye.x + headR * 0.12f, eyeY + headR * 0.28f),
                alpha = blushAlpha
            )
        }

        // Delicate Arched Honey-Brown Eyebrows
        val browCol = Color(0xFF8C561E)
        val browY = eyeY - headR * 0.36f
        val browStroke = (w * 0.0095f).coerceAtLeast(0.85f)
        val leftBrow = cindyScratchPathB.apply {
            rewind()
            moveTo(leftEye.x - headR * 0.23f, browY + headR * 0.05f)
            quadraticTo(leftEye.x - headR * 0.02f, browY - headR * 0.06f, leftEye.x + headR * 0.18f, browY - headR * 0.02f)
        }
        drawPath(leftBrow, browCol, style = Stroke(browStroke, cap = StrokeCap.Round))
        val rightBrow = cindyScratchPathC.apply {
            rewind()
            moveTo(rightEye.x - headR * 0.18f, browY - headR * 0.02f)
            quadraticTo(rightEye.x + headR * 0.02f, browY - headR * 0.06f, rightEye.x + headR * 0.23f, browY + headR * 0.05f)
        }
        drawPath(rightBrow, browCol, style = Stroke(browStroke, cap = StrokeCap.Round))

        // Luminous Royal Sapphire Eyes with Winged Lashes & Star Catchlights
        when {
            mood == PipMood.CHEER || mood == PipMood.VICTORY -> {
                drawHappyArcEye(leftEye, w * 0.047f, inkDeep)
                drawHappyArcEye(rightEye, w * 0.047f, inkDeep)
                drawLine(inkDeep, Offset(leftEye.x - w * 0.047f, eyeY + w * 0.006f), Offset(leftEye.x - w * 0.065f, eyeY - w * 0.012f), browStroke, StrokeCap.Round)
                drawLine(inkDeep, Offset(rightEye.x + w * 0.047f, eyeY + w * 0.006f), Offset(rightEye.x + w * 0.065f, eyeY - w * 0.012f), browStroke, StrokeCap.Round)
            }
            isBlinking -> {
                val blinkL = cindyScratchPathB.apply {
                    rewind()
                    moveTo(leftEye.x - w * 0.046f, eyeY)
                    quadraticTo(leftEye.x, eyeY + w * 0.020f, leftEye.x + w * 0.044f, eyeY)
                }
                drawPath(blinkL, inkDeep, style = Stroke((w * 0.016f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
                val blinkR = cindyScratchPathB.apply {
                    rewind()
                    moveTo(rightEye.x - w * 0.044f, eyeY)
                    quadraticTo(rightEye.x, eyeY + w * 0.020f, rightEye.x + w * 0.046f, eyeY)
                }
                drawPath(blinkR, inkDeep, style = Stroke((w * 0.016f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
            }
            mood == PipMood.OOPS -> {
                val r = w * 0.040f
                drawCircle(Color.White, r, leftEye)
                drawCircle(Color.White, r, rightEye)
                drawCircle(Color(0xFF2563EB), r * 0.64f, leftEye)
                drawCircle(Color(0xFF2563EB), r * 0.64f, rightEye)
                drawCircle(inkDeep, r * 0.35f, leftEye)
                drawCircle(inkDeep, r * 0.35f, rightEye)
                drawCircle(Color.White, r * 0.24f, Offset(leftEye.x - r * 0.22f, leftEye.y - r * 0.22f))
                drawCircle(Color.White, r * 0.24f, Offset(rightEye.x - r * 0.22f, rightEye.y - r * 0.22f))
                drawCircle(inkDeep, r, leftEye, style = Stroke(browStroke))
                drawCircle(inkDeep, r, rightEye, style = Stroke(browStroke))
            }
            else -> {
                fun drawCoutureSapphireEye(center: Offset, isLeft: Boolean) {
                    val dir = if (isLeft) -1f else 1f
                    val eyeR = w * 0.046f
                    // Upper eyelid fold crease
                    drawArc(
                        color = skinShade.copy(alpha = 0.72f),
                        startAngle = 205f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(center.x - eyeR * 1.05f, center.y - eyeR * 1.48f),
                        size = Size(eyeR * 2.10f, eyeR * 1.50f),
                        style = Stroke(width = contourW * 0.55f, cap = StrokeCap.Round)
                    )
                    drawOval(
                        color = Color.White,
                        topLeft = Offset(center.x - eyeR * 1.04f, center.y - eyeR * 1.06f),
                        size = Size(eyeR * 2.08f, eyeR * 2.04f)
                    )
                    if (cache != null) {
                        translate(left = center.x, top = center.y) {
                            drawCircle(brush = cache.eyeIrisBrush, radius = eyeR * 0.86f, center = Offset.Zero)
                        }
                    } else {
                        drawCircle(
                            brush = Brush.verticalGradient(
                                colors = CINDY_IRIS_COLORS,
                                startY = center.y - eyeR * 0.88f,
                                endY = center.y + eyeR * 0.88f
                            ),
                            radius = eyeR * 0.86f,
                            center = center
                        )
                    }
                    if (isFever) {
                        drawStarSpark(center, eyeR * 0.78f, champagneGold)
                    } else {
                        drawCircle(inkDeep, eyeR * 0.43f, center)
                        drawArc(
                            color = Color(0xFFE0F2FE).copy(alpha = 0.92f),
                            startAngle = 24f,
                            sweepAngle = 132f,
                            useCenter = false,
                            topLeft = Offset(center.x - eyeR * 0.62f, center.y - eyeR * 0.62f),
                            size = Size(eyeR * 1.24f, eyeR * 1.24f),
                            style = Stroke((eyeR * 0.19f).coerceAtLeast(0.95f), cap = StrokeCap.Round)
                        )
                        // Sharp top-left highlight dot & secondary bottom sparkle
                        drawCircle(Color.White, eyeR * 0.30f, Offset(center.x - eyeR * 0.28f, center.y - eyeR * 0.30f))
                        drawCircle(Color.White.copy(alpha = 0.88f), eyeR * 0.14f, Offset(center.x + eyeR * 0.24f, center.y + eyeR * 0.22f))
                    }
                    // Thick swept upper lash arc + wing flick + delicate lower rim
                    val lashPath = cindyScratchPathB.apply {
                        rewind()
                        moveTo(center.x - eyeR * 1.04f, center.y - eyeR * 0.18f)
                        quadraticTo(center.x, center.y - eyeR * 1.32f, center.x + eyeR * 1.04f, center.y - eyeR * 0.18f)
                    }
                    drawPath(lashPath, inkDeep, style = Stroke(width = (w * 0.0175f).coerceAtLeast(1.35f), cap = StrokeCap.Round))
                    drawLine(
                        inkDeep,
                        Offset(center.x + dir * eyeR * 0.94f, center.y - eyeR * 0.26f),
                        Offset(center.x + dir * eyeR * 1.38f, center.y - eyeR * 0.68f),
                        (w * 0.0125f).coerceAtLeast(1.0f),
                        StrokeCap.Round
                    )
                    drawArc(
                        color = inkDeep.copy(alpha = 0.42f),
                        startAngle = 30f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(center.x - eyeR * 0.90f, center.y - eyeR * 0.78f),
                        size = Size(eyeR * 1.80f, eyeR * 1.70f),
                        style = Stroke(width = contourW * 0.50f, cap = StrokeCap.Round)
                    )
                }
                drawCoutureSapphireEye(leftEye, isLeft = true)
                drawCoutureSapphireEye(rightEye, isLeft = false)
            }
        }

        // Delicate nose dimple + Sculpted Rose-Petal Princess Mouth
        drawCircle(skinShade.copy(alpha = 0.46f), w * 0.007f, Offset(cx, eyeY + headR * 0.24f))
        val mouthY = eyeY + headR * 0.44f
        when {
            isHappy -> {
                val smileW = w * 0.084f
                val smileH = h * 0.039f
                val smile = cindyScratchPathB.apply {
                    rewind()
                    moveTo(cx - smileW * 0.5f, mouthY - smileH * 0.08f)
                    quadraticTo(cx, mouthY + smileH * 0.90f, cx + smileW * 0.5f, mouthY - smileH * 0.08f)
                    close()
                }
                drawPath(smile, Color(0xFFE11D48).copy(alpha = 0.88f))
                drawPath(smile, Color(0xFF9F1239), style = Stroke((w * 0.0095f).coerceAtLeast(0.8f), join = StrokeJoin.Round))
                drawArc(
                    color = Color.White.copy(alpha = 0.92f),
                    startAngle = 18f,
                    sweepAngle = 144f,
                    useCenter = false,
                    topLeft = Offset(cx - smileW * 0.34f, mouthY - smileH * 0.04f),
                    size = Size(smileW * 0.68f, smileH * 0.32f),
                    style = Stroke(width = (w * 0.008f).coerceAtLeast(0.7f), cap = StrokeCap.Round)
                )
            }
            mood == PipMood.OOPS -> {
                drawCircle(Color(0xFFE11D48).copy(alpha = 0.85f), w * 0.017f, Offset(cx, mouthY + h * 0.007f))
            }
            else -> {
                // Soft rose-bud curved lips
                val upperLip = cindyScratchPathB.apply {
                    rewind()
                    moveTo(cx - w * 0.038f, mouthY + h * 0.002f)
                    quadraticTo(cx - w * 0.016f, mouthY - h * 0.008f, cx, mouthY)
                    quadraticTo(cx + w * 0.016f, mouthY - h * 0.008f, cx + w * 0.038f, mouthY + h * 0.002f)
                    quadraticTo(cx, mouthY + h * 0.022f, cx - w * 0.038f, mouthY + h * 0.002f)
                    close()
                }
                drawPath(upperLip, Color(0xFFD9486E).copy(alpha = 0.82f))
                val smileCrease = cindyScratchPathC.apply {
                    rewind()
                    moveTo(cx - w * 0.040f, mouthY + h * 0.001f)
                    quadraticTo(cx, mouthY + h * 0.017f, cx + w * 0.040f, mouthY + h * 0.001f)
                }
                drawPath(smileCrease, Color(0xFF9F1239).copy(alpha = 0.72f), style = Stroke((w * 0.008f).coerceAtLeast(0.75f), cap = StrokeCap.Round))
            }
        }

        // Modern Stylish Curtain-Wave Bangs & Face-Framing Tendrils
        fun DrawScope.drawModernCurtainWavesLocal() {
            // Voluminous side-swept right curtain wave with long cheek-framing tendril
            val rightCurtain = cindyScratchPathA.apply {
                rewind()
                moveTo(-headR * 0.22f, -headR * 0.96f)
                cubicTo(
                    headR * 0.42f, -headR * 1.18f,
                    headR * 1.18f, -headR * 0.72f,
                    headR * 1.08f, headR * 0.48f
                )
                quadraticTo(headR * 0.96f, headR * 0.76f, headR * 0.78f, headR * 0.62f)
                cubicTo(
                    headR * 0.90f, headR * 0.22f,
                    headR * 0.78f, -headR * 0.34f,
                    headR * 0.36f, -headR * 0.50f
                )
                quadraticTo(headR * 0.04f, -headR * 0.56f, -headR * 0.18f, -headR * 0.70f)
                close()
            }
            // Voluminous left curtain wave with cheek-framing tendril
            val leftCurtain = cindyScratchPathC.apply {
                rewind()
                moveTo(-headR * 0.16f, -headR * 0.95f)
                cubicTo(
                    -headR * 0.86f, -headR * 1.08f,
                    -headR * 1.18f, -headR * 0.48f,
                    -headR * 1.08f, headR * 0.48f
                )
                quadraticTo(-headR * 0.96f, headR * 0.76f, -headR * 0.78f, headR * 0.62f)
                cubicTo(
                    -headR * 0.90f, headR * 0.20f,
                    -headR * 0.78f, -headR * 0.36f,
                    -headR * 0.18f, -headR * 0.70f
                )
                close()
            }
            if (cache != null) {
                drawPath(rightCurtain, cache.bangsBrush)
                drawPath(leftCurtain, cache.bangsBrush)
            } else {
                val bBrush = Brush.verticalGradient(
                    colors = CINDY_HAIR_COLORS,
                    startY = -headR * 1.18f,
                    endY = headR * 0.72f
                )
                drawPath(rightCurtain, bBrush)
                drawPath(leftCurtain, bBrush)
            }
            // Glossy honey-gold highlight ribbons along her curtain waves
            val sheen = cindyScratchPathB.apply {
                rewind()
                moveTo(-headR * 0.08f, -headR * 0.88f)
                quadraticTo(headR * 0.45f, -headR * 0.94f, headR * 0.82f, -headR * 0.42f)
                moveTo(-headR * 0.28f, -headR * 0.86f)
                quadraticTo(-headR * 0.76f, -headR * 0.74f, -headR * 0.88f, -headR * 0.26f)
            }
            drawPath(sheen, hairHighlight.copy(alpha = 0.88f), style = Stroke((w * 0.017f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
            drawPath(rightCurtain, hairShade.copy(alpha = 0.74f), style = Stroke(contourW * 0.82f, join = StrokeJoin.Round))
            drawPath(leftCurtain, hairShade.copy(alpha = 0.74f), style = Stroke(contourW * 0.82f, join = StrokeJoin.Round))
        }
        translate(left = cx, top = headCenterY) {
            drawModernCurtainWavesLocal()
        }

        // Equippable hats or innate Golden Crescent-Star Hairpin Clip tucked into her loose waves
        if (effectiveHat == "hat_none") {
            drawLunarCrescent(
                center = Offset(cx + headR * 0.56f, headTop + headR * 0.18f),
                radius = w * 0.024f,
                rotationDeg = 22f,
                color = champagneGold,
                glowAlpha = 0.45f
            )
            drawStarSpark(Offset(cx + headR * 0.44f, headTop + headR * 0.22f), w * 0.016f, Color.White)
        } else {
            drawMascotHat(
                hatId = effectiveHat,
                mascotId = "mascot_cinderella",
                cx = cx,
                headTop = headTop - headR * 0.14f,
                bodyW = headR * 2.0f,
                eyeY = eyeY,
                w = w,
                h = h,
                cinderellaCache = cache
            )
        }
    }

    // Foreground floating golden starlight motes
    val twoPi = (2.0 * PI).toFloat()
    for (i in 0 until 4) {
        val norm = ((fxPhase / twoPi) + i * 0.25f) % 1f
        val mx = w * (0.14f + i * 0.24f) + sin(fxPhase + i * 1.8f) * w * 0.030f
        val my = h * (0.85f - norm * 0.70f)
        val fade = sin(norm * PI).toFloat().coerceIn(0f, 1f)
        drawStarSpark(
            center = Offset(mx, my),
            r = w * (0.025f + extraPose * 0.010f) * fade,
            color = if (i % 2 == 0) champagneGold.copy(alpha = 0.92f * fade) else gownLight.copy(alpha = 0.88f * fade)
        )
    }
}

/**
 * Sculpted glowing Lunar Crescent Moon with subtle specular highlight & starlight halo.
 */
internal fun DrawScope.drawLunarCrescent(
    center: Offset,
    radius: Float,
    rotationDeg: Float = -20f,
    color: Color = Color(0xFFFDE68A),
    glowAlpha: Float = 0.45f,
    alpha: Float = 1f
) {
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    if (radius <= 0.8f || clampedAlpha <= 0.01f) return
    val effColor = color.copy(alpha = (color.alpha * clampedAlpha).coerceIn(0f, 1f))
    val effGlow = (glowAlpha * clampedAlpha).coerceIn(0f, 1f)
    if (effGlow > 0.02f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(effColor.copy(alpha = effGlow), Color.Transparent),
                center = center,
                radius = radius * 1.85f
            ),
            radius = radius * 1.85f,
            center = center
        )
    }
    rotate(degrees = rotationDeg, pivot = center) {
        val crescent = cindyScratchPathA.apply {
            rewind()
            moveTo(center.x + radius * 0.32f, center.y - radius * 0.94f)
            cubicTo(
                center.x - radius * 0.96f, center.y - radius * 0.82f,
                center.x - radius * 0.96f, center.y + radius * 0.82f,
                center.x + radius * 0.32f, center.y + radius * 0.94f
            )
            cubicTo(
                center.x - radius * 0.36f, center.y + radius * 0.56f,
                center.x - radius * 0.36f, center.y - radius * 0.56f,
                center.x + radius * 0.32f, center.y - radius * 0.94f
            )
            close()
        }
        drawPath(path = crescent, color = effColor)
        drawPath(
            path = crescent,
            color = Color.White.copy(alpha = (effColor.alpha * 0.85f).coerceIn(0f, 1f)),
            style = Stroke(width = (radius * 0.11f).coerceAtLeast(0.75f), join = StrokeJoin.Round)
        )
    }
}

/**
 * Animated blazing Shooting Comet with 4-point star head and curved tapering stardust tail.
 */
internal fun DrawScope.drawShootingComet(
    head: Offset,
    tailDirDeg: Float,
    length: Float,
    headRadius: Float,
    goldColor: Color = Color(0xFFFDE68A),
    trailColor: Color = Color(0xFF93C5FD)
) {
    if (length <= 2f || headRadius <= 0.6f) return
    val rad = Math.toRadians(tailDirDeg.toDouble())
    val tailEnd = Offset(head.x + (cos(rad) * length).toFloat(), head.y + (sin(rad) * length).toFloat())
    val perpX = (-sin(rad)).toFloat() * length * 0.14f
    val perpY = (cos(rad)).toFloat() * length * 0.14f
    val ctrl = Offset((head.x + tailEnd.x) * 0.5f + perpX, (head.y + tailEnd.y) * 0.5f + perpY)
    val tailPath = cindyScratchPathB.apply {
        rewind()
        moveTo(head.x, head.y)
        quadraticTo(ctrl.x, ctrl.y, tailEnd.x, tailEnd.y)
    }
    drawPath(
        path = tailPath,
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = goldColor.alpha), goldColor, trailColor, Color.Transparent),
            start = head,
            end = tailEnd
        ),
        style = Stroke(width = (headRadius * 0.62f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
    )
    drawStarSpark(head, headRadius, goldColor)
    drawStarSpark(head, headRadius * 0.56f, Color.White.copy(alpha = goldColor.alpha))
}

/**
 * Convenience overload for UI backdrops and burst animations using travel angle & alpha.
 */
internal fun DrawScope.drawShootingComet(
    head: Offset,
    tailLength: Float,
    angleDeg: Float,
    alpha: Float = 1f
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f || tailLength <= 2f) return
    drawShootingComet(
        head = head,
        tailDirDeg = angleDeg + 180f,
        length = tailLength,
        headRadius = (tailLength * 0.14f).coerceIn(3f, 12f),
        goldColor = Color(0xFFFDE68A).copy(alpha = a),
        trailColor = Color(0xFF93C5FD).copy(alpha = (a * 0.85f).coerceIn(0f, 1f))
    )
}

/**
 * Rotating Golden Constellation Chart Mandala — celestial astrolabe rings with connected
 * golden star constellations and cardinal lunar crescents (replaces XII clockwork).
 */
internal fun DrawScope.drawConstellationChartMandala(
    center: Offset,
    radius: Float,
    phase: Float,
    goldColor: Color,
    accentColor: Color,
    strokeWidth: Float
) {
    if (radius <= 2f) return
    // Concentric astrolabe rings
    drawCircle(color = goldColor, radius = radius, center = center, style = Stroke(strokeWidth * 1.15f))
    drawCircle(color = accentColor, radius = radius * 0.82f, center = center, style = Stroke(strokeWidth * 0.72f))
    drawCircle(color = goldColor.copy(alpha = goldColor.alpha * 0.58f), radius = radius * 0.54f, center = center, style = Stroke(strokeWidth * 0.65f))

    // Rotating connected 6-star constellation polygon inside the astrolabe
    val rot = phase * 0.18f
    var prevStar: Offset? = null
    var firstStar: Offset? = null
    for (i in 0 until 6) {
        val a = rot + i * (PI / 3.0)
        val starR = radius * (if (i % 2 == 0) 0.78f else 0.54f)
        val pt = Offset(center.x + (cos(a) * starR).toFloat(), center.y + (sin(a) * starR).toFloat())
        if (firstStar == null) firstStar = pt
        prevStar?.let { p ->
            drawLine(
                color = goldColor.copy(alpha = (goldColor.alpha * 0.78f).coerceIn(0f, 1f)),
                start = p,
                end = pt,
                strokeWidth = strokeWidth * 0.80f,
                cap = StrokeCap.Round
            )
        }
        drawStarSpark(pt, (radius * 0.08f).coerceAtLeast(2.4f), Color.White.copy(alpha = goldColor.alpha.coerceAtLeast(0.45f)))
        prevStar = pt
    }
    if (prevStar != null && firstStar != null) {
        drawLine(
            color = goldColor.copy(alpha = (goldColor.alpha * 0.78f).coerceIn(0f, 1f)),
            start = prevStar,
            end = firstStar,
            strokeWidth = strokeWidth * 0.80f,
            cap = StrokeCap.Round
        )
    }

    // Twin opposing miniature crescents along the outer astrolabe ring
    for (k in 0 until 2) {
        val ca = -rot * 1.3f + k * PI
        val cp = Offset(center.x + (cos(ca) * radius * 0.91f).toFloat(), center.y + (sin(ca) * radius * 0.91f).toFloat())
        drawLunarCrescent(
            center = cp,
            radius = (radius * 0.11f).coerceAtLeast(2.8f),
            rotationDeg = (Math.toDegrees(ca)).toFloat(),
            color = goldColor,
            glowAlpha = 0f
        )
    }
}

/**
 * Legacy helper name retained for API compatibility: draws a Golden Lunar Crescent & Orbiting Star
 * emblem so zero glass slippers appear anywhere in the app.
 */
internal fun DrawScope.drawCrystalGlassSlipper(
    center: Offset,
    size: Float,
    flipped: Boolean = false,
    alpha: Float = 1f,
    outlineColor: Color = Color(0xFFFDE68A),
    showRoyalCushion: Boolean = false
) {
    if (size <= 1f || alpha <= 0.02f) return
    val rot = if (flipped) 24f else -24f
    drawLunarCrescent(
        center = center,
        radius = size * 0.44f,
        rotationDeg = rot,
        color = Color(0xFFFDE68A).copy(alpha = alpha),
        glowAlpha = if (showRoyalCushion) 0.35f * alpha else 0.18f * alpha
    )
    drawStarSpark(
        center = Offset(center.x + (if (flipped) -size * 0.22f else size * 0.22f), center.y - size * 0.14f),
        r = size * 0.20f,
        color = Color.White.copy(alpha = 0.92f * alpha)
    )
}

/**
 * Animated starlight butterfly helper (kept for compatibility & celestial flutter accents).
 */
internal fun DrawScope.drawCrystalButterfly(
    center: Offset,
    wingspan: Float,
    flapPhase: Float,
    tiltDeg: Float = -18f,
    primaryColor: Color = Color(0xFF2563EB),
    accentColor: Color = Color(0xFFF59E0B),
    alpha: Float = 1f
) {
    if (wingspan <= 2f || alpha <= 0.02f) return
    val flapScale = 0.52f + 0.48f * abs(sin(flapPhase))
    val w = wingspan * 0.5f * flapScale
    val h = wingspan * 0.42f
    val strokeW = (wingspan * 0.055f).coerceAtLeast(0.8f)

    rotate(degrees = tiltDeg, pivot = center) {
        val wings = cindyScratchPathB.apply {
            rewind()
            moveTo(center.x, center.y)
            cubicTo(center.x - w * 0.45f, center.y - h * 0.95f, center.x - w * 1.15f, center.y - h * 0.55f, center.x - w * 0.72f, center.y + h * 0.05f)
            close()
            moveTo(center.x, center.y)
            cubicTo(center.x + w * 0.45f, center.y - h * 0.95f, center.x + w * 1.15f, center.y - h * 0.55f, center.x + w * 0.72f, center.y + h * 0.05f)
            close()
            moveTo(center.x, center.y)
            cubicTo(center.x - w * 0.85f, center.y + h * 0.15f, center.x - w * 0.65f, center.y + h * 0.85f, center.x - w * 0.12f, center.y + h * 0.48f)
            close()
            moveTo(center.x, center.y)
            cubicTo(center.x + w * 0.85f, center.y + h * 0.15f, center.x + w * 0.65f, center.y + h * 0.85f, center.x + w * 0.12f, center.y + h * 0.48f)
            close()
        }
        drawPath(path = wings, color = primaryColor.copy(alpha = 0.28f * alpha))
        drawPath(path = wings, color = primaryColor.copy(alpha = 0.78f * alpha), style = Stroke(width = strokeW, join = StrokeJoin.Round))
        drawLine(
            color = accentColor.copy(alpha = 0.90f * alpha),
            start = Offset(center.x, center.y - h * 0.35f),
            end = Offset(center.x, center.y + h * 0.45f),
            strokeWidth = strokeW * 1.2f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Legacy helper name retained for API compatibility: delegates to Constellation Chart Mandala.
 */
internal fun DrawScope.drawMidnightClockMandala(
    center: Offset,
    radius: Float,
    phase: Float,
    goldColor: Color,
    accentColor: Color,
    strokeWidth: Float
) {
    drawConstellationChartMandala(
        center = center,
        radius = radius,
        phase = phase,
        goldColor = goldColor,
        accentColor = accentColor,
        strokeWidth = strokeWidth
    )
}

/**
 * Legacy helper name retained for API compatibility: draws a sweeping Twin Shooting Comet
 * celestial emblem instead of a pumpkin carriage.
 */
internal fun DrawScope.drawPumpkinCoachSilhouette(
    center: Offset,
    width: Float,
    phase: Float,
    goldColor: Color,
    carriageColor: Color,
    strokeWidth: Float
) {
    if (width <= 4f) return
    drawShootingComet(
        head = Offset(center.x + width * 0.30f, center.y - width * 0.08f),
        tailDirDeg = 162f + sin(phase) * 6f,
        length = width * 0.72f,
        headRadius = width * 0.11f,
        goldColor = goldColor,
        trailColor = carriageColor
    )
    drawLunarCrescent(
        center = Offset(center.x - width * 0.22f, center.y + width * 0.04f),
        radius = width * 0.15f,
        rotationDeg = -18f,
        color = goldColor,
        glowAlpha = 0f
    )
}

/**
 * Ella Exclusive Hat ("hat_glass_tiara"): Crescent Tiara — sculpted golden lunar-crescent crown
 * with radiant central starlight diamond & celestial filigree arches.
 */
internal fun DrawScope.drawGlassSlipperTiara(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float,
    cinderellaCache: CinderellaBrushCache? = null
) {
    val tw = bodyW * 0.76f
    val th = h * 0.165f
    val baseY = headTop + h * 0.014f
    val strokeW = (w * 0.011f).coerceAtLeast(0.95f)

    // Warm golden starlight aura behind the crescent apex
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFDE68A).copy(alpha = 0.52f), Color(0xFF818CF8).copy(alpha = 0.25f), Color.Transparent),
            center = Offset(cx, baseY - th * 0.75f),
            radius = tw * 0.48f
        ),
        radius = tw * 0.48f,
        center = Offset(cx, baseY - th * 0.75f)
    )

    // Delicate golden filigree crown arch
    val crownArch = cindyScratchPathA.apply {
        rewind()
        moveTo(cx - tw * 0.46f, baseY)
        quadraticTo(cx - tw * 0.24f, baseY - th * 0.62f, cx, baseY - th * 0.40f)
        quadraticTo(cx + tw * 0.24f, baseY - th * 0.62f, cx + tw * 0.46f, baseY)
    }
    drawPath(crownArch, Color(0xFFF59E0B), style = Stroke(strokeW * 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(crownArch, Color(0xFFFDE68A), style = Stroke(strokeW * 0.95f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Sculpted central Golden Lunar Crescent perched atop the crown cradling a blazing star!
    drawLunarCrescent(
        center = Offset(cx, baseY - th * 0.82f),
        radius = th * 0.44f,
        rotationDeg = -90f,
        color = Color(0xFFFDE68A),
        glowAlpha = 0.45f
    )
    drawStarSpark(Offset(cx, baseY - th * 0.86f), w * 0.036f, Color.White)
    drawStarSpark(Offset(cx - tw * 0.28f, baseY - th * 0.44f), w * 0.020f, Color(0xFFFDE68A))
    drawStarSpark(Offset(cx + tw * 0.28f, baseY - th * 0.44f), w * 0.020f, Color(0xFFFDE68A))
}

/**
 * Ella Exclusive Hat ("hat_bibbidi_fascinator"): Nebula Halo — floating golden starlight orbit
 * ring crowned with twin lunar crescents and twinkling stardust.
 */
internal fun DrawScope.drawBibbidiCircletHat(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float
) {
    val haloW = bodyW * 0.86f
    val haloH = h * 0.070f
    val hy = headTop - h * 0.048f

    // Glowing indigo-gold floating cosmic orbit halo
    drawOval(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF818CF8), Color(0xFFFDE68A), Color.White, Color(0xFFFDE68A), Color(0xFF818CF8)),
            startX = cx - haloW * 0.5f,
            endX = cx + haloW * 0.5f
        ),
        topLeft = Offset(cx - haloW * 0.5f, hy - haloH * 0.5f),
        size = Size(haloW, haloH),
        style = Stroke(width = (w * 0.016f).coerceAtLeast(1.2f))
    )
    drawLunarCrescent(Offset(cx - haloW * 0.36f, hy), w * 0.026f, -35f, Color(0xFFFDE68A), 0.30f)
    drawLunarCrescent(Offset(cx + haloW * 0.36f, hy), w * 0.026f, 215f, Color(0xFFFDE68A), 0.30f)
    drawStarSpark(Offset(cx, hy - haloH * 0.55f), w * 0.036f, Color.White)
}

/**
 * Ella Exclusive Live FX ("fx_fairy_godmother"): Comet Trail — back sweeping golden stardust arc.
 */
internal fun DrawScope.drawFairyGodmotherFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float,
    cinderellaCache: CinderellaBrushCache? = null
) {
    val sway = sin(phase * 1.2f) * w * 0.06f
    val ribbon = cindyScratchPathC.apply {
        rewind()
        moveTo(cx - w * 0.46f, cy + h * 0.16f)
        cubicTo(
            cx - w * 0.24f + sway, cy - h * 0.34f,
            cx + w * 0.24f - sway, cy - h * 0.30f,
            cx + w * 0.46f, cy + h * 0.04f
        )
    }
    drawPath(
        path = ribbon,
        brush = Brush.horizontalGradient(colors = CINDY_FAIRY_RIBBON_COLORS, startX = cx - w * 0.46f, endX = cx + w * 0.46f),
        style = Stroke(width = w * 0.072f, cap = StrokeCap.Round)
    )
}

/**
 * Ella Exclusive Live FX ("fx_fairy_godmother"): Comet Trail — foreground streaking golden shooting comets.
 */
internal fun DrawScope.drawFairyGodmotherFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    val twoPi = (2.0 * PI).toFloat()
    val cols = CINDY_FAIRY_SPARK_COLORS
    for (i in 0 until 4) {
        val progress = ((phase / twoPi) + i * 0.25f) % 1f
        val x = w * (0.14f + progress * 0.72f)
        val y = h * (0.20f + i * 0.18f + sin(progress * PI).toFloat() * 0.12f)
        val alpha = (sin(progress * PI).toFloat() * 0.94f).coerceIn(0f, 0.96f)
        if (i % 2 == 0) {
            drawShootingComet(
                head = Offset(x, y),
                tailDirDeg = 165f,
                length = w * 0.18f,
                headRadius = w * 0.036f,
                goldColor = Color(0xFFFDE68A).copy(alpha = alpha),
                trailColor = Color(0xFF93C5FD).copy(alpha = alpha * 0.78f)
            )
        } else {
            drawStarSpark(
                center = Offset(w - x, y),
                r = w * 0.034f,
                color = cols[i % cols.size].copy(alpha = alpha)
            )
        }
    }
}

/**
 * Ella Exclusive Live FX ("fx_midnight_chime"): Constellation Chart — back rotating golden star chart.
 */
internal fun DrawScope.drawMidnightChimeFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float,
    cinderellaCache: CinderellaBrushCache? = null
) {
    val pulse = 0.94f + 0.06f * sin(phase * 2f)
    drawCircle(
        brush = Brush.radialGradient(colors = CINDY_MIDNIGHT_HALO_COLORS, center = Offset(cx, cy), radius = w * 0.47f),
        radius = w * 0.47f,
        center = Offset(cx, cy),
        alpha = pulse
    )
    drawConstellationChartMandala(
        center = Offset(cx, cy),
        radius = w * 0.43f * pulse,
        phase = phase,
        goldColor = Color(0xFFFDE68A).copy(alpha = 0.58f),
        accentColor = Color(0xFF93C5FD).copy(alpha = 0.48f),
        strokeWidth = (w * 0.011f).coerceAtLeast(0.95f)
    )
}

/**
 * Ella Exclusive Live FX ("fx_midnight_chime"): Constellation Chart — foreground orbiting lunar crescents & stars.
 */
internal fun DrawScope.drawMidnightChimeFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    val twoPi = (2.0 * PI).toFloat()
    for (i in 0 until 4) {
        val progress = ((phase / twoPi) + i * 0.25f) % 1f
        val angle = progress * twoPi + i * 1.1f
        val x = w * 0.5f + cos(angle) * w * 0.37f
        val y = h * 0.52f + sin(angle) * h * 0.30f
        val alpha = (0.55f + 0.40f * sin(phase * 2f + i)).coerceIn(0.25f, 0.95f)
        if (i % 2 == 0) {
            drawLunarCrescent(
                center = Offset(x, y),
                radius = w * 0.042f,
                rotationDeg = (Math.toDegrees(angle.toDouble())).toFloat(),
                color = Color(0xFFFDE68A).copy(alpha = alpha),
                glowAlpha = 0.32f * alpha
            )
        } else {
            drawStarSpark(
                Offset(x, y),
                w * 0.032f,
                Color.White.copy(alpha = alpha)
            )
        }
    }
}
