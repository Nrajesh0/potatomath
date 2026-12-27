package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NunitoFontFamily
import com.example.viewmodel.UnlockCelebrationEvent
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen celebratory reveal overlay.
 * - Each mascot unlocks with its own backdrop reveal animation.
 * - Non-mascot unlocks (cosmetics, chests, coin drops, titles) use a subtle spotlight.
 */
@Composable
fun UnlockCelebrationOverlay(
    event: UnlockCelebrationEvent?,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = event != null,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(180))
    ) {
        val current = event ?: return@AnimatedVisibility
        BackHandler {
            SoundEffectEngine.playTap()
            onDismiss()
        }
        val accent = Color(current.accentHex)
        val brightAccent = Color(
            red = (accent.red * 0.55f + 0.45f).coerceIn(0f, 1f),
            green = (accent.green * 0.55f + 0.45f).coerceIn(0f, 1f),
            blue = (accent.blue * 0.55f + 0.45f).coerceIn(0f, 1f),
            alpha = 1f
        )
        val haptic = LocalHapticFeedback.current

        val popScale = remember(current.id) { Animatable(0.32f) }
        val shockwave = remember(current.id) { Animatable(0f) }
        val entranceAlpha = remember(current.id) { Animatable(0f) }
        var tapTrickNonce by remember(current.id) { mutableIntStateOf(1) }

        LaunchedEffect(current.id) {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            entranceAlpha.animateTo(1f, tween(260))
        }

        LaunchedEffect(current.id) {
            when {
                current.isMascot && current.mascotId == "mascot_bloop" -> {
                    // Byte 8-bit stepped pop!
                    for (step in listOf(0.45f, 0.72f, 1.08f, 1.0f)) {
                        popScale.snapTo(step)
                        delay(55)
                    }
                }
                current.isMascot && current.mascotId == "mascot_astro" -> {
                    // Lumi buoyant bioluminescent rise & gill flourish
                    popScale.snapTo(0.35f)
                    popScale.animateTo(1.10f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
                    popScale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow))
                }
                current.isMascot && current.mascotId == "mascot_frost_queen" -> {
                    // Freya regal glacial crystallization entrance
                    popScale.snapTo(0.28f)
                    popScale.animateTo(1.12f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow))
                    popScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                }
                current.isMascot && current.mascotId == "mascot_cinderella" -> {
                    // Ella midnight waltz entrance
                    popScale.snapTo(0.28f)
                    popScale.animateTo(1.13f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow))
                    popScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                }
                current.isMascot && current.mascotId == "mascot_aurelia" -> {
                    // Aurelia dreamy sunlit lantern rise entrance
                    popScale.snapTo(0.30f)
                    popScale.animateTo(1.11f, spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessLow))
                    popScale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                }
                current.isMascot && current.mascotId == "mascot_wukong" -> {
                    // Sun Wukong Somersault Cloud heroic vault entrance
                    popScale.snapTo(0.26f)
                    popScale.animateTo(1.15f, spring(dampingRatio = 0.44f, stiffness = Spring.StiffnessMedium))
                    popScale.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow))
                }
                else -> {
                    popScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }

        LaunchedEffect(current.id) {
            shockwave.snapTo(0f)
            shockwave.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
            if (current.highlightBadges.isNotEmpty()) {
                delay(400L)
                tapTrickNonce++
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                shockwave.snapTo(0f)
                shockwave.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
            }
        }

        val overlayStarted = rememberIsLifecycleStarted()
        val loopAngleState: State<Float>
        val pulseState: State<Float>
        if (overlayStarted) {
            val inf = rememberInfiniteTransition(label = "unlock_motion")
            loopAngleState = inf.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart),
                label = "loop_angle"
            )
            pulseState = inf.animateFloat(
                initialValue = 0.92f,
                targetValue = 1.08f,
                animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "unlock_pulse"
            )
        } else {
            loopAngleState = remember { mutableFloatStateOf(0f) }
            pulseState = remember { mutableFloatStateOf(1f) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEB050B18))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("unlock_celebration_overlay"),
            contentAlignment = Alignment.Center
        ) {
            // 1. Backdrop animation (mascot-specific reveal or showcase spotlight)
            val silkPath = remember { Path() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.41f
                val wave = shockwave.value
                val loopAngle = loopAngleState.value
                val pulse = pulseState.value

                if (current.isMascot) {
                    when (current.mascotId) {
                        "mascot_pip" -> drawRookVoltDashReveal(cx, cy, accent, brightAccent, wave, loopAngle, pulse)
                        "mascot_mochi" -> drawMochiSakuraBloomReveal(cx, cy, accent, brightAccent, wave, loopAngle, pulse)
                        "mascot_kibo" -> drawKiboBlueprintReveal(cx, cy, accent, brightAccent, wave, loopAngle, pulse)
                        "mascot_bloop" -> drawByteCrtMatrixReveal(cx, cy, accent, brightAccent, wave, loopAngle, pulse)
                        "mascot_astro" -> drawLumiBioluminescentLagoonReveal(cx, cy, accent, brightAccent, wave, loopAngle, pulse)
                        "mascot_frost_queen" -> drawFrostQueenAuroraReveal(cx, cy, wave, loopAngle, pulse)
                        "mascot_cinderella" -> drawCinderellaBallroomReveal(cx, cy, wave, loopAngle, pulse)
                        "mascot_aurelia" ->
                            drawSunLanternFestivalReveal(cx, cy, wave, loopAngle, pulse)
                        "mascot_dev_rune" -> drawRuneReveal(loopAngle)
                        "mascot_dev_rei" -> drawReiOrbit(loopAngle)
                        "mascot_dev_vespa" -> drawCircuitLights(loopAngle / 360f, true)
                        "mascot_rio" -> drawRioLights(loopAngle / 360f, true)
                        "mascot_akari" -> drawFestival(loopAngle / 360f, night = true)
                        "mascot_wukong" ->
                            drawWukongHavocReveal(cx, cy, wave, loopAngle, pulse, silkPath)
                        else -> drawStudioShowcaseReveal(cx, cy, accent, brightAccent, wave, pulse)
                    }
                } else {
                    drawStudioShowcaseReveal(cx, cy, accent, brightAccent, wave, pulse)
                }
            }

            // 2. Hero Reveal Stage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        val s = popScale.value
                        scaleX = s
                        scaleY = s
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = current.rarityLabel,
                    color = brightAccent,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                )

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .size(188.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            tapTrickNonce++
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            SoundEffectEngine.playMascotJoy(tapTrickNonce, current.mascotId)
                        }
                        .testTag("unlock_mascot_stage"),
                    contentAlignment = Alignment.Center
                ) {
                    MascotAvatar2D(
                        mascotId = current.mascotId,
                        mood = PipMood.VICTORY,
                        hatId = current.hatId,
                        colorId = current.colorId,
                        fxId = current.fxId,
                        size = 168.dp,
                        reactionNonce = tapTrickNonce,
                        trickNonce = tapTrickNonce
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = current.title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = com.example.ui.theme.BricolageFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.25).sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = current.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC8D6EE),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                val detailLine = current.perkLabel?.takeIf { it.isNotBlank() } ?: current.customNote?.takeIf { it.isNotBlank() }
                if (detailLine != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = brightAccent,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(26.dp))

                ChunkyButton(
                    text = current.ctaLabel,
                    containerColor = accent,
                    lipColor = Color(
                        red = (accent.red * 0.65f).coerceIn(0f, 1f),
                        green = (accent.green * 0.65f).coerceIn(0f, 1f),
                        blue = (accent.blue * 0.65f).coerceIn(0f, 1f)
                    ),
                    contentColor = Color.White,
                    height = 54.dp,
                    testTag = "unlock_celebration_dismiss",
                    onClick = {
                        SoundEffectEngine.playTap()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 3. Confetti only for celebratory non-Byte unlocks (Byte renders its own retro pixel cascade!)
            if (!(current.isMascot && current.mascotId == "mascot_bloop")) {
                ConfettiBurstOverlay(triggerKey = current.id.hashCode() + tapTrickNonce)
            }
        }
    }
}

private val studioRevealScratchPath = Path()

/**
 * Vertical spotlight cone and expanding diamond reticle for non-mascot items.
 */
private fun DrawScope.drawStudioShowcaseReveal(
    cx: Float,
    cy: Float,
    accent: Color,
    brightAccent: Color,
    wave: Float,
    pulse: Float
) {
    // Soft vertical studio spotlight cone
    val cone = studioRevealScratchPath.apply {
        reset()
        moveTo(cx - 56.dp.toPx(), 0f)
        lineTo(cx + 56.dp.toPx(), 0f)
        lineTo(cx + 210.dp.toPx(), cy + 140.dp.toPx())
        lineTo(cx - 210.dp.toPx(), cy + 140.dp.toPx())
        close()
    }
    drawPath(
        path = cone,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                accent.copy(alpha = 0.14f),
                accent.copy(alpha = 0.04f),
                Color.Transparent
            ),
            startY = 0f,
            endY = cy + 160.dp.toPx()
        )
    )

    // Soft radial aura behind item
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
            center = Offset(cx, cy),
            radius = 175.dp.toPx() * pulse
        ),
        radius = 175.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // Sleek expanding diamond glass reticle
    if (wave < 0.98f) {
        val r = 46.dp.toPx() + 185.dp.toPx() * wave
        val diamond = studioRevealScratchPath.apply {
            reset()
            moveTo(cx, cy - r)
            lineTo(cx + r, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r, cy)
            close()
        }
        drawPath(
            path = diamond,
            color = brightAccent.copy(alpha = (1f - wave) * 0.65f),
            style = Stroke(width = (3.5.dp.toPx() * (1f - wave)).coerceAtLeast(1f))
        )
    }
}

/** 1. Rook: Volt Dash Ignition — kinetic speed streaks + lightning flashes */
private fun DrawScope.drawRookVoltDashReveal(
    cx: Float,
    cy: Float,
    accent: Color,
    brightAccent: Color,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.34f), Color.Transparent),
            center = Offset(cx, cy),
            radius = 210.dp.toPx() * pulse
        ),
        radius = 210.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // Diagonal kinetic speed lines
    for (i in 0 until 10) {
        val offsetY = cy + (i - 5) * 34.dp.toPx()
        val shift = ((loopAngle * 2.2f + i * 70f) % 420f) - 210f
        val xStart = cx - 190.dp.toPx() + shift.dp.toPx() * 0.45f
        val lineLen = (55 + (i % 3) * 35).dp.toPx()
        drawLine(
            color = if (i % 2 == 0) Color(0xFFFACC15).copy(alpha = 0.35f) else brightAccent.copy(alpha = 0.28f),
            start = Offset(xStart, offsetY + 24.dp.toPx()),
            end = Offset(xStart + lineLen, offsetY - 12.dp.toPx()),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    if (wave < 0.98f) {
        val r = 48.dp.toPx() + 240.dp.toPx() * wave
        drawCircle(
            color = Color(0xFFFDE047).copy(alpha = (1f - wave) * 0.8f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = (6.dp.toPx() * (1f - wave)).coerceAtLeast(1f))
        )
    }
}

/** 2. Mochi: Sakura Cloud Bloom — soft floating pastel rings & drifting petals */
private fun DrawScope.drawMochiSakuraBloomReveal(
    cx: Float,
    cy: Float,
    accent: Color,
    brightAccent: Color,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF472B6).copy(alpha = 0.36f), Color.Transparent),
            center = Offset(cx, cy),
            radius = 230.dp.toPx() * pulse
        ),
        radius = 230.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // Soft double pastel blossom rings
    listOf(112.dp.toPx(), 150.dp.toPx()).forEachIndexed { idx, baseR ->
        drawCircle(
            color = (if (idx == 0) brightAccent else Color(0xFFFCE7F3)).copy(alpha = 0.25f),
            radius = baseR * pulse,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
    }

    // Floating pastel blossom petals drifting smoothly
    for (i in 0 until 12) {
        val a = Math.toRadians(loopAngle * 0.8 + i * 30.0)
        val dist = (92.dp.toPx() + (i % 3) * 32.dp.toPx()) * (0.94f + 0.08f * pulse)
        val px = cx + (cos(a) * dist).toFloat()
        val py = cy + (sin(a) * dist).toFloat()
        rotate(degrees = loopAngle + i * 25f, pivot = Offset(px, py)) {
            drawOval(
                color = if (i % 2 == 0) Color(0xFFF9A8D4).copy(alpha = 0.72f) else Color(0xFFFDE68A).copy(alpha = 0.65f),
                topLeft = Offset(px - 6.dp.toPx(), py - 3.5.dp.toPx()),
                size = Size(12.dp.toPx(), 7.dp.toPx())
            )
        }
    }

    if (wave < 0.98f) {
        drawCircle(
            color = Color(0xFFFCE7F3).copy(alpha = (1f - wave) * 0.65f),
            radius = 52.dp.toPx() + 210.dp.toPx() * wave,
            center = Offset(cx, cy),
            style = Stroke(width = (5.dp.toPx() * (1f - wave)).coerceAtLeast(1f))
        )
    }
}

/** 3. Kibo: Nocturne Blueprint Lock — rotating precision compass/protractor rings & golden ticks */
private fun DrawScope.drawKiboBlueprintReveal(
    cx: Float,
    cy: Float,
    accent: Color,
    brightAccent: Color,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF0284C7).copy(alpha = 0.34f), Color.Transparent),
            center = Offset(cx, cy),
            radius = 225.dp.toPx()
        ),
        radius = 225.dp.toPx(),
        center = Offset(cx, cy)
    )

    rotate(degrees = loopAngle * 0.5f, pivot = Offset(cx, cy)) {
        val outerR = 148.dp.toPx()
        drawCircle(
            color = brightAccent.copy(alpha = 0.42f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6.dp.toPx())
        )
        // Protractor degree ticks
        for (i in 0 until 24) {
            val a = Math.toRadians(i * 15.0)
            val tickLen = if (i % 3 == 0) 12.dp.toPx() else 6.dp.toPx()
            val p1 = Offset(cx + (cos(a) * (outerR - tickLen)).toFloat(), cy + (sin(a) * (outerR - tickLen)).toFloat())
            val p2 = Offset(cx + (cos(a) * outerR).toFloat(), cy + (sin(a) * outerR).toFloat())
            drawLine(
                color = if (i % 6 == 0) Color(0xFFFBBF24).copy(alpha = 0.85f) else brightAccent.copy(alpha = 0.45f),
                start = p1,
                end = p2,
                strokeWidth = if (i % 6 == 0) 2.2.dp.toPx() else 1.2.dp.toPx()
            )
        }
    }

    rotate(degrees = -loopAngle * 0.7f, pivot = Offset(cx, cy)) {
        drawCircle(
            color = Color(0xFFFBBF24).copy(alpha = 0.38f),
            radius = 104.dp.toPx() * pulse,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )
    }

    if (wave < 0.98f) {
        drawCircle(
            color = brightAccent.copy(alpha = (1f - wave) * 0.75f),
            radius = 48.dp.toPx() + 215.dp.toPx() * wave,
            center = Offset(cx, cy),
            style = Stroke(width = (4.dp.toPx() * (1f - wave)).coerceAtLeast(1f))
        )
    }
}

/** 5. Byte: 8-Bit CRT scanline & pixel matrix boot — crisp pixels + scan beam */
private fun DrawScope.drawByteCrtMatrixReveal(
    cx: Float,
    cy: Float,
    accent: Color,
    brightAccent: Color,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    // CRT phosphor backdrop glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF06B6D4).copy(alpha = 0.32f), Color.Transparent),
            center = Offset(cx, cy),
            radius = 230.dp.toPx()
        ),
        radius = 230.dp.toPx(),
        center = Offset(cx, cy)
    )

    // Subtle CRT horizontal scanlines
    val lineGap = 14.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawLine(
            color = Color(0xFF22D3EE).copy(alpha = 0.06f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx()
        )
        y += lineGap
    }

    // Sweeping vertical CRT refresh beam
    val sweepY = ((loopAngle / 360f) * size.height)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xFFA3E635).copy(alpha = 0.14f), Color.Transparent),
            startY = sweepY - 36.dp.toPx(),
            endY = sweepY + 36.dp.toPx()
        ),
        topLeft = Offset(0f, sweepY - 36.dp.toPx()),
        size = Size(size.width, 72.dp.toPx())
    )

    // Stepped square 8-bit matrix frame + blinking corner pixel blocks
    val frameHalf = (118.dp.toPx() * pulse)
    drawRect(
        color = Color(0xFFA3E635).copy(alpha = 0.42f),
        topLeft = Offset(cx - frameHalf, cy - frameHalf),
        size = Size(frameHalf * 2f, frameHalf * 2f),
        style = Stroke(width = 2.dp.toPx())
    )

    val pxSize = 9.dp.toPx()
    val stepTick = ((loopAngle / 30f).toInt()) % 2
    for (i in 0 until 12) {
        val a = Math.toRadians(i * 30.0)
        val dist = 142.dp.toPx() + ((i + stepTick) % 2) * 18.dp.toPx()
        val bx = cx + (cos(a) * dist).toFloat()
        val by = cy + (sin(a) * dist).toFloat()
        drawRect(
            color = when (i % 3) {
                0 -> Color(0xFFA3E635).copy(alpha = 0.85f)
                1 -> brightAccent.copy(alpha = 0.8f)
                else -> Color(0xFFFDE047).copy(alpha = 0.8f)
            },
            topLeft = Offset(bx - pxSize * 0.5f, by - pxSize * 0.5f),
            size = Size(pxSize, pxSize)
        )
    }

    // Expanding square pixel shockwave
    if (wave < 0.98f) {
        val r = 44.dp.toPx() + 210.dp.toPx() * wave
        drawRect(
            color = Color(0xFFA3E635).copy(alpha = (1f - wave) * 0.85f),
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = (6.dp.toPx() * (1f - wave)).coerceAtLeast(1.5f))
        )
    }
}

/** 6. Lumi: Bioluminescent Lagoon Wave — neon cyan & magenta dual aura rings, glowing gill-pearl bubbles & Y2K starlight */
private fun DrawScope.drawLumiBioluminescentLagoonReveal(
    cx: Float,
    cy: Float,
    accent: Color,
    brightAccent: Color,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFEC4899).copy(alpha = 0.38f),
                Color(0xFF22D3EE).copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = 250.dp.toPx() * pulse
        ),
        radius = 250.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // Flowing organic bioluminescent lagoon rings
    rotate(degrees = loopAngle * 0.65f, pivot = Offset(cx, cy)) {
        val r = 152.dp.toPx()
        drawOval(
            color = Color(0xFF22D3EE).copy(alpha = 0.50f),
            topLeft = Offset(cx - r, cy - r * 0.88f),
            size = Size(r * 2f, r * 1.76f),
            style = Stroke(width = 2.4.dp.toPx())
        )
    }
    rotate(degrees = -loopAngle * 0.85f, pivot = Offset(cx, cy)) {
        val r = 114.dp.toPx() * pulse
        drawOval(
            color = Color(0xFFFF7EB6).copy(alpha = 0.58f),
            topLeft = Offset(cx - r * 0.90f, cy - r),
            size = Size(r * 1.80f, r * 2f),
            style = Stroke(width = 2.2.dp.toPx())
        )
    }

    // Orbiting bioluminescent pearl bubbles & Y2K starlight sparks
    for (i in 0 until 12) {
        val a = Math.toRadians(loopAngle * 0.9 + i * 30.0)
        val dist = (102.dp.toPx() + (i % 3) * 26.dp.toPx()) * (0.94f + 0.08f * pulse)
        val bx = cx + (cos(a) * dist).toFloat()
        val by = cy + (sin(a) * dist).toFloat()
        val bubbleCol = if (i % 2 == 0) Color(0xFF22D3EE) else Color(0xFFFF7EB6)
        val br = (4.5 + (i % 3) * 2.0).dp.toPx()
        drawCircle(
            color = bubbleCol.copy(alpha = 0.30f),
            radius = br * 1.6f,
            center = Offset(bx, by)
        )
        drawCircle(
            color = bubbleCol.copy(alpha = 0.88f),
            radius = br,
            center = Offset(bx, by),
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = br * 0.34f,
            center = Offset(bx - br * 0.3f, by - br * 0.3f)
        )
    }

    if (wave < 0.98f) {
        drawCircle(
            color = Color(0xFF22D3EE).copy(alpha = (1f - wave) * 0.85f),
            radius = 50.dp.toPx() + 240.dp.toPx() * wave,
            center = Offset(cx, cy),
            style = Stroke(width = (6.dp.toPx() * (1f - wave)).coerceAtLeast(1f))
        )
    }
}

/** 7. Freya: Aurora Prism Reveal — Northern Lights prism veil, rotating prism mandala & orbiting faceted diamond crystals */
private fun DrawScope.drawFrostQueenAuroraReveal(
    cx: Float,
    cy: Float,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    // Deep aurora emerald-cyan-violet nebula bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF5EEAD4).copy(alpha = 0.36f),
                Color(0xFF38BDF8).copy(alpha = 0.24f),
                Color(0xFFC084FC).copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = 270.dp.toPx() * pulse
        ),
        radius = 270.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // Sweeping prismatic aurora silk veil ribbon across the top half
    val ribbonShift = sin(Math.toRadians(loopAngle.toDouble())).toFloat() * 34.dp.toPx()
    val auroraPath = studioRevealScratchPath.apply {
        reset()
        moveTo(0f, cy - 115.dp.toPx() + ribbonShift)
        cubicTo(
            size.width * 0.30f, cy - 195.dp.toPx() - ribbonShift,
            size.width * 0.70f, cy - 70.dp.toPx() + ribbonShift,
            size.width, cy - 155.dp.toPx() - ribbonShift
        )
    }
    drawPath(
        path = auroraPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF5EEAD4).copy(alpha = 0.34f),
                Color(0xFF38BDF8).copy(alpha = 0.38f),
                Color(0xFFC084FC).copy(alpha = 0.34f),
                Color(0xFFF472B6).copy(alpha = 0.26f),
                Color.Transparent
            )
        ),
        style = Stroke(width = 48.dp.toPx(), cap = StrokeCap.Round)
    )

    // Giant rotating prismatic aurora mandala behind Freya
    drawAuroraPrismMandala(
        center = Offset(cx, cy),
        radius = 154.dp.toPx() * pulse,
        rotationDeg = loopAngle * 0.45f,
        primaryColor = Color(0xFF5EEAD4).copy(alpha = 0.38f),
        accentColor = Color(0xFFC084FC).copy(alpha = 0.32f),
        strokeWidth = 2.2.dp.toPx()
    )
    drawCircle(
        color = Color(0xFF67E8F9).copy(alpha = 0.35f),
        radius = 122.dp.toPx() * pulse,
        center = Offset(cx, cy),
        style = Stroke(width = 1.6.dp.toPx())
    )

    // Orbiting spinning 3D faceted diamond prisms & spectral sparks
    for (i in 0 until 10) {
        val a = Math.toRadians(loopAngle * 0.75 + i * 36.0)
        val dist = (108.dp.toPx() + (i % 3) * 28.dp.toPx()) * (0.94f + 0.06f * pulse)
        val fx = cx + (cos(a) * dist).toFloat()
        val fy = cy + (sin(a) * dist * 0.90f).toFloat()
        if (i % 2 == 0) {
            drawFacetedPrism(
                center = Offset(fx, fy),
                radius = (9.5f + (i % 3) * 2.5f).dp.toPx(),
                rotationDeg = (-loopAngle * 1.4f + i * 30f) % 360f,
                alpha = 0.90f
            )
        } else {
            drawStarSpark(
                center = Offset(fx, fy),
                r = 7.dp.toPx(),
                color = when (i % 3) {
                    0 -> Color(0xFF5EEAD4).copy(alpha = 0.88f)
                    1 -> Color(0xFFE879F9).copy(alpha = 0.86f)
                    else -> Color(0xFFE0F2FE).copy(alpha = 0.92f)
                }
            )
        }
    }

    // Expanding prismatic light shockwave
    if (wave < 0.98f) {
        val r = 48.dp.toPx() + 245.dp.toPx() * wave
        drawCircle(
            color = Color(0xFF5EEAD4).copy(alpha = (1f - wave) * 0.90f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = (5.5.dp.toPx() * (1f - wave)).coerceAtLeast(1.2f))
        )
    }
}

/** 8. Aurelia: Solstice Blossom Reveal — Warm golden-rose nebula, blooming sun-lotus aura & ascending solar butterfly flock */
private fun DrawScope.drawSunLanternFestivalReveal(
    cx: Float,
    cy: Float,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    val flicker = 0.90f + 0.10f * sin(Math.toRadians((loopAngle * 4f).toDouble())).toFloat()

    // Warm golden-amber & rose-solstice meadow nebula
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFDE68A).copy(alpha = 0.42f * flicker),
                Color(0xFFFB7185).copy(alpha = 0.22f),
                Color(0xFFF59E0B).copy(alpha = 0.16f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = 278.dp.toPx() * pulse
        ),
        radius = 278.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // Rotating 8-ray golden solstice mandala + blooming Sun-Lotus aura behind Aurelia
    drawSunCrestMandala(
        center = Offset(cx, cy),
        radius = 152.dp.toPx() * pulse,
        rotationDeg = loopAngle * 0.35f,
        color = Color(0xFFFCD34D).copy(alpha = 0.34f),
        strokeWidth = 2.2.dp.toPx()
    )
    drawBloomingSunLotus(
        center = Offset(cx, cy),
        radius = 96.dp.toPx() * pulse,
        bloomOpen = 0.92f,
        rotationDeg = -loopAngle * 0.25f,
        alpha = 0.28f,
        flicker = flicker
    )
    drawCircle(
        color = Color(0xFFFBCFE8).copy(alpha = 0.32f),
        radius = 118.dp.toPx() * pulse,
        center = Offset(cx, cy),
        style = Stroke(width = 1.6.dp.toPx())
    )

    // Ascending flock of live flapping golden-coral solar butterflies
    val cycle = (loopAngle / 360f) % 1f
    for (i in 0 until 10) {
        val p = (cycle + i * 0.10f) % 1f
        val laneX = cx + ((i - 4.5f) * 38.dp.toPx()) + sin(p * 2.0 * PI + i).toFloat() * 18.dp.toPx()
        val laneY = cy + 190.dp.toPx() - p * 380.dp.toPx()
        val alpha = sin(p * PI).toFloat().coerceIn(0f, 1f)
        val flap = (0.35f + 0.65f * ((sin(Math.toRadians(loopAngle * 6.0 + i * 54.0)) + 1.0) * 0.5)).toFloat()
        drawSolarButterfly(
            center = Offset(laneX, laneY),
            sizeUnit = (12f + (i % 3) * 4.5f).dp.toPx(),
            wingFlap = flap,
            headingDeg = if (i % 2 == 0) -18f else 18f,
            primaryColor = if (i % 2 == 0) Color(0xFFFBBF24) else Color(0xFFFB7185),
            accentColor = Color(0xFFFFFBEB),
            alpha = alpha * 0.88f,
            softBokeh = i % 3 == 0
        )
    }

    // Orbiting blossom wildflowers & golden sun sparkles
    for (i in 0 until 8) {
        val a = Math.toRadians(loopAngle * 0.65 + i * 45.0)
        val dist = (112.dp.toPx() + (i % 2) * 26.dp.toPx()) * (0.95f + 0.05f * pulse)
        val sx = cx + (cos(a) * dist).toFloat()
        val sy = cy + (sin(a) * dist * 0.88f).toFloat()
        if (i % 2 == 0) {
            drawMiniWildflower(
                center = Offset(sx, sy),
                radius = 7.dp.toPx(),
                petalColor = if (i % 4 == 0) Color(0xFFFBCFE8) else Color(0xFFFDE68A),
                centerColor = Color(0xFFF59E0B),
                alpha = 0.88f
            )
        } else {
            drawStarSpark(
                center = Offset(sx, sy),
                r = 7.5.dp.toPx(),
                color = Color(0xFFFFF3B0).copy(alpha = 0.90f)
            )
        }
    }

    // Expanding warm golden solstice shockwave
    if (wave < 0.98f) {
        val r = 48.dp.toPx() + 245.dp.toPx() * wave
        drawCircle(
            color = Color(0xFFFDE68A).copy(alpha = (1f - wave) * 0.92f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = (5.5.dp.toPx() * (1f - wave)).coerceAtLeast(1.2f))
        )
    }
}

/** 9. Ella: Starlight Weaver Reveal — Golden celestial constellation astrolabe, sweeping comets & orbiting lunar crescents */
private fun DrawScope.drawCinderellaBallroomReveal(
    cx: Float,
    cy: Float,
    wave: Float,
    loopAngle: Float,
    pulse: Float
) {
    val phase = Math.toRadians(loopAngle.toDouble()).toFloat()

    // Deep cosmic indigo & champagne-gold starlight aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFDE68A).copy(alpha = 0.36f),
                Color(0xFF818CF8).copy(alpha = 0.24f),
                Color(0xFF312E81).copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = 280.dp.toPx() * pulse
        ),
        radius = 280.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // Twin layered gold starlight and nebula chiffon ribbons
    val ribbonShift = sin(phase * 1.4f) * 28.dp.toPx()
    val starlightRibbon = studioRevealScratchPath.apply {
        reset()
        moveTo(0f, cy + 54.dp.toPx() + ribbonShift)
        cubicTo(
            size.width * 0.28f, cy - 165.dp.toPx() - ribbonShift,
            size.width * 0.72f, cy - 58.dp.toPx() + ribbonShift,
            size.width, cy - 150.dp.toPx() - ribbonShift
        )
    }
    drawPath(
        path = starlightRibbon,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFFDE68A).copy(alpha = 0.34f),
                Color(0xFFA5B4FC).copy(alpha = 0.36f),
                Color.White.copy(alpha = 0.30f),
                Color.Transparent
            )
        ),
        style = Stroke(width = 44.dp.toPx(), cap = StrokeCap.Round)
    )
    val fineRibbon = studioRevealScratchPath.apply {
        reset()
        moveTo(0f, cy + 36.dp.toPx() - ribbonShift * 0.6f)
        cubicTo(
            size.width * 0.32f, cy - 125.dp.toPx() + ribbonShift * 0.7f,
            size.width * 0.68f, cy - 28.dp.toPx() - ribbonShift * 0.5f,
            size.width, cy - 120.dp.toPx() + ribbonShift * 0.6f
        )
    }
    drawPath(
        path = fineRibbon,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFFDE68A).copy(alpha = 0.70f),
                Color.White.copy(alpha = 0.75f),
                Color(0xFFA5B4FC).copy(alpha = 0.62f),
                Color.Transparent
            )
        ),
        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
    )

    // Golden celestial constellation astrolabe mandala behind Ella
    drawConstellationChartMandala(
        center = Offset(cx, cy),
        radius = 152.dp.toPx() * pulse,
        phase = phase * 0.5f,
        goldColor = Color(0xFFFDE68A).copy(alpha = 0.44f),
        accentColor = Color(0xFFA5B4FC).copy(alpha = 0.38f),
        strokeWidth = 2.2.dp.toPx()
    )

    // Sweeping shooting comets arcing across her starfield stage
    val cometProgress = ((loopAngle / 180f) % 1f)
    val cometAlpha = sin(cometProgress * PI).toFloat().coerceIn(0f, 1f)
    drawShootingComet(
        head = Offset(
            cx - 140.dp.toPx() + cometProgress * 280.dp.toPx(),
            cy - 135.dp.toPx() + cometProgress * 75.dp.toPx()
        ),
        tailLength = 74.dp.toPx(),
        angleDeg = 16f,
        alpha = cometAlpha * 0.85f
    )
    val comet2Progress = (((loopAngle + 90f) / 180f) % 1f)
    val comet2Alpha = sin(comet2Progress * PI).toFloat().coerceIn(0f, 1f)
    drawShootingComet(
        head = Offset(
            cx + 130.dp.toPx() - comet2Progress * 260.dp.toPx(),
            cy + 115.dp.toPx() - comet2Progress * 55.dp.toPx()
        ),
        tailLength = 60.dp.toPx(),
        angleDeg = -168f,
        alpha = comet2Alpha * 0.78f
    )

    // Orbiting Golden Lunar Crescents & diamond starlight sparks
    for (i in 0 until 10) {
        val a = Math.toRadians(loopAngle * 0.8 + i * 36.0)
        val dist = (114.dp.toPx() + (i % 2) * 28.dp.toPx()) * (0.95f + 0.05f * pulse)
        val sx = cx + (cos(a) * dist).toFloat()
        val sy = cy + (sin(a) * dist * 0.88f).toFloat()
        if (i == 0 || i == 5) {
            drawLunarCrescent(
                center = Offset(sx, sy),
                radius = 15.dp.toPx(),
                rotationDeg = if (i == 0) -20f else 160f,
                alpha = 0.92f
            )
        } else {
            drawStarSpark(
                center = Offset(sx, sy),
                r = if (i % 2 == 0) 8.5.dp.toPx() else 6.5.dp.toPx(),
                color = if (i % 2 == 0) Color(0xFFFDE68A).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f)
            )
        }
    }

    // Expanding champagne-starlight shockwave
    if (wave < 0.98f) {
        val r = 48.dp.toPx() + 245.dp.toPx() * wave
        drawCircle(
            color = Color(0xFFFDE68A).copy(alpha = (1f - wave) * 0.92f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = (5.5.dp.toPx() * (1f - wave)).coerceAtLeast(1.2f))
        )
    }
}

private fun DrawScope.drawWukongHavocReveal(
    cx: Float,
    cy: Float,
    wave: Float,
    loopAngle: Float,
    pulse: Float,
    silkPath: Path = Path()
) {
    val phase = loopAngle / 360f

    // 1. Imperial obsidian-crimson heavenly glow behind the Monkey King
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFBBF24).copy(alpha = 0.34f * pulse),
                Color(0xFFDC2626).copy(alpha = 0.24f),
                Color(0xFF450A0A).copy(alpha = 0.16f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = 275.dp.toPx() * pulse
        ),
        radius = 275.dp.toPx() * pulse,
        center = Offset(cx, cy)
    )

    // 2. Sweeping crimson-and-gold heavenly cloud silk ribbon
    val ribbonShift = sin(phase * 2.0 * PI).toFloat() * 18.dp.toPx()
    silkPath.apply {
        reset()
        moveTo(0f, cy + 72.dp.toPx() + ribbonShift)
        cubicTo(
            size.width * 0.28f, cy - 35.dp.toPx() - ribbonShift,
            size.width * 0.72f, cy + 95.dp.toPx() + ribbonShift * 0.7f,
            size.width, cy - 55.dp.toPx() - ribbonShift * 0.6f
        )
    }
    drawPath(
        path = silkPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFDC2626).copy(alpha = 0.58f),
                Color(0xFFFBBF24).copy(alpha = 0.72f),
                Color(0xFFFB7185).copy(alpha = 0.52f),
                Color.Transparent
            )
        ),
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
    )

    // 3. Rotating Great Sage Seal Mandala
    drawWukongSealMandala(
        center = Offset(cx, cy),
        radius = 152.dp.toPx() * pulse,
        phase = phase * 0.65f,
        goldColor = Color(0xFFFBBF24).copy(alpha = 0.48f),
        crimsonColor = Color(0xFFEF4444).copy(alpha = 0.40f),
        strokeWidth = 2.4.dp.toPx()
    )

    // 4. Orbiting Xiangyun cloud scrolls & golden embers
    for (i in 0 until 8) {
        val a = Math.toRadians(loopAngle * 0.85 + i * 45.0)
        val dist = (118.dp.toPx() + (i % 2) * 26.dp.toPx()) * (0.94f + 0.06f * pulse)
        val sx = cx + (cos(a) * dist).toFloat()
        val sy = cy + (sin(a) * dist * 0.86f).toFloat()
        if (i % 2 == 0) {
            drawWukongCloudScroll(
                center = Offset(sx, sy),
                size = 24.dp.toPx(),
                color = Color(0xFFFDE68A).copy(alpha = 0.80f),
                flipped = i % 4 == 0
            )
        } else {
            drawStarSpark(
                center = Offset(sx, sy),
                r = 8.5.dp.toPx(),
                color = if (i % 3 == 0) Color(0xFFFB7185).copy(alpha = 0.92f) else Color(0xFFFBBF24).copy(alpha = 0.94f)
            )
        }
    }

    // 5. Dual golden-crimson Ruyi Staff shockwaves
    if (wave < 0.98f) {
        val r = 46.dp.toPx() + 255.dp.toPx() * wave
        drawCircle(
            color = Color(0xFFFBBF24).copy(alpha = (1f - wave) * 0.94f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = (6.dp.toPx() * (1f - wave)).coerceAtLeast(1.3f))
        )
        drawCircle(
            color = Color(0xFFEF4444).copy(alpha = (1f - wave) * 0.65f),
            radius = r * 0.76f,
            center = Offset(cx, cy),
            style = Stroke(width = (3.5.dp.toPx() * (1f - wave)).coerceAtLeast(1f))
        )
    }
}


