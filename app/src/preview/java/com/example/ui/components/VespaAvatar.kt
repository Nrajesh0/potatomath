package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.*
import com.example.R
import kotlinx.coroutines.channels.Channel

// Share immutable textures across the Studio grid without retaining an Activity.
private var textures: java.lang.ref.WeakReference<Pair<ImageBitmap, ImageBitmap>>? = null

private fun textures(res: android.content.res.Resources) =
    textures?.get()
        ?: Pair(
                ImageBitmap.imageResource(res, R.drawable.vespa),
                ImageBitmap.imageResource(res, R.drawable.vespa_bike),
            )
            .also { textures = java.lang.ref.WeakReference(it) }

@Composable
internal fun VespaAvatar(
    mood: PipMood,
    hat: String,
    color: String,
    effect: String,
    tap: Int,
    reaction: Int,
    animated: Boolean,
    modifier: Modifier,
) {
    val res = LocalContext.current.resources
    val images = remember(res) { textures(res) }
    val art =
        remember(images, hat, color, effect) {
            VespaArt(images.first, images.second, hat, color, effect)
        }
    val moving = animated && rememberIsLifecycleStarted() && !LocalBatterySaver.current
    val seconds =
        if (moving)
            rememberInfiniteTransition(label = "Vespa")
                .animateFloat(
                    0f,
                    24f,
                    infiniteRepeatable(tween(24000, easing = LinearEasing)),
                    label = "Circuit clock",
                )
        else remember { mutableFloatStateOf(0f) }
    val moves = remember(moving) { Channel<VespaTrick>(Channel.CONFLATED) }
    val progress = remember(moving) { Animatable(1f) }
    val pulse = remember(moving) { Animatable(0f) }
    val active = remember(moving) { mutableStateOf<VespaTrick?>(null) }
    LaunchedEffect(moves) {
        for (move in moves) {
            progress.snapTo(0f)
            active.value = move
            progress.animateTo(1f, tween(4000, easing = LinearEasing))
            active.value = null
        }
    }
    LaunchedEffect(tap) {
        if (moving && tap > 0)
            moves.trySend(VespaTrick.entries[(tap - 1) % VespaTrick.entries.size])
    }
    LaunchedEffect(reaction) {
        if (moving && reaction > 0) {
            pulse.animateTo(1f, tween(105))
            pulse.animateTo(0f, tween(250))
        }
    }
    val face =
        when (mood) {
            PipMood.FOCUSED -> VespaMood.FOCUS
            PipMood.CHEER,
            PipMood.VICTORY -> VespaMood.VICTORY
            PipMood.OOPS -> VespaMood.OOPS
            PipMood.FEVER -> VespaMood.FEVER
            else -> VespaMood.IDLE
        }
    Box(modifier.semantics { contentDescription = "Vespa and Zip" }) {
        if (effect == "theme_dev_vespa_night" || effect == "theme_dev_vespa_dawn") {
            VespaBackdrop(
                effect == "theme_dev_vespa_night",
                Modifier.matchParentSize(),
                LocalThemeStoryPhase.current,
            )
        }
        Canvas(Modifier.matchParentSize()) {
            val time = seconds.value
            scale(1f + .04f * pulse.value) {
                drawVespa(art, time, active.value, progress.value, face)
            }
        }
    }
}
