package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.sin

// Rook Lab's Classic artwork, centred at (0, 0). Parse the fixed outlines only once.
private object Rook {
    private fun path(data: String) = PathParser().parsePathString(data).toPath()

    val ink = Color(0xFF22182F)
    val cream = Color(0xFFFFFAF2)
    val gold = Color(0xFFFFBF08)
    val frameStroke = Stroke(7f, cap = StrokeCap.Round)
    val tail = path("M-30 74 C-124 79 -153 -19 -107 -25 C-69 -29 -97 37 -22 41Z")
    val stripes = path(
        "M-127 -8Q-107 -14 -87 1L-81 17Q-110 6 -125 14Z " +
            "M-115 38 Q-94 21 -73 28L-55 39 Q-86 40 -94 60Z " +
            "M-70 70Q-63 47 -44 41L-25 51L-38 74Z"
    )
    val body = path("M-34 -6 Q-78 79 0 77 Q78 79 34 -6")
    val ear = path("M-61 -45 Q-74 -111 -52 -95 Q-27 -81 -21 -57Z")
    val innerEar = path("M-55 -48 Q-62 -94 -48 -81L-26 -56Z")
    val head = path("M-78 -16Q-60 -75 0 -74Q60 -75 78 -16 Q58 17 0 19Q-58 17 -78 -16")
    val blaze = path("M0 -71 L-17 -72 L-6 -42L0 -35Z")
    val cheek = path("M0 -28 Q-36 -69 -60 -44L-81 -13Q-46 19 0 17Z")
    val mask = path("M0 -27Q-38 -61 -60 -37L-79 -22 Q-54 -5 -30 0L-5 -8Z")
    val lens = path("M-6 -39Q-7 -46 -14 -46L-52 -49 Q-61 -50 -59 -41L-54 -19 Q-52 -8 -42 -8H-23Q-9 -8 -7 -23Z")
    val bridge = path("M-7 -32Q0 -37 7 -32")
    val eye = path("M-16 -10 L16 -2 Q13 20 -5 14 Q-17 11 -16 -10")
    val brow = path("M-19 -16L17 -7V-1L-18 -8Z")
    val focusBrow = path("M-19 -16L17 -3V4L-18 -8Z")
    val happyEye = path("M-12 2 Q0 -16 12 2")
    val bolt = path("M-8 -6H6L-1 2H5L-8 14L-4 4H-11Z")
    val grin = path("M-10 3 Q0 16 10 3")
    val smirk = path("M-9 4Q2 11 13 0")
    val raisedArm = path("M-36 25Q-60 23 -69 0")
    val foldedArm = path("M-37 25 Q-33 52 -10 34")
    val armStroke = Stroke(21f, cap = StrokeCap.Round)
}

private inline fun DrawScope.bothSides(block: DrawScope.() -> Unit) {
    block()
    scale(-1f, 1f, Offset.Zero) { block() }
}

private fun DrawScope.rookOval(color: Color, x: Float, y: Float, rx: Float, ry: Float) {
    drawOval(color, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))
}

private fun DrawScope.rookEye(mood: PipMood, blink: Boolean) = with(Rook) {
    when {
        blink -> drawLine(cream, Offset(-11f, 0f), Offset(11f, 0f), 3f, StrokeCap.Round)
        mood == PipMood.CHEER || mood == PipMood.VICTORY ->
            drawPath(happyEye, cream, style = Stroke(5f, cap = StrokeCap.Round))
        mood == PipMood.OOPS -> {
            rookOval(cream, 0f, 0f, 16f, 19f)
            rookOval(ink, 2f, 1f, 5f, 8f)
        }
        else -> {
            drawPath(eye, cream)
            rookOval(ink, 4f, 4f, 7f, 10f)
            drawPath(if (mood == PipMood.IDLE) brow else focusBrow, ink)
            if (mood == PipMood.FEVER) drawPath(bolt, gold)
            else drawCircle(cream, 2f, Offset(6f, 2f))
        }
    }
}

internal fun DrawScope.drawRook(
    coat: MascotCoatColors, mood: PipMood, hat: String, blink: Boolean,
    phase: Float, extraPose: Float, width: Float, height: Float
) = with(Rook) {
    val happy = mood == PipMood.CHEER || mood == PipMood.VICTORY
    val surprised = mood == PipMood.OOPS
    // Classic used 2.4 + 4.8 * extraPose. Slow only the tail by one sixth.
    val wag = sin(phase * (2f + 4f * extraPose)) * (14f + 20f * extraPose)
    scale(width / 266f, height / 266f, Offset.Zero) {
        rotate(wag, Offset(-32f, 52f)) {
            drawPath(tail, coat.shade)
            drawPath(stripes, coat.body)
        }
        bothSides {
            rookOval(coat.shade, -31f, 80f, 24f, 11f)
            rookOval(coat.shade, -25f, 66f, 18f, 21f)
            drawPath(ear, coat.body)
            drawPath(innerEar, coat.shade)
        }
        drawPath(body, coat.body)
        rookOval(coat.belly, 0f, 40f, 25f, 29f)
        drawPath(head, coat.body)
        bothSides {
            drawPath(blaze, coat.shade.copy(alpha = .65f))
            drawPath(cheek, cream)
            drawPath(mask, coat.shade)
            translate(-31f, -27f) { rookEye(mood, blink) }
            if (hat != "hat_visor") {
                drawPath(lens, gold, style = frameStroke)
                drawLine(Color(0xFFFFF19A), Offset(-51f, -43f), Offset(-39f, -42f), 3f, StrokeCap.Round)
            }
        }
        if (hat != "hat_visor") drawPath(bridge, gold, style = frameStroke)
        rookOval(ink, 0f, -7f, 11f, 7f)
        if (surprised) rookOval(ink, 0f, 7f, 8f, 7f)
        else drawPath(if (happy) grin else smirk, ink, style = Stroke(3f, cap = StrokeCap.Round))
        bothSides {
            val raised = happy || surprised
            drawPath(if (raised) raisedArm else foldedArm, coat.shade, style = armStroke)
            val paw = if (raised) Offset(-70f, 0f) else Offset(-10f, 34f)
            rookOval(coat.shade, paw.x, paw.y, 13f, 12f)
            drawLine(coat.body, paw - Offset(5f, 3f), paw + Offset(1f, 1f), 3f, StrokeCap.Round)
        }
        if (hat != "hat_none") drawMascotHat(hat, "mascot_pip", 0f, -74f, 155f, -27f, 250f, 230f)
    }
}
