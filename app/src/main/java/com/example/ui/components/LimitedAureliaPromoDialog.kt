package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.model.GameCatalog
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class AureliaBannerLook(
    val label: String,
    val hatId: String,
    val colorId: String,
    val fxId: String,
    val primarySwatch: Color,
    val accentSwatch: Color
)

private val aureliaPreviewLooks = listOf(
    AureliaBannerLook(
        label = "Solstice Royal",
        hatId = "hat_sun_diadem",
        colorId = "color_default",
        fxId = "fx_lantern_flotilla",
        primarySwatch = Color(0xFFE11D48),
        accentSwatch = Color(0xFFFDE047)
    ),
    AureliaBannerLook(
        label = "Sun-Lotus Silk",
        hatId = "hat_pascal_pal",
        colorId = "color_sundrop_silk",
        fxId = "fx_sundrop_petals",
        primarySwatch = Color(0xFFBE185D),
        accentSwatch = Color(0xFFF59E0B)
    ),
    AureliaBannerLook(
        label = "Butterfly Dusk",
        hatId = "hat_floral_braid_crown",
        colorId = "color_twilight_lagoon",
        fxId = GameCatalog.AURELIA_THEME_LANTERN_NIGHT_ID,
        primarySwatch = Color(0xFF312E81),
        accentSwatch = Color(0xFFFBBF24)
    )
)

private data class ReleasedWishLantern(
    val id: Int,
    val startXFraction: Float,
    val driftAmplitude: Float,
    val scale: Float
)

/**
 * Sky-lantern festival promo overlay for Aurelia (Dec 15 – Jan 15).
 * Includes parallax background lanterns, interactive lantern launches on tap,
 * and a 3-look outfit preview switcher.
 */
@Composable
fun LimitedAureliaPromoDialog(
    visible: Boolean,
    daysLeft: Int,
    hapticsEnabled: Boolean,
    onOpenStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(180))
    ) {
        val haptic = LocalHapticFeedback.current
        var previewTrickNonce by remember { mutableIntStateOf(0) }
        var lookIndex by remember { mutableIntStateOf(0) }
        var lanternsReleased by remember { mutableIntStateOf(0) }
        val activeLook = aureliaPreviewLooks[lookIndex]
        val castPulse = remember { Animatable(1f) }
        val activeLanterns = remember { mutableStateListOf<Pair<ReleasedWishLantern, Animatable<Float, *>>>() }
        val isStarted = rememberIsLifecycleStarted()
        val aurelia = remember { GameCatalog.getMascotById(GameCatalog.AURELIA_MASCOT_ID) }
        val formattedPrice = remember(aurelia.costCoins) { "%,d".format(aurelia.costCoins) }

        LaunchedEffect(visible) {
            if (visible) {
                delay(180)
                SoundEffectEngine.playMascotJoy(variant = 2, mascotId = GameCatalog.AURELIA_MASCOT_ID)
            }
        }

        LaunchedEffect(previewTrickNonce) {
            if (previewTrickNonce <= 0) return@LaunchedEffect
            castPulse.snapTo(0f)
            castPulse.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        }

        // Launch a new rising wish-lantern whenever tapped
        LaunchedEffect(lanternsReleased) {
            if (lanternsReleased <= 0) return@LaunchedEffect
            val item = ReleasedWishLantern(
                id = lanternsReleased,
                startXFraction = 0.42f + ((lanternsReleased * 37) % 17) / 100f,
                driftAmplitude = if (lanternsReleased % 2 == 0) 24f else -24f,
                scale = 1.15f + (lanternsReleased % 3) * 0.18f
            )
            val progress = Animatable(0f)
            val entry = item to progress
            activeLanterns.add(entry)
            progress.animateTo(1f, tween(durationMillis = 2800, easing = FastOutSlowInEasing))
            activeLanterns.remove(entry)
        }

        val orbitPhaseState: State<Float>
        val glowPhaseState: State<Float>
        val sheenPhaseState: State<Float>
        if (isStarted) {
            val infinite = rememberInfiniteTransition(label = "aurelia_festival_ambient")
            orbitPhaseState = infinite.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 22_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "aurelia_orbit"
            )
            glowPhaseState = infinite.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3_400, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "aurelia_glow"
            )
            sheenPhaseState = infinite.animateFloat(
                initialValue = -0.35f,
                targetValue = 1.35f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2_800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "aurelia_cta_sheen"
            )
        } else {
            orbitPhaseState = remember { mutableFloatStateOf(0.18f) }
            glowPhaseState = remember { mutableFloatStateOf(0.5f) }
            sheenPhaseState = remember { mutableFloatStateOf(0.5f) }
        }

        val headerBadgeText = if (GameCatalog.AURELIA_ENFORCE_SCHEDULE_DATES) {
            "${daysLeft}D LEFT · ${GameCatalog.AURELIA_EVENT_DATE_LABEL}"
        } else {
            GameCatalog.AURELIA_EVENT_DATE_LABEL
        }

        val archShape = RoundedCornerShape(
            topStart = 184.dp,
            topEnd = 184.dp,
            bottomStart = 32.dp,
            bottomEnd = 32.dp
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val nightHarbor = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF070211),
                            0.38f to Color(0xFF160830),
                            0.72f to Color(0xFF281042),
                            0.90f to Color(0xFF3A1638),
                            1.00f to Color(0xFF0E051A)
                        )
                    )
                    val horizonGlow = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFF59E0B).copy(alpha = 0.22f),
                            Color(0xFFC084FC).copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.78f),
                        radius = size.width * 0.90f
                    )
                    onDrawBehind {
                        drawRect(brush = nightHarbor)
                        drawRect(brush = horizonGlow)
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            // FULL-SCREEN MULTI-DEPTH SKY LANTERN HARBOR & MOONLIT CASTLE SILHOUETTES
            val starX = remember { floatArrayOf(0.08f, 0.16f, 0.28f, 0.41f, 0.57f, 0.72f, 0.84f, 0.93f, 0.12f, 0.88f, 0.34f, 0.64f) }
            val starY = remember { floatArrayOf(0.08f, 0.17f, 0.06f, 0.11f, 0.07f, 0.15f, 0.09f, 0.22f, 0.32f, 0.36f, 0.25f, 0.28f) }
            val farX = remember { floatArrayOf(0.07f, 0.16f, 0.27f, 0.39f, 0.62f, 0.74f, 0.85f, 0.93f, 0.11f, 0.89f, 0.48f, 0.55f) }
            val farOff = remember { floatArrayOf(0.08f, 0.52f, 0.24f, 0.78f, 0.15f, 0.62f, 0.36f, 0.88f, 0.43f, 0.71f, 0.31f, 0.94f) }
            val silhouettePath = remember { Path() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val orbitPhase = orbitPhaseState.value
                val glowPhase = glowPhaseState.value
                for (i in starX.indices) {
                    val twinkle = 0.35f + 0.65f * ((sin((orbitPhase * 6.283 + i * 1.4)) + 1.0) * 0.5).toFloat()
                    drawCircle(
                        color = Color(0xFFFFFBEB).copy(alpha = 0.60f * twinkle),
                        radius = (1.2f + (i % 3) * 0.5f).dp.toPx(),
                        center = Offset(size.width * starX[i], size.height * starY[i])
                    )
                }

                // Far depth layer: glowing lanterns drifting through the entire dark night sky
                for (i in farX.indices) {
                    val p = (orbitPhase * 1.45f + farOff[i]) % 1f
                    val lx = size.width * farX[i] + sin((p * 2 * PI + i).toDouble()).toFloat() * 10.dp.toPx()
                    val ly = size.height * (0.94f - p * 0.96f)
                    val fade = when {
                        p < 0.12f -> p / 0.12f
                        p > 0.85f -> (1f - p) / 0.15f
                        else -> 1f
                    }.coerceIn(0f, 1f)
                    drawFestivalLantern(
                        center = Offset(lx, ly),
                        scale = 0.55f + (i % 3) * 0.14f,
                        alpha = fade * 0.72f
                    )
                }

                // Distant harbor silhouette & warm water reflection ripples along bottom edge
                val waterY = size.height * 0.89f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF190A30).copy(alpha = 0.65f), Color(0xFF080212)),
                        startY = waterY,
                        endY = size.height
                    ),
                    topLeft = Offset(0f, waterY),
                    size = Size(size.width, size.height - waterY)
                )
                silhouettePath.apply {
                    reset()
                    moveTo(0f, waterY + 2f)
                    lineTo(0f, waterY - 26.dp.toPx())
                    lineTo(size.width * 0.08f, waterY - 18.dp.toPx())
                    lineTo(size.width * 0.12f, waterY - 56.dp.toPx())
                    lineTo(size.width * 0.15f, waterY - 82.dp.toPx())
                    lineTo(size.width * 0.18f, waterY - 56.dp.toPx())
                    lineTo(size.width * 0.23f, waterY - 22.dp.toPx())
                    lineTo(size.width * 0.35f, waterY - 8.dp.toPx())
                    lineTo(size.width * 0.68f, waterY - 10.dp.toPx())
                    lineTo(size.width * 0.82f, waterY - 30.dp.toPx())
                    lineTo(size.width * 0.90f, waterY - 20.dp.toPx())
                    lineTo(size.width, waterY - 34.dp.toPx())
                    lineTo(size.width, waterY + 2f)
                    close()
                }
                drawPath(path = silhouettePath, color = Color(0xFF0E041E).copy(alpha = 0.90f))

                for (r in 0 until 5) {
                    val ry = waterY + (10 + r * 9).dp.toPx()
                    val halfW = (62 - r * 8).dp.toPx() * (0.9f + 0.1f * glowPhase)
                    drawLine(
                        color = Color(0xFFFBBF24).copy(alpha = 0.22f - r * 0.03f),
                        start = Offset(size.width * 0.5f - halfW, ry),
                        end = Offset(size.width * 0.5f + halfW, ry),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // MAIN AIRY ARCHWAY POSTER
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(
                        dampingRatio = 0.76f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(240)),
                exit = scaleOut(targetScale = 0.95f, animationSpec = tween(140)) + fadeOut(tween(140))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 388.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // UNCLUTTERED ARCHED TOWER WINDOW POSTER
                    Surface(
                        shape = archShape,
                        color = Color(0xFF140729).copy(alpha = 0.88f),
                        border = BorderStroke(
                            width = 1.4.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFEF08A).copy(alpha = 0.88f),
                                    Color(0xFFF59E0B).copy(alpha = 0.48f),
                                    Color(0xFFC084FC).copy(alpha = 0.26f),
                                    Color(0xFFFDE68A).copy(alpha = 0.36f)
                                )
                            )
                        ),
                        shadowElevation = 24.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 26.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .testTag("aurelia_promo_popup")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawWithCache {
                                    val innerSky = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.00f to Color(0xFF1C0A3B).copy(alpha = 0.92f),
                                            0.35f to Color(0xFF33145C).copy(alpha = 0.88f),
                                            0.62f to Color(0xFF210C40).copy(alpha = 0.92f),
                                            1.00f to Color(0xFF100522).copy(alpha = 0.96f)
                                        )
                                    )
                                    val sunSpotlight = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFFFBEB).copy(alpha = 0.24f),
                                            Color(0xFFFDE047).copy(alpha = 0.26f),
                                            Color(0xFFF59E0B).copy(alpha = 0.14f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.30f),
                                        radius = size.width * 0.68f
                                    )
                                    onDrawBehind {
                                        drawRect(brush = innerSky)
                                        drawRect(brush = sunSpotlight)
                                    }
                                }
                        ) {
                            // Ethereal Sunburst + Rising Sky Lanterns + Interactive Wish Lanterns
                            val nearX = remember { floatArrayOf(0.14f, 0.86f, 0.24f, 0.76f, 0.10f, 0.90f) }
                            val nearOff = remember { floatArrayOf(0.12f, 0.38f, 0.65f, 0.84f, 0.48f, 0.05f) }
                            val nearScales = remember { floatArrayOf(1.12f, 1.04f, 0.82f, 0.90f, 0.72f, 0.76f) }
                            val rayPath = remember { Path() }
                            val sparklePath = remember { Path() }
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val orbitPhase = orbitPhaseState.value
                                val glowPhase = glowPhaseState.value
                                val heroCenter = Offset(size.width * 0.5f, size.height * 0.305f)
                                val balconyY = size.height * 0.495f

                                // Subtle golden astrolabe halo behind Aurelia
                                val ringR = size.width * (0.37f + glowPhase * 0.014f)
                                drawCircle(
                                    color = Color(0xFFFDE68A).copy(alpha = 0.16f + glowPhase * 0.06f),
                                    radius = ringR,
                                    center = heroCenter,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                drawCoronaSunburst(
                                    center = heroCenter,
                                    radius = ringR * 1.05f,
                                    rotationRad = orbitPhase * 2f * PI.toFloat(),
                                    color = Color(0xFFFBBF24).copy(alpha = 0.18f),
                                    strokeWidth = 1.1.dp.toPx(),
                                    rayPath = rayPath
                                )
                                drawBloomingSunLotus(
                                    center = heroCenter,
                                    radius = ringR * 0.62f,
                                    bloomOpen = 0.88f + 0.10f * glowPhase,
                                    rotationDeg = -orbitPhase * 120f,
                                    alpha = 0.22f,
                                    flicker = 0.90f + 0.10f * glowPhase
                                )

                                // Soft golden horizon glow under Aurelia's dress
                                val sillW = size.width * 0.68f
                                val sillH = 28.dp.toPx()
                                drawOval(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFDE047).copy(alpha = 0.36f + glowPhase * 0.10f),
                                            Color(0xFFA855F7).copy(alpha = 0.12f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.5f, balconyY),
                                        radius = sillW * 0.54f
                                    ),
                                    topLeft = Offset(size.width * 0.5f - sillW * 0.5f, balconyY - sillH * 0.5f),
                                    size = Size(sillW, sillH)
                                )

                                // Ambient drifting lanterns inside the arch sky
                                for (i in nearX.indices) {
                                    val p = (orbitPhase * 2.1f + nearOff[i]) % 1f
                                    val lx = size.width * nearX[i] + sin((p * 2 * PI + i * 1.1).toDouble()).toFloat() * 7.dp.toPx()
                                    val ly = size.height * (0.54f - p * 0.48f)
                                    val alpha = when {
                                        p < 0.15f -> p / 0.15f
                                        p > 0.78f -> (1f - p) / 0.22f
                                        else -> 1f
                                    }.coerceIn(0f, 1f)
                                    drawFestivalLantern(
                                        center = Offset(lx, ly),
                                        scale = nearScales[i],
                                        alpha = alpha * (0.88f + 0.12f * glowPhase)
                                    )
                                }

                                // User-Triggered Interactive Wish Lanterns launching upward from Aurelia!
                                activeLanterns.forEach { (wish, anim) ->
                                    val p = anim.value.coerceIn(0f, 1f)
                                    val lx = size.width * wish.startXFraction +
                                        sin((p * PI * 2.5).toDouble()).toFloat() * wish.driftAmplitude.dp.toPx()
                                    val ly = balconyY - p * (size.height * 0.50f)
                                    val alpha = if (p > 0.75f) (1f - p) / 0.25f else 1f
                                    drawFestivalLantern(
                                        center = Offset(lx, ly),
                                        scale = wish.scale * (0.85f + 0.35f * p),
                                        alpha = alpha
                                    )
                                }

                                // Interactive golden sundrop burst ring when tapping Aurelia
                                val burst = castPulse.value
                                if (burst < 0.99f) {
                                    val fade = (1f - burst).coerceIn(0f, 1f)
                                    val waveR = size.width * (0.14f + burst * 0.42f)
                                    drawCircle(
                                        color = Color(0xFFFDE047).copy(alpha = 0.88f * fade),
                                        radius = waveR,
                                        center = heroCenter,
                                        style = Stroke(width = (3.dp.toPx() * fade).coerceAtLeast(1f))
                                    )
                                    for (k in 0 until 10) {
                                        val ang = k * (PI / 5.0) + burst * 0.9
                                        val sx = heroCenter.x + cos(ang).toFloat() * waveR
                                        val sy = heroCenter.y + sin(ang).toFloat() * waveR
                                        drawSunSparkle(
                                            center = Offset(sx, sy),
                                            radius = (5.5.dp.toPx() * fade).coerceAtLeast(1.5f),
                                            color = if (k % 2 == 0) {
                                                Color(0xFFFFFBEB).copy(alpha = 0.95f * fade)
                                            } else {
                                                Color(0xFFFBBF24).copy(alpha = 0.90f * fade)
                                            },
                                            path = sparklePath
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // 1. WHISPERED UNBOXED DATE LINE AT PEAK OF ARCH
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(1.dp)
                                            .background(Color(0xFFFDE68A).copy(alpha = 0.50f))
                                    )
                                    Text(
                                        text = headerBadgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.4.sp
                                        ),
                                        color = Color(0xFFFDE68A).copy(alpha = 0.92f),
                                        maxLines = 1
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(1.dp)
                                            .background(Color(0xFFFDE68A).copy(alpha = 0.50f))
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                // 2. MASSIVE UNOBSTRUCTED AURELIA CENTERPIECE
                                Box(
                                    modifier = Modifier
                                        .size(244.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            previewTrickNonce++
                                            lanternsReleased++
                                            if (hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            SoundEffectEngine.playMascotJoy(
                                                variant = previewTrickNonce,
                                                mascotId = GameCatalog.AURELIA_MASCOT_ID
                                            )
                                        }
                                        .testTag("aurelia_promo_preview_tap"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MascotAvatar2D(
                                        mascotId = GameCatalog.AURELIA_MASCOT_ID,
                                        mood = if (previewTrickNonce > 0) PipMood.CHEER else PipMood.IDLE,
                                        hatId = activeLook.hatId,
                                        colorId = activeLook.colorId,
                                        fxId = activeLook.fxId,
                                        size = 236.dp,
                                        animated = true,
                                        trickNonce = previewTrickNonce
                                    )
                                }

                                // Unboxed airy whisper prompt (launches a lantern on tap too)
                                Row(
                                    modifier = Modifier
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            previewTrickNonce++
                                            lanternsReleased++
                                            if (hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            SoundEffectEngine.playMascotJoy(
                                                variant = previewTrickNonce,
                                                mascotId = GameCatalog.AURELIA_MASCOT_ID
                                            )
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("aurelia_promo_release_lantern"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE047).copy(alpha = 0.85f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    AnimatedContent(
                                        targetState = lanternsReleased,
                                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                        label = "lantern_counter_text"
                                    ) { count ->
                                        Text(
                                            text = if (count == 0) {
                                                "Tap Aurelia to release a butterfly"
                                            } else {
                                                "$count Solar ${if (count == 1) "Butterfly" else "Butterflies"} Released"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = 0.3.sp
                                            ),
                                            color = Color(0xFFFDE68A).copy(alpha = 0.82f),
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // 3. HERO TITLE — CLEAN GOLD DISPLAY TYPOGRAPHY
                                Text(
                                    text = "Aurelia",
                                    style = TextStyle(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 44.sp,
                                        lineHeight = 46.sp,
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFFFFFFFF),
                                                Color(0xFFFEF08A),
                                                Color(0xFFFBBF24)
                                            )
                                        )
                                    ),
                                    maxLines = 1
                                )

                                Spacer(Modifier.height(6.dp))

                                // ONE CLEAN UNBOXED HIGHLIGHT LINE
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = "+25% Rewards",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(0xFFFDE047),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "·",
                                        color = Color(0xFFC084FC).copy(alpha = 0.7f),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "All Equip",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Color(0xFFE9D5FF),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "·",
                                        color = Color(0xFFC084FC).copy(alpha = 0.7f),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "2 UI Themes",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(0xFF5EEAD4),
                                        maxLines = 1
                                    )
                                }

                                Spacer(Modifier.height(16.dp))

                                // 4. SLEEK JEWEL OUTFIT ORBS (NO TEXT BOX CLUTTER!)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    aureliaPreviewLooks.forEachIndexed { idx, look ->
                                        val selected = idx == lookIndex
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    lookIndex = idx
                                                    previewTrickNonce++
                                                    if (hapticsEnabled) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    SoundEffectEngine.playMascotJoy(
                                                        variant = idx + 3,
                                                        mascotId = GameCatalog.AURELIA_MASCOT_ID
                                                    )
                                                }
                                                .testTag("aurelia_look_pill_$idx"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.Transparent,
                                                border = BorderStroke(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) {
                                                        Color(0xFFFDE047)
                                                    } else {
                                                        Color.White.copy(alpha = 0.28f)
                                                    }
                                                ),
                                                shadowElevation = if (selected) 8.dp else 0.dp,
                                                modifier = Modifier.size(if (selected) 36.dp else 28.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .drawWithCache {
                                                            val orbBrush = Brush.linearGradient(
                                                                colors = listOf(look.primarySwatch, look.accentSwatch)
                                                            )
                                                            onDrawBehind {
                                                                drawCircle(brush = orbBrush)
                                                            }
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(16.dp))

                                // Action button
                                Surface(
                                    onClick = {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        SoundEffectEngine.playMascotJoy(
                                            variant = 0,
                                            mascotId = GameCatalog.AURELIA_MASCOT_ID
                                        )
                                        onOpenStudio()
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.2.dp, Color(0xFFFFFBEB).copy(alpha = 0.90f)),
                                    shadowElevation = 14.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("aurelia_promo_open_studio")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .drawWithCache {
                                                val baseGold = Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color(0xFFF59E0B),
                                                        Color(0xFFFDE047),
                                                        Color(0xFFFBBF24)
                                                    )
                                                )
                                                val sheenBand = Brush.linearGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        Color.White.copy(alpha = 0.45f),
                                                        Color.Transparent
                                                    ),
                                                    start = Offset(-size.width * 0.22f, 0f),
                                                    end = Offset(size.width * 0.12f, size.height)
                                                )
                                                onDrawBehind {
                                                    drawRect(brush = baseGold)
                                                    val sweepX = size.width * sheenPhaseState.value
                                                    translate(left = sweepX) {
                                                        drawRect(
                                                            brush = sheenBand,
                                                            topLeft = Offset(-size.width * 0.24f, 0f),
                                                            size = Size(size.width * 0.40f, size.height)
                                                        )
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "GET IN STUDIO",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = BricolageFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.8.sp
                                                ),
                                                color = Color(0xFF271042),
                                                maxLines = 1
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = Color(0xFF230E3D).copy(alpha = 0.92f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.MonetizationOn,
                                                        contentDescription = null,
                                                        tint = Color(0xFFFDE047),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = formattedPrice,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontWeight = FontWeight.ExtraBold
                                                        ),
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                Text(
                                    "Once unlocked, Aurelia stays yours. You can unlock her gear even after the event ends.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            SoundEffectEngine.playTap()
                                            onDismiss()
                                        }
                                        .padding(horizontal = 16.dp)
                                        .testTag("aurelia_promo_later"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Maybe later",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = Color(0xFFD8B4FE).copy(alpha = 0.68f)
                                    )
                                }
                            }
                        }
                    }

                    // CLEAN FLOATING DISMISS BUTTON CLEAR OF HEADER TEXT
                    IconButton(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onDismiss()
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                            .testTag("aurelia_promo_close")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF1F0C38).copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.55f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Aurelia limited event banner",
                                    tint = Color(0xFFFFFBEB),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCoronaSunburst(
    center: Offset,
    radius: Float,
    rotationRad: Float,
    color: Color,
    strokeWidth: Float,
    rayPath: Path = Path()
) {
    val rayCount = 16
    val innerR = radius * 0.56f
    for (i in 0 until rayCount) {
        val angle = rotationRad + i * (2f * PI.toFloat() / rayCount)
        val isMajor = i % 2 == 0
        val tipR = if (isMajor) radius else radius * 0.80f
        val halfSpread = if (isMajor) 0.10f else 0.06f
        val leftBase = Offset(
            center.x + cos(angle - halfSpread) * innerR,
            center.y + sin(angle - halfSpread) * innerR
        )
        val tip = Offset(
            center.x + cos(angle) * tipR,
            center.y + sin(angle) * tipR
        )
        val rightBase = Offset(
            center.x + cos(angle + halfSpread) * innerR,
            center.y + sin(angle + halfSpread) * innerR
        )
        rayPath.apply {
            reset()
            moveTo(leftBase.x, leftBase.y)
            lineTo(tip.x, tip.y)
            lineTo(rightBase.x, rightBase.y)
        }
        drawPath(path = rayPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawFestivalLantern(
    center: Offset,
    scale: Float,
    alpha: Float
) {
    // Renders a luminous flapping solar butterfly for Aurelia's Solstice Blossom showcase
    val flapWave = (0.35f + 0.65f * ((sin((center.y * 0.08 + center.x * 0.03).toDouble()) + 1.0) * 0.5)).toFloat()
    val heading = if ((center.x.toInt() and 1) == 0) -16f else 16f
    drawSolarButterfly(
        center = center,
        sizeUnit = 13.dp.toPx() * scale,
        wingFlap = flapWave,
        headingDeg = heading,
        primaryColor = Color(0xFFFBBF24),
        accentColor = Color(0xFFFFFBEB),
        alpha = alpha,
        softBokeh = scale < 0.72f
    )
}

private fun DrawScope.drawSunSparkle(
    center: Offset,
    radius: Float,
    color: Color,
    path: Path = Path()
) {
    val inner = radius * 0.28f
    path.apply {
        reset()
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}
