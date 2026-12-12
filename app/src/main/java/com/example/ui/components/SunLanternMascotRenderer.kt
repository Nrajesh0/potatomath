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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Aurelia ("mascot_aurelia") — Solstice Blossom mascot renderer and figure-8 waltz motion:
 * - Solstice Blossom Festival Wrap-Gown with crossover bodice, embroidered sunburst obi sash,
 *   draped petal bell-sleeves, and layered blooming lotus-petal skirt
 * - Blooming golden Sun-Lotus cupped gently in her hands, encircled by live flapping solar butterflies
 * - Tiny crowned golden sunfinch perched on her right shoulder
 */
private val sunScratchPathA = Path()
private val sunScratchPathB = Path()
private val sunScratchPathC = Path()

private val SUN_DIRS = floatArrayOf(-1f, 1f)
private val SUN_FRECKLE_OFFSETS = floatArrayOf(-0.044f, -0.028f, -0.014f, 0.014f, 0.028f, 0.044f)
private val SUN_FLOWER_PALETTE = arrayOf(
    Color(0xFFF472B6), // Coral blossom
    Color(0xFFFFFBEB), // Cream daisy
    Color(0xFFFBBF24), // Solstice gold
    Color(0xFFFB7185), // Sunset rose
    Color(0xFFFDE047)  // Sun-lotus gold
)
private val SUN_LANTERN_FX_PETAL_COLS = arrayOf(
    Color(0xFFFDE047),
    Color(0xFFFB7185),
    Color(0xFFFFFBEB)
)
private val SUN_SUNDROP_FX_PETAL_COLS = arrayOf(
    Color(0xFFFDE047),
    Color(0xFFF97316),
    Color(0xFFF9A8D4),
    Color(0xFFFFFBEB)
)
private val SUN_HAIR_COLORS = listOf(Color(0xFFFFF9C4), Color(0xFFFACC15), Color(0xFFF59E0B))
private val SUN_SKIN_HAND_COLORS = listOf(Color(0xFFFFFBEB), Color(0xFFFFF1E6), Color(0xFFF0C2AA))
private val SUN_SKIN_FACE_COLORS = listOf(Color(0xFFFFF1E6), Color(0xFFFFF1E6), Color(0xFFFCE0CE), Color(0xFFF0C2AA))
private val SUN_IRIS_COLORS = listOf(Color(0xFFB45309), Color(0xFFF59E0B), Color(0xFFFDE68A))
private val SUN_LOTUS_HALO_UNIT_BRUSH = Brush.radialGradient(
    colors = listOf(
        Color(0xFFFFF7AD).copy(alpha = 0.62f),
        Color(0xFFF59E0B).copy(alpha = 0.30f),
        Color.Transparent
    ),
    center = Offset.Zero,
    radius = 1f
)

/**
 * Per-mascot Draw-phase cache for Aurelia storing coat-derived and size-keyed Brushes
 * so 60-120fps animations avoid native Skia shader recreation every frame.
 */
internal class SunLanternBrushCache(val coat: MascotCoatColors) {
    private val gownPrimary = coat.body
    private val gownDeep = coat.shade
    private val lilacLight = if (coat.belly == Color(0xFFFEF3C7)) Color(0xFFFFFBEB) else Color(0xFFF7F0FF)
    private val sunGold = Color(0xFFFBBF24)
    private val sunAmber = Color(0xFFF59E0B)
    private val sunCream = Color(0xFFFFFBEB)
    private val roseStripe = if (coat.accent != sunGold && coat.accent != Color(0xFFFDE047)) {
        Color(0xFFF9A8D4)
    } else {
        coat.accent
    }
    private val wrapLight = if (coat.belly == Color(0xFFF3E8FF)) Color(0xFFFFEDD5) else lilacLight
    private val petalTrim = if (roseStripe == sunGold) Color(0xFFFB7185) else roseStripe
    private val hairHighlight = Color(0xFFFFF9C4)

    private var cachedW = -1f
    private var cachedH = -1f

    lateinit var groundBrush: Brush
    lateinit var auraBrush: Brush
    lateinit var backHairCrownBrush: Brush
    lateinit var backHairFallBrush: Brush
    lateinit var hairSheenBrush: Brush
    lateinit var shoeBrush: Brush
    lateinit var underSkirtBrush: Brush
    lateinit var outerPetalBrush: Brush
    lateinit var centerPetalBrush: Brush
    lateinit var skirtSheenBrush: Brush
    lateinit var bodiceBrush: Brush
    lateinit var obiBrush: Brush
    lateinit var bellSleeveBrush: Brush
    lateinit var lotusGlowBrush: Brush
    lateinit var handBrush: Brush
    lateinit var faceBrush: Brush
    lateinit var faceCandleBrush: Brush
    lateinit var irisBrush: Brush
    lateinit var bangsBrush: Brush

    fun ensureSize(w: Float, h: Float) {
        if (w == cachedW && h == cachedH) return
        cachedW = w
        cachedH = h

        val safeW = w.coerceAtLeast(1f)
        val safeH = h.coerceAtLeast(1f)
        val headR = safeW * 0.194f
        val headCenterY = safeH * 0.288f
        val headTop = headCenterY - headR
        val shoulderY = headCenterY + headR * 0.90f + safeH * 0.032f
        val waistY = shoulderY + safeH * 0.125f
        val hemY = safeH * 0.875f

        groundBrush = Brush.radialGradient(
            colors = listOf(sunGold.copy(alpha = 0.36f), gownPrimary.copy(alpha = 0.24f), Color.Transparent),
            center = Offset.Zero,
            radius = (safeW * 0.38f).coerceAtLeast(1f)
        )
        auraBrush = Brush.radialGradient(
            colors = listOf(sunGold.copy(alpha = 0.34f), gownPrimary.copy(alpha = 0.18f), Color.Transparent),
            center = Offset.Zero,
            radius = (safeW * 0.48f).coerceAtLeast(1f)
        )
        backHairCrownBrush = Brush.radialGradient(
            colors = SUN_HAIR_COLORS,
            center = Offset(-headR * 0.14f, -headR * 0.18f),
            radius = (headR * 1.38f).coerceAtLeast(1f)
        )
        backHairFallBrush = Brush.verticalGradient(
            colors = SUN_HAIR_COLORS,
            startY = headCenterY,
            endY = hemY - safeH * 0.025f
        )
        hairSheenBrush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, hairHighlight.copy(alpha = 0.28f), Color.Transparent),
            startY = -safeH * 0.08f,
            endY = safeH * 0.08f
        )
        shoeBrush = Brush.verticalGradient(
            colors = listOf(sunGold, sunAmber, gownDeep),
            startY = -safeH * 0.016f,
            endY = safeH * 0.022f
        )
        underSkirtBrush = Brush.verticalGradient(
            colors = listOf(wrapLight, Color(0xFFFEF3C7), petalTrim.copy(alpha = 0.72f)),
            startY = waistY,
            endY = hemY + safeH * 0.04f
        )
        outerPetalBrush = Brush.verticalGradient(
            colors = listOf(gownPrimary, gownPrimary, gownDeep),
            startY = waistY,
            endY = hemY
        )
        centerPetalBrush = Brush.verticalGradient(
            colors = listOf(petalTrim.copy(alpha = 0.92f), gownPrimary, gownDeep.copy(alpha = 0.94f)),
            startY = waistY,
            endY = hemY + safeH * 0.02f
        )
        skirtSheenBrush = Brush.radialGradient(
            colors = listOf(sunCream.copy(alpha = 0.28f), Color.Transparent),
            center = Offset.Zero,
            radius = (safeW * 0.145f).coerceAtLeast(1f)
        )
        bodiceBrush = Brush.verticalGradient(
            colors = listOf(gownPrimary, gownDeep),
            startY = shoulderY,
            endY = waistY + safeH * 0.01f
        )
        val waistHalfW = safeW * 0.075f
        obiBrush = Brush.horizontalGradient(
            colors = listOf(sunAmber, sunGold, Color(0xFFFFF7AD), sunGold, sunAmber),
            startX = safeW * 0.5f - waistHalfW * 1.12f,
            endX = safeW * 0.5f + waistHalfW * 1.12f
        )
        bellSleeveBrush = Brush.verticalGradient(
            colors = listOf(gownPrimary, petalTrim.copy(alpha = 0.86f), wrapLight.copy(alpha = 0.90f)),
            startY = shoulderY,
            endY = shoulderY + safeH * 0.116f
        )
        lotusGlowBrush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFBEB).copy(alpha = 0.65f),
                sunGold.copy(alpha = 0.38f),
                sunAmber.copy(alpha = 0.15f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = (safeW * 0.165f).coerceAtLeast(1f)
        )
        handBrush = Brush.radialGradient(
            colors = SUN_SKIN_HAND_COLORS,
            center = Offset(0f, -safeH * 0.005f),
            radius = (safeW * 0.035f).coerceAtLeast(1f)
        )
        faceBrush = Brush.radialGradient(
            colors = SUN_SKIN_FACE_COLORS,
            center = Offset(safeW * 0.5f, headCenterY - headR * 0.06f),
            radius = (headR * 1.12f).coerceAtLeast(1f)
        )
        faceCandleBrush = Brush.radialGradient(
            colors = listOf(sunGold.copy(alpha = 0.22f), Color.Transparent),
            center = Offset.Zero,
            radius = (headR * 0.85f).coerceAtLeast(1f)
        )
        val eyeR = safeW * 0.046f
        irisBrush = Brush.verticalGradient(
            colors = SUN_IRIS_COLORS,
            startY = -eyeR * 0.88f,
            endY = eyeR * 0.88f
        )
        bangsBrush = Brush.verticalGradient(
            colors = SUN_HAIR_COLORS,
            startY = headTop - headR * 0.25f,
            endY = headCenterY + headR * 0.16f
        )
    }
}

internal fun DrawScope.drawSunLanternMascot(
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
    activeTrickIndex: Int = -1,
    burstProgress: Float = 1f,
    w: Float,
    h: Float,
    sunCache: SunLanternBrushCache? = null
) {
    val cache = sunCache?.also { it.ensureSize(w, h) }
    val isHappy = mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER
    val isFever = mood == PipMood.FEVER
    val trickMod = if (activeTrickIndex >= 0) activeTrickIndex % 8 else -1
    val trickPulse = if (trickMod >= 0 && burstProgress < 0.99f) {
        sin(burstProgress * PI).toFloat().coerceIn(0f, 1f)
    } else 0f

    // Aurelia gown and hair palette (responds to Studio Coat swaps)
    val gownPrimary = coat.body
    val gownDeep = coat.shade
    val lilacInset = if (coat.belly == Color(0xFFF3E8FF)) Color(0xFFE9D5FF) else coat.belly
    val lilacLight = if (coat.belly == Color(0xFFFEF3C7)) Color(0xFFFFFBEB) else Color(0xFFF7F0FF)
    val sunGold = Color(0xFFFBBF24)
    val sunAmber = Color(0xFFF59E0B)
    val sunCream = Color(0xFFFFFBEB)
    val roseStripe = if (coat.accent != sunGold && coat.accent != Color(0xFFFDE047)) {
        Color(0xFFF9A8D4)
    } else {
        coat.accent
    }
    val hairHighlight = Color(0xFFFFF9C4)
    val hairBase = Color(0xFFFACC15)
    val hairGolden = Color(0xFFF59E0B)
    val hairDeep = Color(0xFFB45309)
    val skinLight = Color(0xFFFFF1E6)
    val skinMid = Color(0xFFFCE0CE)
    val skinShade = Color(0xFFF0C2AA)
    val contourW = (w * 0.0095f).coerceAtLeast(0.85f)

    val lanternFlicker = 0.90f + 0.07f * sin(fxPhase * 3f) + 0.03f * cos(fxPhase * 5f + 0.7f)
    val twoPi = (2.0 * PI).toFloat()

    // Dreamy Figure-8 Lantern Waltz motion (distinct from Freya's vertical levitation!)
    val waltzSpeed = if (isHappy || isTrickExcited) 1.30f else 1.0f
    val waltzX = sin(fxPhase * waltzSpeed) * w * 0.020f
    val waltzY = cos(fxPhase * 2f * waltzSpeed) * h * 0.009f - (breath - 0.5f) * h * 0.010f
    val bodyWaltzDeg = sin(fxPhase * waltzSpeed) * 2.4f + tiltDeg * 0.65f

    val cx = w * 0.5f + waltzX + shiftX * w * 0.65f
    val dy = waltzY - jumpVal * h * 0.080f
    val squashX = (1f + (breath - 0.5f) * 0.012f) * scaleX
    val squashY = (1f - (breath - 0.5f) * 0.012f) * scaleY

    // Ground water-ripple reflection and sun-crest backdrop
    val shScale = (1f - jumpVal * 0.18f).coerceIn(0.55f, 1f)
    val groundY = h * 0.915f
    if (cache != null) {
        translate(left = cx, top = groundY) {
            drawOval(
                brush = cache.groundBrush,
                topLeft = Offset(-w * 0.36f * shScale, -h * 0.042f * shScale),
                size = Size(w * 0.72f * shScale, h * 0.084f * shScale),
                alpha = lanternFlicker.coerceIn(0f, 1f)
            )
        }
    } else {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    sunGold.copy(alpha = 0.36f * lanternFlicker),
                    gownPrimary.copy(alpha = 0.24f),
                    Color.Transparent
                ),
                center = Offset(cx, groundY),
                radius = w * 0.38f * shScale
            ),
            topLeft = Offset(cx - w * 0.36f * shScale, groundY - h * 0.042f * shScale),
            size = Size(w * 0.72f * shScale, h * 0.084f * shScale)
        )
    }
    val lagoonSplashBoost = if (trickMod == 1) trickPulse * 0.35f else 0f
    drawOval(
        color = sunGold.copy(alpha = (0.34f + extraPose * 0.22f + lagoonSplashBoost) * lanternFlicker),
        topLeft = Offset(cx - w * (0.25f + lagoonSplashBoost * 0.14f) * shScale, groundY - h * 0.022f * shScale),
        size = Size(w * (0.50f + lagoonSplashBoost * 0.28f) * shScale, h * 0.044f * shScale),
        style = Stroke(width = (w * 0.007f).coerceAtLeast(0.75f))
    )
    if (trickMod == 1 && trickPulse > 0.05f) {
        val outerRipple = w * (0.30f + burstProgress * 0.16f)
        drawOval(
            color = Color(0xFFE9D5FF).copy(alpha = trickPulse * 0.55f),
            topLeft = Offset(cx - outerRipple, groundY - h * 0.030f),
            size = Size(outerRipple * 2f, h * 0.060f),
            style = Stroke(width = (w * 0.0085f).coerceAtLeast(0.85f))
        )
    }

    // Warm translucent golden lantern aura & Corona Sun-Crest halo behind her silhouette
    val poseEnergy = abs(extraPose).coerceIn(0f, 1f).coerceAtLeast(trickPulse * 0.85f)
    val crestBoost = if (trickMod == 6 || trickMod == 7) trickPulse else 0f
    val auraCenter = Offset(cx, h * 0.46f + dy)
    val auraR = w * (0.45f + poseEnergy * 0.07f + crestBoost * 0.08f)
    if (cache != null) {
        val auraAlpha = ((0.72f + poseEnergy * 0.18f + crestBoost * 0.18f) * lanternFlicker).coerceIn(0f, 1f)
        translate(left = auraCenter.x, top = auraCenter.y) {
            drawCircle(
                brush = cache.auraBrush,
                radius = auraR,
                center = Offset.Zero,
                alpha = auraAlpha
            )
        }
    } else {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    sunGold.copy(alpha = (0.24f + poseEnergy * 0.18f + crestBoost * 0.20f) * lanternFlicker),
                    gownPrimary.copy(alpha = 0.15f + crestBoost * 0.10f),
                    Color.Transparent
                ),
                center = auraCenter,
                radius = auraR
            ),
            radius = auraR,
            center = auraCenter
        )
    }
    drawSunCrestMandala(
        center = Offset(cx, h * 0.42f + dy),
        radius = w * (0.33f + extraPose * 0.05f + crestBoost * 0.12f),
        rotationDeg = (fxPhase * 16f + crestBoost * 45f) % 360f,
        color = sunGold.copy(alpha = (0.16f + extraPose * 0.26f + crestBoost * 0.36f).coerceIn(0.14f, 0.72f)),
        strokeWidth = (w * (0.0085f + crestBoost * 0.004f)).coerceAtLeast(0.75f)
    )

    // Distant glowing bokeh solar butterflies fluttering softly upward in the background
    for (i in 0 until 4) {
        val p = ((fxPhase / twoPi) + i * 0.25f + 0.08f) % 1f
        val lx = w * (0.12f + i * 0.25f) + sin(fxPhase * 1.4f + i * 1.6f) * w * 0.036f
        val ly = h * (0.84f - p * 0.68f) + cos(fxPhase * 2.1f + i) * h * 0.012f
        val fade = sin(p * PI).toFloat().coerceIn(0f, 1f)
        val flap = 0.26f + 0.74f * abs(sin(fxPhase * 4.8f + i * 1.3f))
        drawSolarButterfly(
            center = Offset(lx, ly),
            sizeUnit = w * (0.044f + (i % 2) * 0.010f),
            wingFlap = flap,
            headingDeg = -18f + cos(fxPhase * 1.4f + i * 1.6f) * 24f,
            primaryColor = if (i % 2 == 0) sunGold else Color(0xFFFB7185),
            accentColor = sunCream,
            alpha = fade * 0.68f,
            softBokeh = true
        )
    }

    rotate(degrees = bodyWaltzDeg, pivot = Offset(cx, h * 0.56f + dy)) {
        // Storybook princess proportions harmonized with Freya's gentle silhouette
        val headR = w * 0.194f * ((squashX + squashY) * 0.5f)
        val headCenterY = h * 0.288f + dy
        val headTop = headCenterY - headR
        val neckBaseY = headCenterY + headR * 0.90f
        val shoulderY = neckBaseY + h * 0.032f
        val waistY = shoulderY + h * 0.125f * squashY
        val hemY = h * 0.875f + dy * 0.65f

        val flowerPalette = SUN_FLOWER_PALETTE

        // Back hair crown and silhouette behind the gown
        if (cache != null) {
            translate(left = cx, top = headCenterY - headR * 0.04f) {
                drawCircle(
                    brush = cache.backHairCrownBrush,
                    radius = headR * 1.18f,
                    center = Offset.Zero
                )
            }
        } else {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = SUN_HAIR_COLORS,
                    center = Offset(cx - headR * 0.14f, headCenterY - headR * 0.22f),
                    radius = headR * 1.38f
                ),
                radius = headR * 1.18f,
                center = Offset(cx, headCenterY - headR * 0.04f)
            )
        }
        drawCircle(
            color = hairDeep.copy(alpha = 0.42f),
            radius = headR * 1.18f,
            center = Offset(cx, headCenterY - headR * 0.04f),
            style = Stroke(width = contourW * 0.85f)
        )

        // Flowing golden hair waves behind both shoulders and down along the skirt
        val pirouetteFan = if (trickMod == 4) trickPulse * w * 0.068f else 0f
        val hairWaveA = sin(fxPhase * 1.35f) * w * (0.022f + poseEnergy * 0.025f)
        val hairWaveB = cos(fxPhase * 1.65f + 0.8f) * w * (0.018f + poseEnergy * 0.020f)
        val maneSpread = w * (0.315f + poseEnergy * 0.030f) + pirouetteFan
        val maneBottomY = hemY - h * 0.055f
        val backHairPath = sunScratchPathA.apply {
            rewind()
            moveTo(cx - headR * 1.04f, headCenterY + headR * 0.02f)
            cubicTo(
                cx - maneSpread * 0.92f, shoulderY + h * 0.02f,
                cx - maneSpread * 1.06f + hairWaveA, waistY + h * 0.10f,
                cx - maneSpread * 0.94f + hairWaveB, maneBottomY
            )
            quadraticTo(
                cx - maneSpread * 0.56f + hairWaveA * 0.5f, maneBottomY + h * 0.032f,
                cx - w * 0.04f, maneBottomY - h * 0.02f
            )
            lineTo(cx + w * 0.04f, maneBottomY - h * 0.02f)
            quadraticTo(
                cx + maneSpread * 0.56f - hairWaveB * 0.5f, maneBottomY + h * 0.032f,
                cx + maneSpread * 0.94f - hairWaveA, maneBottomY
            )
            cubicTo(
                cx + maneSpread * 1.06f - hairWaveB, waistY + h * 0.10f,
                cx + maneSpread * 0.92f, shoulderY + h * 0.02f,
                cx + headR * 1.04f, headCenterY + headR * 0.02f
            )
            close()
        }
        drawPath(
            path = backHairPath,
            brush = cache?.backHairFallBrush ?: Brush.verticalGradient(
                colors = SUN_HAIR_COLORS,
                startY = headCenterY,
                endY = maneBottomY + h * 0.03f
            )
        )
        // Subtle idle traveling Sundrop sheen band flowing through her long golden waterfall hair
        val idleHairSheenY = shoulderY + (maneBottomY - shoulderY) * ((0.5f + 0.5f * sin(fxPhase * 0.95f)))
        if (cache != null) {
            translate(left = cx, top = idleHairSheenY) {
                drawOval(
                    brush = cache.hairSheenBrush,
                    topLeft = Offset(-maneSpread * 0.92f, -h * 0.08f),
                    size = Size(maneSpread * 1.84f, h * 0.16f)
                )
            }
        } else {
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, hairHighlight.copy(alpha = 0.28f), Color.Transparent),
                    startY = idleHairSheenY - h * 0.08f,
                    endY = idleHairSheenY + h * 0.08f
                ),
                topLeft = Offset(cx - maneSpread * 0.92f, idleHairSheenY - h * 0.08f),
                size = Size(maneSpread * 1.84f, h * 0.16f)
            )
        }
        drawPath(
            path = backHairPath,
            color = hairDeep.copy(alpha = 0.44f),
            style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round)
        )
        // Silky sunlit golden strand highlights sweeping down both outer cascades
        for (dir in SUN_DIRS) {
            val strandWave = if (dir < 0f) hairWaveB else -hairWaveA
            val strandPath = sunScratchPathB.apply {
                rewind()
                moveTo(cx + dir * headR * 0.90f, headCenterY + headR * 0.28f)
                cubicTo(
                    cx + dir * maneSpread * 0.84f, shoulderY + h * 0.08f,
                    cx + dir * maneSpread * 0.96f + strandWave * 0.6f, waistY + h * 0.12f,
                    cx + dir * maneSpread * 0.82f + strandWave, maneBottomY - h * 0.02f
                )
            }
            drawPath(
                path = strandPath,
                color = hairHighlight.copy(alpha = 0.72f),
                style = Stroke(width = (w * 0.015f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
            )
        }

        // Gilded sun-petal slippers peeking underneath the blooming lotus hem
        val shoeY = hemY + h * 0.020f
        for (dir in SUN_DIRS) {
            val sx = cx + dir * w * 0.038f
            if (cache != null) {
                translate(left = sx, top = shoeY) {
                    drawOval(
                        brush = cache.shoeBrush,
                        topLeft = Offset(-w * 0.030f, -h * 0.015f),
                        size = Size(w * 0.060f, h * 0.036f)
                    )
                }
            } else {
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(sunGold, sunAmber, gownDeep),
                        startY = shoeY - h * 0.016f,
                        endY = shoeY + h * 0.022f
                    ),
                    topLeft = Offset(sx - w * 0.030f, shoeY - h * 0.015f),
                    size = Size(w * 0.060f, h * 0.036f)
                )
            }
            drawOval(
                color = gownDeep.copy(alpha = 0.85f),
                topLeft = Offset(sx - w * 0.030f, shoeY - h * 0.015f),
                size = Size(w * 0.060f, h * 0.036f),
                style = Stroke(width = contourW * 0.85f)
            )
            drawCircle(sunCream, w * 0.0085f, Offset(sx, shoeY + h * 0.002f))
        }

        // Solstice Blossom Festival Wrap-Gown: layered blooming lotus-petal skirt, crossover bodice & sunburst obi sash
        val skirtSway = -shiftX * w * 0.14f + sin(fxPhase * 1.3f) * w * (0.014f + poseEnergy * 0.014f)
        val pirouetteSkirtBoost = if (trickMod == 4) trickPulse * 0.062f else 0f
        val skirtW = w * (0.285f + poseEnergy * 0.016f + pirouetteSkirtBoost) * squashX
        val waistHalfW = w * 0.075f * squashX
        val shoulderHalfW = w * 0.100f * squashX
        val wrapLight = if (coat.belly == Color(0xFFF3E8FF)) Color(0xFFFFEDD5) else lilacLight
        val petalTrim = if (roseStripe == sunGold) Color(0xFFFB7185) else roseStripe

        // Warm sunlit cream scalloped underskirt base
        val underSkirtPath = sunScratchPathA.apply {
            rewind()
            moveTo(cx - waistHalfW * 0.96f, waistY)
            lineTo(cx + waistHalfW * 0.96f, waistY)
            cubicTo(
                cx + skirtW * 0.62f, waistY + (hemY - waistY) * 0.34f,
                cx + skirtW * 0.96f + skirtSway, hemY - h * 0.04f,
                cx + skirtW * 0.98f + skirtSway, hemY + h * 0.006f
            )
            quadraticTo(cx + skirtSway, hemY + h * 0.040f, cx - skirtW * 0.98f + skirtSway, hemY + h * 0.006f)
            cubicTo(
                cx - skirtW * 0.96f + skirtSway, hemY - h * 0.04f,
                cx - skirtW * 0.62f, waistY + (hemY - waistY) * 0.34f,
                cx - waistHalfW * 0.96f, waistY
            )
            close()
        }
        drawPath(
            path = underSkirtPath,
            brush = cache?.underSkirtBrush ?: Brush.verticalGradient(
                colors = listOf(wrapLight, Color(0xFFFEF3C7), petalTrim.copy(alpha = 0.72f)),
                startY = waistY,
                endY = hemY + h * 0.04f
            )
        )
        drawPath(
            path = underSkirtPath,
            color = gownDeep.copy(alpha = 0.65f),
            style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round)
        )

        // Outer left & right sweeping lotus-petal overskirt drapes
        for (dir in SUN_DIRS) {
            val petalPath = sunScratchPathB.apply {
                rewind()
                moveTo(cx + dir * waistHalfW * 0.15f, waistY + h * 0.008f)
                lineTo(cx + dir * waistHalfW, waistY)
                cubicTo(
                    cx + dir * skirtW * 0.74f, waistY + (hemY - waistY) * 0.28f,
                    cx + dir * skirtW * 1.06f + skirtSway, hemY - h * 0.07f,
                    cx + dir * skirtW * 0.92f + skirtSway, hemY - h * 0.012f
                )
                quadraticTo(
                    cx + dir * skirtW * 0.44f + skirtSway, hemY + h * 0.022f,
                    cx + dir * skirtW * 0.12f + skirtSway, hemY - h * 0.042f
                )
                cubicTo(
                    cx + dir * skirtW * 0.18f + skirtSway * 0.5f, waistY + (hemY - waistY) * 0.52f,
                    cx + dir * waistHalfW * 0.25f, waistY + (hemY - waistY) * 0.20f,
                    cx + dir * waistHalfW * 0.15f, waistY + h * 0.008f
                )
                close()
            }
            drawPath(
                path = petalPath,
                brush = cache?.outerPetalBrush ?: Brush.verticalGradient(
                    colors = listOf(gownPrimary, gownPrimary, gownDeep),
                    startY = waistY,
                    endY = hemY
                )
            )
            // Radiant golden lotus-petal edge piping
            drawPath(
                path = petalPath,
                color = sunGold.copy(alpha = 0.88f),
                style = Stroke(width = (w * 0.010f).coerceAtLeast(0.85f), join = StrokeJoin.Round)
            )
            // Delicate golden botanical dewdrop filigree curving down each side petal
            for (step in 1..4) {
                val st = step / 5f
                val fx = cx + dir * (waistHalfW * 0.55f + st * skirtW * 0.46f) + skirtSway * st
                val fy = waistY + (hemY - waistY) * (0.18f + st * 0.62f)
                drawCircle(sunGold.copy(alpha = 0.78f), w * 0.0075f, Offset(fx, fy))
            }
        }

        // Center blooming petal-cut front apron drape with radiant sunlit sheen
        val centerPetalPath = sunScratchPathC.apply {
            rewind()
            moveTo(cx - waistHalfW * 0.62f, waistY + h * 0.010f)
            lineTo(cx + waistHalfW * 0.62f, waistY + h * 0.010f)
            cubicTo(
                cx + skirtW * 0.42f, waistY + (hemY - waistY) * 0.38f,
                cx + skirtW * 0.46f + skirtSway, hemY - h * 0.06f,
                cx + skirtSway, hemY + h * 0.016f
            )
            cubicTo(
                cx - skirtW * 0.46f + skirtSway, hemY - h * 0.06f,
                cx - skirtW * 0.42f, waistY + (hemY - waistY) * 0.38f,
                cx - waistHalfW * 0.62f, waistY + h * 0.010f
            )
            close()
        }
        drawPath(
            path = centerPetalPath,
            brush = cache?.centerPetalBrush ?: Brush.verticalGradient(
                colors = listOf(petalTrim.copy(alpha = 0.92f), gownPrimary, gownDeep.copy(alpha = 0.94f)),
                startY = waistY,
                endY = hemY + h * 0.02f
            )
        )
        drawPath(
            path = centerPetalPath,
            color = sunGold.copy(alpha = 0.92f),
            style = Stroke(width = (w * 0.011f).coerceAtLeast(0.95f), join = StrokeJoin.Round)
        )

        // Traveling golden silk shimmer sweeping smoothly across her festival petals
        val sheenProgress = (0.5f + 0.5f * sin(fxPhase * 0.85f))
        val sheenCenterX = cx - skirtW * 0.44f + sheenProgress * skirtW * 0.88f + skirtSway
        val sheenY = waistY + (hemY - waistY) * (0.28f + sheenProgress * 0.42f)
        if (cache != null) {
            translate(left = sheenCenterX, top = sheenY) {
                drawOval(
                    brush = cache.skirtSheenBrush,
                    topLeft = Offset(-skirtW * 0.38f, -(hemY - waistY) * 0.20f),
                    size = Size(skirtW * 0.76f, (hemY - waistY) * 0.40f)
                )
            }
        } else {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(sunCream.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(sheenCenterX, sheenY),
                    radius = skirtW * 0.48f
                ),
                topLeft = Offset(sheenCenterX - skirtW * 0.38f, sheenY - (hemY - waistY) * 0.20f),
                size = Size(skirtW * 0.76f, (hemY - waistY) * 0.40f)
            )
        }

        // Embroidered golden sun-lotus emblem blooming near the center apron tip
        drawBloomingSunLotus(
            center = Offset(cx + skirtSway, hemY - h * 0.062f),
            radius = w * 0.032f,
            bloomOpen = 0.88f,
            rotationDeg = 0f,
            alpha = 0.86f,
            flicker = lanternFlicker
        )

        // Neck & sculpted crossover festival wrap bodice
        drawLine(
            color = skinShade,
            start = Offset(cx, neckBaseY - h * 0.042f),
            end = Offset(cx, shoulderY + h * 0.020f),
            strokeWidth = w * 0.056f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = skinLight,
            start = Offset(cx, neckBaseY - h * 0.042f),
            end = Offset(cx, shoulderY + h * 0.018f),
            strokeWidth = w * 0.046f,
            cap = StrokeCap.Round
        )
        val bodicePath = sunScratchPathA.apply {
            rewind()
            moveTo(cx - shoulderHalfW, shoulderY)
            lineTo(cx + shoulderHalfW, shoulderY)
            lineTo(cx + waistHalfW, waistY + h * 0.008f)
            lineTo(cx - waistHalfW, waistY + h * 0.008f)
            close()
        }
        drawPath(
            path = bodicePath,
            brush = cache?.bodiceBrush ?: Brush.verticalGradient(
                colors = listOf(gownPrimary, gownDeep),
                startY = shoulderY,
                endY = waistY + h * 0.01f
            )
        )
        // Soft sunlit V-neck collarbone skin cutout
        val vNeckPath = sunScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.056f * squashX, shoulderY)
            lineTo(cx + w * 0.056f * squashX, shoulderY)
            lineTo(cx, shoulderY + h * 0.042f)
            close()
        }
        drawPath(vNeckPath, skinMid)

        // Diagonal crossover wrap lapels edged in lustrous gold & coral silk
        val leftLapel = sunScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.064f * squashX, shoulderY)
            lineTo(cx + waistHalfW * 0.42f, waistY - h * 0.006f)
        }
        val rightLapel = sunScratchPathC.apply {
            rewind()
            moveTo(cx + w * 0.064f * squashX, shoulderY)
            lineTo(cx - waistHalfW * 0.42f, waistY - h * 0.006f)
        }
        drawPath(leftLapel, wrapLight.copy(alpha = 0.90f), style = Stroke((w * 0.018f).coerceAtLeast(1.3f), cap = StrokeCap.Round))
        drawPath(rightLapel, sunGold, style = Stroke((w * 0.014f).coerceAtLeast(1.1f), cap = StrokeCap.Round))
        drawPath(leftLapel, sunGold, style = Stroke((w * 0.009f).coerceAtLeast(0.8f), cap = StrokeCap.Round))
        drawPath(
            path = bodicePath,
            color = gownDeep.copy(alpha = 0.80f),
            style = Stroke(width = contourW * 0.9f, join = StrokeJoin.Round)
        )

        // Wide embroidered Golden Sunburst Obi Sash with fluttering festival ribbon tails on her left hip!
        val obiTopY = waistY - h * 0.018f
        val obiBotY = waistY + h * 0.022f
        val obiPath = sunScratchPathB.apply {
            rewind()
            moveTo(cx - waistHalfW * 1.08f, obiTopY)
            quadraticTo(cx, obiTopY + h * 0.008f, cx + waistHalfW * 1.08f, obiTopY)
            lineTo(cx + waistHalfW * 1.12f, obiBotY)
            quadraticTo(cx, obiBotY + h * 0.012f, cx - waistHalfW * 1.12f, obiBotY)
            close()
        }
        drawPath(
            path = obiPath,
            brush = cache?.obiBrush ?: Brush.horizontalGradient(
                colors = listOf(sunAmber, sunGold, Color(0xFFFFF7AD), sunGold, sunAmber),
                startX = cx - waistHalfW * 1.12f,
                endX = cx + waistHalfW * 1.12f
            )
        )
        drawPath(obiPath, Color(0xFFB45309).copy(alpha = 0.72f), style = Stroke(contourW * 0.8f, join = StrokeJoin.Round))
        // Glowing central blossom clasp on the obi sash
        drawMiniWildflower(
            center = Offset(cx, waistY + h * 0.004f),
            radius = w * 0.018f,
            petalColor = petalTrim,
            centerColor = sunCream
        )
        // Two fluttering golden-coral sash ribbons cascading gently along her left hip!
        val ribbonWave = sin(fxPhase * 1.75f) * w * (0.018f + poseEnergy * 0.020f)
        for (rIdx in 0..1) {
            val rX0 = cx - waistHalfW * (0.82f - rIdx * 0.24f)
            val rY0 = obiBotY - h * 0.004f
            val rLen = h * (0.18f - rIdx * 0.04f)
            val ribbonPath = sunScratchPathC.apply {
                rewind()
                moveTo(rX0, rY0)
                cubicTo(
                    rX0 - w * 0.045f + ribbonWave * 0.5f, rY0 + rLen * 0.35f,
                    rX0 - w * 0.070f + skirtSway * 0.6f + ribbonWave, rY0 + rLen * 0.72f,
                    rX0 - w * 0.042f + skirtSway * 0.8f + ribbonWave * 1.25f, rY0 + rLen
                )
            }
            drawPath(
                path = ribbonPath,
                color = if (rIdx == 0) sunGold.copy(alpha = 0.92f) else petalTrim.copy(alpha = 0.90f),
                style = Stroke(width = (w * (0.020f - rIdx * 0.004f)).coerceAtLeast(1.4f), cap = StrokeCap.Round)
            )
        }

        // Flowing Draped Petal Bell-Sleeves (zero puff sleeves, zero stripes!)
        val sleeveFlutter = sin(fxPhase * 1.6f) * w * 0.012f
        for (dir in SUN_DIRS) {
            val shX = cx + dir * shoulderHalfW * 0.96f
            val bellPath = sunScratchPathB.apply {
                rewind()
                moveTo(shX, shoulderY)
                cubicTo(
                    shX + dir * w * 0.068f, shoulderY + h * 0.018f,
                    shX + dir * w * 0.095f + dir * sleeveFlutter, shoulderY + h * 0.072f,
                    shX + dir * w * 0.066f + dir * sleeveFlutter, shoulderY + h * 0.112f
                )
                quadraticTo(
                    shX + dir * w * 0.028f, shoulderY + h * 0.116f,
                    shX + dir * w * 0.006f, shoulderY + h * 0.080f
                )
                close()
            }
            drawPath(
                path = bellPath,
                brush = cache?.bellSleeveBrush ?: Brush.verticalGradient(
                    colors = listOf(gownPrimary, petalTrim.copy(alpha = 0.86f), wrapLight.copy(alpha = 0.90f)),
                    startY = shoulderY,
                    endY = shoulderY + h * 0.116f
                )
            )
            drawPath(
                path = bellPath,
                color = sunGold.copy(alpha = 0.85f),
                style = Stroke(width = contourW * 0.88f, join = StrokeJoin.Round)
            )
        }

        // Tiny Crowned Golden Sunfinch perched sweetly on her right shoulder!
        run {
            val finchHop = if (trickMod == 3) trickPulse * h * 0.040f else 0f
            val finchBounce = sin(fxPhase * 2.4f) * h * 0.005f - jumpVal * h * 0.015f - poseEnergy * h * 0.008f - finchHop
            val finchPivot = Offset(
                cx + shoulderHalfW + w * 0.028f,
                shoulderY + h * 0.004f + finchBounce
            )
            val finchUnit = w * 0.036f
            val finchTilt = -6f + sin(fxPhase * 2.6f) * 6f + (if (trickMod == 3) sin(burstProgress * 4f * PI).toFloat() * 14f else 0f)
            val wingLift = if (trickMod == 3 || isHappy) abs(sin(fxPhase * 7.5f)) * finchUnit * 0.34f else sin(fxPhase * 2.5f) * finchUnit * 0.06f
            rotate(degrees = finchTilt, pivot = finchPivot) {
                // Perky fan tail feathers
                val tailPath = sunScratchPathA.apply {
                    rewind()
                    moveTo(finchPivot.x + finchUnit * 0.38f, finchPivot.y - finchUnit * 0.02f)
                    lineTo(finchPivot.x + finchUnit * 1.04f, finchPivot.y - finchUnit * 0.42f)
                    lineTo(finchPivot.x + finchUnit * 0.94f, finchPivot.y + finchUnit * 0.10f)
                    lineTo(finchPivot.x + finchUnit * 0.38f, finchPivot.y + finchUnit * 0.14f)
                    close()
                }
                drawPath(tailPath, Color(0xFFEA580C))
                // Plump golden sunfinch body & cream breast
                drawOval(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(finchPivot.x - finchUnit * 0.54f, finchPivot.y - finchUnit * 0.38f),
                    size = Size(finchUnit * 1.08f, finchUnit * 0.74f)
                )
                drawOval(
                    color = Color(0xFFFEF3C7).copy(alpha = 0.90f),
                    topLeft = Offset(finchPivot.x - finchUnit * 0.42f, finchPivot.y - finchUnit * 0.04f),
                    size = Size(finchUnit * 0.64f, finchUnit * 0.34f)
                )
                // Fluttering coral-amber wing
                drawOval(
                    color = Color(0xFFEA580C).copy(alpha = 0.92f),
                    topLeft = Offset(finchPivot.x - finchUnit * 0.08f, finchPivot.y - finchUnit * 0.24f - wingLift),
                    size = Size(finchUnit * 0.58f, finchUnit * 0.34f)
                )
                // Head facing inward toward Aurelia, coral beak, twinkling eye & tiny 3-point crown
                val headOff = Offset(finchPivot.x - finchUnit * 0.46f, finchPivot.y - finchUnit * 0.24f)
                drawCircle(Color(0xFFFBBF24), finchUnit * 0.38f, headOff)
                val beakPath = sunScratchPathB.apply {
                    rewind()
                    moveTo(headOff.x - finchUnit * 0.32f, headOff.y - finchUnit * 0.08f)
                    lineTo(headOff.x - finchUnit * 0.64f, headOff.y + finchUnit * 0.04f)
                    lineTo(headOff.x - finchUnit * 0.32f, headOff.y + finchUnit * 0.12f)
                    close()
                }
                drawPath(beakPath, Color(0xFFF43F5E))
                if (isBlinking) {
                    drawLine(
                        color = Color(0xFF1F2937),
                        start = Offset(headOff.x - finchUnit * 0.22f, headOff.y - finchUnit * 0.04f),
                        end = Offset(headOff.x - finchUnit * 0.02f, headOff.y - finchUnit * 0.04f),
                        strokeWidth = (finchUnit * 0.11f).coerceAtLeast(1f),
                        cap = StrokeCap.Round
                    )
                } else {
                    drawCircle(Color(0xFF1F2937), finchUnit * 0.13f, Offset(headOff.x - finchUnit * 0.12f, headOff.y - finchUnit * 0.04f))
                    drawCircle(Color.White, finchUnit * 0.05f, Offset(headOff.x - finchUnit * 0.16f, headOff.y - finchUnit * 0.08f))
                }
                val crY = headOff.y - finchUnit * 0.34f
                val miniCrown = sunScratchPathC.apply {
                    rewind()
                    moveTo(headOff.x - finchUnit * 0.22f, crY)
                    lineTo(headOff.x - finchUnit * 0.24f, crY - finchUnit * 0.22f)
                    lineTo(headOff.x - finchUnit * 0.08f, crY - finchUnit * 0.08f)
                    lineTo(headOff.x, crY - finchUnit * 0.28f)
                    lineTo(headOff.x + finchUnit * 0.08f, crY - finchUnit * 0.08f)
                    lineTo(headOff.x + finchUnit * 0.24f, crY - finchUnit * 0.22f)
                    lineTo(headOff.x + finchUnit * 0.22f, crY)
                    close()
                }
                drawPath(miniCrown, Color(0xFFFDE047))
                // Sparkling song chirp motes on Trick 3
                if (trickMod == 3 && trickPulse > 0.15f) {
                    drawStarSpark(
                        center = Offset(headOff.x - finchUnit * 0.85f, headOff.y - finchUnit * 0.45f * trickPulse),
                        r = finchUnit * 0.32f * trickPulse,
                        color = Color(0xFFFFFBEB)
                    )
                }
            }
        }

        // Hands gracefully cupping her glowing Blooming Golden Sun-Lotus flower!
        val extraLotusLift = when (trickMod) {
            0 -> trickPulse * h * 0.048f
            7 -> trickPulse * h * 0.030f
            else -> 0f
        }
        val lotusLift = sin(fxPhase * 1.4f) * h * 0.013f +
            (if (isHappy || isTrickExcited) h * 0.022f else 0f) +
            poseEnergy * h * 0.030f +
            extraLotusLift
        val lotusSwingX = sin(fxPhase * 1.05f) * w * 0.010f + extraPose * w * 0.020f
        val lotusCenter = Offset(cx + w * 0.018f + lotusSwingX, shoulderY + h * 0.110f - lotusLift)
        val lotusRadius = w * (0.094f + poseEnergy * 0.018f + (if (trickMod == 0 || trickMod == 7) trickPulse * 0.020f else 0f))

        // Forearms angling gracefully from her draped bell-sleeves with golden wristlets
        val handRaiseY = if (trickMod == 0) -trickPulse * h * 0.018f else 0f
        val leftElbow = Offset(cx - shoulderHalfW - w * 0.028f, shoulderY + h * 0.078f)
        val rightElbow = Offset(cx + shoulderHalfW + w * 0.028f, shoulderY + h * 0.078f)
        val leftWrist = Offset(lotusCenter.x - lotusRadius * 0.56f, lotusCenter.y + lotusRadius * 0.44f + handRaiseY)
        val rightWrist = Offset(lotusCenter.x + lotusRadius * 0.56f, lotusCenter.y + lotusRadius * 0.44f + handRaiseY)

        for (armIdx in 0..1) {
            val elbow = if (armIdx == 0) leftElbow else rightElbow
            val wrist = if (armIdx == 0) leftWrist else rightWrist
            drawLine(
                color = skinLight,
                start = elbow,
                end = wrist,
                strokeWidth = w * 0.031f,
                cap = StrokeCap.Round
            )
            // Delicate golden festival wristlet bangle
            drawCircle(sunGold, w * 0.019f, wrist)
            drawCircle(sunCream.copy(alpha = 0.80f), w * 0.010f, wrist)
        }

        // Swirling Golden Sun-Ribbon & Petal Streamer flourish on Trick 2 or Trick 5!
        if ((trickMod == 2 || trickMod == 5) && trickPulse > 0.08f) {
            val ribbonArc = sunScratchPathB.apply {
                rewind()
                moveTo(leftWrist.x - w * 0.06f, leftWrist.y)
                cubicTo(
                    cx - w * 0.24f, lotusCenter.y - h * 0.14f * trickPulse,
                    cx + w * 0.24f, lotusCenter.y - h * 0.18f * trickPulse,
                    rightWrist.x + w * 0.10f, rightWrist.y - h * 0.04f
                )
            }
            drawPath(
                path = ribbonArc,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFFB7185), sunGold, Color(0xFFFFFBEB), sunGold)
                ),
                style = Stroke(width = (w * 0.016f * trickPulse).coerceAtLeast(1.2f), cap = StrokeCap.Round)
            )
            drawMiniWildflower(
                center = Offset(cx + sin(burstProgress * 4f * PI).toFloat() * w * 0.14f, lotusCenter.y - h * 0.12f * trickPulse),
                radius = w * 0.022f * trickPulse,
                petalColor = Color(0xFFFB7185),
                centerColor = sunCream
            )
        }

        // Warm golden solar pollen glow radiating softly from her cupped Sun-Lotus onto her bodice and cheeks
        if (cache != null) {
            translate(left = lotusCenter.x, top = lotusCenter.y) {
                drawCircle(
                    brush = cache.lotusGlowBrush,
                    radius = lotusRadius * 2.05f,
                    center = Offset.Zero,
                    alpha = ((0.92f + trickPulse * 0.12f) * lanternFlicker).coerceIn(0f, 1f)
                )
            }
        } else {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFBEB).copy(alpha = (0.60f + trickPulse * 0.16f) * lanternFlicker),
                        sunGold.copy(alpha = (0.34f + trickPulse * 0.14f) * lanternFlicker),
                        sunAmber.copy(alpha = 0.14f * lanternFlicker),
                        Color.Transparent
                    ),
                    center = lotusCenter,
                    radius = lotusRadius * 2.05f
                ),
                radius = lotusRadius * 2.05f,
                center = lotusCenter
            )
        }

        // Hero Blooming Golden Sun-Lotus Flower pulsing alive above her cupped palms!
        val lotusOpen = (0.76f + 0.16f * sin(fxPhase * 1.8f) + poseEnergy * 0.14f + trickPulse * 0.18f).coerceIn(0.65f, 1.15f)
        drawBloomingSunLotus(
            center = lotusCenter,
            radius = lotusRadius,
            bloomOpen = lotusOpen,
            rotationDeg = sin(fxPhase * 0.9f) * 8f,
            alpha = 1f,
            flicker = lanternFlicker
        )

        // Two vibrant animated flapping Solar Butterflies orbiting near her blooming Sun-Lotus!
        for (bfIdx in 0..1) {
            val orbitA = fxPhase * (1.55f + bfIdx * 0.35f) + bfIdx * PI.toFloat()
            val orbitRx = w * (0.20f + bfIdx * 0.05f + poseEnergy * 0.03f)
            val orbitRy = h * (0.085f + bfIdx * 0.025f)
            val bfPos = Offset(
                lotusCenter.x + cos(orbitA) * orbitRx,
                lotusCenter.y - h * 0.04f + sin(orbitA) * orbitRy
            )
            val wingFlap = 0.22f + 0.78f * abs(sin(fxPhase * 6.2f + bfIdx * 1.9f))
            drawSolarButterfly(
                center = bfPos,
                sizeUnit = w * (0.044f + (if (isHappy || isTrickExcited) 0.008f else 0f)),
                wingFlap = wingFlap,
                headingDeg = (cos(orbitA) * 28f) - 12f,
                primaryColor = if (bfIdx == 0) sunGold else Color(0xFFFB7185),
                accentColor = if (bfIdx == 0) Color(0xFFFFFBEB) else Color(0xFFFDE047),
                alpha = 0.95f,
                softBokeh = false
            )
        }

        // Both delicate hands & fingers cupping beneath the glowing Sun-Lotus bloom
        for (dir in SUN_DIRS) {
            val handCx = lotusCenter.x + dir * lotusRadius * 0.44f
            val handCy = lotusCenter.y + lotusRadius * 0.48f + handRaiseY
            if (cache != null) {
                translate(left = handCx, top = handCy) {
                    drawOval(
                        brush = cache.handBrush,
                        topLeft = Offset(-w * 0.026f, -h * 0.014f),
                        size = Size(w * 0.052f, h * 0.028f)
                    )
                }
            } else {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = SUN_SKIN_HAND_COLORS,
                        center = Offset(handCx - dir * w * 0.006f, handCy - h * 0.005f),
                        radius = w * 0.035f
                    ),
                    topLeft = Offset(handCx - w * 0.026f, handCy - h * 0.014f),
                    size = Size(w * 0.052f, h * 0.028f)
                )
            }
            drawOval(
                color = Color(0xFFD69E88).copy(alpha = 0.78f),
                topLeft = Offset(handCx - w * 0.026f, handCy - h * 0.014f),
                size = Size(w * 0.052f, h * 0.028f),
                style = Stroke(width = contourW * 0.75f)
            )
        }

        // Face, eyes, eyebrows, and mouth
        val headTiltDeg = -sin(fxPhase * 0.9f + 0.5f) * 3.0f + extraPose * 3.5f
        rotate(degrees = headTiltDeg, pivot = Offset(cx, neckBaseY - h * 0.02f)) {
            // Delicate ears peeking gently behind her golden hair
            for (dir in SUN_DIRS) {
                val earX = cx + dir * headR * 0.85f
                val earY = headCenterY + headR * 0.12f
                drawOval(
                    color = skinMid,
                    topLeft = Offset(earX - w * 0.014f, earY - h * 0.020f),
                    size = Size(w * 0.028f, h * 0.040f)
                )
            }

            // Soft, sweet rounded storybook princess face (gentle cheeks & curved chin)
            val facePath = sunScratchPathA.apply {
                rewind()
                val fLeft = cx - headR * 0.86f
                val fRight = cx + headR * 0.86f
                val fTop = headCenterY - headR * 0.84f
                val fBot = headCenterY + headR * 0.94f
                moveTo(cx, fTop)
                cubicTo(cx + headR * 0.60f, fTop, fRight, headCenterY - headR * 0.24f, fRight, headCenterY + headR * 0.20f)
                cubicTo(fRight, fBot - headR * 0.20f, cx + headR * 0.35f, fBot, cx, fBot)
                cubicTo(cx - headR * 0.35f, fBot, fLeft, fBot - headR * 0.20f, fLeft, headCenterY + headR * 0.20f)
                cubicTo(fLeft, headCenterY - headR * 0.24f, cx - headR * 0.60f, fTop, cx, fTop)
                close()
            }
            drawPath(
                path = facePath,
                brush = cache?.faceBrush ?: Brush.radialGradient(
                    colors = SUN_SKIN_FACE_COLORS,
                    center = Offset(cx, headCenterY - headR * 0.06f),
                    radius = headR * 1.12f
                )
            )
            // Subtle warm lantern candlelight bounce softly warming her lower cheeks and chin
            if (cache != null) {
                translate(left = cx, top = headCenterY + headR * 0.72f) {
                    drawOval(
                        brush = cache.faceCandleBrush,
                        topLeft = Offset(-headR * 0.72f, -headR * 0.56f),
                        size = Size(headR * 1.44f, headR * 0.76f),
                        alpha = ((0.74f + trickPulse * 0.26f) * lanternFlicker).coerceIn(0f, 1f)
                    )
                }
            } else {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            sunGold.copy(alpha = (0.16f + trickPulse * 0.12f) * lanternFlicker),
                            Color.Transparent
                        ),
                        center = Offset(cx, headCenterY + headR * 0.72f),
                        radius = headR * 0.85f
                    ),
                    topLeft = Offset(cx - headR * 0.72f, headCenterY + headR * 0.16f),
                    size = Size(headR * 1.44f, headR * 0.76f)
                )
            }
            drawPath(
                path = facePath,
                color = Color(0xFFD8B4A6).copy(alpha = 0.72f),
                style = Stroke(width = contourW * 0.85f)
            )

            // Soft warm rose cheek blush & delicate sunlit freckles (clean nose, no harsh blob!)
            val eyeY = headCenterY + headR * 0.12f
            val eyeX = headR * 0.38f
            val leftEye = Offset(cx - eyeX, eyeY)
            val rightEye = Offset(cx + eyeX, eyeY)
            val blushAlpha = if (isHappy) 0.44f else 0.28f
            drawOval(
                color = Color(0xFFFDA4AF).copy(alpha = blushAlpha),
                topLeft = Offset(leftEye.x - w * 0.064f, eyeY + headR * 0.22f),
                size = Size(w * 0.090f, h * 0.042f)
            )
            drawOval(
                color = Color(0xFFFDA4AF).copy(alpha = blushAlpha),
                topLeft = Offset(rightEye.x - w * 0.026f, eyeY + headR * 0.22f),
                size = Size(w * 0.090f, h * 0.042f)
            )
            val freckleCol = Color(0xFFE08E79).copy(alpha = 0.28f)
            val freckleR = (w * 0.0036f).coerceAtLeast(0.45f)
            for (fxOff in SUN_FRECKLE_OFFSETS) {
                val fyOff = if (abs(fxOff) < 0.02f) 0.20f else 0.27f
                drawCircle(freckleCol, freckleR, Offset(cx + w * fxOff, eyeY + headR * fyOff))
            }

            // Gentle, innocent warm honey eyebrows sloping upward toward the center
            val browCol = Color(0xFF9A6324)
            val browY = eyeY - headR * 0.37f
            val browStroke = (w * 0.011f).coerceAtLeast(0.95f)
            drawLine(
                browCol,
                Offset(leftEye.x - headR * 0.21f, browY + headR * 0.04f),
                Offset(leftEye.x + headR * 0.16f, browY - headR * 0.04f),
                browStroke,
                StrokeCap.Round
            )
            drawLine(
                browCol,
                Offset(rightEye.x - headR * 0.16f, browY - headR * 0.04f),
                Offset(rightEye.x + headR * 0.21f, browY + headR * 0.04f),
                browStroke,
                StrokeCap.Round
            )

            // LUMINOUS, WARM SPRING-EMERALD EYES (Soft cocoa lashes, bright jade iris & mint glow)
            val lashBrown = Color(0xFF4A2511)
            when {
                mood == PipMood.CHEER -> {
                    drawHappyArcEye(leftEye, w * 0.050f, lashBrown)
                    drawHappyArcEye(rightEye, w * 0.050f, lashBrown)
                    drawLine(
                        lashBrown,
                        Offset(leftEye.x - w * 0.050f, eyeY + w * 0.008f),
                        Offset(leftEye.x - w * 0.066f, eyeY - w * 0.008f),
                        browStroke,
                        StrokeCap.Round
                    )
                    drawLine(
                        lashBrown,
                        Offset(rightEye.x + w * 0.050f, eyeY + w * 0.008f),
                        Offset(rightEye.x + w * 0.066f, eyeY - w * 0.008f),
                        browStroke,
                        StrokeCap.Round
                    )
                }
                isBlinking -> {
                    for (eye in listOf(leftEye, rightEye)) {
                        val blinkArc = sunScratchPathB.apply {
                            rewind()
                            moveTo(eye.x - w * 0.048f, eyeY)
                            quadraticTo(eye.x, eyeY + w * 0.020f, eye.x + w * 0.048f, eyeY)
                        }
                        drawPath(blinkArc, lashBrown, style = Stroke((w * 0.017f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
                    }
                }
                mood == PipMood.OOPS -> {
                    val r = w * 0.041f
                    drawCircle(Color.White, r, leftEye)
                    drawCircle(Color.White, r, rightEye)
                    drawCircle(Color(0xFF16A34A), r * 0.65f, leftEye)
                    drawCircle(Color(0xFF16A34A), r * 0.65f, rightEye)
                    drawCircle(Color(0xFF1E293B), r * 0.36f, leftEye)
                    drawCircle(Color(0xFF1E293B), r * 0.36f, rightEye)
                    drawCircle(Color.White, r * 0.24f, Offset(leftEye.x - r * 0.22f, leftEye.y - r * 0.22f))
                    drawCircle(Color.White, r * 0.24f, Offset(rightEye.x - r * 0.22f, rightEye.y - r * 0.22f))
                    drawCircle(lashBrown, r, leftEye, style = Stroke(browStroke))
                    drawCircle(lashBrown, r, rightEye, style = Stroke(browStroke))
                }
                else -> {
                    val gazeX = sin(fxPhase * 0.7f) * w * 0.0025f
                    val gazeY = if (isHappy) -h * 0.0015f else cos(fxPhase * 0.7f) * h * 0.0015f
                    fun drawSweetEmeraldEye(center: Offset, isLeft: Boolean) {
                        val dir = if (isLeft) -1f else 1f
                        val eyeR = w * 0.046f
                        // Clean soft white sclera
                        drawOval(
                            color = Color.White,
                            topLeft = Offset(center.x - eyeR * 1.08f, center.y - eyeR * 1.12f),
                            size = Size(eyeR * 2.16f, eyeR * 2.12f)
                        )
                        // Bright, cheerful spring-emerald iris gradient
                        val irisCenter = Offset(center.x + gazeX, center.y + gazeY)
                        if (cache != null) {
                            translate(left = irisCenter.x, top = irisCenter.y) {
                                drawCircle(
                                    brush = cache.irisBrush,
                                    radius = eyeR * 0.86f,
                                    center = Offset.Zero
                                )
                            }
                        } else {
                            drawCircle(
                                brush = Brush.verticalGradient(
                                    colors = SUN_IRIS_COLORS,
                                    startY = irisCenter.y - eyeR * 0.88f,
                                    endY = irisCenter.y + eyeR * 0.88f
                                ),
                                radius = eyeR * 0.86f,
                                center = irisCenter
                            )
                        }
                        if (isFever) {
                            drawStarSpark(irisCenter, eyeR * 0.76f, Color.White)
                        } else {
                            // Soft slate-espresso pupil (never harsh/eerie)
                            drawCircle(Color(0xFF1E293B), eyeR * 0.42f, irisCenter)
                            // Gentle mint-cream lower crescent highlight
                            drawArc(
                                color = Color(0xFFDCFCE7).copy(alpha = 0.90f),
                                startAngle = 25f,
                                sweepAngle = 130f,
                                useCenter = false,
                                topLeft = Offset(irisCenter.x - eyeR * 0.60f, irisCenter.y - eyeR * 0.60f),
                                size = Size(eyeR * 1.20f, eyeR * 1.20f),
                                style = Stroke((eyeR * 0.19f).coerceAtLeast(0.95f), cap = StrokeCap.Round)
                            )
                            // Crisp twin white specular catchlights + warm golden lantern reflection glint
                            drawCircle(Color.White, eyeR * 0.30f, Offset(irisCenter.x - eyeR * 0.27f, irisCenter.y - eyeR * 0.29f))
                            drawCircle(Color.White.copy(alpha = 0.86f), eyeR * 0.14f, Offset(irisCenter.x + eyeR * 0.23f, irisCenter.y + eyeR * 0.22f))
                            drawCircle(
                                sunGold.copy(alpha = 0.65f * lanternFlicker),
                                eyeR * 0.16f,
                                Offset(irisCenter.x - dir * eyeR * 0.14f, irisCenter.y + eyeR * 0.34f)
                            )
                            if (mood == PipMood.VICTORY) {
                                drawStarSpark(
                                    center = Offset(irisCenter.x - eyeR * 0.26f, irisCenter.y - eyeR * 0.28f),
                                    r = eyeR * 0.42f,
                                    color = Color.White
                                )
                            }
                        }
                        // Soft rounded upper cocoa eyelash arch
                        val lashPath = sunScratchPathB.apply {
                            rewind()
                            moveTo(center.x - eyeR * 1.02f, center.y - eyeR * 0.20f)
                            quadraticTo(center.x, center.y - eyeR * 1.34f, center.x + eyeR * 1.02f, center.y - eyeR * 0.20f)
                        }
                        drawPath(
                            lashPath,
                            lashBrown,
                            style = Stroke(width = (w * 0.018f).coerceAtLeast(1.35f), cap = StrokeCap.Round)
                        )
                        // Subtle delicate outer lash flick
                        drawLine(
                            lashBrown,
                            Offset(center.x + dir * eyeR * 0.94f, center.y - eyeR * 0.25f),
                            Offset(center.x + dir * eyeR * 1.24f, center.y - eyeR * 0.52f),
                            (w * 0.012f).coerceAtLeast(0.95f),
                            StrokeCap.Round
                        )
                    }
                    drawSweetEmeraldEye(leftEye, isLeft = true)
                    drawSweetEmeraldEye(rightEye, isLeft = false)
                }
            }

            // Sweet storybook rose-pink smile (soft & warm, zero harsh teeth or dark liner)
            val mouthY = eyeY + headR * 0.44f
            when {
                isHappy -> {
                    val smileW = w * 0.090f
                    val smileH = h * 0.040f
                    val smilePath = sunScratchPathB.apply {
                        rewind()
                        moveTo(cx - smileW * 0.5f, mouthY - smileH * 0.10f)
                        quadraticTo(cx, mouthY + smileH * 0.90f, cx + smileW * 0.5f, mouthY - smileH * 0.10f)
                        close()
                    }
                    drawPath(smilePath, Color(0xFFF43F5E).copy(alpha = 0.85f))
                    drawPath(
                        smilePath,
                        Color(0xFFBE123C).copy(alpha = 0.72f),
                        style = Stroke((w * 0.0095f).coerceAtLeast(0.8f), join = StrokeJoin.Round)
                    )
                }
                mood == PipMood.OOPS -> {
                    drawCircle(Color(0xFFF43F5E).copy(alpha = 0.82f), w * 0.017f, Offset(cx, mouthY + h * 0.007f))
                }
                else -> {
                    val sereneSmile = sunScratchPathB.apply {
                        rewind()
                        moveTo(cx - w * 0.042f, mouthY)
                        quadraticTo(cx, mouthY + h * 0.020f, cx + w * 0.042f, mouthY)
                    }
                    drawPath(
                        sereneSmile,
                        Color(0xFFCC5B72),
                        style = Stroke(width = (w * 0.014f).coerceAtLeast(1.05f), cap = StrokeCap.Round)
                    )
                }
            }

            // Golden front bangs and wildflower hair cluster
            // Soft flowing golden side-framing locks curling gently alongside her cheeks
            for (dir in SUN_DIRS) {
                val curlPath = sunScratchPathC.apply {
                    rewind()
                    moveTo(cx + dir * headR * 0.92f, headCenterY - headR * 0.08f)
                    cubicTo(
                        cx + dir * headR * 1.10f, headCenterY + headR * 0.24f,
                        cx + dir * headR * 1.02f, headCenterY + headR * 0.62f,
                        cx + dir * headR * 0.78f, headCenterY + headR * 0.72f
                    )
                    quadraticTo(
                        cx + dir * headR * 0.86f, headCenterY + headR * 0.34f,
                        cx + dir * headR * 0.80f, headCenterY + headR * 0.02f
                    )
                    close()
                }
                drawPath(
                    path = curlPath,
                    color = hairBase
                )
                drawPath(
                    path = curlPath,
                    color = hairDeep.copy(alpha = 0.42f),
                    style = Stroke(width = contourW * 0.72f, join = StrokeJoin.Round)
                )
            }

            val bangsPath = sunScratchPathA.apply {
                rewind()
                moveTo(cx - headR * 1.04f, headCenterY + headR * 0.14f)
                cubicTo(
                    cx - headR * 1.06f, headCenterY - headR * 0.84f,
                    cx - headR * 0.36f, headTop - headR * 0.28f,
                    cx + headR * 0.14f, headTop - headR * 0.18f
                )
                cubicTo(
                    cx + headR * 0.80f, headTop - headR * 0.14f,
                    cx + headR * 1.08f, headCenterY - headR * 0.58f,
                    cx + headR * 1.02f, headCenterY + headR * 0.15f
                )
                quadraticTo(
                    cx + headR * 0.80f, headCenterY - headR * 0.40f,
                    cx + headR * 0.30f, headCenterY - headR * 0.46f
                )
                quadraticTo(
                    cx - headR * 0.06f, headCenterY - headR * 0.26f,
                    cx - headR * 0.46f, headCenterY - headR * 0.44f
                )
                quadraticTo(
                    cx - headR * 0.84f, headCenterY - headR * 0.34f,
                    cx - headR * 1.04f, headCenterY + headR * 0.14f
                )
                close()
            }
            drawPath(
                path = bangsPath,
                brush = cache?.bangsBrush ?: Brush.verticalGradient(
                    colors = SUN_HAIR_COLORS,
                    startY = headTop - headR * 0.25f,
                    endY = headCenterY + headR * 0.16f
                )
            )
            // Soft sunlit golden sheen ribbon across crown
            val hairSheen = sunScratchPathB.apply {
                rewind()
                moveTo(cx - headR * 0.44f, headTop + headR * 0.10f)
                quadraticTo(cx + headR * 0.08f, headTop - headR * 0.06f, cx + headR * 0.54f, headTop + headR * 0.15f)
            }
            drawPath(
                hairSheen,
                sunCream.copy(alpha = 0.84f),
                style = Stroke(width = (w * 0.020f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
            )
            drawPath(
                path = bangsPath,
                color = hairDeep.copy(alpha = 0.52f),
                style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round)
            )

            // Cluster of wildflowers tucked into the upper-left side of her golden waves
            drawMiniWildflower(
                center = Offset(cx - headR * 0.72f, headCenterY - headR * 0.36f),
                radius = w * 0.021f,
                petalColor = Color(0xFFFFFBEB),
                centerColor = sunGold
            )
            drawMiniWildflower(
                center = Offset(cx - headR * 0.56f, headCenterY - headR * 0.54f),
                radius = w * 0.018f,
                petalColor = Color(0xFFC084FC),
                centerColor = sunCream
            )
            drawMiniWildflower(
                center = Offset(cx - headR * 0.78f, headCenterY - headR * 0.16f),
                radius = w * 0.015f,
                petalColor = roseStripe,
                centerColor = sunGold
            )

            if (effectiveHat != "hat_none") {
                drawMascotHat(effectiveHat, "mascot_aurelia", cx, headTop - headR * 0.11f, headR * 1.98f, eyeY, w, h)
            }
        }
    }

    // Foreground fluttering golden solar butterfly and drifting petals/sparkles
    val fgBfProg = ((fxPhase / twoPi) + 0.46f) % 1f
    val fgBfFade = sin(fgBfProg * PI).toFloat().coerceIn(0f, 1f)
    drawSolarButterfly(
        center = Offset(
            w * 0.85f + sin(fxPhase * 1.4f) * w * 0.032f,
            h * (0.82f - fgBfProg * 0.64f)
        ),
        sizeUnit = w * 0.056f,
        wingFlap = 0.24f + 0.76f * abs(sin(fxPhase * 6.5f + 0.4f)),
        headingDeg = -22f + cos(fxPhase * 1.4f) * 18f,
        primaryColor = sunGold,
        accentColor = Color(0xFFFB7185),
        alpha = fgBfFade * 0.94f,
        softBokeh = false
    )

    for (i in 0 until 4) {
        val norm = ((fxPhase / twoPi) + i * 0.25f) % 1f
        val mx = w * (0.14f + i * 0.24f) + sin(fxPhase + i * 1.7f) * w * 0.028f
        val my = h * (0.84f - norm * 0.68f)
        val fade = sin(norm * PI).toFloat().coerceIn(0f, 1f)
        if (i % 2 == 0) {
            drawMiniWildflower(
                center = Offset(mx, my),
                radius = w * (0.019f + extraPose * 0.006f),
                petalColor = if (i == 0) Color(0xFFFDE047) else roseStripe,
                centerColor = sunCream,
                alpha = 0.88f * fade
            )
        } else {
            drawStarSpark(
                center = Offset(mx, my),
                r = w * 0.024f * fade,
                color = if (i == 1) sunCream.copy(alpha = 0.92f * fade) else sunGold.copy(alpha = 0.88f * fade)
            )
        }
    }
}

/**
 * Animated flapping golden-coral Solar Butterfly with glowing wings, golden spots, and warm aura.
 */
internal fun DrawScope.drawSolarButterfly(
    center: Offset,
    sizeUnit: Float,
    wingFlap: Float = 0.85f,
    headingDeg: Float = -15f,
    primaryColor: Color = Color(0xFFFBBF24),
    accentColor: Color = Color(0xFFFFFBEB),
    alpha: Float = 1f,
    softBokeh: Boolean = false
) {
    if (alpha <= 0.02f || sizeUnit <= 0.5f) return
    val haloRadius = sizeUnit * (if (softBokeh) 1.55f else 1.25f)
    translate(left = center.x, top = center.y) {
        scale(scaleX = haloRadius, scaleY = haloRadius, pivot = Offset.Zero) {
            drawCircle(
                brush = SUN_LOTUS_HALO_UNIT_BRUSH,
                radius = 1f,
                center = Offset.Zero,
                alpha = (alpha * 0.65f).coerceIn(0f, 1f)
            )
        }
    }
    val flapSpan = wingFlap.coerceIn(0.18f, 1.0f)
    rotate(degrees = headingDeg, pivot = center) {
        for (dir in SUN_DIRS) {
            val wx = sizeUnit * 0.92f * flapSpan
            val upperWing = sunScratchPathA.apply {
                rewind()
                moveTo(center.x, center.y - sizeUnit * 0.08f)
                cubicTo(
                    center.x + dir * wx * 0.58f, center.y - sizeUnit * 0.92f,
                    center.x + dir * wx * 1.12f, center.y - sizeUnit * 0.42f,
                    center.x + dir * wx * 0.72f, center.y + sizeUnit * 0.10f
                )
                close()
            }
            drawPath(upperWing, primaryColor.copy(alpha = 0.92f * alpha))
            val lowerWing = sunScratchPathB.apply {
                rewind()
                moveTo(center.x, center.y + sizeUnit * 0.06f)
                cubicTo(
                    center.x + dir * wx * 0.72f, center.y + sizeUnit * 0.14f,
                    center.x + dir * wx * 0.62f, center.y + sizeUnit * 0.76f,
                    center.x + dir * wx * 0.12f, center.y + sizeUnit * 0.44f
                )
                close()
            }
            drawPath(lowerWing, accentColor.copy(alpha = 0.82f * alpha))
            if (!softBokeh) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.92f * alpha),
                    radius = sizeUnit * 0.14f * flapSpan,
                    center = Offset(center.x + dir * wx * 0.56f, center.y - sizeUnit * 0.28f)
                )
            }
        }
        if (!softBokeh) {
            drawLine(
                color = Color(0xFF78350F).copy(alpha = 0.85f * alpha),
                start = Offset(center.x, center.y - sizeUnit * 0.34f),
                end = Offset(center.x, center.y + sizeUnit * 0.36f),
                strokeWidth = (sizeUnit * 0.14f).coerceAtLeast(1.0f),
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Radiant blooming golden Sun-Lotus flower with layered translucent petals and glowing heart core.
 */
internal fun DrawScope.drawBloomingSunLotus(
    center: Offset,
    radius: Float,
    bloomOpen: Float = 0.9f,
    rotationDeg: Float = 0f,
    alpha: Float = 1f,
    flicker: Float = 1f
) {
    if (alpha <= 0.02f || radius <= 0.5f) return
    val open = bloomOpen.coerceIn(0.55f, 1.2f)
    val haloRadius = radius * 1.48f
    translate(left = center.x, top = center.y) {
        scale(scaleX = haloRadius, scaleY = haloRadius, pivot = Offset.Zero) {
            drawCircle(
                brush = SUN_LOTUS_HALO_UNIT_BRUSH,
                radius = 1f,
                center = Offset.Zero,
                alpha = (alpha * 0.82f * flicker).coerceIn(0f, 1f)
            )
        }
    }
    rotate(degrees = rotationDeg, pivot = center) {
        // Back layer of 7 broad coral-gold outer lotus petals
        val outerCount = 7
        for (i in 0 until outerCount) {
            val angleDeg = (i * 360f / outerCount) - 90f
            rotate(degrees = angleDeg, pivot = center) {
                val pPath = sunScratchPathA.apply {
                    rewind()
                    moveTo(center.x, center.y)
                    cubicTo(
                        center.x - radius * 0.40f, center.y - radius * 0.42f * open,
                        center.x - radius * 0.26f, center.y - radius * 0.88f * open,
                        center.x, center.y - radius * 1.04f * open
                    )
                    cubicTo(
                        center.x + radius * 0.26f, center.y - radius * 0.88f * open,
                        center.x + radius * 0.40f, center.y - radius * 0.42f * open,
                        center.x, center.y
                    )
                    close()
                }
                drawPath(
                    path = pPath,
                    color = (if (i % 2 == 0) Color(0xFFF59E0B) else Color(0xFFFB7185)).copy(alpha = 0.86f * alpha)
                )
                drawPath(
                    path = pPath,
                    color = Color(0xFFFFFBEB).copy(alpha = 0.72f * alpha),
                    style = Stroke(width = (radius * 0.055f).coerceAtLeast(0.75f))
                )
            }
        }
        // Inner layer of 6 luminous golden-cream petals
        val innerCount = 6
        for (i in 0 until innerCount) {
            val angleDeg = (i * 360f / innerCount) - 60f
            rotate(degrees = angleDeg, pivot = center) {
                val innerPath = sunScratchPathB.apply {
                    rewind()
                    moveTo(center.x, center.y)
                    cubicTo(
                        center.x - radius * 0.28f, center.y - radius * 0.30f * open,
                        center.x - radius * 0.18f, center.y - radius * 0.64f * open,
                        center.x, center.y - radius * 0.76f * open
                    )
                    cubicTo(
                        center.x + radius * 0.18f, center.y - radius * 0.64f * open,
                        center.x + radius * 0.28f, center.y - radius * 0.30f * open,
                        center.x, center.y
                    )
                    close()
                }
                drawPath(innerPath, Color(0xFFFDE047).copy(alpha = 0.94f * alpha))
            }
        }
        // Radiant sunlit cream heart core
        drawCircle(Color(0xFFFFFBEB).copy(alpha = 0.96f * alpha * flicker), radius * 0.24f, center)
        drawCircle(Color(0xFFF59E0B).copy(alpha = 0.70f * alpha), radius * 0.12f, center)
    }
}

/**
 * Legacy helper alias redirected to Aurelia's luminous flapping Solar Butterfly motif.
 */
internal fun DrawScope.drawFloatingSkyLantern(
    center: Offset,
    sizeUnit: Float,
    alpha: Float = 1f,
    flicker: Float = 1f,
    softBokeh: Boolean = false,
    showSunCrest: Boolean = false
) {
    drawSolarButterfly(
        center = center,
        sizeUnit = sizeUnit * (if (showSunCrest) 1.05f else 0.92f),
        wingFlap = (0.45f + 0.55f * flicker).coerceIn(0.35f, 1f),
        headingDeg = if (showSunCrest) -16f else 12f,
        primaryColor = Color(0xFFFBBF24),
        accentColor = if (showSunCrest) Color(0xFFFB7185) else Color(0xFFFFFBEB),
        alpha = alpha,
        softBokeh = softBokeh
    )
}

/**
 * Miniature 5-petal wildflower used in Aurelia's golden braid, tap petal swirls, and reveal.
 */
internal fun DrawScope.drawMiniWildflower(
    center: Offset,
    radius: Float,
    petalColor: Color,
    centerColor: Color = Color(0xFFFCD34D),
    alpha: Float = 1f
) {
    if (radius <= 0.5f || alpha <= 0.02f) return
    for (i in 0 until 5) {
        val a = (i * 72.0 - 90.0) * PI / 180.0
        val px = center.x + (cos(a) * radius * 0.68f).toFloat()
        val py = center.y + (sin(a) * radius * 0.68f).toFloat()
        drawCircle(petalColor.copy(alpha = alpha), radius * 0.48f, Offset(px, py))
    }
    drawCircle(centerColor.copy(alpha = alpha), radius * 0.34f, center)
}

/**
 * Radiant 8-ray royal sun crest mandala used on Aurelia's floating lantern, twilight sky, tap FX, and unlock reveal.
 */
internal fun DrawScope.drawSunCrestMandala(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color,
    strokeWidth: Float = 2f
) {
    if (radius <= 0.5f) return
    rotate(degrees = rotationDeg, pivot = center) {
        drawCircle(color, radius * 0.34f, center, style = Stroke(strokeWidth))
        drawCircle(color.copy(alpha = color.alpha * 0.45f), radius * 0.22f, center)
        for (i in 0 until 8) {
            val a = i * PI / 4.0
            val inner = radius * 0.40f
            val outer = if (i % 2 == 0) radius else radius * 0.74f
            drawLine(
                color = color,
                start = Offset(center.x + (cos(a) * inner).toFloat(), center.y + (sin(a) * inner).toFloat()),
                end = Offset(center.x + (cos(a) * outer).toFloat(), center.y + (sin(a) * outer).toFloat()),
                strokeWidth = if (i % 2 == 0) strokeWidth * 1.15f else strokeWidth * 0.82f,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Aurelia Exclusive Hat ("hat_sun_diadem"): Solstice Tiara — sculpted golden filigree diadem
 * with a glowing royal amethyst jewel & sunburst crown star.
 */
internal fun DrawScope.drawSunDiademTiara(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float
) {
    val tw = bodyW * 0.72f
    val th = h * 0.145f
    val baseY = headTop + h * 0.028f
    val strokeW = (w * 0.010f).coerceAtLeast(0.85f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFDE047).copy(alpha = 0.52f), Color.Transparent),
            center = Offset(cx, baseY - th * 0.68f),
            radius = tw * 0.40f
        ),
        radius = tw * 0.40f,
        center = Offset(cx, baseY - th * 0.68f)
    )

    val tiaraPath = sunScratchPathA.apply {
        rewind()
        moveTo(cx - tw * 0.48f, baseY)
        lineTo(cx - tw * 0.52f, baseY - th * 0.48f)
        lineTo(cx - tw * 0.31f, baseY - th * 0.22f)
        lineTo(cx - tw * 0.22f, baseY - th * 0.76f)
        lineTo(cx - tw * 0.09f, baseY - th * 0.38f)
        lineTo(cx, baseY - th * 1.12f)
        lineTo(cx + tw * 0.09f, baseY - th * 0.38f)
        lineTo(cx + tw * 0.22f, baseY - th * 0.76f)
        lineTo(cx + tw * 0.31f, baseY - th * 0.22f)
        lineTo(cx + tw * 0.52f, baseY - th * 0.48f)
        lineTo(cx + tw * 0.48f, baseY)
        quadraticTo(cx, baseY + h * 0.016f, cx - tw * 0.48f, baseY)
        close()
    }
    drawPath(
        path = tiaraPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFBEB), Color(0xFFFDE047), Color(0xFFF59E0B)),
            startY = baseY - th * 1.12f,
            endY = baseY + h * 0.02f
        )
    )
    drawPath(
        path = tiaraPath,
        color = Color(0xFFB45309).copy(alpha = 0.84f),
        style = Stroke(width = strokeW, join = StrokeJoin.Round)
    )

    val gemY = baseY - th * 0.40f
    val gr = w * 0.021f
    val gem = sunScratchPathB.apply {
        rewind()
        moveTo(cx, gemY - gr * 1.25f)
        lineTo(cx + gr * 0.82f, gemY)
        lineTo(cx, gemY + gr * 1.25f)
        lineTo(cx - gr * 0.82f, gemY)
        close()
    }
    drawPath(gem, Color(0xFFA855F7))
    drawCircle(Color.White, gr * 0.34f, Offset(cx - gr * 0.16f, gemY - gr * 0.22f))

    drawCircle(Color(0xFFFFFBEB), w * 0.011f, Offset(cx - tw * 0.22f, baseY - th * 0.46f))
    drawCircle(Color(0xFFFFFBEB), w * 0.011f, Offset(cx + tw * 0.22f, baseY - th * 0.46f))
    drawStarSpark(Offset(cx, baseY - th * 1.18f), w * 0.030f, Color(0xFFFFFBEB))
}

/**
 * Aurelia Exclusive Live FX ("fx_sky_lanterns") — Golden Butterflies Back Twilight Glow & Ascending Flock.
 */
internal fun DrawScope.drawSkyLanternFestivalFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float
) {
    val flicker = 0.90f + 0.10f * sin(phase * 3f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFDE047).copy(alpha = 0.26f * flicker),
                Color(0xFFFB7185).copy(alpha = 0.14f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = w * 0.48f
        ),
        radius = w * 0.48f,
        center = Offset(cx, cy)
    )
    for (i in 0 until 5) {
        val p = ((phase / (2f * PI.toFloat())) + i * 0.20f) % 1f
        val lx = w * (0.12f + i * 0.19f) + sin(phase * 1.4f + i * 1.4f) * w * 0.040f
        val ly = h * (0.88f - p * 0.78f)
        val a = sin(p * PI).toFloat().coerceIn(0f, 1f)
        drawSolarButterfly(
            center = Offset(lx, ly),
            sizeUnit = w * (0.044f + (i % 2) * 0.012f),
            wingFlap = 0.25f + 0.75f * abs(sin(phase * 5.2f + i * 1.2f)),
            headingDeg = -16f + cos(phase * 1.4f + i) * 20f,
            primaryColor = if (i % 2 == 0) Color(0xFFFBBF24) else Color(0xFFFB7185),
            accentColor = Color(0xFFFFFBEB),
            alpha = a * 0.80f,
            softBokeh = true
        )
    }
}

/**
 * Aurelia Exclusive Live FX ("fx_sky_lanterns") — Foreground Flapping Golden Solar Butterflies & Drifting Petals.
 */
internal fun DrawScope.drawSkyLanternFestivalFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    val p1 = ((phase / (2f * PI.toFloat())) + 0.12f) % 1f
    val p2 = ((phase / (2f * PI.toFloat())) + 0.62f) % 1f
    drawSolarButterfly(
        center = Offset(w * 0.13f + sin(phase * 1.3f) * w * 0.032f, h * (0.84f - p1 * 0.70f)),
        sizeUnit = w * 0.060f,
        wingFlap = 0.24f + 0.76f * abs(sin(phase * 6.4f)),
        headingDeg = 18f + cos(phase * 1.3f) * 16f,
        primaryColor = Color(0xFFFBBF24),
        accentColor = Color(0xFFFFFBEB),
        alpha = sin(p1 * PI).toFloat().coerceIn(0f, 1f) * 0.94f,
        softBokeh = false
    )
    drawSolarButterfly(
        center = Offset(w * 0.87f + cos(phase * 1.4f) * w * 0.032f, h * (0.80f - p2 * 0.68f)),
        sizeUnit = w * 0.056f,
        wingFlap = 0.24f + 0.76f * abs(sin(phase * 6.0f + 1.5f)),
        headingDeg = -20f + sin(phase * 1.4f) * 16f,
        primaryColor = Color(0xFFFB7185),
        accentColor = Color(0xFFFDE047),
        alpha = sin(p2 * PI).toFloat().coerceIn(0f, 1f) * 0.92f,
        softBokeh = false
    )
    for (i in 0 until 3) {
        val pp = ((phase / (2f * PI.toFloat())) + i * 0.33f) % 1f
        val px = w * (0.20f + i * 0.30f) + cos(phase * 1.5f + i) * w * 0.05f
        val py = h * (0.14f + pp * 0.68f)
        val pa = sin(pp * PI).toFloat().coerceIn(0f, 1f)
        drawMiniWildflower(
            center = Offset(px, py),
            radius = w * 0.026f,
            petalColor = SUN_LANTERN_FX_PETAL_COLS[i % SUN_LANTERN_FX_PETAL_COLS.size],
            centerColor = Color(0xFFFBBF24),
            alpha = pa * 0.88f
        )
    }
}

/**
 * Aurelia Exclusive Hat ("hat_floral_braid_crown"): Wildflower Garland — braided emerald-vine
 * halo studded with spring blossoms & a golden butterfly.
 */
internal fun DrawScope.drawWildflowerGarlandCrown(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float
) {
    val gw = bodyW * 0.84f
    val gy = headTop + h * 0.032f
    val vineStroke = (w * 0.016f).coerceAtLeast(1.3f)

    val vineArc = sunScratchPathA.apply {
        rewind()
        moveTo(cx - gw * 0.50f, gy + h * 0.014f)
        quadraticTo(cx, gy - h * 0.044f, cx + gw * 0.50f, gy + h * 0.014f)
    }
    drawPath(vineArc, Color(0xFF15803D), style = Stroke(width = vineStroke, cap = StrokeCap.Round))
    drawPath(vineArc, Color(0xFF4ADE80), style = Stroke(width = vineStroke * 0.48f, cap = StrokeCap.Round))

    for (i in 0..4) {
        val t = (i - 2) / 2f
        val fx = cx + t * gw * 0.42f
        val fy = gy - h * (0.022f - t * t * 0.024f)
        drawMiniWildflower(
            center = Offset(fx, fy),
            radius = w * (if (i == 2) 0.028f else 0.022f),
            petalColor = SUN_FLOWER_PALETTE[i],
            centerColor = if (i % 2 == 0) Color(0xFFFBBF24) else Color(0xFFFFFBEB)
        )
    }
    // Delicate golden butterfly resting on the right side of her garland
    val bf = Offset(cx + gw * 0.34f, gy - h * 0.040f)
    drawOval(Color(0xFFFDE047), Offset(bf.x - w * 0.020f, bf.y - h * 0.016f), Size(w * 0.022f, h * 0.020f))
    drawOval(Color(0xFFFBBF24), Offset(bf.x, bf.y - h * 0.014f), Size(w * 0.020f, h * 0.018f))
    drawCircle(Color(0xFF78350F), w * 0.005f, bf)
}

/**
 * Aurelia hat ("hat_pascal_pal"): tiny crowned songbird perched atop her hair.
 */
internal fun DrawScope.drawCrownlingChameleonHat(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float
) {
    val u = (w * 0.042f).coerceAtLeast(bodyW * 0.11f)
    val base = Offset(cx + bodyW * 0.06f, headTop - h * 0.012f)
    val deep = Color(0xFF9A3412)
    val bodyCol = Color(0xFFF59E0B)
    val wingCol = Color(0xFFEA580C)
    val bellyCol = Color(0xFFFEF3C7)
    val beakCol = Color(0xFFF43F5E)

    // Perky fan tail feathers
    val tailPath = sunScratchPathA.apply {
        rewind()
        moveTo(base.x + u * 0.42f, base.y - u * 0.02f)
        lineTo(base.x + u * 1.10f, base.y - u * 0.44f)
        lineTo(base.x + u * 1.02f, base.y + u * 0.08f)
        lineTo(base.x + u * 0.44f, base.y + u * 0.14f)
        close()
    }
    drawPath(tailPath, wingCol)

    // Plump songbird body, soft cream breast & tucked folded wing
    drawOval(bodyCol, Offset(base.x - u * 0.56f, base.y - u * 0.40f), Size(u * 1.14f, u * 0.78f))
    drawOval(bellyCol.copy(alpha = 0.88f), Offset(base.x - u * 0.44f, base.y - u * 0.06f), Size(u * 0.68f, u * 0.36f))
    drawOval(wingCol.copy(alpha = 0.90f), Offset(base.x - u * 0.10f, base.y - u * 0.24f), Size(u * 0.62f, u * 0.36f))

    // Cute songbird head, bright eye & tiny coral beak
    val headCenter = Offset(base.x - u * 0.48f, base.y - u * 0.26f)
    drawCircle(bodyCol, u * 0.40f, headCenter)
    val beakPath = sunScratchPathA.apply {
        rewind()
        moveTo(headCenter.x - u * 0.34f, headCenter.y - u * 0.08f)
        lineTo(headCenter.x - u * 0.66f, headCenter.y + u * 0.04f)
        lineTo(headCenter.x - u * 0.34f, headCenter.y + u * 0.14f)
        close()
    }
    drawPath(beakPath, beakCol)
    drawCircle(Color(0xFF1F2937), u * 0.13f, Offset(headCenter.x - u * 0.12f, headCenter.y - u * 0.05f))
    drawCircle(Color.White, u * 0.05f, Offset(headCenter.x - u * 0.15f, headCenter.y - u * 0.09f))

    // Miniature 3-point golden royal crown perched on top of the sunfinch!
    val crY = headCenter.y - u * 0.36f
    val crownPath = sunScratchPathB.apply {
        rewind()
        moveTo(headCenter.x - u * 0.26f, crY)
        lineTo(headCenter.x - u * 0.30f, crY - u * 0.28f)
        lineTo(headCenter.x - u * 0.11f, crY - u * 0.11f)
        lineTo(headCenter.x, crY - u * 0.36f)
        lineTo(headCenter.x + u * 0.11f, crY - u * 0.11f)
        lineTo(headCenter.x + u * 0.30f, crY - u * 0.28f)
        lineTo(headCenter.x + u * 0.26f, crY)
        close()
    }
    drawPath(crownPath, Color(0xFFFDE047))
    drawPath(crownPath, deep, style = Stroke((u * 0.07f).coerceAtLeast(0.75f)))
}

/**
 * Aurelia Exclusive Full-App Theme FX ("fx_sundrop_bloom") — Radiant Blooming Sun-Lotus Halo.
 */
internal fun DrawScope.drawSundropBloomFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float
) {
    val pulse = 0.90f + 0.10f * sin(phase * 2.2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFDE047).copy(alpha = 0.30f * pulse),
                Color(0xFFFB7185).copy(alpha = 0.16f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = w * 0.50f
        ),
        radius = w * 0.50f,
        center = Offset(cx, cy)
    )
    drawBloomingSunLotus(
        center = Offset(cx, cy - h * 0.04f),
        radius = w * 0.32f * pulse,
        bloomOpen = 0.85f + 0.12f * sin(phase * 1.8f),
        rotationDeg = (phase * 16f) % 360f,
        alpha = 0.42f,
        flicker = pulse
    )
    drawSunCrestMandala(
        center = Offset(cx, cy - h * 0.04f),
        radius = w * 0.40f * pulse,
        rotationDeg = (phase * 22f) % 360f,
        color = Color(0xFFFBBF24).copy(alpha = 0.48f),
        strokeWidth = (w * 0.012f).coerceAtLeast(1f)
    )
}

/**
 * Aurelia Exclusive Full-App Theme FX ("fx_sundrop_bloom") — Swirling Sun-Lotus Blossoms, Butterflies & Sun Motes.
 */
internal fun DrawScope.drawSundropBloomFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    for (i in 0 until 6) {
        val norm = ((phase / (2f * PI.toFloat())) + i * 0.17f) % 1f
        val px = w * (0.12f + i * 0.15f) + sin(phase * 1.4f + i * 1.3f) * w * 0.045f
        val py = h * (0.14f + norm * 0.72f)
        val alpha = sin(norm * PI).toFloat().coerceIn(0f, 1f)
        when (i % 3) {
            0 -> drawMiniWildflower(
                center = Offset(px, py),
                radius = w * 0.025f,
                petalColor = SUN_SUNDROP_FX_PETAL_COLS[i % SUN_SUNDROP_FX_PETAL_COLS.size],
                centerColor = Color(0xFFF59E0B),
                alpha = alpha * 0.90f
            )
            1 -> drawSolarButterfly(
                center = Offset(px, py),
                sizeUnit = w * 0.042f,
                wingFlap = 0.25f + 0.75f * abs(sin(phase * 5.8f + i)),
                headingDeg = -18f + cos(phase + i) * 20f,
                primaryColor = Color(0xFFFBBF24),
                accentColor = Color(0xFFFB7185),
                alpha = alpha * 0.90f,
                softBokeh = false
            )
            else -> drawStarSpark(
                center = Offset(px, py),
                r = w * 0.026f * alpha,
                color = Color(0xFFFDE047).copy(alpha = alpha * 0.92f)
            )
        }
    }
}
