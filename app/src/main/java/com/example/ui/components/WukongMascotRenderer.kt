package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val wukongScratchPathA = Path()
private val wukongScratchPathB = Path()
private val wukongScratchPathC = Path()

private val WUKONG_SKIN_COLORS = listOf(
    Color(0xFFFFF4E8),
    Color(0xFFF3C8A2),
    Color(0xFFD89B6E)
)
// Rich warm chestnut-russet monkey fur — clearly distinct from metallic gold plates & circlet
private val WUKONG_HAIR_COLORS = listOf(
    Color(0xFFD67C29),
    Color(0xFFA64B14),
    Color(0xFF722C0A),
    Color(0xFF421705)
)
private val WUKONG_IRIS_COLORS = listOf(
    Color(0xFF922014),
    Color(0xFFD95B0E),
    Color(0xFFF6C21A),
    Color(0xFFFFF7D1)
)
private val WUKONG_CAPE_COLORS = listOf(
    Color(0xFFD62B2B),
    Color(0xFFA91919),
    Color(0xFF7C1111),
    Color(0xFF4D0A0A)
)

/**
 * Pre-allocated palette & gradient cache for Sun Wukong (Spark Rookie collectible aesthetic)
 * with crisp material distinction between brushed forged gold, burnished dark leather,
 * matte-satin woven imperial crimson fabric, dark lacquered iron staff, and warm russet fur.
 */
internal class WukongBrushCache(val coat: MascotCoatColors) {
    val armorLight: Color = coat.body
    val armorDeep: Color = coat.shade
    val trimHighlight: Color = coat.belly
    val cloakAccent: Color = coat.accent

    val furHighlight: Color = Color(0xFFF2BE66)
    val furMid: Color = Color(0xFF9F4915)
    val furDark: Color = Color(0xFF4C1C07)
    val skinLight: Color = Color(0xFFFFF4E8)
    val skinMid: Color = Color(0xFFF1C39B)
    val skinShade: Color = Color(0xFFC58257)
    val inkOutline: Color = Color(0xFF231008)

    val goldBright: Color = Color(0xFFFFF2B2)
    val goldRich: Color = Color(0xFFE5A216)
    val goldDeep: Color = Color(0xFF7F4709)
    val leatherLight: Color = Color(0xFF6E3C1F)
    val leatherMid: Color = Color(0xFF4A2511)
    val leatherDark: Color = Color(0xFF291207)
    val leatherStitch: Color = Color(0xFFC68E57)

    val crimsonBright: Color = Color(0xFFE23834)
    val crimsonRich: Color = Color(0xFFB31C1C)
    val crimsonDeep: Color = Color(0xFF6B0F0F)
    val obsidianMetal: Color = Color(0xFF231515)
    val ironHighlight: Color = Color(0xFF695553)
    val cloudIvory: Color = Color(0xFFFFFCF3)
    val cloudGold: Color = Color(0xFFFBE197)
    val cloudAmber: Color = Color(0xFFDF9320)
    val cloudShadow: Color = Color(0xFFB56914)

    // Brushed forged-gold armour plate gradient
    val armorBrush: Brush = Brush.verticalGradient(
        colors = listOf(trimHighlight, armorLight, armorDeep, Color(0xFF6E3C07))
    )
    // Woven matte-satin crimson silk gradient
    val cloakBrush: Brush = Brush.verticalGradient(
        colors = listOf(crimsonBright, cloakAccent, crimsonDeep)
    )
    // Burnished saddle-leather gradient for harness, belt, under-pauldrons & boots
    val leatherBrush: Brush = Brush.verticalGradient(
        colors = listOf(leatherLight, leatherMid, leatherDark)
    )
    // Metallic gold trim, circlet & Ruyi staff end-cap gradient
    val goldBrush: Brush = Brush.verticalGradient(
        colors = listOf(Color(0xFFFFFAE0), goldBright, goldRich, goldDeep)
    )
    val furBrush: Brush = Brush.verticalGradient(colors = WUKONG_HAIR_COLORS)
    val tigerPeltBrush: Brush = Brush.verticalGradient(
        colors = listOf(Color(0xFFE5B44B), Color(0xFFC4811F), Color(0xFF8C510E))
    )
    val phoenixPlumeBrush: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFBEB), Color(0xFFFACC15), Color(0xFFF97316), crimsonRich, crimsonDeep)
    )
    // Dark lacquered ironwood / obsidian shaft for crisp contrast against golden ends
    val staffShaftBrush: Brush = Brush.horizontalGradient(
        colors = listOf(Color(0xFF3E2625), Color(0xFF1E1212), Color(0xFF100808))
    )

    private var cachedHeadR = -1f
    private var cachedEyeR = -1f
    lateinit var faceBrush: Brush
    lateinit var eyeIrisBrush: Brush

    fun ensureHeadBrushes(headR: Float, eyeR: Float) {
        if (abs(headR - cachedHeadR) > 0.0005f) {
            cachedHeadR = headR
            faceBrush = Brush.radialGradient(
                colors = WUKONG_SKIN_COLORS,
                center = Offset(0f, -headR * 0.14f),
                radius = (headR * 1.24f).coerceAtLeast(1f)
            )
        }
        if (abs(eyeR - cachedEyeR) > 0.0005f) {
            cachedEyeR = eyeR
            eyeIrisBrush = Brush.verticalGradient(
                colors = WUKONG_IRIS_COLORS,
                startY = -eyeR * 0.90f,
                endY = eyeR * 0.90f
            )
        }
    }
}

private fun wukongLerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Renders Sun Wukong (Spark Rookie collectible aesthetic) — rooted in classical Chinese
 * Journey to the West depictions with premium chibi proportions, crisp material separation,
 * subtle traditional cloud engravings, dimensional swirling golden cloud, layered crimson silk
 * cape, clearly visible natural prehensile monkey tail, dark-shaft Ruyi Jingu Bang gripped
 * naturally by curled fingers, symmetrical refined monkey face, and classic simple golden circlet.
 */
internal fun DrawScope.drawWukongMascot(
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
    activeTrickIndex: Int,
    burstProgress: Float,
    w: Float,
    h: Float,
    wukongCache: WukongBrushCache? = null,
    blinkProgress: Float = if (isBlinking) 1f else 0f,
    idleExpression: Int = 0,
    idleExpressionBlend: Float = 0f
) {
    val cache = wukongCache ?: WukongBrushCache(coat)
    val isBlazing = mood == PipMood.FEVER || mood == PipMood.VICTORY || mood == PipMood.CHEER || isTrickExcited
    val contourW = (w * 0.0092f).coerceAtLeast(0.85f)

    // Smooth buoyant cloud-riding hover & adventurous poise
    val hoverSpeed = if (isBlazing) 1.25f else 1.0f
    val cloudWave = -sin(fxPhase * 1.15f * hoverSpeed) * h * 0.015f
    val breathBob = -sin(breath * PI).toFloat() * h * 0.011f
    val jumpLift = jumpVal * h * 0.092f
    val cx = w * 0.495f + shiftX * w + sin(fxPhase * 0.72f) * w * 0.008f
    val dy = cloudWave + breathBob - jumpLift
    val poiseTilt = 1.6f + sin(fxPhase * 0.80f * hoverSpeed) * 1.6f
    val squashX = (1f + (breath - 0.5f) * 0.014f - jumpVal * 0.020f) * scaleX
    val squashY = (1f - (breath - 0.5f) * 0.014f + jumpVal * 0.024f) * scaleY
    val velocityLag = (-shiftX * 0.34f - (tiltDeg / 360f) * 0.14f).coerceIn(-0.075f, 0.075f) * w

    // 1. Subtle warm atmospheric rim behind Wukong (restrained — never washes out details!)
    val auraCenter = Offset(cx, h * 0.47f + dy)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                cache.cloudGold.copy(alpha = if (isBlazing) 0.13f else 0.065f),
                cache.cloudAmber.copy(alpha = if (isBlazing) 0.07f else 0.025f),
                Color.Transparent
            ),
            center = auraCenter,
            radius = w * (0.44f + extraPose * 0.05f)
        ),
        radius = w * (0.44f + extraPose * 0.05f),
        center = auraCenter
    )

    // 2. Dimensional Swirling Magical Golden Cloud (back & mid volumetric cloud puffs)
    val cloudY = h * 0.842f + cloudWave * 0.62f - jumpLift * 0.40f
    drawSomersaultSurfCloud(
        cx = cx,
        cy = cloudY,
        w = w,
        h = h,
        fxPhase = fxPhase,
        extraPose = extraPose,
        isBlazing = isBlazing,
        cache = cache
    )

    // 3. Premium Collectible Chibi Sun Wukong Rig (heroic, confident & playful stance)
    rotate(degrees = tiltDeg + poiseTilt, pivot = Offset(cx, h * 0.55f + dy)) {
        val headR = w * 0.206f * ((squashX + squashY) * 0.5f)
        val eyeR = headR * 0.265f
        cache.ensureHeadBrushes(headR, eyeR)

        val headCx = cx - w * 0.004f
        val headCy = h * 0.314f + dy
        val headTop = headCy - headR * 0.92f
        val chinY = headCy + headR * 0.88f
        val shoulderY = chinY + h * 0.014f
        val waistY = shoulderY + h * 0.130f * squashY
        val hipY = waistY + h * 0.044f * squashY
        val footY = h * 0.806f + dy * 0.70f
        val shoulderHalfW = w * 0.140f * squashX
        val waistHalfW = w * 0.092f * squashX

        // 3a. Flowing layered imperial crimson silk battle cape with deep drapery folds
        drawWukongHeroCape(
            cx = cx,
            shoulderY = shoulderY,
            footY = footY,
            shoulderHalfW = shoulderHalfW,
            w = w,
            h = h,
            fxPhase = fxPhase,
            extraPose = extraPose,
            velocityLag = velocityLag,
            cache = cache
        )

        // 3b. Clearly visible, naturally curved prehensile Monkey King tail emerging from tailbone
        //     and sweeping smoothly out into open space past the right cape edge!
        val tailWave = sin(fxPhase * (1.55f + extraPose * 2.6f)) * (7.5f + extraPose * 12f)
        drawWukongHeroTail(
            hip = Offset(cx + waistHalfW * 0.42f, hipY + h * 0.016f),
            w = w,
            h = h,
            waveDeg = tailWave,
            contourW = contourW,
            cache = cache
        )

        // 3c. Heroic martial cloud-surfing legs & leather-gold Cloud-Stepping Boots
        drawWukongMartialLegs(
            cx = cx,
            hipY = hipY,
            footY = footY,
            waistHalfW = waistHalfW,
            w = w,
            h = h,
            contourW = contourW,
            cache = cache
        )

        // 3d. Soft foreground swirling cloud wisps curling lightly over boot soles so he rides *in* the cloud
        drawSomersaultSurfCloudFront(
            cx = cx,
            cy = cloudY - dy * 0.12f,
            w = w,
            h = h,
            fxPhase = fxPhase,
            cache = cache
        )

        // 3e. Layered Brushed-Gold, Burnished-Leather & Crimson-Silk Armour + Tiger-Pelt Waist Skirt
        drawWukongHeroArmor(
            cx = cx,
            chinY = chinY,
            shoulderY = shoulderY,
            waistY = waistY,
            hipY = hipY,
            shoulderHalfW = shoulderHalfW,
            waistHalfW = waistHalfW,
            w = w,
            h = h,
            fxPhase = fxPhase,
            isBlazing = isBlazing,
            contourW = contourW,
            cache = cache
        )

        // 3f. Left adventurous martial guard arm (poised confident open-fingered monkey hand)
        val leftShoulder = Offset(cx - shoulderHalfW * 0.92f, shoulderY + h * 0.018f)
        val castLift = (if (isBlazing) 0.62f else extraPose * 0.85f).coerceIn(0f, 1f)
        val leftElbow = Offset(
            cx - shoulderHalfW * 1.54f,
            shoulderY + h * wukongLerp(0.100f, 0.054f, castLift)
        )
        val leftHand = Offset(
            cx - shoulderHalfW * wukongLerp(1.16f, 1.50f, castLift) + sin(fxPhase * 1.25f) * w * 0.006f,
            shoulderY + h * wukongLerp(0.146f, 0.022f, castLift) - cos(fxPhase * 1.4f) * h * 0.006f
        )
        drawWukongArm(
            shoulder = leftShoulder,
            elbow = leftElbow,
            hand = leftHand,
            w = w,
            contourW = contourW,
            drawOpenHand = true,
            facingLeft = true,
            cache = cache
        )
        // Subtle refined golden glint near palm ONLY during active tricks or fever (zero clutter in idle!)
        if (isTrickExcited || mood == PipMood.FEVER) {
            val sparkPos = Offset(leftHand.x - w * 0.016f, leftHand.y - h * 0.036f)
            val kiPulse = 0.82f + 0.18f * sin(fxPhase * 4.2f)
            drawStarSpark(sparkPos, w * 0.022f * kiPulse, cache.goldBright.copy(alpha = 0.88f))
        }

        // 3g. Right arm & naturally gripped legendary Ruyi Jingu Bang (2-pass natural hand wrap!)
        val staffSpinActive = isTrickExcited && (activeTrickIndex == 1 || activeTrickIndex == 4 || activeTrickIndex == 7)
        val staffBaseDeg = when {
            staffSpinActive -> 23f + burstProgress * 720f
            isTrickExcited -> 24f + sin(fxPhase * 5.2f) * 28f
            mood == PipMood.FEVER -> 26f + sin(fxPhase * 3.0f) * 8f
            mood == PipMood.VICTORY || mood == PipMood.CHEER -> 24f + sin(fxPhase * 2.0f) * 5f
            mood == PipMood.FOCUSED -> 18f + sin(fxPhase * 1.0f) * 2f
            else -> 23f + sin(fxPhase * 0.95f) * 3.0f
        }
        val staffStretch = if (isTrickExcited && activeTrickIndex == 1) {
            1f + sin(burstProgress * PI).toFloat() * 0.22f
        } else {
            1f + extraPose * 0.04f
        }
        val rightShoulder = Offset(cx + shoulderHalfW * 0.92f, shoulderY + h * 0.018f)
        val rightElbow = Offset(
            rightShoulder.x + w * 0.056f,
            shoulderY + h * 0.088f
        )
        val rightHandPos = Offset(
            rightShoulder.x + w * (0.068f + extraPose * 0.012f),
            shoulderY + h * (if (isBlazing) 0.012f else 0.046f) - sin(fxPhase * 1.35f) * h * 0.007f
        )

        // Pass 1: Right arm + palm backing BEHIND the staff
        drawWukongArm(
            shoulder = rightShoulder,
            elbow = rightElbow,
            hand = rightHandPos,
            w = w,
            contourW = contourW,
            drawOpenHand = false,
            facingLeft = false,
            cache = cache
        )

        // Pass 2: Dark-shaft, forged-gold-capped Ruyi Jingu Bang passing cleanly through his palm
        drawRuyiJinguBang(
            gripCenter = rightHandPos,
            length = h * (if (staffSpinActive) 0.84f else 0.78f) * staffStretch,
            thickness = w * 0.030f,
            angleDeg = staffBaseDeg,
            spinning = staffSpinActive || mood == PipMood.FEVER,
            fxPhase = fxPhase,
            cache = cache
        )

        // Pass 3: Curled monkey fingers & wrapped thumb closing naturally OVER the front of the staff grip!
        drawWukongStaffGripFingers(
            gripCenter = rightHandPos,
            staffAngleDeg = staffBaseDeg,
            w = w,
            contourW = contourW,
            cache = cache
        )

        // 3h. Refined Symmetrical Monkey King Head, Detailed Fur, Golden Eyes & Mischievous Smile
        val exprHeadTilt = if (mood == PipMood.IDLE) {
            when (idleExpression) {
                1 -> 2.4f * idleExpressionBlend
                2 -> -2.2f * idleExpressionBlend
                3 -> 1.6f * idleExpressionBlend
                4 -> 2.2f * idleExpressionBlend
                else -> 0f
            }
        } else {
            0f
        }
        rotate(degrees = -1.8f + exprHeadTilt, pivot = Offset(headCx, chinY)) {
            drawWukongHeroHead(
                headCx = headCx,
                headCy = headCy,
                headR = headR,
                eyeR = eyeR,
                mood = mood,
                isBlinking = isBlinking,
                isBlazing = isBlazing,
                fxPhase = fxPhase,
                extraPose = extraPose,
                w = w,
                contourW = contourW,
                cache = cache,
                blinkProgress = blinkProgress,
                idleExpression = idleExpression,
                idleExpressionBlend = idleExpressionBlend
            )

            // 3i. Distinctive, Simple Traditional Golden Circlet (Jingu'er) — clean rookie headpiece!
            if (effectiveHat != "hat_sage_headband") {
                drawSignatureGoldenFillet(
                    cx = headCx,
                    browY = headCy - headR * 0.54f,
                    headR = headR,
                    isBlazing = isBlazing,
                    enhanced = false,
                    fxPhase = fxPhase,
                    cache = cache
                )
            }

            // 3j. Equipped Hat / Higher-Tier Crown (Phoenix-Feather Crown, Enhanced Fillet, etc.)
            drawMascotHat(
                hatId = effectiveHat,
                mascotId = "mascot_wukong",
                cx = headCx,
                headTop = headTop + headR * 0.02f,
                bodyW = headR * 1.98f,
                eyeY = headCy + headR * 0.04f,
                w = w,
                h = h,
                wukongCache = cache,
                fxPhase = fxPhase
            )
        }
    }
}

/**
 * Dimensional, soft, swirling supernatural golden cloud (Jindouyun):
 * Sculpted asymmetrical multi-depth volumetric puffs with creamy sunlit upper crests,
 * warm golden-ochre underside depth, swirling vapor tendrils, and grounded boot shadows
 * — feels like a living supernatural cloud rather than a flat glowing disc.
 */
private fun DrawScope.drawSomersaultSurfCloud(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    fxPhase: Float,
    extraPose: Float,
    isBlazing: Boolean,
    cache: WukongBrushCache
) {
    val cloudW = w * (0.76f + extraPose * 0.04f)
    val cloudH = h * 0.148f
    val drift = sin(fxPhase * 1.35f) * w * 0.010f
    val billow = cos(fxPhase * 1.15f) * h * 0.005f

    // 1. Whisper-soft atmospheric golden haze beneath the cloud (very subtle — no neon disc!)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                cache.cloudAmber.copy(alpha = if (isBlazing) 0.18f else 0.11f),
                Color.Transparent
            ),
            center = Offset(cx, cy + cloudH * 0.20f),
            radius = cloudW * 0.56f
        ),
        topLeft = Offset(cx - cloudW * 0.56f, cy - cloudH * 0.42f),
        size = Size(cloudW * 1.12f, cloudH * 1.24f)
    )

    // 2. Trailing left swirling supernatural vapor tail (asymmetrical sense of flight!)
    val vaporTail = wukongScratchPathB.apply {
        rewind()
        moveTo(cx - cloudW * 0.36f + drift * 0.5f, cy + cloudH * 0.14f)
        cubicTo(
            cx - cloudW * 0.54f + drift, cy + cloudH * 0.12f,
            cx - cloudW * 0.60f + drift * 1.1f, cy - cloudH * 0.24f,
            cx - cloudW * 0.48f + drift * 0.9f, cy - cloudH * 0.34f
        )
        cubicTo(
            cx - cloudW * 0.40f + drift * 0.7f, cy - cloudH * 0.38f,
            cx - cloudW * 0.38f + drift * 0.6f, cy - cloudH * 0.18f,
            cx - cloudW * 0.44f + drift * 0.8f, cy - cloudH * 0.14f
        )
    }
    drawPath(
        path = vaporTail,
        color = cache.cloudGold.copy(alpha = 0.72f),
        style = Stroke(width = (w * 0.022f).coerceAtLeast(1.8f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = vaporTail,
        color = cache.cloudIvory.copy(alpha = 0.78f),
        style = Stroke(width = (w * 0.009f).coerceAtLeast(0.85f), cap = StrokeCap.Round)
    )

    // 3. Back receding warm-ochre volumetric billows (creates genuine multi-layer cloud depth)
    val backPuffs = listOf(
        Triple(cx - cloudW * 0.31f + drift * 0.35f, cy - cloudH * 0.18f - billow * 0.6f, cloudH * 0.46f),
        Triple(cx - cloudW * 0.08f, cy - cloudH * 0.32f + billow * 0.5f, cloudH * 0.50f),
        Triple(cx + cloudW * 0.22f - drift * 0.25f, cy - cloudH * 0.34f - billow * 0.7f, cloudH * 0.56f),
        Triple(cx + cloudW * 0.38f - drift * 0.4f, cy - cloudH * 0.14f, cloudH * 0.42f)
    )
    backPuffs.forEach { (px, py, pr) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cache.cloudGold, cache.cloudAmber, cache.cloudShadow.copy(alpha = 0.92f)),
                center = Offset(px - pr * 0.24f, py - pr * 0.32f),
                radius = pr * 1.35f
            ),
            radius = pr,
            center = Offset(px, py)
        )
    }

    // 4. Sculpted overlapping volumetric mid-cloud billows (dimensional 3D spheres, NOT a flat pill!)
    val midPuffs = listOf(
        Triple(cx - cloudW * 0.34f + drift * 0.45f, cy + cloudH * 0.06f, cloudH * 0.39f),
        Triple(cx - cloudW * 0.18f + drift * 0.20f, cy + cloudH * 0.02f - billow * 0.4f, cloudH * 0.48f),
        Triple(cx + cloudW * 0.02f, cy + cloudH * 0.05f + billow * 0.35f, cloudH * 0.51f),
        Triple(cx + cloudW * 0.21f - drift * 0.20f, cy - cloudH * 0.04f - billow * 0.4f, cloudH * 0.50f),
        Triple(cx + cloudW * 0.36f - drift * 0.40f, cy + cloudH * 0.02f, cloudH * 0.38f)
    )
    // Soft deep-ochre underside contour bed unifying the lower cloud belly
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(cache.cloudAmber.copy(alpha = 0.85f), cache.cloudShadow.copy(alpha = 0.90f)),
            startY = cy,
            endY = cy + cloudH * 0.56f
        ),
        topLeft = Offset(cx - cloudW * 0.42f, cy - cloudH * 0.04f),
        size = Size(cloudW * 0.84f, cloudH * 0.56f)
    )
    midPuffs.forEach { (px, py, pr) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    cache.cloudIvory,
                    cache.cloudGold,
                    cache.cloudAmber
                ),
                center = Offset(px - pr * 0.26f, py - pr * 0.34f),
                radius = pr * 1.32f
            ),
            radius = pr,
            center = Offset(px, py)
        )
        // Soft sunlit top-left ivory crescent on each puff for plush spherical volume
        drawArc(
            color = Color.White.copy(alpha = 0.72f),
            startAngle = 205f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = Offset(px - pr * 0.82f, py - pr * 0.82f),
            size = Size(pr * 1.64f, pr * 1.64f),
            style = Stroke(width = (w * 0.0085f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
        )
    }

    // 5. Grounded soft ambient contact shadows directly beneath Wukong's two boots
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF7C3A0A).copy(alpha = 0.36f), Color.Transparent),
            center = Offset(cx - w * 0.105f, cy - cloudH * 0.12f),
            radius = w * 0.115f
        ),
        topLeft = Offset(cx - w * 0.22f, cy - cloudH * 0.26f),
        size = Size(w * 0.23f, cloudH * 0.28f)
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF7C3A0A).copy(alpha = 0.32f), Color.Transparent),
            center = Offset(cx + w * 0.095f, cy - cloudH * 0.18f),
            radius = w * 0.110f
        ),
        topLeft = Offset(cx - w * 0.015f, cy - cloudH * 0.32f),
        size = Size(w * 0.22f, cloudH * 0.28f)
    )

    // 6. Delicate swirling Xiangyun cloud-scroll engravings nestled inside the billowing volume
    drawWukongCloudScroll(
        center = Offset(cx - cloudW * 0.24f + drift * 0.4f, cy + cloudH * 0.18f),
        size = cloudH * 0.64f,
        color = cache.cloudShadow.copy(alpha = 0.68f),
        flipped = true
    )
    drawWukongCloudScroll(
        center = Offset(cx + cloudW * 0.22f - drift * 0.3f, cy + cloudH * 0.14f),
        size = cloudH * 0.68f,
        color = cache.cloudShadow.copy(alpha = 0.68f),
        flipped = false
    )

    // 7. Rising right supernatural mist curl sweeping forward & upward
    val rightCurl = wukongScratchPathB.apply {
        rewind()
        moveTo(cx + cloudW * 0.34f - drift * 0.3f, cy - cloudH * 0.06f)
        cubicTo(
            cx + cloudW * 0.50f - drift * 0.6f, cy - cloudH * 0.14f,
            cx + cloudW * 0.52f - drift * 0.7f, cy - cloudH * 0.44f,
            cx + cloudW * 0.40f - drift * 0.5f, cy - cloudH * 0.46f
        )
        cubicTo(
            cx + cloudW * 0.33f - drift * 0.4f, cy - cloudH * 0.46f,
            cx + cloudW * 0.33f - drift * 0.4f, cy - cloudH * 0.30f,
            cx + cloudW * 0.39f - drift * 0.4f, cy - cloudH * 0.30f
        )
    }
    drawPath(
        path = rightCurl,
        color = cache.cloudGold.copy(alpha = 0.76f),
        style = Stroke(width = (w * 0.018f).coerceAtLeast(1.5f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = rightCurl,
        color = cache.cloudIvory.copy(alpha = 0.78f),
        style = Stroke(width = (w * 0.0075f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
    )

    // Subtle airy wind-drift vapor wisps trailing gently beneath
    val wispColor = cache.cloudGold.copy(alpha = 0.34f)
    val wispW = (w * 0.008f).coerceAtLeast(0.75f)
    drawLine(
        color = wispColor,
        start = Offset(cx - cloudW * 0.36f + drift, cy + cloudH * 0.62f),
        end = Offset(cx - cloudW * 0.08f + drift, cy + cloudH * 0.62f),
        strokeWidth = wispW,
        cap = StrokeCap.Round
    )
    drawLine(
        color = wispColor,
        start = Offset(cx + cloudW * 0.06f - drift * 0.5f, cy + cloudH * 0.68f),
        end = Offset(cx + cloudW * 0.30f - drift * 0.5f, cy + cloudH * 0.68f),
        strokeWidth = wispW,
        cap = StrokeCap.Round
    )
}

/**
 * Foreground soft cloud-vapor puffs lapping lightly in front of the lower boot rims,
 * grounding Wukong naturally inside the swirling magical cloud.
 */
private fun DrawScope.drawSomersaultSurfCloudFront(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    fxPhase: Float,
    cache: WukongBrushCache
) {
    val drift = sin(fxPhase * 1.35f + 0.6f) * w * 0.008f
    val cloudW = w * 0.76f
    val cloudH = h * 0.148f

    val frontWisps = listOf(
        Triple(cx - cloudW * 0.24f + drift, cy + cloudH * 0.12f, cloudH * 0.28f),
        Triple(cx - cloudW * 0.02f + drift * 0.5f, cy + cloudH * 0.18f, cloudH * 0.31f),
        Triple(cx + cloudW * 0.18f - drift * 0.5f, cy + cloudH * 0.13f, cloudH * 0.27f)
    )
    frontWisps.forEach { (px, py, pr) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    cache.cloudIvory.copy(alpha = 0.88f),
                    cache.cloudGold.copy(alpha = 0.62f),
                    Color.Transparent
                ),
                center = Offset(px - pr * 0.18f, py - pr * 0.24f),
                radius = pr * 1.18f
            ),
            radius = pr,
            center = Offset(px, py)
        )
    }
    // Delicate swirling golden front vapor ribbon kissing the lower billow
    val swirl = wukongScratchPathB.apply {
        rewind()
        moveTo(cx - cloudW * 0.14f + drift * 0.5f, cy + cloudH * 0.22f)
        cubicTo(
            cx - cloudW * 0.02f, cy + cloudH * 0.06f,
            cx + cloudW * 0.12f, cy + cloudH * 0.30f,
            cx + cloudW * 0.24f - drift * 0.4f, cy + cloudH * 0.16f
        )
    }
    drawPath(
        path = swirl,
        color = Color.White.copy(alpha = 0.72f),
        style = Stroke(width = (w * 0.010f).coerceAtLeast(0.9f), cap = StrokeCap.Round)
    )
}

/**
 * Multi-layered woven imperial crimson silk battle cape with recessed inner lining shadow,
 * sculpted S-curved vertical fabric folds, soft sunlit ridge planes, and woven gold hem trim.
 */
private fun DrawScope.drawWukongHeroCape(
    cx: Float,
    shoulderY: Float,
    footY: Float,
    shoulderHalfW: Float,
    w: Float,
    h: Float,
    fxPhase: Float,
    extraPose: Float,
    velocityLag: Float,
    cache: WukongBrushCache
) {
    val wind1 = sin(fxPhase * 1.85f) * w * (0.026f + extraPose * 0.020f) + velocityLag
    val wind2 = cos(fxPhase * 1.60f + 0.7f) * w * (0.022f + extraPose * 0.018f) + velocityLag * 0.75f
    val capeBottom = footY - h * 0.032f

    // 1. Deep dark-burgundy inner cape lining peeking behind his legs for genuine 3D cloth depth
    val innerLining = wukongScratchPathB.apply {
        rewind()
        moveTo(cx - shoulderHalfW * 0.72f, shoulderY + h * 0.02f)
        lineTo(cx + shoulderHalfW * 0.76f, shoulderY + h * 0.02f)
        cubicTo(
            cx + shoulderHalfW * 1.05f + wind2 * 0.4f, shoulderY + h * 0.14f,
            cx + shoulderHalfW * 0.94f + wind2 * 0.75f, capeBottom - h * 0.04f,
            cx + shoulderHalfW * 0.52f + wind2 * 0.8f, capeBottom + h * 0.005f
        )
        quadraticTo(cx - shoulderHalfW * 0.18f + wind1 * 0.5f, capeBottom - h * 0.04f, cx - shoulderHalfW * 1.18f + wind1 * 0.9f, capeBottom + h * 0.01f)
        cubicTo(
            cx - shoulderHalfW * 1.32f + wind1 * 0.5f, shoulderY + h * 0.16f,
            cx - shoulderHalfW * 0.96f, shoulderY + h * 0.06f,
            cx - shoulderHalfW * 0.72f, shoulderY + h * 0.02f
        )
        close()
    }
    drawPath(innerLining, color = Color(0xFF42080B))

    // 2. Sculpted outer crimson silk mantle flowing naturally to the left in wind-caught drape
    val outerCape = wukongScratchPathA.apply {
        rewind()
        moveTo(cx - shoulderHalfW * 0.76f, shoulderY + h * 0.004f)
        lineTo(cx + shoulderHalfW * 0.74f, shoulderY + h * 0.004f)
        // Right draped edge curving modestly behind right shoulder (leaves clear room for tail!)
        cubicTo(
            cx + shoulderHalfW * 1.08f + wind2 * 0.35f, shoulderY + h * 0.13f,
            cx + shoulderHalfW * 0.98f + wind2 * 0.75f, capeBottom - h * 0.07f,
            cx + shoulderHalfW * 0.68f + wind2 * 0.85f, capeBottom - h * 0.025f
        )
        // Graceful undulating wind-rippled silk hem
        cubicTo(
            cx + shoulderHalfW * 0.24f + wind1 * 0.45f, capeBottom - h * 0.065f,
            cx - shoulderHalfW * 0.22f + wind1 * 0.70f, capeBottom + h * 0.015f,
            cx - shoulderHalfW * 0.64f + wind1 * 0.88f, capeBottom - h * 0.030f
        )
        cubicTo(
            cx - shoulderHalfW * 1.08f + wind1 * 1.02f, capeBottom + h * 0.012f,
            cx - shoulderHalfW * 1.38f + wind1 * 1.15f, capeBottom - h * 0.018f,
            cx - shoulderHalfW * 1.54f + wind1 * 1.20f, capeBottom - h * 0.055f
        )
        // Left billowing wing curving smoothly back up to left shoulder
        cubicTo(
            cx - shoulderHalfW * 1.66f + wind1 * 0.62f, shoulderY + h * 0.19f,
            cx - shoulderHalfW * 1.18f, shoulderY + h * 0.07f,
            cx - shoulderHalfW * 0.76f, shoulderY + h * 0.004f
        )
        close()
    }
    drawPath(
        path = outerCape,
        brush = Brush.verticalGradient(
            colors = WUKONG_CAPE_COLORS,
            startY = shoulderY,
            endY = capeBottom
        )
    )

    // 3. Sculpted drapery fold shadow troughs, warm sunlit silk ridges & woven gold hem border clipped inside cape
    clipPath(outerCape) {
        // Ambient cast shadow beneath shoulders & armour onto the upper cape
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF2B0507).copy(alpha = 0.56f), Color.Transparent),
                startY = shoulderY,
                endY = shoulderY + h * 0.11f
            ),
            topLeft = Offset(cx - shoulderHalfW * 1.8f, shoulderY),
            size = Size(shoulderHalfW * 3.2f, h * 0.12f)
        )

        // Deep S-curved shadow fold trough #1 (outer left cloth valley)
        val foldShadow1 = wukongScratchPathB.apply {
            rewind()
            moveTo(cx - shoulderHalfW * 0.62f, shoulderY + h * 0.02f)
            cubicTo(
                cx - shoulderHalfW * 1.08f + wind1 * 0.42f, shoulderY + h * 0.14f,
                cx - shoulderHalfW * 1.18f + wind1 * 0.80f, capeBottom - h * 0.10f,
                cx - shoulderHalfW * 1.14f + wind1 * 1.02f, capeBottom + h * 0.02f
            )
            lineTo(cx - shoulderHalfW * 0.86f + wind1 * 0.90f, capeBottom + h * 0.02f)
            cubicTo(
                cx - shoulderHalfW * 0.92f + wind1 * 0.62f, capeBottom - h * 0.11f,
                cx - shoulderHalfW * 0.84f + wind1 * 0.35f, shoulderY + h * 0.14f,
                cx - shoulderHalfW * 0.44f, shoulderY + h * 0.02f
            )
            close()
        }
        drawPath(foldShadow1, color = Color(0xFF4F090C).copy(alpha = 0.62f))

        // Sunlit warm vermilion silk ridge #1 (billowing left crest catching top-left key light)
        val foldRidge1 = wukongScratchPathB.apply {
            rewind()
            moveTo(cx - shoulderHalfW * 0.72f, shoulderY + h * 0.015f)
            cubicTo(
                cx - shoulderHalfW * 1.24f + wind1 * 0.45f, shoulderY + h * 0.14f,
                cx - shoulderHalfW * 1.44f + wind1 * 0.88f, capeBottom - h * 0.10f,
                cx - shoulderHalfW * 1.48f + wind1 * 1.12f, capeBottom - h * 0.04f
            )
            lineTo(cx - shoulderHalfW * 1.22f + wind1 * 1.02f, capeBottom - h * 0.01f)
            cubicTo(
                cx - shoulderHalfW * 1.18f + wind1 * 0.65f, capeBottom - h * 0.12f,
                cx - shoulderHalfW * 1.04f + wind1 * 0.35f, shoulderY + h * 0.13f,
                cx - shoulderHalfW * 0.62f, shoulderY + h * 0.015f
            )
            close()
        }
        drawPath(foldRidge1, color = Color(0xFFEF5B54).copy(alpha = 0.50f))

        // Secondary soft silk ridge #2 curving down inner left-center drape
        val foldRidge2 = wukongScratchPathB.apply {
            rewind()
            moveTo(cx - shoulderHalfW * 0.34f, shoulderY + h * 0.05f)
            cubicTo(
                cx - shoulderHalfW * 0.56f + wind1 * 0.35f, shoulderY + h * 0.16f,
                cx - shoulderHalfW * 0.66f + wind1 * 0.72f, capeBottom - h * 0.09f,
                cx - shoulderHalfW * 0.62f + wind1 * 0.88f, capeBottom - h * 0.02f
            )
        }
        drawPath(
            foldRidge2,
            color = Color(0xFFF2736B).copy(alpha = 0.36f),
            style = Stroke(width = (w * 0.018f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        )

        // Subtle woven golden silk hem band running just above the rippled bottom edge
        val hemGold = wukongScratchPathB.apply {
            rewind()
            moveTo(cx + shoulderHalfW * 0.68f + wind2 * 0.82f, capeBottom - h * 0.042f)
            cubicTo(
                cx + shoulderHalfW * 0.24f + wind1 * 0.45f, capeBottom - h * 0.082f,
                cx - shoulderHalfW * 0.22f + wind1 * 0.70f, capeBottom - h * 0.004f,
                cx - shoulderHalfW * 0.64f + wind1 * 0.88f, capeBottom - h * 0.048f
            )
            cubicTo(
                cx - shoulderHalfW * 1.08f + wind1 * 1.02f, capeBottom - h * 0.008f,
                cx - shoulderHalfW * 1.38f + wind1 * 1.15f, capeBottom - h * 0.036f,
                cx - shoulderHalfW * 1.54f + wind1 * 1.20f, capeBottom - h * 0.072f
            )
        }
        drawPath(
            hemGold,
            color = cache.goldRich.copy(alpha = 0.82f),
            style = Stroke(width = (w * 0.012f).coerceAtLeast(1.05f), cap = StrokeCap.Round)
        )
    }

    // Crisp collectible ink contour tracing the flowing silk silhouette
    drawPath(
        path = outerCape,
        color = cache.inkOutline.copy(alpha = 0.82f),
        style = Stroke(width = (w * 0.0095f).coerceAtLeast(0.85f), join = StrokeJoin.Round)
    )
}

/**
 * Clearly visible, naturally curved, anatomically consistent prehensile Monkey King tail:
 * rooted cleanly at his lower back/tailbone behind the waist skirt, sweeping gracefully out
 * past the right cape silhouette into open space and curling upward with tapered fur volume.
 */
private fun DrawScope.drawWukongHeroTail(
    hip: Offset,
    w: Float,
    h: Float,
    waveDeg: Float,
    contourW: Float,
    cache: WukongBrushCache
) {
    rotate(degrees = waveDeg, pivot = hip) {
        // Sculpted continuous tapered monkey tail polygon (wide at base -> slender agile shaft -> curled fur tip)
        val tailBody = wukongScratchPathA.apply {
            rewind()
            // Upper contour emerging cleanly from tailbone & sweeping smoothly out past right flank
            moveTo(hip.x - w * 0.006f, hip.y - h * 0.017f)
            cubicTo(
                hip.x + w * 0.14f, hip.y + h * 0.035f,
                hip.x + w * 0.305f, hip.y + h * 0.012f,
                hip.x + w * 0.325f, hip.y - h * 0.095f
            )
            // Graceful upward monkey-tail curl curving cleanly inward at the tip
            cubicTo(
                hip.x + w * 0.340f, hip.y - h * 0.175f,
                hip.x + w * 0.268f, hip.y - h * 0.215f,
                hip.x + w * 0.232f, hip.y - h * 0.172f
            )
            cubicTo(
                hip.x + w * 0.214f, hip.y - h * 0.148f,
                hip.x + w * 0.236f, hip.y - h * 0.120f,
                hip.x + w * 0.260f, hip.y - h * 0.134f
            )
            // Tapered return underside contour widening organically back toward the tailbone root
            cubicTo(
                hip.x + w * 0.248f, hip.y - h * 0.156f,
                hip.x + w * 0.286f, hip.y - h * 0.176f,
                hip.x + w * 0.296f, hip.y - h * 0.098f
            )
            cubicTo(
                hip.x + w * 0.278f, hip.y + h * 0.042f,
                hip.x + w * 0.128f, hip.y + h * 0.072f,
                hip.x - w * 0.006f, hip.y + h * 0.022f
            )
            close()
        }
        drawPath(
            path = tailBody,
            brush = Brush.linearGradient(
                colors = listOf(cache.furDark, cache.furMid, Color(0xFFD67C29), cache.furHighlight),
                start = hip,
                end = Offset(hip.x + w * 0.30f, hip.y - h * 0.18f)
            )
        )
        // Subtle underside ambient fur shadow & top sunlit honey-gold fur ridge clipped inside tail
        clipPath(tailBody) {
            val topHighlight = wukongScratchPathB.apply {
                rewind()
                moveTo(hip.x + w * 0.04f, hip.y + h * 0.004f)
                cubicTo(
                    hip.x + w * 0.155f, hip.y + h * 0.036f,
                    hip.x + w * 0.295f, hip.y + h * 0.012f,
                    hip.x + w * 0.314f, hip.y - h * 0.095f
                )
                cubicTo(
                    hip.x + w * 0.326f, hip.y - h * 0.165f,
                    hip.x + w * 0.270f, hip.y - h * 0.198f,
                    hip.x + w * 0.240f, hip.y - h * 0.164f
                )
            }
            drawPath(
                path = topHighlight,
                color = cache.furHighlight.copy(alpha = 0.72f),
                style = Stroke(width = (w * 0.009f).coerceAtLeast(0.85f), cap = StrokeCap.Round)
            )
        }
        drawPath(
            path = tailBody,
            color = cache.inkOutline.copy(alpha = 0.84f),
            style = Stroke(width = contourW * 0.92f, join = StrokeJoin.Round)
        )
    }
}

/**
 * Confident heroic martial stance legs with deep matte crimson trousers, burnished dark leather
 * shin wraps, sleek forged-gold knee guards, and upturned Cloud-Stepping Lotus Boots (Ousi Buyunlu).
 */
private fun DrawScope.drawWukongMartialLegs(
    cx: Float,
    hipY: Float,
    footY: Float,
    waistHalfW: Float,
    w: Float,
    h: Float,
    contourW: Float,
    cache: WukongBrushCache
) {
    val pantShadow = Color(0xFF5D0D10)
    val pantMid = Color(0xFF9E181A)
    val pantFold = Color(0xFFCF2E2E)
    val kneeY = wukongLerp(hipY, footY, 0.46f)

    // Confident asymmetric cloud-surfing stance: front left foot stepped forward, right planted higher on crest
    val legs = listOf(
        Triple(Offset(cx - waistHalfW * 0.48f, hipY), Offset(cx - w * 0.106f, kneeY + h * 0.004f), Offset(cx - w * 0.104f, footY)),
        Triple(Offset(cx + waistHalfW * 0.48f, hipY), Offset(cx + w * 0.102f, kneeY - h * 0.010f), Offset(cx + w * 0.094f, footY - h * 0.014f))
    )

    legs.forEachIndexed { idx, (hip, knee, ankle) ->
        val facingLeft = idx == 0
        val legPath = wukongScratchPathA.apply {
            rewind()
            moveTo(hip.x, hip.y)
            quadraticTo(knee.x, knee.y, ankle.x, ankle.y)
        }
        // Matte woven crimson trousers with soft cloth fold depth
        drawPath(legPath, cache.inkOutline.copy(alpha = 0.72f), style = Stroke(width = w * 0.076f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(legPath, pantShadow, style = Stroke(width = w * 0.068f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(legPath, pantMid, style = Stroke(width = w * 0.048f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(legPath, pantFold.copy(alpha = 0.45f), style = Stroke(width = w * 0.020f, cap = StrokeCap.Round))

        // Burnished dark-leather shin wrap with twin subtle forged-gold strap bands
        val shinStart = Offset(wukongLerp(knee.x, ankle.x, 0.24f), wukongLerp(knee.y, ankle.y, 0.24f))
        val shinEnd = Offset(wukongLerp(knee.x, ankle.x, 0.80f), wukongLerp(knee.y, ankle.y, 0.80f))
        drawLine(
            color = cache.inkOutline.copy(alpha = 0.78f),
            start = shinStart,
            end = shinEnd,
            strokeWidth = w * 0.062f,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = cache.leatherBrush,
            start = shinStart,
            end = shinEnd,
            strokeWidth = w * 0.052f,
            cap = StrokeCap.Round
        )
        // Subtle twin metallic gold binding rings around the dark leather greave
        listOf(0.42f, 0.68f).forEach { t ->
            val bx = wukongLerp(knee.x, ankle.x, t)
            val by = wukongLerp(knee.y, ankle.y, t)
            drawLine(
                brush = cache.goldBrush,
                start = Offset(bx - w * 0.022f, by),
                end = Offset(bx + w * 0.022f, by),
                strokeWidth = (w * 0.011f).coerceAtLeast(1.0f),
                cap = StrokeCap.Round
            )
        }

        // Modest, tailored forged-gold knee guard (Hu Xi) resting cleanly over dark leather backing
        drawOval(
            color = cache.leatherDark,
            topLeft = Offset(knee.x - w * 0.038f, knee.y - h * 0.021f),
            size = Size(w * 0.076f, h * 0.045f)
        )
        drawOval(
            brush = cache.goldBrush,
            topLeft = Offset(knee.x - w * 0.033f, knee.y - h * 0.019f),
            size = Size(w * 0.066f, h * 0.039f)
        )
        drawOval(
            color = cache.inkOutline.copy(alpha = 0.72f),
            topLeft = Offset(knee.x - w * 0.033f, knee.y - h * 0.019f),
            size = Size(w * 0.066f, h * 0.039f),
            style = Stroke(width = contourW * 0.80f)
        )
        drawCircle(color = cache.crimsonRich, radius = w * 0.009f, center = knee)

        // Upturned Cloud-Stepping Lotus Boot (Ousi Buyunlu): burnished dark leather + gold cloud-toe trim
        val dir = if (facingLeft) -1f else 1f
        val bootW = w * 0.120f
        val bootH = h * 0.056f
        val bootPath = wukongScratchPathB.apply {
            rewind()
            moveTo(ankle.x - dir * bootW * 0.30f, ankle.y - bootH * 0.44f)
            lineTo(ankle.x + dir * bootW * 0.28f, ankle.y - bootH * 0.44f)
            lineTo(ankle.x + dir * bootW * 0.46f, ankle.y + bootH * 0.08f)
            quadraticTo(
                ankle.x + dir * bootW * 0.78f, ankle.y - bootH * 0.05f,
                ankle.x + dir * bootW * 0.66f, ankle.y + bootH * 0.46f
            )
            lineTo(ankle.x - dir * bootW * 0.38f, ankle.y + bootH * 0.46f)
            close()
        }
        drawPath(bootPath, brush = cache.leatherBrush)
        // Crimson cloth ankle cuff band
        drawLine(
            color = cache.crimsonRich,
            start = Offset(ankle.x - dir * bootW * 0.26f, ankle.y - bootH * 0.36f),
            end = Offset(ankle.x + dir * bootW * 0.24f, ankle.y - bootH * 0.36f),
            strokeWidth = (bootH * 0.22f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )
        // Subtle leather toe gleam
        drawLine(
            color = cache.leatherStitch.copy(alpha = 0.55f),
            start = Offset(ankle.x + dir * bootW * 0.08f, ankle.y - bootH * 0.08f),
            end = Offset(ankle.x + dir * bootW * 0.44f, ankle.y + bootH * 0.14f),
            strokeWidth = (bootH * 0.10f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
        drawPath(bootPath, color = cache.inkOutline.copy(alpha = 0.85f), style = Stroke(width = contourW * 0.90f, join = StrokeJoin.Round))
        // Crisp forged-gold lotus cloud-sole trim
        drawLine(
            color = cache.goldRich,
            start = Offset(ankle.x - dir * bootW * 0.34f, ankle.y + bootH * 0.42f),
            end = Offset(ankle.x + dir * bootW * 0.60f, ankle.y + bootH * 0.42f),
            strokeWidth = (bootH * 0.17f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Refined Spark Rookie Armour with clear material separation between:
 * 1. Brushed forged-gold plates with subtle engraved traditional Chinese Xiangyun cloud motifs
 * 2. Burnished dark saddle leather harness straps, shoulder backing, and stitched waist belt
 * 3. Deep matte-satin woven imperial crimson silk scarf, under-tunic & embroidered tabard
 * 4. Natural golden-ochre tiger-pelt waist wrap (Hupi Qun)
 * Tailored and nimble — never oversized or cluttered.
 */
private fun DrawScope.drawWukongHeroArmor(
    cx: Float,
    chinY: Float,
    shoulderY: Float,
    waistY: Float,
    hipY: Float,
    shoulderHalfW: Float,
    waistHalfW: Float,
    w: Float,
    h: Float,
    fxPhase: Float,
    isBlazing: Boolean,
    contourW: Float,
    cache: WukongBrushCache
) {
    // 1. Furred Monkey King neck with soft ambient occlusion shadow cast directly beneath chin
    drawRoundRect(
        color = cache.furMid,
        topLeft = Offset(cx - w * 0.040f, chinY - h * 0.012f),
        size = Size(w * 0.080f, (shoulderY - chinY) + h * 0.024f),
        cornerRadius = CornerRadius(w * 0.024f, w * 0.024f)
    )
    drawOval(
        color = Color(0xFF280D04).copy(alpha = 0.45f),
        topLeft = Offset(cx - w * 0.044f, chinY - h * 0.010f),
        size = Size(w * 0.088f, h * 0.024f)
    )

    // 2. Fitted under-tunic & burnished dark-leather harness base peeking cleanly at torso flanks
    val leatherBase = wukongScratchPathB.apply {
        rewind()
        moveTo(cx - shoulderHalfW * 0.98f, shoulderY + h * 0.008f)
        lineTo(cx + shoulderHalfW * 0.98f, shoulderY + h * 0.008f)
        lineTo(cx + waistHalfW * 1.08f, waistY + h * 0.014f)
        lineTo(cx - waistHalfW * 1.08f, waistY + h * 0.014f)
        close()
    }
    drawPath(leatherBase, brush = cache.leatherBrush)
    drawPath(leatherBase, color = cache.inkOutline.copy(alpha = 0.78f), style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round))

    // 3. Sculpted Tailored Brushed-Gold Breastplate layered neatly over the dark leather harness
    val chestPath = wukongScratchPathA.apply {
        rewind()
        moveTo(cx - shoulderHalfW * 0.86f, shoulderY + h * 0.012f)
        lineTo(cx + shoulderHalfW * 0.86f, shoulderY + h * 0.012f)
        cubicTo(
            cx + shoulderHalfW * 0.82f, wukongLerp(shoulderY, waistY, 0.56f),
            cx + waistHalfW * 0.96f, waistY - h * 0.012f,
            cx + waistHalfW * 0.86f, waistY + h * 0.008f
        )
        lineTo(cx - waistHalfW * 0.86f, waistY + h * 0.008f)
        cubicTo(
            cx - waistHalfW * 0.96f, waistY - h * 0.012f,
            cx - shoulderHalfW * 0.82f, wukongLerp(shoulderY, waistY, 0.56f),
            cx - shoulderHalfW * 0.86f, shoulderY + h * 0.012f
        )
        close()
    }
    drawPath(chestPath, brush = cache.armorBrush)

    // Clip directional metallic sheen, subtle engraved leather-trimmed lamellar seams & Xiangyun clouds
    clipPath(chestPath) {
        // Directional top-left brushed-gold specular sheen (gives authentic forged metal read)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFFCEB).copy(alpha = 0.44f), Color.Transparent),
                start = Offset(cx - shoulderHalfW * 0.9f, shoulderY),
                end = Offset(cx + shoulderHalfW * 0.35f, waistY)
            ),
            topLeft = Offset(cx - shoulderHalfW, shoulderY),
            size = Size(shoulderHalfW * 2f, waistY - shoulderY + h * 0.02f)
        )
        // Soft ambient shadow cast downward by the crimson collar scarf onto upper breastplate
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF3E1C04).copy(alpha = 0.36f), Color.Transparent),
                startY = shoulderY + h * 0.01f,
                endY = shoulderY + h * 0.056f
            ),
            topLeft = Offset(cx - shoulderHalfW, shoulderY),
            size = Size(shoulderHalfW * 2f, h * 0.06f)
        )
        // Right-side ambient core shadow for 3D cylindrical torso volume
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color(0xFF5A2B04).copy(alpha = 0.34f)),
                startX = cx + shoulderHalfW * 0.25f,
                endX = cx + shoulderHalfW * 0.95f
            ),
            topLeft = Offset(cx + shoulderHalfW * 0.25f, shoulderY),
            size = Size(shoulderHalfW * 0.75f, waistY - shoulderY + h * 0.02f)
        )
        // Subtle articulated lamellar plate seam lines with warm bronze recess & fine specular bevel
        val ribY1 = wukongLerp(shoulderY, waistY, 0.54f)
        val ribY2 = wukongLerp(shoulderY, waistY, 0.78f)
        for ((ry, halfSpan) in listOf(ribY1 to shoulderHalfW * 0.76f, ribY2 to waistHalfW * 0.92f)) {
            val seam = wukongScratchPathB.apply {
                rewind()
                moveTo(cx - halfSpan, ry - h * 0.010f)
                lineTo(cx, ry + h * 0.014f)
                lineTo(cx + halfSpan, ry - h * 0.010f)
            }
            drawPath(
                seam,
                color = cache.leatherDark.copy(alpha = 0.62f),
                style = Stroke(width = (w * 0.0085f).coerceAtLeast(0.85f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                seam,
                color = cache.goldBright.copy(alpha = 0.52f),
                style = Stroke(width = (w * 0.0038f).coerceAtLeast(0.45f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        // Subtle, refined engraved traditional Chinese Xiangyun cloud motifs on both chest flanks
        val chestCloudY = wukongLerp(shoulderY, waistY, 0.40f)
        listOf(-1f, 1f).forEach { side ->
            val cloudPos = Offset(cx + side * shoulderHalfW * 0.48f, chestCloudY)
            drawWukongCloudScroll(
                center = Offset(cloudPos.x, cloudPos.y + w * 0.0025f),
                size = w * 0.056f,
                color = cache.goldDeep.copy(alpha = 0.78f),
                flipped = side < 0f
            )
            drawWukongCloudScroll(
                center = cloudPos,
                size = w * 0.056f,
                color = Color(0xFFFFF8DC).copy(alpha = 0.56f),
                flipped = side < 0f
            )
        }
    }
    // Crisp beveled bronze inner edge & warm sepia ink contour
    drawPath(chestPath, color = cache.inkOutline.copy(alpha = 0.80f), style = Stroke(width = contourW * 0.92f, join = StrokeJoin.Round))

    // 4. Refined Heart-Protecting Mirror (Hu Xin Jing) medallion — brushed gold bezel & crimson enamel core
    val mirrorCenter = Offset(cx, wukongLerp(shoulderY, waistY, 0.38f))
    val mirrorR = w * 0.042f
    drawCircle(color = cache.leatherDark.copy(alpha = 0.65f), radius = mirrorR + contourW * 0.9f, center = Offset(mirrorCenter.x, mirrorCenter.y + w * 0.003f))
    drawCircle(brush = cache.goldBrush, radius = mirrorR, center = mirrorCenter)
    drawCircle(color = cache.crimsonRich, radius = mirrorR * 0.68f, center = mirrorCenter)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF8DC), cache.goldBright, cache.goldRich),
            center = Offset(mirrorCenter.x - mirrorR * 0.14f, mirrorCenter.y - mirrorR * 0.14f),
            radius = mirrorR * 0.46f
        ),
        radius = mirrorR * 0.40f,
        center = mirrorCenter
    )
    drawCircle(
        color = cache.inkOutline.copy(alpha = 0.72f),
        radius = mirrorR,
        center = mirrorCenter,
        style = Stroke(width = contourW * 0.75f)
    )
    if (isBlazing) {
        drawStarSpark(mirrorCenter, mirrorR * 0.36f, Color.White.copy(alpha = 0.72f))
    }

    // 5. Fitted Two-Tier Shoulder Guards (modest rookie scale — burnished dark leather under-plate + beveled gold plate!)
    listOf(-1f, 1f).forEach { side ->
        val sx = cx + side * shoulderHalfW * 0.86f
        val sy = shoulderY + h * 0.010f
        // Lower dark burnished leather shoulder strap/guard casting subtle shadow on red sleeve
        val leatherUnder = wukongScratchPathB.apply {
            rewind()
            moveTo(sx - side * w * 0.036f, sy - h * 0.004f)
            quadraticTo(sx + side * w * 0.052f, sy - h * 0.014f, sx + side * w * 0.084f, sy + h * 0.028f)
            quadraticTo(sx + side * w * 0.044f, sy + h * 0.050f, sx - side * w * 0.026f, sy + h * 0.036f)
            close()
        }
        drawPath(leatherUnder, brush = cache.leatherBrush)
        drawPath(leatherUnder, color = cache.inkOutline.copy(alpha = 0.78f), style = Stroke(width = contourW * 0.82f, join = StrokeJoin.Round))

        // Upper sleek brushed-gold pauldron cap (restrained rookie silhouette, NOT oversized!)
        val goldCap = wukongScratchPathA.apply {
            rewind()
            moveTo(sx - side * w * 0.040f, sy - h * 0.014f)
            quadraticTo(
                sx + side * w * 0.048f, sy - h * 0.032f,
                sx + side * w * 0.078f, sy + h * 0.014f
            )
            quadraticTo(
                sx + side * w * 0.042f, sy + h * 0.036f,
                sx - side * w * 0.028f, sy + h * 0.022f
            )
            close()
        }
        drawPath(goldCap, brush = cache.goldBrush)
        // Subtle engraved miniature Xiangyun cloud scroll etched cleanly into the gold cap
        drawWukongCloudScroll(
            center = Offset(sx + side * w * 0.020f, sy + h * 0.006f),
            size = w * 0.046f,
            color = cache.goldDeep.copy(alpha = 0.76f),
            flipped = side < 0f
        )
        drawPath(goldCap, color = cache.inkOutline.copy(alpha = 0.80f), style = Stroke(width = contourW * 0.86f, join = StrokeJoin.Round))
    }

    // 6. Draped Woven Imperial Crimson Silk Collar Scarf with soft cloth fold lines & brass-gold ring clasp
    val scarfCollar = wukongScratchPathA.apply {
        rewind()
        moveTo(cx - shoulderHalfW * 0.64f, shoulderY - h * 0.008f)
        quadraticTo(cx, shoulderY + h * 0.034f, cx + shoulderHalfW * 0.64f, shoulderY - h * 0.008f)
        lineTo(cx + shoulderHalfW * 0.56f, shoulderY + h * 0.028f)
        quadraticTo(cx, shoulderY + h * 0.066f, cx - shoulderHalfW * 0.56f, shoulderY + h * 0.028f)
        close()
    }
    drawPath(scarfCollar, brush = cache.cloakBrush)
    // Soft cloth crease shadow across the folded crimson scarf
    val scarfFold = wukongScratchPathB.apply {
        rewind()
        moveTo(cx - shoulderHalfW * 0.44f, shoulderY + h * 0.014f)
        quadraticTo(cx, shoulderY + h * 0.048f, cx + shoulderHalfW * 0.44f, shoulderY + h * 0.014f)
    }
    drawPath(
        scarfFold,
        color = cache.crimsonDeep.copy(alpha = 0.62f),
        style = Stroke(width = (w * 0.007f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
    )
    drawPath(scarfCollar, color = cache.inkOutline.copy(alpha = 0.78f), style = Stroke(width = contourW * 0.84f, join = StrokeJoin.Round))
    // Small sculpted forged-gold collar clasp
    drawCircle(color = cache.inkOutline.copy(alpha = 0.74f), radius = w * 0.018f, center = Offset(cx, shoulderY + h * 0.024f))
    drawCircle(brush = cache.goldBrush, radius = w * 0.016f, center = Offset(cx, shoulderY + h * 0.024f))
    drawCircle(color = cache.crimsonRich, radius = w * 0.007f, center = Offset(cx, shoulderY + h * 0.024f))

    // 7. Traditional Golden Tiger-Pelt Waist Skirt (Hupi Qun) + Crimson Cloud-Embroidered Front Tabard
    val skirtTop = waistY - h * 0.004f
    val skirtBot = hipY + h * 0.104f
    val flutter = sin(fxPhase * 1.75f) * w * 0.008f

    val tigerWrap = wukongScratchPathA.apply {
        rewind()
        moveTo(cx - waistHalfW * 1.12f, skirtTop)
        lineTo(cx + waistHalfW * 1.12f, skirtTop)
        lineTo(cx + waistHalfW * 1.54f + flutter * 0.4f, skirtBot - h * 0.014f)
        lineTo(cx + waistHalfW * 0.54f, skirtBot - h * 0.036f)
        lineTo(cx + waistHalfW * 0.30f + flutter * 0.3f, skirtBot + h * 0.010f)
        lineTo(cx - waistHalfW * 0.30f + flutter * 0.3f, skirtBot + h * 0.010f)
        lineTo(cx - waistHalfW * 0.54f, skirtBot - h * 0.036f)
        lineTo(cx - waistHalfW * 1.54f + flutter * 0.4f, skirtBot - h * 0.014f)
        close()
    }
    drawPath(tigerWrap, brush = cache.tigerPeltBrush)
    clipPath(tigerWrap) {
        // Ambient shadow cast beneath leather waist belt onto the upper tiger-pelt skirt
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF2D1204).copy(alpha = 0.48f), Color.Transparent),
                startY = skirtTop,
                endY = skirtTop + h * 0.042f
            ),
            topLeft = Offset(cx - waistHalfW * 1.6f, skirtTop),
            size = Size(waistHalfW * 3.2f, h * 0.045f)
        )
        // Organic tapered dark-espresso tiger stripes following the curved drape of the pelt
        val stripeCol = cache.inkOutline.copy(alpha = 0.80f)
        val stripeW = (w * 0.0115f).coerceAtLeast(1.0f)
        listOf(-1.04f, -0.64f, 0.64f, 1.04f).forEach { sx ->
            val dir = if (sx < 0f) -1f else 1f
            val stripe = wukongScratchPathB.apply {
                rewind()
                moveTo(cx + waistHalfW * sx, skirtTop + h * 0.024f)
                quadraticTo(
                    cx + waistHalfW * (sx + dir * 0.16f), skirtTop + h * 0.056f,
                    cx + waistHalfW * (sx * 1.24f), skirtTop + h * 0.084f
                )
            }
            drawPath(stripe, color = stripeCol, style = Stroke(width = stripeW, cap = StrokeCap.Round))
        }
    }
    drawPath(tigerWrap, color = cache.inkOutline.copy(alpha = 0.78f), style = Stroke(width = contourW * 0.86f, join = StrokeJoin.Round))

    // Tailored imperial crimson woven-silk center tabard with subtle golden Xiangyun cloud embroidery
    val tabard = wukongScratchPathB.apply {
        rewind()
        moveTo(cx - waistHalfW * 0.45f, skirtTop + h * 0.014f)
        lineTo(cx + waistHalfW * 0.45f, skirtTop + h * 0.014f)
        lineTo(cx + waistHalfW * 0.35f + flutter * 0.45f, skirtBot + h * 0.016f)
        lineTo(cx + flutter * 0.45f, skirtBot + h * 0.042f)
        lineTo(cx - waistHalfW * 0.35f + flutter * 0.45f, skirtBot + h * 0.016f)
        close()
    }
    drawPath(tabard, brush = cache.cloakBrush)
    drawWukongCloudScroll(
        center = Offset(cx + flutter * 0.22f, wukongLerp(skirtTop, skirtBot, 0.56f)),
        size = waistHalfW * 0.58f,
        color = cache.goldBright.copy(alpha = 0.84f),
        flipped = false
    )
    drawPath(tabard, color = cache.goldRich.copy(alpha = 0.90f), style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round))
    drawPath(tabard, color = cache.inkOutline.copy(alpha = 0.52f), style = Stroke(width = contourW * 0.50f, join = StrokeJoin.Round))

    // 8. Sturdy Burnished Saddle-Leather Waist Belt with subtle tan stitching & Forged-Gold Cloud Buckle
    drawRoundRect(
        brush = cache.leatherBrush,
        topLeft = Offset(cx - waistHalfW * 1.16f, skirtTop - h * 0.017f),
        size = Size(waistHalfW * 2.32f, h * 0.036f),
        cornerRadius = CornerRadius(h * 0.013f, h * 0.013f)
    )
    // Subtle saddle-stitch highlights along left & right leather belt straps
    listOf(-0.86f, -0.66f, 0.66f, 0.86f).forEach { bx ->
        drawLine(
            color = cache.leatherStitch.copy(alpha = 0.72f),
            start = Offset(cx + waistHalfW * bx, skirtTop - h * 0.008f),
            end = Offset(cx + waistHalfW * bx, skirtTop + h * 0.010f),
            strokeWidth = (w * 0.0055f).coerceAtLeast(0.6f),
            cap = StrokeCap.Round
        )
    }
    drawRoundRect(
        color = cache.inkOutline.copy(alpha = 0.82f),
        topLeft = Offset(cx - waistHalfW * 1.16f, skirtTop - h * 0.017f),
        size = Size(waistHalfW * 2.32f, h * 0.036f),
        cornerRadius = CornerRadius(h * 0.013f, h * 0.013f),
        style = Stroke(width = contourW * 0.80f)
    )
    // Forged-gold center buckle framing crimson lacquer inset
    drawRoundRect(
        brush = cache.goldBrush,
        topLeft = Offset(cx - waistHalfW * 0.44f, skirtTop - h * 0.022f),
        size = Size(waistHalfW * 0.88f, h * 0.046f),
        cornerRadius = CornerRadius(h * 0.013f, h * 0.013f)
    )
    drawRoundRect(
        color = cache.inkOutline.copy(alpha = 0.78f),
        topLeft = Offset(cx - waistHalfW * 0.44f, skirtTop - h * 0.022f),
        size = Size(waistHalfW * 0.88f, h * 0.046f),
        cornerRadius = CornerRadius(h * 0.013f, h * 0.013f),
        style = Stroke(width = contourW * 0.78f)
    )
    drawCircle(color = cache.crimsonRich, radius = w * 0.0115f, center = Offset(cx, skirtTop + h * 0.001f))
    drawCircle(color = Color.White.copy(alpha = 0.68f), radius = w * 0.0038f, center = Offset(cx - w * 0.0035f, skirtTop - h * 0.002f))
}

/**
 * Draws a sculpted collectible martial arm with woven imperial crimson silk sleeve,
 * burnished dark-leather under-bracer, brushed forged-gold forearm guard, russet monkey fur wrist cuff,
 * and either an expressive agile open hand (left) or palm backing for the Ruyi staff grip (right).
 */
private fun DrawScope.drawWukongArm(
    shoulder: Offset,
    elbow: Offset,
    hand: Offset,
    w: Float,
    contourW: Float,
    drawOpenHand: Boolean,
    facingLeft: Boolean,
    cache: WukongBrushCache
) {
    val armCurve = wukongScratchPathA.apply {
        rewind()
        moveTo(shoulder.x, shoulder.y)
        quadraticTo(elbow.x, elbow.y, hand.x, hand.y)
    }
    // Woven imperial crimson silk sleeve with crisp contour & soft cloth fold highlight
    drawPath(
        armCurve,
        color = cache.inkOutline.copy(alpha = 0.78f),
        style = Stroke(width = w * 0.062f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        armCurve,
        color = cache.crimsonDeep,
        style = Stroke(width = w * 0.054f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        armCurve,
        color = cache.crimsonBright.copy(alpha = 0.62f),
        style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
    )

    // Layered Burnished Dark-Leather Bracer + Fitted Brushed-Gold Forearm Plate
    val leatherStart = Offset(wukongLerp(elbow.x, hand.x, 0.24f), wukongLerp(elbow.y, hand.y, 0.24f))
    val leatherEnd = Offset(wukongLerp(elbow.x, hand.x, 0.86f), wukongLerp(elbow.y, hand.y, 0.86f))
    drawLine(
        color = cache.inkOutline.copy(alpha = 0.80f),
        start = leatherStart,
        end = leatherEnd,
        strokeWidth = w * 0.058f,
        cap = StrokeCap.Round
    )
    drawLine(
        brush = cache.leatherBrush,
        start = leatherStart,
        end = leatherEnd,
        strokeWidth = w * 0.050f,
        cap = StrokeCap.Round
    )
    // Sleek forged-gold forearm plate strapped atop the dark leather bracer
    val plateStart = Offset(wukongLerp(elbow.x, hand.x, 0.36f), wukongLerp(elbow.y, hand.y, 0.36f))
    val plateEnd = Offset(wukongLerp(elbow.x, hand.x, 0.76f), wukongLerp(elbow.y, hand.y, 0.76f))
    drawLine(
        brush = cache.goldBrush,
        start = plateStart,
        end = plateEnd,
        strokeWidth = w * 0.040f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFFFFAE0).copy(alpha = 0.72f),
        start = Offset(plateStart.x, plateStart.y - w * 0.007f),
        end = Offset(plateEnd.x, plateEnd.y - w * 0.007f),
        strokeWidth = (w * 0.0085f).coerceAtLeast(0.8f),
        cap = StrokeCap.Round
    )

    // Soft russet monkey-fur cuff peeking out at the wrist
    val wristCuff = Offset(wukongLerp(elbow.x, hand.x, 0.90f), wukongLerp(elbow.y, hand.y, 0.90f))
    drawCircle(color = cache.furMid, radius = w * 0.025f, center = wristCuff)

    // Monkey palm (expressive agile martial poise on left; grip palm backing on right)
    val palmR = w * 0.024f
    drawCircle(color = cache.skinMid, radius = palmR, center = hand)
    drawCircle(color = cache.inkOutline.copy(alpha = 0.74f), radius = palmR, center = hand, style = Stroke(contourW * 0.80f))

    if (drawOpenHand) {
        val dir = if (facingLeft) -1f else 1f
        // Playful expressive thumb & sculpted nimble monkey fingers in heroic martial guard
        val thumbPos = Offset(hand.x - dir * w * 0.017f, hand.y - w * 0.014f)
        drawCircle(color = cache.skinLight, radius = w * 0.0115f, center = thumbPos)
        drawCircle(color = cache.inkOutline.copy(alpha = 0.72f), radius = w * 0.0115f, center = thumbPos, style = Stroke(contourW * 0.68f))
        for (i in 0 until 3) {
            val fx = hand.x + dir * w * (0.014f + i * 0.005f)
            val fy = hand.y + w * (-0.011f + i * 0.011f)
            drawCircle(color = cache.skinMid, radius = w * 0.0095f, center = Offset(fx, fy))
            drawCircle(color = cache.inkOutline.copy(alpha = 0.68f), radius = w * 0.0095f, center = Offset(fx, fy), style = Stroke(contourW * 0.62f))
        }
    }
}

/**
 * Pass 3 of the natural 2-pass Ruyi Jingu Bang grip:
 * Draws curled monkey fingers & wrapped thumb closing snugly OVER the front of the dark staff shaft,
 * rotating seamlessly with the staff angle so his hand always grips the rod authentically!
 */
private fun DrawScope.drawWukongStaffGripFingers(
    gripCenter: Offset,
    staffAngleDeg: Float,
    w: Float,
    contourW: Float,
    cache: WukongBrushCache
) {
    rotate(degrees = staffAngleDeg, pivot = gripCenter) {
        val fingerW = w * 0.044f
        val fingerH = w * 0.0155f
        val fingerLeft = gripCenter.x - fingerW * 0.50f

        // Three distinct curled monkey fingers wrapping horizontally across the front of the staff grip
        for (i in -1..1) {
            val fy = gripCenter.y + i * (fingerH * 0.96f)
            val topLeft = Offset(fingerLeft, fy - fingerH * 0.48f)
            drawRoundRect(
                color = if (i == -1) cache.skinLight else cache.skinMid,
                topLeft = topLeft,
                size = Size(fingerW, fingerH),
                cornerRadius = CornerRadius(fingerH * 0.50f, fingerH * 0.50f)
            )
            // Subtle warm shadow under each curled knuckle for tactile collectible depth
            drawRoundRect(
                color = cache.inkOutline.copy(alpha = 0.74f),
                topLeft = topLeft,
                size = Size(fingerW, fingerH),
                cornerRadius = CornerRadius(fingerH * 0.50f, fingerH * 0.50f),
                style = Stroke(width = (contourW * 0.68f).coerceAtLeast(0.65f))
            )
        }

        // Opposing wrapped monkey thumb locking securely over the top-left of the staff shaft
        val thumbW = w * 0.030f
        val thumbH = w * 0.015f
        val thumbPos = Offset(gripCenter.x - w * 0.022f, gripCenter.y - fingerH * 1.38f)
        drawRoundRect(
            color = cache.skinLight,
            topLeft = thumbPos,
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbH * 0.5f, thumbH * 0.5f)
        )
        drawRoundRect(
            color = cache.inkOutline.copy(alpha = 0.76f),
            topLeft = thumbPos,
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbH * 0.5f, thumbH * 0.5f),
            style = Stroke(width = (contourW * 0.70f).coerceAtLeast(0.68f))
        )
    }
}

/**
 * Historical & Classical Chinese Monkey King head (Mei Hou Wang / Qi Tian Da Sheng):
 * - Rooted in Ming/Qing Journey to the West iconography, Golden Snub-Nosed Monkey silhouette,
 *   and classical Peking Opera Monkey Face (Hou Lian) painting traditions:
 *   1. Lush golden-russet furred monkey cranium with windswept crown tuft & layered cheek ruffs
 *   2. Prominent rounded-cupped monkey ears with inner conch depth & subtle golden warrior hoop
 *   3. Classic Peach-Heart pale face mask (Tao Xin Lian) — widow's-peak brow dip, pinched cheeks,
 *      and sculpted simian lower muzzle framed organically by cheek fur
 *   4. Traditional Peking Opera vermilion-crimson inverted-peach eye mask sweeping across the
 *      upper nose bridge into upturned flame wings
 *   5. Clipped, jewel-luminous Fiery Golden Eyes (Huoyan Jinjing) with eyelid fold & shadow
 *   6. Authentic sculpted upturned monkey nose with delicate nostril crescents & philtrum crease
 *   7. Charismatic Great Sage smirk / fearless battle grin with subtle monkey canine glints
 */
private fun DrawScope.drawWukongHeroHead(
    headCx: Float,
    headCy: Float,
    headR: Float,
    eyeR: Float,
    mood: PipMood,
    isBlinking: Boolean,
    isBlazing: Boolean,
    fxPhase: Float,
    extraPose: Float,
    w: Float,
    contourW: Float,
    cache: WukongBrushCache,
    blinkProgress: Float = if (isBlinking) 1f else 0f,
    idleExpression: Int = 0,
    idleExpressionBlend: Float = 0f
) {
    val furSway = sin(fxPhase * 1.45f) * headR * (0.026f + extraPose * 0.032f)
    val exprBlend = if (mood == PipMood.IDLE) idleExpressionBlend.coerceIn(0f, 1f) else 0f
    val isWinking = mood == PipMood.IDLE && idleExpression == 1 && exprBlend > 0.01f
    val isGlanceRight = mood == PipMood.IDLE && idleExpression == 2 && exprBlend > 0.01f
    val isWarmGrin = mood == PipMood.IDLE && idleExpression == 3 && exprBlend > 0.01f
    val isGlanceLeft = mood == PipMood.IDLE && idleExpression == 4 && exprBlend > 0.01f
    val isHappyMood = mood == PipMood.CHEER || mood == PipMood.VICTORY
    val effectiveBlink = blinkProgress.coerceIn(0f, 1f)

    // 1. Symmetrical Classical Monkey Ears (clean rounded-cupped simian silhouette with conch depth)
    listOf(-1f, 1f).forEach { side ->
        val ex = headCx + side * headR * 0.85f
        val ey = headCy + headR * 0.02f
        val earPath = wukongScratchPathB.apply {
            rewind()
            moveTo(ex - side * headR * 0.04f, ey - headR * 0.24f)
            cubicTo(
                ex + side * headR * 0.34f, ey - headR * 0.40f,
                ex + side * headR * 0.46f, ey - headR * 0.06f,
                ex + side * headR * 0.36f, ey + headR * 0.17f
            )
            cubicTo(
                ex + side * headR * 0.28f, ey + headR * 0.33f,
                ex + side * headR * 0.06f, ey + headR * 0.31f,
                ex - side * headR * 0.04f, ey + headR * 0.19f
            )
            close()
        }
        drawPath(earPath, color = cache.skinMid)
        // Soft recessed inner monkey ear conch
        val innerEar = wukongScratchPathC.apply {
            rewind()
            moveTo(ex + side * headR * 0.04f, ey - headR * 0.13f)
            cubicTo(
                ex + side * headR * 0.24f, ey - headR * 0.22f,
                ex + side * headR * 0.30f, ey + headR * 0.02f,
                ex + side * headR * 0.19f, ey + headR * 0.16f
            )
            quadraticTo(ex + side * headR * 0.05f, ey + headR * 0.15f, ex + side * headR * 0.04f, ey - headR * 0.13f)
            close()
        }
        drawPath(innerEar, color = cache.skinShade.copy(alpha = 0.72f))
        val earFold = wukongScratchPathC.apply {
            rewind()
            moveTo(ex + side * headR * 0.09f, ey - headR * 0.03f)
            quadraticTo(ex + side * headR * 0.20f, ey - headR * 0.01f, ex + side * headR * 0.15f, ey + headR * 0.10f)
        }
        drawPath(
            earFold,
            color = Color(0xFF8C4A27).copy(alpha = 0.58f),
            style = Stroke(width = (contourW * 0.68f).coerceAtLeast(0.68f), cap = StrokeCap.Round)
        )
        drawPath(
            earPath,
            color = cache.inkOutline.copy(alpha = 0.80f),
            style = Stroke(width = contourW * 0.90f, join = StrokeJoin.Round)
        )
    }

    // 2. Symmetrical Warm Chestnut-Russet Furred Monkey Cranium with Textured Fur Tufts & Cheek Ruffs
    //    (Distinctly soft textured monkey fur above the circlet — never smooth or helmet-like!)
    val furHead = wukongScratchPathA.apply {
        rewind()
        // Sculpted natural fluffy monkey crown fur tufts (clearly soft fur above the golden circlet!)
        moveTo(headCx, headCy - headR * 1.15f)
        quadraticTo(headCx + headR * 0.15f, headCy - headR * 1.00f, headCx + headR * 0.34f, headCy - headR * 1.09f)
        quadraticTo(headCx + headR * 0.44f, headCy - headR * 0.95f, headCx + headR * 0.62f, headCy - headR * 0.97f)
        quadraticTo(headCx + headR * 0.72f, headCy - headR * 0.84f, headCx + headR * 0.76f, headCy - headR * 0.70f)
        // Right rounded temple & perfectly symmetrical plush layered cheek-ruffs
        cubicTo(
            headCx + headR * 0.96f, headCy - headR * 0.50f,
            headCx + headR * 1.00f, headCy - headR * 0.14f,
            headCx + headR * 0.96f, headCy + headR * 0.10f
        )
        quadraticTo(headCx + headR * 1.16f + furSway, headCy + headR * 0.24f, headCx + headR * 1.02f + furSway * 0.6f, headCy + headR * 0.39f)
        quadraticTo(headCx + headR * 1.11f + furSway, headCy + headR * 0.57f, headCx + headR * 0.86f + furSway * 0.4f, headCy + headR * 0.69f)
        // Symmetrical furred jawline converging softly beneath chin
        quadraticTo(headCx + headR * 0.42f, headCy + headR * 0.95f, headCx, headCy + headR * 0.94f)
        quadraticTo(headCx - headR * 0.42f, headCy + headR * 0.95f, headCx - headR * 0.86f - furSway * 0.4f, headCy + headR * 0.69f)
        // Mirror left plush layered cheek-ruffs (perfectly balanced symmetry!)
        quadraticTo(headCx - headR * 1.11f - furSway, headCy + headR * 0.57f, headCx - headR * 1.02f - furSway * 0.6f, headCy + headR * 0.39f)
        quadraticTo(headCx - headR * 1.16f - furSway, headCy + headR * 0.24f, headCx - headR * 0.96f, headCy + headR * 0.10f)
        cubicTo(
            headCx - headR * 1.00f, headCy - headR * 0.14f,
            headCx - headR * 0.96f, headCy - headR * 0.50f,
            headCx - headR * 0.76f, headCy - headR * 0.70f
        )
        quadraticTo(headCx - headR * 0.72f, headCy - headR * 0.84f, headCx - headR * 0.62f, headCy - headR * 0.97f)
        quadraticTo(headCx - headR * 0.44f, headCy - headR * 0.95f, headCx - headR * 0.34f, headCy - headR * 1.09f)
        quadraticTo(headCx - headR * 0.15f, headCy - headR * 1.00f, headCx, headCy - headR * 1.15f)
        close()
    }
    drawPath(
        path = furHead,
        brush = Brush.verticalGradient(
            colors = WUKONG_HAIR_COLORS,
            startY = headCy - headR * 1.15f,
            endY = headCy + headR * 0.95f
        )
    )
    // Directional warm top-left key light & deep ambient lower-jaw fur shading clipped inside cranium
    clipPath(furHead) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cache.furHighlight.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(headCx - headR * 0.32f, headCy - headR * 0.72f),
                radius = headR * 0.78f
            ),
            radius = headR * 0.78f,
            center = Offset(headCx - headR * 0.32f, headCy - headR * 0.72f)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0xFF2C0E03).copy(alpha = 0.48f)),
                startY = headCy + headR * 0.54f,
                endY = headCy + headR * 0.96f
            ),
            topLeft = Offset(headCx - headR * 1.3f, headCy + headR * 0.54f),
            size = Size(headR * 2.6f, headR * 0.44f)
        )
    }
    drawPath(
        furHead,
        color = cache.inkOutline.copy(alpha = 0.84f),
        style = Stroke(width = contourW * 0.92f, join = StrokeJoin.Round)
    )

    // Refined symmetrical fur-lock strokes along crown tufts & layered cheek ruffs
    val furStrandStroke = Stroke(width = (w * 0.0078f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
    listOf(-1f, 1f).forEach { side ->
        // Crown fur-tuft highlight strokes above the circlet
        val crownLock = wukongScratchPathB.apply {
            rewind()
            moveTo(headCx + side * headR * 0.14f, headCy - headR * 0.88f)
            quadraticTo(
                headCx + side * headR * 0.34f, headCy - headR * 0.98f,
                headCx + side * headR * 0.54f, headCy - headR * 0.82f
            )
        }
        drawPath(crownLock, color = cache.furHighlight.copy(alpha = 0.58f), style = furStrandStroke)

        // Multi-strand sculpted warm honey-russet cheek-fur detailing
        for (k in 0..2) {
            val yOff = headR * (0.14f + k * 0.20f)
            val strand = wukongScratchPathB.apply {
                rewind()
                moveTo(headCx + side * headR * 0.78f, headCy + yOff)
                quadraticTo(
                    headCx + side * headR * (1.00f - k * 0.05f) + side * furSway * 0.45f,
                    headCy + yOff + headR * 0.10f,
                    headCx + side * headR * (0.86f - k * 0.08f) + side * furSway * 0.50f,
                    headCy + yOff + headR * 0.24f
                )
            }
            drawPath(
                strand,
                color = if (k == 0) cache.furHighlight.copy(alpha = 0.62f) else cache.furDark.copy(alpha = 0.45f),
                style = furStrandStroke
            )
        }
    }

    // 3. Classical Peach-Heart Monkey Face Mask (Tao Xin Lian — iconic historic Sun Wukong silhouette!)
    translate(left = headCx, top = headCy) {
        val faceMask = wukongScratchPathA.apply {
            rewind()
            // Center-forehead widow's-peak dip (hallmark of classical Sun Wukong monkey face!)
            moveTo(0f, -headR * 0.34f)
            // Right upper arched brow dome sweeping cleanly around right eye
            cubicTo(
                headR * 0.24f, -headR * 0.62f,
                headR * 0.72f, -headR * 0.56f,
                headR * 0.80f, -headR * 0.04f
            )
            // Subtle monkey cheekbone pinch inward, then sculpted heroic muzzle curve down to chin
            cubicTo(
                headR * 0.82f, headR * 0.18f,
                headR * 0.64f, headR * 0.26f,
                headR * 0.67f, headR * 0.42f
            )
            cubicTo(
                headR * 0.71f, headR * 0.66f,
                headR * 0.34f, headR * 0.85f,
                0f, headR * 0.87f
            )
            // Mirror left muzzle & cheekbone pinch
            cubicTo(
                -headR * 0.34f, headR * 0.85f,
                -headR * 0.71f, headR * 0.66f,
                -headR * 0.67f, headR * 0.42f
            )
            cubicTo(
                -headR * 0.64f, headR * 0.26f,
                -headR * 0.82f, headR * 0.18f,
                -headR * 0.80f, -headR * 0.04f
            )
            // Left upper arched brow dome back to widow's-peak dip
            cubicTo(
                -headR * 0.72f, -headR * 0.56f,
                -headR * 0.24f, -headR * 0.62f,
                0f, -headR * 0.34f
            )
            close()
        }
        drawPath(path = faceMask, brush = cache.faceBrush)

        // Sculpted 3D monkey-face shading & muzzle volume clipped cleanly inside the Peach-Heart mask
        clipPath(faceMask) {
            // Soft upper brow-ridge cast shadow beneath the fur hairline
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        cache.skinShade.copy(alpha = 0.32f),
                        Color.Transparent
                    ),
                    startY = -headR * 0.62f,
                    endY = -headR * 0.16f
                ),
                topLeft = Offset(-headR, -headR * 0.62f),
                size = Size(headR * 2f, headR * 0.48f)
            )
            // Sculpted sunlit lower monkey muzzle highlight (gives subtle 3D simian snout volume!)
            val muzzleCenter = Offset(0f, headR * 0.48f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF8EE).copy(alpha = 0.68f),
                        Color.Transparent
                    ),
                    center = muzzleCenter,
                    radius = headR * 0.48f
                ),
                topLeft = Offset(-headR * 0.50f, headR * 0.16f),
                size = Size(headR * 1.00f, headR * 0.64f)
            )
            // Refined warm cheekbone contour definition & subtle cheek-ruff edge shadow
            val cheekBlushAlpha = (0.26f +
                (if (isHappyMood) 0.12f else 0f) +
                (if (isWarmGrin) 0.11f * exprBlend else 0f) +
                (if (isWinking) 0.08f * exprBlend else 0f)
                ).coerceAtMost(0.42f)
            listOf(-1f, 1f).forEach { side ->
                val cheekBlush = Offset(side * headR * 0.44f, headR * 0.30f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE07A5F).copy(alpha = cheekBlushAlpha),
                            Color.Transparent
                        ),
                        center = cheekBlush,
                        radius = headR * 0.24f
                    ),
                    topLeft = Offset(cheekBlush.x - headR * 0.24f, cheekBlush.y - headR * 0.16f),
                    size = Size(headR * 0.48f, headR * 0.32f)
                )
                val edgeCenter = Offset(side * headR * 0.70f, headR * 0.34f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cache.furMid.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = edgeCenter,
                        radius = headR * 0.25f
                    ),
                    radius = headR * 0.25f,
                    center = edgeCenter
                )
            }
        }
        drawPath(
            path = faceMask,
            color = Color(0xFF6B2D10).copy(alpha = 0.74f),
            style = Stroke(width = contourW * 0.85f, join = StrokeJoin.Round)
        )
    }

    // 4. Restrained, Symmetrical Peking Opera Vermilion Eye Accent (soft & refined — lets golden eyes shine!)
    val eyeY = headCy + headR * 0.04f
    val eyeSpread = headR * 0.36f
    val isOops = mood == PipMood.OOPS
    val eyeH = eyeR * (if (isOops) 1.02f else 0.88f)
    val eyeW = eyeR * 1.14f

    listOf(-1f, 1f).forEach { side ->
        val ex = headCx + side * eyeSpread
        // Sleek, tight tapered vermilion eye-wing framing upper-outer eye without flooding cheeks
        val eyeAccent = wukongScratchPathB.apply {
            rewind()
            moveTo(ex - side * eyeW * 0.86f, eyeY + eyeH * 0.08f)
            cubicTo(
                ex - side * eyeW * 0.32f, eyeY - eyeH * 1.06f,
                ex + side * eyeW * 0.62f, eyeY - eyeH * 1.16f,
                ex + side * eyeW * 1.24f, eyeY - eyeH * 0.90f
            )
            cubicTo(
                ex + side * eyeW * 1.08f, eyeY - eyeH * 0.14f,
                ex + side * eyeW * 0.66f, eyeY + eyeH * 0.44f,
                ex - side * eyeW * 0.36f, eyeY + eyeH * 0.36f
            )
            close()
        }
        drawPath(
            path = eyeAccent,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFD9382E).copy(alpha = if (isBlazing) 0.60f else 0.48f),
                    Color(0xFFB91C1C).copy(alpha = if (isBlazing) 0.36f else 0.24f)
                ),
                startY = eyeY - eyeH * 1.16f,
                endY = eyeY + eyeH * 0.44f
            )
        )
    }

    // 5. Clipped, Jewel-Luminous Fiery Golden Eyes (Huoyan Jinjing) with smooth blinking & expressive gaze!
    val blinkStrokeW = (w * 0.020f).coerceAtLeast(1.65f)
    val moodSquint = when (mood) {
        PipMood.FEVER -> 0.20f
        PipMood.FOCUSED -> 0.16f
        else -> 0f
    }
    listOf(-1f, 1f).forEach { side ->
        val ex = headCx + side * eyeSpread
        val winkClose = if (isWinking && side > 0f) exprBlend else 0f
        val smileEyeClose = if (isHappyMood) 1f else if (isWarmGrin) exprBlend else 0f
        val happyArc = maxOf(winkClose, smileEyeClose)
        val eyeBlink = if (happyArc > 0.08f) 0f else effectiveBlink

        if (happyArc >= 0.45f) {
            // Joyful curved smiling / cheeky winking crescent eye matching Wukong's phoenix lash style
            val arcLift = ((happyArc - 0.45f) / 0.55f).coerceIn(0f, 1f)
            val arcPeakY = eyeY - eyeH * (0.34f + 0.22f * arcLift)
            val arcInnerY = eyeY + eyeH * 0.24f
            val arcOuterY = eyeY + eyeH * (0.04f - 0.12f * arcLift)

            // Soft warm eyelid fill behind the happy crescent
            val closedLid = wukongScratchPathA.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.90f, arcInnerY)
                quadraticTo(ex + side * eyeW * 0.06f, arcPeakY - eyeH * 0.10f, ex + side * eyeW * 1.02f, arcOuterY)
                quadraticTo(ex + side * eyeW * 0.10f, eyeY + eyeH * 0.44f, ex - side * eyeW * 0.90f, arcInnerY)
                close()
            }
            drawPath(closedLid, color = cache.skinMid.copy(alpha = 0.88f))

            // Sculpted tapered happy crescent upper lash with signature upturned phoenix wing
            val happyLash = wukongScratchPathB.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.94f, arcInnerY)
                cubicTo(
                    ex - side * eyeW * 0.30f, arcPeakY - eyeH * 0.22f,
                    ex + side * eyeW * 0.52f, arcPeakY - eyeH * 0.24f,
                    ex + side * eyeW * 1.18f, arcOuterY - eyeH * 0.18f
                )
                cubicTo(
                    ex + side * eyeW * 0.72f, arcOuterY + eyeH * 0.14f,
                    ex + side * eyeW * 0.32f, arcPeakY + eyeH * 0.18f,
                    ex - side * eyeW * 0.28f, arcPeakY + eyeH * 0.16f
                )
                quadraticTo(
                    ex - side * eyeW * 0.68f, arcInnerY + eyeH * 0.06f,
                    ex - side * eyeW * 0.94f, arcInnerY
                )
                close()
            }
            drawPath(happyLash, color = cache.inkOutline)

            // Subtle warm upper eyelid fold crease above the smiling arc
            val crease = wukongScratchPathC.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.56f, arcPeakY - eyeH * 0.16f)
                quadraticTo(ex + side * eyeW * 0.10f, arcPeakY - eyeH * 0.34f, ex + side * eyeW * 0.68f, arcOuterY - eyeH * 0.26f)
            }
            drawPath(
                crease,
                color = cache.skinShade.copy(alpha = 0.58f),
                style = Stroke(width = (contourW * 0.75f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
            )
        } else if (eyeBlink >= 0.82f) {
            // Crisp, unmistakable natural closed-eyelid blink with warm skin lid & bold curved lash
            val lidPatch = wukongScratchPathA.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.98f, eyeY + eyeH * 0.16f)
                cubicTo(
                    ex - side * eyeW * 0.32f, eyeY - eyeH * 0.82f,
                    ex + side * eyeW * 0.56f, eyeY - eyeH * 0.84f,
                    ex + side * eyeW * 1.06f, eyeY - eyeH * 0.34f
                )
                cubicTo(
                    ex + side * eyeW * 0.72f, eyeY + eyeH * 0.60f,
                    ex - side * eyeW * 0.28f, eyeY + eyeH * 0.68f,
                    ex - side * eyeW * 0.98f, eyeY + eyeH * 0.16f
                )
                close()
            }
            drawPath(
                path = lidPatch,
                brush = Brush.verticalGradient(
                    colors = listOf(cache.skinMid, cache.skinLight),
                    startY = eyeY - eyeH * 0.80f,
                    endY = eyeY + eyeH * 0.60f
                )
            )
            // Soft upper lid fold line for 3D closed-eyelid volume
            val lidCrease = wukongScratchPathC.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.56f, eyeY - eyeH * 0.20f)
                quadraticTo(ex + side * eyeW * 0.14f, eyeY - eyeH * 0.34f, ex + side * eyeW * 0.76f, eyeY - eyeH * 0.18f)
            }
            drawPath(
                lidCrease,
                color = cache.skinShade.copy(alpha = 0.56f),
                style = Stroke(width = (contourW * 0.75f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
            )
            // Bold downward-curved closed lash with crisp outer phoenix wing flick
            val closedLash = wukongScratchPathB.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.96f, eyeY + eyeH * 0.16f)
                cubicTo(
                    ex - side * eyeW * 0.28f, eyeY + eyeH * 0.48f,
                    ex + side * eyeW * 0.52f, eyeY + eyeH * 0.44f,
                    ex + side * eyeW * 1.18f, eyeY + eyeH * 0.02f
                )
            }
            drawPath(closedLash, cache.inkOutline, style = Stroke(width = blinkStrokeW, cap = StrokeCap.Round))
        } else {
            // Open or smoothly mid-blink / squinting / glancing golden eyes (100% identical to original when neutral!)
            val upperDrop = maxOf(eyeBlink, moodSquint).coerceIn(0f, 0.82f)
            val happyPreSquint = if (happyArc in 0.01f..0.45f) (happyArc / 0.45f) * 0.58f else 0f
            val lowerLift = maxOf(eyeBlink * 0.22f, happyPreSquint).coerceIn(0f, 0.65f)

            val gazeX = when {
                isGlanceRight -> eyeR * 0.25f * exprBlend
                isGlanceLeft -> -eyeR * 0.25f * exprBlend
                isWinking && side < 0f -> eyeR * 0.07f * exprBlend
                mood == PipMood.IDLE -> sin(fxPhase * 0.65f) * eyeR * 0.06f
                else -> 0f
            }
            val gazeY = when {
                isGlanceRight || isGlanceLeft -> -eyeR * 0.05f * exprBlend
                else -> 0f
            }
            val irisCx = ex - side * eyeR * 0.04f + gazeX
            val irisCy = eyeY + eyeH * 0.02f + gazeY
            val irisR = eyeR * (if (isOops) 0.56f else 0.72f)

            // Smoothly interpolated upper & lower eyelid points (exact original coordinates when upperDrop == 0 && lowerLift == 0)
            val upperCtrl1Y = wukongLerp(eyeY - eyeH * 0.94f, eyeY + eyeH * 0.42f, upperDrop)
            val upperCtrl2Y = wukongLerp(eyeY - eyeH * 0.96f, eyeY + eyeH * 0.38f, upperDrop)
            val outerCornerY = wukongLerp(eyeY - eyeH * 0.42f, eyeY + eyeH * 0.04f, upperDrop)
            val lowerCtrl1Y = wukongLerp(eyeY + eyeH * 0.68f, eyeY + eyeH * 0.14f, lowerLift)
            val lowerCtrl2Y = wukongLerp(eyeY + eyeH * 0.78f, eyeY + eyeH * 0.18f, lowerLift)

            // Crisp almond-phoenix sclera aperture
            val sclera = wukongScratchPathA.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.98f, eyeY + eyeH * 0.16f)
                cubicTo(
                    ex - side * eyeW * 0.32f, upperCtrl1Y,
                    ex + side * eyeW * 0.56f, upperCtrl2Y,
                    ex + side * eyeW * 1.06f, outerCornerY
                )
                cubicTo(
                    ex + side * eyeW * 0.72f, lowerCtrl1Y,
                    ex - side * eyeW * 0.28f, lowerCtrl2Y,
                    ex - side * eyeW * 0.98f, eyeY + eyeH * 0.16f
                )
                close()
            }
            drawPath(sclera, color = Color(0xFFFFFDF9))

            // Clip iris, pupil, molten crescent, cast shadow & catchlights strictly inside the eyelids
            clipPath(sclera) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF475569).copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        startY = eyeY - eyeH,
                        endY = eyeY - eyeH * 0.18f
                    ),
                    topLeft = Offset(ex - eyeW * 1.2f, eyeY - eyeH),
                    size = Size(eyeW * 2.4f, eyeH * 0.85f)
                )

                translate(left = irisCx, top = irisCy) {
                    drawCircle(
                        brush = cache.eyeIrisBrush,
                        radius = irisR,
                        center = Offset.Zero
                    )
                    drawCircle(
                        color = Color(0xFF7C2D12).copy(alpha = 0.84f),
                        radius = irisR,
                        center = Offset.Zero,
                        style = Stroke(width = (eyeR * 0.10f).coerceAtLeast(0.75f))
                    )
                }

                // Luminous lower molten-gold crescent (signature Fiery Golden Eyes!)
                drawArc(
                    color = cache.goldBright.copy(alpha = 0.95f),
                    startAngle = 24f,
                    sweepAngle = 132f,
                    useCenter = false,
                    topLeft = Offset(irisCx - irisR * 0.72f, irisCy - irisR * 0.68f),
                    size = Size(irisR * 1.44f, irisR * 1.38f),
                    style = Stroke(width = (eyeR * 0.15f).coerceAtLeast(0.85f), cap = StrokeCap.Round)
                )

                // Sharp obsidian warrior pupil
                val pupilW = irisR * (if (isOops) 0.56f else 0.66f)
                val pupilH = irisR * (if (isOops) 0.68f else 0.84f)
                drawOval(
                    color = cache.inkOutline,
                    topLeft = Offset(irisCx - pupilW * 0.5f, irisCy - pupilH * 0.52f),
                    size = Size(pupilW, pupilH)
                )
                if (isBlazing) {
                    drawOval(
                        color = cache.goldRich.copy(alpha = 0.82f),
                        topLeft = Offset(irisCx - pupilW * 0.60f, irisCy - pupilH * 0.60f),
                        size = Size(pupilW * 1.20f, pupilH * 1.20f),
                        style = Stroke(width = (eyeR * 0.06f).coerceAtLeast(0.55f))
                    )
                }

                // Translucent upper-eyelid shadow over top of iris
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF2B0E06).copy(alpha = 0.34f),
                            Color.Transparent
                        ),
                        startY = eyeY - eyeH * 0.92f,
                        endY = eyeY - eyeH * 0.08f
                    ),
                    topLeft = Offset(ex - eyeW * 1.2f, eyeY - eyeH * 0.95f),
                    size = Size(eyeW * 2.4f, eyeH * 0.90f)
                )

                // Crisp dual specular catchlights
                val catchBoost = if (isWinking && side < 0f) 1f + 0.16f * exprBlend else 1f
                drawCircle(
                    color = Color.White,
                    radius = eyeR * 0.21f * catchBoost,
                    center = Offset(irisCx - eyeR * 0.24f, irisCy - eyeR * 0.24f)
                )
                drawCircle(
                    color = cache.goldBright,
                    radius = eyeR * 0.10f * catchBoost,
                    center = Offset(irisCx + eyeR * 0.22f, irisCy + eyeR * 0.20f)
                )
            }

            // Smooth warm-peach descending upper eyelid skin cover during mid-blink or fierce squint
            if (upperDrop > 0.04f) {
                val descendingLid = wukongScratchPathC.apply {
                    rewind()
                    moveTo(ex - side * eyeW * 0.98f, eyeY + eyeH * 0.16f)
                    cubicTo(
                        ex - side * eyeW * 0.32f, eyeY - eyeH * 0.94f,
                        ex + side * eyeW * 0.56f, eyeY - eyeH * 0.96f,
                        ex + side * eyeW * 1.06f, eyeY - eyeH * 0.42f
                    )
                    lineTo(ex + side * eyeW * 1.06f, outerCornerY)
                    cubicTo(
                        ex + side * eyeW * 0.56f, upperCtrl2Y,
                        ex - side * eyeW * 0.32f, upperCtrl1Y,
                        ex - side * eyeW * 0.98f, eyeY + eyeH * 0.16f
                    )
                    close()
                }
                drawPath(descendingLid, color = cache.skinMid.copy(alpha = 0.92f))
            }

            // Sculpted tapered obsidian upper lash with dramatic upturned phoenix wing (glides smoothly with eyelid!)
            val lashOuterTipY = wukongLerp(eyeY - eyeH * 0.62f, eyeY - eyeH * 0.04f, upperDrop)
            val lashTop1Y = wukongLerp(eyeY - eyeH * 1.04f, eyeY + eyeH * 0.30f, upperDrop)
            val lashTop2Y = wukongLerp(eyeY - eyeH * 1.08f, eyeY + eyeH * 0.26f, upperDrop)
            val lashBot1Y = wukongLerp(eyeY - eyeH * 0.34f, eyeY + eyeH * 0.12f, upperDrop)
            val lashBot2Y = wukongLerp(eyeY - eyeH * 0.72f, eyeY + eyeH * 0.46f, upperDrop)
            val lashBot3Y = wukongLerp(eyeY - eyeH * 0.66f, eyeY + eyeH * 0.48f, upperDrop)
            val lashMidReturnY = wukongLerp(eyeY - eyeH * 0.20f, eyeY + eyeH * 0.26f, upperDrop)

            val upperLash = wukongScratchPathB.apply {
                rewind()
                moveTo(ex - side * eyeW * 1.00f, eyeY + eyeH * 0.18f)
                cubicTo(
                    ex - side * eyeW * 0.34f, lashTop1Y,
                    ex + side * eyeW * 0.62f, lashTop2Y,
                    ex + side * eyeW * 1.24f, lashOuterTipY
                )
                cubicTo(
                    ex + side * eyeW * 0.84f, lashBot1Y,
                    ex + side * eyeW * 0.42f, lashBot2Y,
                    ex - side * eyeW * 0.30f, lashBot3Y
                )
                quadraticTo(
                    ex - side * eyeW * 0.74f, lashMidReturnY,
                    ex - side * eyeW * 1.00f, eyeY + eyeH * 0.18f
                )
                close()
            }
            drawPath(upperLash, color = cache.inkOutline)

            // Crisp lower lash rim
            val lowerRim = wukongScratchPathC.apply {
                rewind()
                moveTo(ex - side * eyeW * 0.48f, wukongLerp(eyeY + eyeH * 0.54f, eyeY + eyeH * 0.20f, lowerLift))
                quadraticTo(
                    ex + side * eyeW * 0.38f, wukongLerp(eyeY + eyeH * 0.66f, eyeY + eyeH * 0.22f, lowerLift),
                    ex + side * eyeW * 0.96f, wukongLerp(eyeY - eyeH * 0.16f, eyeY + eyeH * 0.04f, upperDrop)
                )
            }
            drawPath(
                lowerRim,
                color = cache.inkOutline.copy(alpha = 0.58f),
                style = Stroke(width = (contourW * 0.70f).coerceAtLeast(0.7f), cap = StrokeCap.Round)
            )

            // Razor-thin golden eye-fire trail ONLY when blazing
            if (isBlazing) {
                val flamePulse = 0.78f + 0.22f * sin(fxPhase * 5.2f)
                val flareStart = Offset(ex + side * eyeW * 1.18f, lashOuterTipY)
                val flareEnd = Offset(
                    flareStart.x + side * headR * 0.30f * flamePulse,
                    flareStart.y - headR * 0.18f * flamePulse
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(cache.goldBright.copy(alpha = 0.90f), Color.Transparent),
                        start = flareStart,
                        end = flareEnd
                    ),
                    start = flareStart,
                    end = flareEnd,
                    strokeWidth = (contourW * 1.35f).coerceAtLeast(1.2f),
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // 6. Authentic Classical Monkey Nose (subtle upturned simian nose bridge, twin nostril crescents & philtrum)
    val noseY = headCy + headR * 0.32f
    // Subtle sculpted simian nose-tip pad highlight & under-shadow
    val nosePad = wukongScratchPathC.apply {
        rewind()
        moveTo(headCx - headR * 0.11f, noseY + headR * 0.01f)
        quadraticTo(headCx, noseY - headR * 0.08f, headCx + headR * 0.11f, noseY + headR * 0.01f)
        quadraticTo(headCx, noseY + headR * 0.07f, headCx - headR * 0.11f, noseY + headR * 0.01f)
        close()
    }
    drawPath(nosePad, color = cache.skinShade.copy(alpha = 0.44f))
    // Crisp twin angled monkey nostril crescents (hallmark of classical Chinese Sun Wukong faces!)
    val nostrilStroke = Stroke(width = (contourW * 0.92f).coerceAtLeast(0.85f), cap = StrokeCap.Round)
    listOf(-1f, 1f).forEach { side ->
        val nostril = wukongScratchPathC.apply {
            rewind()
            moveTo(headCx + side * headR * 0.03f, noseY + headR * 0.015f)
            quadraticTo(
                headCx + side * headR * 0.075f, noseY - headR * 0.025f,
                headCx + side * headR * 0.105f, noseY + headR * 0.010f
            )
        }
        drawPath(nostril, color = cache.inkOutline.copy(alpha = 0.78f), style = nostrilStroke)
    }
    // Faint sunlit nose-bridge highlight dot + delicate philtrum crease connecting to upper lip
    drawCircle(
        color = Color(0xFFFFFAF2).copy(alpha = 0.75f),
        radius = (headR * 0.030f).coerceAtLeast(0.75f),
        center = Offset(headCx, noseY - headR * 0.045f)
    )
    drawLine(
        color = cache.skinShade.copy(alpha = 0.62f),
        start = Offset(headCx, noseY + headR * 0.075f),
        end = Offset(headCx, headCy + headR * 0.49f),
        strokeWidth = (contourW * 0.65f).coerceAtLeast(0.65f),
        cap = StrokeCap.Round
    )

    // 7. Charismatic Mei Hou Wang Expressions (with subtle monkey canine glint & sculpted lower-lip depth!)
    val mouthY = headCy + headR * 0.56f
    when (mood) {
        PipMood.VICTORY, PipMood.CHEER, PipMood.FEVER -> {
            // Fearless, charismatic Monkey King battle grin with subtle canine teeth glints
            val grin = wukongScratchPathC.apply {
                rewind()
                moveTo(headCx - headR * 0.28f, mouthY + headR * 0.02f)
                quadraticTo(headCx + headR * 0.02f, mouthY - headR * 0.04f, headCx + headR * 0.34f, mouthY - headR * 0.10f)
                quadraticTo(headCx + headR * 0.12f, mouthY + headR * 0.23f, headCx - headR * 0.28f, mouthY + headR * 0.02f)
                close()
            }
            drawPath(grin, color = Color(0xFF7F1D1D))
            clipPath(grin) {
                // Upper row of bright teeth
                drawOval(
                    color = Color(0xFFFFFBF5),
                    topLeft = Offset(headCx - headR * 0.30f, mouthY - headR * 0.15f),
                    size = Size(headR * 0.66f, headR * 0.20f)
                )
                // Two subtle heroic Monkey King canine tips at upper mouth corners
                listOf(-0.18f, 0.22f).forEach { offsetX ->
                    val fx = headCx + headR * offsetX
                    val fang = wukongScratchPathB.apply {
                        rewind()
                        moveTo(fx - headR * 0.04f, mouthY - headR * 0.01f)
                        lineTo(fx, mouthY + headR * 0.085f)
                        lineTo(fx + headR * 0.04f, mouthY - headR * 0.02f)
                        close()
                    }
                    drawPath(fang, color = Color(0xFFFFFBF5))
                }
                // Warm rosy lower tongue tint
                drawOval(
                    color = Color(0xFFE11D48).copy(alpha = 0.65f),
                    topLeft = Offset(headCx - headR * 0.12f, mouthY + headR * 0.06f),
                    size = Size(headR * 0.30f, headR * 0.16f)
                )
            }
            drawPath(
                grin,
                color = cache.inkOutline,
                style = Stroke(width = (w * 0.0115f).coerceAtLeast(1.0f), join = StrokeJoin.Round)
            )
        }
        PipMood.OOPS -> {
            drawOval(
                color = Color(0xFF881337),
                topLeft = Offset(headCx - headR * 0.10f, mouthY - headR * 0.05f),
                size = Size(headR * 0.20f, headR * 0.15f)
            )
            drawOval(
                color = cache.inkOutline,
                topLeft = Offset(headCx - headR * 0.10f, mouthY - headR * 0.05f),
                size = Size(headR * 0.20f, headR * 0.15f),
                style = Stroke(width = contourW * 0.85f)
            )
        }
        PipMood.FOCUSED -> {
            drawLine(
                color = cache.inkOutline,
                start = Offset(headCx - headR * 0.22f, mouthY + headR * 0.02f),
                end = Offset(headCx + headR * 0.24f, mouthY - headR * 0.03f),
                strokeWidth = (w * 0.0125f).coerceAtLeast(1.1f),
                cap = StrokeCap.Round
            )
        }
        else -> {
            if (isWarmGrin && exprBlend > 0.38f) {
                // Smooth warm beaming Monkey King smile during idle happy expression
                val openT = ((exprBlend - 0.38f) / 0.62f).coerceIn(0f, 1f)
                val grinDepth = headR * (0.08f + 0.13f * openT)
                val grin = wukongScratchPathC.apply {
                    rewind()
                    moveTo(headCx - headR * 0.27f, mouthY + headR * 0.01f)
                    quadraticTo(headCx + headR * 0.02f, mouthY - headR * 0.03f, headCx + headR * 0.33f, mouthY - headR * 0.09f)
                    quadraticTo(headCx + headR * 0.09f, mouthY + grinDepth, headCx - headR * 0.27f, mouthY + headR * 0.01f)
                    close()
                }
                drawPath(grin, color = Color(0xFF7F1D1D))
                clipPath(grin) {
                    drawOval(
                        color = Color(0xFFFFFBF5),
                        topLeft = Offset(headCx - headR * 0.29f, mouthY - headR * 0.15f),
                        size = Size(headR * 0.64f, headR * 0.19f)
                    )
                    drawOval(
                        color = Color(0xFFE11D48).copy(alpha = 0.62f),
                        topLeft = Offset(headCx - headR * 0.11f, mouthY + headR * 0.04f),
                        size = Size(headR * 0.28f, headR * 0.14f)
                    )
                }
                drawPath(
                    grin,
                    color = cache.inkOutline,
                    style = Stroke(width = (w * 0.012f).coerceAtLeast(1.05f), join = StrokeJoin.Round)
                )
            } else {
                // Signature clever, mischievous Monkey King smirk with tiny playful corner fang glint
                val winkLift = if (isWinking) exprBlend else 0f
                val glanceShift = when {
                    isGlanceRight -> headR * 0.035f * exprBlend
                    isGlanceLeft -> -headR * 0.035f * exprBlend
                    else -> 0f
                }
                val smirk = wukongScratchPathC.apply {
                    rewind()
                    moveTo(headCx - headR * (0.25f + 0.02f * winkLift) + glanceShift, mouthY + headR * (0.02f - 0.015f * winkLift))
                    quadraticTo(
                        headCx + headR * 0.04f + glanceShift, mouthY + headR * (0.08f + 0.02f * winkLift),
                        headCx + headR * (0.32f + 0.035f * winkLift) + glanceShift, mouthY - headR * (0.09f + 0.06f * winkLift)
                    )
                }
                drawPath(
                    smirk,
                    color = cache.inkOutline,
                    style = Stroke(width = (w * 0.013f).coerceAtLeast(1.15f), cap = StrokeCap.Round)
                )
                // Tiny cheeky ivory fang-tip peeking on the right side of his smirk
                val fangTip = wukongScratchPathB.apply {
                    rewind()
                    moveTo(headCx + headR * 0.15f + glanceShift, mouthY + headR * (0.015f - 0.018f * winkLift))
                    lineTo(headCx + headR * 0.195f + glanceShift, mouthY + headR * (0.085f - 0.015f * winkLift))
                    lineTo(headCx + headR * 0.23f + glanceShift, mouthY - headR * (0.015f + 0.022f * winkLift))
                    close()
                }
                drawPath(fangTip, color = Color(0xFFFFFBF5))
                drawPath(fangTip, color = cache.inkOutline, style = Stroke(width = (contourW * 0.62f).coerceAtLeast(0.6f), join = StrokeJoin.Round))
            }
        }
    }
    // Delicate lower-lip shadow crescent beneath the mouth
    val isOpenGrin = mood == PipMood.VICTORY || mood == PipMood.CHEER || mood == PipMood.FEVER || (isWarmGrin && exprBlend > 0.38f)
    val lipShadowY = if (isOpenGrin) {
        mouthY + headR * 0.20f
    } else {
        mouthY + headR * 0.12f
    }
    drawLine(
        color = cache.skinShade.copy(alpha = 0.64f),
        start = Offset(headCx - headR * 0.08f, lipShadowY),
        end = Offset(headCx + headR * 0.09f, lipShadowY - headR * 0.01f),
        strokeWidth = (contourW * 0.75f).coerceAtLeast(0.75f),
        cap = StrokeCap.Round
    )

    // 8. Sculpted Golden-Russet Furred Monkey Eyebrows & Central Widow's-Peak Fur Tuft
    // Subtle central widow's-peak golden fur tuft dipping neatly down between the brows
    val peakTuft = wukongScratchPathB.apply {
        rewind()
        moveTo(headCx - headR * 0.12f, headCy - headR * 0.44f)
        quadraticTo(headCx, headCy - headR * 0.24f, headCx + headR * 0.12f, headCy - headR * 0.44f)
        quadraticTo(headCx, headCy - headR * 0.56f, headCx - headR * 0.12f, headCy - headR * 0.44f)
        close()
    }
    drawPath(peakTuft, color = cache.furMid)

    val browDip = when (mood) {
        PipMood.FOCUSED, PipMood.FEVER -> headR * 0.11f
        PipMood.OOPS -> -headR * 0.09f
        PipMood.CHEER, PipMood.VICTORY -> -headR * 0.03f
        else -> headR * 0.06f
    }
    val blinkBrowRelax = if (isHappyMood || isWinking || isWarmGrin) 0f else effectiveBlink * headR * 0.045f
    listOf(-1f, 1f).forEach { side ->
        val idleArch = if (mood == PipMood.IDLE && side > 0f) -headR * 0.045f else 0f
        val exprBrowShift = when {
            isHappyMood -> -headR * 0.065f
            isWarmGrin -> -headR * 0.075f * exprBlend
            isWinking -> if (side > 0f) headR * 0.042f * exprBlend else -headR * 0.088f * exprBlend
            isGlanceRight -> if (side > 0f) -headR * 0.085f * exprBlend else headR * 0.030f * exprBlend
            isGlanceLeft -> if (side < 0f) -headR * 0.085f * exprBlend else headR * 0.030f * exprBlend
            mood == PipMood.IDLE -> sin(fxPhase * 0.85f) * headR * 0.010f
            else -> 0f
        }
        val bxInner = headCx + side * headR * 0.11f
        val bxMid = headCx + side * headR * 0.41f
        val bxOuter = headCx + side * headR * 0.67f
        val browTopInner = eyeY - headR * 0.29f + browDip + blinkBrowRelax + exprBrowShift * 0.65f
        val browTopMid = eyeY - headR * 0.40f + idleArch - browDip * 0.16f + blinkBrowRelax + exprBrowShift
        val browOuterY = eyeY - headR * 0.42f + idleArch - browDip * 0.28f + blinkBrowRelax + exprBrowShift * 0.85f

        val browPath = wukongScratchPathC.apply {
            rewind()
            moveTo(bxInner, browTopInner)
            quadraticTo(bxMid, browTopMid - headR * 0.04f, bxOuter, browOuterY)
            // Tapered flame-curved Peking Opera warrior brow tip!
            lineTo(bxOuter - side * headR * 0.06f, browOuterY + headR * 0.095f)
            quadraticTo(bxMid, browTopMid + headR * 0.075f, bxInner, browTopInner + headR * 0.088f)
            close()
        }
        drawPath(browPath, color = cache.furDark)
        // Warm golden-amber brow ridge highlight matching his Monkey King fur
        drawLine(
            color = cache.furHighlight.copy(alpha = 0.70f),
            start = Offset(bxInner + side * headR * 0.04f, browTopInner),
            end = Offset(bxMid, browTopMid - headR * 0.015f),
            strokeWidth = (contourW * 0.62f).coerceAtLeast(0.6f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Distinctive, sleek traditional Sun Wukong Golden Circlet (Jingu'er) for Spark Rookie:
 * Slender curved forged-gold band resting over his textured chestnut-russet monkey fur
 * (leaving fluffy fur clearly visible above — never helmet-like!), casting a soft shadow on his
 * brow and meeting at center forehead in iconic twin delicate inward-curling scroll volutes.
 */
internal fun DrawScope.drawSignatureGoldenFillet(
    cx: Float,
    browY: Float,
    headR: Float,
    isBlazing: Boolean,
    enhanced: Boolean,
    fxPhase: Float,
    cache: WukongBrushCache
) {
    val bandW = headR * 1.66f
    val strokeW = (headR * (if (enhanced) 0.088f else 0.068f)).coerceAtLeast(1.4f)

    // Soft ambient shadow cast directly beneath the metallic circlet onto his forehead fur
    val bandShadow = wukongScratchPathC.apply {
        rewind()
        moveTo(cx - bandW * 0.49f, browY + headR * 0.145f)
        quadraticTo(cx, browY - headR * 0.065f, cx + bandW * 0.49f, browY + headR * 0.145f)
    }
    drawPath(
        bandShadow,
        color = Color(0xFF280D04).copy(alpha = 0.42f),
        style = Stroke(width = strokeW * 1.05f, cap = StrokeCap.Round)
    )

    // Slender, gracefully contoured forged-gold headband wrapping snugly around the furred temples
    val band = wukongScratchPathA.apply {
        rewind()
        moveTo(cx - bandW * 0.50f, browY + headR * 0.115f)
        quadraticTo(cx, browY - headR * 0.095f, cx + bandW * 0.50f, browY + headR * 0.115f)
    }
    drawPath(band, color = cache.inkOutline.copy(alpha = 0.82f), style = Stroke(width = strokeW + 1.5f, cap = StrokeCap.Round))
    drawPath(band, brush = cache.goldBrush, style = Stroke(width = strokeW, cap = StrokeCap.Round))

    // Crisp champagne-gold top beveled specular gleam
    val bandHighlight = wukongScratchPathC.apply {
        rewind()
        moveTo(cx - bandW * 0.40f, browY + headR * 0.068f)
        quadraticTo(cx, browY - headR * 0.108f, cx + bandW * 0.40f, browY + headR * 0.068f)
    }
    drawPath(
        bandHighlight,
        color = Color(0xFFFFFCE6).copy(alpha = 0.84f),
        style = Stroke(width = (strokeW * 0.28f).coerceAtLeast(0.6f), cap = StrokeCap.Round)
    )

    // Iconic traditional Sun Wukong twin inward-curling golden scroll-volutes (Jingu'er loops)
    listOf(-1f, 1f).forEach { side ->
        val curl = wukongScratchPathB.apply {
            rewind()
            moveTo(cx + side * headR * 0.25f, browY - headR * 0.01f)
            cubicTo(
                cx + side * headR * 0.22f, browY - headR * 0.23f,
                cx + side * headR * 0.025f, browY - headR * 0.22f,
                cx + side * headR * 0.065f, browY - headR * 0.085f
            )
            quadraticTo(
                cx + side * headR * 0.095f, browY - headR * 0.035f,
                cx + side * headR * 0.135f, browY - headR * 0.085f
            )
        }
        drawPath(curl, color = cache.inkOutline.copy(alpha = 0.80f), style = Stroke(width = strokeW * 0.82f + 1.2f, cap = StrokeCap.Round))
        drawPath(curl, brush = cache.goldBrush, style = Stroke(width = strokeW * 0.78f, cap = StrokeCap.Round))
        drawPath(
            curl,
            color = Color(0xFFFFFCE6).copy(alpha = 0.72f),
            style = Stroke(width = (strokeW * 0.22f).coerceAtLeast(0.5f), cap = StrokeCap.Round)
        )
    }

    if (enhanced) {
        val gemCenter = Offset(cx, browY - headR * 0.08f)
        val glowPulse = 0.84f + 0.16f * sin(fxPhase * 3.6f)
        val flame = wukongScratchPathC.apply {
            rewind()
            moveTo(gemCenter.x, gemCenter.y - headR * 0.28f * glowPulse)
            quadraticTo(gemCenter.x + headR * 0.12f, gemCenter.y - headR * 0.05f, gemCenter.x, gemCenter.y + headR * 0.09f)
            quadraticTo(gemCenter.x - headR * 0.12f, gemCenter.y - headR * 0.05f, gemCenter.x, gemCenter.y - headR * 0.28f * glowPulse)
            close()
        }
        drawPath(flame, color = cache.crimsonBright)
        drawCircle(color = cache.goldBright, radius = headR * 0.055f, center = Offset(gemCenter.x, gemCenter.y - headR * 0.03f))
    } else if (isBlazing) {
        drawStarSpark(Offset(cx, browY - headR * 0.06f), headR * 0.095f, cache.goldBright.copy(alpha = 0.85f))
    }
}

/**
 * Legendary Ruyi Jingu Bang (Compliant Golden-Hooped Rod):
 * Dark lacquered obsidian-iron shaft with crisp metallic edge sheen, leather-and-crimson grip wrap,
 * and sharply defined forged-gold end caps (Jingu) featuring stepped collar rings and delicate
 * engraved groove filigree — clean, tactile, and completely free of obscuring idle glow.
 */
internal fun DrawScope.drawRuyiJinguBang(
    gripCenter: Offset,
    length: Float,
    thickness: Float,
    angleDeg: Float,
    spinning: Boolean,
    fxPhase: Float,
    cache: WukongBrushCache
) {
    val halfLen = length * 0.5f
    if (spinning) {
        drawCircle(
            color = cache.goldRich.copy(alpha = 0.18f),
            radius = halfLen * 0.86f,
            center = gripCenter,
            style = Stroke(width = thickness * 1.7f)
        )
        drawArc(
            color = cache.crimsonBright.copy(alpha = 0.50f),
            startAngle = angleDeg - 65f,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = Offset(gripCenter.x - halfLen * 0.88f, gripCenter.y - halfLen * 0.88f),
            size = Size(halfLen * 1.76f, halfLen * 1.76f),
            style = Stroke(width = thickness * 1.15f, cap = StrokeCap.Round)
        )
        drawArc(
            color = cache.goldBright.copy(alpha = 0.62f),
            startAngle = angleDeg + 115f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = Offset(gripCenter.x - halfLen * 0.88f, gripCenter.y - halfLen * 0.88f),
            size = Size(halfLen * 1.76f, halfLen * 1.76f),
            style = Stroke(width = thickness * 0.85f, cap = StrokeCap.Round)
        )
    }

    rotate(degrees = angleDeg, pivot = gripCenter) {
        val left = gripCenter.x - thickness * 0.5f
        val top = gripCenter.y - halfLen
        val outlineW = (thickness * 0.15f).coerceAtLeast(0.85f)

        // Core dark lacquered obsidian-iron shaft (crisp silhouette with dark outline — NO idle glare!)
        drawRoundRect(
            brush = cache.staffShaftBrush,
            topLeft = Offset(left, top),
            size = Size(thickness, length),
            cornerRadius = CornerRadius(thickness * 0.36f, thickness * 0.36f)
        )
        // Subtle cylindrical iron-lacquer specular rim along the left face of the dark rod
        drawLine(
            color = cache.ironHighlight.copy(alpha = 0.62f),
            start = Offset(gripCenter.x - thickness * 0.24f, top + length * 0.22f),
            end = Offset(gripCenter.x - thickness * 0.24f, top + length * 0.78f),
            strokeWidth = (thickness * 0.14f).coerceAtLeast(0.75f),
            cap = StrokeCap.Round
        )
        drawRoundRect(
            color = cache.inkOutline.copy(alpha = 0.88f),
            topLeft = Offset(left, top),
            size = Size(thickness, length),
            cornerRadius = CornerRadius(thickness * 0.36f, thickness * 0.36f),
            style = Stroke(width = outlineW * 0.85f)
        )

        // Subtle crimson-leather center grip wrap framed by twin thin brass rings
        drawRoundRect(
            color = cache.crimsonDeep,
            topLeft = Offset(left - thickness * 0.06f, gripCenter.y - length * 0.072f),
            size = Size(thickness * 1.12f, length * 0.144f),
            cornerRadius = CornerRadius(thickness * 0.20f, thickness * 0.20f)
        )
        listOf(-0.072f, 0.072f).forEach { gOff ->
            drawRoundRect(
                brush = cache.goldBrush,
                topLeft = Offset(left - thickness * 0.14f, gripCenter.y + length * gOff - thickness * 0.14f),
                size = Size(thickness * 1.28f, thickness * 0.28f),
                cornerRadius = CornerRadius(thickness * 0.14f, thickness * 0.14f)
            )
            drawRoundRect(
                color = cache.inkOutline.copy(alpha = 0.72f),
                topLeft = Offset(left - thickness * 0.14f, gripCenter.y + length * gOff - thickness * 0.14f),
                size = Size(thickness * 1.28f, thickness * 0.28f),
                cornerRadius = CornerRadius(thickness * 0.14f, thickness * 0.14f),
                style = Stroke(width = outlineW * 0.65f)
            )
        }

        // Clearly Defined Stepped Forged-Gold Ends (Jingu) with Subtle Engraved Ring Filigree
        val capH = length * 0.21f
        val capW = thickness * 1.38f
        val capLeft = gripCenter.x - capW * 0.5f
        val collarW = thickness * 1.58f
        val collarLeft = gripCenter.x - collarW * 0.5f
        val collarH = (thickness * 0.42f).coerceAtLeast(2.0f)

        listOf(true, false).forEach { isTop ->
            val capTop = if (isTop) top - thickness * 0.08f else top + length - capH + thickness * 0.08f
            val innerEdgeY = if (isTop) capTop + capH else capTop
            val tipY = if (isTop) capTop else capTop + capH

            // Main sculpted cylindrical forged-gold end cap
            drawRoundRect(
                brush = cache.goldBrush,
                topLeft = Offset(capLeft, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(thickness * 0.34f, thickness * 0.34f)
            )
            // Subtle engraved recessed bronze-crimson Huiwen key-fret band inside each golden end
            val bandY = if (isTop) capTop + capH * 0.36f else capTop + capH * 0.44f
            val bandH = capH * 0.19f
            drawRect(
                color = cache.goldDeep.copy(alpha = 0.85f),
                topLeft = Offset(capLeft + thickness * 0.08f, bandY),
                size = Size(capW - thickness * 0.16f, bandH)
            )
            // Delicate recessed crimson enamel hairline + twin subtle engraved golden ticks
            drawLine(
                color = cache.crimsonDeep.copy(alpha = 0.80f),
                start = Offset(capLeft + thickness * 0.14f, bandY + bandH * 0.5f),
                end = Offset(capLeft + capW - thickness * 0.14f, bandY + bandH * 0.5f),
                strokeWidth = (bandH * 0.34f).coerceAtLeast(0.8f),
                cap = StrokeCap.Round
            )
            listOf(0.28f, 0.50f, 0.72f).forEach { tx ->
                drawLine(
                    color = cache.goldBright.copy(alpha = 0.85f),
                    start = Offset(capLeft + capW * tx, bandY + bandH * 0.22f),
                    end = Offset(capLeft + capW * tx, bandY + bandH * 0.78f),
                    strokeWidth = (thickness * 0.08f).coerceAtLeast(0.6f),
                    cap = StrokeCap.Round
                )
            }
            // Stepped forged-gold lotus collar ring transitioning cleanly onto dark shaft
            drawRoundRect(
                brush = cache.goldBrush,
                topLeft = Offset(collarLeft, innerEdgeY - collarH * 0.5f),
                size = Size(collarW, collarH),
                cornerRadius = CornerRadius(collarH * 0.44f, collarH * 0.44f)
            )
            drawRoundRect(
                color = cache.inkOutline.copy(alpha = 0.80f),
                topLeft = Offset(collarLeft, innerEdgeY - collarH * 0.5f),
                size = Size(collarW, collarH),
                cornerRadius = CornerRadius(collarH * 0.44f, collarH * 0.44f),
                style = Stroke(width = outlineW * 0.85f)
            )
            // Crisp champagne-gold vertical metallic specular highlight along left bevel
            drawLine(
                color = Color(0xFFFFFCE6).copy(alpha = 0.84f),
                start = Offset(gripCenter.x - thickness * 0.26f, capTop + capH * 0.14f),
                end = Offset(gripCenter.x - thickness * 0.26f, capTop + capH * 0.86f),
                strokeWidth = (thickness * 0.18f).coerceAtLeast(0.9f),
                cap = StrokeCap.Round
            )
            // Crisp warm sepia ink silhouette around golden end cap
            drawRoundRect(
                color = cache.inkOutline.copy(alpha = 0.84f),
                topLeft = Offset(capLeft, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(thickness * 0.34f, thickness * 0.34f),
                style = Stroke(width = outlineW)
            )
            // Tiny glint ONLY while actively spinning/blazing (never obscuring the ends in idle!)
            if (spinning) {
                val tipPulse = 0.78f + 0.22f * sin(fxPhase * 4.4f + if (isTop) 0f else 1.8f)
                drawStarSpark(
                    center = Offset(gripCenter.x, tipY),
                    r = thickness * 1.15f * tipPulse,
                    color = Color(0xFFFFFCE6).copy(alpha = 0.88f)
                )
            }
        }
    }
}

/**
 * Wukong Signature Hat #1: Majestic Golden Phoenix-Feather Crown (Fengchi Zijinguan)
 * Sculpted 3-tiered imperial forged-gold coronet with crimson lacquer inlay, faceted ruby crest,
 * engraved cloud arches, and two long, graceful sweeping golden-crimson phoenix feathers (Lingzi)
 * with glowing quill spines and iridescent phoenix eye-spot tips.
 */
internal fun DrawScope.drawPhoenixFeatherCrown(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    w: Float,
    h: Float,
    fxPhase: Float = 0f,
    wukongCache: WukongBrushCache? = null
) {
    val goldBright = wukongCache?.goldBright ?: Color(0xFFFEF08A)
    val goldRich = wukongCache?.goldRich ?: Color(0xFFF59E0B)
    val goldDeep = wukongCache?.goldDeep ?: Color(0xFF92400E)
    val crimson = wukongCache?.crimsonBright ?: Color(0xFFEF4444)
    val crimsonRich = wukongCache?.crimsonRich ?: Color(0xFFDC2626)
    val crimsonDeep = wukongCache?.crimsonDeep ?: Color(0xFF7F1D1D)
    val ink = wukongCache?.inkOutline ?: Color(0xFF241007)
    val plumeBrush = wukongCache?.phoenixPlumeBrush ?: Brush.linearGradient(
        listOf(Color(0xFFFFFBEB), Color(0xFFFACC15), Color(0xFFF97316), crimsonRich, crimsonDeep)
    )
    val crownGoldBrush = wukongCache?.goldBrush ?: Brush.verticalGradient(
        listOf(Color(0xFFFFFBEB), goldBright, goldRich, goldDeep)
    )

    val crownW = bodyW * 0.50f
    val crownH = h * 0.100f
    val baseY = headTop + h * 0.022f
    val sway = sin(fxPhase * 1.85f) * w * 0.018f
    val outlineW = (w * 0.009f).coerceAtLeast(0.85f)

    // 1. Two Long, Elegant Sweeping Phoenix Feathers (Lingzi) curving gracefully in royal S-arcs!
    listOf(-1f, 1f).forEach { side ->
        val rootX = cx + side * crownW * 0.16f
        val rootY = baseY - crownH * 0.62f
        val ctrl1X = cx + side * crownW * 0.72f
        val ctrl1Y = baseY - crownH * 1.64f + sway * 0.25f
        val ctrl2X = cx + side * crownW * 1.48f
        val ctrl2Y = baseY - crownH * 1.44f + sway * 0.55f
        val tipX = cx + side * crownW * 1.86f + sway * 0.75f
        val tipY = baseY - crownH * 0.56f + sway * side * 0.45f

        // Silky calligraphic tapered phoenix feather ribbon
        val featherRibbon = wukongScratchPathA.apply {
            rewind()
            moveTo(rootX, rootY - w * 0.012f)
            cubicTo(ctrl1X, ctrl1Y - w * 0.016f, ctrl2X, ctrl2Y - w * 0.018f, tipX, tipY)
            cubicTo(ctrl2X - side * w * 0.012f, ctrl2Y + w * 0.018f, ctrl1X - side * w * 0.008f, ctrl1Y + w * 0.022f, rootX, rootY + w * 0.011f)
            close()
        }
        drawPath(featherRibbon, brush = plumeBrush)
        drawPath(featherRibbon, color = ink.copy(alpha = 0.52f), style = Stroke(width = outlineW * 0.75f, join = StrokeJoin.Round))

        // Luminous champagne-gold central quill vein running gracefully down the feather spine
        val quillSpine = wukongScratchPathB.apply {
            rewind()
            moveTo(rootX, rootY)
            cubicTo(ctrl1X, ctrl1Y, ctrl2X, ctrl2Y, tipX, tipY)
        }
        drawPath(
            quillSpine,
            color = Color(0xFFFFFBEB).copy(alpha = 0.90f),
            style = Stroke(width = (w * 0.0075f).coerceAtLeast(0.75f), cap = StrokeCap.Round)
        )

        // Delicate traditional pheasant-phoenix barring marks along the sweeping curve
        for (k in 1..3) {
            val t = k * 0.22f
            val mt = 1f - t
            val bx = mt * mt * mt * rootX + 3f * mt * mt * t * ctrl1X + 3f * mt * t * t * ctrl2X + t * t * t * tipX
            val by = mt * mt * mt * rootY + 3f * mt * mt * t * ctrl1Y + 3f * mt * t * t * ctrl2Y + t * t * t * tipY
            drawOval(
                color = crimsonDeep.copy(alpha = 0.68f),
                topLeft = Offset(bx - w * 0.011f, by - w * 0.006f),
                size = Size(w * 0.022f, w * 0.012f)
            )
        }

        // Elegant golden-crimson phoenix eye-spot plume medallion near each feather tip!
        val eyeT = 0.86f
        val mt = 1f - eyeT
        val ex = mt * mt * mt * rootX + 3f * mt * mt * eyeT * ctrl1X + 3f * mt * eyeT * eyeT * ctrl2X + eyeT * eyeT * eyeT * tipX
        val ey = mt * mt * mt * rootY + 3f * mt * mt * eyeT * ctrl1Y + 3f * mt * eyeT * eyeT * ctrl2Y + eyeT * eyeT * eyeT * tipY
        drawCircle(color = goldBright, radius = w * 0.017f, center = Offset(ex, ey))
        drawCircle(color = crimson, radius = w * 0.010f, center = Offset(ex, ey))
        drawCircle(color = Color.White, radius = w * 0.0045f, center = Offset(ex - w * 0.003f, ey - w * 0.003f))
    }

    // 2. Majestic 3-Tiered Sculpted Imperial Golden Coronet (Fengchi Zijinguan)
    // Back crimson imperial lacquer core nestled inside the golden arches
    val lacquerCore = wukongScratchPathA.apply {
        rewind()
        moveTo(cx - crownW * 0.44f, baseY - crownH * 0.08f)
        lineTo(cx - crownW * 0.48f, baseY - crownH * 0.62f)
        quadraticTo(cx - crownW * 0.24f, baseY - crownH * 0.80f, cx, baseY - crownH * 0.96f)
        quadraticTo(cx + crownW * 0.24f, baseY - crownH * 0.80f, cx + crownW * 0.48f, baseY - crownH * 0.62f)
        lineTo(cx + crownW * 0.44f, baseY - crownH * 0.08f)
        close()
    }
    drawPath(lacquerCore, brush = Brush.verticalGradient(listOf(crimson, crimsonRich, crimsonDeep)))

    // Sculpted scalloped forged-gold imperial crown arches & central flame peak
    val goldCoronet = wukongScratchPathB.apply {
        rewind()
        moveTo(cx - crownW * 0.50f, baseY)
        lineTo(cx - crownW * 0.60f, baseY - crownH * 0.66f)
        quadraticTo(cx - crownW * 0.36f, baseY - crownH * 0.72f, cx - crownW * 0.26f, baseY - crownH * 0.48f)
        quadraticTo(cx - crownW * 0.14f, baseY - crownH * 0.96f, cx, baseY - crownH * 1.12f)
        quadraticTo(cx + crownW * 0.14f, baseY - crownH * 0.96f, cx + crownW * 0.26f, baseY - crownH * 0.48f)
        quadraticTo(cx + crownW * 0.36f, baseY - crownH * 0.72f, cx + crownW * 0.60f, baseY - crownH * 0.66f)
        lineTo(cx + crownW * 0.50f, baseY)
        close()
    }
    drawPath(
        goldCoronet,
        brush = crownGoldBrush,
        style = Stroke(width = (w * 0.020f).coerceAtLeast(1.6f), join = StrokeJoin.Round, cap = StrokeCap.Round)
    )
    drawPath(
        goldCoronet,
        color = ink.copy(alpha = 0.72f),
        style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round)
    )

    // Raised forged-gold imperial headband rim with champagne-gold specular highlight
    drawRoundRect(
        brush = crownGoldBrush,
        topLeft = Offset(cx - crownW * 0.54f, baseY - crownH * 0.24f),
        size = Size(crownW * 1.08f, crownH * 0.26f),
        cornerRadius = CornerRadius(crownH * 0.12f, crownH * 0.12f)
    )
    drawLine(
        color = Color(0xFFFFFBEB).copy(alpha = 0.85f),
        start = Offset(cx - crownW * 0.46f, baseY - crownH * 0.18f),
        end = Offset(cx + crownW * 0.46f, baseY - crownH * 0.18f),
        strokeWidth = (crownH * 0.06f).coerceAtLeast(0.8f),
        cap = StrokeCap.Round
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.72f),
        topLeft = Offset(cx - crownW * 0.54f, baseY - crownH * 0.24f),
        size = Size(crownW * 1.08f, crownH * 0.26f),
        cornerRadius = CornerRadius(crownH * 0.12f, crownH * 0.12f),
        style = Stroke(width = outlineW * 0.85f)
    )

    // Faceted imperial crimson-ruby centerpiece jewel with golden prongs & crisp glint
    val rubyCenter = Offset(cx, baseY - crownH * 0.48f)
    val rubyPath = wukongScratchPathC.apply {
        rewind()
        moveTo(rubyCenter.x, rubyCenter.y - w * 0.026f)
        lineTo(rubyCenter.x + w * 0.018f, rubyCenter.y)
        lineTo(rubyCenter.x, rubyCenter.y + w * 0.024f)
        lineTo(rubyCenter.x - w * 0.018f, rubyCenter.y)
        close()
    }
    drawPath(rubyPath, color = crimson)
    drawPath(rubyPath, color = goldBright, style = Stroke(width = (w * 0.007f).coerceAtLeast(0.7f), join = StrokeJoin.Round))
    drawCircle(color = Color.White, radius = w * 0.0055f, center = Offset(rubyCenter.x - w * 0.005f, rubyCenter.y - w * 0.006f))
    // Golden pearl finial atop the central crown peak
    drawCircle(brush = crownGoldBrush, radius = w * 0.012f, center = Offset(cx, baseY - crownH * 1.12f))
    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = w * 0.0045f, center = Offset(cx - w * 0.003f, baseY - crownH * 1.14f))
}

/**
 * Wukong Exclusive Hat #2: Radiant Engraved Golden Fillet (Jingu'er) with blazing brow crest.
 */
internal fun DrawScope.drawGoldenFilletHat(
    cx: Float,
    headTop: Float,
    bodyW: Float,
    fxPhase: Float = 0f,
    wukongCache: WukongBrushCache? = null
) {
    val cache = wukongCache ?: WukongBrushCache(
        MascotCoatColors(Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFFDC2626))
    )
    drawSignatureGoldenFillet(
        cx = cx,
        browY = headTop + bodyW * 0.22f,
        headR = bodyW * 0.48f,
        isBlazing = true,
        enhanced = true,
        fxPhase = fxPhase,
        cache = cache
    )
}

/**
 * Exclusive Aura FX #1: Somersault Cloud (Jindouyun) — billowing golden cloud-scroll orbit
 * and swift wind-sparks circling behind and in front of the mascot.
 */
internal fun DrawScope.drawJindouyunFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float
) {
    drawCircle(
        color = Color(0xFFF59E0B).copy(alpha = 0.14f),
        radius = w * 0.44f,
        center = Offset(cx, cy)
    )
    for (i in 0 until 2) {
        val r = w * (0.38f + i * 0.065f)
        val startDeg = Math.toDegrees(phase.toDouble()).toFloat() * (if (i == 0) 1f else -0.7f) + i * 140f
        drawArc(
            color = (if (i == 0) Color(0xFFFDE68A) else Color(0xFFF59E0B)).copy(alpha = 0.42f),
            startAngle = startDeg,
            sweepAngle = 128f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r * 0.78f),
            size = Size(r * 2f, r * 1.56f),
            style = Stroke(width = (w * 0.020f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
        )
    }
    for (i in 0 until 3) {
        val a = phase + i * (2f * PI.toFloat() / 3f)
        val ox = cx + cos(a) * w * 0.41f
        val oy = cy + sin(a) * h * 0.30f
        drawWukongCloudScroll(
            center = Offset(ox, oy),
            size = w * 0.110f,
            color = Color(0xFFFDE68A).copy(alpha = 0.65f),
            flipped = i % 2 == 1
        )
    }
}

internal fun DrawScope.drawJindouyunFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    val s1 = 0.65f + 0.35f * sin(phase * 1.6f)
    val s2 = 0.65f + 0.35f * cos(phase * 1.6f)
    drawStarSpark(Offset(w * 0.14f, h * 0.26f), w * 0.048f * s1, Color(0xFFFEF08A))
    drawStarSpark(Offset(w * 0.86f, h * 0.24f), w * 0.044f * s2, Color(0xFFF59E0B))
    drawWukongCloudScroll(
        center = Offset(w * 0.16f, h * (0.74f - sin(phase) * 0.035f)),
        size = w * 0.100f,
        color = Color(0xFFFFFBEB).copy(alpha = 0.80f),
        flipped = true
    )
    drawWukongCloudScroll(
        center = Offset(w * 0.85f, h * (0.68f + cos(phase) * 0.035f)),
        size = w * 0.092f,
        color = Color(0xFFFDE68A).copy(alpha = 0.78f),
        flipped = false
    )
}

/**
 * Exclusive Aura FX #2: Ruyi Staff Aura — rotating Great Sage golden seal mandala
 * and blazing crimson-gold staff energy arcs.
 */
internal fun DrawScope.drawRuyiOrbitFxBehind(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float
) {
    drawCircle(
        color = Color(0xFFDC2626).copy(alpha = 0.14f),
        radius = w * 0.45f,
        center = Offset(cx, cy)
    )
    drawWukongSealMandala(
        center = Offset(cx, cy),
        radius = w * 0.41f,
        phase = phase * 0.55f,
        goldColor = Color(0xFFF59E0B).copy(alpha = 0.48f),
        crimsonColor = Color(0xFFEF4444).copy(alpha = 0.40f),
        strokeWidth = (w * 0.015f).coerceAtLeast(1.1f)
    )
}

internal fun DrawScope.drawRuyiOrbitFxFront(
    w: Float,
    h: Float,
    phase: Float
) {
    val cx = w * 0.5f
    val cy = h * 0.52f
    for (i in 0 until 2) {
        val a = phase * 1.4f + i * PI.toFloat()
        val ox = cx + cos(a) * w * 0.42f
        val oy = cy + sin(a) * h * 0.22f
        if (sin(a) >= -0.15f) {
            drawCircle(Color(0xFFEF4444).copy(alpha = 0.85f), w * 0.032f, Offset(ox, oy))
            drawStarSpark(Offset(ox, oy), w * 0.052f, Color(0xFFFEF08A))
        }
    }
}

/**
 * Reusable auspicious Chinese cloud-scroll motif (xiangyun) used on Wukong's Somersault Cloud,
 * Havoc in Heaven UI backdrop, and unlock celebration reveal.
 */
internal fun DrawScope.drawWukongCloudScroll(
    center: Offset,
    size: Float,
    color: Color,
    flipped: Boolean = false
) {
    val dir = if (flipped) -1f else 1f
    val strokeW = (size * 0.13f).coerceAtLeast(1.2f)
    val path = wukongScratchPathC.apply {
        rewind()
        moveTo(center.x - dir * size * 0.58f, center.y + size * 0.16f)
        cubicTo(
            center.x - dir * size * 0.25f, center.y + size * 0.16f,
            center.x - dir * size * 0.18f, center.y - size * 0.28f,
            center.x + dir * size * 0.10f, center.y - size * 0.24f
        )
        cubicTo(
            center.x + dir * size * 0.38f, center.y - size * 0.20f,
            center.x + dir * size * 0.42f, center.y + size * 0.12f,
            center.x + dir * size * 0.18f, center.y + size * 0.16f
        )
        cubicTo(
            center.x + dir * size * 0.02f, center.y + size * 0.18f,
            center.x + dir * size * 0.04f, center.y - size * 0.02f,
            center.x + dir * size * 0.16f, center.y - size * 0.02f
        )
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Reusable Great Sage geometric seal mandala (double octagon + golden lotus spokes),
 * used in Ruyi Staff Aura, Havoc in Heaven UI theme backdrop, and unlock reveal.
 */
internal fun DrawScope.drawWukongSealMandala(
    center: Offset,
    radius: Float,
    phase: Float,
    goldColor: Color,
    crimsonColor: Color,
    strokeWidth: Float = 1.6f
) {
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(color = goldColor, radius = radius, center = center, style = stroke)
    drawCircle(color = crimsonColor, radius = radius * 0.84f, center = center, style = Stroke(width = strokeWidth * 0.8f))

    val rotDeg = Math.toDegrees(phase.toDouble()).toFloat()
    rotate(degrees = rotDeg, pivot = center) {
        val oct = wukongScratchPathA.apply {
            rewind()
            for (i in 0 until 8) {
                val a = (i / 8.0) * 2.0 * PI
                val x = center.x + (cos(a) * radius * 0.84f).toFloat()
                val y = center.y + (sin(a) * radius * 0.84f).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(oct, color = goldColor, style = stroke)

        val star = wukongScratchPathB.apply {
            rewind()
            for (i in 0 until 8) {
                val a = (i / 8.0) * 2.0 * PI + PI / 8.0
                val r = if (i % 2 == 0) radius * 0.72f else radius * 0.42f
                val x = center.x + (cos(a) * r).toFloat()
                val y = center.y + (sin(a) * r).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(star, color = crimsonColor, style = stroke)
    }
}

/**
 * Reusable 5-petal immortal Peach Blossom (for Flower-Fruit Peak UI & Peach Garden trick).
 */
internal fun DrawScope.drawPeachBlossom(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    petalColor: Color,
    centerColor: Color,
    alpha: Float = 1f
) {
    rotate(degrees = rotationDeg, pivot = center) {
        for (i in 0 until 5) {
            val a = (i / 5.0) * 2.0 * PI
            val px = center.x + (cos(a) * radius * 0.56f).toFloat()
            val py = center.y + (sin(a) * radius * 0.56f).toFloat()
            drawCircle(
                color = petalColor.copy(alpha = alpha),
                radius = radius * 0.44f,
                center = Offset(px, py)
            )
        }
        drawCircle(
            color = centerColor.copy(alpha = alpha),
            radius = radius * 0.26f,
            center = center
        )
    }
}
