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
 * Freya ("mascot_frost_queen") Aurora Prism Weaver Canvas renderer:
 * - Ethereal levitation with undulating iridescent aurora-silk shoulder ribbons
 * - Preserved platinum-silver side-swept woven braid, swept bangs, and luminous sapphire-aqua eyes
 * - Tailored Aurora-Silk Empress Gown with geometric silver V-collar and asymmetrical petal overskirt
 * - Conjuring palm cradling a spinning 3D faceted diamond prism & refracting rainbow light rings
 */
private val frostScratchPathA = Path()
private val frostScratchPathB = Path()
private val frostScratchPathC = Path()

private val FROST_HAIR_COLORS = listOf(Color(0xFFFFFFFF), Color(0xFFF1F5FB), Color(0xFFCBD9EC))
private val FROST_SKIN_COLORS = listOf(Color(0xFFFFF4EE), Color(0xFFFFF4EE), Color(0xFFF6D9CC))
private val FROST_IRIS_COLORS = listOf(Color(0xFF0369A1), Color(0xFF0EA5E9), Color(0xFF67E8F9))
private val FROST_TIARA_COLORS = listOf(Color.White, Color(0xFFBAE6FD), Color(0xFF38BDF8))
private val FROST_TIARA_HALO_COLORS = listOf(Color(0xFF67E8F9).copy(alpha = 0.55f), Color.Transparent)
private val FROST_BLIZZARD_RIBBON_COLORS = listOf(
    Color.Transparent,
    Color(0xFF5EEAD4).copy(alpha = 0.42f),
    Color(0xFF38BDF8).copy(alpha = 0.52f),
    Color(0xFFA78BFA).copy(alpha = 0.42f),
    Color.Transparent
)
private val FROST_BLIZZARD_HALO_COLORS = listOf(Color(0xFF38BDF8).copy(alpha = 0.22f), Color.Transparent)
private val FROST_BLIZZARD_SNOW_COLORS = listOf(Color.White, Color(0xFFBAE6FD), Color(0xFF67E8F9), Color(0xFFE0F2FE))
private val FROST_GLACIER_HALO_COLORS = listOf(
    Color.White.copy(alpha = 0.34f),
    Color(0xFF67E8F9).copy(alpha = 0.24f),
    Color(0xFF0284C7).copy(alpha = 0.12f),
    Color.Transparent
)

/**
 * Per-mascot Draw-phase cache storing coat-derived stop Lists and canonical-origin Brushes keyed by canvas size
 * so 60-120fps animations avoid native Skia shader recreation and per-frame List allocations.
 */
internal class FrostBrushCache(val coat: MascotCoatColors) {
    private val auroraViolet = Color(0xFFA78BFA)
    private val iceDiamond = Color(0xFFF4FCFF)

    val groundColorsIdle = listOf(coat.body.copy(alpha = 0.34f), auroraViolet.copy(alpha = 0.14f), Color.Transparent)
    val auraColorsIdle = listOf(coat.body.copy(alpha = 0.20f), coat.accent.copy(alpha = 0.10f), auroraViolet.copy(alpha = 0.06f), Color.Transparent)
    val capeColors = listOf(
        coat.belly.copy(alpha = 0.68f),
        coat.body.copy(alpha = 0.38f),
        auroraViolet.copy(alpha = 0.26f),
        iceDiamond.copy(alpha = 0.18f)
    )
    val gownColors = listOf(coat.belly, coat.body, coat.shade)
    val pleatColors = listOf(Color.White.copy(alpha = 0.45f), coat.accent.copy(alpha = 0.18f), Color.White.copy(alpha = 0.06f))
    val orbColorsIdle = listOf(Color.White.copy(alpha = 0.85f), coat.body.copy(alpha = 0.55f * 0.35f), coat.accent.copy(alpha = 0.22f), Color.Transparent)
    val orbColorsHappy = listOf(Color.White.copy(alpha = 0.85f), coat.body.copy(alpha = 0.55f * 0.60f), coat.accent.copy(alpha = 0.22f), Color.Transparent)
    val orbColorsFever = listOf(Color.White.copy(alpha = 0.85f), coat.body.copy(alpha = 0.55f * 0.85f), coat.accent.copy(alpha = 0.22f), Color.Transparent)
    val leftOrbColorsFull = listOf(coat.body.copy(alpha = 0.65f), Color.Transparent)
    val ribbonColors = listOf(Color.White.copy(alpha = 0.85f), coat.body.copy(alpha = 0.55f), coat.accent.copy(alpha = 0.35f), Color.Transparent)

    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedHeadR = -1f
    private var cachedTiaraW = -1f
    private var cachedTiaraH = -1f

    lateinit var groundBrushIdle: Brush
    lateinit var auraBrushIdle: Brush
    lateinit var orbBrushIdle: Brush
    lateinit var orbBrushHappy: Brush
    lateinit var orbBrushFever: Brush
    lateinit var leftOrbBrushFull: Brush
    lateinit var eyeIrisBrush: Brush
    lateinit var braidBrushes: Array<Brush>
    lateinit var blizzardRibbonBrush: Brush
    lateinit var blizzardHaloBrush: Brush
    lateinit var glacierHaloBrush: Brush

    lateinit var backHairBrush: Brush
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
            radius = (w * 0.36f).coerceAtLeast(1f)
        )
        auraBrushIdle = Brush.radialGradient(
            colors = auraColorsIdle,
            center = Offset.Zero,
            radius = (w * 0.44f).coerceAtLeast(1f)
        )
        orbBrushIdle = Brush.radialGradient(
            colors = orbColorsIdle,
            center = Offset.Zero,
            radius = (w * 0.075f * 2.1f).coerceAtLeast(1f)
        )
        orbBrushHappy = Brush.radialGradient(
            colors = orbColorsHappy,
            center = Offset.Zero,
            radius = (w * 0.075f * 2.1f).coerceAtLeast(1f)
        )
        orbBrushFever = Brush.radialGradient(
            colors = orbColorsFever,
            center = Offset.Zero,
            radius = (w * (0.075f + 0.018f) * 2.1f).coerceAtLeast(1f)
        )
        leftOrbBrushFull = Brush.radialGradient(
            colors = leftOrbColorsFull,
            center = Offset.Zero,
            radius = (w * 0.065f * 2.2f).coerceAtLeast(1f)
        )
        val eyeR = w * 0.048f
        eyeIrisBrush = Brush.verticalGradient(
            colors = FROST_IRIS_COLORS,
            startY = -eyeR * 0.90f,
            endY = eyeR * 0.90f
        )
        braidBrushes = Array(5) { seg ->
            val t = seg / 4f
            val segR = (w * (0.044f - t * 0.014f)).coerceAtLeast(0.5f)
            Brush.linearGradient(
                colors = FROST_HAIR_COLORS,
                start = Offset(-segR, -segR),
                end = Offset(segR, segR)
            )
        }
        blizzardRibbonBrush = Brush.horizontalGradient(
            colors = FROST_BLIZZARD_RIBBON_COLORS,
            startX = -w * 0.46f,
            endX = w * 0.46f
        )
        blizzardHaloBrush = Brush.radialGradient(
            colors = FROST_BLIZZARD_HALO_COLORS,
            center = Offset.Zero,
            radius = (w * 0.46f).coerceAtLeast(1f)
        )
        glacierHaloBrush = Brush.radialGradient(
            colors = FROST_GLACIER_HALO_COLORS,
            center = Offset.Zero,
            radius = (w * 0.48f).coerceAtLeast(1f)
        )
    }

    fun ensureHeadBrushes(headR: Float) {
        if (abs(headR - cachedHeadR) < 0.0005f) return
        cachedHeadR = headR
        backHairBrush = Brush.radialGradient(
            colors = FROST_HAIR_COLORS,
            center = Offset(-headR * 0.15f, -headR * 0.25f),
            radius = (headR * 1.38f).coerceAtLeast(1f)
        )
        faceBrush = Brush.radialGradient(
            colors = FROST_SKIN_COLORS,
            center = Offset(0f, -headR * 0.08f),
            radius = (headR * 1.15f).coerceAtLeast(1f)
        )
        bangsBrush = Brush.verticalGradient(
            colors = FROST_HAIR_COLORS,
            startY = -headR * 1.25f,
            endY = headR * 0.16f
        )
    }

    fun ensureTiaraBrushes(tw: Float, th: Float, h: Float) {
        if (abs(tw - cachedTiaraW) < 0.0005f && h == cachedTiaraH) return
        cachedTiaraW = tw
        cachedTiaraH = h
        tiaraHaloBrush = Brush.radialGradient(
            colors = FROST_TIARA_HALO_COLORS,
            center = Offset(0f, -th * 0.70f),
            radius = (tw * 0.42f).coerceAtLeast(1f)
        )
        tiaraBrush = Brush.verticalGradient(
            colors = FROST_TIARA_COLORS,
            startY = -th * 1.18f,
            endY = h * 0.02f
        )
    }
}

internal fun DrawScope.drawFrostQueenMascot(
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
    frostCache: FrostBrushCache? = null
) {
    val cache = frostCache?.also { it.ensureSizeBrushes(w, h) }
    val isHappy = mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER
    val isFever = mood == PipMood.FEVER
    val magicIntensity = (
        0.35f +
            extraPose * 0.65f +
            (if (isHappy) 0.25f else 0f) +
            (if (isFever) 0.25f else 0f)
        ).coerceIn(0f, 1.35f)

    // Glacier palette harmonized with Studio Coat swaps
    val gownPrimary = coat.body
    val gownDeep = coat.shade
    val frostLight = coat.belly
    val iceDiamond = Color(0xFFF4FCFF)
    val auroraMint = coat.accent
    val auroraViolet = Color(0xFFA78BFA)
    val hairBase = Color(0xFFF1F5FB)
    val hairHighlight = Color(0xFFFFFFFF)
    val hairShade = Color(0xFFCBD9EC)
    val skinLight = Color(0xFFFFF4EE)
    val skinShade = Color(0xFFF6D9CC)
    val inkDeep = Color(0xFF16243B)
    val contourW = (w * 0.011f).coerceAtLeast(0.95f)

    // Silky multi-harmonic ethereal levitation & gentle breeze sway
    val hoverSpeed = if (isHappy || isTrickExcited) 1.35f else 1.0f
    val floatX = cos(fxPhase * 0.5f * hoverSpeed) * w * 0.018f
    val floatY = -sin(fxPhase * hoverSpeed) * h * 0.026f - h * 0.018f
    val poiseTilt = sin(fxPhase * hoverSpeed) * 2.4f

    val cx = w * 0.5f + floatX + shiftX * w
    val dy = floatY - jumpVal * h * 0.092f
    val squashX = (1f + (breath - 0.5f) * 0.016f - jumpVal * 0.025f) * scaleX
    val squashY = (1f - (breath - 0.5f) * 0.016f + jumpVal * 0.032f) * scaleY

    // Ground frost-mandala glow and aurora aura
    val shScale = (1f - jumpVal * 0.22f - (-floatY / h).coerceAtLeast(0f) * 0.9f).coerceIn(0.48f, 1f)
    val groundY = h * 0.905f
    if (cache != null && extraPose <= 0.001f) {
        translate(left = cx, top = groundY) {
            scale(scale = shScale, pivot = Offset.Zero) {
                drawOval(
                    brush = cache.groundBrushIdle,
                    topLeft = Offset(-w * 0.34f, -h * 0.045f),
                    size = Size(w * 0.68f, h * 0.090f)
                )
            }
        }
    } else {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    gownPrimary.copy(alpha = 0.34f + extraPose * 0.22f),
                    auroraViolet.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, groundY),
                radius = w * 0.36f * shScale
            ),
            topLeft = Offset(cx - w * 0.34f * shScale, groundY - h * 0.045f * shScale),
            size = Size(w * 0.68f * shScale, h * 0.090f * shScale)
        )
    }
    drawOval(
        color = frostLight.copy(alpha = 0.35f + extraPose * 0.30f),
        topLeft = Offset(cx - w * 0.24f * shScale, groundY - h * 0.024f * shScale),
        size = Size(w * 0.48f * shScale, h * 0.048f * shScale),
        style = Stroke(width = (w * 0.008f).coerceAtLeast(0.8f))
    )

    // Back aurora mist halo + blooming sacred-geometry snowflake mandala
    val auraCenter = Offset(cx, h * 0.48f + dy)
    val auraR = w * (0.44f + extraPose * 0.08f + sin(fxPhase) * 0.015f)
    if (cache != null && extraPose <= 0.001f) {
        val auraScale = auraR / (w * 0.44f)
        translate(left = auraCenter.x, top = auraCenter.y) {
            scale(scale = auraScale, pivot = Offset.Zero) {
                drawCircle(
                    brush = cache.auraBrushIdle,
                    radius = w * 0.44f,
                    center = Offset.Zero
                )
            }
        }
    } else {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    gownPrimary.copy(alpha = 0.20f + extraPose * 0.22f),
                    auroraMint.copy(alpha = 0.10f + extraPose * 0.10f),
                    auroraViolet.copy(alpha = 0.06f + extraPose * 0.08f),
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
        val mandalaAlpha = (0.24f + extraPose * 0.44f + if (isFever) 0.18f else 0f).coerceIn(0f, 0.78f)
        val mandalaR = w * (0.35f + extraPose * 0.09f)
        drawAuroraPrismMandala(
            center = auraCenter,
            radius = mandalaR,
            rotationDeg = (fxPhase * 28f) % 360f,
            primaryColor = frostLight.copy(alpha = mandalaAlpha),
            accentColor = auroraViolet.copy(alpha = mandalaAlpha * 0.90f),
            strokeWidth = (w * 0.011f).coerceAtLeast(0.95f)
        )
    }

    rotate(degrees = tiltDeg + poiseTilt, pivot = Offset(cx, h * 0.54f + dy)) {
        val headR = w * 0.205f * ((squashX + squashY) * 0.5f)
        cache?.ensureHeadBrushes(headR)
        val headCenterY = h * 0.315f + dy
        val headTop = headCenterY - headR
        val neckY = headCenterY + headR * 0.92f
        val shoulderY = neckY + h * 0.036f
        val waistY = shoulderY + h * 0.135f * squashY
        val hemY = h * 0.855f + dy * 0.65f

        // Flowing iridescent aurora-silk shoulder stole (floating celestial ribbons, no ice cape)
        val ribbonWaveA = sin(fxPhase * 1.45f) * w * (0.044f + extraPose * 0.048f)
        val ribbonWaveB = cos(fxPhase * 1.75f + 0.8f) * w * (0.038f + extraPose * 0.042f)
        val shawlSpan = w * (0.40f + extraPose * 0.08f + (if (isHappy) 0.03f else 0f))

        // Upper looping aurora-silk shawl arc behind shoulders
        val auroraShawl = frostScratchPathA.apply {
            rewind()
            moveTo(cx - shawlSpan * 0.96f + ribbonWaveA * 0.6f, hemY - h * 0.10f + ribbonWaveB * 0.35f)
            cubicTo(
                cx - shawlSpan * 1.06f, waistY - h * 0.04f + ribbonWaveA * 0.4f,
                cx - w * 0.24f, shoulderY - h * 0.06f,
                cx, shoulderY + h * 0.01f
            )
            cubicTo(
                cx + w * 0.24f, shoulderY - h * 0.06f,
                cx + shawlSpan * 1.06f, waistY - h * 0.04f - ribbonWaveB * 0.4f,
                cx + shawlSpan * 0.96f - ribbonWaveB * 0.6f, hemY - h * 0.10f - ribbonWaveA * 0.35f
            )
        }
        drawPath(
            path = auroraShawl,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF34D399).copy(alpha = 0.58f),
                    gownPrimary.copy(alpha = 0.72f),
                    auroraViolet.copy(alpha = 0.76f),
                    Color(0xFFF472B6).copy(alpha = 0.62f),
                    Color(0xFF38BDF8).copy(alpha = 0.64f)
                ),
                startX = cx - shawlSpan,
                endX = cx + shawlSpan
            ),
            style = Stroke(width = (w * 0.062f).coerceAtLeast(3.8f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = auroraShawl,
            color = Color.White.copy(alpha = 0.52f),
            style = Stroke(width = (w * 0.014f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
        )

        // Tiny drifting prism sparks dancing off the ribbon tips
        for (side in listOf(-1f, 1f)) {
            val tipX = cx + side * shawlSpan * 0.94f + (if (side < 0f) ribbonWaveA * 0.6f else -ribbonWaveB * 0.6f)
            val tipY = hemY - h * 0.09f + (if (side < 0f) ribbonWaveB * 0.35f else -ribbonWaveA * 0.35f)
            val tw = 0.65f + 0.35f * sin(fxPhase * 2.6f + side)
            drawFacetedPrism(
                center = Offset(tipX, tipY),
                radius = w * 0.026f * tw,
                rotationDeg = (fxPhase * 42f * side) % 360f,
                primaryColor = if (side < 0f) Color(0xFF34D399) else auroraViolet,
                highlightColor = Color.White,
                alpha = 0.85f * tw
            )
        }

        // 1. Modern Voluminous Loose Blowout Back-Cascade (flowing platinum-pearl waves behind shoulders & waist)
        val hairSwayL = sin(fxPhase * 1.15f) * w * (0.016f + extraPose * 0.014f)
        val hairSwayR = cos(fxPhase * 1.25f + 0.7f) * w * (0.016f + extraPose * 0.014f)
        val backHairBottomY = waistY + h * 0.145f
        val backCascade = frostScratchPathA.apply {
            rewind()
            moveTo(cx, headTop - headR * 0.12f)
            // Right crown & outer S-wave cascade
            cubicTo(
                cx + headR * 1.14f, headTop - headR * 0.04f,
                cx + headR * 1.30f, headCenterY + headR * 0.55f,
                cx + headR * 1.16f + hairSwayR * 0.5f, shoulderY + h * 0.055f
            )
            cubicTo(
                cx + headR * 1.38f + hairSwayR, waistY - h * 0.015f,
                cx + headR * 1.24f + hairSwayR * 1.2f, backHairBottomY - h * 0.035f,
                cx + headR * 0.88f + hairSwayR, backHairBottomY
            )
            // Soft layered blowout U-cut tips across the back
            quadraticTo(
                cx + headR * 0.42f + hairSwayR * 0.5f, backHairBottomY + h * 0.032f,
                cx + (hairSwayL + hairSwayR) * 0.3f, backHairBottomY + h * 0.012f
            )
            quadraticTo(
                cx - headR * 0.42f + hairSwayL * 0.5f, backHairBottomY + h * 0.032f,
                cx - headR * 0.88f + hairSwayL, backHairBottomY
            )
            // Left outer S-wave cascade up to crown
            cubicTo(
                cx - headR * 1.24f + hairSwayL * 1.2f, backHairBottomY - h * 0.035f,
                cx - headR * 1.38f + hairSwayL, waistY - h * 0.015f,
                cx - headR * 1.16f + hairSwayL * 0.5f, shoulderY + h * 0.055f
            )
            cubicTo(
                cx - headR * 1.30f, headCenterY + headR * 0.55f,
                cx - headR * 1.14f, headTop - headR * 0.04f,
                cx, headTop - headR * 0.12f
            )
            close()
        }
        drawPath(
            path = backCascade,
            brush = Brush.verticalGradient(
                colors = listOf(
                    hairHighlight,
                    hairBase,
                    hairShade,
                    Color(0xFFB4C6DF)
                ),
                startY = headTop - headR * 0.12f,
                endY = backHairBottomY + h * 0.03f
            )
        )
        // Subtle dimensional inner-wave shadow ribbons in the loose back hair
        for (side in listOf(-1f, 1f)) {
            val waveSway = if (side < 0f) hairSwayL else hairSwayR
            val innerWave = frostScratchPathB.apply {
                rewind()
                moveTo(cx + side * headR * 0.92f, headCenterY + headR * 0.35f)
                cubicTo(
                    cx + side * headR * 1.16f + waveSway * 0.5f, shoulderY + h * 0.04f,
                    cx + side * headR * 0.96f + waveSway * 0.8f, waistY + h * 0.02f,
                    cx + side * headR * 0.72f + waveSway, backHairBottomY - h * 0.015f
                )
            }
            drawPath(
                path = innerWave,
                color = Color(0xFF94A3B8).copy(alpha = 0.42f),
                style = Stroke(width = (w * 0.014f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
            )
        }
        drawPath(
            path = backCascade,
            color = Color(0xFF94A3B8).copy(alpha = 0.72f),
            style = Stroke(width = contourW * 0.92f, join = StrokeJoin.Round)
        )

        // 2. Haute-Couture Aurora Velvet-Satin Evening Gown (classy sweetheart neckline, cinch waist & liquid-satin pleated A-line skirt)
        val skirtW = w * 0.285f * squashX
        val gownSway = sin(fxPhase * 1.15f) * w * (0.012f + extraPose * 0.016f)

        // Delicate collarbone & décolletage skin plate above the sweetheart bodice
        val decolletage = frostScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.095f * squashX, shoulderY + h * 0.008f)
            lineTo(cx + w * 0.095f * squashX, shoulderY + h * 0.008f)
            lineTo(cx + w * 0.088f * squashX, shoulderY + h * 0.062f)
            lineTo(cx - w * 0.088f * squashX, shoulderY + h * 0.062f)
            close()
        }
        drawPath(decolletage, skinLight)

        // Delicate neck
        drawLine(
            color = skinShade,
            start = Offset(cx, neckY - h * 0.008f),
            end = Offset(cx, shoulderY + h * 0.020f),
            strokeWidth = w * 0.062f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = skinLight,
            start = Offset(cx, neckY - h * 0.008f),
            end = Offset(cx, shoulderY + h * 0.018f),
            strokeWidth = w * 0.052f,
            cap = StrokeCap.Round
        )
        // Fine platinum collar necklace with a tiny solitaire diamond drop
        val necklaceArc = frostScratchPathC.apply {
            rewind()
            moveTo(cx - w * 0.036f, shoulderY + h * 0.006f)
            quadraticTo(cx, shoulderY + h * 0.024f, cx + w * 0.036f, shoulderY + h * 0.006f)
        }
        drawPath(
            path = necklaceArc,
            color = Color.White.copy(alpha = 0.88f),
            style = Stroke(width = (w * 0.007f).coerceAtLeast(0.7f), cap = StrokeCap.Round)
        )
        drawCircle(Color(0xFF67E8F9), w * 0.010f, Offset(cx, shoulderY + h * 0.020f))
        drawCircle(Color.White, w * 0.005f, Offset(cx, shoulderY + h * 0.020f))

        // Main Haute-Couture Gown Silhouette (off-shoulder sweetheart bodice + graceful A-line column skirt)
        val bodiceTopY = shoulderY + h * 0.028f
        val gownPath = frostScratchPathA.apply {
            rewind()
            // Left sweetheart bust curve to center dip and right bust curve
            moveTo(cx - w * 0.098f * squashX, bodiceTopY + h * 0.006f)
            quadraticTo(
                cx - w * 0.048f * squashX, bodiceTopY - h * 0.014f,
                cx, bodiceTopY + h * 0.018f
            )
            quadraticTo(
                cx + w * 0.048f * squashX, bodiceTopY - h * 0.014f,
                cx + w * 0.098f * squashX, bodiceTopY + h * 0.006f
            )
            // Tailored corset waist taper
            quadraticTo(
                cx + w * 0.078f * squashX, (bodiceTopY + waistY) * 0.56f,
                cx + w * 0.072f * squashX, waistY
            )
            // Fluid floor-sweeping satin A-line skirt
            cubicTo(
                cx + skirtW * 0.58f + gownSway * 0.35f, waistY + (hemY - waistY) * 0.34f,
                cx + skirtW * 0.94f + gownSway * 0.85f, hemY - h * 0.065f,
                cx + skirtW + gownSway, hemY - h * 0.006f
            )
            // Soft scalloped couture hem
            quadraticTo(
                cx + gownSway * 0.65f, hemY + h * 0.042f,
                cx - skirtW + gownSway, hemY - h * 0.006f
            )
            cubicTo(
                cx - skirtW * 0.94f + gownSway * 0.85f, hemY - h * 0.065f,
                cx - skirtW * 0.58f + gownSway * 0.35f, waistY + (hemY - waistY) * 0.34f,
                cx - w * 0.072f * squashX, waistY
            )
            quadraticTo(
                cx - w * 0.078f * squashX, (bodiceTopY + waistY) * 0.56f,
                cx - w * 0.098f * squashX, bodiceTopY + h * 0.006f
            )
            close()
        }
        // Rich luminous ombre silk gradient (soft ice-pearl bodice -> royal glacier/coat primary -> deep midnight sapphire hem)
        drawPath(
            path = gownPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    frostLight,
                    gownPrimary,
                    gownDeep,
                    Color(0xFF0F172A)
                ),
                startY = bodiceTopY,
                endY = hemY + h * 0.04f
            )
        )

        // Subtle luminous aurora-chiffon center drape & vertical satin fold pleats (gives authentic luxury fabric depth)
        val centerSatinDrape = frostScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.034f * squashX, waistY)
            lineTo(cx + w * 0.034f * squashX, waistY)
            cubicTo(
                cx + skirtW * 0.34f + gownSway * 0.6f, waistY + (hemY - waistY) * 0.52f,
                cx + skirtW * 0.48f + gownSway * 0.9f, hemY - h * 0.03f,
                cx + skirtW * 0.46f + gownSway, hemY + h * 0.018f
            )
            quadraticTo(
                cx + gownSway * 0.7f, hemY + h * 0.038f,
                cx - skirtW * 0.46f + gownSway, hemY + h * 0.018f
            )
            cubicTo(
                cx - skirtW * 0.48f + gownSway * 0.9f, hemY - h * 0.03f,
                cx - skirtW * 0.34f + gownSway * 0.6f, waistY + (hemY - waistY) * 0.52f,
                cx - w * 0.034f * squashX, waistY
            )
            close()
        }
        drawPath(
            path = centerSatinDrape,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.38f),
                    auroraMint.copy(alpha = 0.24f),
                    auroraViolet.copy(alpha = 0.20f),
                    Color.Transparent
                ),
                startY = waistY,
                endY = hemY + h * 0.03f
            )
        )

        // Four vertical couture silk pleat lines with soft pearlescent sheen
        val pleatFractions = floatArrayOf(-0.56f, -0.24f, 0.24f, 0.56f)
        for (pf in pleatFractions) {
            val pleatCurve = frostScratchPathC.apply {
                rewind()
                moveTo(cx + pf * w * 0.056f * squashX, waistY + h * 0.010f)
                quadraticTo(
                    cx + pf * skirtW * 0.55f + gownSway * 0.5f,
                    waistY + (hemY - waistY) * 0.52f,
                    cx + pf * skirtW * 0.88f + gownSway * 0.9f,
                    hemY + h * 0.004f
                )
            }
            drawPath(
                path = pleatCurve,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.42f),
                        frostLight.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    startY = waistY,
                    endY = hemY
                ),
                style = Stroke(width = (w * 0.0085f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
            )
        }

        // Delicate translucent draped chiffon peplum swags hugging the hips (high-fashion evening-gown detail)
        for (side in listOf(-1f, 1f)) {
            val hipSwag = frostScratchPathB.apply {
                rewind()
                moveTo(cx, waistY + h * 0.006f)
                quadraticTo(
                    cx + side * skirtW * 0.34f + gownSway * 0.25f,
                    waistY + (hemY - waistY) * 0.26f,
                    cx + side * skirtW * 0.64f + gownSway * 0.35f,
                    waistY + (hemY - waistY) * 0.22f
                )
                quadraticTo(
                    cx + side * skirtW * 0.42f + gownSway * 0.20f,
                    waistY + (hemY - waistY) * 0.08f,
                    cx + side * w * 0.072f * squashX,
                    waistY
                )
                close()
            }
            drawPath(
                path = hipSwag,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.52f),
                        frostLight.copy(alpha = 0.32f),
                        auroraViolet.copy(alpha = 0.18f)
                    ),
                    start = Offset(cx, waistY),
                    end = Offset(cx + side * skirtW * 0.65f, waistY + (hemY - waistY) * 0.25f)
                )
            )
            drawPath(
                path = hipSwag,
                color = Color.White.copy(alpha = 0.65f),
                style = Stroke(width = (w * 0.007f).coerceAtLeast(0.7f), join = StrokeJoin.Round)
            )
        }

        // Fine silver-diamond constellation embroidery along the lower hem
        val hemBorder = frostScratchPathC.apply {
            rewind()
            moveTo(cx - skirtW * 0.92f + gownSway * 0.9f, hemY - h * 0.018f)
            quadraticTo(
                cx + gownSway * 0.65f,
                hemY + h * 0.026f,
                cx + skirtW * 0.92f + gownSway * 0.9f,
                hemY - h * 0.018f
            )
        }
        drawPath(
            path = hemBorder,
            color = Color.White.copy(alpha = 0.68f),
            style = Stroke(width = (w * 0.008f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
        )
        for (idx in -2..2) {
            val t = idx / 2.5f
            val hx = cx + t * skirtW * 0.78f + gownSway * 0.8f
            val hy = hemY - h * 0.004f + (1f - t * t) * h * 0.016f
            val tw = 0.65f + 0.35f * sin(fxPhase * 2.2f + idx)
            drawStarSpark(Offset(hx, hy), w * 0.014f * tw, Color.White.copy(alpha = 0.88f * tw))
        }

        // Crisp couture gown outer contour
        drawPath(
            path = gownPath,
            color = Color(0xFF0F172A).copy(alpha = 0.72f),
            style = Stroke(width = contourW * 0.92f, join = StrokeJoin.Round)
        )

        // Sculpted Platinum-Crystal Sweetheart Neckline Piping & Off-Shoulder Draped Straps
        val sweetheartTrim = frostScratchPathB.apply {
            rewind()
            moveTo(cx - w * 0.124f * squashX, bodiceTopY + h * 0.018f)
            quadraticTo(
                cx - w * 0.104f * squashX, bodiceTopY + h * 0.004f,
                cx - w * 0.095f * squashX, bodiceTopY + h * 0.006f
            )
            quadraticTo(
                cx - w * 0.048f * squashX, bodiceTopY - h * 0.014f,
                cx, bodiceTopY + h * 0.018f
            )
            quadraticTo(
                cx + w * 0.048f * squashX, bodiceTopY - h * 0.014f,
                cx + w * 0.095f * squashX, bodiceTopY + h * 0.006f
            )
            quadraticTo(
                cx + w * 0.104f * squashX, bodiceTopY + h * 0.004f,
                cx + w * 0.124f * squashX, bodiceTopY + h * 0.018f
            )
        }
        drawPath(
            path = sweetheartTrim,
            color = Color.White.copy(alpha = 0.92f),
            style = Stroke(width = (w * 0.014f).coerceAtLeast(1.1f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = sweetheartTrim,
            color = Color(0xFF67E8F9).copy(alpha = 0.75f),
            style = Stroke(width = (w * 0.006f).coerceAtLeast(0.6f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Subtle vertical corset boning sheen on bodice
        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(cx - w * 0.036f * squashX, bodiceTopY + h * 0.008f),
            end = Offset(cx - w * 0.028f * squashX, waistY - h * 0.004f),
            strokeWidth = (w * 0.006f).coerceAtLeast(0.6f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(cx + w * 0.036f * squashX, bodiceTopY + h * 0.008f),
            end = Offset(cx + w * 0.028f * squashX, waistY - h * 0.004f),
            strokeWidth = (w * 0.006f).coerceAtLeast(0.6f),
            cap = StrokeCap.Round
        )

        // Petite Diamond-Cut Solitaire Prism Brooch at Sweetheart Center
        drawFacetedPrism(
            center = Offset(cx, bodiceTopY + h * 0.020f),
            radius = w * 0.022f,
            rotationDeg = 0f,
            primaryColor = Color(0xFF67E8F9),
            highlightColor = Color.White,
            alpha = 0.98f,
            spectrumAccent = auroraViolet
        )

        // Sleek Platinum Filigree Waist Sash with Center Prism Clasp
        val waistBelt = frostScratchPathC.apply {
            rewind()
            moveTo(cx - w * 0.073f * squashX, waistY - h * 0.002f)
            quadraticTo(cx, waistY + h * 0.016f, cx + w * 0.073f * squashX, waistY - h * 0.002f)
        }
        drawPath(
            path = waistBelt,
            color = Color.White.copy(alpha = 0.92f),
            style = Stroke(width = (w * 0.016f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
        )
        drawPath(
            path = waistBelt,
            color = auroraMint.copy(alpha = 0.78f),
            style = Stroke(width = (w * 0.007f).coerceAtLeast(0.65f), cap = StrokeCap.Round)
        )
        drawFacetedPrism(
            center = Offset(cx, waistY + h * 0.009f),
            radius = w * 0.018f,
            rotationDeg = 45f,
            primaryColor = auroraMint,
            highlightColor = Color.White,
            alpha = 0.95f
        )

        // 3. Graceful Arms with Sheer Iridescent Chiffon Bishop Sleeves & Pearl Cuffs
        val castLift = if (isHappy || isTrickExcited) 1f else extraPose
        // Left arm (her right): poised gently outward, sweeps high when casting/cheering!
        val leftShoulder = Offset(cx - w * 0.110f * squashX, shoulderY + h * 0.022f)
        val leftAngle = 24f + sin(fxPhase) * 5f + castLift * 88f
        val leftHandPos = run {
            val rad = Math.toRadians((90.0 + leftAngle))
            val len = w * 0.165f
            Offset(leftShoulder.x + (cos(rad) * len).toFloat(), leftShoulder.y + (sin(rad) * len).toFloat())
        }
        val leftElbow = Offset((leftShoulder.x + leftHandPos.x) * 0.54f, (leftShoulder.y + leftHandPos.y) * 0.54f)
        // Bare arm inside sheer chiffon bishop sleeve
        drawLine(
            color = skinLight,
            start = leftShoulder,
            end = leftHandPos,
            strokeWidth = w * 0.032f,
            cap = StrokeCap.Round
        )
        // Sheer billowy chiffon sleeve overlay from off-shoulder to wrist
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    frostLight.copy(alpha = 0.62f),
                    gownPrimary.copy(alpha = 0.46f),
                    auroraViolet.copy(alpha = 0.36f)
                ),
                start = leftShoulder,
                end = leftHandPos
            ),
            start = leftShoulder,
            end = Offset((leftElbow.x + leftHandPos.x) * 0.52f, (leftElbow.y + leftHandPos.y) * 0.52f),
            strokeWidth = w * 0.056f,
            cap = StrokeCap.Round
        )
        // Platinum pearl wrist cuff
        drawCircle(Color.White, w * 0.020f, Offset((leftElbow.x + leftHandPos.x) * 0.56f, (leftElbow.y + leftHandPos.y) * 0.56f))
        drawCircle(skinLight, w * 0.024f, leftHandPos)

        // Right arm (her left): gracefully raised channeling refracted aurora prism light!
        val rightShoulder = Offset(cx + w * 0.110f * squashX, shoulderY + h * 0.022f)
        val rightAngle = -58f - sin(fxPhase * 1.15f) * 8f - castLift * 44f
        val rightHandPos = run {
            val rad = Math.toRadians((90.0 + rightAngle))
            val len = w * 0.180f
            Offset(rightShoulder.x + (cos(rad) * len).toFloat(), rightShoulder.y + (sin(rad) * len).toFloat())
        }
        val rightElbow = Offset((rightShoulder.x + rightHandPos.x) * 0.54f, (rightShoulder.y + rightHandPos.y) * 0.54f)
        drawLine(
            color = skinLight,
            start = rightShoulder,
            end = rightHandPos,
            strokeWidth = w * 0.032f,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    frostLight.copy(alpha = 0.62f),
                    gownPrimary.copy(alpha = 0.46f),
                    auroraViolet.copy(alpha = 0.36f)
                ),
                start = rightShoulder,
                end = rightHandPos
            ),
            start = rightShoulder,
            end = Offset((rightElbow.x + rightHandPos.x) * 0.52f, (rightElbow.y + rightHandPos.y) * 0.52f),
            strokeWidth = w * 0.056f,
            cap = StrokeCap.Round
        )
        drawCircle(Color.White, w * 0.020f, Offset((rightElbow.x + rightHandPos.x) * 0.56f, (rightElbow.y + rightHandPos.y) * 0.56f))
        drawCircle(skinLight, w * 0.024f, rightHandPos)

        // LIVE CONJURED SPINNING 3D FACETED DIAMOND PRISM & REFRACTING RAINBOW LIGHT RINGS!
        val orbCenter = Offset(
            rightHandPos.x + w * 0.048f,
            rightHandPos.y - h * (0.076f + sin(fxPhase * 2f) * 0.014f)
        )
        val orbR = w * (0.078f + extraPose * 0.034f + if (isFever) 0.020f else 0f)
        // Radiant spectrum halo around the floating prism
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFF34D399).copy(alpha = 0.44f * magicIntensity.coerceAtMost(1f)),
                    auroraViolet.copy(alpha = 0.30f),
                    Color.Transparent
                ),
                center = orbCenter,
                radius = orbR * 2.25f
            ),
            radius = orbR * 2.25f,
            center = orbCenter
        )
        // Refracting tilted spectrum orbit ring around the prism
        rotate(degrees = (fxPhase * 36f) % 360f, pivot = orbCenter) {
            drawOval(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF34D399),
                        Color(0xFF38BDF8),
                        Color(0xFFA78BFA),
                        Color(0xFFF472B6),
                        Color(0xFFFDE047),
                        Color(0xFF34D399)
                    ),
                    center = orbCenter
                ),
                topLeft = Offset(orbCenter.x - orbR * 1.48f, orbCenter.y - orbR * 0.52f),
                size = Size(orbR * 2.96f, orbR * 1.04f),
                style = Stroke(width = (w * 0.013f).coerceAtLeast(1.0f))
            )
        }
        // Spinning 3D faceted diamond prism hovering right above her open palm!
        drawFacetedPrism(
            center = orbCenter,
            radius = orbR * 0.96f,
            rotationDeg = sin(fxPhase * 1.5f) * 18f,
            primaryColor = Color(0xFF38BDF8),
            highlightColor = Color.White,
            alpha = 1f,
            spectrumAccent = Color(0xFFA78BFA)
        )

        // Secondary twin prism-bloom above left hand during Cheer/Victory/Fever/Tricks!
        if (castLift > 0.25f) {
            val leftOrb = Offset(leftHandPos.x - w * 0.032f, leftHandPos.y - h * 0.068f)
            val lR = w * 0.068f * castLift
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFA78BFA).copy(alpha = 0.62f * castLift), Color.Transparent),
                    center = leftOrb,
                    radius = lR * 2.2f
                ),
                radius = lR * 2.2f,
                center = leftOrb
            )
            drawFacetedPrism(
                center = leftOrb,
                radius = lR * 0.92f,
                rotationDeg = -(fxPhase * 48f) % 360f,
                primaryColor = Color(0xFF34D399),
                highlightColor = Color.White,
                alpha = castLift,
                spectrumAccent = Color(0xFFF472B6)
            )
        }

        // Swirling iridescent rainbow aurora light ribbon weaving from her conjured prism
        val ribbonWave = sin(fxPhase * 1.6f) * w * 0.048f
        val auroraRibbon = frostScratchPathC.apply {
            rewind()
            moveTo(orbCenter.x, orbCenter.y)
            cubicTo(
                orbCenter.x + w * 0.15f, orbCenter.y - h * 0.09f + ribbonWave,
                cx + w * 0.28f, headCenterY - h * 0.06f - ribbonWave,
                cx + w * 0.06f, headTop - h * 0.08f + ribbonWave * 0.4f
            )
        }
        drawPath(
            path = auroraRibbon,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color(0xFF34D399).copy(alpha = 0.72f),
                    Color(0xFF38BDF8).copy(alpha = 0.65f),
                    Color(0xFFA78BFA).copy(alpha = 0.50f),
                    Color(0xFFF472B6).copy(alpha = 0.28f),
                    Color.Transparent
                ),
                start = orbCenter,
                end = Offset(cx + w * 0.06f, headTop - h * 0.08f)
            ),
            style = Stroke(width = (w * (0.022f + extraPose * 0.015f)).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        )

        // 4. Modern Stylish Front-Draped Loose S-Wave Locks (replaces Elsa side-braid!)
        fun drawFrontLooseWaveLock(side: Float) {
            val lockSway = sin(fxPhase * 1.35f + side * 0.9f) * w * (0.012f + extraPose * 0.012f)
            val startX = cx + side * headR * 0.84f
            val startY = headCenterY + headR * 0.26f
            val endY = waistY + h * 0.035f
            val lockPath = frostScratchPathB.apply {
                rewind()
                moveTo(startX - side * w * 0.024f, startY)
                cubicTo(
                    startX + side * w * 0.052f, shoulderY - h * 0.010f,
                    startX + side * w * 0.012f + lockSway * 0.6f, shoulderY + h * 0.065f,
                    startX + side * w * 0.036f + lockSway, endY
                )
                quadraticTo(
                    startX + side * w * 0.004f + lockSway, endY + h * 0.018f,
                    startX - side * w * 0.016f + lockSway * 0.8f, endY - h * 0.010f
                )
                cubicTo(
                    startX - side * w * 0.034f + lockSway * 0.5f, shoulderY + h * 0.055f,
                    startX - side * w * 0.006f, shoulderY + h * 0.004f,
                    startX - side * w * 0.024f, startY
                )
                close()
            }
            drawPath(
                path = lockPath,
                brush = Brush.verticalGradient(
                    colors = listOf(hairHighlight, hairBase, hairShade),
                    startY = startY,
                    endY = endY + h * 0.02f
                )
            )
            // Glossy S-wave specular strand highlight
            val highlightCurve = frostScratchPathC.apply {
                rewind()
                moveTo(startX + side * w * 0.006f, startY + h * 0.018f)
                quadraticTo(
                    startX + side * w * 0.028f + lockSway * 0.4f,
                    shoulderY + h * 0.035f,
                    startX + side * w * 0.014f + lockSway * 0.8f,
                    endY - h * 0.022f
                )
            }
            drawPath(
                path = highlightCurve,
                color = Color.White.copy(alpha = 0.82f),
                style = Stroke(width = (w * 0.010f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
            )
            drawPath(
                path = lockPath,
                color = Color(0xFF94A3B8).copy(alpha = 0.68f),
                style = Stroke(width = contourW * 0.78f, join = StrokeJoin.Round)
            )
        }
        drawFrontLooseWaveLock(-1f)
        drawFrontLooseWaveLock(1f)

        // Face, glacier eyes, winged lashes, and bangs
        if (cache != null) {
            translate(left = cx, top = headCenterY) {
                val facePath = frostScratchPathA.apply {
                    rewind()
                    val fLeft = -headR * 0.88f
                    val fRight = headR * 0.88f
                    val fTop = -headR * 0.86f
                    val fBot = headR * 0.96f
                    moveTo(0f, fTop)
                    cubicTo(headR * 0.62f, fTop, fRight, -headR * 0.25f, fRight, headR * 0.22f)
                    cubicTo(fRight, fBot - headR * 0.20f, headR * 0.36f, fBot, 0f, fBot)
                    cubicTo(-headR * 0.36f, fBot, fLeft, fBot - headR * 0.20f, fLeft, headR * 0.22f)
                    cubicTo(fLeft, -headR * 0.25f, -headR * 0.62f, fTop, 0f, fTop)
                    close()
                }
                drawPath(path = facePath, brush = cache.faceBrush)
                drawPath(
                    path = facePath,
                    color = Color(0xFFD8B4A6).copy(alpha = 0.72f),
                    style = Stroke(width = contourW * 0.85f)
                )
            }
        } else {
            val facePath = frostScratchPathA.apply {
                rewind()
                val fLeft = cx - headR * 0.88f
                val fRight = cx + headR * 0.88f
                val fTop = headCenterY - headR * 0.86f
                val fBot = headCenterY + headR * 0.96f
                moveTo(cx, fTop)
                cubicTo(cx + headR * 0.62f, fTop, fRight, headCenterY - headR * 0.25f, fRight, headCenterY + headR * 0.22f)
                cubicTo(fRight, fBot - headR * 0.20f, cx + headR * 0.36f, fBot, cx, fBot)
                cubicTo(cx - headR * 0.36f, fBot, fLeft, fBot - headR * 0.20f, fLeft, headCenterY + headR * 0.22f)
                cubicTo(fLeft, headCenterY - headR * 0.25f, cx - headR * 0.62f, fTop, cx, fTop)
                close()
            }
            drawPath(
                path = facePath,
                brush = Brush.radialGradient(
                    colors = FROST_SKIN_COLORS,
                    center = Offset(cx, headCenterY - headR * 0.08f),
                    radius = headR * 1.15f
                )
            )
            drawPath(
                path = facePath,
                color = Color(0xFFD8B4A6).copy(alpha = 0.72f),
                style = Stroke(width = contourW * 0.85f)
            )
        }

        // Delicate frosted rose blush cheeks
        val eyeY = headCenterY + headR * 0.14f
        val eyeX = headR * 0.39f
        val leftEye = Offset(cx - eyeX, eyeY)
        val rightEye = Offset(cx + eyeX, eyeY)
        val blushAlpha = if (isHappy) 0.44f else 0.26f
        drawOval(
            color = Color(0xFFFDA4AF).copy(alpha = blushAlpha),
            topLeft = Offset(leftEye.x - w * 0.068f, eyeY + headR * 0.22f),
            size = Size(w * 0.095f, h * 0.044f)
        )
        drawOval(
            color = Color(0xFFFDA4AF).copy(alpha = blushAlpha),
            topLeft = Offset(rightEye.x - w * 0.027f, eyeY + headR * 0.22f),
            size = Size(w * 0.095f, h * 0.044f)
        )

        // Delicate sculpted platinum-taupe eyebrows
        val browCol = Color(0xFF64748B)
        val browY = eyeY - headR * 0.38f
        val browStroke = (w * 0.011f).coerceAtLeast(0.95f)
        drawLine(browCol, Offset(leftEye.x - headR * 0.22f, browY + headR * 0.04f), Offset(leftEye.x + headR * 0.16f, browY - headR * 0.04f), browStroke, StrokeCap.Round)
        drawLine(browCol, Offset(rightEye.x - headR * 0.16f, browY - headR * 0.04f), Offset(rightEye.x + headR * 0.22f, browY + headR * 0.04f), browStroke, StrokeCap.Round)

        // LUMINOUS MULTI-LAYERED GLACIER EYES WITH WINGED LASHES!
        when {
            mood == PipMood.CHEER || mood == PipMood.VICTORY -> {
                drawHappyArcEye(leftEye, w * 0.052f, inkDeep)
                drawHappyArcEye(rightEye, w * 0.052f, inkDeep)
                // Delicate outer lash flicks
                drawLine(inkDeep, Offset(leftEye.x - w * 0.052f, eyeY + w * 0.008f), Offset(leftEye.x - w * 0.070f, eyeY - w * 0.010f), browStroke, StrokeCap.Round)
                drawLine(inkDeep, Offset(rightEye.x + w * 0.052f, eyeY + w * 0.008f), Offset(rightEye.x + w * 0.070f, eyeY - w * 0.010f), browStroke, StrokeCap.Round)
            }
            isBlinking -> {
                val blinkPathL = frostScratchPathB.apply {
                    rewind()
                    moveTo(leftEye.x - w * 0.052f, eyeY)
                    quadraticTo(leftEye.x, eyeY + w * 0.022f, leftEye.x + w * 0.048f, eyeY)
                }
                drawPath(blinkPathL, inkDeep, style = Stroke((w * 0.018f).coerceAtLeast(1.3f), cap = StrokeCap.Round))
                val blinkPathR = frostScratchPathB.apply {
                    rewind()
                    moveTo(rightEye.x - w * 0.048f, eyeY)
                    quadraticTo(rightEye.x, eyeY + w * 0.022f, rightEye.x + w * 0.052f, eyeY)
                }
                drawPath(blinkPathR, inkDeep, style = Stroke((w * 0.018f).coerceAtLeast(1.3f), cap = StrokeCap.Round))
            }
            mood == PipMood.OOPS -> {
                val r = w * 0.042f
                drawCircle(Color.White, r, leftEye)
                drawCircle(Color.White, r, rightEye)
                drawCircle(Color(0xFF0284C7), r * 0.65f, leftEye)
                drawCircle(Color(0xFF0284C7), r * 0.65f, rightEye)
                drawCircle(inkDeep, r * 0.36f, leftEye)
                drawCircle(inkDeep, r * 0.36f, rightEye)
                drawCircle(Color.White, r * 0.24f, Offset(leftEye.x - r * 0.22f, leftEye.y - r * 0.22f))
                drawCircle(Color.White, r * 0.24f, Offset(rightEye.x - r * 0.22f, rightEye.y - r * 0.22f))
                drawCircle(inkDeep, r, leftEye, style = Stroke(browStroke))
                drawCircle(inkDeep, r, rightEye, style = Stroke(browStroke))
            }
            else -> {
                fun drawGlacierEye(center: Offset, isLeft: Boolean) {
                    val dir = if (isLeft) -1f else 1f
                    val eyeR = w * 0.048f
                    // Soft sclera
                    drawOval(
                        color = Color.White,
                        topLeft = Offset(center.x - eyeR * 1.08f, center.y - eyeR * 1.12f),
                        size = Size(eyeR * 2.16f, eyeR * 2.12f)
                    )
                    // Luminous vertical glacier iris gradient (royal sapphire -> crystalline aqua -> diamond cyan)
                    if (cache != null) {
                        translate(left = center.x, top = center.y) {
                            drawCircle(
                                brush = cache.eyeIrisBrush,
                                radius = eyeR * 0.88f,
                                center = Offset.Zero
                            )
                        }
                    } else {
                        drawCircle(
                            brush = Brush.verticalGradient(
                                colors = FROST_IRIS_COLORS,
                                startY = center.y - eyeR * 0.90f,
                                endY = center.y + eyeR * 0.90f
                            ),
                            radius = eyeR * 0.88f,
                            center = center
                        )
                    }
                    if (isFever) {
                        // Incandescent diamond-star eyes in Fever mode!
                        drawStarSpark(center, eyeR * 0.78f, Color.White)
                    } else {
                        // Deep royal pupil
                        drawCircle(inkDeep, eyeR * 0.44f, center)
                        // Lower luminescent ice crescent glow
                        drawArc(
                            color = frostLight.copy(alpha = 0.88f),
                            startAngle = 25f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = Offset(center.x - eyeR * 0.62f, center.y - eyeR * 0.62f),
                            size = Size(eyeR * 1.24f, eyeR * 1.24f),
                            style = Stroke((eyeR * 0.20f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
                        )
                        // Crisp starry twin specular catchlights
                        drawCircle(Color.White, eyeR * 0.30f, Offset(center.x - eyeR * 0.28f, center.y - eyeR * 0.30f))
                        drawCircle(Color.White.copy(alpha = 0.85f), eyeR * 0.14f, Offset(center.x + eyeR * 0.24f, center.y + eyeR * 0.22f))
                    }
                    // Sculpted upper winged eyelash arch
                    val lashPath = frostScratchPathB.apply {
                        rewind()
                        moveTo(center.x - eyeR * 1.05f, center.y - eyeR * 0.22f)
                        quadraticTo(center.x, center.y - eyeR * 1.38f, center.x + eyeR * 1.05f, center.y - eyeR * 0.22f)
                    }
                    drawPath(
                        lashPath,
                        inkDeep,
                        style = Stroke(width = (w * 0.020f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
                    )
                    // Delicate outward winged eyelash flick
                    drawLine(
                        inkDeep,
                        Offset(center.x + dir * eyeR * 0.96f, center.y - eyeR * 0.28f),
                        Offset(center.x + dir * eyeR * 1.38f, center.y - eyeR * 0.68f),
                        (w * 0.014f).coerceAtLeast(1.1f),
                        StrokeCap.Round
                    )
                }
                drawGlacierEye(leftEye, isLeft = true)
                drawGlacierEye(rightEye, isLeft = false)
            }
        }

        // Expressive Princess Mouth
        val mouthY = eyeY + headR * 0.44f
        when {
            isHappy -> {
                val smileW = w * 0.095f
                val smileH = h * 0.045f
                val smile = frostScratchPathB.apply {
                    rewind()
                    moveTo(cx - smileW * 0.5f, mouthY - smileH * 0.10f)
                    quadraticTo(cx, mouthY + smileH * 0.92f, cx + smileW * 0.5f, mouthY - smileH * 0.10f)
                    close()
                }
                drawPath(smile, Color(0xFFE11D48).copy(alpha = 0.88f))
                drawPath(smile, Color(0xFF9F1239), style = Stroke((w * 0.010f).coerceAtLeast(0.85f), join = StrokeJoin.Round))
            }
            mood == PipMood.OOPS -> {
                drawCircle(Color(0xFFE11D48).copy(alpha = 0.85f), w * 0.018f, Offset(cx, mouthY + h * 0.008f))
            }
            else -> {
                val sereneSmile = frostScratchPathB.apply {
                    rewind()
                    moveTo(cx - w * 0.044f, mouthY)
                    quadraticTo(cx, mouthY + h * 0.022f, cx + w * 0.044f, mouthY)
                }
                drawPath(
                    sereneSmile,
                    Color(0xFFBE4B62),
                    style = Stroke(width = (w * 0.015f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
                )
            }
        }

        // MODERN VOLUMINOUS PLATINUM CURTAIN-WAVE BANGS & CHEEK-FRAMING TENDRILS!
        fun DrawScope.drawModernPlatinumCurtainWavesLocal(bangsBrush: Brush) {
            // Sweeping right curtain-wave bang with long cheek-framing tendril
            val rightCurtain = frostScratchPathA.apply {
                rewind()
                moveTo(-headR * 0.14f, -headR * 1.12f)
                cubicTo(
                    headR * 0.34f, -headR * 1.32f,
                    headR * 0.94f, -headR * 1.12f,
                    headR * 1.14f, -headR * 0.44f
                )
                cubicTo(
                    headR * 1.24f, headR * 0.04f,
                    headR * 1.14f, headR * 0.38f,
                    headR * 0.94f, headR * 0.54f
                )
                // Feathered tendril tip curving outward into front shoulder waves
                quadraticTo(
                    headR * 0.88f, headR * 0.18f,
                    headR * 0.82f, -headR * 0.22f
                )
                cubicTo(
                    headR * 0.64f, -headR * 0.56f,
                    headR * 0.22f, -headR * 0.44f,
                    -headR * 0.14f, -headR * 0.72f
                )
                close()
            }
            drawPath(path = rightCurtain, brush = bangsBrush)
            drawPath(
                path = rightCurtain,
                color = Color(0xFF94A3B8).copy(alpha = 0.68f),
                style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round)
            )

            // Airy left curtain-wave bang with face-framing S-tendril
            val leftCurtain = frostScratchPathA.apply {
                rewind()
                moveTo(-headR * 0.12f, -headR * 1.12f)
                cubicTo(
                    -headR * 0.56f, -headR * 1.26f,
                    -headR * 1.02f, -headR * 0.96f,
                    -headR * 1.14f, -headR * 0.38f
                )
                cubicTo(
                    -headR * 1.22f, headR * 0.06f,
                    -headR * 1.12f, headR * 0.36f,
                    -headR * 0.94f, headR * 0.50f
                )
                quadraticTo(
                    -headR * 0.88f, headR * 0.14f,
                    -headR * 0.80f, -headR * 0.24f
                )
                cubicTo(
                    -headR * 0.60f, -headR * 0.54f,
                    -headR * 0.30f, -headR * 0.48f,
                    -headR * 0.12f, -headR * 0.72f
                )
                close()
            }
            drawPath(path = leftCurtain, brush = bangsBrush)
            drawPath(
                path = leftCurtain,
                color = Color(0xFF94A3B8).copy(alpha = 0.68f),
                style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round)
            )

            // Glossy platinum-white curtain wave specular ribbons
            val hairSheen = frostScratchPathB.apply {
                rewind()
                moveTo(-headR * 0.04f, -headR * 0.98f)
                quadraticTo(headR * 0.48f, -headR * 1.12f, headR * 0.92f, -headR * 0.54f)
                moveTo(-headR * 0.20f, -headR * 0.94f)
                quadraticTo(-headR * 0.64f, -headR * 1.02f, -headR * 0.94f, -headR * 0.48f)
            }
            drawPath(
                hairSheen,
                Color.White.copy(alpha = 0.88f),
                style = Stroke(width = (w * 0.020f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
            )
        }

        if (cache != null) {
            translate(left = cx, top = headCenterY) {
                drawModernPlatinumCurtainWavesLocal(cache.bangsBrush)
            }
        } else {
            val fallbackBangsBrush = Brush.verticalGradient(
                colors = FROST_HAIR_COLORS,
                startY = -headR * 1.28f,
                endY = headR * 0.56f
            )
            translate(left = cx, top = headCenterY) {
                drawModernPlatinumCurtainWavesLocal(fallbackBangsBrush)
            }
        }

        // Equippable hats (including Freya's Prism Crown & Borealis Halo)
        if (effectiveHat == "hat_none") {
            // Subtle innate faceted prism hairpin sparkle
            drawFacetedPrism(
                center = Offset(cx - headR * 0.38f, headTop + headR * 0.08f),
                radius = w * 0.032f,
                rotationDeg = sin(fxPhase * 1.4f) * 14f,
                primaryColor = Color(0xFF38BDF8),
                highlightColor = Color.White,
                alpha = 0.95f,
                spectrumAccent = auroraViolet
            )
        } else {
            drawMascotHat(effectiveHat, "mascot_frost_queen", cx, headTop - headR * 0.12f, headR * 2.0f, eyeY, w, h, frostCache = cache)
        }
    }

    // Foreground rising rainbow aurora sparks and spinning translucent diamond prisms
    val twoPi = (2.0 * PI).toFloat()
    val prismColors = listOf(Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFFF472B6))
    for (i in 0 until 4) {
        val norm = ((fxPhase / twoPi) + i * 0.25f) % 1f
        val mx = w * (0.14f + i * 0.24f) + sin(fxPhase + i * 1.7f) * w * 0.035f
        val my = h * (0.86f - norm * 0.72f)
        val fade = sin(norm * PI).toFloat().coerceIn(0f, 1f)
        if (i % 2 == 0) {
            drawFacetedPrism(
                center = Offset(mx, my),
                radius = w * (0.028f + extraPose * 0.011f),
                rotationDeg = (fxPhase * 42f + i * 55f) % 360f,
                primaryColor = prismColors[i % prismColors.size],
                highlightColor = Color.White,
                alpha = 0.88f * fade,
                spectrumAccent = prismColors[(i + 2) % prismColors.size]
            )
        } else {
            drawStarSpark(
                center = Offset(mx, my),
                r = w * 0.028f * fade,
                color = prismColors[i % prismColors.size].copy(alpha = 0.90f * fade)
            )
        }
    }
}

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
    frostCache: FrostBrushCache? = null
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
    frostCache: FrostBrushCache? = null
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
    frostCache: FrostBrushCache? = null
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

