package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1B. KIBO ("mascot_kibo"): Scholar Owl with heart facial disc, spectacles, layered wings & amber eyes
 */
internal fun DrawScope.drawKiboScholarOwl(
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
    val cx = w * 0.5f + shiftX * w
    val idleBob = (breath - 0.5f) * h * 0.014f
    val wiseTilt = sin(fxPhase * 0.5f) * 3.0f
    val dy = idleBob - jumpVal * h * 0.09f
    val squashX = (1f + (breath - 0.5f) * 0.018f - jumpVal * 0.04f) * scaleX
    val squashY = (1f - (breath - 0.5f) * 0.018f + jumpVal * 0.05f) * scaleY

    val shScale = (1f - jumpVal * 0.22f).coerceIn(0.45f, 1f)
    drawOval(
        color = Color(0xFF0F172A).copy(alpha = 0.12f),
        topLeft = Offset(cx - w * 0.26f * shScale, h * 0.875f),
        size = Size(w * 0.52f * shScale, h * 0.08f * shScale)
    )

    rotate(degrees = tiltDeg + wiseTilt, pivot = Offset(cx, h * 0.56f)) {
        val bodyW = w * 0.62f * squashX
        val bodyH = h * 0.55f * squashY
        val bodyLeft = cx - bodyW * 0.5f
        val bodyTop = h * 0.32f + dy

        drawPointedEar(
            Offset(cx - bodyW * 0.40f, bodyTop - h * 0.10f),
            Offset(cx - bodyW * 0.46f, bodyTop + bodyH * 0.18f),
            Offset(cx - bodyW * 0.14f, bodyTop + bodyH * 0.06f),
            coat.shade, coat.body
        )
        drawPointedEar(
            Offset(cx + bodyW * 0.40f, bodyTop - h * 0.10f),
            Offset(cx + bodyW * 0.14f, bodyTop + bodyH * 0.06f),
            Offset(cx + bodyW * 0.46f, bodyTop + bodyH * 0.18f),
            coat.shade, coat.body
        )

        val wingFlap = when {
            extraPose > 0.05f -> 14f + extraPose * (42f + sin(fxPhase * 7.5f) * 18f)
            mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER || isTrickExcited -> {
                28f + sin(fxPhase * 4f) * 10f
            }
            else -> 6f + breath * 4f
        }
        rotate(degrees = wingFlap, pivot = Offset(bodyLeft + w * 0.03f, bodyTop + bodyH * 0.44f)) {
            drawOval(
                color = coat.shade,
                topLeft = Offset(bodyLeft - w * 0.075f, bodyTop + bodyH * 0.36f),
                size = Size(w * 0.15f, h * 0.26f)
            )
        }
        rotate(degrees = -wingFlap, pivot = Offset(bodyLeft + bodyW - w * 0.03f, bodyTop + bodyH * 0.44f)) {
            drawOval(
                color = coat.shade,
                topLeft = Offset(bodyLeft + bodyW - w * 0.075f, bodyTop + bodyH * 0.36f),
                size = Size(w * 0.15f, h * 0.26f)
            )
        }

        val footY = bodyTop + bodyH - h * 0.045f
        drawOval(Color(0xFFF59E0B), Offset(cx - bodyW * 0.27f, footY), Size(bodyW * 0.21f, h * 0.085f))
        drawOval(Color(0xFFF59E0B), Offset(cx + bodyW * 0.06f, footY), Size(bodyW * 0.21f, h * 0.085f))

        drawRoundRect(
            color = coat.shade,
            topLeft = Offset(bodyLeft, bodyTop + h * 0.025f),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyW * 0.46f, bodyH * 0.46f)
        )
        drawRoundRect(
            color = coat.body,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH * 0.96f),
            cornerRadius = CornerRadius(bodyW * 0.46f, bodyH * 0.46f)
        )

        drawOval(
            color = coat.belly,
            topLeft = Offset(cx - bodyW * 0.31f, bodyTop + bodyH * 0.46f),
            size = Size(bodyW * 0.62f, bodyH * 0.45f)
        )
        val scallopY = bodyTop + bodyH * 0.64f
        for (dx in listOf(-0.10f, 0f, 0.10f)) {
            drawHappyArcEye(Offset(cx + w * dx, scallopY), w * 0.036f, coat.shade.copy(alpha = 0.45f))
        }

        val eyeY = bodyTop + bodyH * 0.35f
        val eyeX = bodyW * 0.20f
        drawCircle(coat.belly.copy(alpha = 0.92f), bodyW * 0.24f, Offset(cx - eyeX * 0.86f, eyeY))
        drawCircle(coat.belly.copy(alpha = 0.92f), bodyW * 0.24f, Offset(cx + eyeX * 0.86f, eyeY))

        val isKiboHappy = mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER
        val kiboBlushAlpha = if (isKiboHappy) 0.56f else 0.22f
        val kiboBlushW = if (isKiboHappy) w * 0.095f else w * 0.078f
        val kiboBlushH = if (isKiboHappy) h * 0.052f else h * 0.042f
        drawOval(Color(0xFFFB7185).copy(alpha = kiboBlushAlpha), Offset(cx - bodyW * 0.40f, eyeY + h * 0.062f), Size(kiboBlushW, kiboBlushH))
        drawOval(Color(0xFFFB7185).copy(alpha = kiboBlushAlpha), Offset(cx + bodyW * 0.40f - kiboBlushW, eyeY + h * 0.062f), Size(kiboBlushW, kiboBlushH))

        val leftEye = Offset(cx - eyeX, eyeY)
        val rightEye = Offset(cx + eyeX, eyeY)
        val inkColor = Color(0xFF181E2C)
        when {
            mood == PipMood.CHEER || mood == PipMood.VICTORY -> {
                drawHappyArcEye(leftEye, w * 0.068f, inkColor)
                drawHappyArcEye(rightEye, w * 0.068f, inkColor)
            }
            isBlinking -> {
                drawLine(inkColor, Offset(leftEye.x - w * 0.05f, eyeY), Offset(leftEye.x + w * 0.05f, eyeY), w * 0.026f, StrokeCap.Round)
                drawLine(inkColor, Offset(rightEye.x - w * 0.05f, eyeY), Offset(rightEye.x + w * 0.05f, eyeY), w * 0.026f, StrokeCap.Round)
            }
            mood == PipMood.OOPS -> {
                val r = w * 0.036f
                drawLine(inkColor, Offset(leftEye.x - r, eyeY - r), Offset(leftEye.x + r, eyeY + r), w * 0.025f, StrokeCap.Round)
                drawLine(inkColor, Offset(leftEye.x + r, eyeY - r), Offset(leftEye.x - r, eyeY + r), w * 0.025f, StrokeCap.Round)
                drawLine(inkColor, Offset(rightEye.x - r, eyeY - r), Offset(rightEye.x + r, eyeY + r), w * 0.025f, StrokeCap.Round)
                drawLine(inkColor, Offset(rightEye.x + r, eyeY - r), Offset(rightEye.x - r, eyeY + r), w * 0.025f, StrokeCap.Round)
            }
            else -> {
                val irisR = w * 0.062f
                val pupilR = w * 0.042f
                drawCircle(Color(0xFFF59E0B), irisR, leftEye)
                drawCircle(Color(0xFFF59E0B), irisR, rightEye)
                drawCircle(inkColor, pupilR, leftEye)
                drawCircle(inkColor, pupilR, rightEye)
                if (mood == PipMood.FEVER) {
                    drawStarSpark(leftEye, pupilR * 0.88f, Color(0xFFFDE047))
                    drawStarSpark(rightEye, pupilR * 0.88f, Color(0xFFFDE047))
                } else {
                    drawCircle(Color.White, pupilR * 0.36f, Offset(leftEye.x - pupilR * 0.25f, leftEye.y - pupilR * 0.25f))
                    drawCircle(Color.White, pupilR * 0.36f, Offset(rightEye.x - pupilR * 0.25f, rightEye.y - pupilR * 0.25f))
                }
            }
        }

        val specR = w * 0.095f
        val specStroke = (w * 0.018f).coerceAtLeast(1.3f)
        drawCircle(Color(0xFFD97706), specR, leftEye, style = Stroke(specStroke))
        drawCircle(Color(0xFFD97706), specR, rightEye, style = Stroke(specStroke))
        drawLine(Color(0xFFD97706), Offset(leftEye.x + specR, eyeY), Offset(rightEye.x - specR, eyeY), specStroke, StrokeCap.Round)
        if (extraPose > 0.1f) {
            val glintAlpha = (extraPose * 0.75f).coerceIn(0f, 0.75f)
            drawLine(
                Color.White.copy(alpha = glintAlpha),
                Offset(leftEye.x - specR * 0.45f, eyeY - specR * 0.55f),
                Offset(leftEye.x + specR * 0.25f, eyeY + specR * 0.45f),
                (w * 0.022f).coerceAtLeast(1.2f),
                StrokeCap.Round
            )
            drawLine(
                Color.White.copy(alpha = glintAlpha),
                Offset(rightEye.x - specR * 0.45f, eyeY - specR * 0.55f),
                Offset(rightEye.x + specR * 0.25f, eyeY + specR * 0.45f),
                (w * 0.022f).coerceAtLeast(1.2f),
                StrokeCap.Round
            )
        }

        val beakTop = eyeY + h * 0.024f
        if (isKiboHappy) {
            val openMouth = mascotScratchPathA.apply {
                rewind()
                moveTo(cx - w * 0.052f, beakTop + h * 0.032f)
                quadraticTo(cx, beakTop + h * 0.112f, cx + w * 0.052f, beakTop + h * 0.032f)
                close()
            }
            drawPath(openMouth, Color(0xFFE11D48))
            val tongue = mascotScratchPathB.apply {
                rewind()
                moveTo(cx - w * 0.030f, beakTop + h * 0.064f)
                quadraticTo(cx, beakTop + h * 0.095f, cx + w * 0.030f, beakTop + h * 0.064f)
                close()
            }
            drawPath(tongue, Color(0xFFFB7185))
            drawPath(openMouth, Color(0xFFB45309), style = Stroke((w * 0.015f).coerceAtLeast(1.1f), join = StrokeJoin.Round))
            val upperBeak = mascotScratchPathA.apply {
                rewind()
                moveTo(cx, beakTop - h * 0.008f)
                lineTo(cx + w * 0.052f, beakTop + h * 0.034f)
                quadraticTo(cx, beakTop + h * 0.024f, cx - w * 0.052f, beakTop + h * 0.034f)
                close()
            }
            drawPath(upperBeak, Color(0xFFF59E0B))
            drawPath(upperBeak, Color(0xFFB45309), style = Stroke((w * 0.013f).coerceAtLeast(1f), join = StrokeJoin.Round))
        } else {
            val beak = mascotScratchPathA.apply {
                rewind()
                moveTo(cx, beakTop)
                lineTo(cx + w * 0.038f, beakTop + h * 0.036f)
                lineTo(cx, beakTop + h * 0.072f)
                lineTo(cx - w * 0.038f, beakTop + h * 0.036f)
                close()
            }
            drawPath(beak, Color(0xFFF59E0B))
            drawPath(beak, Color(0xFFB45309), style = Stroke((w * 0.012f).coerceAtLeast(1f), join = StrokeJoin.Round))
        }

        drawMascotHat(effectiveHat, "mascot_kibo", cx, bodyTop, bodyW, eyeY, w, h)
    }
}

/**
 * 3. BYTE ("mascot_bloop"): Pure Quantized 8-Bit Arcade Pixel Bot
 */
internal fun DrawScope.drawBytePixelBot(
    coat: MascotCoatColors,
    mood: PipMood,
    effectiveHat: String,
    isBlinking: Boolean,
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
    val cx = w * 0.5f + shiftX * w
    val px = (w / 18f) * scaleX
    val py = (h / 18f) * scaleY

    val stepTick = ((fxPhase / PI).toInt() % 2)
    val pixelHop = if (mood == PipMood.FEVER || mood == PipMood.VICTORY) -stepTick * py * 0.85f else -stepTick * py * 0.45f
    val dy = pixelHop - jumpVal * h * 0.09f

    val shFactor = if (stepTick == 1 || jumpVal > 0.1f) 0.78f else 1f
    drawRect(
        color = Color(0xFF0F172A).copy(alpha = 0.16f),
        topLeft = Offset(cx - 5f * px * shFactor, h * 0.88f),
        size = Size(10f * px * shFactor, py * 0.9f)
    )

    val bitAlpha = 0.45f + 0.5f * ((stepTick xor 1).toFloat())
    drawRect(coat.accent.copy(alpha = bitAlpha), Offset(w * 0.09f, h * (0.28f - stepTick * 0.04f)), Size(px * 0.9f, py * 0.9f))
    drawRect(coat.body.copy(alpha = 0.75f), Offset(w * 0.86f, h * (0.64f - stepTick * 0.03f)), Size(px * 0.9f, py * 0.9f))

    rotate(degrees = tiltDeg, pivot = Offset(cx, h * 0.56f)) {
        val bodyLeft = cx - 5f * px
        val headTop = h * 0.30f + dy

        val ledOn = (fxPhase / (PI * 0.5)).toInt() % 2 == 0
        drawRect(coat.shade, Offset(cx - 0.5f * px, headTop - 2.3f * py), Size(px, 2.3f * py))
        drawRect(
            color = if (ledOn || mood == PipMood.FEVER || extraPose > 0.2f) Color(0xFFFDE047) else coat.accent,
            topLeft = Offset(cx - 0.9f * px, headTop - 3.6f * py),
            size = Size(1.8f * px, 1.5f * py)
        )
        if (extraPose > 0.1f) {
            val pingS = (2.2f + extraPose * 2.4f) * px
            drawRect(
                color = Color(0xFFA3E635).copy(alpha = (0.75f * extraPose).coerceIn(0f, 0.75f)),
                topLeft = Offset(cx - pingS * 0.5f, headTop - 2.9f * py - pingS * 0.5f),
                size = Size(pingS, pingS),
                style = Stroke(width = (px * 0.38f).coerceAtLeast(1f))
            )
        }

        drawRect(coat.shade, Offset(bodyLeft - 1.1f * px, headTop + 2.2f * py), Size(1.1f * px, 2.6f * py))
        drawRect(coat.shade, Offset(bodyLeft + 10f * px, headTop + 2.2f * py), Size(1.1f * px, 2.6f * py))

        val armY = if (mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER || isTrickExcited) {
            headTop + 3.0f * py
        } else {
            headTop + 5.6f * py + stepTick * py * 0.4f
        }
        drawRect(coat.shade, Offset(bodyLeft - 1.8f * px, armY), Size(1.8f * px, 2.5f * py))
        drawRect(coat.accent, Offset(bodyLeft - 1.8f * px, armY + 1.8f * py), Size(1.8f * px, 0.9f * py))
        drawRect(coat.shade, Offset(bodyLeft + 10f * px, armY), Size(1.8f * px, 2.5f * py))
        drawRect(coat.accent, Offset(bodyLeft + 10f * px, armY + 1.8f * py), Size(1.8f * px, 0.9f * py))

        val bootY = headTop + 9.2f * py
        drawRect(Color(0xFF0F172A), Offset(cx - 3.6f * px, bootY), Size(2.4f * px, 1.3f * py))
        drawRect(Color(0xFF0F172A), Offset(cx + 1.2f * px, bootY), Size(2.4f * px, 1.3f * py))

        drawRect(coat.shade, Offset(bodyLeft - 0.4f * px, headTop + 0.4f * py), Size(10.8f * px, 9.2f * py))
        drawRect(coat.body, Offset(bodyLeft, headTop), Size(10f * px, 8.8f * py))
        drawRect(coat.belly.copy(alpha = 0.55f), Offset(bodyLeft, headTop), Size(10f * px, 0.7f * py))

        drawRect(coat.belly, Offset(cx - 3.4f * px, headTop + 5.7f * py), Size(6.8f * px, 2.4f * py))
        drawRect(coat.accent, Offset(cx - 2.4f * px, headTop + 6.4f * py), Size(1.4f * px, 1.0f * py))
        drawRect(Color(0xFFFDE047), Offset(cx + 1.0f * px, headTop + 6.4f * py), Size(1.4f * px, 1.0f * py))

        val visorLeft = cx - 4.0f * px
        val visorTop = headTop + 1.4f * py
        val visorW = 8.0f * px
        val visorH = 3.6f * py
        drawRect(Color(0xFF090F1C), Offset(visorLeft, visorTop), Size(visorW, visorH))

        val eyeColor = if (mood == PipMood.OOPS) Color(0xFFFB7185) else coat.accent
        val eyeY = visorTop + 0.7f * py
        val eyeLx = cx - 2.6f * px
        val eyeRx = cx + 1.1f * px
        val pixelBlush = Color(0xFFF472B6)
        val smileY = visorTop + 2.45f * py

        when {
            mood == PipMood.FEVER -> {
                val starCol = Color(0xFFFDE047)
                drawRect(starCol, Offset(eyeLx + 0.45f * px, eyeY - 0.1f * py), Size(0.65f * px, 1.55f * py))
                drawRect(starCol, Offset(eyeLx - 0.05f * px, eyeY + 0.35f * py), Size(1.65f * px, 0.65f * py))
                drawRect(starCol, Offset(eyeRx + 0.45f * px, eyeY - 0.1f * py), Size(0.65f * px, 1.55f * py))
                drawRect(starCol, Offset(eyeRx - 0.05f * px, eyeY + 0.35f * py), Size(1.65f * px, 0.65f * py))
                drawRect(pixelBlush, Offset(visorLeft + 0.45f * px, smileY - 0.15f * py), Size(0.85f * px, 0.55f * py))
                drawRect(pixelBlush, Offset(visorLeft + visorW - 1.30f * px, smileY - 0.15f * py), Size(0.85f * px, 0.55f * py))
                drawRect(eyeColor, Offset(cx - 1.5f * px, smileY - 0.35f * py), Size(0.55f * px, 0.55f * py))
                drawRect(eyeColor, Offset(cx + 0.95f * px, smileY - 0.35f * py), Size(0.55f * px, 0.55f * py))
                drawRect(eyeColor, Offset(cx - 1.0f * px, smileY + 0.15f * py), Size(2.0f * px, 0.55f * py))
            }
            mood == PipMood.CHEER || mood == PipMood.VICTORY -> {
                drawRect(eyeColor, Offset(eyeLx - 0.25f * px, eyeY + 0.75f * py), Size(0.65f * px, 0.65f * py))
                drawRect(eyeColor, Offset(eyeLx + 0.35f * px, eyeY + 0.15f * py), Size(0.85f * px, 0.65f * py))
                drawRect(eyeColor, Offset(eyeLx + 1.15f * px, eyeY + 0.75f * py), Size(0.65f * px, 0.65f * py))
                drawRect(eyeColor, Offset(eyeRx - 0.25f * px, eyeY + 0.75f * py), Size(0.65f * px, 0.65f * py))
                drawRect(eyeColor, Offset(eyeRx + 0.35f * px, eyeY + 0.15f * py), Size(0.85f * px, 0.65f * py))
                drawRect(eyeColor, Offset(eyeRx + 1.15f * px, eyeY + 0.75f * py), Size(0.65f * px, 0.65f * py))
                drawRect(pixelBlush, Offset(visorLeft + 0.45f * px, smileY - 0.20f * py), Size(0.90f * px, 0.55f * py))
                drawRect(pixelBlush, Offset(visorLeft + visorW - 1.35f * px, smileY - 0.20f * py), Size(0.90f * px, 0.55f * py))
                drawRect(eyeColor, Offset(cx - 1.45f * px, smileY - 0.25f * py), Size(0.55f * px, 0.50f * py))
                drawRect(eyeColor, Offset(cx + 0.90f * px, smileY - 0.25f * py), Size(0.55f * px, 0.50f * py))
                drawRect(eyeColor, Offset(cx - 0.95f * px, smileY + 0.20f * py), Size(1.90f * px, 0.55f * py))
            }
            isBlinking -> {
                drawRect(eyeColor, Offset(eyeLx, eyeY + 0.75f * py), Size(1.5f * px, 0.55f * py))
                drawRect(eyeColor, Offset(eyeRx, eyeY + 0.75f * py), Size(1.5f * px, 0.55f * py))
                drawRect(eyeColor.copy(alpha = 0.85f), Offset(cx - 0.75f * px, smileY + 0.15f * py), Size(1.50f * px, 0.45f * py))
            }
            mood == PipMood.OOPS -> {
                drawRect(eyeColor, Offset(eyeLx, eyeY), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeLx + 1.0f * px, eyeY), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeLx + 0.5f * px, eyeY + 0.5f * py), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeLx, eyeY + 1.0f * py), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeLx + 1.0f * px, eyeY + 1.0f * py), Size(0.6f * px, 0.6f * py))

                drawRect(eyeColor, Offset(eyeRx, eyeY), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeRx + 1.0f * px, eyeY), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeRx + 0.5f * px, eyeY + 0.5f * py), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeRx, eyeY + 1.0f * py), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(eyeRx + 1.0f * px, eyeY + 1.0f * py), Size(0.6f * px, 0.6f * py))
                drawRect(eyeColor, Offset(cx - 0.45f * px, smileY), Size(0.90f * px, 0.65f * py))
            }
            else -> {
                drawRect(eyeColor, Offset(eyeLx + 0.05f * px, eyeY + 0.05f * py), Size(1.4f * px, 1.55f * py))
                drawRect(eyeColor, Offset(eyeRx + 0.05f * px, eyeY + 0.05f * py), Size(1.4f * px, 1.55f * py))
                drawRect(Color.White, Offset(eyeLx + 0.25f * px, eyeY + 0.25f * py), Size(0.55f * px, 0.55f * py))
                drawRect(Color.White, Offset(eyeRx + 0.25f * px, eyeY + 0.25f * py), Size(0.55f * px, 0.55f * py))
                drawRect(eyeColor.copy(alpha = 0.85f), Offset(cx - 0.95f * px, smileY - 0.05f * py), Size(0.45f * px, 0.40f * py))
                drawRect(eyeColor.copy(alpha = 0.85f), Offset(cx + 0.50f * px, smileY - 0.05f * py), Size(0.45f * px, 0.40f * py))
                drawRect(eyeColor.copy(alpha = 0.85f), Offset(cx - 0.55f * px, smileY + 0.25f * py), Size(1.10f * px, 0.42f * py))
            }
        }

        drawMascotHat(effectiveHat, "mascot_bloop", cx, headTop, 10f * px, visorTop + visorH * 0.5f, w, h)
    }
}

/**
 * 4. LUMI ("mascot_astro"): Neon Bioluminescent Starlight Axolotl
 */
internal fun DrawScope.drawLumiStarlightAxolotl(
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
    val idleDriftX = sin(fxPhase * 0.5f) * w * 0.026f
    val cx = w * 0.5f + idleDriftX + shiftX * w
    val swimFloat = sin(fxPhase) * h * 0.034f
    val dy = swimFloat - jumpVal * h * 0.09f
    val scaleW = (1f + (breath - 0.5f) * 0.025f) * scaleX
    val scaleH = (1f + (breath - 0.5f) * 0.025f) * scaleY
    val scale = (scaleW + scaleH) * 0.5f

    val shScale = (1f - jumpVal * 0.25f - (-swimFloat / h).coerceAtLeast(0f) * 0.7f).coerceIn(0.45f, 1f)
    drawOval(
        color = coat.accent.copy(alpha = 0.22f + extraPose * 0.16f),
        topLeft = Offset(cx - w * 0.25f * shScale, h * 0.875f),
        size = Size(w * 0.50f * shScale, h * 0.07f * shScale)
    )

    val auraR = w * (0.44f + extraPose * 0.08f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                coat.shade.copy(alpha = 0.20f + extraPose * 0.16f),
                coat.accent.copy(alpha = 0.08f + extraPose * 0.14f),
                Color.Transparent
            ),
            center = Offset(cx, h * 0.52f + dy),
            radius = auraR
        ),
        radius = auraR,
        center = Offset(cx, h * 0.52f + dy)
    )

    rotate(degrees = tiltDeg + cos(fxPhase) * 2.6f, pivot = Offset(cx, h * 0.54f + dy)) {
        val headW = w * 0.58f * scaleW
        val headH = h * 0.36f * scaleH
        val headTop = h * 0.28f + dy
        val torsoTop = headTop + headH * 0.74f
        val torsoW = headW * 0.72f
        val torsoH = h * 0.27f * scaleH

        val tailSwish = sin(fxPhase * (2f + extraPose * 3.5f)) * w * (0.06f + extraPose * 0.05f)
        val tailOuter = mascotScratchPathA.apply {
            rewind()
            moveTo(cx + torsoW * 0.10f, torsoTop + torsoH * 0.45f)
            cubicTo(
                cx + torsoW * 0.68f, torsoTop + torsoH * 0.25f,
                cx + torsoW * 0.85f + tailSwish, torsoTop - h * 0.02f,
                cx + torsoW * 0.74f + tailSwish, torsoTop + torsoH * 0.78f
            )
            cubicTo(
                cx + torsoW * 0.58f, torsoTop + torsoH * 1.05f,
                cx + torsoW * 0.28f, torsoTop + torsoH * 0.92f,
                cx + torsoW * 0.08f, torsoTop + torsoH * 0.82f
            )
            close()
        }
        drawPath(tailOuter, coat.shade.copy(alpha = 0.55f))
        drawPath(tailOuter, coat.accent.copy(alpha = 0.45f + extraPose * 0.35f), style = Stroke(width = (w * 0.014f).coerceAtLeast(1f)))

        val gillSpeed = if (extraPose > 0.1f) 5.5f else if (isTrickExcited || mood == PipMood.FEVER || mood == PipMood.CHEER) 3.2f else 1.4f
        val gillAnglesLeft = listOf(212f, 182f, 152f)
        val gillAnglesRight = listOf(-32f, -2f, 28f)
        val gillBaseY = headTop + headH * 0.46f

        fun drawGillFrond(anchor: Offset, baseDeg: Float, phaseOffset: Float, isLeft: Boolean) {
            val flutter = sin(fxPhase * gillSpeed + phaseOffset) * (9.5f + extraPose * 11f)
            val deg = baseDeg + if (isLeft) flutter else -flutter
            val rad = Math.toRadians(deg.toDouble())
            val len = w * (0.165f + extraPose * 0.032f) * scale
            val tip = Offset(anchor.x + (cos(rad) * len).toFloat(), anchor.y + (sin(rad) * len).toFloat())
            val perpRad1 = rad + PI * 0.32
            val perpRad2 = rad - PI * 0.32
            for (f in 1..2) {
                val frac = f * 0.34f
                val mid = Offset(anchor.x + (cos(rad) * len * frac).toFloat(), anchor.y + (sin(rad) * len * frac).toFloat())
                val fLen = w * 0.042f
                drawLine(coat.shade, mid, Offset(mid.x + (cos(perpRad1) * fLen).toFloat(), mid.y + (sin(perpRad1) * fLen).toFloat()), (w * 0.020f).coerceAtLeast(1.2f), StrokeCap.Round)
                drawLine(coat.shade, mid, Offset(mid.x + (cos(perpRad2) * fLen).toFloat(), mid.y + (sin(perpRad2) * fLen).toFloat()), (w * 0.020f).coerceAtLeast(1.2f), StrokeCap.Round)
            }
            drawLine(coat.shade, anchor, tip, (w * 0.036f).coerceAtLeast(2f), StrokeCap.Round)
            drawCircle(coat.accent.copy(alpha = 0.42f), w * 0.034f, tip)
            drawCircle(coat.accent, w * 0.020f, tip)
            drawCircle(Color.White, w * 0.009f, tip)
        }

        val leftGillAnchor = Offset(cx - headW * 0.43f, gillBaseY)
        val rightGillAnchor = Offset(cx + headW * 0.43f, gillBaseY)
        gillAnglesLeft.forEachIndexed { idx, a -> drawGillFrond(leftGillAnchor, a, idx * 0.75f, isLeft = true) }
        gillAnglesRight.forEachIndexed { idx, a -> drawGillFrond(rightGillAnchor, a, idx * 0.75f, isLeft = false) }

        drawRoundRect(coat.shade, Offset(cx - torsoW * 0.5f, torsoTop), Size(torsoW, torsoH), CornerRadius(torsoW * 0.46f, torsoW * 0.46f))
        drawRoundRect(coat.body, Offset(cx - torsoW * 0.48f, torsoTop), Size(torsoW * 0.96f, torsoH * 0.94f), CornerRadius(torsoW * 0.44f, torsoW * 0.44f))
        drawOval(coat.belly, Offset(cx - torsoW * 0.28f, torsoTop + torsoH * 0.16f), Size(torsoW * 0.56f, torsoH * 0.68f))
        drawStarSpark(Offset(cx, torsoTop + torsoH * 0.46f), w * (0.036f + breath * 0.008f), coat.accent)

        val footY = torsoTop + torsoH * 0.78f
        drawOval(coat.shade, Offset(cx - torsoW * 0.42f, footY), Size(w * 0.11f, h * 0.065f))
        drawOval(coat.shade, Offset(cx + torsoW * 0.42f - w * 0.11f, footY), Size(w * 0.11f, h * 0.065f))

        val armLift = if (isTrickExcited || mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER) -h * 0.065f else sin(fxPhase) * h * 0.015f
        drawOval(coat.body, Offset(cx - torsoW * 0.58f, torsoTop + torsoH * 0.24f + armLift), Size(w * 0.115f, h * 0.068f))
        drawOval(coat.body, Offset(cx + torsoW * 0.58f - w * 0.115f, torsoTop + torsoH * 0.24f + armLift), Size(w * 0.115f, h * 0.068f))

        drawRoundRect(coat.shade, Offset(cx - headW * 0.5f, headTop + h * 0.015f), Size(headW, headH), CornerRadius(headH * 0.52f, headH * 0.52f))
        drawRoundRect(coat.body, Offset(cx - headW * 0.5f, headTop), Size(headW, headH * 0.96f), CornerRadius(headH * 0.50f, headH * 0.50f))
        drawOval(Color.White.copy(alpha = 0.34f), Offset(cx - headW * 0.26f, headTop + headH * 0.10f), Size(headW * 0.52f, headH * 0.20f))

        val isLumiHappy = mood == PipMood.CHEER || mood == PipMood.VICTORY || mood == PipMood.FEVER
        val eyeY = headTop + headH * 0.48f
        val eyeX = headW * 0.25f
        val lumiBlushAlpha = if (isLumiHappy) 0.62f else 0.35f
        val lumiBlushW = if (isLumiHappy) w * 0.112f else w * 0.095f
        val lumiBlushH = if (isLumiHappy) h * 0.058f else h * 0.048f
        drawOval(coat.shade.copy(alpha = lumiBlushAlpha), Offset(cx - headW * 0.39f, eyeY + h * 0.028f), Size(lumiBlushW, lumiBlushH))
        drawOval(coat.shade.copy(alpha = lumiBlushAlpha), Offset(cx + headW * 0.39f - lumiBlushW, eyeY + h * 0.028f), Size(lumiBlushW, lumiBlushH))
        drawCircle(coat.accent, w * 0.011f, Offset(cx - headW * 0.35f, eyeY + h * 0.052f))
        drawCircle(coat.accent, w * 0.011f, Offset(cx + headW * 0.35f, eyeY + h * 0.052f))

        val eyeDark = Color(0xFF1E1B4B)
        when {
            mood == PipMood.CHEER || mood == PipMood.VICTORY -> {
                drawHappyArcEye(Offset(cx - eyeX, eyeY), w * 0.062f, eyeDark)
                drawHappyArcEye(Offset(cx + eyeX, eyeY), w * 0.062f, eyeDark)
            }
            isBlinking -> {
                drawLine(eyeDark, Offset(cx - eyeX - w * 0.042f, eyeY), Offset(cx - eyeX + w * 0.042f, eyeY), w * 0.025f, StrokeCap.Round)
                drawLine(eyeDark, Offset(cx + eyeX - w * 0.042f, eyeY), Offset(cx + eyeX + w * 0.042f, eyeY), w * 0.025f, StrokeCap.Round)
            }
            mood == PipMood.OOPS -> {
                drawLine(eyeDark, Offset(cx - eyeX - w * 0.03f, eyeY - h * 0.02f), Offset(cx - eyeX + w * 0.03f, eyeY + h * 0.02f), w * 0.024f, StrokeCap.Round)
                drawLine(eyeDark, Offset(cx - eyeX + w * 0.03f, eyeY - h * 0.02f), Offset(cx - eyeX - w * 0.03f, eyeY + h * 0.02f), w * 0.024f, StrokeCap.Round)
                drawLine(eyeDark, Offset(cx + eyeX - w * 0.03f, eyeY - h * 0.02f), Offset(cx + eyeX + w * 0.03f, eyeY + h * 0.02f), w * 0.024f, StrokeCap.Round)
                drawLine(eyeDark, Offset(cx + eyeX + w * 0.03f, eyeY - h * 0.02f), Offset(cx + eyeX - w * 0.03f, eyeY + h * 0.02f), w * 0.024f, StrokeCap.Round)
            }
            else -> {
                val er = w * 0.052f
                drawCircle(eyeDark, er, Offset(cx - eyeX, eyeY))
                drawCircle(eyeDark, er, Offset(cx + eyeX, eyeY))
                drawCircle(coat.accent.copy(alpha = 0.75f), er * 0.45f, Offset(cx - eyeX + er * 0.15f, eyeY + er * 0.25f))
                drawCircle(coat.accent.copy(alpha = 0.75f), er * 0.45f, Offset(cx + eyeX + er * 0.15f, eyeY + er * 0.25f))
                drawCircle(Color.White, er * 0.36f, Offset(cx - eyeX - er * 0.24f, eyeY - er * 0.24f))
                drawCircle(Color.White, er * 0.36f, Offset(cx + eyeX - er * 0.24f, eyeY - er * 0.24f))
                if (mood == PipMood.FEVER) {
                    drawStarSpark(Offset(cx - eyeX, eyeY), er * 0.68f, Color(0xFFFDE047))
                    drawStarSpark(Offset(cx + eyeX, eyeY), er * 0.68f, Color(0xFFFDE047))
                }
            }
        }

        val smileY = eyeY + h * 0.036f
        when {
            isLumiHappy -> {
                drawBigHappySmile(
                    center = Offset(cx, smileY),
                    width = w * 0.165f,
                    height = h * 0.076f,
                    inkColor = eyeDark
                )
            }
            mood == PipMood.OOPS -> {
                drawCircle(eyeDark, w * 0.024f, Offset(cx, smileY + h * 0.014f), style = Stroke((w * 0.018f).coerceAtLeast(1.2f)))
            }
            else -> {
                val smilePath = mascotScratchPathA.apply {
                    rewind()
                    moveTo(cx - w * 0.058f, smileY)
                    quadraticTo(cx - w * 0.028f, smileY + h * 0.028f, cx, smileY + h * 0.004f)
                    quadraticTo(cx + w * 0.028f, smileY + h * 0.028f, cx + w * 0.058f, smileY)
                }
                drawPath(smilePath, eyeDark, style = Stroke(width = (w * 0.020f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
            }
        }

        drawMascotHat(effectiveHat, "mascot_astro", cx, headTop, headW * 0.90f, eyeY, w, h)
    }
}
