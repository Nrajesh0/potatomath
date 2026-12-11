package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val AURORA_FX_COLORS = listOf(
    Color(0xFF18B86A).copy(alpha = 0.42f),
    Color(0xFF38BDF8).copy(alpha = 0.45f),
    Color(0xFFEC4899).copy(alpha = 0.42f),
    Color(0xFFF59E0B).copy(alpha = 0.45f),
    Color(0xFF18B86A).copy(alpha = 0.42f)
)

internal fun DrawScope.drawMascotFxBehind(
    fxId: String,
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float,
    frostCache: FrostBrushCache? = null,
    cinderellaCache: CinderellaBrushCache? = null
) {
    when (fxId) {
        "fx_aurora" -> {
            val r = w * 0.43f
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = AURORA_FX_COLORS,
                    center = Offset(cx, cy)
                ),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = w * 0.055f)
            )
        }
        "fx_orbit" -> {
            drawOval(
                color = Color(0xFF6366F1).copy(alpha = 0.24f),
                topLeft = Offset(cx - w * 0.44f, cy - h * 0.18f),
                size = Size(w * 0.88f, h * 0.36f),
                style = Stroke(width = w * 0.018f)
            )
            val ox = cx + cos(phase) * w * 0.42f
            val oy = cy + sin(phase) * h * 0.16f
            if (sin(phase) < 0f) {
                drawCircle(Color(0xFF6366F1), w * 0.042f, Offset(ox, oy))
            }
        }
        "fx_frost_blizzard", "fx_borealis_flurry" -> {
            drawFrostBlizzardFxBehind(cx, cy, w, h, phase, frostCache = frostCache)
        }
        "fx_glacier_palace", "fx_glacier_prisms" -> {
            drawGlacierPalaceFxBehind(cx, cy, w, h, phase, frostCache = frostCache)
        }
        "fx_fairy_godmother", "theme_glass_slipper" -> {
            drawFairyGodmotherFxBehind(cx, cy, w, h, phase, cinderellaCache = cinderellaCache)
        }
        "fx_midnight_chime", "theme_midnight_ball" -> {
            drawMidnightChimeFxBehind(cx, cy, w, h, phase, cinderellaCache = cinderellaCache)
        }
        "fx_sky_lanterns", "fx_lantern_flotilla" -> {
            drawSkyLanternFestivalFxBehind(cx, cy, w, h, phase)
        }
        "fx_sundrop_bloom", "fx_sundrop_petals" -> {
            drawSundropBloomFxBehind(cx, cy, w, h, phase)
        }
        "fx_jindouyun_cloud", "theme_wukong_huaguoshan" -> {
            drawJindouyunFxBehind(cx, cy, w, h, phase)
        }
        "fx_ruyi_orbit", "theme_wukong_heaven" -> {
            drawRuyiOrbitFxBehind(cx, cy, w, h, phase)
        }
    }
}

internal fun DrawScope.drawMascotFxFront(
    fxId: String,
    mood: PipMood,
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float
) {
    val s1 = 0.65f + 0.35f * sin(phase)
    val s2 = 0.65f + 0.35f * cos(phase)

    when (fxId) {
        "fx_sparkles" -> {
            drawStarSpark(Offset(w * 0.14f, h * 0.24f), w * 0.055f * s1, Color(0xFFF59E0B))
            drawStarSpark(Offset(w * 0.86f, h * 0.22f), w * 0.048f * s2, Color(0xFF38BDF8))
            drawStarSpark(Offset(w * 0.88f, h * 0.66f), w * 0.042f * s1, Color(0xFFEC4899))
            drawStarSpark(Offset(w * 0.12f, h * 0.68f), w * 0.038f * s2, Color(0xFF18B86A))
        }
        "fx_bubbles" -> {
            val b1y = h * (0.78f - ((phase / (2 * PI)).toFloat() * 0.60f))
            val b2y = h * (0.82f - ((((phase + 2.2f) % (2 * PI)) / (2 * PI)).toFloat() * 0.62f))
            val b3y = h * (0.74f - ((((phase + 4.1f) % (2 * PI)) / (2 * PI)).toFloat() * 0.56f))
            drawCircle(Color(0xFF38BDF8).copy(alpha = 0.42f), w * 0.048f, Offset(w * 0.15f, b1y))
            drawCircle(Color.White.copy(alpha = 0.7f), w * 0.015f, Offset(w * 0.138f, b1y - w * 0.012f))
            drawCircle(Color(0xFFF472B6).copy(alpha = 0.42f), w * 0.04f, Offset(w * 0.86f, b2y))
            drawCircle(Color(0xFF34D399).copy(alpha = 0.42f), w * 0.032f, Offset(w * 0.22f, b3y))
        }
        "fx_orbit" -> {
            val ox = cx + cos(phase) * w * 0.42f
            val oy = cy + sin(phase) * h * 0.16f
            if (sin(phase) >= 0f) {
                drawCircle(Color(0xFF38BDF8), w * 0.046f, Offset(ox, oy))
                drawCircle(Color.White.copy(alpha = 0.7f), w * 0.015f, Offset(ox - w * 0.012f, oy - w * 0.012f))
            }
            val ox2 = cx + cos(phase + PI.toFloat()) * w * 0.42f
            val oy2 = cy + sin(phase + PI.toFloat()) * h * 0.16f
            drawStarSpark(Offset(ox2, oy2), w * 0.058f, Color(0xFFF59E0B))
        }
        "fx_lightning" -> {
            val pulse = 0.6f + 0.4f * sin(phase * 2f)
            drawMiniBolt(Offset(w * 0.13f, h * 0.36f), w * 0.068f * pulse, Color(0xFFFBBF24))
            drawMiniBolt(Offset(w * 0.87f, h * 0.44f), w * 0.064f * (1.2f - pulse * 0.4f), Color(0xFF22C977))
        }
        "fx_aurora" -> {
            drawStarSpark(Offset(w * 0.14f, h * 0.20f), w * 0.052f * s1, Color(0xFFEC4899))
            drawStarSpark(Offset(w * 0.86f, h * 0.22f), w * 0.052f * s2, Color(0xFF38BDF8))
        }
        "fx_frost_blizzard", "fx_borealis_flurry" -> {
            drawFrostBlizzardFxFront(w, h, phase)
        }
        "fx_glacier_palace", "fx_glacier_prisms" -> {
            drawGlacierPalaceFxFront(w, h, phase)
        }
        "fx_sky_lanterns", "fx_lantern_flotilla" -> {
            drawSkyLanternFestivalFxFront(w, h, phase)
        }
        "fx_sundrop_bloom", "fx_sundrop_petals" -> {
            drawSundropBloomFxFront(w, h, phase)
        }
        "fx_fairy_godmother", "theme_glass_slipper" -> {
            drawFairyGodmotherFxFront(w, h, phase)
        }
        "fx_midnight_chime", "theme_midnight_ball" -> {
            drawMidnightChimeFxFront(w, h, phase)
        }
        "fx_jindouyun_cloud", "theme_wukong_huaguoshan" -> {
            drawJindouyunFxFront(w, h, phase)
        }
        "fx_ruyi_orbit", "theme_wukong_heaven" -> {
            drawRuyiOrbitFxFront(w, h, phase)
        }
    }

    if (mood == PipMood.CHEER || mood == PipMood.FEVER || mood == PipMood.VICTORY) {
        drawStarSpark(Offset(w * 0.14f, h * 0.22f), w * 0.052f * s1, Color(0xFFF59E0B))
        drawStarSpark(Offset(w * 0.86f, h * 0.18f), w * 0.048f * s2, Color(0xFF38BDF8))
    }
}

internal val mascotScratchPathA = Path()
internal val mascotScratchPathB = Path()

internal fun DrawScope.drawMiniBolt(center: Offset, r: Float, color: Color) {
    val p = mascotScratchPathA.apply {
        rewind()
        moveTo(center.x + r * 0.2f, center.y - r)
        lineTo(center.x - r * 0.55f, center.y + r * 0.05f)
        lineTo(center.x, center.y + r * 0.05f)
        lineTo(center.x - r * 0.2f, center.y + r)
        lineTo(center.x + r * 0.55f, center.y - r * 0.05f)
        lineTo(center.x, center.y - r * 0.05f)
        close()
    }
    drawPath(p, color)
}

internal fun DrawScope.drawPointedEar(
    tip: Offset,
    baseLeft: Offset,
    baseRight: Offset,
    outerColor: Color,
    innerColor: Color
) {
    val outer = mascotScratchPathA.apply {
        rewind()
        moveTo(baseLeft.x, baseLeft.y)
        quadraticTo(tip.x - (baseRight.x - baseLeft.x) * 0.12f, tip.y, tip.x, tip.y)
        quadraticTo(tip.x + (baseRight.x - baseLeft.x) * 0.18f, tip.y, baseRight.x, baseRight.y)
        close()
    }
    drawPath(outer, outerColor)

    val center = Offset((tip.x + baseLeft.x + baseRight.x) / 3f, (tip.y + baseLeft.y + baseRight.y) / 3f)
    fun lerp(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    val inner = mascotScratchPathA.apply {
        rewind()
        moveTo(lerp(center, baseLeft, 0.55f).x, lerp(center, baseLeft, 0.55f).y)
        lineTo(lerp(center, tip, 0.62f).x, lerp(center, tip, 0.62f).y)
        lineTo(lerp(center, baseRight, 0.55f).x, lerp(center, baseRight, 0.55f).y)
        close()
    }
    drawPath(inner, innerColor)
}

internal fun DrawScope.drawHappyArcEye(center: Offset, radius: Float, color: Color) {
    val path = mascotScratchPathA.apply {
        rewind()
        moveTo(center.x - radius, center.y + radius * 0.32f)
        quadraticTo(center.x, center.y - radius * 1.15f, center.x + radius, center.y + radius * 0.32f)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = (radius * 0.34f).coerceAtLeast(1.8f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

internal fun DrawScope.drawBigHappySmile(
    center: Offset,
    width: Float,
    height: Float,
    inkColor: Color
) {
    val halfW = width * 0.5f
    val topY = center.y - height * 0.10f
    val smilePath = mascotScratchPathA.apply {
        rewind()
        moveTo(center.x - halfW, topY)
        quadraticTo(center.x, topY + height * 0.14f, center.x + halfW, topY)
        quadraticTo(center.x + halfW * 0.85f, topY + height * 1.05f, center.x, topY + height * 1.05f)
        quadraticTo(center.x - halfW * 0.85f, topY + height * 1.05f, center.x - halfW, topY)
        close()
    }
    drawPath(smilePath, Color(0xFFBE123C))
    val tonguePath = mascotScratchPathB.apply {
        rewind()
        moveTo(center.x - halfW * 0.54f, topY + height * 0.62f)
        quadraticTo(center.x, topY + height * 0.36f, center.x + halfW * 0.54f, topY + height * 0.62f)
        quadraticTo(center.x, topY + height * 1.04f, center.x - halfW * 0.54f, topY + height * 0.62f)
        close()
    }
    drawPath(tonguePath, Color(0xFFFB7185))
    drawPath(
        path = smilePath,
        color = inkColor,
        style = Stroke(width = (width * 0.11f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

internal fun DrawScope.drawStarSpark(center: Offset, r: Float, color: Color) {
    val path = mascotScratchPathA.apply {
        rewind()
        moveTo(center.x, center.y - r)
        quadraticTo(center.x, center.y, center.x + r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + r)
        quadraticTo(center.x, center.y, center.x - r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(path, color)
}

internal fun DrawScope.drawMascotHat(
    hatId: String,
    mascotId: String,
    cx: Float,
    headTop: Float,
    bodyW: Float,
    eyeY: Float,
    w: Float,
    h: Float,
    frostCache: FrostBrushCache? = null,
    cinderellaCache: CinderellaBrushCache? = null,
    wukongCache: WukongBrushCache? = null,
    fxPhase: Float = 0f
) {
    when (hatId) {
        "hat_crown" -> {
            val primary = Color(0xFFFBBF24)
            val rim = Color(0xFFF59E0B)
            val cw = bodyW * 0.54f
            val ch = h * 0.19f
            val baseY = headTop + h * 0.04f
            val crownPath = mascotScratchPathA.apply {
                rewind()
                moveTo(cx - cw * 0.45f, baseY)
                lineTo(cx - cw * 0.52f, baseY - ch * 0.85f)
                lineTo(cx - cw * 0.18f, baseY - ch * 0.42f)
                lineTo(cx, baseY - ch * 1.12f)
                lineTo(cx + cw * 0.18f, baseY - ch * 0.42f)
                lineTo(cx + cw * 0.52f, baseY - ch * 0.85f)
                lineTo(cx + cw * 0.45f, baseY)
                close()
            }
            drawPath(crownPath, primary)
            drawRoundRect(rim, Offset(cx - cw * 0.46f, baseY - h * 0.03f), Size(cw * 0.92f, h * 0.045f), CornerRadius(h * 0.02f, h * 0.02f))
            drawCircle(Color(0xFFEF4444), w * 0.022f, Offset(cx, baseY - ch * 0.34f))
            drawCircle(Color(0xFF38BDF8), w * 0.017f, Offset(cx - cw * 0.25f, baseY - ch * 0.26f))
            drawCircle(Color(0xFF38BDF8), w * 0.017f, Offset(cx + cw * 0.25f, baseY - ch * 0.26f))
        }
        "hat_astro_supernova" -> {
            val haloY = headTop - h * 0.068f
            drawOval(Color(0xFF22D3EE), Offset(cx - bodyW * 0.44f, haloY - h * 0.045f), Size(bodyW * 0.88f, h * 0.09f), style = Stroke(w * 0.024f))
            drawOval(Color(0xFFFF7EB6), Offset(cx - bodyW * 0.30f, haloY - h * 0.028f), Size(bodyW * 0.60f, h * 0.056f), style = Stroke(w * 0.016f))
            drawCircle(Color(0xFF22D3EE), w * 0.028f, Offset(cx - bodyW * 0.32f, haloY - h * 0.02f))
            drawCircle(Color.White, w * 0.011f, Offset(cx - bodyW * 0.33f, haloY - h * 0.028f))
            drawCircle(Color(0xFF22D3EE), w * 0.028f, Offset(cx + bodyW * 0.32f, haloY - h * 0.02f))
            drawCircle(Color.White, w * 0.011f, Offset(cx + bodyW * 0.31f, haloY - h * 0.028f))
            drawStarSpark(Offset(cx, haloY - h * 0.065f), w * 0.064f, Color(0xFFFF7EB6))
            drawCircle(Color.White, w * 0.020f, Offset(cx, haloY - h * 0.065f))
        }
        "hat_visor" -> {
            val vw = bodyW * 0.84f
            val vh = h * 0.145f
            drawRoundRect(Color(0xFF0EA5E9).copy(alpha = 0.82f), Offset(cx - vw * 0.5f, eyeY - vh * 0.52f), Size(vw, vh), CornerRadius(vh * 0.45f, vh * 0.45f))
            drawRoundRect(Color(0xFF0369A1), Offset(cx - vw * 0.5f, eyeY - vh * 0.52f), Size(vw, vh), CornerRadius(vh * 0.45f, vh * 0.45f), style = Stroke(w * 0.025f))
            drawLine(Color.White.copy(alpha = 0.65f), Offset(cx - vw * 0.3f, eyeY - vh * 0.25f), Offset(cx - vw * 0.14f, eyeY + vh * 0.22f), w * 0.03f, StrokeCap.Round)
        }
        "hat_beanie" -> {
            val bw = bodyW * 0.72f
            val bh = h * 0.21f
            drawOval(Color(0xFFF43F5E), Offset(cx - bw * 0.5f, headTop - bh * 0.52f), Size(bw, bh))
            drawRoundRect(Color(0xFFE11D48), Offset(cx - bw * 0.53f, headTop - h * 0.015f), Size(bw * 1.06f, h * 0.07f), CornerRadius(h * 0.035f, h * 0.035f))
            drawCircle(Color(0xFFFFE4E6), w * 0.055f, Offset(cx, headTop - bh * 0.58f))
        }
        "hat_headphones" -> {
            val bandPath = mascotScratchPathA.apply {
                rewind()
                moveTo(cx - bodyW * 0.50f, eyeY - h * 0.02f)
                cubicTo(cx - bodyW * 0.52f, headTop - h * 0.14f, cx + bodyW * 0.52f, headTop - h * 0.14f, cx + bodyW * 0.50f, eyeY - h * 0.02f)
            }
            drawPath(bandPath, Color(0xFF4F46E5), style = Stroke(w * 0.048f, cap = StrokeCap.Round))
            drawRoundRect(Color(0xFF6366F1), Offset(cx - bodyW * 0.58f, eyeY - h * 0.07f), Size(w * 0.10f, h * 0.17f), CornerRadius(w * 0.05f, w * 0.05f))
            drawRoundRect(Color(0xFF6366F1), Offset(cx + bodyW * 0.48f, eyeY - h * 0.07f), Size(w * 0.10f, h * 0.17f), CornerRadius(w * 0.05f, w * 0.05f))
        }
        "hat_halo" -> {
            drawOval(Color(0xFFFBBF24), Offset(cx - bodyW * 0.34f, headTop - h * 0.15f), Size(bodyW * 0.68f, h * 0.09f), style = Stroke(w * 0.042f))
        }
        "hat_mochi_bow" -> {
            val by = headTop + h * 0.01f
            drawOval(Color(0xFFEC4899), Offset(cx - w * 0.14f, by - h * 0.06f), Size(w * 0.13f, h * 0.10f))
            drawOval(Color(0xFFEC4899), Offset(cx + w * 0.01f, by - h * 0.06f), Size(w * 0.13f, h * 0.10f))
            drawCircle(Color(0xFFFCE7F3), w * 0.036f, Offset(cx, by - h * 0.01f))
        }
        "hat_kibo_wizard" -> {
            val brimY = headTop + h * 0.02f
            drawOval(Color(0xFF4338CA), Offset(cx - bodyW * 0.44f, brimY - h * 0.04f), Size(bodyW * 0.88f, h * 0.09f))
            val cone = mascotScratchPathA.apply {
                rewind()
                moveTo(cx - bodyW * 0.28f, brimY)
                lineTo(cx + w * 0.04f, headTop - h * 0.25f)
                lineTo(cx + bodyW * 0.28f, brimY)
                close()
            }
            drawPath(cone, Color(0xFF4F46E5))
            drawStarSpark(Offset(cx, headTop - h * 0.08f), w * 0.04f, Color(0xFFFDE047))
        }
        "hat_frost_tiara" -> {
            drawFrostQueenTiara(cx, headTop, bodyW, w, h, frostCache = frostCache)
        }
        "hat_frost_veil_crown" -> {
            drawSnowflakeCoronetHat(cx, headTop, bodyW, w, h)
        }
        "hat_glass_tiara" -> {
            drawGlassSlipperTiara(cx, headTop, bodyW, w, h, cinderellaCache = cinderellaCache)
        }
        "hat_bibbidi_fascinator" -> {
            drawBibbidiCircletHat(cx, headTop, bodyW, w, h)
        }
        "hat_sun_diadem" -> {
            drawSunDiademTiara(cx, headTop, bodyW, w, h)
        }
        "hat_floral_braid_crown" -> {
            drawWildflowerGarlandCrown(cx, headTop, bodyW, w, h)
        }
        "hat_pascal_pal" -> {
            drawCrownlingChameleonHat(cx, headTop, bodyW, w, h)
        }
        "hat_phoenix_crown" -> {
            drawPhoenixFeatherCrown(cx, headTop, bodyW, w, h, fxPhase = fxPhase, wukongCache = wukongCache)
        }
        "hat_sage_headband" -> {
            drawGoldenFilletHat(cx, headTop, bodyW, fxPhase = fxPhase, wukongCache = wukongCache)
        }
        "hat_bloop_tiara" -> {
            val px = (w / 18f)
            val py = (h / 18f)
            val baseY = headTop - 0.1f * py
            val gold = Color(0xFFFACC15)
            val goldShade = Color(0xFFCA8A04)
            drawRect(goldShade, Offset(cx - 3.6f * px, baseY - 1.1f * py), Size(7.2f * px, 1.2f * py))
            drawRect(gold, Offset(cx - 3.6f * px, baseY - 2.1f * py), Size(1.5f * px, 1.4f * py))
            drawRect(gold, Offset(cx - 0.9f * px, baseY - 2.9f * py), Size(1.8f * px, 2.2f * py))
            drawRect(gold, Offset(cx + 2.1f * px, baseY - 2.1f * py), Size(1.5f * px, 1.4f * py))
            drawRect(Color(0xFFEF4444), Offset(cx - 0.5f * px, baseY - 1.7f * py), Size(1.0f * px, 0.9f * py))
        }
        else -> {
            if (mascotId == "mascot_pip") {
                drawMiniBolt(Offset(cx + w * 0.01f, headTop - h * 0.06f), w * 0.065f, Color(0xFFFBBF24))
            }
        }
    }
}

/**
 * Clean flat 2D vector robot avatar for Bot Arena opponents.
 */
@Composable
fun BotAvatar2D(
    accentColor: Color,
    variantIndex: Int,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "AI Bot avatar" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f

        drawLine(accentColor, Offset(cx, h * 0.24f), Offset(cx, h * 0.10f), w * 0.06f, StrokeCap.Round)
        drawCircle(accentColor, w * 0.075f, Offset(cx, h * 0.09f))

        drawRoundRect(accentColor.copy(alpha = 0.16f), Offset(w * 0.12f, h * 0.22f), Size(w * 0.76f, h * 0.68f), CornerRadius(w * 0.22f, w * 0.22f))
        drawRoundRect(accentColor, Offset(w * 0.12f, h * 0.22f), Size(w * 0.76f, h * 0.68f), CornerRadius(w * 0.22f, w * 0.22f), style = Stroke(w * 0.055f))
        drawRoundRect(Color(0xFF181E2C), Offset(w * 0.22f, h * 0.36f), Size(w * 0.56f, h * 0.30f), CornerRadius(w * 0.12f, w * 0.12f))

        val eyeY = h * 0.51f
        when (variantIndex % 3) {
            0 -> {
                drawCircle(accentColor, w * 0.065f, Offset(cx - w * 0.12f, eyeY))
                drawCircle(accentColor, w * 0.065f, Offset(cx + w * 0.12f, eyeY))
            }
            1 -> {
                drawRoundRect(accentColor, Offset(cx - w * 0.18f, eyeY - h * 0.045f), Size(w * 0.12f, h * 0.09f), CornerRadius(w * 0.04f, w * 0.04f))
                drawRoundRect(accentColor, Offset(cx + w * 0.06f, eyeY - h * 0.045f), Size(w * 0.12f, h * 0.09f), CornerRadius(w * 0.04f, w * 0.04f))
            }
            else -> {
                drawHappyArcEye(Offset(cx - w * 0.12f, eyeY + h * 0.01f), w * 0.068f, accentColor)
                drawHappyArcEye(Offset(cx + w * 0.12f, eyeY + h * 0.01f), w * 0.068f, accentColor)
            }
        }
        drawLine(accentColor, Offset(cx - w * 0.10f, h * 0.77f), Offset(cx + w * 0.10f, h * 0.77f), w * 0.045f, StrokeCap.Round)
    }
}
