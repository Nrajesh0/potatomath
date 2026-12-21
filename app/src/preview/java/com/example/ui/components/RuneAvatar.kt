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

// The Studio grid can display several copies of the same portrait.
private var portrait = java.lang.ref.WeakReference<Triple<ImageBitmap, ImageBitmap, ImageBitmap>>(null)

@Composable
internal fun RuneAvatar(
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
    val head = remember(res) {
        portrait.get() ?: Triple(
            ImageBitmap.imageResource(res, R.drawable.rune),
            ImageBitmap.imageResource(res, R.drawable.rune_pack),
            ImageBitmap.imageResource(res, R.drawable.rune_guardian),
        ).also {
            portrait = java.lang.ref.WeakReference(it)
        }
    }
    val art = remember(head, hat, color, effect) { RuneArt(head.first, head.second, head.third, hat, color, effect) }
    val moving = animated && rememberIsLifecycleStarted() && !LocalBatterySaver.current
    val seconds =
        if (moving)
            rememberInfiniteTransition(label = "Rune")
                .animateFloat(
                    0f,
                    24f,
                    infiniteRepeatable(tween(24000, easing = LinearEasing)),
                    label = "Moon",
                )
        else remember { mutableFloatStateOf(0f) }
    val moves = remember(moving) { Channel<RuneTrick>(Channel.CONFLATED) }
    val progress = remember(moving) { Animatable(1f) }
    val pulse = remember(moving) { Animatable(0f) }
    val active = remember(moving) { mutableStateOf<RuneTrick?>(null) }
    LaunchedEffect(moves) {
        for (move in moves) {
            progress.snapTo(0f)
            active.value = move
            progress.animateTo(1f, tween(move.duration, easing = LinearEasing))
            active.value = null
        }
    }
    LaunchedEffect(tap) {
        if (moving && tap > 0)
            moves.trySend(RuneTrick.entries[(tap - 1) % RuneTrick.entries.size])
    }
    LaunchedEffect(reaction) {
        if (moving && reaction > 0) {
            pulse.animateTo(1f, tween(105))
            pulse.animateTo(0f, tween(250))
        }
    }
    val face =
        when (mood) {
            PipMood.FOCUSED -> RuneMood.FOCUS
            PipMood.CHEER,
            PipMood.VICTORY -> RuneMood.VICTORY
            PipMood.OOPS -> RuneMood.OOPS
            PipMood.FEVER -> RuneMood.FEVER
            else -> RuneMood.IDLE
        }
    Box(modifier.semantics { contentDescription = "Rune and the wisps" }) {
        if (effect == "theme_dev_rune_night" || effect == "theme_dev_rune_dawn") {
            RuneBackdrop(
                effect == "theme_dev_rune_night",
                Modifier.matchParentSize(),
            )
        }
        Canvas(Modifier.matchParentSize()) {
            val time = seconds.value
            scale(1f + .04f * pulse.value) {
                drawRune(art, time, active.value, progress.value, face)
            }
        }
    }
}
