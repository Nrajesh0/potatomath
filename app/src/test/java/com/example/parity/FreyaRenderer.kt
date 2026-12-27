package com.example.parity

import com.example.ui.components.*

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
private val wine = Color(0xFF841335)
private val gold = Color(0xFFFFCD61)
private val amber = Color(0xFFB95421)
private val skin = Color(0xFFFFE3CC)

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
private val coral = Color(0xFFFF655C)
private val snow = Color(0xFFFFFEFA)
private val lemon = Color(0xFFFFEC93)
private val brown = Color(0xFF78321D)
private val rose = Color(0xFFFB4566)
private val sides = intArrayOf(-1, 1)
private val white = Color.White
private val lilac = Color(0xFFB7A7F2)
private val dark = Color(0xFF201747)
private val aqua = Color(0xFF59F6F0)
private val ice = Color(0xFFDAF9FF)
private val blue = Color(0xFF375BFF)
private val tan = Color(0xFFCB8B68)

private fun smooth(u: Float): Float {
    val x = u.coerceIn(0f, 1f)
    return x * x * (3 - 2 * x)
}

private fun Float.e(a: Float, b: Float) = smooth((this - a) / (b - a))

private fun Float.beat(a: Float, b: Float, c: Float, d: Float) = e(a, b) * (1 - e(c, d))

private val starPath by lazy { path("M0 -22Q2 -2 18 0Q2 2 0 22Q-2 2 -18 0Q-2 -2 0 -22") }

private fun DrawScope.star(x: Float, y: Float, r: Float, c: Color = cream) {
    withTransform({
        translate(x, y)
        scale(r / 20, r / 20, Offset.Zero)
    }) { drawPath(starPath, c) }
}

private fun DrawScope.flake(x: Float, y: Float, r: Float) {
    pose(x, y, r / 30) {
        repeat(6) {
            rotate(it * 60f, Offset.Zero) {
                line("M0 0V-29M-7 -23L0 -16L7 -23M-6 -13L0 -8L6 -13", white, 3.6f)
            }
        }
    }
}

private enum class Trick {
    FLIP,
    LAND,
    RACE,
    LOOP,
    NAP,
    BOOST,
    FIVE,
    FINISH,
}

private enum class FlightSuit(val jade: Color, val teal: Color, val denim: Color, val deep: Color) {
    Polar(Color(0xFF16BACA), Color(0xFF03788E), Color(0xFF0B5378), Color(0xFF063457)),
    Emerald(Color(0xFF59FFC8), Color(0xFF10B981), Color(0xFF086756), Color(0xFF302566)),
    Sapphire(Color(0xFF77DFFF), Color(0xFF455DE7), Color(0xFF273891), Color(0xFF15143E)),
    Rose(Color(0xFFFFACDD), Color(0xFFF45499), Color(0xFFAE2A69), Color(0xFF601744)),
}

private enum class FreyaMood {
    IDLE,
    FOCUS,
    OOPS,
    FEVER,
    VICTORY,
    CHEER,
}

// Each action uses its own beats. t drives ambient movement, u is local to the tap.
private class Flight(
    val t: Float,
    val act: Trick?,
    val u: Float,
    mood: FreyaMood,
    val suit: FlightSuit,
    val hat: String,
) {
    fun key(a: Trick, start: Float, top: Float, end: Float, out: Float) =
        if (a == act) u.beat(start, top, end, out) else 0f

    val wind = sin(t * 4.18879f)
    val sway = sin(t * 2.094395f)
    val race = if (mood == FreyaMood.FOCUS) 1f else key(Trick.RACE, 0.09f, 0.36f, 0.67f, 0.93f)
    val visor = if (mood == FreyaMood.FOCUS) 1f else key(Trick.RACE, 0.15f, 0.24f, 0.77f, 0.86f)
    val adjust =
        key(Trick.RACE, 0.01f, 0.14f, 0.22f, 0.36f) + key(Trick.RACE, 0.68f, 0.76f, 0.87f, 0.98f)
    val fast = if (mood == FreyaMood.FEVER) 1f else key(Trick.BOOST, 0.17f, 0.31f, 0.7f, 0.96f)
    val sleep = key(Trick.NAP, 0.03f, 0.36f, 0.72f, 0.98f)
    val hug = key(Trick.NAP, 0.18f, 0.44f, 0.67f, 0.89f)
    val oops = if (mood == FreyaMood.OOPS) 1f else key(Trick.LAND, 0.05f, 0.29f, 0.68f, 0.94f)
    val loop = key(Trick.LOOP, 0.02f, 0.2f, 0.8f, 0.98f)
    val five = if (mood == FreyaMood.VICTORY) 1f else key(Trick.FIVE, 0.18f, 0.43f, 0.55f, 0.82f)
    val contact = if (mood == FreyaMood.VICTORY) 1f else key(Trick.FIVE, 0.29f, 0.46f, 0.54f, 0.69f)
    val win = if (mood == FreyaMood.CHEER) 1f else key(Trick.FINISH, 0.16f, 0.36f, 0.7f, 0.93f)
    val flip = key(Trick.FLIP, 0.14f, 0.34f, 0.63f, 0.84f)
    val roll = if (act == Trick.FLIP) u.e(0.245f, 0.687f) else 0f

    fun arc(a: Float, b: Float): Float {
        val x = ((u - a) / (b - a)).coerceIn(0f, 1f)
        return 4 * x * (1 - x)
    }

    val jump =
        when (act) {
            Trick.FLIP -> 149 * arc(0.14f, 0.815f)
            Trick.FIVE -> 129 * arc(0.175f, 0.795f)
            Trick.FINISH -> 72 * arc(0.17f, 0.68f) + 33 * arc(0.705f, 0.91f)
            else -> five * 64
        }
    val compress =
        when (act) {
            Trick.FLIP,
            Trick.FIVE -> u.beat(0.01f, 0.12f, 0.15f, 0.23f) + u.beat(0.77f, 0.835f, 0.85f, 0.99f)
            Trick.BOOST,
            Trick.FINISH -> u.beat(0.01f, 0.10f, 0.14f, 0.24f)
            else -> 0f
        }
    val low = race + fast * 0.86f
    val wobble =
        oops * (if (act == Trick.LAND) sin((u - 0.255f) * 28) * (1 - 0.75f * u) else 0.35f * wind)
    val reach = key(Trick.FINISH, 0.01f, 0.11f, 0.16f, 0.32f)
    val tilt =
        2.2f * wind - 8 * oops + 10 * wobble + 10 * sleep - 9 * five +
            6 * loop * sin(u * 6.28f) +
            9 * flip
    val lean = 2 * sway + 16 * low - 8 * oops + 6 * wobble + 6 * five - 4 * sleep - 8 * flip
    val hip =
        Offset(
            400 + 11 * sway + low * 26 + 18 * wobble - 13 * sleep,
            470 + 8 * wind + 58 * low + 38 * compress + 118 * sleep - jump,
        )
    val wink =
        key(Trick.FLIP, 0.28f, 0.37f, 0.58f, 0.68f) + key(Trick.FINISH, 0.73f, 0.79f, 0.86f, 0.955f)
    val look =
        key(Trick.LOOP, 0.05f, 0.21f, 0.82f, 0.96f) * cos(6.283f * u) +
            key(Trick.FIVE, 0.07f, 0.19f, 0.34f, 0.49f)
    val bounce = sin(t * 6.283f)
    val bank = if (act == Trick.BOOST) fast * sin((u - 0.23f) * 10.3f) else fast * sway * 0.55f
    val wave = if (act == Trick.LOOP) u.beat(0.14f, 0.3f, 0.58f, 0.78f) else 0f
    val call = if (act == Trick.FINISH) u.beat(0.07f, 0.26f, 0.51f, 0.78f) else 0f
    val swing = if (act == Trick.FLIP) flip * sin(6.283185f * roll) else 0f
}

private fun DrawScope.trail(m: Flight) {
    val v = m.fast
    for (i in 0..3) {
        val p = (m.t / 1.5f + i * 0.25f) % 1f
        val a = sin(p * 3.14159f)
        rotate(-6 * p, Offset(480f, 714f)) {
            val d = "M459 713Q803 590 702 487Q838 573 545 692Z"
            shape(d, aqua.copy(alpha = 0.28f * a), blue.copy(alpha = 0.02f), 495, 705)
            line("M517 714Q797 590 717 500", aqua.copy(alpha = 0.6f * a), 3 + v * 8)
        }
    }
    for (i in 0..17) {
        val p = (m.t / 1.5f + i * 0.173f) % 1f
        val x = 539 + 202 * p + 35 * sin(39f * i)
        val y = 731 - 227 * p * p - 65 * (i % 3) / 3f
        val size = sin(p * 3.14159f) * (1 + v * 0.5f)
        if (i % 5 == 0) rotate(p * 180, Offset(x, y)) { flake(x, y, 14 * size) }
        else star(x, y, 10 * size, if (i % 2 == 0) aqua else white)
    }
    if (v > 0) {
        for (i in 0..2) translate(0f, i * 48f + 16 * m.wind) {
            line(
                "M31 386C290 593 421 201 779 370",
                (if (i == 0) lilac else aqua).copy(alpha = 0.23f * v),
                26f,
            )
            line("M31 386C290 593 421 201 779 370", ice.copy(alpha = 0.55f * v), 3f)
        }
    }
    if (v > 0)
        for (i in 0..13) {
            val p = (m.t * 2 + i * 0.421f) % 1f
            val x = 755 - p * 700
            val y = 137f + i * 43
            drawLine(
                (if (i % 2 == 0) aqua else lilac).copy(alpha = 0.62f * v * sin(p * 3.14159f)),
                Offset(x, y),
                Offset(x + 89 * v, y - 18),
                4f,
            )
        }
}

private fun DrawScope.board(m: Flight) {
    val f = cos(m.roll * 6.283185f)
    rotate(-11 + 8 * m.swing, Offset(380f, 738f)) {
        scale(1f, if (abs(f) < 0.045f) 0.045f else f, Offset(380f, 738f)) {
            rotate(11f, Offset(380f, 738f)) {
                val d =
                    "M166 662C82 759 246 759 389 716Q579 671 655 608C623 728 449 806 254 816C82 824 28 737 166 662Z"
                light(313, 750, 135f, gold.copy(alpha = 0.24f))
                line(d, gold.copy(alpha = 0.13f), 30f)
                light(313, 750, 135f, gold.copy(alpha = 0.24f))
                line(d, gold.copy(alpha = 0.34f), 13f)
                shape(d, lemon, if (f > 0) Color(0xFFFF9D17) else amber, 650, 822, cream, 6f)
                line("M155 676C58 760 149 829 347 799Q567 750 637 634", lemon, 9f)
                shape(
                    "M128 710Q93 793 284 780Q514 766 642 624Q489 742 236 748Q128 750 128 710",
                    snow.copy(alpha = 0.67f),
                    gold,
                    689,
                    782,
                )
                line(
                    "M149 755Q244 807 331 762Q364 740 320 748Q303 756 329 764M405 731Q477 743 492 719Q496 708 471 714Q451 722 482 727Q545 730 617 652",
                    cream,
                    3f,
                )
                flake(366f, 761f, 30f)
                star(184f, 791f, 16f)
                star(564f, 698f, 20f)
            }
        }
    }
}

private fun DrawScope.goggle() {
    shape(
        "M-52 -3Q-46 -36 14 -31Q56 -29 53 8Q48 41 -13 39Q-61 39 -52 -3Z",
        gold,
        amber,
        -30,
        35,
        brown,
        4f,
    )
    shape(
        "M-46 -6Q-39 -36 15 -28Q51 -23 46 4Q38 32 -13 30Q-54 30 -46 -6",
        lemon,
        Color(0xFFFF8C16),
        -26,
        22,
        cream,
        3f,
    )
    shape(
        "M-37 -4Q-28 -26 12 -20Q46 -14 36 4Q21 26 -17 22Q-44 19 -37 -4Z",
        blue,
        aqua,
        -19,
        22,
        amber,
        3f,
    )
    shape(
        "M-33 10L-5 -20Q9 -22 16 -18L-19 19Q-30 17 -33 10M-10 20L24 -15L28 -11L-2 20",
        white.copy(alpha = 0.82f),
    )
}

private fun DrawScope.owl(m: Flight) {
    val close =
        m.win > 0.55f || m.flip > 0.3f || m.sleep > 0.45f || m.five > 0.42f || m.oops > 0.45f
    for (i in sides) scale(i.toFloat(), 1f, Offset.Zero) {
        rotate((23 * sin(m.t * 18.85f) + 6) * (1 - m.sleep) + 40 * m.sleep, Offset(42f, 10f)) {
            shape(
                "M33 5Q57 -1 79 -33Q94 -44 82 -10Q93 -21 87 -3Q78 18 56 23Q31 26 33 5",
                white,
                lilac,
                -18,
                21,
                cream,
                2f,
            )
            line("M62 7L80 -6M62 14L74 9", white, 4f)
        }
    }
    shape("M-52 4Q-51 -48 0 -48Q50 -48 52 5Q52 47 0 46Q-54 47 -52 4Z", white, lilac, -13, 51, white)
    dot(-19, 0, 26, white, 29)
    dot(19, 0, 26, white, 29)
    for (i in sides) {
        dot(i * 14, 43, 9, gold, 6)
        dot(i * 36, 14, 7, blush, 4)
        pose(i * 23f, 0f) {
            if (close || (m.t % 3f in 0.94f..1.07f)) line("M-10 3Q0 -11 10 3", dark, 5f)
            else {
                dot(0, 0, 10, dark, 13)
                dot(1, 5, 6, gold, 5)
                dot(0, 1, 5, dark, 8)
                dot(-3, -6, 4, white)
            }
        }
        pose(i * 21f, -37f, 0.43f, i * 10f) { goggle() }
    }
    shape("M-9 6Q0 -3 9 6L0 18Z", gold, coral, 5, 18, amber)
    star(0f, -17f, 9f, gold)
}

private val pearl = Color(0xFFF6F5FF)
private val shadow = Color(0xFF9182DB)
private val indigo = Color(0xFF363374)
private val bronze = Color(0xFF914322)
private val apricot = Color(0xFFFFBD88)
private val honey = Color(0xFFFFAA25)
private val shell = Color(0xFFFFE5D1)
private val silver = Color(0xFFDDD9FF)
private val navy = Color(0xFF120F42)

private fun DrawScope.gem(x: Float, y: Float, s: Float) {
    pose(x, y, s) {
        shape(
            "M0 -23L6 -7L20 -12L10 0L20 13L6 9L0 24L-6 9L-20 13L-10 0L-20 -12L-6 -7Z",
            lemon,
            honey,
            -18,
            20,
            amber,
            1.8f,
        )
        star(0f, 0f, 18f, white)
        shape("M0 -12L7 0L0 12L-7 0Z", aqua, blue, -10, 10, cream)
    }
}

// Each lock is painted in layers from a shared tie. Tips lag the root.
private fun DrawScope.ponytail(m: Flight) {
    pose(-23f, -120f, 1f, 4 * m.sway) {
        shape("M-54 17C-146 -100 21 -145 54 -71Q74 -45 44 -17L1 0Z", white, shadow, -96, -7, pearl)
        shape("M-67 -37Q-21 -126 46 -72Q7 -80 -22 -46Q-20 -73 7 -83Q-26 -82 -67 -37", white)
        shape(
            "M-43 -31C-134 -181 -201 -47 -144 -21C-177 -74 -118 -132 -43 -31",
            pearl,
            lilac,
            -128,
            -10,
        )
        line("M19 -69Q46 -61 32 -36", silver, 6f)
    }
    pose(-83f, -113f, 0.97f, 3 * m.sway + 5 * m.flip - 6 * m.fast) {
        shape(
            "M21 25C-49 -105 -203 -56 -119 37C-192 -2 -131 -112 -30 -52Q-6 -36 21 25",
            white,
            lilac,
            -68,
            0,
        )
        shape(
            "M3 35C-25 -76 -109 -61 -189 -27C-250 2 -269 -47 -234 -64C-321 -45 -266 42 -183 29Q-85 5 -67 78Z",
            white,
            shadow,
            -34,
            71,
            ice,
        )
        shape("M-8 6Q-99 -90 -199 -16C-159 -22 -95 -57 -8 6", white)
        rotate(-6 + 5 * sin(m.t * 2.0944f + 0.7f) - 10 * m.low + 7 * m.wobble, Offset.Zero) {
            shape(
                "M18 34C-133 -128 -187 92 -276 20C-345 -33 -384 67 -332 105Q-353 56 -307 88C-171 196 -164 10 -38 83Z",
                white,
                lilac,
                -12,
                109,
                ice,
                3f,
            )
            shape("M-56 25C-175 -39 -195 150 -306 51Q-231 145 -175 82Q-126 20 -56 25", white)
            shape(
                "M-326 105C-374 24 -296 27 -262 75Q-216 120 -175 78C-215 152 -267 113 -299 91Q-332 63 -326 105",
                ice,
                aqua,
                33,
                117,
            )
            line("M-119 2Q-158 9 -186 43M-304 52Q-321 41 -333 57", white, 6f)
        }
        rotate(4 + 6 * sin(m.t * 2.0944f - 0.8f) + 11 * m.low - 8 * m.flip, Offset.Zero) {
            shape(
                "M5 46C-91 11 -127 155 -231 130C-388 73 -382 290 -268 221C-313 232 -327 171 -270 194C-137 253 -132 105 -8 124Z",
                pearl,
                shadow,
                69,
                187,
                ice,
                3f,
            )
            shape(
                "M-309 215C-356 160 -300 124 -237 154Q-171 176 -122 117Q-185 214 -258 175C-314 154 -325 183 -309 215",
                white,
                silver,
                98,
                204,
            )
            shape(
                "M-247 192C-328 138 -319 234 -266 219C-352 278 -372 130 -270 162Q-208 204 -145 164Q-203 220 -247 192",
                ice,
                Color(0xFF5DF5E8),
                151,
                239,
            )
            line("M-340 193C-339 161 -289 148 -262 171", white, 5f)
        }
        rotate(7 * sin(m.t * 2.0944f - 1.5f) + 13 * m.fast, Offset.Zero) {
            shape(
                "M-8 61C-98 68 -103 182 -165 211Q-204 235 -240 213C-244 250 -190 254 -158 228C-224 307 -277 219 -293 292C-243 258 -222 359 -126 261Q-61 200 5 181Z",
                lilac,
                shadow,
                120,
                238,
                white,
                2f,
            )
            shape("M-68 102Q-134 260 -231 228Q-171 271 -104 192Q-79 147 -68 102", pearl)
            shape(
                "M-298 294Q-281 256 -235 271Q-179 295 -119 225C-205 369 -244 257 -298 294",
                white,
                aqua,
                246,
                310,
            )
            shape(
                "M-160 252C-274 321 -216 399 -162 346Q-206 368 -176 320Q-138 281 -109 253Q-125 243 -160 252",
                silver,
                aqua,
                247,
                350,
            )
            line("M-200 330Q-198 301 -161 281", white, 4f)
        }
        dot(-13, 33, 31, amber, 45)
        dot(-16, 30, 26, gold, 43)
        dot(-10, 32, 21, honey, 40)
        line("M-29 3Q-44 29 -31 57", cream, 5f)
    }
}

private fun DrawScope.eye(m: Flight, i: Int) {
    val joy = m.five + m.win
    val surprised = m.oops
    val blink = (m.t % 3).beat(2.49f, 2.57f, 2.61f, 2.69f) * (1 - m.oops) * (1 - m.visor)
    val closed = max(max(blink, m.hug), max(joy, if (i == -1) m.wink else 0f))
    val open = (1 - closed).coerceAtLeast(0.01f)
    pose(i * 62f, 39f) {
        scale(i.toFloat(), 1f, Offset.Zero) {
            rotate(-13 * m.low + 11 * surprised, Offset.Zero) {
                translate(0f, -10 * surprised + 3 * joy) {
                    line("M-24 -54Q-2 -68 22 -56", shadow, 5f)
                }
            }
            if (open > 0.08f) {
                scale(1f, open * (1 + 0.18f * surprised - 0.15f * m.low), Offset.Zero) {
                    shape(
                        "M-36 5C-32 -44 21 -50 35 -11Q44 42 -5 39Q-39 39 -36 5",
                        silver,
                        white,
                        -28,
                        7,
                    )
                    pose(-2 + 10 * i * m.look, -8 * surprised + 5 * m.sleep) {
                        shape(
                            "M-30 0C-31 -49 31 -50 30 0C29 50 -30 50 -30 0",
                            navy,
                            Color(0xFF2651E4),
                            -11,
                            29,
                        )
                        shape("M-29 4Q-9 37 29 4Q26 38 0 38Q-29 37 -29 4", blue, aqua, 5, 36)
                        dot(0, -4, 18, navy, 25)
                        dot(i * -10, -15, 11, white)
                        dot(i * 16, 6, 5, ice)
                        star(5f, 26f, 6f, ice)
                        line("M-16 28Q-6 35 6 32", Color(0xFF9DEAFF), 2f)
                    }
                    shape(
                        "M-37 6Q-35 -48 15 -34Q34 -27 45 -44Q46 -32 36 -24Q46 -23 51 -30Q49 -16 37 -13L39 6C35 -29 -20 -43 -37 6",
                        dark,
                    )
                }
            } else if (joy > 0.2f || m.wink > 0.35f) line("M-28 5Q-5 -29 28 3L35 -1", dark, 8f)
            else line("M-29 -2Q-1 20 28 -1L35 0", dark, 7f)
            dot(14, 40, 24, Color(0x99FF919A), 11)
            line("M5 39L9 35M16 39L20 35", Color(0xAAFFF3DA), 2f)
        }
    }
}

private fun DrawScope.head(m: Flight) {
    shape(
        "M-143 86C-222 -5 -147 -158 0 -154C148 -172 219 -19 152 72Q164 148 79 133Q106 149 118 133Q75 174 20 125L-68 130Q-156 150 -143 86",
        white,
        shadow,
        -127,
        120,
        ice,
        3f,
    )
    shape(
        "M-140 35C-152 169 154 171 140 35Q126 -99 0 -97Q-141 -90 -140 35",
        cream,
        Color(0xFFFFCCBA),
        -12,
        143,
        peach,
        2f,
    )
    shape("M-132 11Q-50 -7 -13 -60Q38 -14 89 -24Q118 13 135 25L122 -61L-85 -80Z", Color(0x25A04B59))
    for (i in sides) eye(m, i)
    dot(0, 70, 4, peach, 2)
    when {
        m.oops > 0.4f -> {
            dot(0, 97, 15, wine, 18)
            dot(0, 104, 10, coral, 7)
        }
        m.sleep > 0.37f -> line("M-14 91Q0 102 14 91", copper, 4f)
        m.low > 0.5f -> line("M-17 94Q4 99 19 85", wine, 5f)
        m.five + m.flip + m.win + m.wink > 0.32f -> {
            shape("M-32 83Q0 91 32 83Q29 114 0 114Q-27 113 -32 83", wine, rose, 83, 113, wine)
            dot(0, 105, 17, coral, 6)
            line("M-14 89L14 89", cream, 4f)
        }
        m.wave > 0.12f || m.look > 0.42f -> {
            dot(0, 94, 10, wine, 11)
            dot(0, 99, 7, rose, 4)
        }
        else -> {
            pose(0f, 89f) {
                scale(1f, 0.91f + 0.12f * m.sway, Offset.Zero) {
                    shape("M-23 -3Q0 3 23 -3Q18 17 0 17Q-18 17 -23 -3", wine, rose, 1, 17, wine, 2f)
                    line("M-12 0Q1 3 12 0", white, 3f)
                    dot(0, 12, 10, coral, 4)
                }
            }
        }
    }
    for (i in sides) scale(i.toFloat(), 1f, Offset.Zero) {
        shape(
            "M105 -88Q167 -60 134 42C106 105 197 88 151 131Q125 154 96 121Q130 138 119 102C99 44 154 28 105 -88",
            pearl,
            lilac,
            -25,
            129,
            white,
        )
        line("M135 64Q138 86 148 92", white, 4f)
        dot(151, -6, 31, bronze, 48)
        dot(151, -9, 28, gold, 43)
        dot(150, -9, 24, indigo, 38)
        pose(151f, -9f, 0.98f) { scale(0.77f, 1f, Offset.Zero) { gem(0f, 0f, 1.14f) } }
    }
    shape(
        "M-157 -30Q-152 -162 -15 -159Q143 -170 153 -36L136 19Q123 -22 63 -44Q91 -27 48 -14Q63 -41 1 -57Q-28 -9 -108 -12Q-84 -25 -72 -42Q-119 -31 -131 16Z",
        white,
        lilac,
        -116,
        5,
        silver,
    )
    shape(
        "M-130 -43Q-107 -98 -19 -89Q-30 -63 -102 -40Q-90 -46 -81 -58Q-102 -44 -130 -43M17 -78Q90 -107 138 -26Q106 -54 86 -51Q58 -76 17 -78",
        white,
    )
    shape("M-103 -25Q-57 -38 -16 -80Q-41 -40 -103 -25M45 -68Q84 -44 88 -28Q78 -55 45 -68", white)
    line("M-119 -23Q-97 -39 -77 -47M89 -48Q102 -44 113 -31", ice, 5f)
    shape(
        "M-34 -83Q35 -77 15 -31Q11 -17 25 -9Q-2 -10 -4 -37Q-1 -62 -34 -83",
        white,
        silver,
        -65,
        -15,
    )
    line("M-152 -28Q-144 -115 0 -119Q150 -122 152 -28", brown, 21f)
    line("M-152 -28Q-144 -115 0 -119Q150 -122 152 -28", gold, 4f)
    line("M-64 -66Q-38 -59 -25 -65M45 -61Q54 -55 66 -55", pearl, 4f)
    if (m.hat != "hat_none") {
        drawMascotHat(m.hat, "mascot_frost_queen", 0f, -153f, 280f, 34f, 510f, 480f)
    }
    val v = m.visor
    pose(0f, -106 + 143 * v, 1f + 0.07f * v) {
        line("M-28 -4Q0 -12 28 -4", bronze, 18f)
        for (i in sides) {
            pose(i * 61f, 0f, 1.14f, i * (12 - 13 * v)) { goggle() }
            val glint = ((m.t % 3f) - 0.19f).beat(0f, 0.18f, 0.22f, 0.44f)
            if (glint > 0) star(i * 61f - 17f, -32f, glint * 19f)
            if (v > 0.05f) dot(i * 60, 2, 17, dark, (19 * v).toInt().coerceAtLeast(1))
            if (v > 0.6f) {
                dot(i * 60 - 6, -6, 6, white)
                dot(i * 60 + 6, 9, 4, aqua)
            }
        }
    }
}

private fun DrawScope.fleece() {
    shape(
        "M-48 2Q-51 -14 -37 -14Q-21 -31 -10 -18Q2 -27 14 -18Q23 -27 36 -15Q53 -15 48 5Q48 18 29 18Q15 26 3 18Q-13 27 -23 18Q-45 25 -48 2",
        white,
        Color(0xFFE4BBC5),
        -8,
        21,
        apricot,
    )
    shape(
        "M-43 4Q-48 -15 -28 -11Q-22 -24 -7 -12Q0 -23 11 -13Q25 -22 31 -11Q46 -10 41 0Q30 -6 23 7Q15 -3 6 5Q-7 -3 -15 7Q-25 -4 -43 4",
        white,
    )
}

private fun DrawScope.boot(a: Offset, angle: Float, i: Int) {
    pose(a.x, a.y, 1f, angle) {
        scale(-i.toFloat(), 1f, Offset.Zero) {
            shape(
                "M-46 -47L40 -47L48 50Q31 69 -72 62C-91 58 -86 11 -51 8Z",
                cream,
                Color(0xFFE0BAD5),
                -35,
                59,
                bronze,
                3f,
            )
            shape("M-81 40Q-38 29 5 41H49V60Q25 75 -76 63Q-87 59 -81 40", brown, dark, 43, 67)
            line("M-79 42Q-31 35 0 43H47", tan, 4f)
            line("M-68 56V65M-48 57V68M-24 59V68M2 59V67M27 57V65", dark, 5f)
            shape("M-80 38Q-75 7 -39 11Q-12 9 -10 40Z", white, Color(0xFFEDCCD0), 17, 38, tan)
            line("M-60 22Q-54 18 -43 18", white, 4f)
            shape("M-36 -36H4L9 14Q-11 9 -44 11Z", brown, tan, -35, 11)
            for (j in 0..2) pose(-17f, -18f + 12 * j) {
                line("M-19 -6L18 5M-20 5L18 -6", amber, 6f)
                line("M-19 -7L18 4M-20 4L18 -7", lemon, 3f)
            }
            line("M-44 -33H37", brown, 15f)
            line("M-43 -37H34", tan, 3f)
            shape("M-24 -42H3V-24H-24Z", gold, amber, -38, -26, lemon)
            line("M-18 -33H-4", brown, 6f)
            gem(29f, 3f, 0.63f)
            pose(0f, -54f, 1.1f) { fleece() }
        }
    }
}

private fun DrawScope.segment(a: Offset, b: Offset, block: DrawScope.() -> Unit) {
    val d = b - a
    pose(a.x, a.y, 1f, atan2(-d.x, d.y) * 180 / PI.toFloat()) {
        scale(1f, max(0.15f, d.getDistance() / 100), Offset.Zero) { block() }
    }
}

private fun DrawScope.leg(m: Flight, i: Int) {
    val l = i < 0
    val h = m.hip + Offset(i * 32f, 12f)
    val sit = m.sleep
    val foot =
        if (l)
            Offset(
                241 - 16 * m.flip + 117 * sit - 50 * m.five,
                674 - m.jump + 5 * sit - 15 * m.flip,
            )
        else
            Offset(
                523 + 37 * m.oops + 31 * m.flip - 79 * sit,
                635 - m.jump - 110 * m.oops - 83 * m.five + 32 * sit,
            )
    val knee =
        if (l)
            Offset(
                266 - 10 * m.flip + 6 * m.wind - 8 * sit,
                h.y + 51 - 53 * m.flip - 74 * sit - 11 * m.low,
            )
        else
            Offset(
                467 + 66 * m.oops + 49 * m.five + 42 * sit,
                h.y + 60 - 54 * m.five - 57 * m.oops - 84 * sit - 32 * m.low,
            )
    segment(knee, foot) {
        shape(
            "M-41 0Q-58 25 -42 39L-47 45L-34 80H30L39 55L37 44Q56 26 42 0Z",
            m.suit.teal,
            m.suit.deep,
            0,
            70,
            m.suit.deep,
        )
        shape("M-41 6Q-47 30 -12 44L-39 37L-25 56L-37 51Q-52 29 -41 6", m.suit.jade)
        line("M-27 31Q-4 50 34 33M5 48L24 48", m.suit.deep, 4f)
    }
    segment(h, knee) {
        shape(
            "M-37 -7Q-53 11 -47 28Q-59 53 -48 99Q-38 135 0 135Q56 126 53 89Q63 53 46 43Q52 11 34 -7Q0 -27 -37 -7",
            m.suit.denim,
            m.suit.teal,
            0,
            96,
            m.suit.deep,
        )
        shape(
            "M-39 15Q-54 57 -41 83Q-4 98 36 64Q7 84 -26 55L-20 33Z",
            m.suit.teal,
            m.suit.denim,
            23,
            96,
        )
        shape("M-36 3Q-45 49 -19 89Q-24 61 -34 58Q-18 32 -36 3", Color(0x6621BBC8))
        line("M-29 17Q-47 40 -36 89", m.suit.jade, 6f)
        line("M32 19L9 43M44 38L29 46", m.suit.deep, 4f)
        line("M-44 22L-46 78", gold, 2f)
    }
    pose(knee.x, knee.y, 1f, i * 16f) {
        shape(
            "M-55 -1Q-53 -63 8 -53Q65 -49 54 7Q52 43 16 50Q-48 62 -55 -1",
            m.suit.jade,
            m.suit.denim,
            -52,
            51,
        )
        shape("M-50 -7Q-35 -53 14 -47Q-27 -39 -50 -7", aqua)
        line("M-44 27Q-35 46 -4 50M19 42L39 31", m.suit.deep, 5f)
        if (l) {
            flake(2f, -5f, 26f)
            star(-32f, -23f, 10f, gold)
        } else {
            shape("M-27 -25H30V17L12 26H-26Z", m.suit.teal, m.suit.denim, -18, 26, m.suit.deep)
            line("M-25 -16L4 -8L28 -17", m.suit.jade, 4f)
            dot(2, -9, 5, gold)
        }
    }
    boot(foot, if (l) 7 - 23 * sit + 12 * m.flip else -10 + 32 * m.oops + 16 * sit + 25 * m.five, i)
}

private fun DrawScope.sleeve(a: Offset, b: Offset, c: Offset) {
    segment(a, b) {
        shape(
            "M-29 -17Q-7 -49 27 -22Q48 27 35 104Q26 137 -29 114Q-43 94 -36 44Z",
            cream,
            shell,
            0,
            107,
            tan,
        )
        line("M-25 -1Q-37 37 -24 74", white, 9f)
    }
    segment(b, c) {
        shape(
            "M-35 -6Q-41 37 -34 49L-39 58Q-38 85 -30 92H31Q44 67 35 41L39 33L32 -12Q9 -30 -35 -6",
            shell,
            cream,
            0,
            80,
        )
        line("M-31 20Q-16 29 -14 36M31 28Q16 41 23 61", apricot, 4f)
    }
}

private fun DrawScope.arm(i: Int, hand: Offset, m: Flight) {
    val a = Offset(i * 68f, -81f)
    val b =
        (a + hand) * 0.5f +
            Offset(
                i * (6 + 67 * m.hug + 75 * m.adjust * (if (i == 1) 1 else 0)),
                24 + 44 * m.hug + 18 * m.low - 19 * m.flip - 11 * m.five,
            )
    val v = hand - b
    val angle = atan2(v.y, v.x) * 180f / PI.toFloat()
    val wrist = hand - v * (38 / v.getDistance().coerceAtLeast(45f))
    sleeve(a, b, wrist)
    pose(a.x + i * 35, a.y + (b.y - a.y) * 0.32f, 1f, i * 14f) {
        shape("M-15 -18H16L17 6L0 20L-16 6Z", m.suit.teal, m.suit.denim, -15, 15, amber)
        star(0f, -1f, 14f, gold)
        line("M-10 6L0 13L11 6", gold, 2f)
    }
    pose(hand.x, hand.y, 1f, angle - i * 9f) {
        scale(1f, i.toFloat(), Offset.Zero) {
            line("M-49 0H5", peach, 24f)
            for (k in -1..2) rotate(k * 14f - 7f, Offset.Zero) {
                val tip = Offset(if (k == 2) 29f else if (k == 0) 41f else 37f, 0f)
                drawLine(peach, Offset(6f, 0f), tip, 9f, StrokeCap.Round)
                drawLine(skin, Offset(7f, -1f), tip, 7f, StrokeCap.Round)
            }
            line("M-5 -6L17 -29", skin, 10f)
            shape("M-28 -16Q-12 -21 18 -14L21 14Q-10 22 -29 14Z", indigo, dark, -12, 12, dark)
            line("M-22 -15V14", gold, 5f)
        }
        pose(-48f, 0f, 0.88f, 90f) { fleece() }
    }
}

private fun DrawScope.jacket(m: Flight) {
    shape(
        "M-70 -109Q0 -155 70 -109L71 -8Q0 5 -71 -8Z",
        m.suit.jade,
        m.suit.deep,
        -120,
        40,
        m.suit.deep,
    )
    shape("M-17 -97L-10 -27Q-6 -42 -6 -87Z", aqua, m.suit.teal, -97, -33)
    line("M-6 -107L-3 -15M4 -108L7 -16", gold, 3f)
    line("M-46 -89L-31 -23M46 -89L31 -23", m.suit.teal, 4f)
    for (i in sides) scale(i.toFloat(), 1f, Offset.Zero) {
        shape(
            "M20 -111Q56 -147 87 -96Q73 -61 99 -10Q83 -2 52 -16Q49 -67 20 -111",
            white,
            apricot,
            -90,
            -3,
            bronze,
        )
        shape("M33 -104Q70 -99 73 -75L87 -23L59 -29Z", cream, shell, -85, -31)
        line("M23 -109Q49 -55 51 -15L90 -6", amber, 3f)
        line("M61 -36L77 -41", tan, 6f)
        pose(49f, -115f, 1.03f, -25f) { fleece() }
    }
    dot(61, -68, 13, honey)
    dot(65, -73, 12, cream)
    gem(0f, -111f, 1.04f)
    line("M-75 -13Q0 -1 78 -13", brown, 25f)
    line("M-72 -21Q0 -12 74 -21", tan, 3f)
    shape("M-20 -20H20V5H-20Z", lemon, honey, -18, 7, bronze)
    line("M-13 -8H13", brown, 14f)
    for (i in sides) {
        line(if (i < 0) "M-51 -18L-52 0" else "M51 -18L52 0", tan, 7f)
        dot(34 * i, -9, 3, gold)
    }
    line("M3 -7H16", gold, 3f)
    pose(
        67f,
        -9f,
        1f,
        -49 + 10 * sin(m.t * 4.18879f - 1) + 26 * m.wobble - 18 * m.low - 29 * m.five,
    ) {
        line("M0 0Q-22 31 0 66M0 0L0 65", honey, 4f)
        dot(0, 74, 30, bronze)
        dot(0, 73, 28, gold)
        dot(0, 73, 24, navy)
        rotate(32 * m.wind + 360 * m.roll, Offset(0f, 73f)) { gem(0f, 73f, 0.94f) }
    }
}

private fun DrawScope.duo(m: Flight) {
    val u = m.u
    val left =
        Offset(
            -224 + 163 * m.hug + 52 * m.low + 141 * m.reach + 18 * m.swing,
            -62 + 11 * m.wind - 104 * m.flip - 151 * m.win - 90 * m.wobble +
                122 * m.low +
                60 * m.five +
                29 * m.bank,
        )
    val right =
        Offset(
            236 -
                173 * m.hug -
                82 * m.adjust -
                40 * m.win -
                151 * m.reach -
                16 * m.five -
                31 * m.wave + 17 * m.wave * sin(38 * u),
            -96 - 215 * m.adjust - 202 * m.five - 116 * m.win + 113 * m.wobble + 10 * m.wind -
                20 * m.loop -
                48 * m.low + 67 * m.hug - 104 * m.wave + 33 * m.swing - 16 * m.bank,
        )
    val headAngle = m.tilt - m.lean * 0.68f - 5 * m.wave + 4 * m.bank + 4 * m.swing
    val cx = -5 * m.sway - 8 * m.sleep
    val cy = -288 + 4 * m.wind + 5 * m.hug + 8 * m.compress
    // Pivot under the chin to keep the jaw on the neck.
    fun faceLayer(block: DrawScope.() -> Unit) {
        rotate(headAngle, Offset(0f, -159f)) { pose(cx, cy) { block() } }
    }
    val a = if (m.act == Trick.LOOP) 6.283185f * u.e(0.07f, 0.91f) else 0f
    var bird = Offset(274 * cos(a) + 8 * m.sway, -286 + 189 * sin(a) + 17 * m.bounce)
    fun fly(to: Offset, amount: Float) {
        bird += (to - bird) * amount
    }
    fly(Offset(-32f, -546f + 5 * m.wind), m.oops)
    if (m.act == Trick.LAND) bird -= Offset(0f, 108 * (4 * m.oops * (1 - m.oops)))
    fly(Offset(2f, -84f), m.sleep)
    fly(right + Offset(102f, -16f), m.contact)
    fly(Offset(241f, -213f + 18 * m.bounce + 37 * m.bank), m.low)
    fly(Offset(244f, -370f + 47 * sin(12.566f * u)), m.win)
    fun companion() {
        pose(
            bird.x,
            bird.y,
            1.04f + 0.18f * m.hug + 0.15f * m.loop * sin(a),
            -m.lean + 6 * m.wind + 22 * m.loop * cos(a),
        ) {
            owl(m)
        }
    }
    val behind = a > 3.27f && a < 5.96f
    if (m.loop > 0) {
        for (j in 1..12) {
            val q = a - j * 0.062f
            star(
                274 * cos(q),
                -286 + 189 * sin(q),
                m.loop * (12.5f - j),
                if (j % 2 == 0) gold else aqua,
            )
        }
    }
    if (behind) companion()
    faceLayer { ponytail(m) }
    line("M0 -183L0 -111", peach, 52f)
    line("M0 -180L0 -115", skin, 47f)
    if (m.hug < 0.1f && m.reach < 0.1f) arm(-1, left, m)
    val forward = m.reach > 0.1f || m.hug > 0.09f || m.adjust > 0.1f || m.contact > 0.05f
    if (!forward) arm(1, right, m)
    jacket(m)
    faceLayer { head(m) }
    if (!behind && m.sleep > 0) companion()
    if (m.hug >= 0.1f || m.reach >= 0.1f) arm(-1, left, m)
    if (forward) arm(1, right, m)
    if (!behind && m.sleep == 0f) companion()
    if (m.call > 0.01f) {
        val d = u.e(0.12f, 0.55f)
        val x = 6 + 206 * sin(3.141593f * d)
        val y = -53 - 415 * d
        pose(x, y, m.call, 360 * d) {
            light(0, 0, 72f, gold.copy(alpha = 0.65f))
            flake(0f, 0f, 30f * (1 - d) + 0.1f)
            star(0f, 0f, 34 * d, gold)
        }
    }
    if (m.contact > 0.25f) {
        val flash = if (m.act == Trick.FIVE) u.beat(0.42f, 0.48f, 0.5f, 0.63f) else 0.65f
        pose(right.x + 31, right.y - 18, flash.coerceAtLeast(0.001f)) {
            light(0, 0, 67f, gold)
            star(0f, 0f, 36f)
            for (i in 0..6) rotate(i * 51f, Offset.Zero) { line("M0 -47V-63", gold, 6f) }
        }
    }
    if (m.hug > 0.4f)
        for (i in 0..2) {
            val f = (m.t / 1.5f + i / 3f) % 1f
            pose(182 + 35 * f, -201 - 95 * f, sin(f * 3.14159f) * (0.45f + f)) {
                line("M-11 -10H11L-11 10H11", ice, 5f)
            }
        }
}

private fun DrawScope.drawFreya(
    seconds: Float,
    action: Trick? = null,
    progress: Float = 0f,
    mood: FreyaMood,
    hat: String,
    suit: FlightSuit,
) {
    val m = Flight(seconds, action, progress.coerceIn(0f, 1f), mood, suit, hat)
    val s = min(size.width / 1040f, size.height / 1120f)
    if (s <= 0f) return
    val y = 372f
    pose(size.width * 0.5f - 377 * s, size.height * 0.5f - y * s, s) {
        val pitch = 2.7f * m.sway + 7 * m.wobble + 3 * m.swing - 7 * m.low + 5 * m.bank
        translate(
            5 * m.sway + 46 * m.oops - 5 * m.low - 33 * m.five + 21 * m.win + 16 * m.hug,
            11 * m.wind + 58 * m.flip + 39 * m.five - 56 * m.sleep + 23 * m.win,
        ) {
            rotate(pitch, Offset(391f, 518f)) {
                trail(m)
                board(m)
                pose(m.hip.x, m.hip.y) { dot(0, 20, 71, m.suit.deep, 43) }
                leg(m, 1)
                leg(m, -1)
                pose(m.hip.x, m.hip.y, 1f, m.lean) { duo(m) }
            }
            if (m.win > 0)
                for (i in 0..29) {
                    val a = i * 2.4f
                    val p = (m.u * 1.42f + i * 0.37f) % 1
                    star(
                        400 + (183 + 204 * p) * cos(a),
                        329 + (180 + 179 * p) * sin(a) + 101 * p * p,
                        (19 + i % 3 * 5) * sin(p * 3.14159f) * m.win,
                        if (i % 2 == 0) gold else aqua,
                    )
                }
        }
    }
}

@Composable
internal fun FreyaAvatar(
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
    val suit =
        when (color) {
            "color_aurora_emerald" -> FlightSuit.Emerald
            "color_midnight_glacier" -> FlightSuit.Sapphire
            "color_frost_rose_crystal" -> FlightSuit.Rose
            else -> FlightSuit.Polar
        }
    val state =
        when (mood) {
            PipMood.FOCUSED -> FreyaMood.FOCUS
            PipMood.CHEER -> FreyaMood.CHEER
            PipMood.VICTORY -> FreyaMood.VICTORY
            PipMood.OOPS -> FreyaMood.OOPS
            PipMood.FEVER -> FreyaMood.FEVER
            PipMood.IDLE -> FreyaMood.IDLE
        }
    val seconds =
        if (animate) {
            rememberInfiniteTransition(label = "Freya")
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 24f,
                    animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
                    label = "Flight clock",
                )
        } else remember { mutableFloatStateOf(0f) }
    val story = remember { Animatable(1f) }
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(tap, animate) {
        if (animate && tap > 0) {
            story.snapTo(0f)
            story.animateTo(1f, tween(3000, easing = LinearEasing))
        } else story.snapTo(1f)
    }
    LaunchedEffect(reaction, animate) {
        pulse.snapTo(0f)
        if (animate && reaction > 0) {
            pulse.animateTo(1f, tween(115))
            pulse.animateTo(0f, tween(260))
        }
    }

    Canvas(modifier.semantics { contentDescription = "Freya and Orbit" }) {
        if (size.minDimension <= 0f) return@Canvas
        val action =
            if (story.value < 1f && tap > 0) Trick.entries[(tap - 1) % Trick.entries.size] else null
        val phase = seconds.value * PI.toFloat() / 3f
        drawMascotFxBehind(effect, center.x, center.y, size.width, size.height, phase)
        // Let the rider occlude drifting prisms so her face stays readable.
        drawMascotFxFront(effect, mood, center.x, center.y, size.width, size.height, phase)
        scale(1f + 0.05f * pulse.value) {
            drawFreya(
                seconds.value,
                action,
                story.value,
                if (action == null) state else FreyaMood.IDLE,
                hat,
                suit,
            )
        }
    }
}

// The same crescent and star route appear on the launch banners and both theme skies.
// Reuse the same local gradient as the shooting stars travel across the screen.
private val nightTrail = Brush.linearGradient(listOf(Color.Transparent, ice), Offset(0.18f, -0.06f), Offset.Zero)
private val dayTrail = Brush.linearGradient(listOf(Color.Transparent, Color(0xFF3466A1)), Offset(0.18f, -0.06f), Offset.Zero)

internal fun DrawScope.drawLunarSky(phase: Float, night: Boolean, banner: Boolean = false) {
    val w = size.width
    val h = size.height
    val unit = min(w, h * 2.2f)
    if (unit <= 0f) return
    val moon = if (night) gold else Color(0xFF4653A9)
    val tint = if (night) ice else Color(0xFF3466A1)
    val turn = phase * 2f * PI.toFloat()
    val y = if (banner) h * 0.42f else h * 0.16f
    pose(w * 0.84f, y + sin(turn) * unit * 0.015f, unit / 510f, -24f) {
        light(0, 0, 88f, moon.copy(alpha = if (banner) 0.16f else 0.09f))
        shape(
            "M17 -43C-44 -26 -13 51 39 24C10 73 -60 38 -45 -12Q-32 -50 17 -43Z",
            moon.copy(alpha = if (banner) 0.46f else 0.22f),
        )
        star(11f, -7f, 11f, moon.copy(alpha = 0.65f))
    }
    val count = if (banner) 14 else 36
    repeat(count) { i ->
        val x = w * ((0.07f + i * 0.618034f) % 1f)
        val altitude = h * ((0.13f + i * 0.41421f) % 1f)
        val pulse = 0.7f + 0.3f * sin(turn + i)
        star(
            x,
            altitude,
            unit * (0.004f + i % 4 * 0.002f) * pulse,
            (if (i % 3 == 0) moon else tint).copy(alpha = if (banner) 0.55f else 0.28f),
        )
    }
    repeat(3) { i ->
        val f = (phase + i / 3f) % 1f
        val end = Offset(w * (1.1f - 1.2f * f), h * (0.08f + i * 0.22f + 0.3f * f))
        val color = tint.copy(alpha = sin(f * PI.toFloat()) * 0.34f)
        withTransform({
            translate(end.x, end.y)
            scale(unit, unit, Offset.Zero)
        }) {
            drawLine(
                if (night) nightTrail else dayTrail,
                Offset(0.18f, -0.06f), Offset.Zero, 0.003f, alpha = color.alpha
            )
        }
        star(end.x, end.y, unit * 0.011f, color)
    }
}
