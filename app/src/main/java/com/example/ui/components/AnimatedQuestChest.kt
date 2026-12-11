package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.model.ChapterChest
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class QuestChestState {
    LOCKED,
    READY,
    CLAIMED
}

/**
 * Animated illustrated treasure chest for Quest Map milestones.
 * - LOCKED: Closed chest with metallic sheen sweep and padlock rattle on tap.
 * - READY: Lively squash-and-stretch hop, tilt wobble, peeking lid with leaking golden light, pulsing aura, and twinkling sparkles.
 * - CLAIMED: Smoothly opened hinged lid revealing warm glowing treasure interior and floating sparkles.
 */
@Composable
fun AnimatedQuestChest(
    state: QuestChestState,
    accentColor: Color,
    accentDeep: Color,
    shakeNonce: Int = 0,
    size: Dp = 62.dp,
    modifier: Modifier = Modifier
) {
    val isStarted = rememberIsLifecycleStarted()

    val readyCycleState: androidx.compose.runtime.State<Float>
    val sheenSweepState: androidx.compose.runtime.State<Float>
    val sparklePhaseState: androidx.compose.runtime.State<Float>
    val claimedPulseState: androidx.compose.runtime.State<Float>

    if (isStarted && state == QuestChestState.READY) {
        val infinite = rememberInfiniteTransition(label = "quest_chest_ready")
        readyCycleState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ready_cycle"
        )
        sheenSweepState = infinite.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "chest_sheen"
        )
        sparklePhaseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "chest_sparkles"
        )
        claimedPulseState = remember { androidx.compose.runtime.mutableFloatStateOf(0.42f) }
    } else {
        readyCycleState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        sheenSweepState = remember { androidx.compose.runtime.mutableFloatStateOf(-0.5f) }
        sparklePhaseState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        claimedPulseState = remember { androidx.compose.runtime.mutableFloatStateOf(0.46f) }
    }

    // Smooth transition into opened lid when transitioning to CLAIMED
    val baseOpenProgressState = animateFloatAsState(
        targetValue = if (state == QuestChestState.CLAIMED) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chest_open_state"
    )

    // Tactile rattle when a locked chest is tapped
    val lockShake = remember { Animatable(0f) }
    LaunchedEffect(shakeNonce) {
        if (shakeNonce > 0) {
            lockShake.snapTo(0f)
            lockShake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 420
                    -10f at 55
                    9f at 120
                    -7f at 185
                    5f at 255
                    -2.5f at 330
                    0f at 420
                }
            )
        }
    }

    val stateDesc = when (state) {
        QuestChestState.LOCKED -> "Locked chapter treasure chest"
        QuestChestState.READY -> "Ready to open chapter treasure chest"
        QuestChestState.CLAIMED -> "Opened chapter treasure chest"
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = stateDesc }
    ) {
        var hopOffsetFraction = 0f
        var squashX = 1f
        var squashY = 1f
        var tiltDeg = lockShake.value
        var lidOpen = baseOpenProgressState.value
        var glow = 0f

        when (state) {
            QuestChestState.LOCKED -> {
                glow = 0f
                if (shakeNonce > 0) {
                    val shakeMag = kotlin.math.abs(lockShake.value) / 10f
                    squashX = 1f + shakeMag * 0.04f
                    squashY = 1f - shakeMag * 0.04f
                }
            }

            QuestChestState.READY -> {
                val t = readyCycleState.value
                when {
                    t < 0.38f -> {
                        val b = sin((t / 0.38f) * PI).toFloat()
                        squashX = 1f + b * 0.02f
                        squashY = 1f - b * 0.02f
                        glow = 0.35f + 0.14f * b
                        lidOpen = 0.02f * b
                    }
                    t < 0.50f -> {
                        val p = (t - 0.38f) / 0.12f
                        val ease = sin(p * PI * 0.5).toFloat()
                        squashX = 1f + 0.09f * ease
                        squashY = 1f - 0.09f * ease
                        tiltDeg = -3.5f * ease
                        glow = 0.45f + 0.2f * ease
                        lidOpen = 0.03f
                    }
                    t < 0.72f -> {
                        val p = (t - 0.50f) / 0.22f
                        val arc = sin(p * PI).toFloat()
                        hopOffsetFraction = -0.11f * arc
                        squashX = 1f - 0.06f * arc
                        squashY = 1f + 0.08f * arc
                        tiltDeg = sin(p * PI * 3.0).toFloat() * 6.5f * arc
                        lidOpen = 0.20f * arc
                        glow = 0.55f + 0.42f * arc
                    }
                    t < 0.84f -> {
                        val p = (t - 0.72f) / 0.12f
                        val land = sin(p * PI).toFloat()
                        squashX = 1f + 0.07f * land
                        squashY = 1f - 0.07f * land
                        tiltDeg = 2.5f * land
                        lidOpen = 0.04f * (1f - p)
                        glow = 0.50f - 0.12f * p
                    }
                    else -> {
                        glow = 0.38f
                        lidOpen = 0f
                    }
                }
            }

            QuestChestState.CLAIMED -> {
                glow = claimedPulseState.value
                lidOpen = baseOpenProgressState.value
            }
        }

        drawTreasureChest(
            accentColor = accentColor,
            accentDeep = accentDeep,
            lidOpenProgress = lidOpen,
            glowIntensity = glow,
            sheenProgress = sheenSweepState.value,
            sparklePhase = sparklePhaseState.value,
            isLocked = state == QuestChestState.LOCKED,
            showSparkles = state != QuestChestState.LOCKED,
            hopOffsetFraction = hopOffsetFraction,
            squashX = squashX,
            squashY = squashY,
            tiltDeg = tiltDeg
        )
    }
}

private data class ChestBurstParticle(
    val angleRad: Float,
    val speed: Float,
    val sizeScale: Float,
    val spinSpeed: Float,
    val kind: Int, // 0 = gold coin, 1 = chapter gem, 2 = star spark
    val delayFraction: Float
)

/**
 * Full-screen choreographed celebration overlay when opening a ready chapter chest.
 * Runs a 3-stage opening sequence: rattle build-up -> explosive lid burst with sunburst & coin/gem fountain -> reward reveal.
 */
@Composable
fun QuestChestOpeningOverlay(
    chest: ChapterChest,
    accentColor: Color,
    accentDeep: Color,
    onDismiss: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    BackHandler { onDismiss() }

    val backdropAlpha = remember { Animatable(0f) }
    val chestScale = remember { Animatable(0.45f) }
    val shakeDeg = remember { Animatable(0f) }
    val squashX = remember { Animatable(1f) }
    val squashY = remember { Animatable(1f) }
    val hopY = remember { Animatable(0f) }
    val lidOpen = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    val glowAnim = remember { Animatable(0.25f) }
    val contentReveal = remember { Animatable(0f) }
    var canTapBackdrop by remember { mutableStateOf(false) }

    val overlayStarted = rememberIsLifecycleStarted()
    val rayRotationState: androidx.compose.runtime.State<Float>
    val sparklePhaseState: androidx.compose.runtime.State<Float>
    val sheenSweepState: androidx.compose.runtime.State<Float>
    if (overlayStarted) {
        val infinite = rememberInfiniteTransition(label = "chest_overlay_loop")
        rayRotationState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sunburst_rotation"
        )
        sparklePhaseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "overlay_sparkle"
        )
        sheenSweepState = infinite.animateFloat(
            initialValue = -0.4f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "overlay_sheen"
        )
    } else {
        rayRotationState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        sparklePhaseState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        sheenSweepState = remember { androidx.compose.runtime.mutableFloatStateOf(-0.4f) }
    }

    // Deterministic fountain particles so recompositions stay rock-solid
    val particles = remember(chest.chestId) {
        List(28) { i ->
            val spread = -PI.toFloat() * 0.88f + (i.toFloat() / 27f) * (PI.toFloat() * 0.76f)
            val jitter = (((i * 37) % 11) - 5) * 0.032f
            ChestBurstParticle(
                angleRad = spread + jitter,
                speed = 0.65f + ((i * 53) % 10) * 0.065f,
                sizeScale = 0.72f + ((i * 29) % 7) * 0.09f,
                spinSpeed = if (i % 2 == 0) 240f + (i % 5) * 60f else -(220f + (i % 4) * 55f),
                kind = when {
                    i % 5 == 0 -> 1
                    i % 3 == 0 -> 2
                    else -> 0
                },
                delayFraction = ((i * 19) % 7) * 0.025f
            )
        }
    }

    LaunchedEffect(chest.chestId) {
        // Fade in scrim and spring chest onto stage
        launch { backdropAlpha.animateTo(1f, tween(220)) }
        launch {
            chestScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch { glowAnim.animateTo(0.85f, tween(460)) }

        // Beat 1: Anticipation rattle + squash compression
        SoundEffectEngine.playTap()
        launch {
            shakeDeg.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 440
                    -7f at 60
                    8f at 130
                    -10f at 200
                    11f at 270
                    -9f at 340
                    7f at 400
                    0f at 440
                }
            )
        }
        launch {
            squashX.animateTo(1.14f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            squashY.animateTo(0.84f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            lidOpen.animateTo(0.16f, tween(380))
        }

        delay(430)

        // Beat 2: Explosive lid open + fountain + celebratory chord!
        SoundEffectEngine.playChestOpen()
        launch {
            lidOpen.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.48f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            hopY.animateTo(-0.14f, tween(130, easing = FastOutSlowInEasing))
            hopY.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium))
        }
        launch {
            squashX.animateTo(0.89f, tween(110))
            squashX.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
        }
        launch {
            squashY.animateTo(1.15f, tween(110))
            squashY.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
        }
        launch {
            glowAnim.animateTo(1f, tween(180))
            glowAnim.animateTo(0.74f, tween(600))
        }
        launch {
            burstProgress.animateTo(1f, tween(1250, easing = LinearEasing))
        }

        delay(260)

        // Beat 3: Staggered reward card & counter reveal
        contentReveal.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
        canTapBackdrop = true
    }

    val reveal = contentReveal.value.coerceIn(0f, 1f)
    val animatedCoins = (chest.rewardCoins * reveal).roundToInt()
    val animatedGems = (chest.rewardGems * reveal).roundToInt()
    val animatedXp = (chest.rewardXp * reveal).roundToInt()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD40B1220).copy(alpha = 0.84f * backdropAlpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = canTapBackdrop
            ) { onDismiss() }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* consume clicks on modal content */ },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top celebratory badge
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.amber.copy(alpha = 0.22f),
                modifier = Modifier.graphicsLayer {
                    alpha = reveal
                    translationY = (1f - reveal) * 18f
                }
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
                        text = "CHAPTER ${chest.chapter} TREASURE",
                        color = Color(0xFFFFE082),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = chest.chapterName,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.Black
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = reveal
                    translationY = (1f - reveal) * 14f
                }
            )

            Spacer(Modifier.height(6.dp))

            // Hero Animated Chest + Sunburst Rays + Coin/Gem Fountain Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.54f
                    val maxRadius = minOf(size.width, size.height) * 0.52f

                    // Rotating golden sunburst rays behind the chest once open
                    val rayAlpha = (lidOpen.value * 0.34f).coerceIn(0f, 0.36f)
                    if (rayAlpha > 0.01f) {
                        rotate(degrees = rayRotationState.value, pivot = Offset(cx, cy)) {
                            val rayCount = 12
                            for (i in 0 until rayCount) {
                                val startDeg = i * (360f / rayCount)
                                val sweep = 13f
                                val a1 = Math.toRadians(startDeg.toDouble())
                                val a2 = Math.toRadians((startDeg + sweep).toDouble())
                                val r = maxRadius * (0.95f + 0.12f * lidOpen.value)
                                val rayPath = chestScratchPathA.apply {
                                    rewind()
                                    moveTo(cx, cy)
                                    lineTo(cx + (cos(a1) * r).toFloat(), cy + (sin(a1) * r).toFloat())
                                    lineTo(cx + (cos(a2) * r).toFloat(), cy + (sin(a2) * r).toFloat())
                                    close()
                                }
                                drawPath(
                                    path = rayPath,
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFFE57F).copy(alpha = rayAlpha),
                                            accentColor.copy(alpha = rayAlpha * 0.35f),
                                            Color.Transparent
                                        ),
                                        center = Offset(cx, cy),
                                        radius = r
                                    )
                                )
                            }
                        }
                    }

                    // Draw Hero Treasure Chest centered in the stage
                    val chestDrawSize = minOf(size.width, size.height) * 0.68f * chestScale.value
                    translate(
                        left = cx - chestDrawSize * 0.5f,
                        top = cy - chestDrawSize * 0.46f
                    ) {
                        drawTreasureChestInRect(
                            boxSize = chestDrawSize,
                            accentColor = accentColor,
                            accentDeep = accentDeep,
                            lidOpenProgress = lidOpen.value,
                            glowIntensity = glowAnim.value,
                            sheenProgress = sheenSweepState.value,
                            sparklePhase = sparklePhaseState.value,
                            isLocked = false,
                            showSparkles = true,
                            hopOffsetFraction = hopY.value,
                            squashX = squashX.value,
                            squashY = squashY.value,
                            tiltDeg = shakeDeg.value
                        )
                    }

                    // Draw Coin, Gem, and Star Fountain particles erupting out of the open chest
                    val bp = burstProgress.value
                    if (bp > 0.001f && bp < 0.999f) {
                        val origin = Offset(cx, cy - chestDrawSize * 0.06f)
                        val spreadDist = maxRadius * 1.15f
                        val gravity = maxRadius * 1.35f
                        particles.forEach { p ->
                            val localT = ((bp - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                            if (localT > 0f) {
                                val fade = when {
                                    localT < 0.12f -> localT / 0.12f
                                    localT > 0.72f -> (1f - localT) / 0.28f
                                    else -> 1f
                                }.coerceIn(0f, 1f)
                                val vx = cos(p.angleRad) * spreadDist * p.speed
                                val vy = sin(p.angleRad) * spreadDist * p.speed * 1.18f
                                val px = origin.x + vx * localT
                                val py = origin.y + vy * localT + 0.5f * gravity * localT * localT
                                val r = chestDrawSize * 0.062f * p.sizeScale

                                when (p.kind) {
                                    0 -> {
                                        // Spinning gold coin (horizontal width oscillates to simulate 3D flip)
                                        val flip = kotlin.math.abs(cos(localT * p.spinSpeed * PI / 180.0)).toFloat()
                                            .coerceAtLeast(0.28f)
                                        rotate(degrees = localT * p.spinSpeed * 0.35f, pivot = Offset(px, py)) {
                                            drawOval(
                                                color = Color(0xFFD97706).copy(alpha = fade),
                                                topLeft = Offset(px - r * flip, py - r),
                                                size = Size(r * 2f * flip, r * 2f)
                                            )
                                            drawOval(
                                                color = Color(0xFFFFD54F).copy(alpha = fade),
                                                topLeft = Offset(px - r * 0.84f * flip, py - r * 0.84f),
                                                size = Size(r * 1.68f * flip, r * 1.68f)
                                            )
                                            drawOval(
                                                color = Color(0xFFFFF8E1).copy(alpha = fade * 0.85f),
                                                topLeft = Offset(px - r * 0.35f * flip, py - r * 0.52f),
                                                size = Size(r * 0.45f * flip, r * 0.45f)
                                            )
                                        }
                                    }
                                    1 -> {
                                        // Chapter-colored diamond gem
                                        rotate(degrees = localT * p.spinSpeed * 0.5f, pivot = Offset(px, py)) {
                                            val gem = chestScratchPathA.apply {
                                                rewind()
                                                moveTo(px, py - r * 1.15f)
                                                lineTo(px + r * 0.85f, py)
                                                lineTo(px, py + r * 1.15f)
                                                lineTo(px - r * 0.85f, py)
                                                close()
                                            }
                                            drawPath(gem, color = accentColor.copy(alpha = fade))
                                            drawPath(
                                                gem,
                                                color = Color.White.copy(alpha = fade * 0.7f),
                                                style = Stroke(width = 1.6f)
                                            )
                                        }
                                    }
                                    else -> {
                                        // 4-point sparkle star
                                        drawFourPointSparkle(
                                            center = Offset(px, py),
                                            radius = r * 1.1f,
                                            color = Color(0xFFFFF3B0).copy(alpha = fade)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reward cards (Coins + Gems + XP)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = reveal
                        scaleX = 0.86f + 0.14f * reveal
                        scaleY = 0.86f + 0.14f * reveal
                    },
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RewardLootTile(
                    icon = Icons.Rounded.MonetizationOn,
                    iconTint = palette.amber,
                    label = "COINS",
                    value = "+$animatedCoins",
                    accentBg = Color(0xFF2B2214),
                    borderColor = palette.amber.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f)
                )
                if (chest.rewardGems > 0) {
                    RewardLootTile(
                        icon = Icons.Rounded.Diamond,
                        iconTint = Color(0xFF38BDF8),
                        label = "GEMS",
                        value = "+$animatedGems",
                        accentBg = Color(0xFF102436),
                        borderColor = Color(0xFF38BDF8).copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                }
                RewardLootTile(
                    icon = Icons.Rounded.Bolt,
                    iconTint = accentColor,
                    label = "BONUS XP",
                    value = "+$animatedXp",
                    accentBg = Color(0xFF152033),
                    borderColor = accentColor.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(22.dp))

            ChunkyButton(
                text = "Collect Rewards",
                containerColor = palette.amber,
                lipColor = palette.amberDeep,
                testTag = "dismiss_chest_opening_button",
                onClick = {
                    SoundEffectEngine.playTap()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = reveal
                        translationY = (1f - reveal) * 24f
                    }
            )
        }
    }
}

@Composable
private fun RewardLootTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    accentBg: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = accentBg,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Black
                )
            )
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            )
        }
    }
}

/**
 * Convenience entry point that fills the current DrawScope square.
 */
private fun DrawScope.drawTreasureChest(
    accentColor: Color,
    accentDeep: Color,
    lidOpenProgress: Float,
    glowIntensity: Float,
    sheenProgress: Float,
    sparklePhase: Float,
    isLocked: Boolean,
    showSparkles: Boolean,
    hopOffsetFraction: Float,
    squashX: Float,
    squashY: Float,
    tiltDeg: Float
) {
    val boxSize = minOf(size.width, size.height)
    translate(
        left = (size.width - boxSize) * 0.5f,
        top = (size.height - boxSize) * 0.5f
    ) {
        drawTreasureChestInRect(
            boxSize = boxSize,
            accentColor = accentColor,
            accentDeep = accentDeep,
            lidOpenProgress = lidOpenProgress,
            glowIntensity = glowIntensity,
            sheenProgress = sheenProgress,
            sparklePhase = sparklePhase,
            isLocked = isLocked,
            showSparkles = showSparkles,
            hopOffsetFraction = hopOffsetFraction,
            squashX = squashX,
            squashY = squashY,
            tiltDeg = tiltDeg
        )
    }
}

/**
 * Illustrated 2.5D treasure chest renderer supporting closed, peeking, and hinged-open states.
 */
private fun DrawScope.drawTreasureChestInRect(
    boxSize: Float,
    accentColor: Color,
    accentDeep: Color,
    lidOpenProgress: Float,
    glowIntensity: Float,
    sheenProgress: Float,
    sparklePhase: Float,
    isLocked: Boolean,
    showSparkles: Boolean,
    hopOffsetFraction: Float,
    squashX: Float,
    squashY: Float,
    tiltDeg: Float
) {
    val w = boxSize
    val h = boxSize
    val cx = w * 0.5f
    val pivotY = h * 0.86f
    val open = lidOpenProgress.coerceIn(0f, 1f)

    // Color palette shifts smoothly between muted steel-timber (locked) and sunlit treasure wood (ready/claimed)
    val woodTop = if (isLocked) Color(0xFF7B6B63) else Color(0xFFB4622A)
    val woodMid = if (isLocked) Color(0xFF5D504A) else Color(0xFF8C451A)
    val woodDark = if (isLocked) Color(0xFF3E3531) else Color(0xFF5C2B0E)
    val goldLight = if (isLocked) Color(0xFFD2D6DC) else Color(0xFFFFE57F)
    val goldMid = if (isLocked) Color(0xFFA0A8B3) else Color(0xFFF5A623)
    val goldDeep = if (isLocked) Color(0xFF6B7380) else Color(0xFFC4730A)
    val outlineColor = if (isLocked) Color(0xFF3A3533) else Color(0xFF47210B)

    // 1. Soft radial glow behind the chest
    if (glowIntensity > 0.02f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFE082).copy(alpha = 0.65f * glowIntensity),
                    accentColor.copy(alpha = 0.28f * glowIntensity),
                    Color.Transparent
                ),
                center = Offset(cx, h * 0.52f),
                radius = w * (0.48f + 0.08f * glowIntensity)
            ),
            radius = w * 0.56f,
            center = Offset(cx, h * 0.52f)
        )
    }

    // 2. Contact ground shadow (shrinks subtly while chest hops)
    val shadowScale = (1f + hopOffsetFraction * 1.4f).coerceIn(0.68f, 1.08f)
    drawOval(
        color = Color.Black.copy(alpha = if (isLocked) 0.14f else 0.22f),
        topLeft = Offset(cx - w * 0.36f * shadowScale, h * 0.82f),
        size = Size(w * 0.72f * shadowScale, h * 0.12f * shadowScale)
    )

    // Apply hop, tilt, and squash-and-stretch anchored at bottom center
    translate(top = h * hopOffsetFraction) {
        rotate(degrees = tiltDeg, pivot = Offset(cx, pivotY)) {
            scale(scaleX = squashX, scaleY = squashY, pivot = Offset(cx, pivotY)) {
                val bodyLeft = w * 0.14f
                val bodyRight = w * 0.86f
                val bodyWidth = bodyRight - bodyLeft
                val seamY = h * 0.52f
                val bodyBottom = h * 0.85f
                val bodyHeight = bodyBottom - seamY
                val corner = w * 0.07f
                val strokeW = (w * 0.026f).coerceIn(1.3f, 4.5f)

                // 3. Open Lid (drawn behind chest body when significantly opened)
                if (open > 0.25f) {
                    val backLidLift = h * (0.20f + 0.17f * open)
                    val lidTopY = seamY - backLidLift
                    val lidPath = chestScratchPathA.apply {
                        rewind()
                        moveTo(bodyLeft + w * 0.03f, seamY + h * 0.01f)
                        lineTo(bodyLeft + w * 0.01f, lidTopY + h * 0.09f)
                        quadraticTo(cx, lidTopY - h * 0.07f, bodyRight - w * 0.01f, lidTopY + h * 0.09f)
                        lineTo(bodyRight - w * 0.03f, seamY + h * 0.01f)
                        close()
                    }
                    // Underside shadow of open lid
                    drawPath(
                        path = lidPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(woodDark, Color(0xFF341607)),
                            startY = lidTopY,
                            endY = seamY
                        )
                    )
                    // Outer gold rim arch on open lid
                    drawPath(
                        path = lidPath,
                        color = goldMid,
                        style = Stroke(width = strokeW * 1.5f, join = StrokeJoin.Round)
                    )
                    // Gold top crown highlight
                    drawPath(
                        path = lidPath,
                        color = outlineColor.copy(alpha = 0.7f),
                        style = Stroke(width = strokeW * 0.7f, join = StrokeJoin.Round)
                    )
                }

                // 4. Glowing Treasure Interior & Coin Pile (visible when lid peeks or opens)
                if (open > 0.02f) {
                    val cavityHeight = h * (0.04f + 0.17f * open)
                    val cavityTop = seamY - cavityHeight * 0.65f
                    val cavityRect = Rect(
                        left = bodyLeft + w * 0.04f,
                        top = cavityTop,
                        right = bodyRight - w * 0.04f,
                        bottom = seamY + h * 0.06f
                    )

                    // Dark interior lip
                    drawRoundRect(
                        color = Color(0xFF3E1907),
                        topLeft = cavityRect.topLeft,
                        size = cavityRect.size,
                        cornerRadius = CornerRadius(corner * 0.6f, corner * 0.6f)
                    )

                    // Upward golden light beam leaking from inside the chest
                    val beamAlpha = (0.35f + 0.55f * open).coerceIn(0f, 0.92f)
                    val beamPath = chestScratchPathA.apply {
                        rewind()
                        moveTo(bodyLeft + w * 0.07f, seamY + h * 0.01f)
                        lineTo(bodyLeft - w * 0.05f, seamY - h * (0.16f + 0.24f * open))
                        lineTo(bodyRight + w * 0.05f, seamY - h * (0.16f + 0.24f * open))
                        lineTo(bodyRight - w * 0.07f, seamY + h * 0.01f)
                        close()
                    }
                    drawPath(
                        path = beamPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFFF59D).copy(alpha = beamAlpha * 0.55f),
                                Color(0xFFFFD54F).copy(alpha = beamAlpha)
                            ),
                            startY = seamY - h * (0.16f + 0.24f * open),
                            endY = seamY + h * 0.02f
                        )
                    )

                    // Heap of shiny gold coins + central chapter gem nestled in the chest
                    if (open > 0.28f) {
                        val heapAlpha = ((open - 0.28f) / 0.35f).coerceIn(0f, 1f)
                        val coinPositions = listOf(
                            Offset(cx - w * 0.19f, seamY - h * 0.01f) to w * 0.075f,
                            Offset(cx + w * 0.19f, seamY - h * 0.01f) to w * 0.075f,
                            Offset(cx - w * 0.11f, seamY - h * 0.055f) to w * 0.082f,
                            Offset(cx + w * 0.11f, seamY - h * 0.055f) to w * 0.082f,
                            Offset(cx, seamY - h * 0.075f) to w * 0.088f
                        )
                        coinPositions.forEach { (pos, r) ->
                            drawCircle(
                                color = Color(0xFFE08E0B).copy(alpha = heapAlpha),
                                radius = r,
                                center = pos
                            )
                            drawCircle(
                                color = Color(0xFFFFE066).copy(alpha = heapAlpha),
                                radius = r * 0.78f,
                                center = Offset(pos.x - r * 0.08f, pos.y - r * 0.1f)
                            )
                        }
                        // Faceted chapter-colored gem shining atop the gold pile
                        val gemCy = seamY - h * 0.085f
                        val gemR = w * 0.078f
                        val gemPath = chestScratchPathA.apply {
                            rewind()
                            moveTo(cx, gemCy - gemR * 1.1f)
                            lineTo(cx + gemR * 0.9f, gemCy)
                            lineTo(cx, gemCy + gemR * 0.75f)
                            lineTo(cx - gemR * 0.9f, gemCy)
                            close()
                        }
                        drawPath(gemPath, color = accentColor.copy(alpha = heapAlpha))
                        drawPath(
                            gemPath,
                            color = Color.White.copy(alpha = heapAlpha * 0.75f),
                            style = Stroke(width = strokeW * 0.65f)
                        )
                    }
                }

                // 5. Chest Base (Front Body)
                val bodyPath = chestScratchPathA.apply {
                    rewind()
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = bodyLeft,
                            top = seamY,
                            right = bodyRight,
                            bottom = bodyBottom,
                            topLeftCornerRadius = CornerRadius(corner * 0.35f, corner * 0.35f),
                            topRightCornerRadius = CornerRadius(corner * 0.35f, corner * 0.35f),
                            bottomLeftCornerRadius = CornerRadius(corner, corner),
                            bottomRightCornerRadius = CornerRadius(corner, corner)
                        )
                    )
                }

                drawPath(
                    path = bodyPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(woodTop, woodMid, woodDark),
                        startY = seamY,
                        endY = bodyBottom
                    )
                )

                // Horizontal timber plank groove
                val plankY = seamY + bodyHeight * 0.52f
                drawLine(
                    color = woodDark.copy(alpha = 0.65f),
                    start = Offset(bodyLeft + w * 0.04f, plankY),
                    end = Offset(bodyRight - w * 0.04f, plankY),
                    strokeWidth = strokeW * 0.65f
                )

                // Vertical gilded straps on base
                val strapW = w * 0.095f
                val leftStrapX = bodyLeft + bodyWidth * 0.14f
                val rightStrapX = bodyRight - bodyWidth * 0.14f - strapW
                listOf(leftStrapX, rightStrapX).forEach { sx ->
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(goldDeep, goldLight, goldMid),
                            startX = sx,
                            endX = sx + strapW
                        ),
                        topLeft = Offset(sx, seamY),
                        size = Size(strapW, bodyHeight)
                    )
                    // Metallic rivet dots
                    drawCircle(
                        color = goldDeep,
                        radius = w * 0.014f,
                        center = Offset(sx + strapW * 0.5f, seamY + bodyHeight * 0.76f)
                    )
                }

                // Top metallic lip rim along the base seam
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(goldLight, goldMid, goldDeep),
                        startY = seamY,
                        endY = seamY + h * 0.065f
                    ),
                    topLeft = Offset(bodyLeft, seamY),
                    size = Size(bodyWidth, h * 0.06f)
                )

                // Diagonal specular sheen sweep clipped to chest base
                clipPath(bodyPath) {
                    val sx = bodyLeft + bodyWidth * sheenProgress
                    val sheenPath = chestScratchPathB.apply {
                        rewind()
                        moveTo(sx, seamY)
                        lineTo(sx + w * 0.11f, seamY)
                        lineTo(sx - w * 0.02f, bodyBottom)
                        lineTo(sx - w * 0.13f, bodyBottom)
                        close()
                    }
                    drawPath(
                        path = sheenPath,
                        color = Color.White.copy(alpha = if (isLocked) 0.16f else 0.24f)
                    )
                }

                // Crisp base outline
                drawPath(
                    path = bodyPath,
                    color = outlineColor,
                    style = Stroke(width = strokeW, join = StrokeJoin.Round)
                )

                // 6. Closed / Peeking Domed Lid (when open <= 0.35f; smoothly lifts & flattens as it swings back)
                if (open <= 0.35f) {
                    val peekRatio = (open / 0.35f).coerceIn(0f, 1f)
                    val liftY = h * 0.11f * peekRatio
                    val lidBottom = seamY + h * 0.015f - liftY
                    val lidHeight = h * (0.28f - 0.06f * peekRatio)
                    val lidTop = lidBottom - lidHeight
                    val lidLeft = bodyLeft - w * 0.02f
                    val lidRight = bodyRight + w * 0.02f

                    val domePath = chestScratchPathA.apply {
                        rewind()
                        moveTo(lidLeft, lidBottom)
                        lineTo(lidLeft + w * 0.015f, lidTop + lidHeight * 0.48f)
                        quadraticTo(cx, lidTop - lidHeight * 0.32f, lidRight - w * 0.015f, lidTop + lidHeight * 0.48f)
                        lineTo(lidRight, lidBottom)
                        close()
                    }

                    drawPath(
                        path = domePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                if (isLocked) Color(0xFF93847B) else Color(0xFFD97C38),
                                woodTop,
                                woodMid
                            ),
                            startY = lidTop,
                            endY = lidBottom
                        )
                    )

                    // Clipped lid straps, top gloss arc, and sheen sweep
                    clipPath(domePath) {
                        // Top wood highlight band
                        drawOval(
                            color = Color.White.copy(alpha = if (isLocked) 0.10f else 0.18f),
                            topLeft = Offset(lidLeft + w * 0.12f, lidTop - lidHeight * 0.05f),
                            size = Size((lidRight - lidLeft) - w * 0.24f, lidHeight * 0.44f)
                        )
                        // Matching vertical gold straps across the lid dome
                        listOf(leftStrapX, rightStrapX).forEach { sx ->
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(goldDeep, goldLight, goldMid),
                                    startX = sx,
                                    endX = sx + strapW
                                ),
                                topLeft = Offset(sx, lidTop - lidHeight * 0.25f),
                                size = Size(strapW, lidHeight * 1.4f)
                            )
                        }
                        // Bottom gold rim along lid edge
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(goldLight, goldMid, goldDeep),
                                startY = lidBottom - h * 0.055f,
                                endY = lidBottom
                            ),
                            topLeft = Offset(lidLeft, lidBottom - h * 0.055f),
                            size = Size(lidRight - lidLeft, h * 0.058f)
                        )
                        // Diagonal sheen across lid
                        val sx = lidLeft + (lidRight - lidLeft) * sheenProgress
                        val lidSheen = chestScratchPathB.apply {
                            rewind()
                            moveTo(sx + w * 0.04f, lidTop - lidHeight * 0.2f)
                            lineTo(sx + w * 0.15f, lidTop - lidHeight * 0.2f)
                            lineTo(sx + w * 0.02f, lidBottom)
                            lineTo(sx - w * 0.09f, lidBottom)
                            close()
                        }
                        drawPath(
                            path = lidSheen,
                            color = Color.White.copy(alpha = if (isLocked) 0.18f else 0.28f)
                        )
                    }

                    // Crisp dome outline
                    drawPath(
                        path = domePath,
                        color = outlineColor,
                        style = Stroke(width = strokeW, join = StrokeJoin.Round)
                    )
                }

                // 7. Center Escutcheon Lock Plate & Chapter Gem (or Padlock when LOCKED)
                val claspW = w * 0.19f
                val claspH = h * 0.20f
                val claspTop = seamY - claspH * 0.30f
                val claspPath = chestScratchPathA.apply {
                    rewind()
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = cx - claspW * 0.5f,
                            top = claspTop,
                            right = cx + claspW * 0.5f,
                            bottom = claspTop + claspH,
                            cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
                        )
                    )
                }
                drawPath(
                    path = claspPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(goldLight, goldMid, goldDeep),
                        startY = claspTop,
                        endY = claspTop + claspH
                    )
                )
                drawPath(
                    path = claspPath,
                    color = outlineColor,
                    style = Stroke(width = strokeW * 0.85f)
                )

                val claspCenterY = claspTop + claspH * 0.52f
                if (isLocked) {
                    // Keyhole silhouette inside steel clasp
                    drawCircle(
                        color = Color(0xFF2B2E36),
                        radius = w * 0.028f,
                        center = Offset(cx, claspCenterY - h * 0.015f)
                    )
                    val keyholeSlot = chestScratchPathA.apply {
                        rewind()
                        moveTo(cx - w * 0.016f, claspCenterY - h * 0.005f)
                        lineTo(cx + w * 0.016f, claspCenterY - h * 0.005f)
                        lineTo(cx + w * 0.024f, claspCenterY + h * 0.052f)
                        lineTo(cx - w * 0.024f, claspCenterY + h * 0.052f)
                        close()
                    }
                    drawPath(keyholeSlot, color = Color(0xFF2B2E36))
                } else {
                    // Chapter-colored faceted jewel emblem on clasp
                    val jr = w * 0.050f
                    val gem = chestScratchPathA.apply {
                        rewind()
                        moveTo(cx, claspCenterY - jr)
                        lineTo(cx + jr * 0.82f, claspCenterY)
                        lineTo(cx, claspCenterY + jr)
                        lineTo(cx - jr * 0.82f, claspCenterY)
                        close()
                    }
                    drawPath(
                        path = gem,
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor, accentDeep),
                            startY = claspCenterY - jr,
                            endY = claspCenterY + jr
                        )
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = jr * 0.25f,
                        center = Offset(cx - jr * 0.18f, claspCenterY - jr * 0.25f)
                    )
                }
            }
        }
    }

    // 8. Twinkling 4-point sparkles floating around ready / claimed chests
    if (showSparkles) {
        val sp1 = (sin(sparklePhase * 2.0 * PI) * 0.5 + 0.5).toFloat()
        val sp2 = (sin((sparklePhase + 0.36f) * 2.0 * PI) * 0.5 + 0.5).toFloat()
        val sp3 = (sin((sparklePhase + 0.68f) * 2.0 * PI) * 0.5 + 0.5).toFloat()

        drawFourPointSparkle(
            center = Offset(w * 0.15f, h * (0.24f - 0.04f * sp1)),
            radius = w * (0.045f + 0.045f * sp1),
            color = Color(0xFFFFEE88).copy(alpha = 0.25f + 0.75f * sp1)
        )
        drawFourPointSparkle(
            center = Offset(w * 0.86f, h * (0.20f - 0.03f * sp2)),
            radius = w * (0.04f + 0.042f * sp2),
            color = Color.White.copy(alpha = 0.20f + 0.75f * sp2)
        )
        drawFourPointSparkle(
            center = Offset(w * 0.52f, h * (0.10f - 0.04f * sp3)),
            radius = w * (0.032f + 0.036f * sp3),
            color = accentColor.copy(alpha = 0.20f + 0.70f * sp3)
        )
    }
}

private val chestScratchPathA = Path()
private val chestScratchPathB = Path()

private fun DrawScope.drawFourPointSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    if (radius <= 0.5f) return
    val inner = radius * 0.28f
    val path = chestScratchPathA.apply {
        rewind()
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner * 0.4f, center.y - inner * 0.4f, center.x + radius, center.y)
        quadraticTo(center.x + inner * 0.4f, center.y + inner * 0.4f, center.x, center.y + radius)
        quadraticTo(center.x - inner * 0.4f, center.y + inner * 0.4f, center.x - radius, center.y)
        quadraticTo(center.x - inner * 0.4f, center.y - inner * 0.4f, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}
