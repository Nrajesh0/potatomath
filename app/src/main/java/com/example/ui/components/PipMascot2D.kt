package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

enum class PipMood {
    IDLE,
    CHEER,
    FOCUSED,
    FEVER,
    OOPS,
    VICTORY
}

data class MascotCoatColors(
    val body: Color,
    val shade: Color,
    val belly: Color,
    val accent: Color
)

fun mascotCoatFor(mascotId: String, colorId: String): MascotCoatColors {
    return when (colorId) {
        // Pip exclusive coats
        "color_pip_sky" -> MascotCoatColors(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFFFDA4AF))
        "color_pip_peach" -> MascotCoatColors(Color(0xFFFB923C), Color(0xFFEA580C), Color(0xFFFFEDD5), Color(0xFFFCA5A5))
        "color_pip_lilac" -> MascotCoatColors(Color(0xFFA78BFA), Color(0xFF7C3AED), Color(0xFFF3E8FF), Color(0xFFF9A8D4))
        "color_pip_gold" -> MascotCoatColors(Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFFFDA4AF))

        // Mochi exclusive coats
        "color_mochi_matcha" -> MascotCoatColors(Color(0xFF86EFAC), Color(0xFF22C55E), Color(0xFFF7FEE7), Color(0xFFF472B6))
        "color_mochi_berry" -> MascotCoatColors(Color(0xFFFB7185), Color(0xFFE11D48), Color(0xFFFFF1F2), Color(0xFFFDE047))
        "color_mochi_lavender" -> MascotCoatColors(Color(0xFFD8B4FE), Color(0xFF9333EA), Color(0xFFFAF5FF), Color(0xFFF9A8D4))
        "color_mochi_caramel" -> MascotCoatColors(Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFFFFBEB), Color(0xFFFDA4AF))

        // Kibo exclusive coats
        "color_kibo_amber" -> MascotCoatColors(Color(0xFFF97316), Color(0xFFC2410C), Color(0xFFFFF7ED), Color(0xFFFDE047))
        "color_kibo_frost" -> MascotCoatColors(Color(0xFFBAE6FD), Color(0xFF38BDF8), Color(0xFFF8FAFC), Color(0xFF818CF8))
        "color_kibo_plum" -> MascotCoatColors(Color(0xFF9333EA), Color(0xFF581C87), Color(0xFFF3E8FF), Color(0xFFFBBF24))
        "color_kibo_obsidian" -> MascotCoatColors(Color(0xFF334155), Color(0xFF0F172A), Color(0xFFE2E8F0), Color(0xFF38BDF8))

        // Lumi (mascot_astro) exclusive coats
        "color_lumi_mint" -> MascotCoatColors(Color(0xFF5EEAD4), Color(0xFF0D9488), Color(0xFFF0FDFA), Color(0xFFFB7185))
        "color_lumi_peach" -> MascotCoatColors(Color(0xFFFDBA74), Color(0xFFEA580C), Color(0xFFFFF7ED), Color(0xFF22D3EE))
        "color_lumi_galaxy" -> MascotCoatColors(Color(0xFF8B5CF6), Color(0xFF4C1D95), Color(0xFFEDE9FE), Color(0xFF38BDF8))
        "color_lumi_gold" -> MascotCoatColors(Color(0xFFFCD34D), Color(0xFFD97706), Color(0xFFFFFBEB), Color(0xFFF472B6))

        // Byte (mascot_bloop) exclusive coats
        "color_byte_lime" -> MascotCoatColors(Color(0xFF84CC16), Color(0xFF3F6212), Color(0xFFECFCCB), Color(0xFF22D3EE))
        "color_byte_plasma" -> MascotCoatColors(Color(0xFFEC4899), Color(0xFF9D174D), Color(0xFFFCE7F3), Color(0xFF38BDF8))
        "color_byte_solar" -> MascotCoatColors(Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFF22D3EE))
        "color_byte_stealth" -> MascotCoatColors(Color(0xFF334155), Color(0xFF0F172A), Color(0xFFCBD5E1), Color(0xFF38BDF8))

        // Limited Mascot exclusive coats (1 High-Coin + 2 Gem-Exclusive each)
        "color_aurora_emerald" -> MascotCoatColors(Color(0xFF10B981), Color(0xFF065F46), Color(0xFFD1FAE5), Color(0xFFA78BFA))
        "color_midnight_glacier" -> MascotCoatColors(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFFE0F2FE), Color(0xFF67E8F9))
        "color_frost_rose_crystal" -> MascotCoatColors(Color(0xFFF472B6), Color(0xFF9D174D), Color(0xFFFDF2F8), Color(0xFFBAE6FD))
        "color_sundrop_silk" -> MascotCoatColors(Color(0xFFBE185D), Color(0xFF831843), Color(0xFFFEF3C7), Color(0xFFFBBF24))
        "color_twilight_lagoon" -> MascotCoatColors(Color(0xFF3730A3), Color(0xFF1E1B4B), Color(0xFFE9D5FF), Color(0xFFFDE047))
        "color_aurelia_celestial_gold" -> MascotCoatColors(Color(0xFFF59E0B), Color(0xFF92400E), Color(0xFFFFFBEB), Color(0xFFFB7185))
        "color_midnight_waltz" -> MascotCoatColors(Color(0xFF1D4ED8), Color(0xFF0F172A), Color(0xFFDBEAFE), Color(0xFFFCD34D))
        "color_pink_blossom_gown" -> MascotCoatColors(Color(0xFFF472B6), Color(0xFFBE185D), Color(0xFFFDF2F8), Color(0xFFFDE68A))
        "color_ella_diamond_gala" -> MascotCoatColors(Color(0xFFBAE6FD), Color(0xFF0369A1), Color(0xFFF8FAFC), Color(0xFFFDE68A))
        "color_sage_armor" -> MascotCoatColors(Color(0xFFD97706), Color(0xFF78350F), Color(0xFFFEF08A), Color(0xFFDC2626))
        "color_jade_pilgrim" -> MascotCoatColors(Color(0xFF0F766E), Color(0xFF115E59), Color(0xFF99F6E4), Color(0xFFF59E0B))
        "color_wukong_celestial_ember" -> MascotCoatColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFFFEF2F2), Color(0xFFFBBF24))
        else -> when (mascotId) {
            "mascot_mochi" -> MascotCoatColors(Color(0xFFFCE7F3), Color(0xFFF9A8D4), Color(0xFFFFFFFF), Color(0xFFF472B6))
            "mascot_kibo" -> MascotCoatColors(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFF0F9FF), Color(0xFFFBBF24))
            // Byte: 8-Bit Arcade Cyan + Neon Lime
            "mascot_bloop" -> MascotCoatColors(Color(0xFF06B6D4), Color(0xFF0E7490), Color(0xFFECFEFF), Color(0xFFA3E635))
            // Lumi: Pastel Sakura Pink Axolotl + Electric Magenta Gills + Cyan Bioluminescence
            "mascot_astro" -> MascotCoatColors(Color(0xFFFFA6C9), Color(0xFFEC4899), Color(0xFFFFF0F6), Color(0xFF22D3EE))
            // Freya: Aurora Glacial Teal + Deep Sea-Ice Gown + Lavender Northern-Lights Sheen
            "mascot_frost_queen" -> MascotCoatColors(Color(0xFF14B8A6), Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFFA78BFA))
            // Aurelia: Sunset Rose-Coral Solstice Gown + Warm Ivory Inset + Lantern Gold Filigree
            "mascot_aurelia" -> MascotCoatColors(Color(0xFFE11D48), Color(0xFF9F1239), Color(0xFFFFF1F2), Color(0xFFFBBF24))
            // Ella: Celestial Periwinkle-Indigo Ballroom Gown + Moonlight Pearl + Champagne Gold Accent
            "mascot_cinderella" -> MascotCoatColors(Color(0xFF818CF8), Color(0xFF3730A3), Color(0xFFEEF2FF), Color(0xFFFDE68A))
            // Wukong: Brushed Forged-Gold Plates + Champagne Specular + Deep Imperial Crimson Silk
            "mascot_wukong" -> MascotCoatColors(Color(0xFFEAB308), Color(0xFF9A5B0A), Color(0xFFFFF4C4), Color(0xFFB91C1C))
            else -> MascotCoatColors(Color(0xFF2ED48F), Color(0xFF15A96C), Color(0xFFECFDF5), Color(0xFFFDA4AF))
        }
    }
}

/**
 * Animated 2D mascot canvas supporting all mascots, moods, hats, coats, and FX layers.
 */
@Composable
fun MascotAvatar2D(
    mascotId: String = "mascot_pip",
    mood: PipMood = PipMood.IDLE,
    hatId: String = "hat_none",
    colorId: String = "color_default",
    fxId: String = "fx_none",
    size: Dp = 88.dp,
    reactionNonce: Int = 0,
    trickNonce: Int = 0,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val coat = remember(mascotId, colorId) { mascotCoatFor(mascotId, colorId) }
    val needsFrostCache = mascotId == "mascot_frost_queen" ||
        hatId == "hat_frost_tiara" ||
        fxId == "fx_frost_blizzard" ||
        fxId == "fx_borealis_flurry" ||
        fxId == "fx_glacier_palace" ||
        fxId == "fx_glacier_prisms"
    val frostCache = remember(needsFrostCache, coat) {
        if (needsFrostCache) FrostBrushCache(coat) else null
    }
    val needsCinderellaCache = mascotId == "mascot_cinderella" ||
        hatId == "hat_glass_tiara" ||
        hatId == "hat_bibbidi_fascinator" ||
        fxId == "fx_fairy_godmother" ||
        fxId == "fx_midnight_chime" ||
        fxId == "theme_midnight_ball" ||
        fxId == "theme_glass_slipper"
    val cinderellaCache = remember(needsCinderellaCache, coat) {
        if (needsCinderellaCache) CinderellaBrushCache(coat) else null
    }
    val needsWukongCache = mascotId == "mascot_wukong" ||
        hatId == "hat_phoenix_crown" ||
        hatId == "hat_sage_headband" ||
        fxId == "fx_jindouyun_cloud" ||
        fxId == "fx_ruyi_orbit" ||
        fxId == "theme_wukong_heaven" ||
        fxId == "theme_wukong_huaguoshan"
    val wukongCache = remember(needsWukongCache, coat) {
        if (needsWukongCache) WukongBrushCache(coat) else null
    }
    val isLifecycleStarted = if (animated) rememberIsLifecycleStarted() else false
    val shouldAnimate = animated && isLifecycleStarted

    val breathPeriod = when (mood) {
        PipMood.FEVER, PipMood.VICTORY -> 680
        PipMood.CHEER -> 840
        else -> when (mascotId) {
            "mascot_pip" -> 1100
            "mascot_mochi" -> 1850
            "mascot_kibo" -> 2100
            "mascot_astro" -> 1500
            "mascot_frost_queen" -> 1720
            "mascot_cinderella" -> 1780
            "mascot_aurelia" -> 1920
            "mascot_wukong" -> 1420
            else -> 1650
        }
    }

    val needsContinuousFxPhase = fxId != "fx_none" ||
        mood == PipMood.FEVER ||
        mood == PipMood.VICTORY ||
        mood == PipMood.CHEER ||
        mascotId == "mascot_astro" ||
        mascotId == "mascot_bloop" ||
        mascotId == "mascot_frost_queen" ||
        mascotId == "mascot_cinderella" ||
        mascotId == "mascot_aurelia" ||
        mascotId == "mascot_wukong"

    val breathState: State<Float>
    val fxPhaseState: State<Float>
    if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "mascot_life")
        breathState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(breathPeriod, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mascot_breath"
        )
        fxPhaseState = if (needsContinuousFxPhase) {
            infinite.animateFloat(
                initialValue = 0f,
                targetValue = (2 * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(2600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "mascot_fx"
            )
        } else {
            remember(breathState) {
                androidx.compose.runtime.derivedStateOf { breathState.value * PI.toFloat() }
            }
        }
    } else {
        breathState = remember { mutableFloatStateOf(0.25f) }
        fxPhaseState = remember { mutableFloatStateOf(0.6f) }
    }

    var isBlinking by remember(mascotId) { mutableStateOf(false) }
    val blinkAnim = remember(mascotId) { Animatable(0f) }
    var wukongIdleExpr by remember(mascotId) { mutableStateOf(0) }
    val wukongExprBlend = remember(mascotId) { Animatable(0f) }
    val rig = remember { MascotMotionRig() }
    var trickMoodOverride by remember(mascotId) { mutableStateOf<PipMood?>(null) }
    var activeTrickIndex by remember(mascotId) { mutableStateOf(-1) }
    var isTrickActive by remember(mascotId) { mutableStateOf(false) }
    val baselineTrickNonce = remember(mascotId) { trickNonce }

    val activeMood = trickMoodOverride ?: mood

    // Reset pose & mood cleanly whenever switching mascots
    LaunchedEffect(mascotId) {
        trickMoodOverride = null
        isTrickActive = false
        activeTrickIndex = -1
        isBlinking = false
        wukongIdleExpr = 0
        blinkAnim.snapTo(0f)
        wukongExprBlend.snapTo(0f)
        rig.snapToNeutral()
    }

    // Natural blinking that NEVER gets stuck closed if mood changes mid-blink
    LaunchedEffect(activeMood, mascotId, shouldAnimate) {
        isBlinking = false
        blinkAnim.snapTo(0f)
        val allowBlink = activeMood == PipMood.IDLE ||
            activeMood == PipMood.FOCUSED ||
            (mascotId == "mascot_wukong" && activeMood == PipMood.FEVER)
        if (!shouldAnimate || !allowBlink) return@LaunchedEffect
        val blinkIntervalMs = when (mascotId) {
            "mascot_kibo" -> 3900L
            "mascot_bloop" -> 2700L
            "mascot_wukong" -> 2250L
            else -> 3100L
        }
        val wukongCadenceMs = longArrayOf(950L, 2250L, 1900L, 2650L, 2100L)
        var cycle = 0
        try {
            while (true) {
                val waitMs = if (mascotId == "mascot_wukong") {
                    wukongCadenceMs[cycle % wukongCadenceMs.size]
                } else {
                    blinkIntervalMs
                }
                delay(waitMs)
                if (mascotId == "mascot_wukong") {
                    // Skip overlapping blink if Wukong is mid-wink or smiling crescent eyes
                    if (wukongIdleExpr != 1 && wukongIdleExpr != 3) {
                        blinkAnim.animateTo(1f, tween(80, easing = FastOutSlowInEasing))
                        isBlinking = true
                        delay(110L)
                        isBlinking = false
                        blinkAnim.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
                        // Playful natural double-blink every 3rd cycle
                        if (cycle % 3 == 2 && wukongIdleExpr != 1 && wukongIdleExpr != 3) {
                            delay(135L)
                            blinkAnim.animateTo(1f, tween(68, easing = FastOutSlowInEasing))
                            isBlinking = true
                            delay(85L)
                            isBlinking = false
                            blinkAnim.animateTo(0f, tween(95, easing = FastOutSlowInEasing))
                        }
                    }
                    cycle++
                } else {
                    isBlinking = true
                    blinkAnim.snapTo(1f)
                    delay(125L)
                    isBlinking = false
                    blinkAnim.snapTo(0f)
                }
            }
        } finally {
            isBlinking = false
            blinkAnim.snapTo(0f)
        }
    }

    // Lively Monkey King idle facial micro-expressions (cheeky wink, curious glances, warm happy grin)
    LaunchedEffect(activeMood, mascotId, shouldAnimate) {
        wukongIdleExpr = 0
        wukongExprBlend.snapTo(0f)
        if (!shouldAnimate || mascotId != "mascot_wukong" || activeMood != PipMood.IDLE) {
            return@LaunchedEffect
        }
        val exprSequence = intArrayOf(1, 2, 3, 4)
        var step = 0
        try {
            delay(1750L)
            while (true) {
                val nextExpr = exprSequence[step % exprSequence.size]
                wukongIdleExpr = nextExpr
                wukongExprBlend.animateTo(1f, tween(210, easing = FastOutSlowInEasing))
                delay(if (nextExpr == 1 || nextExpr == 3) 1350L else 1450L)
                wukongExprBlend.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                wukongIdleExpr = 0
                step++
                delay(1850L)
            }
        } finally {
            wukongIdleExpr = 0
            wukongExprBlend.snapTo(0f)
        }
    }

    // Gameplay reaction bounces (skipped while a tap trick is running)
    LaunchedEffect(reactionNonce, mood, animated) {
        if (!animated || isTrickActive) return@LaunchedEffect
        when (mood) {
            PipMood.CHEER, PipMood.VICTORY, PipMood.FEVER -> {
                rig.jumpAnim.snapTo(0f)
                rig.jumpAnim.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow))
            }
            PipMood.OOPS -> {
                rig.tiltAnim.snapTo(0f)
                for (deg in listOf(-9f, 9f, -5f, 4f, 0f)) {
                    rig.tiltAnim.animateTo(deg, tween(52))
                }
            }
            else -> {
                rig.jumpAnim.animateTo(0f, tween(180))
                rig.tiltAnim.animateTo(0f, tween(180))
            }
        }
    }

    // Tap trick animations (4 for base mascots, 8 for seasonal mascots)
    LaunchedEffect(trickNonce, mascotId) {
        if (trickNonce <= baselineTrickNonce) return@LaunchedEffect
        val isEightTrickMascot = mascotId == "mascot_frost_queen" ||
            mascotId == "mascot_cinderella" ||
            mascotId == "mascot_aurelia" ||
            mascotId == "mascot_wukong"
        val trickCount = if (isEightTrickMascot) 8 else 4
        val nextTrickIndex = Math.floorMod(trickNonce - 1, trickCount)
        activeTrickIndex = nextTrickIndex
        isTrickActive = true
        try {
            playMascotSignatureTrick(
                mascotId = mascotId,
                trickIndex = nextTrickIndex,
                rig = rig,
                onMoodChange = { trickMoodOverride = it }
            )
        } finally {
            trickMoodOverride = null
            isTrickActive = false
        }
    }

    val isPrincessMascot = mascotId == "mascot_frost_queen" ||
        mascotId == "mascot_cinderella" ||
        mascotId == "mascot_aurelia" ||
        mascotId == "mascot_wukong"
    val effectiveHat = when {
        activeMood == PipMood.VICTORY && hatId == "hat_none" -> when (mascotId) {
            "mascot_frost_queen" -> "hat_frost_tiara"
            "mascot_cinderella" -> "hat_glass_tiara"
            "mascot_aurelia" -> "hat_sun_diadem"
            "mascot_wukong" -> "hat_phoenix_crown"
            else -> "hat_crown"
        }
        activeMood == PipMood.FOCUSED && hatId == "hat_none" -> if (isPrincessMascot) "hat_none" else "hat_visor"
        else -> hatId
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Animated mascot $mascotId" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val breath = breathState.value
        val fxPhase = fxPhaseState.value
        val jumpVal = rig.jumpAnim.value
        val shiftX = rig.shiftXAnim.value
        val tiltDeg = rig.tiltAnim.value
        val scaleX = rig.scaleXAnim.value
        val scaleY = rig.scaleYAnim.value
        val extraPose = rig.extraPoseAnim.value
        val isTrickExcited = isTrickActive || rig.burstProgress.value < 0.98f

        // Background FX (Aurora / Orbit back layer)
        drawMascotFxBehind(fxId, cx + shiftX * w, h * 0.54f, w, h, fxPhase, frostCache = frostCache, cinderellaCache = cinderellaCache)

        // Dispatch by mascot art style & unique motion signature!
        when (mascotId) {
            "mascot_frost_queen" -> {
                drawFrostQueenMascot(
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    breath = breath,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    w = w,
                    h = h,
                    frostCache = frostCache
                )
            }
            "mascot_cinderella" -> {
                drawCinderellaMascot(
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    breath = breath,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    w = w,
                    h = h,
                    cinderellaCache = cinderellaCache
                )
            }
            "mascot_aurelia" -> {
                drawSunLanternMascot(
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    breath = breath,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    activeTrickIndex = if (isTrickActive) activeTrickIndex else -1,
                    burstProgress = rig.burstProgress.value,
                    w = w,
                    h = h
                )
            }
            "mascot_wukong" -> {
                drawWukongMascot(
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    breath = breath,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    activeTrickIndex = if (isTrickActive) activeTrickIndex else -1,
                    burstProgress = rig.burstProgress.value,
                    w = w,
                    h = h,
                    wukongCache = wukongCache,
                    blinkProgress = blinkAnim.value,
                    idleExpression = wukongIdleExpr,
                    idleExpressionBlend = wukongExprBlend.value
                )
            }
            "mascot_bloop" -> {
                drawBytePixelBot(
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    w = w,
                    h = h
                )
            }
            "mascot_astro" -> {
                drawLumiStarlightAxolotl(
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    breath = breath,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    w = w,
                    h = h
                )
            }
            "mascot_kibo" -> {
                drawKiboScholarOwl(
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    breath = breath,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    w = w,
                    h = h
                )
            }
            else -> {
                drawVectorMascotTrio(
                    mascotId = mascotId,
                    coat = coat,
                    mood = activeMood,
                    effectiveHat = effectiveHat,
                    isBlinking = isBlinking,
                    breath = breath,
                    fxPhase = fxPhase,
                    jumpVal = jumpVal,
                    shiftX = shiftX,
                    tiltDeg = tiltDeg,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    extraPose = extraPose,
                    isTrickExcited = isTrickExcited,
                    w = w,
                    h = h
                )
            }
        }

        // Foreground Live Animated FX & Mood Sparkles
        drawMascotFxFront(fxId, activeMood, cx + shiftX * w, h * 0.52f, w, h, fxPhase)

        // Per-mascot tap trick bursts
        if (activeTrickIndex >= 0) {
            drawMascotTrickBurst(
                mascotId = mascotId,
                trickIndex = activeTrickIndex,
                bp = rig.burstProgress.value,
                w = w,
                h = h
            )
        }
    }
}

/**
 * 1. VECTOR TRIO: Pip (kinetic fox), Mochi (dreamy bunny)
 */
private fun DrawScope.drawVectorMascotTrio(
    mascotId: String,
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
    h: Float
) {
    val idleDriftX = if (mascotId == "mascot_mochi") cos(fxPhase * 0.5f) * w * 0.022f else 0f
    val cx = w * 0.5f + idleDriftX + shiftX * w
    val idleBob = when (mascotId) {
        "mascot_mochi" -> -sin(fxPhase) * h * 0.034f
        else -> -sin(breath * PI).toFloat() * h * 0.024f
    }
    val idleTilt = when (mascotId) {
        "mascot_mochi" -> cos(fxPhase) * 3.2f
        else -> sin(fxPhase * 1.4f) * 2.2f
    }
    val jumpLift = jumpVal * h * 0.095f
    val dy = idleBob - jumpLift
    val squashFactor = if (mascotId == "mascot_mochi") 0.042f else 0.030f
    val squashX = (1f + (breath - 0.5f) * squashFactor - jumpVal * 0.042f) * scaleX
    val squashY = (1f - (breath - 0.5f) * squashFactor + jumpVal * 0.052f) * scaleY

    val shadowScale = (1f - jumpVal * 0.22f - (-idleBob / h).coerceAtLeast(0f) * 1.4f).coerceIn(0.45f, 1f)
    drawOval(
        color = Color(0xFF0F172A).copy(alpha = 0.11f),
        topLeft = Offset(cx - w * 0.26f * shadowScale, h * 0.87f),
        size = Size(w * 0.52f * shadowScale, h * 0.085f * shadowScale)
    )

    rotate(degrees = tiltDeg + idleTilt, pivot = Offset(cx, h * 0.58f)) {
        val bodyW = w * 0.60f * squashX
        val bodyH = h * 0.52f * squashY
        val bodyLeft = cx - bodyW * 0.5f
        val bodyTop = h * 0.35f + dy

        // Tail / Ears behind body (species-specific secondary motion!)
        when (mascotId) {
            "mascot_pip" -> {
                // Turbo fox tail-whirl & electric twin ear-flare during Pip's tricks
                val tailFreq = 2.4f + extraPose * 4.8f
                val tailAmp = 14f + extraPose * 20f
                val tailWag = sin(fxPhase * tailFreq) * tailAmp
                rotate(degrees = 18f + tailWag, pivot = Offset(bodyLeft + bodyW * 0.82f, bodyTop + bodyH * 0.74f)) {
                    val tail = mascotScratchPathA.apply {
                        rewind()
                        moveTo(bodyLeft + bodyW * 0.78f, bodyTop + bodyH * 0.75f)
                        quadraticTo(
                            bodyLeft + bodyW * 1.24f, bodyTop + bodyH * 0.38f,
                            bodyLeft + bodyW * 1.16f, bodyTop + bodyH * 0.14f
                        )
                        quadraticTo(
                            bodyLeft + bodyW * 0.92f, bodyTop + bodyH * 0.32f,
                            bodyLeft + bodyW * 0.78f, bodyTop + bodyH * 0.58f
                        )
                        close()
                    }
                    drawPath(tail, coat.shade)
                    drawCircle(coat.belly, w * 0.055f, Offset(bodyLeft + bodyW * 1.13f, bodyTop + bodyH * 0.20f))
                }
                val earTwitch = (sin(fxPhase * 2.5f).coerceAtLeast(0.75f) - 0.75f) * 32f
                val earFlare = extraPose * 14f
                rotate(degrees = -earFlare, pivot = Offset(cx - bodyW * 0.28f, bodyTop + bodyH * 0.12f)) {
                    drawPointedEar(
                        Offset(cx - bodyW * 0.34f, bodyTop - h * 0.13f),
                        Offset(cx - bodyW * 0.46f, bodyTop + bodyH * 0.22f),
                        Offset(cx - bodyW * 0.11f, bodyTop + bodyH * 0.08f),
                        coat.body, coat.accent
                    )
                }
                rotate(degrees = earTwitch + earFlare, pivot = Offset(cx + bodyW * 0.28f, bodyTop + bodyH * 0.12f)) {
                    drawPointedEar(
                        Offset(cx + bodyW * 0.34f, bodyTop - h * 0.13f),
                        Offset(cx + bodyW * 0.11f, bodyTop + bodyH * 0.08f),
                        Offset(cx + bodyW * 0.46f, bodyTop + bodyH * 0.22f),
                        coat.body, coat.accent
                    )
                }
            }
            "mascot_mochi" -> {
                // Floppy bunny ears with rose rim so edges stay distinct on pastel backgrounds
                val earCopter = sin(fxPhase * 8.0f) * 34f * extraPose
                val earL = sin(fxPhase) * 8f + earCopter
                val earR = sin(fxPhase + 0.85f) * 8f + earCopter
                val earStrokeW = (w * 0.022f).coerceAtLeast(1.4f)
                val earOutlineCol = Color(0xFFDB2777).copy(alpha = 0.72f)

                rotate(-12f - earL, pivot = Offset(cx - bodyW * 0.22f, bodyTop + h * 0.04f)) {
                    // Outer rose shade ear rim
                    drawRoundRect(
                        color = coat.shade,
                        topLeft = Offset(cx - bodyW * 0.355f, bodyTop - h * 0.28f),
                        size = Size(w * 0.165f, h * 0.355f),
                        cornerRadius = CornerRadius(w * 0.088f, w * 0.088f)
                    )
                    // Main plush ear fill
                    drawRoundRect(
                        color = coat.body,
                        topLeft = Offset(cx - bodyW * 0.34f, bodyTop - h * 0.268f),
                        size = Size(w * 0.142f, h * 0.335f),
                        cornerRadius = CornerRadius(w * 0.078f, w * 0.078f)
                    )
                    // Crisp contour stroke so ear edges pop against light/pink cards
                    drawRoundRect(
                        color = earOutlineCol,
                        topLeft = Offset(cx - bodyW * 0.34f, bodyTop - h * 0.268f),
                        size = Size(w * 0.142f, h * 0.335f),
                        cornerRadius = CornerRadius(w * 0.078f, w * 0.078f),
                        style = Stroke(width = earStrokeW)
                    )
                    // Inner sakura pink ear hollow
                    drawRoundRect(
                        color = coat.accent.copy(alpha = 0.58f),
                        topLeft = Offset(cx - bodyW * 0.305f, bodyTop - h * 0.215f),
                        size = Size(w * 0.074f, h * 0.235f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                }
                rotate(14f + earR, pivot = Offset(cx + bodyW * 0.22f, bodyTop + h * 0.04f)) {
                    // Outer rose shade ear rim
                    drawRoundRect(
                        color = coat.shade,
                        topLeft = Offset(cx + bodyW * 0.19f, bodyTop - h * 0.28f),
                        size = Size(w * 0.165f, h * 0.355f),
                        cornerRadius = CornerRadius(w * 0.088f, w * 0.088f)
                    )
                    // Main plush ear fill
                    drawRoundRect(
                        color = coat.body,
                        topLeft = Offset(cx + bodyW * 0.198f, bodyTop - h * 0.268f),
                        size = Size(w * 0.142f, h * 0.335f),
                        cornerRadius = CornerRadius(w * 0.078f, w * 0.078f)
                    )
                    // Crisp contour stroke
                    drawRoundRect(
                        color = earOutlineCol,
                        topLeft = Offset(cx + bodyW * 0.198f, bodyTop - h * 0.268f),
                        size = Size(w * 0.142f, h * 0.335f),
                        cornerRadius = CornerRadius(w * 0.078f, w * 0.078f),
                        style = Stroke(width = earStrokeW)
                    )
                    // Inner sakura pink ear hollow
                    drawRoundRect(
                        color = coat.accent.copy(alpha = 0.58f),
                        topLeft = Offset(cx + bodyW * 0.232f, bodyTop - h * 0.215f),
                        size = Size(w * 0.074f, h * 0.235f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                }
            }
            else -> {
                drawPointedEar(
                    Offset(cx - bodyW * 0.38f, bodyTop - h * 0.09f),
                    Offset(cx - bodyW * 0.46f, bodyTop + bodyH * 0.16f),
                    Offset(cx - bodyW * 0.14f, bodyTop + bodyH * 0.05f),
                    coat.shade, coat.body
                )
                drawPointedEar(
                    Offset(cx + bodyW * 0.38f, bodyTop - h * 0.09f),
                    Offset(cx + bodyW * 0.14f, bodyTop + bodyH * 0.05f),
                    Offset(cx + bodyW * 0.46f, bodyTop + bodyH * 0.16f),
                    coat.shade, coat.body
                )
            }
        }

        // Compact, snugly tucked rounded paws pivoted symmetrically at the shoulders
        val pawColor = coat.shade
        val excitedArms = mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER || isTrickExcited
        val pawSwing = if (excitedArms) 112f else (22f + breath * 5f)
        val pawW = w * 0.090f
        val pawH = h * 0.096f
        val shoulderY = bodyTop + bodyH * 0.56f
        val leftShoulderX = bodyLeft + w * 0.012f
        val rightShoulderX = bodyLeft + bodyW - w * 0.012f

        rotate(degrees = pawSwing, pivot = Offset(leftShoulderX, shoulderY)) {
            drawRoundRect(
                color = pawColor,
                topLeft = Offset(leftShoulderX - pawW * 0.5f, shoulderY - pawH * 0.22f),
                size = Size(pawW, pawH),
                cornerRadius = CornerRadius(pawW * 0.5f, pawW * 0.5f)
            )
        }
        rotate(degrees = -pawSwing, pivot = Offset(rightShoulderX, shoulderY)) {
            drawRoundRect(
                color = pawColor,
                topLeft = Offset(rightShoulderX - pawW * 0.5f, shoulderY - pawH * 0.22f),
                size = Size(pawW, pawH),
                cornerRadius = CornerRadius(pawW * 0.5f, pawW * 0.5f)
            )
        }

        // Feet
        val footColor = coat.shade
        val footY = bodyTop + bodyH - h * 0.05f
        drawOval(footColor, Offset(cx - bodyW * 0.27f, footY), Size(bodyW * 0.20f, h * 0.09f))
        drawOval(footColor, Offset(cx + bodyW * 0.07f, footY), Size(bodyW * 0.20f, h * 0.09f))

        // Main body
        drawRoundRect(
            color = coat.shade,
            topLeft = Offset(bodyLeft, bodyTop + h * 0.025f),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyW * 0.47f, bodyH * 0.47f)
        )
        drawRoundRect(
            color = coat.body,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH * 0.96f),
            cornerRadius = CornerRadius(bodyW * 0.47f, bodyH * 0.47f)
        )
        if (mascotId == "mascot_mochi") {
            drawRoundRect(
                color = Color(0xFFDB2777).copy(alpha = 0.65f),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH * 0.96f),
                cornerRadius = CornerRadius(bodyW * 0.47f, bodyH * 0.47f),
                style = Stroke(width = (w * 0.022f).coerceAtLeast(1.4f))
            )
        }

        // Belly patch
        drawOval(
            color = coat.belly.copy(alpha = 0.92f),
            topLeft = Offset(cx - bodyW * 0.30f, bodyTop + bodyH * 0.48f),
            size = Size(bodyW * 0.60f, bodyH * 0.42f)
        )

        // Subtle forehead sheen
        drawOval(
            color = Color.White.copy(alpha = 0.24f),
            topLeft = Offset(cx - bodyW * 0.22f, bodyTop + bodyH * 0.07f),
            size = Size(bodyW * 0.44f, bodyH * 0.14f)
        )

        // Face features
        val eyeY = bodyTop + bodyH * 0.38f
        val eyeX = bodyW * 0.22f
        val leftEye = Offset(cx - eyeX, eyeY)
        val rightEye = Offset(cx + eyeX, eyeY)
        val inkColor = Color(0xFF181E2C)

        // Rosy cheeks (puffier & warmer when happy!)
        val isHappyMood = mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER
        val cheekColor = if (isHappyMood) Color(0xFFFB7185).copy(alpha = 0.62f) else coat.accent.copy(alpha = 0.42f)
        val cheekW = if (isHappyMood) w * 0.122f else w * 0.105f
        val cheekH = if (isHappyMood) h * 0.068f else h * 0.058f
        val cheekY = if (isHappyMood) eyeY + h * 0.032f else eyeY + h * 0.040f
        drawOval(
            color = cheekColor,
            topLeft = Offset(cx - bodyW * 0.42f, cheekY),
            size = Size(cheekW, cheekH)
        )
        drawOval(
            color = cheekColor,
            topLeft = Offset(cx + bodyW * 0.42f - cheekW, cheekY),
            size = Size(cheekW, cheekH)
        )

        // Eyes
        when {
            mood == PipMood.CHEER || mood == PipMood.VICTORY -> {
                drawHappyArcEye(leftEye, w * 0.072f, inkColor)
                drawHappyArcEye(rightEye, w * 0.072f, inkColor)
            }
            isBlinking -> {
                drawLine(inkColor, Offset(leftEye.x - w * 0.05f, eyeY), Offset(leftEye.x + w * 0.05f, eyeY), w * 0.026f, StrokeCap.Round)
                drawLine(inkColor, Offset(rightEye.x - w * 0.05f, eyeY), Offset(rightEye.x + w * 0.05f, eyeY), w * 0.026f, StrokeCap.Round)
            }
            mood == PipMood.OOPS -> {
                val r = w * 0.036f
                drawLine(inkColor, Offset(leftEye.x - r, eyeY - r), Offset(leftEye.x + r, eyeY + r), w * 0.026f, StrokeCap.Round)
                drawLine(inkColor, Offset(leftEye.x + r, eyeY - r), Offset(leftEye.x - r, eyeY + r), w * 0.026f, StrokeCap.Round)
                drawLine(inkColor, Offset(rightEye.x - r, eyeY - r), Offset(rightEye.x + r, eyeY + r), w * 0.026f, StrokeCap.Round)
                drawLine(inkColor, Offset(rightEye.x + r, eyeY - r), Offset(rightEye.x - r, eyeY + r), w * 0.026f, StrokeCap.Round)
            }
            else -> {
                val eyeR = w * 0.056f
                drawCircle(inkColor, eyeR, leftEye)
                drawCircle(inkColor, eyeR, rightEye)
                if (mood == PipMood.FEVER) {
                    drawStarSpark(leftEye, eyeR * 0.78f, Color(0xFFFDE047))
                    drawStarSpark(rightEye, eyeR * 0.78f, Color(0xFFFDE047))
                    // Subtle joyful lower-cheek smile curve so starry eyes look thrilled, not staring
                    drawOval(coat.body, Offset(leftEye.x - eyeR * 1.05f, leftEye.y + eyeR * 0.52f), Size(eyeR * 2.1f, eyeR * 0.85f))
                    drawOval(coat.body, Offset(rightEye.x - eyeR * 1.05f, rightEye.y + eyeR * 0.52f), Size(eyeR * 2.1f, eyeR * 0.85f))
                } else {
                    drawCircle(Color.White, eyeR * 0.36f, Offset(leftEye.x - eyeR * 0.25f, leftEye.y - eyeR * 0.25f))
                    drawCircle(Color.White, eyeR * 0.36f, Offset(rightEye.x - eyeR * 0.25f, rightEye.y - eyeR * 0.25f))
                    drawCircle(Color.White.copy(alpha = 0.7f), eyeR * 0.16f, Offset(leftEye.x + eyeR * 0.22f, leftEye.y + eyeR * 0.22f))
                    drawCircle(Color.White.copy(alpha = 0.7f), eyeR * 0.16f, Offset(rightEye.x + eyeR * 0.22f, rightEye.y + eyeR * 0.22f))
                }
            }
        }

        // Cute nose & expressive mouth
        val noseY = eyeY + h * 0.048f
        if (mascotId == "mascot_mochi") {
            drawOval(Color(0xFFEC4899), Offset(cx - w * 0.022f, noseY - h * 0.012f), Size(w * 0.044f, h * 0.028f))
        } else {
            val nose = mascotScratchPathA.apply {
                rewind()
                moveTo(cx - w * 0.024f, noseY - h * 0.010f)
                lineTo(cx + w * 0.024f, noseY - h * 0.010f)
                lineTo(cx, noseY + h * 0.016f)
                close()
            }
            drawPath(nose, inkColor)
        }

        val mouthY = noseY + h * 0.026f
        when (mood) {
            PipMood.CHEER, PipMood.VICTORY, PipMood.FEVER -> {
                drawBigHappySmile(
                    center = Offset(cx, mouthY),
                    width = w * 0.165f,
                    height = h * 0.088f,
                    inkColor = inkColor
                )
            }
            PipMood.OOPS -> {
                drawCircle(inkColor, w * 0.028f, Offset(cx, mouthY + h * 0.014f), style = Stroke((w * 0.020f).coerceAtLeast(1.3f)))
            }
            else -> {
                val wSmile = mascotScratchPathA.apply {
                    rewind()
                    moveTo(cx - w * 0.060f, mouthY - h * 0.004f)
                    quadraticTo(cx - w * 0.030f, mouthY + h * 0.030f, cx, mouthY + h * 0.004f)
                    quadraticTo(cx + w * 0.030f, mouthY + h * 0.030f, cx + w * 0.060f, mouthY - h * 0.004f)
                }
                drawPath(wSmile, inkColor, style = Stroke((w * 0.022f).coerceAtLeast(1.3f), cap = StrokeCap.Round))
            }
        }

        drawMascotHat(effectiveHat, mascotId, cx, bodyTop, bodyW, eyeY, w, h)
    }
}

/** Backwards-compatible wrapper for Pip */
@Composable
fun PipMascot2D(
    mood: PipMood = PipMood.IDLE,
    hatId: String = "hat_none",
    colorId: String = "color_default",
    mascotId: String = "mascot_pip",
    fxId: String = "fx_none",
    size: Dp = 88.dp,
    reactionNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    MascotAvatar2D(
        mascotId = mascotId,
        mood = mood,
        hatId = hatId,
        colorId = colorId,
        fxId = fxId,
        size = size,
        reactionNonce = reactionNonce,
        modifier = modifier
    )
}

