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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class RecordSparkleParticle(
    val angleRad: Float,
    val speed: Float,
    val sizeDp: Float,
    val colorIndex: Int,
    val isStar: Boolean,
    val delayFrac: Float
)

/**
 * Dedicated full-screen celebration animation played exclusively when a player breaks
 * their High Score in an Arcade Game (Math Drop, True/False Blitz, Target Matrix, Operator Rush).
 *
 * Features:
 * - Rotating golden starburst rays & expanding shockwave rings (draw-phase only, 0 recompositions)
 * - Radial golden firework & star particle shower
 * - Bouncy Trophy + cheering Mascot crest
 * - Rolling odometer score counter animating from [previousHighScore] -> [newScore]
 */
@Composable
fun ArcadeHighScoreCelebrationOverlay(
    gameTitle: String,
    newScore: Int,
    previousHighScore: Int,
    mascotId: String,
    hatId: String,
    colorId: String,
    fxId: String,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val haptic = LocalHapticFeedback.current

    val entryScale = remember { Animatable(0.35f) }
    val trophyBounce = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    val fireworkProgress = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(0f) }
    val scoreRoll = remember { Animatable(previousHighScore.toFloat().coerceAtLeast(0f)) }
    var reactionNonce by remember { mutableIntStateOf(0) }

    val isStarted = rememberIsLifecycleStarted()
    val raySpinState: androidx.compose.runtime.State<Float>
    val glowPulseState: androidx.compose.runtime.State<Float>
    if (isStarted) {
        val infinite = rememberInfiniteTransition(label = "record_rays_loop")
        raySpinState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "record_ray_spin"
        )
        glowPulseState = infinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "record_glow_pulse"
        )
    } else {
        raySpinState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        glowPulseState = remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    }

    val particles = remember(newScore) {
        val rng = Random(newScore * 31 + previousHighScore + 7)
        List(44) { i ->
            RecordSparkleParticle(
                angleRad = (i / 44f) * (PI * 2.0).toFloat() + (rng.nextFloat() - 0.5f) * 0.22f,
                speed = 0.36f + rng.nextFloat() * 0.64f,
                sizeDp = 4f + rng.nextFloat() * 5.5f,
                colorIndex = i % 4,
                isStar = i % 3 == 0,
                delayFrac = rng.nextFloat() * 0.16f
            )
        }
    }

    LaunchedEffect(newScore) {
        SoundEffectEngine.playUnlockFanfare()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        reactionNonce++

        launch {
            cardAlpha.animateTo(1f, tween(240))
        }
        launch {
            entryScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            shockwave.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
        }
        launch {
            fireworkProgress.animateTo(1f, tween(1350, easing = FastOutSlowInEasing))
        }
        launch {
            delay(140L)
            trophyBounce.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            delay(180L)
            scoreRoll.animateTo(
                targetValue = newScore.toFloat(),
                animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing)
            )
            SoundEffectEngine.playStarEarned(3)
            reactionNonce++
        }
    }

    val delta = (newScore - previousHighScore).coerceAtLeast(0)
    val particleColors = remember(palette) {
        listOf(palette.amber, palette.emerald, palette.sky, palette.coral)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.heroSurface,
                        palette.heroSurfaceElevated,
                        palette.heroSurface
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onContinue
            )
            .testTag("arcade_high_score_celebration"),
        contentAlignment = Alignment.Center
    ) {
        // Full-screen animated golden starburst rays, shockwave rings & firework shower
        val scratchPath = remember { Path() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w * 0.5f, h * 0.40f)
                    val maxHaloR = (w * 0.58f * 1.15f).coerceAtLeast(1f)
                    val haloBrush = Brush.radialGradient(
                        colors = listOf(
                            palette.amber.copy(alpha = 0.34f),
                            palette.amber.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxHaloR
                    )
                    onDrawBehind {
                        if (w <= 0f || h <= 0f) return@onDrawBehind

                        val maxDim = maxOf(w, h)
                        val spinDeg = raySpinState.value
                        val glowPulse = glowPulseState.value
                        val shock = shockwave.value
                        val burst = fireworkProgress.value

                        // 1. Ambient golden radial halo
                        val haloR = (w * 0.58f) * glowPulse
                        drawCircle(
                            brush = haloBrush,
                            radius = haloR,
                            center = center
                        )

                        // 2. Rotating golden sunrays
                        val rayCount = 12
                        val rayLen = maxDim * 0.75f
                        for (r in 0 until rayCount) {
                            val baseAngle = Math.toRadians((spinDeg + r * (360f / rayCount)).toDouble())
                            val spread = Math.toRadians(9.5)
                            val p1 = Offset(
                                center.x + (cos(baseAngle - spread) * rayLen).toFloat(),
                                center.y + (sin(baseAngle - spread) * rayLen).toFloat()
                            )
                            val p2 = Offset(
                                center.x + (cos(baseAngle + spread) * rayLen).toFloat(),
                                center.y + (sin(baseAngle + spread) * rayLen).toFloat()
                            )
                            scratchPath.rewind()
                            scratchPath.moveTo(center.x, center.y)
                            scratchPath.lineTo(p1.x, p1.y)
                            scratchPath.lineTo(p2.x, p2.y)
                            scratchPath.close()
                            drawPath(
                                path = scratchPath,
                                color = palette.amber.copy(alpha = if (r % 2 == 0) 0.11f else 0.06f)
                            )
                        }

                        // 3. Expanding twin shockwave rings
                        if (shock < 0.99f) {
                            val alpha1 = (1f - shock).coerceIn(0f, 1f)
                            drawCircle(
                                color = palette.amber.copy(alpha = alpha1 * 0.72f),
                                radius = 28.dp.toPx() + shock * (w * 0.62f),
                                center = center,
                                style = Stroke(width = (5.5f * alpha1).coerceAtLeast(1f).dp.toPx())
                            )
                            val shock2 = (shock - 0.16f).coerceIn(0f, 1f)
                            if (shock2 > 0f) {
                                val alpha2 = (1f - shock2).coerceIn(0f, 1f)
                                drawCircle(
                                    color = palette.emerald.copy(alpha = alpha2 * 0.55f),
                                    radius = 20.dp.toPx() + shock2 * (w * 0.50f),
                                    center = center,
                                    style = Stroke(width = (3.5f * alpha2).coerceAtLeast(0.8f).dp.toPx())
                                )
                            }
                        }

                        // 4. Golden firework & star confetti burst
                        if (burst > 0.01f && burst < 0.99f) {
                            val spreadDist = w * 0.56f
                            for (p in particles) {
                                val localT = ((burst - p.delayFrac) / (1f - p.delayFrac)).coerceIn(0f, 1f)
                                if (localT <= 0f) continue
                                val fade = (1f - localT).coerceIn(0f, 1f)
                                val travel = localT * p.speed * spreadDist
                                val gravityY = localT * localT * 96.dp.toPx()
                                val px = center.x + cos(p.angleRad) * travel
                                val py = center.y + sin(p.angleRad) * travel + gravityY
                                val col = particleColors[p.colorIndex].copy(alpha = fade * 0.95f)
                                val rad = (p.sizeDp * (0.45f + fade * 0.65f)).dp.toPx()
                                if (p.isStar) {
                                    // Crisp 4-point diamond star sparkle
                                    scratchPath.rewind()
                                    scratchPath.moveTo(px, py - rad * 1.4f)
                                    scratchPath.lineTo(px + rad * 0.45f, py - rad * 0.45f)
                                    scratchPath.lineTo(px + rad * 1.4f, py)
                                    scratchPath.lineTo(px + rad * 0.45f, py + rad * 0.45f)
                                    scratchPath.lineTo(px, py + rad * 1.4f)
                                    scratchPath.lineTo(px - rad * 0.45f, py + rad * 0.45f)
                                    scratchPath.lineTo(px - rad * 1.4f, py)
                                    scratchPath.lineTo(px - rad * 0.45f, py - rad * 0.45f)
                                    scratchPath.close()
                                    drawPath(scratchPath, col)
                                } else {
                                    drawCircle(color = col, radius = rad, center = Offset(px, py))
                                }
                            }
                        }
                    }
                }
        )

        // Foreground celebration trophy card + rolling odometer score
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 460.dp)
                .graphicsLayer {
                    alpha = cardAlpha.value
                    scaleX = entryScale.value
                    scaleY = entryScale.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top pill
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.amber.copy(alpha = 0.22f),
                border = BorderStroke(1.2.dp, palette.amber.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "ARCADE RECORD BROKEN · ${gameTitle.uppercase()}",
                        color = palette.amber,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        maxLines = 1
                    )
                }
            }

            // Center Trophy Crest + Cheering Mascot + Rolling Score Odometer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(152.dp)
                        .graphicsLayer {
                            val s = 0.85f + trophyBounce.value * 0.15f
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    Surface(
                        modifier = Modifier.size(128.dp),
                        shape = CircleShape,
                        color = palette.amber.copy(alpha = 0.18f),
                        border = BorderStroke(2.5.dp, palette.amber)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            MascotAvatar2D(
                                mascotId = mascotId,
                                mood = PipMood.VICTORY,
                                hatId = hatId,
                                colorId = colorId,
                                fxId = fxId,
                                size = 94.dp,
                                reactionNonce = reactionNonce
                            )
                        }
                    }

                    // Floating golden crown/trophy medallion at top-right
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(44.dp),
                        shape = CircleShape,
                        color = palette.amber,
                        shadowElevation = 6.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "New High Score Trophy",
                                tint = palette.onAmber,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "NEW HIGH SCORE!",
                    color = palette.heroInk,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = BricolageFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    ),
                    textAlign = TextAlign.Center
                )

                // Rolling score odometer
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = palette.heroSurfaceElevated,
                    border = BorderStroke(1.8.dp, palette.amber.copy(alpha = 0.75f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${scoreRoll.value.roundToInt()}",
                            color = palette.amber,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 54.sp
                            )
                        )
                        if (previousHighScore > 0 && delta > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.emerald.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "+$delta OVER PREVIOUS BEST ($previousHighScore)",
                                    color = palette.emerald,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "FIRST RECORD SET!",
                                color = palette.emerald,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                        }
                    }
                }
            }

            // Bottom CTA to continue to full summary card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onContinue)
                    .testTag("arcade_high_score_continue"),
                shape = RoundedCornerShape(18.dp),
                color = palette.amber
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "View Full Summary",
                        color = palette.onAmber,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = palette.onAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
