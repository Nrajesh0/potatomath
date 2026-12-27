package com.example.parity

import com.example.ui.components.*

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import kotlin.math.*

private val shapes = mutableMapOf<String, Path>()

private fun path(d: String) = shapes.getOrPut(d) { PathParser().parsePathString(d).toPath() }

private val cream = Color(0xFFFFF9E8)
private val blush = Color(0xFFFFC5A9)
private val red = Color(0xFFDB1634)
private val wine = Color(0xFF841335)
private val gold = Color(0xFFFFCD61)
private val amber = Color(0xFFB95421)
private val ink = Color(0xFF341228)
private val skin = Color(0xFFFFE3CC)
private val pink = Color(0xFFFF91BC)

private fun DrawScope.shape(
    d: String,
    a: Color,
    b: Color = a,
    y: Int = 0,
    z: Int = 600,
    edge: Color = Color.Transparent,
    l: Float = 2f,
) {
    val p = path(d)
    if (a == b) drawPath(p, a)
    else drawPath(p, Brush.verticalGradient(listOf(a, b), y.toFloat(), z.toFloat()))
    if (edge.alpha > 0) drawPath(p, edge, style = Stroke(l, join = StrokeJoin.Round))
}

private fun DrawScope.line(d: String, c: Color, w: Float) =
    drawPath(path(d), c, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun DrawScope.dot(x: Int, y: Int, r: Int, c: Color, h: Int = r) =
    drawOval(c, Offset((x - r).toFloat(), (y - h).toFloat()), Size(2f * r, 2f * h))

private fun DrawScope.light(x: Int, y: Int, r: Float, c: Color) {
    val p = Offset(x.toFloat(), y.toFloat())
    drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), p, r), r, p)
}

private inline fun DrawScope.pose(
    x: Float,
    y: Float,
    s: Float = 1f,
    a: Float = 0f,
    block: DrawScope.() -> Unit,
) {
    translate(x, y) { rotate(a, Offset.Zero) { scale(s, s, Offset.Zero) { block() } } }
}

private val peach = Color(0xFFF3A67E)
private val copper = Color(0xFFAE503B)
private val cherry = Color(0xFFAC0D2D)
private val coral = Color(0xFFFF655C)
private val snow = Color(0xFFFFFEFA)
private val lemon = Color(0xFFFFEC93)
private val brown = Color(0xFF78321D)
private val rose = Color(0xFFFB4566)
private val sides = intArrayOf(-1, 1)

private fun ramp(x: Float): Float {
    val a = x.coerceIn(0f, 1f)
    return a * a * (3 - 2 * a)
}

private fun Float.wave(a: Float, b: Float) =
    sin(PI.toFloat() * ((this - a) / (b - a)).coerceIn(0f, 1f)).coerceAtLeast(0f)

private fun Float.hold(a: Float, b: Float, c: Float, d: Float) =
    ramp((this - a) / (b - a)) * ramp((d - this) / (d - c))

// The order matches CompanionVoice.playfulReply and wraps after the festival dance.
private enum class Wish { LISTEN, CATCH, KINDLE, FAN, VEIL, GUIDE, SEND, HOME }

private class Motion(val t: Float, val act: Wish?, val u: Float, val mood: PipMood) {
    fun beat(w: Wish, a: Float = 0.04f, b: Float = 0.31f, c: Float = 0.62f, d: Float = 0.97f) =
        if (w == act) u.hold(a, b, c, d) else 0f

    val listen = beat(Wish.LISTEN)
    val caught = beat(Wish.CATCH, 0.02f, 0.32f, 0.54f, 0.83f)
    val blow = beat(Wish.KINDLE, 0.05f, 0.22f, 0.43f, 0.58f)
    val fire = beat(Wish.KINDLE, 0.35f, 0.51f, 0.71f, 0.96f)
    val fan = beat(Wish.FAN, 0.1f, 0.39f, 0.68f, 0.99f)
    val mask = beat(Wish.VEIL, 0.08f, 0.36f, 0.63f, 0.88f)
    val guide = beat(Wish.GUIDE)
    val send = beat(Wish.SEND, 0.02f, 0.34f, 0.63f, 0.95f)
    val dance = beat(Wish.HOME)
    val gaze = sin(t * 1.571f)
    val breath = sin(t * 3.14159f)
    val move = if (act == null) 0f else u.wave(0f, 0.115f)
    val power = fire + mask + fan + guide + send + dance
    val jump =
        when (act) {
            Wish.HOME -> u.wave(0.08f, 0.44f) * 36 + u.wave(0.44f, 0.89f) * 38
            Wish.FAN -> u.wave(0.15f, 0.89f) * 36
            Wish.CATCH -> u.wave(0.1f, 0.59f) * 22
            Wish.SEND -> u.wave(0.18f, 0.86f) * 30
            else -> 0f
        }
    val bob = 7 * breath - jump + 9 * move + 5 * blow
    val tilt =
        2.7f * gaze - 14 * listen + 9 * caught - 9 * blow +
            guide * 11 * sin(u * 7) +
            dance * 12 * sin(u * 13) +
            6 * move
    val oops = mood == PipMood.OOPS || listen > 0.45f || send > 0.48f
    val joy =
        mood == PipMood.CHEER ||
            mood == PipMood.VICTORY ||
            dance > 0.27f ||
            fire > 0.57f ||
            fan > 0.53f
    val wink = caught > 0.3f || (act == Wish.VEIL && u in 0.81f..0.93f)
    val focus = mood == PipMood.FOCUSED || guide > 0.5f
    val hand = 37 * fire + 58 * send + 25 * blow + 26 * guide + 14 * dance + 9 * breath
}

private fun DrawScope.flower(x: Float, y: Float, s: Float, col: Color = cream, angle: Float = 0f) {
    pose(x, y, s, angle) {
        repeat(5) {
            rotate(it * 72f, Offset.Zero) {
                shape(
                    "M0 1C-18 -10 -8 -24 -2 -22L0 -18L3 -22C14 -22 13 -6 0 1",
                    col,
                    if (col == gold) gold else col.copy(alpha = 0.62f),
                    -20,
                    1,
                )
                line(
                    "M0 0L0 -10M0 0L4 -8",
                    if (col == gold) cream else red.copy(alpha = 0.48f),
                    0.9f,
                )
                dot(1, -10, 1, cream)
            }
        }
        dot(0, 0, 3, if (col == gold) cream else coral)
    }
}

private fun DrawScope.spark(x: Float, y: Float, r: Float, col: Color = lemon) {
    if (r < 0.05f) return
    pose(x, y, r) { shape("M0 -1Q0 0 0.84 0Q0 0 0 1Q0 0 -0.84 0Q0 0 0 -1", col) }
}

private fun DrawScope.tuft() {
    val base =
        "M0 0C-57 -43 -92 -129 -37 -188C-19 -219 8 -238 -2 -274C62 -251 95 -155 48 -103Q24 -46 0 0Z"
    shape(base, cream, Color(0xFFFF9569), -224, -15, Color(0xFFFFD58F), 3f)
    shape(
        "M-35 -188C-19 -219 8 -238 -2 -274C32 -259 55 -225 58 -177Q45 -202 28 -213L35 -188Q14 -205 -3 -211L1 -185Q-11 -199 -24 -201Z",
        red,
        Color(0xFFFF817B),
        -270,
        -184,
    )
    shape("M-6 -261Q29 -246 40 -214Q12 -247 -6 -261", Color(0xFFFF8193))
    shape("M-41 -171Q-52 -116 -10 -72L-7 -92L17 -60Q-6 -73 -24 -101Z", cream.copy(alpha = 0.59f))
    line("M-39 -161Q-42 -114 -22 -87", snow.copy(alpha = 0.74f), 3f)
}

private fun DrawScope.tails(m: Motion) {
    for (i in 0..8) {
        val side = if (i % 2 == 0) 1f else -1f
        val j = i / 2
        val a =
            when (j) {
                0 -> 35f
                1 -> 59f
                2 -> 84f
                3 -> 104f
                else -> 130f
            }
        val r =
            when (j) {
                0 -> 323f
                1 -> 268f
                2 -> 232f
                3 -> 235f
                else -> 208f
            }
        val sway = 5 * sin(m.t * 1.5708f - i * 0.72f) + m.guide * 11 * sin(10 * m.u - i * 0.54f)
        val f = if (m.act == Wish.FAN) m.u.wave(0.03f + i * 0.042f, 0.61f + i * 0.04f) else 0f
        pose(273f, 504f, 1f, side * (a + sway - 13 * m.fan - 18 * f - 7 * m.dance)) {
            scale(
                side * (0.98f + 0.11f * f),
                (r / 274f) * (0.958f + 0.049f * cos(m.t * 1.571f + i) + 0.05f * f),
                Offset.Zero,
            ) {
                tuft()
                if (m.power > 0) spark(14f, -224f, m.power * (10 + 7 * sin(m.u * 22 + i)), cream)
            }
        }
    }
}

private fun DrawScope.lantern(t: Float, p: Float) {
    lanternHandle()
    light(0, 93, 111f + 48 * p, gold.copy(alpha = 0.38f + 0.12f * sin(t * 3.14159f) + 0.41f * p))
    lanternBody()
    rotate(-15 * sin(3.14159f * t), Offset(0f, 150f)) { lanternTassel() }
}

private fun DrawScope.lanternHandle() {
    line("M-30 53C-40 -10 32 -14 33 53", brown, 6f)
    line("M-28 48Q-29 19 -13 11", gold, 2f)
}

private fun DrawScope.lanternBody() {
    for (y in listOf(46, 147)) {
        shapeBar(-31f, y - 7f, 62f, 15f, brown)
        shapeBar(-27f, y - 5f, 54f, 10f, amber)
        dot(-19, y, 3, lemon, 4)
    }
    dot(0, 95, 61, amber, 48)
    dot(0, 95, 59, gold, 46)
    dot(0, 95, 56, lemon, 44)
    light(0, 95, 68f, snow)
    light(0, 95, 51f, snow)
    for (i in -2..2) {
        val w = if (abs(i) == 2) 44f else 56f
        drawLine(amber.copy(alpha = 0.19f), Offset(-w, 95 + i * 16f), Offset(w, 95 + i * 16f), 1.4f)
    }
    flower(0f, 95f, 1.17f, coral)
}

private fun DrawScope.lanternTassel() {
    shape(
        "M0 157Q-16 176 -16 213Q0 219 16 213Q13 171 0 157",
        lemon,
        Color(0xFFFF9D14),
        160,
        213,
        amber,
    )
    line("M-3 171L-5 211 M4 181L6 212", cream, 3f)
    dot(0, 160, 11, amber, 7)
    dot(0, 159, 9, gold, 6)
}

private fun DrawScope.shapeBar(x: Float, y: Float, w: Float, h: Float, c: Color) =
    drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(3f))

private enum class Silk(
    val main: Color,
    val shadow: Color,
    val mid: Color,
    val shine: Color,
    val lining: Color,
) {
    Festival(red, wine, cherry, rose, coral),
    Indigo(
        Color(0xFF6356CB),
        Color(0xFF201845),
        Color(0xFF41318E),
        Color(0xFFB1A5FF),
        Color(0xFF8C91FF),
    ),
    Jade(
        Color(0xFF169787),
        Color(0xFF073D48),
        Color(0xFF0A6661),
        Color(0xFF82F6BE),
        Color(0xFF49DEC1),
    ),
    Plum(
        Color(0xFFC04185),
        Color(0xFF521444),
        Color(0xFF862267),
        Color(0xFFFF92D8),
        Color(0xFFFF7EB5),
    ),
}

private fun DrawScope.costume(m: Motion, silk: Silk) {
    val red = silk.main
    val wine = silk.shadow
    val cherry = silk.mid
    val rose = silk.shine
    val coral = silk.lining
    for (i in sides) rotate(i * 8 * m.dance, Offset(283f, 614f)) {
        dot(283 + 16 * i, 648, 18, peach, 28)
        dot(283 + 16 * i, 647, 16, skin, 27)
        dot(283 + 16 * i, 646, 17, red, 9)
    }
    rotate(3 * m.gaze + 13 * m.dance * sin(13 * m.u) - 5 * m.guide, Offset(284f, 466f)) {
        shape(
            "M278 453Q233 556 148 636Q279 664 404 646Q330 527 301 453",
            cream,
            Color(0xFFFFC6AB),
            528,
            653,
            copper,
        )
        shape("M292 477Q275 600 325 628L278 647L229 626Q269 578 292 477", cream, skin, 490, 630)
        shape("M229 634Q285 663 337 613L346 641Q302 664 228 646Z", red, cherry, 615, 650)
        shape("M285 492L251 628L272 635L284 608L303 635L324 620Z", blush, cream, 498, 632)
        line("M286 541L267 618 M298 559L309 611", snow, 2f)
        spark(286f, 625f, 7f, snow)
        line("M276 515L270 617M284 520L299 616", snow, 3f)
        for (i in sides) scale(-i.toFloat(), 1f, Offset(282f, 500f)) {
            shape(
                "M269 478Q228 559 147 643L181 667Q230 620 282 502L278 478",
                peach,
                cream,
                548,
                664,
                gold,
            )
            shape("M252 467Q175 482 108 634Q226 636 273 472Z", rose, cherry, 471, 623, lemon, 3f)
            shape(
                "M275 467C233 547 190 576 157 641C214 630 249 572 275 509Z",
                wine,
                red,
                468,
                636,
                lemon,
                3f,
            )
            line("M261 486Q223 545 172 598", gold, 3f)
            flower(143f, 600f, 0.64f)
            flower(227f, 586f, 0.52f)
            spark(155f, 573f, 8f)
            spark(213f, 549f, 7f)
            shape("M257 547L217 617L250 582", cream.copy(alpha = 0.15f))
        }
    }
    shape(
        "M206 435Q244 372 284 384Q330 378 356 442L318 486L239 482Z",
        cream,
        Color(0xFFFFD689),
        398,
        471,
        copper,
    )
    // Fixed shoulders, with the neck extending beneath the rotating jaw.
    shape(
        "M262 341 L298 341 L298 381 Q298 388 310 393 L282 420 L253 393 Q262 389 262 380Z",
        Color(0xFFDA8F74),
        skin,
        362,
        397,
        Color(0xFFDD9878),
        1.6f,
    )
    line("M268 381Q279 387 291 381", Color(0xFFFFCEAC), 2f)
    line("M251 389L283 420L312 391", wine, 13f)
    line("M240 397L283 436M317 397L277 445", gold, 13f)
    line("M254 394L282 418L307 394", snow, 9f)
    rotate(
        -4 * m.breath - 43 * m.caught - 29 * m.fan - 23 * m.dance - 12 * m.send,
        Offset(330f, 423f),
    ) {
        shape(
            "M322 414C339 414 354 452 386 480L443 550Q472 591 434 640Q415 604 363 561Q319 520 316 465Z",
            red,
            wine,
            420,
            638,
            gold,
            3f,
        )
        shape(
            "M328 420Q342 441 392 480Q458 534 418 613Q335 541 318 464Z",
            cherry,
            coral,
            416,
            594,
            gold,
        )
        shape("M444 541Q435 565 407 589L372 563L418 612Q442 591 444 541", cream, gold, 541, 612)
        flower(369f, 493f, 0.77f)
        flower(399f, 535f, 1.21f)
        spark(347f, 474f, 5f)
        if (m.caught + m.fan + m.dance > 0.12f) {
            dot(431, 512, 17, copper, 20)
            dot(431, 512, 15, skin, 18)
        }
    }
    shape(
        "M180 410Q206 373 222 409Q250 438 237 500L163 552Q174 478 180 410",
        red,
        wine,
        401,
        528,
        gold,
    )
    shape("M238 437Q285 445 326 437L322 489Q282 498 241 487Z", red, wine, 439, 486, amber)
    for (i in sides) scale(i.toFloat(), 1f, Offset(286f, 474f)) {
        line("M286 471C231 436 239 507 286 471", amber, 8f)
        line("M286 471C231 436 239 507 286 471", gold, 5f)
        rotate(-8 * m.breath, Offset(286f, 475f)) {
            line("M289 476Q296 493 293 517", gold, 4f)
            shape("M294 516L288 551L304 550L299 516Z", gold, amber, 516, 553)
            dot(295, 513, 6, lemon)
        }
    }
    line("M286 469C258 433 313 433 286 469", gold, 5f)
    dot(286, 473, 11, gold)
    dot(286, 473, 8, amber)
    dot(283, 469, 4, lemon)
}

private fun DrawScope.foxMask(m: Motion) {
    val p = m.mask
    pose(361f - 81 * p, 181f + 102 * p - 44 * sin(p * PI.toFloat()), 1 + 1.05f * p, 16 * (1 - p)) {
        shape(
            "M-52 -6Q-66 -56 -53 -60Q-40 -60 -16 -39L-6 -39Q-4 -72 11 -76Q37 -65 44 -26Q64 -6 62 15Q60 39 15 48Q-34 53 -52 -6",
            snow,
            skin,
            -27,
            48,
            amber,
            3f,
        )
        shape("M-45 -16Q-53 -32 -50 -51Q-33 -44 -24 -33Z", red, cherry, -52, -13)
        shape("M6 -43Q4 -57 12 -66Q27 -54 31 -37Z", red)
        shape(
            "M-38 -1Q-20 -10 8 -1Q-12 -1 -22 6Q-29 8 -38 -1 M27 -5Q24 -14 32 -29Q42 -17 27 -5",
            ink,
        )
        line("M-37 -3Q-12 -16 7 -2 M24 -5Q24 -21 30 -29", red, 2.8f)
        shape(
            "M-13 -31Q2 -36 12 -22Q-3 -21 -13 -31 M-28 -22Q-23 -29 -17 -21Q-22 -17 -28 -22 M35 10Q46 -4 50 10Q43 19 35 10",
            cherry,
        )
        if (p > 0.4f) {
            light(-16, 0, 10f, gold)
            light(30, -15, 9f, gold)
            dot(-16, 0, 2, cream, 5)
            dot(30, -15, 2, cream, 5)
        }
        line("M-29 32Q-27 63 1 41M5 43Q55 68 50 44Q45 34 5 43", wine, 9f)
        line("M-29 32Q-27 63 1 41M5 43Q55 68 50 44Q45 34 5 43", red, 5f)
        dot(5, 43, 6, wine)
        dot(4, 42, 4, rose)
        rotate(-35f - 5 * m.breath + 21 * p, Offset(15f, 46f)) {
            line("M16 44L20 105M20 42L55 84", wine, 5f)
            for (i in 0..1) pose(20f + 34 * i, 102f - 20 * i, 1f - 0.31f * p, -16f * i) {
                shape("M0 0Q-11 5 -10 35L11 35Q9 8 0 0", red, wine, 0, 35, wine)
                line("M-4 9L-5 31", rose, 2f)
                dot(0, 0, 6, cherry)
            }
        }
    }
}

private fun DrawScope.face(m: Motion) {
    val wink = m.wink
    for (i in sides) {
        val left = i < 0
        val x = if (left) 232f else 323f
        dot(if (left) 224 else 333, 331, 25, Color(0x4AFF767B), 12)
        pose(x, 295f) {
            val brow = if (m.oops) -9f else if (m.focus) 7f else 0f
            pose(0f, -44f + brow, 1f, i * (if (m.focus) -19f else if (m.oops) 18f else 4f)) {
                line("M-21 0Q-1 -9 21 0", brown, 5f)
            }
            val blink = (m.t % 3f).wave(1.39f, 1.56f)
            val closed = m.joy || m.blow > 0.36f || (wink && left)
            if (closed) {
                line(if (m.blow > 0.36f) "M-26 -3Q0 14 25 -3" else "M-26 1Q0 -23 25 1", ink, 8f)
                if (wink) line("M-28 1L-38 -3", ink, 5f)
            } else
                scale(
                    1f,
                    (1 - 0.95f * blink) * (if (m.oops) 1.14f else if (m.focus) 0.79f else 1f),
                    Offset.Zero,
                ) {
                    dot(0, 0, 29, snow, 25)
                    translate(3 * m.gaze + 6 * m.caught - 6 * m.blow, -7 * m.send + 4 * m.listen) {
                        drawCircle(
                            Brush.verticalGradient(
                                listOf(ink, Color(0xFFA0002B), Color(0xFFFF5949), gold),
                                -22f,
                                21f,
                            ),
                            22f,
                            Offset.Zero,
                        )
                        dot(0, -3, 16, Color(0xFF430E24), 14)
                        dot(-7, -8, 8, snow)
                        dot(8, 4, 3, snow)
                        line("M-12 8Q1 20 13 8", lemon, 3f)
                        if (m.mood == PipMood.FEVER || m.guide > 0.5f) spark(1f, -2f, 13f)
                    }
                    scale(i.toFloat(), 1f, Offset.Zero) {
                        line("M-29 -7Q-4 -37 28 -6L38 -15", Color(0xFF23131D), 9.5f)
                        line("M24 -10L30 -4", ink, 10f)
                    }
                }
        }
    }
    when {
        m.blow > 0.25f -> dot(272, 340, 6, wine, 5)
        m.oops -> {
            dot(279, 342, 10, wine, 13)
            dot(279, 348, 6, coral, 4)
        }
        m.joy -> {
            shape("M253 335Q279 342 305 335Q281 379 253 335", wine, red, 335, 355)
            dot(279, 349, 10, coral, 4)
        }
        m.focus -> line("M266 342Q278 337 294 341", cherry, 5f)
        wink -> line("M257 337Q282 355 305 330", cherry, 7f)
        else -> line("M257 339Q279 352 301 339", Color(0xFFBD344D), 6f)
    }
}

private fun DrawScope.head(m: Motion) {
    for (i in sides) scale(-i.toFloat(), 1f, Offset(272f, 207f)) {
        val twitch =
            sin(m.t * 5.236f) * 2 + (if (i < 0) 1f else -0.6f) * m.listen * (17 + 9 * sin(24 * m.u))
        rotate(twitch, Offset(197f, 172f)) {
            shape("M163 218Q111 160 155 45Q236 91 260 151Z", cherry, cream, 64, 177, copper, 3f)
            shape(
                "M162 201Q142 152 155 117L163 131Q154 113 169 90L186 113L199 125L197 101L216 114L216 95Q245 121 243 146",
                cream,
                blush,
                105,
                203,
            )
            line("M160 60Q188 143 207 160", brown.copy(alpha = 0.42f), 3f)
            line("M163 53Q211 86 236 114", lemon, 2f)
            shape("M171 189L160 174L180 170L157 149Q182 152 205 168", cream)
        }
    }
    shape(
        "M142 270Q105 181 223 144Q316 109 390 174Q435 229 416 288Q449 376 375 387L351 381Q281 315 191 378Q105 398 137 287Z",
        cream,
        peach,
        193,
        387,
        copper,
        3f,
    )
    drawOval(
        Brush.verticalGradient(listOf(snow, Color(0xFFFFF2E7), Color(0xFFFFD3BE)), 184f, 381f),
        Offset(175f, 178f),
        Size(207f, 201f),
    )
    line("M194 336Q211 378 277 380Q348 380 366 336", Color(0xFFE3967D), 2f)
    for (i in sides) scale(-i.toFloat(), 1f, Offset(274f, 215f)) {
        rotate(2 * m.breath + m.fan * 4, Offset(185f, 245f)) {
            shape(
                "M248 153Q167 153 136 272C117 316 109 363 145 377L140 359Q154 384 177 386L168 376Q184 398 220 381Q182 361 186 290L194 271Q190 225 246 198",
                snow,
                Color(0xFFFFDFBE),
                215,
                377,
                Color(0xFFE29974),
                2.4f,
            )
            shape(
                "M168 238Q151 304 193 324Q162 300 168 238 M153 312Q144 373 182 381Q158 366 153 312",
                Color(0xFFE69F78),
            )
            line("M137 314Q142 289 150 274", cream, 5f)
        }
    }
    shape(
        "M143 257Q138 128 279 133Q376 127 398 241Q351 214 311 191Q306 222 351 260Q310 267 280 229L292 261Q241 256 243 204Q205 252 189 276Q183 238 225 189Q166 228 143 257",
        cream,
        Color(0xFFFFE2C1),
        135,
        263,
        Color(0xFFFFCDAB),
    )
    shape(
        "M186 272Q187 237 248 192Q239 243 289 258Q243 254 241 213Q211 251 186 272M280 193Q279 242 342 259Q290 259 280 223L292 259Q274 239 280 193",
        Color(0xFFEAAD8C),
    )
    shape("M165 218Q205 145 254 150Q218 157 192 198L236 161Q183 223 165 218", snow)
    dot(253, 192, 6, snow, 13)
    dot(267, 195, 4, snow, 8)
    face(m)
    foxMask(m)
    if (m.mask < 0.2f) flower(312f, 205f, 1.06f, gold)
}

private fun DrawScope.petals(m: Motion) {
    for (i in 0..15) {
        val f = (m.t / 6 + i * 0.267f) % 1f
        val x = 268 + (if (i % 2 == 0) -1 else 1) * (219 + 16 * sin(6.283f * f + i))
        pose(x, 42 + f * 626, sin(3.14159f * f) * (0.51f + i % 4 * 0.131f), i * 53 + f * 200) {
            shape("M-16 7Q-12 -12 9 -11L16 -15Q16 3 -2 5L-5 2Z", cream, pink, -15, 4)
        }
    }
    if (m.act == Wish.CATCH) {
        val r = m.u
        val f = r.hold(0f, 0.12f, 0.74f, 0.91f)
        if (f > 0f) {
            val a = ramp(r / 0.43f)
            val b = ramp((r - 0.44f) / 0.41f)
            val x = 454 - 11 * a - 263 * b
            val y = 98 + 292 * a + 82 * b - 52 * sin(b * 3.14159f)
            light(x.toInt(), y.toInt(), 60f, pink.copy(alpha = 0.65f * f))
            flower(x, y, f, cream, 360 * r)
        }
    }
    if (m.power > 0f)
        for (i in 0..14) {
            val a = i * 0.418879f + m.u * 5.7f
            val x = 263 + 219 * cos(a)
            val y = 419 + 118 * sin(a * 2) - 229 * m.send * m.u
            val s = m.power * (9 + 7 * sin(17 * m.u + i))
            light(x.toInt(), y.toInt(), s * 2.8f, gold.copy(alpha = 0.6f * m.power))
            spark(x, y, s)
        }
}

private fun DrawScope.hairpin(id: String, m: Motion) {
    when (id) {
        "hat_akari_moon" -> {
            shape(
                "M292 114C247 121 267 184 309 146C289 193 221 134 292 114Z",
                lemon,
                gold,
                112,
                170,
                amber,
            )
            spark(300f, 130f, 10f + 2 * m.breath, gold)
            spark(245f, 153f, 7f, gold)
        }
        "hat_akari_sakura" -> {
            rotate(m.breath * 5 - m.tilt * 0.45f, Offset(179f, 184f)) {
                for (i in 0..2) {
                    val x = 156 + i * 13
                    val y = 216 + i * 12
                    drawLine(amber, Offset(x.toFloat(), 187f), Offset(x.toFloat(), y.toFloat()), 3f)
                    dot(x, y, 6, gold, 9)
                    dot(x - 1, y - 2, 4, cream, 6)
                }
            }
            flower(191f, 166f, 1.18f, rose)
            flower(154f, 177f, 0.93f, pink)
            flower(178f, 190f, 0.75f, cream)
        }
    }
}

private fun DrawScope.drawAkari(
    seconds: Float,
    action: Wish?,
    progress: Float,
    mood: PipMood,
    hat: String,
    silk: Silk,
    effect: String,
) {
    val m = Motion(seconds, action, progress.coerceIn(0f, 1f), mood)
    val s = min(size.width / 578f, size.height / 812f)
    translate((size.width - 532 * s) * 0.5f, (size.height - 726 * s) * 0.5f) {
        scale(s, s, Offset.Zero) {
            if (effect == "fx_akari_lanterns") {
                for (i in 0..5) {
                    val f = (seconds / 8 + i / 6f) % 1f
                    pose(
                        266 + sides[i % 2] * (245 + 19 * sin(f * 6.283f + i)),
                        655 - 620 * f,
                        0.34f * sin(PI.toFloat() * f),
                    ) {
                        lantern(seconds, 0f)
                    }
                }
            }
            run {
                light(269, 340, 294f, Color(0x70F12C61))
                drawCircle(
                    Color(0x99FF598F),
                    207f + m.breath * 3,
                    Offset(273f, 258f),
                    style = Stroke(3.8f),
                )
                drawCircle(
                    Color(0x44DA2952),
                    193f + m.breath * 3,
                    Offset(273f, 258f),
                    style = Stroke(1.5f),
                )
                light(268, 702, 115f, Color(0x31FF8A6C))
                drawOval(
                    Color(0x66FF286A),
                    Offset(103f, 688f),
                    Size(324f, 29f),
                    style = Stroke(10f),
                )
                drawOval(
                    Color(0xFFFFD6E4),
                    Offset(103f, 688f),
                    Size(324f, 29f),
                    style = Stroke(3.3f),
                )
                spark(269f, 715f, 18f + 5 * m.breath, snow)
            }
            translate(
                6 * m.gaze - 20 * m.caught - 12 * m.listen - 12 * m.fan - 10 * m.dance,
                m.bob,
            ) {
                rotate(
                    m.dance * 15 * sin(m.u * 13) - 5 * m.guide + -4 * m.caught,
                    Offset(266f, 486f),
                ) {
                    scale(1f + 0.046f * m.move, 1f - 0.058f * m.move, Offset(270f, 600f)) {
                        tails(m)
                        costume(m, silk)
                        rotate(m.tilt, Offset(276f, 370f)) {
                            translate(0f, -12f + 2 * m.breath + 3 * m.blow) {
                                head(m)
                                hairpin(hat, m)
                            }
                        }
                        val lift = ramp((m.u - 0.35f) / 0.52f)
                        val fly = if (m.act == Wish.SEND && m.u < 0.9f) lift else 0f
                        val grip = 203f - m.hand * 0.42f
                        val wrist = 410f - m.hand
                        drawLine(
                            silk.mid,
                            Offset(217f, 437f),
                            Offset(grip, wrist),
                            39f,
                            StrokeCap.Round,
                        )
                        drawLine(gold, Offset(228f, 439f), Offset(grip + 11f, wrist), 3f)
                        pose(grip, wrist) {
                            pose(
                                -24f + fly * 39,
                                0f - fly * 371,
                                1f - 0.74f * fly,
                                9 * sin(m.t * 2.0944f) + 18 * m.guide * sin(m.u * 11) - 12 * m.fire,
                            ) {
                                val returnScale =
                                    if (m.act == Wish.SEND && m.u >= 0.90f) ramp((m.u - 0.90f) * 10)
                                    else 1f - ramp((fly - 0.84f) / 0.16f)
                                if (returnScale > 0.01f)
                                    scale(returnScale, returnScale, Offset.Zero) {
                                        lantern(m.t, m.power)
                                    }
                            }
                            dot(0, 0, 19, brown)
                            dot(0, 0, 16, skin)
                            dot(-2, -3, 13, cream)
                        }
                    }
                }
            }
            petals(m)
            if (effect == "fx_akari_fireflies")
                for (i in 0..13) {
                    val a = seconds * 1.0472f + i * 2.4f
                    val x = 266 + 247 * cos(a)
                    val y = 501 + 119 * sin(a * 2) + 40 * sin(a + i)
                    val r = 7 + 3 * sin(a * 4 + i)
                    light(x.toInt(), y.toInt(), r * 4, gold.copy(alpha = 0.72f))
                    spark(x, y, r, lemon)
                }
        }
    }
}

@Composable
internal fun AkariAvatar(
    mood: PipMood,
    hat: String,
    color: String,
    effect: String,
    tap: Int,
    reaction: Int,
    animated: Boolean,
    modifier: Modifier,
) {
    val animate = animated && rememberIsLifecycleStarted() && !LocalBatterySaver.current
    val silk =
        when (color) {
            "color_akari_jade" -> Silk.Jade
            "color_akari_indigo" -> Silk.Indigo
            "color_akari_plum" -> Silk.Plum
            else -> Silk.Festival
        }
    // A common period for the 2, 3, 4, 6 and 8 second motion cycles.
    val seconds = if (animate) {
        rememberInfiniteTransition(label = "Akari").animateFloat(
            initialValue = 0f, targetValue = 24f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
            label = "Festival clock"
        )
    } else remember { mutableFloatStateOf(0f) }
    val story = remember { Animatable(1f) }
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(tap, animate) {
        if (animate && tap > 0) {
            story.snapTo(0f)
            story.animateTo(1f, tween(2400, easing = LinearEasing))
        } else story.snapTo(1f)
    }
    LaunchedEffect(reaction, animate) {
        pulse.snapTo(0f)
        if (animate && reaction > 0) {
            pulse.animateTo(1f, tween(115))
            pulse.animateTo(0f, tween(260))
        }
    }
    val festival = when (effect) {
        "theme_akari_night" -> Modifier.drawWithCache { festivalBackdrop(true) { seconds.value / 24f } }
        "theme_akari_dawn" -> Modifier.drawWithCache { festivalBackdrop(false) { seconds.value / 24f } }
        else -> Modifier
    }
    Canvas(modifier.then(festival).semantics { contentDescription = "Companion Akari" }) {
        if (size.minDimension <= 0f) return@Canvas
        val action =
            if (story.value < 1f && tap > 0) Wish.entries[(tap - 1) % Wish.entries.size] else null
        scale(1.07f + 0.06f * pulse.value) {
            drawAkari(seconds.value, action, story.value, mood, hat, silk, effect)
        }
    }
}

private const val PETAL_PATH = "M-16 7Q-12 -12 9 -11L16 -15Q16 3 -2 5L-5 2Z"

// Record vector commands once per draw cache. Keep the halo, handle, pulsing light,
// body and swinging tassel in their original paint order. No offscreen bitmap.
internal fun CacheDrawScope.festivalBackdrop(night: Boolean, phase: () -> Float): DrawResult {
    if (!night) {
        val petal = path(PETAL_PATH)
        val tint = Brush.verticalGradient(listOf(cream, pink), -15f, 4f)
        return onDrawBehind {
            festivalParticles(phase(), false) { drawPath(petal, tint) }
        }
    }
    // Record in local coordinates with enough padding for negative artwork bounds.
    val handle = obtainGraphicsLayer()
    handle.record(size = IntSize(522, 522)) {
        translate(261f, 171f) {
            light(0, 90, 260f, coral.copy(alpha = 0.45f))
            lanternHandle()
        }
    }
    val body = obtainGraphicsLayer()
    body.record(size = IntSize(140, 140)) { translate(70f, -25f) { lanternBody() } }
    val tassel = obtainGraphicsLayer()
    tassel.record(size = IntSize(40, 72)) { translate(20f, -150f) { lanternTassel() } }
    val center = Offset(0f, 93f)
    val glow = Brush.radialGradient(listOf(gold, gold.copy(alpha = 0f)), center, 111f)
    return onDrawBehind {
        val frame = phase()
        // A screenshot or software window cannot replay Android RenderNodes.
        val hardware = drawContext.canvas.nativeCanvas.isHardwareAccelerated
        val pulse = sin(3.14159f * (frame * 14))
        festivalParticles(frame, true) {
            if (hardware) {
                translate(-261f, -171f) { drawLayer(handle) }
            } else {
                light(0, 90, 260f, coral.copy(alpha = 0.45f))
                lanternHandle()
            }
            drawCircle(glow, 111f, center, alpha = 0.38f + 0.12f * pulse)
            if (hardware) translate(-70f, 25f) { drawLayer(body) } else lanternBody()
            rotate(-15 * pulse, Offset(0f, 150f)) {
                if (hardware) translate(-20f, 150f) { drawLayer(tassel) } else lanternTassel()
            }
        }
    }
}

// One-shot banners and the unlock overlay can draw directly without retaining layers.
internal fun DrawScope.drawFestival(phase: Float, night: Boolean) {
    festivalParticles(phase, night) {
        if (night) {
            light(0, 90, 260f, coral.copy(alpha = 0.45f))
            lantern(phase * 14, 0f)
        } else {
            shape(PETAL_PATH, cream, pink, -15, 4)
        }
    }
}

private inline fun DrawScope.festivalParticles(phase: Float, night: Boolean, draw: DrawScope.() -> Unit) {
    if (size.minDimension <= 0f) return
    val unit = size.width / 480f
    for (i in 0 until if (night) 7 else 22) {
        val f = (phase + i * 0.381966f) % 1f
        val x = size.width * ((0.09f + i * 0.618034f) % 1f) + 18 * unit * sin(6.283f * f + i)
        val y = size.height * if (night) 1 - f else f
        val swell = sin(f * PI.toFloat())
        val particleScale = unit * swell * if (night) (0.14f + i % 3 * 0.06f) else (0.42f + i % 4 * 0.12f)
        val angle = if (night) 6 * sin(f * 6.283f) else 290 * f + i * 44
        withTransform({
            translate(x, y)
            rotate(angle, Offset.Zero)
            scale(particleScale, particleScale, Offset.Zero)
        }) { draw() }
    }
}
