package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-channel animation rig enabling genuinely distinct physics, secondary props,
 * and coordinated parallel choreography for each of the 6 mascots.
 */
internal class MascotMotionRig {
    val jumpAnim = Animatable(0f)       // vertical lift (positive = up)
    val shiftXAnim = Animatable(0f)     // horizontal offset fraction of canvas width
    val tiltAnim = Animatable(0f)       // rotation in degrees
    val scaleXAnim = Animatable(1f)     // horizontal squash/stretch
    val scaleYAnim = Animatable(1f)     // vertical squash/stretch
    val extraPoseAnim = Animatable(0f)  // 0..1 mascot-specific secondary pose (yuzu toss, ear-copter, wing spread, etc.)
    val burstProgress = Animatable(1f)  // 0..1 trick particle burst (1f = inactive)

    suspend fun snapToNeutral() {
        jumpAnim.snapTo(0f)
        shiftXAnim.snapTo(0f)
        tiltAnim.snapTo(0f)
        scaleXAnim.snapTo(1f)
        scaleYAnim.snapTo(1f)
        extraPoseAnim.snapTo(0f)
        burstProgress.snapTo(1f)
    }

    suspend fun settleToNeutral() = coroutineScope {
        launch { jumpAnim.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)) }
        launch { shiftXAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
        launch {
            val cur = tiltAnim.value
            val normalized = ((cur % 360f) + 360f) % 360f
            val shortest = if (normalized > 180f) normalized - 360f else normalized
            tiltAnim.snapTo(shortest)
            tiltAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
        }
        launch { scaleXAnim.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessMedium)) }
        launch { scaleYAnim.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessMedium)) }
        launch { extraPoseAnim.animateTo(0f, tween(180, easing = FastOutSlowInEasing)) }
    }
}

/**
 * Plays a species-matched tap animation for the selected mascot, then returns cleanly
 * to the neutral pose and resets [onMoodChange] to null so eyes return to normal.
 */
internal suspend fun playMascotSignatureTrick(
    mascotId: String,
    trickIndex: Int,
    rig: MascotMotionRig,
    onMoodChange: (PipMood?) -> Unit
) {
    rig.snapToNeutral()
    rig.burstProgress.snapTo(0f)

    when (mascotId) {
        // 1. Rook (Spark Raccoon): electric dashes & agile flips
        "mascot_pip" -> when (trickIndex % 4) {
            0 -> {
                // Volt Zig-Zag Dash: crouch -> fast electric dash left-right -> snap back
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.scaleXAnim.animateTo(1.16f, tween(80)) }
                    launch { rig.scaleYAnim.animateTo(0.84f, tween(80)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(110)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(600, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(0.94f, tween(70))
                        rig.scaleYAnim.animateTo(1.08f, tween(70))
                    }
                    launch {
                        rig.shiftXAnim.animateTo(-0.14f, tween(85, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.15f, tween(105, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(-0.08f, tween(90, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-14f, tween(85))
                        rig.tiltAnim.animateTo(15f, tween(105))
                        rig.tiltAnim.animateTo(-7f, tween(90))
                        rig.tiltAnim.animateTo(0f, tween(110))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.55f, tween(110))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.52f))
                    }
                }
            }
            1 -> {
                // Thunder Front-Flip: agile crouch -> crisp 360° somersault -> bouncy squash landing
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.scaleXAnim.animateTo(1.18f, tween(90)) }
                    launch { rig.scaleYAnim.animateTo(0.80f, tween(90)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(560, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(180)) }
                    launch {
                        rig.scaleXAnim.animateTo(0.88f, tween(110))
                        delay(260)
                        rig.scaleXAnim.animateTo(1.14f, tween(90))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.50f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.15f, tween(110))
                        delay(260)
                        rig.scaleYAnim.animateTo(0.86f, tween(90))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.50f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.38f, tween(210, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(410, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                }
            }
            2 -> {
                // Turbo Tail-Whirl & Double Spark Hop
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(640, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(140)) }
                    launch {
                        repeat(2) { i ->
                            rig.jumpAnim.animateTo(0.95f + i * 0.2f, tween(135, easing = FastOutSlowInEasing))
                            rig.jumpAnim.animateTo(0f, tween(135, easing = FastOutSlowInEasing))
                        }
                    }
                    launch {
                        for (deg in listOf(-10f, 10f, -8f, 8f, 0f)) {
                            rig.tiltAnim.animateTo(deg, tween(105))
                        }
                    }
                }
            }
            else -> {
                // Playful Raccoon Pounce Pop
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.scaleXAnim.animateTo(1.22f, tween(150, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleYAnim.animateTo(0.76f, tween(150, easing = FastOutSlowInEasing)) }
                    launch { rig.tiltAnim.animateTo(-10f, tween(150)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(520, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(120)) }
                    launch {
                        rig.jumpAnim.animateTo(1.35f, spring(dampingRatio = 0.44f, stiffness = Spring.StiffnessMedium))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.86f, tween(120))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.48f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.18f, tween(120))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.48f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(8f, tween(140))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.55f))
                    }
                }
            }
        }

        // 2. Mochi (Cloud Bunny): squishy bounce, ear-copter hover & cloud drift
        "mascot_mochi" -> when (trickIndex % 4) {
            0 -> {
                // Ear-Copter Levitation: rapidly flaps long ears to float up, sways gently, drifts down!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(760, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(130))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(220))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.32f, tween(300, easing = FastOutSlowInEasing))
                        delay(180)
                        rig.jumpAnim.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.shiftXAnim.animateTo(-0.08f, tween(220, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.08f, tween(260, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-9f, tween(220))
                        rig.tiltAnim.animateTo(9f, tween(260))
                        rig.tiltAnim.animateTo(0f, tween(240))
                    }
                }
            }
            1 -> {
                // Squishy Marshmallow Boing (jelly squash-and-stretch)
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(640, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(1.28f, tween(130, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(0.80f, tween(140, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1.12f, tween(120, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.72f, tween(130, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1.24f, tween(140, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(0.88f, tween(120, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        delay(120)
                        rig.jumpAnim.animateTo(0.85f, tween(150, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.50f))
                    }
                }
            }
            2 -> {
                // Dreamy Cloud Cradle Sway (blissful closed happy eyes & gentle dreamy rock)
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(700, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(0.75f, tween(200)) }
                    launch {
                        rig.jumpAnim.animateTo(0.75f, tween(260, easing = FastOutSlowInEasing))
                        delay(180)
                        rig.jumpAnim.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
                    }
                    launch {
                        for (deg in listOf(-17f, 17f, -11f, 11f, 0f)) {
                            rig.tiltAnim.animateTo(deg, tween(130, easing = FastOutSlowInEasing))
                        }
                    }
                }
            }
            else -> {
                // Triple Bunny Hop (3 rhythmic escalating bunny hops!)
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(680, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(0.85f, tween(150)) }
                    launch {
                        val heights = listOf(0.55f, 0.85f, 1.25f)
                        val shifts = listOf(-0.07f, 0.07f, 0f)
                        heights.forEachIndexed { idx, h ->
                            launch { rig.shiftXAnim.animateTo(shifts[idx], tween(120)) }
                            rig.scaleYAnim.animateTo(1.12f, tween(90))
                            rig.jumpAnim.animateTo(h, tween(110, easing = FastOutSlowInEasing))
                            rig.jumpAnim.animateTo(0f, tween(105, easing = FastOutSlowInEasing))
                            rig.scaleYAnim.animateTo(0.88f, tween(60))
                            rig.scaleYAnim.animateTo(1f, tween(60))
                        }
                    }
                }
            }
        }

        // 3. Kibo (Scholar Owl): head-cock, wing-flap hover & spin
        "mascot_kibo" -> when (trickIndex % 4) {
            0 -> {
                // Curious Owl Head-Cock (-24° hold -> +24° hold -> center, eyes open)
                onMoodChange(null)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(760, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(160)) } // spectacle glint!
                    launch {
                        rig.tiltAnim.animateTo(-24f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
                        delay(150)
                        rig.tiltAnim.animateTo(24f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
                        delay(140)
                        onMoodChange(PipMood.CHEER)
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.06f, tween(140))
                        delay(380)
                        rig.scaleYAnim.animateTo(1f, tween(160))
                    }
                }
            }
            1 -> {
                // Eureka Wing-Flap Hover: spreads owl wings wide & hovers with golden star-eyes
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(720, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(130))
                        delay(380)
                        rig.extraPoseAnim.animateTo(0f, tween(200))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.25f, tween(220, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.02f, tween(120, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.28f, tween(120, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
                    }
                }
            }
            2 -> {
                // Scholarly Bow & Proud Chest Puff
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(640, easing = LinearEasing)) }
                    launch {
                        // Dignified dip
                        rig.scaleYAnim.animateTo(0.84f, tween(160, easing = FastOutSlowInEasing))
                        delay(90)
                        // Proud tall rise
                        rig.scaleYAnim.animateTo(1.14f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium))
                        delay(120)
                        rig.scaleYAnim.animateTo(1f, tween(180))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.10f, tween(160))
                        delay(90)
                        rig.scaleXAnim.animateTo(0.95f, tween(160))
                        delay(120)
                        rig.scaleXAnim.animateTo(1f, tween(180))
                    }
                    launch {
                        rig.tiltAnim.animateTo(11f, tween(160))
                        delay(90)
                        rig.tiltAnim.animateTo(-4f, tween(160))
                        rig.tiltAnim.animateTo(0f, tween(160))
                    }
                    launch {
                        delay(200)
                        rig.extraPoseAnim.animateTo(1f, tween(180))
                    }
                }
            }
            else -> {
                // Starlight Insight Hover-Turn (graceful 360° wing-assisted pirouette)
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(660, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(160)) }
                    launch {
                        rig.jumpAnim.animateTo(1.10f, tween(200, easing = FastOutSlowInEasing))
                        delay(180)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(460, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                }
            }
        }


        // 5. Byte (8-Bit Arcade Bot): quantized steps, glitch warp & 90-deg spins
        "mascot_bloop" -> when (trickIndex % 4) {
            0 -> {
                // 8-Bit Warp Glitch: crisp discrete pixel-snaps left/right + equalizer visor!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(600, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(80)) }
                    launch {
                        for (dx in listOf(-0.14f, 0.14f, -0.09f, 0.08f, 0f)) {
                            rig.shiftXAnim.snapTo(dx)
                            delay(85)
                        }
                    }
                    launch {
                        for (sy in listOf(1.12f, 0.90f, 1.08f, 0.94f, 1f)) {
                            rig.scaleYAnim.snapTo(sy)
                            delay(85)
                        }
                    }
                }
            }
            1 -> {
                // Retro Arcade Power-Up Stomp Jump (snappy stepped NES jump arc!)
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(600, easing = LinearEasing)) }
                    launch {
                        // Crisp 8-bit frame steps
                        rig.scaleXAnim.snapTo(1.16f); rig.scaleYAnim.snapTo(0.84f)
                        delay(70)
                        rig.scaleXAnim.snapTo(0.92f); rig.scaleYAnim.snapTo(1.10f)
                        rig.jumpAnim.snapTo(0.70f)
                        delay(80)
                        rig.jumpAnim.snapTo(1.35f)
                        delay(120)
                        rig.jumpAnim.snapTo(0.65f)
                        delay(75)
                        rig.jumpAnim.snapTo(0f)
                        rig.scaleXAnim.snapTo(1.22f); rig.scaleYAnim.snapTo(0.78f)
                        delay(90)
                        rig.scaleXAnim.snapTo(1f); rig.scaleYAnim.snapTo(1f)
                    }
                }
            }
            2 -> {
                // Robot Antenna Radar Ping: stiff mechanical tilt ticks + square neon sonar wave
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(660, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(120)) }
                    launch {
                        for (deg in listOf(-12f, 0f, 12f, 0f, -6f, 0f)) {
                            rig.tiltAnim.snapTo(deg)
                            delay(95)
                        }
                    }
                }
            }
            else -> {
                // Quantized 90° Bit-Spin (snaps 90° -> 180° -> 270° -> 360° mid-air!)
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(620, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.snapTo(0.85f)
                        delay(85)
                        rig.tiltAnim.snapTo(90f)
                        rig.jumpAnim.snapTo(1.20f)
                        delay(95)
                        rig.tiltAnim.snapTo(180f)
                        delay(95)
                        rig.tiltAnim.snapTo(270f)
                        rig.jumpAnim.snapTo(0.85f)
                        delay(95)
                        rig.tiltAnim.snapTo(0f)
                        rig.jumpAnim.snapTo(0f)
                        rig.scaleXAnim.snapTo(1.16f); rig.scaleYAnim.snapTo(0.84f)
                        delay(80)
                        rig.scaleXAnim.snapTo(1f); rig.scaleYAnim.snapTo(1f)
                    }
                }
            }
        }

        // 6. Lumi (Starlight Axolotl): aquatic figure-8, pulse bloom & barrel roll
        "mascot_astro" -> when (trickIndex % 4) {
            0 -> {
                // Aquatic Figure-8 Swim Glide (fluid sweeping horizontal + vertical wave with joyful smile!)
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(780, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(180)) }
                    launch {
                        rig.shiftXAnim.animateTo(0.13f, tween(210, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(-0.13f, tween(280, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.95f, tween(210, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.45f, tween(140, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.05f, tween(150, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.tiltAnim.animateTo(14f, tween(210, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(-14f, tween(280, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    }
                }
            }
            1 -> {
                // Bioluminescent Pulse Bloom (curls in then expands radiantly with flared gills & star-eyes)
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(700, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(0.84f, tween(150, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1.18f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                        delay(120)
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.84f, tween(150, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1.18f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                        delay(120)
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        delay(130)
                        rig.extraPoseAnim.animateTo(1f, tween(180))
                        rig.jumpAnim.animateTo(0.65f, tween(200, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                }
            }
            2 -> {
                // Starlight Aquatic Barrel-Roll
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(680, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(160)) }
                    launch {
                        rig.jumpAnim.animateTo(1.18f, tween(240, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-360f, tween(520, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                }
            }
            else -> {
                // Gill-Flutter Buoyant Double Bob
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(680, easing = LinearEasing)) }
                    launch { rig.extraPoseAnim.animateTo(1f, tween(120)) }
                    launch {
                        repeat(2) {
                            rig.jumpAnim.animateTo(0.85f, tween(155, easing = FastOutSlowInEasing))
                            rig.jumpAnim.animateTo(0.15f, tween(145, easing = FastOutSlowInEasing))
                        }
                        rig.jumpAnim.animateTo(0f, tween(140, easing = FastOutSlowInEasing))
                    }
                    launch {
                        for (deg in listOf(-10f, 10f, -8f, 8f, 0f)) {
                            rig.tiltAnim.animateTo(deg, tween(120, easing = FastOutSlowInEasing))
                        }
                    }
                }
            }
        }

        // 7. Freya (Frost Queen): 8 tap animations
        "mascot_frost_queen" -> when (trickIndex % 8) {
            0 -> {
                // 1. Glacial Spiral Twirl: graceful ascending 360° ice-skater pirouette with cape billow!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(820, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.25f, tween(260, easing = FastOutSlowInEasing))
                        delay(200)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(560, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                }
            }
            1 -> {
                // 2. Aurora Levitation Flourish: serene float lift + blazing crystalline mandala bloom!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(880, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(0.92f, tween(140, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1.06f, tween(220, easing = FastOutSlowInEasing))
                        delay(180)
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.08f, tween(140, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(0.96f, tween(220, easing = FastOutSlowInEasing))
                        delay(180)
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.40f, tween(300, easing = FastOutSlowInEasing))
                        delay(240)
                        onMoodChange(PipMood.CHEER)
                        rig.extraPoseAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessLow))
                    }
                }
            }
            2 -> {
                // 3. Diamond Frost Waltz: silky sweeping figure-8 glacial glide with trailing crystals!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(860, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(0.95f, tween(160))
                        delay(460)
                        rig.extraPoseAnim.animateTo(0f, tween(200))
                    }
                    launch {
                        rig.shiftXAnim.animateTo(-0.14f, tween(220, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.14f, tween(290, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.92f, tween(220, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.45f, tween(140, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.08f, tween(150, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-14f, tween(220, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(14f, tween(290, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                }
            }
            3 -> {
                // 4. Snowstorm Finale: graceful gather -> radiant snowflake shockwave!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.scaleXAnim.animateTo(1.12f, tween(130, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleYAnim.animateTo(0.88f, tween(130, easing = FastOutSlowInEasing)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(820, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(150))
                        delay(380)
                        rig.extraPoseAnim.animateTo(0f, tween(220))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.92f, tween(140))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.12f, tween(140))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.32f, spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMediumLow))
                        onMoodChange(PipMood.CHEER)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                    }
                }
            }
            4 -> {
                // 5. Twin Ice-Spire Summon: regal conjure dip -> soaring spire rise!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.scaleYAnim.animateTo(0.86f, tween(120, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleXAnim.animateTo(1.09f, tween(120, easing = FastOutSlowInEasing)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(860, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
                        delay(470)
                        rig.extraPoseAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.14f, tween(160, easing = FastOutSlowInEasing))
                        delay(200)
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.64f))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.93f, tween(160, easing = FastOutSlowInEasing))
                        delay(200)
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.64f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.18f, tween(220, easing = FastOutSlowInEasing))
                        delay(240)
                        onMoodChange(PipMood.CHEER)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-7f, tween(150))
                        rig.tiltAnim.animateTo(7f, tween(190))
                        rig.tiltAnim.animateTo(0f, tween(220))
                    }
                }
            }
            5 -> {
                // 6. Borealis Curtain Sweep: rhythmic overhead northern-lights weave left -> zenith -> right!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(150))
                        delay(520)
                        rig.extraPoseAnim.animateTo(0f, tween(220))
                    }
                    launch {
                        rig.shiftXAnim.animateTo(-0.11f, tween(210, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.11f, tween(280, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(-0.05f, tween(180, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.tiltAnim.animateTo(16f, tween(210, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(-16f, tween(280, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(6f, tween(180, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.85f, tween(260, easing = FastOutSlowInEasing))
                        delay(260)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                }
            }
            6 -> {
                // 7. Royal Frost Curtsy & Star Shower: graceful royal dip followed by joyful starlit hop!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.scaleYAnim.animateTo(0.87f, tween(200, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1.08f, tween(180, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.10f, tween(200, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(0.95f, tween(180, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-13f, tween(200, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(12f, tween(220, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        delay(190)
                        rig.extraPoseAnim.animateTo(0.95f, tween(150))
                        rig.jumpAnim.animateTo(1.12f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow))
                        delay(140)
                        rig.extraPoseAnim.animateTo(0f, tween(200))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.70f))
                    }
                }
            }
            else -> {
                // 8. Crystal Prism Supernova: double frost heartbeat -> radiant zenith lattice shatter!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch {
                        rig.scaleXAnim.animateTo(1.08f, tween(95))
                        rig.scaleXAnim.animateTo(0.94f, tween(95))
                        rig.scaleXAnim.animateTo(1.11f, tween(105))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.92f, tween(95))
                        rig.scaleYAnim.animateTo(1.06f, tween(95))
                        rig.scaleYAnim.animateTo(0.89f, tween(105))
                    }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(130))
                        delay(480)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.92f, tween(140))
                        rig.scaleXAnim.animateTo(1.04f, tween(200))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.13f, tween(140))
                        rig.scaleYAnim.animateTo(0.98f, tween(200))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.44f, tween(260, easing = FastOutSlowInEasing))
                        delay(260)
                        onMoodChange(PipMood.CHEER)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-360f, tween(600, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                }
            }
        }

        // 8. Aurelia (Sun-Lantern Princess): 8 tap choreographies
        "mascot_aurelia" -> when (trickIndex % 8) {
            0 -> {
                // 1. Sky-Lantern Release: gentle curtsy dip -> graceful lift opening palms toward the night sky
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.jumpAnim.animateTo(-0.14f, tween(130, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleYAnim.animateTo(0.93f, tween(130, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleXAnim.animateTo(1.06f, tween(130, easing = FastOutSlowInEasing)) }
                    launch { rig.tiltAnim.animateTo(-7f, tween(130, easing = FastOutSlowInEasing)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.76f, tween(300, easing = FastOutSlowInEasing))
                        delay(120)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.96f, tween(220, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.70f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.05f, tween(220, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.70f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(9f, tween(280, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
                    }
                }
            }
            1 -> {
                // 2. Sundrop Lagoon Splash & Hair Glow: dipped splash -> luminous golden Sundrop surge
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(880, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(-0.22f, tween(160, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.64f, tween(240, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.08f, tween(160, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(0.96f, tween(220, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.92f, tween(160, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1.06f, tween(220, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
                    }
                }
            }
            2 -> {
                // 3. Mural Paintbrush Flourish: rhythmic figure-8 sway brushing magenta & gold arcs across the air
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(-0.12f, tween(210, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.12f, tween(270, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-13f, tween(210, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(13f, tween(270, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.45f, tween(250, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                }
            }
            3 -> {
                // 4. Companion Double-Hop & Petal Toss: double hop while the shoulder companion flips & flicks tongue
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(860, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.42f, tween(160, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.06f, tween(140, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.56f, tween(180, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.90f, tween(110))
                        rig.scaleYAnim.animateTo(1.07f, tween(170))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.70f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(9f, tween(200, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(-7f, tween(220, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(0.95f, tween(220, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                }
            }
            4 -> {
                // 5. Royal Sundrop Pirouette: smooth airborne 360° waltz spin flaring her gown skirt & golden mane!
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.68f, tween(250, easing = FastOutSlowInEasing))
                        delay(280L)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(640, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
                    }
                }
            }
            5 -> {
                // 6. Wildflower Braid Lasso Swing: joyful double pendulum arc swinging her flower-woven braid
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(860, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(0.11f, tween(200, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(-0.11f, tween(260, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(12f, tween(200, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(-12f, tween(260, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(-0.90f, tween(200, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0.95f, tween(260, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    }
                }
            }
            6 -> {
                // 7. Sun-Crest Wish Rise: luminous upward poise lifting her lantern into a sacred Corona Sun Halo
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(880, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(-0.07f, tween(180, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.08f, tween(240, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.80f, tween(280, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-8f, tween(180, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(9f, tween(240, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                }
            }
            else -> {
                // 8. Grand Lantern Festival Finale: buoyant royal leap + 360° festival spin + sky lantern burst!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.scaleXAnim.animateTo(1.08f, tween(110, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleYAnim.animateTo(0.90f, tween(110, easing = FastOutSlowInEasing)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(960, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.92f, tween(280, easing = FastOutSlowInEasing))
                        delay(260L)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.94f, tween(180, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1.05f, tween(240, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.08f, tween(180, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(0.96f, tween(240, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-360f, tween(640, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
                    }
                }
            }
        }

        // 9. Solenne (Stained-Glass Lantern): stained-glass prism choreography
        "mascot_solenne" -> when (trickIndex % 8) {
            0, 4 -> {
                // 1. Cathedral Rose Window Flare: majestic slow skyward arch lifting the stained-glass lantern
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                        delay(280)
                        rig.extraPoseAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.84f, tween(320, easing = FastOutSlowInEasing))
                        delay(200)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.07f, tween(260, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
                    }
                }
            }
            1, 5 -> {
                // 2. Cloisonné Sunbeam Sweep: graceful stained-glass pendulum glide across diagonal cathedral rays
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(880, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(-0.08f, tween(240, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.08f, tween(280, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-9f, tween(240, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(9f, tween(280, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(0.85f, tween(240, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
                    }
                }
            }
            2, 6 -> {
                // 3. Art Nouveau Hair-Crescent Swirl: smooth 360° stained-glass mandala pirouette
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.95f, tween(280, easing = FastOutSlowInEasing))
                        delay(200)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(620, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(400, easing = FastOutSlowInEasing))
                    }
                }
            }
            else -> {
                // 4. Stained-Glass Solstice Benediction: reverent bow -> radiant cathedral rose bloom
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(940, easing = LinearEasing)) }
                    launch {
                        rig.scaleYAnim.animateTo(0.90f, tween(160, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1.10f, tween(240, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.08f, tween(160, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(0.94f, tween(240, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        delay(140)
                        rig.extraPoseAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.05f, tween(240, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                }
            }
        }

        // 10. Chibi Lantern Painter: bouncy hops, paintbrush sweeps & spin leaps
        "mascot_lyra" -> when (trickIndex % 8) {
            0, 4 -> {
                // 1. Chibi Double Braid-Bounce & Sun-Crest Brush Swipe: energetic squash -> double hop + wide brush sweep!
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(780, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(140, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(-0.7f, tween(180, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0.9f, tween(180, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    }
                    launch {
                        for (h in listOf(0.92f, 0.12f, 1.32f, 0f)) {
                            rig.jumpAnim.animateTo(h, tween(155, easing = FastOutSlowInEasing))
                        }
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.22f, tween(100))
                        rig.scaleXAnim.animateTo(0.84f, tween(120))
                        rig.scaleXAnim.animateTo(1.14f, tween(110))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.78f, tween(100))
                        rig.scaleYAnim.animateTo(1.20f, tween(120))
                        rig.scaleYAnim.animateTo(0.86f, tween(110))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMedium))
                    }
                }
            }
            1, 5 -> {
                // 2. Tower Mural Zig-Zag Paint Dash: zippy left-right painter dash splattering rainbow paint!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(760, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(-0.15f, tween(150, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.15f, tween(190, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(-0.08f, tween(150, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-16f, tween(150))
                        rig.tiltAnim.animateTo(16f, tween(190))
                        rig.tiltAnim.animateTo(-9f, tween(150))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.55f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(150))
                        delay(260)
                        rig.extraPoseAnim.animateTo(0f, tween(220))
                    }
                }
            }
            2, 6 -> {
                // 3. Spin Leap: bouncy 360° cartwheel-spin with twin braids flaring
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(740, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(1.38f, tween(210, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(460, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(180))
                        rig.extraPoseAnim.animateTo(0f, tween(260))
                    }
                }
            }
            else -> {
                // 4. Star-Jump Ta-Da Pose: crouch -> sky-high star jump
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.scaleXAnim.animateTo(1.26f, tween(120)) }
                    launch { rig.scaleYAnim.animateTo(0.74f, tween(120)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(800, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(0.84f, tween(130))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.45f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.22f, tween(130))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.45f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(1.42f, spring(dampingRatio = 0.44f, stiffness = Spring.StiffnessMedium))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(180))
                        delay(220)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
        }

        // 11. Gondola Enchantress: floating hair levitation & gondola wave motion
        "mascot_seraphina" -> when (trickIndex % 8) {
            0, 4 -> {
                // 1. Sundrop Incantation Levitation: floating hair corona rises while gondola rocks on a golden wave
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(940, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                        delay(280)
                        rig.extraPoseAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.92f, tween(340, easing = FastOutSlowInEasing))
                        delay(180)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.06f, tween(280, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
                    }
                }
            }
            1, 5 -> {
                // 2. Royal Gondola Lagoon Wave: gentle rolling boat rock left-right across starlit water ripples
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(0.11f, tween(250, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(-0.11f, tween(290, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.tiltAnim.animateTo(10f, tween(250, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(-10f, tween(290, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.48f, tween(240, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(-0.14f, tween(240, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(0.9f, tween(250, easing = FastOutSlowInEasing))
                        rig.extraPoseAnim.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
                    }
                }
            }
            2, 6 -> {
                // 3. Miracle Flower Healing Pulse: double golden heartbeat pulse expanding bioluminescent hair streams
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(0.92f, tween(130))
                        rig.scaleXAnim.animateTo(1.10f, tween(200, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(0.96f, tween(140))
                        rig.scaleXAnim.animateTo(1.08f, tween(180))
                        rig.scaleXAnim.animateTo(1f, tween(220))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.92f, tween(130))
                        rig.scaleYAnim.animateTo(1.10f, tween(200, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(0.96f, tween(140))
                        rig.scaleYAnim.animateTo(1.08f, tween(180))
                        rig.scaleYAnim.animateTo(1f, tween(220))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(220))
                        delay(340)
                        rig.extraPoseAnim.animateTo(0f, tween(280))
                    }
                }
            }
            else -> {
                // 4. Starlit Lagoon Ascension: serene gondola glide & floating lantern reflection bloom
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(940, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.86f, tween(300, easing = FastOutSlowInEasing))
                        delay(200)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-7f, tween(240, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(7f, tween(260, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                        delay(220)
                        rig.extraPoseAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                }
            }
        }

        // 12. Ella (Midnight Princess): 8 ballroom dances & starlight reveals
        "mascot_cinderella" -> when (trickIndex % 8) {
            0 -> {
                // 1. Royal Waltz 360° Pirouette: poised plié curtsy prep -> buoyant soaring 360° gown spin -> soft landing
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(880, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                        delay(340)
                        rig.extraPoseAnim.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.12f, tween(95, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(0.92f, tween(140, easing = FastOutSlowInEasing))
                        delay(260)
                        rig.scaleXAnim.animateTo(1.08f, tween(100))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.88f, tween(95, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1.10f, tween(140, easing = FastOutSlowInEasing))
                        delay(260)
                        rig.scaleYAnim.animateTo(0.92f, tween(100))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(-0.10f, tween(95, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.05f, tween(250, easing = FastOutSlowInEasing))
                        delay(160)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        delay(95)
                        rig.tiltAnim.animateTo(360f, tween(560, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                }
            }
            1 -> {
                // 2. Deep Ballroom Curtsy: sweeping skirt-wide curtsy dip (-0.18f) -> graceful gleaming rise
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(820, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(1.18f, tween(180, easing = FastOutSlowInEasing))
                        delay(230)
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.83f, tween(180, easing = FastOutSlowInEasing))
                        delay(230)
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(-0.18f, tween(180, easing = FastOutSlowInEasing))
                        delay(210)
                        rig.jumpAnim.animateTo(0.20f, tween(170, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.64f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-11f, tween(180, easing = FastOutSlowInEasing))
                        delay(200)
                        rig.tiltAnim.animateTo(4f, tween(150))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(160))
                        delay(300)
                        rig.extraPoseAnim.animateTo(0f, tween(260))
                    }
                }
            }
            2 -> {
                // 3. Starlight Leap: plie crouch prep -> high balletic leap (1.42f) -> gentle sway
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
                        delay(340)
                        rig.extraPoseAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.jumpAnim.animateTo(-0.14f, tween(105, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.42f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
                        delay(90)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.14f, tween(105))
                        rig.scaleXAnim.animateTo(0.89f, tween(130))
                        delay(220)
                        rig.scaleXAnim.animateTo(1.12f, tween(110))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.56f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.86f, tween(105))
                        rig.scaleYAnim.animateTo(1.15f, tween(130))
                        delay(220)
                        rig.scaleYAnim.animateTo(0.89f, tween(110))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.56f))
                    }
                    launch {
                        delay(110)
                        rig.tiltAnim.animateTo(-7f, tween(140))
                        rig.tiltAnim.animateTo(7f, tween(170))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.65f))
                    }
                }
            }
            3 -> {
                // 4. 11:59 Midnight XII Suspension: serene levitation + clock pendulum poise
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(960, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(1.16f, tween(310, easing = FastOutSlowInEasing))
                        delay(300)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(240))
                        delay(380)
                        rig.extraPoseAnim.animateTo(0f, tween(280))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-8f, tween(220, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(8f, tween(260, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.06f, tween(280))
                        delay(280)
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.65f))
                    }
                }
            }
            4 -> {
                // 5. Pumpkin Carriage 3/4 Waltz: flowing 3-beat ballroom sweep (-0.15f -> +0.15f -> 0f) with bouncy gown billow
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(-0.15f, tween(185, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.15f, tween(250, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-12f, tween(185, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(12f, tween(250, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.68f, tween(165, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.20f, tween(145, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.76f, tween(165, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.10f, tween(180))
                        rig.scaleXAnim.animateTo(1.04f, tween(200))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(160))
                        delay(380)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
            5 -> {
                // 6. Fairy Wand Ribbon Twirl: dainty anticipation -> counter-clockwise (-360°) wand spin + curtsy finish
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(860, easing = LinearEasing)) }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(150))
                        delay(340)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                    launch {
                        rig.jumpAnim.animateTo(-0.08f, tween(80))
                        rig.jumpAnim.animateTo(0.92f, tween(220, easing = FastOutSlowInEasing))
                        delay(170)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        delay(80)
                        rig.tiltAnim.animateTo(-360f, tween(550, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                }
            }
            6 -> {
                // 7. Crystal Slipper Double Heel-Click: crisp two-beat ballet hop clicking crystal heels mid-air!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(840, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(-0.10f, tween(80))
                        rig.jumpAnim.animateTo(0.88f, tween(155, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.18f, tween(135, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.28f, tween(165, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-10f, tween(150))
                        rig.tiltAnim.animateTo(10f, tween(170))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.10f, tween(80))
                        rig.scaleXAnim.animateTo(0.93f, tween(150))
                        rig.scaleXAnim.animateTo(1.10f, tween(130))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.58f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(140))
                        delay(380)
                        rig.extraPoseAnim.animateTo(0f, tween(220))
                    }
                }
            }
            else -> {
                // 8. Stroke-of-Midnight Grand Finale: double anticipation -> sky-high 360° spin + full gown bloom
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(1020, easing = LinearEasing)) }
                    launch {
                        rig.scaleXAnim.animateTo(1.18f, tween(110, easing = FastOutSlowInEasing))
                        rig.scaleXAnim.animateTo(0.88f, tween(140, easing = FastOutSlowInEasing))
                        delay(260)
                        rig.scaleXAnim.animateTo(1.10f, tween(110))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.56f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.82f, tween(110, easing = FastOutSlowInEasing))
                        rig.scaleYAnim.animateTo(1.16f, tween(140, easing = FastOutSlowInEasing))
                        delay(260)
                        rig.scaleYAnim.animateTo(0.90f, tween(110))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.56f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(-0.14f, tween(110, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(1.46f, spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMediumLow))
                        delay(200)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        delay(110)
                        rig.tiltAnim.animateTo(360f, tween(580, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(180))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(280))
                    }
                }
            }
        }

        // 9. Sun Wukong (Great Sage Monkey King): 8 acrobatic martial-arts & cloud choreographies!
        "mascot_wukong" -> when (trickIndex % 8) {
            0 -> {
                // 1. Jindouyun Somersault Cloud Flip: deep martial crouch -> explosive 360-degree mid-air somersault!
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.jumpAnim.animateTo(-0.20f, tween(110, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleYAnim.animateTo(0.84f, tween(110, easing = FastOutSlowInEasing)) }
                    launch { rig.scaleXAnim.animateTo(1.14f, tween(110, easing = FastOutSlowInEasing)) }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(880, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(1.42f, spring(dampingRatio = 0.44f, stiffness = Spring.StiffnessMediumLow))
                        delay(180)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.90f, tween(160))
                        delay(260)
                        rig.scaleXAnim.animateTo(1.08f, tween(110))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.58f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.14f, tween(160))
                        delay(260)
                        rig.scaleYAnim.animateTo(0.91f, tween(110))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.58f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-360f, tween(560, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(150))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
            1 -> {
                // 2. Ruyi Jingu Bang Expand & Slam: dramatic overhead vault -> heavy golden pillar ground impact!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(1.18f, tween(240, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(-0.18f, tween(130, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.24f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.14f, tween(240))
                        rig.scaleYAnim.animateTo(0.80f, tween(130))
                        rig.scaleYAnim.animateTo(1.06f, tween(130))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.90f, tween(240))
                        rig.scaleXAnim.animateTo(1.18f, tween(130))
                        rig.scaleXAnim.animateTo(0.96f, tween(130))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-16f, tween(220))
                        rig.tiltAnim.animateTo(14f, tween(140))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(160))
                        delay(440)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
            2 -> {
                // 3. 72 Transformations Clone Dash: rapid lightning-fast zig-zag cloud dashes!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(860, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(-0.22f, tween(120, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.22f, tween(150, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(-0.14f, tween(130, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-20f, tween(120))
                        rig.tiltAnim.animateTo(20f, tween(150))
                        rig.tiltAnim.animateTo(-12f, tween(130))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.60f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.58f, tween(140))
                        rig.jumpAnim.animateTo(0.22f, tween(140))
                        rig.jumpAnim.animateTo(0.72f, tween(150))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(120))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(220))
                    }
                }
            }
            3 -> {
                // 4. Fiery Golden Eyes (Huoyan Jinjing): intense hovering focus -> blazing golden pulse!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(900, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.62f, tween(260, easing = FastOutSlowInEasing))
                        delay(280)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(1.09f, tween(180))
                        rig.scaleXAnim.animateTo(0.95f, tween(160))
                        rig.scaleXAnim.animateTo(1.06f, tween(160))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.09f, tween(180))
                        rig.scaleYAnim.animateTo(0.95f, tween(160))
                        rig.scaleYAnim.animateTo(1.06f, tween(160))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(180))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
            4 -> {
                // 5. Havoc in Heaven Whirlwind: high-speed staff tornado spin with heroic lean!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.96f, tween(220, easing = FastOutSlowInEasing))
                        delay(340)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(480, easing = LinearEasing))
                        rig.tiltAnim.snapTo(0f)
                        rig.tiltAnim.animateTo(12f, tween(120))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(120))
                        delay(500)
                        rig.extraPoseAnim.animateTo(0f, tween(220))
                    }
                }
            }
            5 -> {
                // 6. Peach Garden Leap: playful triple acrobatic monkey-king bounce!
                onMoodChange(PipMood.CHEER)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(0.76f, tween(150, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.05f, tween(110))
                        rig.jumpAnim.animateTo(1.02f, tween(160, easing = FastOutSlowInEasing))
                        rig.jumpAnim.animateTo(0.08f, tween(110))
                        rig.jumpAnim.animateTo(1.24f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.64f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-14f, tween(160))
                        rig.tiltAnim.animateTo(15f, tween(190))
                        rig.tiltAnim.animateTo(-10f, tween(160))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(0.9f, tween(180))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
            6 -> {
                // 7. Dragon Palace Tidal Surge: sweeping figure-8 cloud surf across the jade wave!
                onMoodChange(PipMood.VICTORY)
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(920, easing = LinearEasing)) }
                    launch {
                        rig.shiftXAnim.animateTo(-0.18f, tween(200, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0.18f, tween(260, easing = FastOutSlowInEasing))
                        rig.shiftXAnim.animateTo(0f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.tiltAnim.animateTo(-16f, tween(200, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(16f, tween(260, easing = FastOutSlowInEasing))
                        rig.tiltAnim.animateTo(0f, spring(dampingRatio = 0.65f))
                    }
                    launch {
                        rig.jumpAnim.animateTo(0.45f, tween(180))
                        rig.jumpAnim.animateTo(0.95f, tween(240))
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.64f))
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(180))
                        delay(420)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
            else -> {
                // 8. Great Sage Ascension Finale: double power pulse -> soaring 360° golden supernova!
                onMoodChange(PipMood.FEVER)
                coroutineScope {
                    launch {
                        rig.scaleXAnim.animateTo(1.12f, tween(95))
                        rig.scaleXAnim.animateTo(0.92f, tween(95))
                        rig.scaleXAnim.animateTo(1.14f, tween(105))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(0.88f, tween(95))
                        rig.scaleYAnim.animateTo(1.08f, tween(95))
                        rig.scaleYAnim.animateTo(0.86f, tween(105))
                    }
                }
                coroutineScope {
                    launch { rig.burstProgress.animateTo(1f, tween(960, easing = LinearEasing)) }
                    launch {
                        rig.jumpAnim.animateTo(1.52f, spring(dampingRatio = 0.44f, stiffness = Spring.StiffnessMediumLow))
                        delay(260)
                        onMoodChange(PipMood.VICTORY)
                        rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rig.scaleXAnim.animateTo(0.90f, tween(150))
                        delay(260)
                        rig.scaleXAnim.animateTo(1.06f, tween(120))
                        rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.scaleYAnim.animateTo(1.16f, tween(150))
                        delay(260)
                        rig.scaleYAnim.animateTo(0.94f, tween(120))
                        rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.62f))
                    }
                    launch {
                        rig.tiltAnim.animateTo(360f, tween(560, easing = FastOutSlowInEasing))
                        rig.tiltAnim.snapTo(0f)
                    }
                    launch {
                        rig.extraPoseAnim.animateTo(1f, tween(140))
                        delay(520)
                        rig.extraPoseAnim.animateTo(0f, tween(240))
                    }
                }
            }
        }

        else -> {
            // Safe fallback
            onMoodChange(PipMood.CHEER)
            coroutineScope {
                launch { rig.burstProgress.animateTo(1f, tween(520, easing = LinearEasing)) }
                launch {
                    rig.jumpAnim.animateTo(1.1f, spring(dampingRatio = 0.45f))
                    rig.jumpAnim.animateTo(0f, spring(dampingRatio = 0.6f))
                }
            }
        }
    }

    // Smoothly settle pose and beam with warm happy expression so every tap feels joyful!
    onMoodChange(PipMood.CHEER)
    rig.settleToNeutral()
    // Contented happy exhale squish + beaming smile afterglow (~850ms)
    coroutineScope {
        launch {
            rig.scaleXAnim.animateTo(1.05f, tween(140, easing = FastOutSlowInEasing))
            rig.scaleXAnim.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow))
        }
        launch {
            rig.scaleYAnim.animateTo(0.95f, tween(140, easing = FastOutSlowInEasing))
            rig.scaleYAnim.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    delay(720L)
    // ALWAYS restore normal open eyes cleanly!
    onMoodChange(null)
}

