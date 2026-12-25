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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.data.model.GameCatalog
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Limited-time character promo overlay for Freya (Lunar Rider).
 * Shown up to 3 times on app open until owned.
 */
@Composable
fun LimitedFrostPromoDialog(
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
        enter = fadeIn(tween(240)),
        exit = fadeOut(tween(160))
    ) {
        val haptic = LocalHapticFeedback.current
        var previewTrickNonce by remember { mutableIntStateOf(0) }
        val castPulse = remember { Animatable(1f) }
        val isStarted = rememberIsLifecycleStarted()

        LaunchedEffect(previewTrickNonce) {
            if (previewTrickNonce <= 0) return@LaunchedEffect
            castPulse.snapTo(0f)
            castPulse.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }

        val orbitPhaseState: State<Float>
        val auroraPhaseState: State<Float>
        if (isStarted) {
            val infinite = rememberInfiniteTransition(label = "frost_splash_ambient")
            orbitPhaseState = infinite.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 16_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "frost_sigil_orbit"
            )
            auroraPhaseState = infinite.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 4_000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "frost_aurora_glow"
            )
        } else {
            orbitPhaseState = remember { mutableFloatStateOf(0.15f) }
            auroraPhaseState = remember { mutableFloatStateOf(0.5f) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF020712).copy(alpha = 0.84f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(
                        dampingRatio = 0.74f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(220)),
                exit = scaleOut(targetScale = 0.94f, animationSpec = tween(140)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 384.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Floating game-style dismiss button cleanly above the top-right corner of the poster
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("frost_promo_close")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0D1E36).copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.50f)),
                                shadowElevation = 8.dp,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close limited event banner",
                                        tint = Color(0xFFE0F2FE),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Event poster card
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color(0xFF040D1E),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFBAE6FD).copy(alpha = 0.85f),
                                    Color(0xFF38BDF8).copy(alpha = 0.55f),
                                    Color(0xFF2DD4BF).copy(alpha = 0.45f),
                                    Color(0xFFFDE68A).copy(alpha = 0.65f)
                                )
                            )
                        ),
                        shadowElevation = 24.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .testTag("frost_promo_popup")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawWithCache {
                                    val deepSky = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.00f to Color(0xFF051329),
                                            0.30f to Color(0xFF0C2D54),
                                            0.56f to Color(0xFF0A2444),
                                            0.78f to Color(0xFF061326),
                                            1.00f to Color(0xFF040B18)
                                        )
                                    )
                                    val spotlightCone = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF67E8F9).copy(alpha = 0.36f),
                                            Color(0xFF38BDF8).copy(alpha = 0.16f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.34f),
                                        radius = size.width * 0.66f
                                    )
                                    val diagonalSlash = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0xFF2DD4BF).copy(alpha = 0.14f),
                                            Color(0xFF7DD3FC).copy(alpha = 0.18f),
                                            Color.Transparent
                                        ),
                                        start = Offset(0f, size.height * 0.08f),
                                        end = Offset(size.width, size.height * 0.48f)
                                    )
                                    val vignetteBottom = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.52f to Color.Transparent,
                                            0.72f to Color(0xFF040B18).copy(alpha = 0.78f),
                                            1.0f to Color(0xFF030812)
                                        )
                                    )
                                    val inset = 9.dp.toPx()
                                    val cornerLen = 14.dp.toPx()
                                    val cornerColor = Color(0xFF7DD3FC).copy(alpha = 0.55f)
                                    val innerStroke = Stroke(width = 0.8.dp.toPx())
                                    val bracketStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                    val topLeftBracket = Path().apply {
                                        moveTo(inset, inset + cornerLen)
                                        lineTo(inset, inset)
                                        lineTo(inset + cornerLen, inset)
                                    }
                                    val topRightBracket = Path().apply {
                                        moveTo(size.width - inset - cornerLen, inset)
                                        lineTo(size.width - inset, inset)
                                        lineTo(size.width - inset, inset + cornerLen)
                                    }
                                    val bottomLeftBracket = Path().apply {
                                        moveTo(inset, size.height - inset - cornerLen)
                                        lineTo(inset, size.height - inset)
                                        lineTo(inset + cornerLen, size.height - inset)
                                    }
                                    val bottomRightBracket = Path().apply {
                                        moveTo(size.width - inset - cornerLen, size.height - inset)
                                        lineTo(size.width - inset, size.height - inset)
                                        lineTo(size.width - inset, size.height - inset - cornerLen)
                                    }

                                    onDrawBehind {
                                        drawRect(brush = deepSky)
                                        drawRect(brush = diagonalSlash)
                                        drawRect(brush = spotlightCone)
                                        drawRect(brush = vignetteBottom)

                                        // Subtle inner game-poster ornamental frame & crystal corner brackets
                                        drawRoundRect(
                                            color = Color(0xFFA5F3FC).copy(alpha = 0.14f),
                                            topLeft = Offset(inset, inset),
                                            size = Size(size.width - inset * 2f, size.height - inset * 2f),
                                            cornerRadius = CornerRadius(18.dp.toPx()),
                                            style = innerStroke
                                        )
                                        drawPath(topLeftBracket, color = cornerColor, style = bracketStroke)
                                        drawPath(topRightBracket, color = cornerColor, style = bracketStroke)
                                        drawPath(bottomLeftBracket, color = cornerColor, style = bracketStroke)
                                        drawPath(bottomRightBracket, color = cornerColor, style = bracketStroke)
                                    }
                                }
                        ) {
                            // Animated Crystalline Summoning Sigil, Perspective Rune Pedestal & Rising Ice Shards
                            val shardScratchPath = remember { Path() }
                            val shardX = remember { floatArrayOf(0.14f, 0.24f, 0.77f, 0.86f, 0.20f, 0.82f) }
                            val shardOffsets = remember { floatArrayOf(0.05f, 0.42f, 0.22f, 0.68f, 0.81f, 0.50f) }
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val orbitPhase = orbitPhaseState.value
                                val auroraPhase = auroraPhaseState.value
                                val heroCenter = Offset(size.width * 0.5f, size.height * 0.34f)
                                val pedestalCenter = Offset(size.width * 0.5f, size.height * 0.50f)

                                // Rotating aurora prism mandala halo behind Freya
                                val sigilRadius = size.width * (0.34f + auroraPhase * 0.02f)
                                drawCircle(
                                    color = Color(0xFF5EEAD4).copy(alpha = 0.18f + auroraPhase * 0.08f),
                                    radius = sigilRadius,
                                    center = heroCenter,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                drawAuroraPrismMandala(
                                    center = heroCenter,
                                    radius = sigilRadius * 0.96f,
                                    rotationDeg = orbitPhase * 360f,
                                    primaryColor = Color(0xFF5EEAD4).copy(alpha = 0.24f),
                                    accentColor = Color(0xFFC084FC).copy(alpha = 0.20f),
                                    strokeWidth = 1.4.dp.toPx()
                                )
                                drawAuroraPrismMandala(
                                    center = heroCenter,
                                    radius = sigilRadius * 0.58f,
                                    rotationDeg = -orbitPhase * 360f + 30f,
                                    primaryColor = Color(0xFF38BDF8).copy(alpha = 0.24f),
                                    accentColor = Color(0xFFF472B6).copy(alpha = 0.18f),
                                    strokeWidth = 1.1.dp.toPx()
                                )

                                // Perspective glowing glacial summoning pedestal beneath Freya
                                val pedW = size.width * 0.60f
                                val pedH = 30.dp.toPx()
                                drawOval(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF67E8F9).copy(alpha = 0.38f + auroraPhase * 0.10f),
                                            Color(0xFF0284C7).copy(alpha = 0.12f),
                                            Color.Transparent
                                        ),
                                        center = pedestalCenter,
                                        radius = pedW * 0.55f
                                    ),
                                    topLeft = Offset(pedestalCenter.x - pedW * 0.5f, pedestalCenter.y - pedH * 0.5f),
                                    size = Size(pedW, pedH)
                                )
                                drawOval(
                                    color = Color(0xFF7DD3FC).copy(alpha = 0.42f),
                                    topLeft = Offset(pedestalCenter.x - pedW * 0.44f, pedestalCenter.y - pedH * 0.38f),
                                    size = Size(pedW * 0.88f, pedH * 0.76f),
                                    style = Stroke(width = 1.2.dp.toPx())
                                )
                                drawOval(
                                    color = Color(0xFFE0F2FE).copy(alpha = 0.32f),
                                    topLeft = Offset(pedestalCenter.x - pedW * 0.28f, pedestalCenter.y - pedH * 0.22f),
                                    size = Size(pedW * 0.56f, pedH * 0.44f),
                                    style = Stroke(width = 0.9.dp.toPx())
                                )

                                // Gently rising luminous diamond ice shards around the stage
                                for (i in shardX.indices) {
                                    val p = (orbitPhase * 2f + shardOffsets[i]) % 1f
                                    val sx = size.width * shardX[i] + sin((p * 2 * PI + i).toDouble()).toFloat() * 7.dp.toPx()
                                    val sy = size.height * (0.52f - p * 0.38f)
                                    val alpha = when {
                                        p < 0.15f -> p / 0.15f
                                        p > 0.80f -> (1f - p) / 0.20f
                                        else -> 1f
                                    }.coerceIn(0f, 1f)
                                    val r = (3.2f + (i % 2) * 1.8f).dp.toPx()
                                    shardScratchPath.rewind()
                                    shardScratchPath.moveTo(sx, sy - r * 1.45f)
                                    shardScratchPath.lineTo(sx + r * 0.85f, sy)
                                    shardScratchPath.lineTo(sx, sy + r * 1.45f)
                                    shardScratchPath.lineTo(sx - r * 0.85f, sy)
                                    shardScratchPath.close()
                                    drawPath(
                                        path = shardScratchPath,
                                        color = if (i % 2 == 0) {
                                            Color(0xFFBAE6FD).copy(alpha = 0.72f * alpha)
                                        } else {
                                            Color(0xFF5EEAD4).copy(alpha = 0.62f * alpha)
                                        }
                                    )
                                }

                                // Interactive frost rune shockwave when user taps Freya
                                val burst = castPulse.value
                                if (burst < 0.99f) {
                                    val fade = (1f - burst).coerceIn(0f, 1f)
                                    val ringR = size.width * (0.16f + burst * 0.38f)
                                    drawCircle(
                                        color = Color(0xFFBAE6FD).copy(alpha = 0.82f * fade),
                                        radius = ringR,
                                        center = heroCenter,
                                        style = Stroke(width = (3.dp.toPx() * fade).coerceAtLeast(1f))
                                    )
                                    for (k in 0 until 6) {
                                        val ang = k * (PI / 3.0) + burst * 0.85
                                        val px = heroCenter.x + cos(ang).toFloat() * ringR
                                        val py = heroCenter.y + sin(ang).toFloat() * ringR
                                        drawFacetedPrism(
                                            center = Offset(px, py),
                                            radius = (8.dp.toPx() * fade).coerceAtLeast(2f),
                                            rotationDeg = burst * 180f + k * 30f,
                                            alpha = 0.92f * fade
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // 1. Regal Game Event Header Crest (Ornamental Lines + Countdown)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(1.dp)
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(Color.Transparent, Color(0xFF67E8F9).copy(alpha = 0.7f))
                                                )
                                            )
                                    )
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFF67E8F9),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "LIMITED EVENT · ${daysLeft}D LEFT",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.1.sp
                                            ),
                                            color = Color(0xFFE0F2FE),
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(1.dp)
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(Color(0xFF67E8F9).copy(alpha = 0.7f), Color.Transparent)
                                                )
                                            )
                                    )
                                }

                                Spacer(Modifier.height(10.dp))

                                // 2. Massive Live Character Centerpiece (Tap to fly with Orbit!)
                                Box(
                                    modifier = Modifier
                                        .size(214.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            previewTrickNonce++
                                            if (hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            SoundEffectEngine.playMascotJoy(
                                                variant = previewTrickNonce,
                                                mascotId = GameCatalog.FROST_QUEEN_MASCOT_ID
                                            )
                                        }
                                        .testTag("frost_promo_preview_tap"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MascotAvatar2D(
                                        mascotId = GameCatalog.FROST_QUEEN_MASCOT_ID,
                                        mood = PipMood.IDLE,
                                        hatId = "hat_none",
                                        colorId = "color_default",
                                        fxId = "fx_frost_blizzard",
                                        size = 204.dp,
                                        animated = true,
                                        trickNonce = previewTrickNonce
                                    )
                                }

                                Spacer(Modifier.height(6.dp))

                                // 3. Five-Star Rarity Crest
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    repeat(5) { idx ->
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(if (idx == 2) 17.dp else 14.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                // Title
                                Text(
                                    text = "FREYA",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 38.sp,
                                        letterSpacing = 3.sp
                                    ),
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )

                                Text(
                                    text = "Lunar Rider",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = Color(0xFF67E8F9),
                                    textAlign = TextAlign.Center
                                )

                                Spacer(Modifier.height(14.dp))

                                // Event stats bar
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF0A1D36).copy(alpha = 0.88f),
                                    border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.30f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color(0xFF5EEAD4),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "+25% All Rewards",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = Color(0xFFE0F2FE)
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(14.dp)
                                                .background(Color(0xFF38BDF8).copy(alpha = 0.35f))
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color(0xFF7DD3FC),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Lunar Flight Gear",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = Color(0xFFE0F2FE)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(16.dp))

                                // Unlock CTA button with coin cost
                                Surface(
                                    onClick = {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        SoundEffectEngine.playMascotJoy(
                                            variant = 0,
                                            mascotId = GameCatalog.FROST_QUEEN_MASCOT_ID
                                        )
                                        onOpenStudio()
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.2.dp, Color(0xFFE0F2FE).copy(alpha = 0.85f)),
                                    shadowElevation = 10.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("frost_promo_open_studio")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color(0xFF22D3EE),
                                                        Color(0xFF67E8F9),
                                                        Color(0xFF38BDF8)
                                                    )
                                                )
                                            )
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "EXPLORE IN STUDIO",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = BricolageFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.8.sp
                                                ),
                                                color = Color(0xFF041426)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = Color(0xFF041A33).copy(alpha = 0.88f)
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
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "6,000",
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

                                Spacer(Modifier.height(10.dp))

                                Text(
                                    text = "Aurora Night UI included. Keep Freya forever and unlock her gear even after the event ends.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF7DD3FC).copy(alpha = 0.78f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
