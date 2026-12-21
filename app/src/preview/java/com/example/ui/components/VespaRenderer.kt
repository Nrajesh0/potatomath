package com.example.ui.components

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.*

internal enum class VespaTrick(val title: String, val hint: String) {
    LIFT("Front wheel up", "Zip calls the start. Vespa catches air."),
    FLIP("Catch me", "One helmet, one spin, one clean catch."),
    BUMP("Pit partners", "A fist bump for the smallest mechanic."),
    RUSH("Slipstream", "Tuck in and chase the mint line."),
    CHECK("Systems check", "Zip scans the visor. Green means go!"),
    BEAT("Bass check", "The whole pit lane hears this one."),
    NAP("Power save", "Four seconds before the next race."),
    WIN("Photo finish", "A victory lap under the lights."),
}

internal enum class VespaMood {
    IDLE,
    FOCUS,
    OOPS,
    SLEEP,
    FEVER,
    VICTORY,
}

private val pink = Color(0xffff188a)
private val mint = Color(0xff59ffd9)
private val ink = Color(0xff180e22)
private val white = Color.White
private const val tau = 6.2831853f
private val O = Offset.Zero

private fun Float.up(a: Float, b: Float): Float {
    val f = ((this - a) / (b - a)).coerceIn(0f, 1f)
    return f * f * (3 - 2 * f)
}

private fun Offset.rot(d: Float): Offset {
    val a = d * tau / 360
    return Offset(x * cos(a) - y * sin(a), y * cos(a) + x * sin(a))
}

private fun mix(a: Offset, b: Offset, t: Float) = a + (b - a) * t

private fun Offset.direction() = atan2(-x, y) * 360 / tau

private inline fun DrawScope.at(
    v: Offset,
    d: Float = 0f,
    s: Float = 1f,
    block: DrawScope.() -> Unit,
) {
    translate(v.x, v.y) { rotate(d, O) { scale(s, O) { block() } } }
}

private fun path(d: String) = PathParser().parsePathString(d).toPath()

private val star = path("M0 -24Q2 -2 20 0Q2 2 0 24Q-2 2 -20 0Q-2 -2 0 -24")
private val shoulderL = Offset(-100f, -235f)
private val shoulderR = Offset(102f, -235f)
private val jaw = Offset(0f, -275f)
private val rear = Offset(-344f, 354f)
private val front = Offset(798f, 354f)
private val pivot = Offset(356f, 523f)

private val torsoMask = path("M232 597H584L596 1114H204L227 958Z")

internal class VespaArt(
    val sheet: ImageBitmap,
    val bike: ImageBitmap,
    val hat: String,
    color: String,
    val effect: String,
) {
    // Recolor the riding gear without altering the portrait or its skin tones.
    val livery =
        when (color) {
            "color_dev_vespa_ice" ->
                floatArrayOf(
                    .12f,
                    .36f,
                    .52f,
                    0f,
                    0f,
                    .16f,
                    .82f,
                    .02f,
                    0f,
                    0f,
                    .85f,
                    .10f,
                    .05f,
                    0f,
                    0f,
                    0f,
                    0f,
                    0f,
                    1f,
                    0f,
                )
            "color_dev_vespa_sun" ->
                floatArrayOf(
                    .89f,
                    .11f,
                    0f,
                    0f,
                    0f,
                    .36f,
                    .63f,
                    .01f,
                    0f,
                    0f,
                    .04f,
                    .06f,
                    .24f,
                    0f,
                    0f,
                    0f,
                    0f,
                    0f,
                    1f,
                    0f,
                )
            "color_dev_vespa_iris" ->
                floatArrayOf(
                    .65f,
                    .22f,
                    .13f,
                    0f,
                    0f,
                    .12f,
                    .35f,
                    .53f,
                    0f,
                    0f,
                    .65f,
                    .33f,
                    .02f,
                    0f,
                    0f,
                    0f,
                    0f,
                    0f,
                    1f,
                    0f,
                )
            else -> null
        }?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
}

private val fin = path("M120 -23 L210 -96 L188 -40 L202 -47 L165 5 L135 12 Z")

private fun DrawScope.helmetGear(a: VespaArt, t: Float) {
    when (a.hat) {
        "hat_dev_vespa_fins" ->
            for (side in intArrayOf(-1, 1)) scale(side.toFloat(), 1f, O) {
                drawPath(fin, ink, style = Stroke(12f, join = StrokeJoin.Round))
                drawPath(fin, mint)
                drawLine(white, Offset(138f, -17f), Offset(187f, -67f), 6f, StrokeCap.Round)
                drawCircle(pink, 10f, Offset(146f, -11f))
            }
        "hat_dev_vespa_halo" ->
            at(Offset(0f, -165f + 7 * sin(t * tau)), -7f) {
                drawOval(
                    Color(0x66FF9D10),
                    Offset(-118f, -23f),
                    Size(236f, 46f),
                    style = Stroke(20f),
                )
                drawOval(
                    Color(0xFFFFDA55),
                    Offset(-118f, -23f),
                    Size(236f, 46f),
                    style = Stroke(8f),
                )
                spark(
                    Offset(118 * cos(t * tau * .5f), 23 * sin(t * tau * .5f)),
                    white,
                    1.2f,
                    t * 90,
                )
            }
    }
}

private fun DrawScope.circuitEffect(a: VespaArt, t: Float) {
    when (a.effect) {
        "fx_dev_vespa_boost" ->
            for (i in 0..7) {
                val q = (t * .5f + .38f * i) % 1f
                val point = Offset(-680 + q * 1150, -75f - 90 * i - q * 285)
                val tone = if (i % 2 == 0) pink else mint
                val end = point + Offset(151f, -37f)
                val strength = sin(q * tau * .5f)
                drawLine(tone, point, end, 31f, StrokeCap.Round, alpha = .21f * strength)
                drawLine(tone, point, end, 10f, StrokeCap.Round, alpha = strength)
                spark(end, white, strength, t * 90)
            }
        "fx_dev_vespa_flags" ->
            for (i in 0..11) {
                val q = (t * .25f + .618f * i) % 1f
                val center =
                    Offset(
                        (if (i % 2 == 0) 1 else -1) * (454 + 98 * sin(i + tau * q)),
                        -1320 + 1200 * q,
                    )
                at(center, 32 * sin(tau * q + i), sin(q * tau * .5f)) {
                    if (i % 3 == 0) spark(O, pink, 1.7f, t * 90)
                    else
                        for (j in 0..5) drawRect(
                            if ((j + i) % 2 == 0) ink else if (i % 2 == 0) mint else white,
                            Offset((j % 3 - 1) * 26f, (j / 3 - 1) * 26f),
                            Size(27f, 27f),
                        )
                }
            }
    }
}

private fun DrawScope.part(a: VespaArt, x: Float, y: Float, l: Int, t: Int, r: Int, b: Int) {
    translate(-x, -y) {
        clipRect(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat()) {
            drawImage(a.sheet, colorFilter = a.livery)
        }
    }
}

private fun DrawScope.spark(v: Offset, c: Color, s: Float, d: Float = 0f) {
    if (s > .001f) at(v, d, s) { drawPath(star, c) }
}

private fun DrawScope.halo(v: Offset, c: Color, r: Float, f: Float) {
    if (f > .001f)
        drawCircle(
            Brush.radialGradient(
                listOf(c.copy(alpha = f.coerceIn(0f, 1f)), Color.Transparent),
                v,
                r,
            ),
            r,
            v,
        )
}

internal class VespaMotion(
    val t: Float,
    val action: VespaTrick?,
    val u: Float,
    val mood: VespaMood,
) {
    fun pulse(a: Float, b: Float, c: Float, d: Float) = u.up(a, b) * (1 - u.up(c, d))

    fun on(id: VespaTrick) = if (id == action) 1f else 0f

    val beat = sin(t * tau / 2)
    val breath = sin(t * tau)
    val ride = on(VespaTrick.LIFT) + on(VespaTrick.RUSH) + on(VespaTrick.WIN)
    val launch = ride * pulse(.04f, .31f, .795f, .97f)
    val mount = ride * pulse(.16f, .35f, .70f, .88f)
    val bike = ride * pulse(.185f, .345f, .706f, .867f)
    val lid = ride * pulse(.035f, .252f, .752f, .966f)
    val wheelie = on(VespaTrick.LIFT) * pulse(.355f, .49f, .535f, .683f)
    val impact = on(VespaTrick.LIFT) * pulse(.656f, .701f, .706f, .77f)
    val dash = on(VespaTrick.RUSH) * pulse(.303f, .445f, .622f, .745f)
    val win =
        if (mood == VespaMood.VICTORY) 1f else on(VespaTrick.WIN) * pulse(.345f, .49f, .581f, .705f)
    val wave = win * sin(u * 4 * tau)
    val hop = ride * (pulse(.096f, .209f, .224f, .343f) + pulse(.71f, .831f, .835f, .938f))
    val throwUp = on(VespaTrick.FLIP) * pulse(.08f, .27f, .48f, .63f)
    val flight = if (action == VespaTrick.FLIP) ((u - .22f) / .43f).coerceIn(0f, 1f) else 0f
    val arc = 4 * flight * (1 - flight)
    val flipStretch = on(VespaTrick.FLIP) * pulse(.132f, .22f, .55f, .66f)
    val bump = on(VespaTrick.BUMP) * pulse(.14f, .38f, .525f, .825f)
    val tap = on(VespaTrick.BUMP) * pulse(.378f, .445f, .451f, .57f)
    val check = on(VespaTrick.CHECK)
    val present = check * pulse(.095f, .32f, .77f, .966f)
    val cross = check * pulse(.015f, .32f, .747f, .993f)
    val scan = check * pulse(.32f, .4f, .566f, .625f)
    val pass = check * pulse(.584f, .657f, .769f, .84f)
    val confirm = check * pulse(.64f, .706f, .715f, .786f)
    val shock = if (mood == VespaMood.OOPS) 1f else 0f
    val music = on(VespaTrick.BEAT) * pulse(.04f, .24f, .78f, .99f)
    val groove = music * sin(u * 3 * tau)
    val nod = music * sin(u * 6 * tau - .6f)
    val sleep =
        if (mood == VespaMood.SLEEP) 1f else on(VespaTrick.NAP) * pulse(.105f, .37f, .684f, .791f)
    val wake = on(VespaTrick.NAP) * pulse(.685f, .78f, .8f, .975f)
    val crouch =
        ride * (pulse(.0f, .082f, .088f, .177f) + pulse(.864f, .938f, .94f, 1f)) +
            on(VespaTrick.FLIP) *
                (pulse(.025f, .13f, .145f, .246f) + pulse(.59f, .689f, .714f, .9f))
    val hip =
        Offset(
            2 * beat +
                15 * groove +
                22 * bump +
                19 * present +
                21 * arc +
                launch * (132 * sin((u - .48f) * tau) - 158),
            -478f - 130 * mount - 127 * hop +
                48 * crouch +
                10 * sleep +
                5 * nod +
                16 * music +
                1.8f * breath * (1 - mount),
        )
    val tilt = -29 * wheelie
    val lean =
        5 * wheelie + .32f * beat + 4 * crouch + 31 * mount + 9 * dash + 5 * impact - 5 * win +
            4 * bump - 12 * shock + 2 * groove - 8 * sleep + 7 * wake + 6 * arc
    val chin = jaw.rot(lean)

    fun focus(x: Float): Float {
        fun gaze(a: Float, b: Float, c: Float, d: Float) = x.up(a, b) * (1 - x.up(c, d))
        return ride *
            (-.61f * gaze(0f, .085f, .1f, .207f) + gaze(.123f, .27f, .718f, .89f) -
                .53f * gaze(.8f, .865f, .88f, .951f)) +
            on(VespaTrick.FLIP) * -gaze(.01f, .12f, .75f, .923f) +
            on(VespaTrick.BUMP) * gaze(.0f, .115f, .725f, .911f) +
            check * (gaze(.0f, .06f, .08f, .205f) - gaze(.158f, .29f, .79f, .952f)) +
            on(VespaTrick.BEAT) * gaze(.03f, .18f, .725f, .919f) * sin(x * 2 * tau) -
            on(VespaTrick.NAP) * gaze(.02f, .27f, .66f, .93f)
    }

    val yaw = focus(u - .046f)
    val look = focus(u)
    val pitch =
        .62f * crouch - .86f * arc + .6f * sleep - .68f * wake +
            .33f * nod +
            .7f * bump +
            .91f * present +
            .3f * confirm +
            .48f * mount
    val head =
        10 * wheelie - .87f * lean + 3 * yaw - 2 * arc + 2 * nod - 5 * sleep - 2 * present +
            5 * impact

    val blink = 1 - abs((t % 4f) - 3.595f).up(.014f, .094f)
    val wink =
        max(
            if (mood == VespaMood.FEVER) 1f else 0f,
            on(VespaTrick.BUMP) * pulse(.45f, .502f, .59f, .674f) +
                on(VespaTrick.FLIP) * pulse(.722f, .772f, .847f, .906f),
        )
    val rightHand =
        mix(
            Offset(
                164f + 22 * groove + 40 * sleep,
                -35f + 4 * beat + 84 * sleep - 74 * music + 23 * nod,
            ),
            Offset(455f, -64f),
            mount,
        ) +
            Offset(
                205 * bump - 26 * tap + 58 * confirm + 54 * wake,
                -114 * bump + 108 * bump * (1 - bump) - 65 * confirm - 92 * wake,
            ) +
            Offset(-55 * win + 14 * wave, -136 * win)
    val leftHand =
        mix(
            Offset(
                -174f - 112 * present - 63 * flipStretch + 5 * sleep - 32 * shock,
                -4f - 46 * present - 86 * throwUp + 36 * crouch - 23 * sleep + 19 * nod,
            ),
            Offset(425f, -97f),
            mount,
        )
}

// Keep the portrait rigid. Each pupil moves within its own eye opening.
private val iris =
    Brush.verticalGradient(
        listOf(Color(0xff340429), Color(0xffa50065), pink, Color(0xffff97bd)),
        -30f,
        28f,
    )

private val eyes =
    listOf(
        path("M238 387 Q277 378 313 409 Q315 425 308 435 L268 436 Q238 429 238 387Z"),
        path("M397 400 Q427 368 477 370 Q480 426 434 425 L409 425 Q398 421 397 400Z"),
    )
// Cover the painted lashes only as the lids close.
private val fringeL = path("M195 354 L234 331 L262 332 Q227 385 195 405Z")
private val lockL = path("M221 383 L232 369 Q235 432 267 457 Q233 443 217 419Z")
private val lockR = path("M488 332 L515 331 L507 389 Q494 430 471 440 Q503 389 488 332Z")
private val cheeks =
    listOf(
        path(
            "M202 360 L236 362 L252 345 L261 342 L288 333 L311 371 L324 399 Q327 425 314 442 Q273 456 230 436 L218 392 Z"
        ),
        path(
            "M373 373 Q421 302 470 312 L486 347 L510 341 L491 368 Q485 421 454 430 L405 430 Q388 418 373 373Z"
        ),
    )
private val lipArea = path("M325 467 Q354 468 404 451 Q392 491 347 486 Q331 482 325 467Z")
private val skin =
    Brush.verticalGradient(
        listOf(Color(0xffffb295), Color(0xffffc6af), Color(0xffffbcaa)),
        344f,
        444f,
    )
private val sclera = Brush.verticalGradient(listOf(Color(0xffdeafb6), white), 380f, 414f)

private fun DrawScope.face(a: VespaArt, m: VespaMotion) {
    clipRect(0f, 0f, 616f, 570f) { drawImage(a.sheet) }
    val happy = m.on(VespaTrick.BEAT) * m.pulse(.38f, .46f, .555f, .625f)
    val rest = max(m.blink, m.sleep)
    val surprise = max(m.shock, max(m.wake, m.arc * m.arc))
    val focus = max(if (m.mood == VespaMood.FOCUS) 1f else 0f, max(m.present * (1 - m.pass), m.lid))
    val joy =
        max(
            happy,
            max(
                if (m.mood == VespaMood.VICTORY) 1f else 0f,
                max(m.pass, max(m.tap, m.music * (.75f + .25f * m.nod))),
            ),
        )
    for (i in 0..1) {
        val left = i == 0
        val shut = max(happy, max(rest, if (left) m.wink else 0f))
        val x0 = if (i == 0) 286f else 427f
        val y0 = if (i == 0) 405f else 393f
        val gaze = (abs(m.look) + abs(m.pitch)).up(.005f, .24f)
        if (gaze > 0f)
            clipPath(eyes[i]) {
                drawPath(
                    eyes[i],
                    Brush.verticalGradient(
                        listOf(Color(0xff753653), Color(0xffffecf1), white),
                        y0 - 35,
                        y0 + 23,
                    ),
                    alpha = gaze,
                )
                at(Offset(x0 + 15 * m.look, y0 + 8 * m.pitch)) {
                    drawOval(iris, Offset(-28f, -33f), Size(56f, 66f), alpha = gaze)
                    drawOval(
                        ink.copy(alpha = gaze),
                        Offset(-28f, -33f),
                        Size(56f, 66f),
                        style = Stroke(2.5f),
                    )
                    drawOval(ink.copy(alpha = gaze), Offset(-8f, -16f), Size(16f, 29f))
                    drawCircle(white.copy(alpha = gaze), 4.2f, Offset(-5f, -9f))
                    drawCircle(white.copy(alpha = .76f * gaze), 2.5f, Offset(12f, 13f))
                }
            }

        // Keep the original open eyes and eyebrows intact in idle.
        if (shut <= .001f) continue
        val cover = shut.up(0f, .10f)
        drawPath(cheeks[i], skin, alpha = cover)
        // Restore the hairline over the edges of the animated eyelids.
        if (left) {
            drawPath(
                fringeL,
                Brush.horizontalGradient(
                    listOf(Color(0xfffa0586), Color(0xffef017c), Color(0xff860040)),
                    205f,
                    247f,
                ),
            )
            drawPath(
                lockL,
                Brush.horizontalGradient(listOf(Color(0xff241127), Color(0xff462138)), 213f, 249f),
            )
        } else
            drawPath(
                lockR,
                Brush.horizontalGradient(listOf(Color(0xff432341), Color(0xff230f28)), 482f, 511f),
            )
        val x = if (left) 276f else 438f
        val y = if (left) 411f else 400f
        at(Offset(x, y), if (left) 6f else -9f) {
            val dir = if (left) 1f else -1f
            val h = 1 - shut
            val brow = -49f + 16 * shut - 8 * surprise
            val slope = dir * (13 * h - 10 * surprise)
            val b =
                Path().apply {
                    moveTo(-31f, brow - slope)
                    quadraticTo(0f, brow - 15, 31f, brow + slope)
                    quadraticTo(0f, brow - 1, -31f, brow - slope)
                }
            drawPath(b, Color(0xff412033).copy(alpha = cover))

            val edge = 4 - 15 * h
            val mid = 22 - 63 * h - 42 * max(m.wink, happy) * shut * (1 - rest)
            val opening =
                Path().apply {
                    moveTo(-39f, edge)
                    quadraticTo(0f, mid, 39f, edge)
                    quadraticTo(0f, 22 + 42 * h, -39f, edge)
                    close()
                }
            if (h > .01f && cover > 0f)
                clipPath(opening) {
                    drawPath(opening, sclera, alpha = cover)
                    at(Offset(dir * 4 + 11 * m.look, -5 + 7 * m.pitch)) {
                        drawOval(iris, Offset(-26f, -32f), Size(52f, 64f))
                        drawOval(ink, Offset(-26f, -32f), Size(52f, 64f), style = Stroke(3f))
                        drawOval(ink, Offset(-9f, -20f), Size(18f, 34f))
                        drawCircle(white, 5.5f, Offset(-6f, -12f))
                        drawCircle(white, 2.6f, Offset(13f, 10f))
                    }
                }
            val lash =
                Path().apply {
                    moveTo(-39f, edge)
                    quadraticTo(0f, mid, 39f, edge)
                    quadraticTo(0f, mid - 12 - 6 * h, -39f, edge)
                    close()
                }
            drawPath(lash, ink.copy(alpha = cover))
            drawLine(
                ink.copy(alpha = cover),
                Offset(-dir * 30, edge + (mid - edge) * .17f - 1),
                Offset(-dir * 45, edge - 6),
                4f,
                StrokeCap.Round,
            )
            for (j in -1..1) drawLine(
                Color(0xffef807b).copy(alpha = .50f * cover),
                Offset(-dir * 26 + 7 * j, 28f),
                Offset(-dir * 29 + 7 * j, 33f),
                2f,
                StrokeCap.Round,
            )
        }
    }
    // A shared lip contour narrows before a blink and relaxes during sleep.
    val calm = max(max(rest.up(0f, .73f), m.wink), focus)
    val oh = surprise * (1 - calm)
    val laugh = joy * (1 - calm) * (1 - oh)
    val change = max(calm, max(oh, laugh)).up(0f, .26f)
    if (change <= 0f) return
    drawPath(lipArea, Color(0xffffc6b1).copy(alpha = change))
    val half = 35f - 21 * calm - 24 * oh - 2 * laugh + 9 * m.wink * (1 - rest)
    val top = 3f + 3 * calm - 26 * oh - 6 * laugh + 12 * m.wink * (1 - rest) - 6 * focus
    val gap = 31 * (1 - calm) + 14 * laugh + 15 * oh
    at(Offset(364f, 464f + 9 * calm + 7 * oh), -12 + 9 * calm + 10 * oh) {
        val lips =
            Path().apply {
                moveTo(-half, 0f)
                quadraticTo(0f, top, half, 0f)
                quadraticTo(0f, top + gap, -half, 0f)
                close()
            }
        if (gap > .1f) {
            drawPath(lips, Color(0xfffff4f1).copy(alpha = change))
            val open = max(oh, laugh).up(.12f, .41f) * change
            if (open > 0f)
                clipPath(lips) {
                    drawPath(lips, Color(0xff701731).copy(alpha = open))
                    drawOval(
                        Color(0xffff7484).copy(alpha = open),
                        Offset(-21f, 10f - 8 * oh),
                        Size(45f, 25f),
                    )
                    if (laugh > 0)
                        drawOval(
                            white.copy(alpha = laugh.up(.02f, .42f)),
                            Offset(-35f, -15f),
                            Size(70f, 20f),
                        )
                }
        }
        drawPath(
            lips,
            Color(0xff692132).copy(alpha = change),
            style = Stroke(2.5f + 1.2f * calm, join = StrokeJoin.Round),
        )
    }
}

// Solve a two-link chain, retaining a rounded overlap at each joint.
private fun elbow(start: Offset, end: Offset, l: Float, k: Float, side: Float): Offset {
    val d = end - start
    val length = d.getDistance().coerceAtLeast(1f)
    val extent = min(length, l + k)
    val reach = (extent * extent + l * l - k * k) / (2 * extent)
    val normal = sqrt(max(0f, l * l - reach * reach))
    return start + d * (reach / extent) + Offset(-d.y, d.x) * (side * normal / length)
}

private inline fun DrawScope.bone(
    v: Offset,
    w: Offset,
    d: Offset,
    scale: Float,
    draw: DrawScope.() -> Unit,
) {
    // A joint can rotate, but never lengthen the artwork along one axis.
    at(v, (w - v).direction() - d.direction(), scale) { draw() }
}

private fun DrawScope.arm(a: VespaArt, m: VespaMotion, left: Boolean, glove: Boolean = false) {
    val start =
        (if (left) mix(shoulderL, Offset(18f, -220f), m.mount)
            else mix(shoulderR, Offset(32f, -230f), m.mount))
            .rot(m.lean)
    val end = if (left) m.leftHand else m.rightHand
    val reach = (end.x - start.x).up(95f, 241f)
    val outer = elbow(start, end, 166f, 154f, if (left) 1f else -1f)
    val lower = elbow(start, end, 166f, 154f, 1f)
    val joint = if (left) outer else mix(outer, lower, reach) + Offset(0f, 54 * reach * (1 - reach))
    val l = if (left) 19 else 599
    val r = if (left) 222 else 790
    val sx = if (left) 157f else 669f
    val ex = if (left) 112f else 693f
    val hand = if (left) 134f else 657f
    if (!glove) {
        drawLine(ink, start, joint, 102f, StrokeCap.Round)
        drawLine(Color(0xff511037), joint, end, 85f, StrokeCap.Round)
        drawCircle(Color(0xff359f8e), 58f, joint)
        bone(start, joint, Offset(ex - sx, 177f), .91f) { part(a, sx, 704f, l, 616, r, 892) }
    }
    bone(end, joint, Offset(ex - hand, -168f), .91f) {
        part(a, hand, 1049f, l, if (glove) 994 else 829, r, 1116)
    }
}

private fun DrawScope.leg(a: VespaArt, m: VespaMotion, left: Boolean) {
    val side = if (left) -1 else 1
    val start = Offset(side * (73 - 45 * m.mount), -5f)
    val end =
        mix(
            Offset(
                132f * side - m.hip.x * (1 - m.hop),
                -m.hip.y - 137f - 196 * m.hop + min(0f, side * m.groove) * 28,
            ),
            Offset(if (left) -4f else 18f, 226f),
            m.mount,
        )
    val d = end - start
    val h = sqrt(max(0f, 180f * 180f - d.getDistanceSquared() * .25f))
    val bend = mix(Offset(side * .26f, 0f), Offset(1.16f, -.42f), m.mount)
    val knee = start + d * .59f + bend * h * .98f
    val x = if (left) 906f else 1122f
    val l = if (left) 796 else 1030
    val r = if (left) 1006 else 1253
    drawLine(ink, start, knee, 113f, StrokeCap.Round)
    bone(start, knee, Offset(0f, 227f), .89f) { part(a, x, 650f, l, 585, r, 918) }
    bone(knee, end, Offset(0f, 164f), .88f) { part(a, x, 877f, l, 838, r, 1082) }
    at(end, side * -3f + (if (left) 18f else -13f) * m.hop - 12 * m.mount, .87f) {
        part(a, x, 1041f, if (left) 780 else l, 961, r, 1224)
    }
}

private fun DrawScope.bike(a: VespaArt, m: VespaMotion) {
    if (m.bike < .001f) return
    val charge = sin(PI.toFloat() * m.bike).coerceAtLeast(0f)
    for (i in 0..2) {
        val f = (i + 1) * .28f
        drawOval(
            (if (i == 1) mint else pink).copy(alpha = .85f * charge),
            Offset(-766 * f, 502f - 98 * i),
            Size(1532 * f, 120f),
            style = Stroke(7f),
        )
    }
    // Materialise full-size wheels first, then reveal the fairing up to the bars.
    val edge = 619f - 942 * m.bike
    if (charge > .01f)
        drawLine(mint.copy(alpha = charge * .78f), Offset(-612f, edge), Offset(1010f, edge), 6f)
    clipRect(-1200f, edge, 1200f, 800f) {
        translate(-661f, -278f) { drawImage(a.bike, colorFilter = a.livery) }
        for (hub in listOf(rear, front)) {
            for (i in 0..5) {
                drawArc(
                    if (i % 2 == 1) mint else white,
                    (m.u * 4320f + i * 60) % 360,
                    23f,
                    false,
                    hub - Offset(173f, 173f),
                    Size(346f, 346f),
                    style = Stroke(6f),
                )
            }
        }
        halo(Offset(787f, 11f), white, 138f, .62f)
        val tail = Offset(-425f, -3f)
        halo(tail, pink, 122f, .85f)
        for (i in -1..1) {
            val f = 1 - (m.u * 17 + i * .31f + 1) % 1f
            drawLine(
                if (i == 0) white else pink,
                tail + Offset(0f, i * 21f),
                tail + Offset(-f * (130 + 128 * m.dash), i * 29f - 15 * f),
                10 * f,
                StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.helmet(a: VespaArt, m: VespaMotion) {
    val resting = m.leftHand + Offset(-111f, -92f)
    val worn = m.chin + Offset(0f, -232f).rot(m.lean + m.head)
    val air = 4 * m.lid * (1 - m.lid)
    val center =
        mix(resting, worn, m.lid) + Offset(-219 * air - 58 * m.arc, -201 * air - 592 * m.arc)
    val turn =
        (-12 + 12 * m.present + 1 * m.beat) * (1 - m.lid) +
            (m.lean + m.head) * m.lid +
            360 * m.flight - 34 * air
    at(center, turn, .93f + .93f * m.lid) {
        part(a, 797f, 375f, 618, 113, 972, 540)
        halo(Offset(0f, 17f), pink, 100f, .12f + .09f * m.breath)
        if (m.pass > 0f) {
            drawOval(Color(0xff10081a).copy(alpha = m.pass), Offset(-102f, -40f), Size(213f, 115f))
            val ok =
                Path().apply {
                    moveTo(-46f, 9f)
                    lineTo(-9f, 43f)
                    lineTo(56f, -20f)
                }
            drawPath(
                ok,
                mint.copy(alpha = m.pass),
                style = Stroke(14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        profile(m)
        helmetGear(a, m.t)
    }
}

private val visor = path("M-94 -55 Q19 -99 137 -52 Q160 -3 138 43 Q105 98 -39 70 Q-121 55 -94 -55Z")
private val glass =
    Brush.verticalGradient(
        listOf(Color(0xff631751), Color(0xff20102c), Color(0xff090621), Color(0xff3d113a)),
        -75f,
        77f,
    )

private fun DrawScope.profile(m: VespaMotion) {
    val turn = m.mount.up(.01f, .76f)
    if (turn <= 0f) return
    drawPath(visor, glass, alpha = turn)
    drawPath(visor, ink.copy(alpha = turn), style = Stroke(5f))
    drawArc(
        white.copy(alpha = turn * .42f),
        228f,
        78f,
        false,
        Offset(-64f, -65f),
        Size(225f, 87f),
        style = Stroke(3f),
    )
    val hub = Offset(-67f - 25 * turn, 7f)
    drawCircle(ink.copy(alpha = turn), 65f, hub)
    drawCircle(Color(0xff72385e).copy(alpha = turn), 55f, hub, style = Stroke(6f))
    drawCircle(pink.copy(alpha = turn), 39f, hub, style = Stroke(4f))
    at(hub, -15f) { drawPath(bolt, mint.copy(alpha = turn)) }
    val accent = if (m.dash > .1f) mint else pink
    for (i in 0..1) {
        val x = 28f + 80 * i
        val line =
            Path().apply {
                moveTo(x - 17, 12f)
                quadraticTo(x, -19 + 33 * m.dash, x + 17, 12f - 15 * m.dash)
            }
        for (w in listOf(22f, 10f, 4f)) drawPath(
            line,
            (if (w == 4f) white else accent).copy(alpha = turn * (if (w == 22f) .28f else 1f)),
            style = Stroke(w, cap = StrokeCap.Round),
        )
    }
}

private val bolt = path("M5 -29L-19 4H-3L-8 29L19 -6H3Z")
private val shell =
    path("M-74 -245Q-48 -299 50 -266 Q121 -212 90 -105L98 -18 Q36 24 -105 -9Q-83 -120 -74 -245Z")
private val fabric =
    Brush.horizontalGradient(
        listOf(
            Color(0xff08605e),
            Color(0xff37ce9a),
            Color(0xff8cffcb),
            Color(0xff267f83),
            Color(0xff18122b),
        ),
        -99f,
        100f,
    )
private val seam = path("M-93 -129L22 -214L4 -173L82 -213L-92 -62Z")

private fun DrawScope.jacket(a: VespaArt, m: VespaMotion) {
    val side = m.mount.up(.13f, .85f)
    val width = 158f - 54 * side
    clipRect(-width, -334f, width, 108f) {
        scale(.82f, O) {
            translate(-405f, -1000f) {
                clipPath(torsoMask) { drawImage(a.sheet, colorFilter = a.livery) }
            }
        }
    }
    if (side > 0f) {
        drawOval(ink.copy(alpha = side), Offset(-98f, -48f), Size(190f, 135f))
        drawPath(shell, ink.copy(alpha = side), style = Stroke(8f))
        drawPath(shell, fabric, alpha = side)
        clipPath(shell) {
            drawPath(seam, pink.copy(alpha = side))
            drawLine(ink.copy(alpha = side), Offset(-97f, -95f), Offset(82f, -213f), 8f)
            drawLine(white.copy(alpha = side), Offset(-97f, -90f), Offset(82f, -208f), 3f)
            drawLine(ink.copy(alpha = side), Offset(-122f, -16f), Offset(118f, -34f), 40f)
            for (i in -5..5) drawRect(
                white.copy(alpha = side),
                Offset(i * 20f, -34f - 1.5f * i + if (i % 2 == 0) 0 else 14),
                Size(20f, 14f),
            )
            drawLine(pink.copy(alpha = side), Offset(-122f, 2f), Offset(118f, -16f), 14f)
        }
    }
}

private fun DrawScope.racer(a: VespaArt, m: VespaMotion) {
    leg(a, m, true)
    arm(a, m, true)
    translate(0f, -m.hip.y - 608f) { bike(a, m) }
    leg(a, m, false)
    if (m.win > .001f)
        at(m.rightHand, 8f + 5 * m.wave, m.win) {
            drawLine(ink, O, Offset(0f, -362f), 18f, StrokeCap.Round)
            drawLine(mint, O, Offset(0f, -362f), 8f, StrokeCap.Round)
            for (i in 0..5) for (j in 0..3) {
                val x = i * 43f
                fun fold(z: Float) = 22 * sin(z * .021f - m.t * 2 * tau)
                val y = -356 + j * 43f
                val tile =
                    Path().apply {
                        moveTo(x, y + fold(x))
                        lineTo(x + 44, y + fold(x + 44))
                        lineTo(x + 44, y + 44 + fold(x + 44))
                        lineTo(x, y + 44 + fold(x))
                        close()
                    }
                drawPath(tile, if ((i + j) % 2 == 0) white else Color(0xff30143c))
            }
        }
    at(O, m.lean) {
        drawCircle(Color(0xff9c433d), 46f, jaw + Offset(0f, 14f))
        jacket(a, m)
    }
    // The near thigh passes in front of the seat and under the jacket hem.
    if (m.mount > 0f) {
        val rise = m.mount.up(.25f, .91f)
        val y = 340f - 343 * rise
        val legEdge =
            Path().apply {
                moveTo(-130f, y + 55f)
                cubicTo(8f, y + 114f, 14f, y - 70f, 220f, y - 56f)
                lineTo(348f, 450f)
                lineTo(-130f, 450f)
                close()
            }
        clipPath(legEdge) { leg(a, m, false) }
    }
    arm(a, m, false)
    at(m.chin, m.lean + m.head, 1.02f) { translate(-pivot.x, -pivot.y) { face(a, m) } }
    helmet(a, m)
    // The gripping fingers wrap over the bottom edge of the helmet.
    if (m.lid < .12f && m.arc < .15f) {
        val cover = (1 - m.lid.up(.0f, .12f)) * (1 - m.arc.up(0f, .15f))
        clipRect(
            m.leftHand.x + 40f - 82f * cover,
            m.leftHand.y - 54,
            m.leftHand.x + 74,
            m.leftHand.y + 74,
        ) {
            arm(a, m, true, true)
        }
    }
}

private fun DrawScope.drone(a: VespaArt, m: VespaMotion) {
    val home =
        Offset(
            417 +
                22 * m.beat +
                52 * m.tap +
                48 * m.arc +
                236 * m.launch +
                51 * m.rideSwing() +
                102 * m.bump +
                135 * m.win,
            -940f + 26 * m.breath + 312 * m.bump - 24 * m.tap + 99 * m.sleep -
                63 * m.groove -
                490 * m.launch,
        )
    val helmet = m.hip + m.leftHand + Offset(-111f, -92f)
    val pos =
        mix(home, Offset(-490f, -991f + 14 * m.breath - 43 * m.confirm), m.cross) +
            Offset(0f, -423f * 4 * m.cross * (1 - m.cross))
    if (m.scan > 0f) {
        val start = pos + Offset(0f, 80f)
        val y = helmet.y - 95 + 185 * ((m.u - .325f) / .285f).coerceIn(0f, 1f)
        val p = Offset(helmet.x - 129, y)
        val q = Offset(helmet.x + 129, y)
        val beam =
            Path().apply {
                moveTo(start.x, start.y)
                lineTo(p.x, p.y)
                lineTo(q.x, q.y)
                close()
            }
        drawPath(
            beam,
            Brush.verticalGradient(listOf(Color.Transparent, mint), start.y, y),
            alpha = .30f * m.scan,
        )
        drawLine(mint.copy(alpha = m.scan), p, q, 8f, StrokeCap.Round)
        drawLine(white.copy(alpha = m.scan), p, q, 3f, StrokeCap.Round)
    }
    if (m.pass > 0f)
        for (i in 0..4) spark(helmet + Offset(-195f, 0f).rot(i * 38f), mint, m.pass * .86f)
    at(pos, -6 + 6 * m.beat + 18 * m.tap + 13 * m.confirm, .79f + .08f * m.tap) {
        halo(O, pink, 172f, .23f)
        part(a, 1100f, 378f, 973, 234, 1254, 521)
    }
    if (m.tap > 0f)
        for (i in 0..7) spark(
            pos + Offset(-138f, 7f) + Offset(0f, 94 - 44 * m.tap).rot(i * 45f),
            if (i % 2 == 0) mint else white,
            m.tap,
        )
}

private fun VespaMotion.rideSwing() = launch * (1 + sin(u * tau))

internal fun DrawScope.drawVespa(
    a: VespaArt,
    t: Float,
    action: VespaTrick? = null,
    progress: Float = 0f,
    mood: VespaMood = VespaMood.IDLE,
) {
    val m = VespaMotion(t, action, progress, mood)
    val k =
        min(
            size.width /
                (1440 +
                    795 * m.launch +
                    205 * m.check * m.pulse(0f, .135f, .87f, 1f) +
                    112 * m.arc),
            size.height /
                (1692 + 532 * m.launch + 125 * m.check * m.pulse(0f, .135f, .87f, 1f) + 124 * m.arc),
        )
    if (k <= 0) return
    at(center + Offset(0f, k * (636 + 181 * m.launch + 40 * m.arc)), 0f, k) {
        val f = m.launch
        drawOval(ink.copy(alpha = .7f), Offset(-327f - 452 * f, -20f), Size(654 + 938 * f, 60f))
        if (f > 0)
            for (i in 0..24) {
                val x = ((i * .618f + 1 - m.u * 3 + 4) % 1 - .5f) * 1750
                val y = -45f - (i * 137) % 1140
                drawLine(
                    (if (i % 3 == 0) mint else pink).copy(alpha = f * .48f * (1 - abs(x) / 885)),
                    Offset(x, y),
                    Offset(x - 134, y + 7),
                    3f + i % 5,
                    StrokeCap.Round,
                )
            }
        if (m.music > 0)
            for (i in -9..9) {
                val v = Offset(i * 63f, -327f)
                val h = (199 + 133 * sin(t * tau * 2 + i)) * m.music
                drawLine(
                    (if (i % 2 == 0) pink else mint).copy(alpha = .57f),
                    v,
                    v - Offset(0f, h),
                    19f,
                    StrokeCap.Round,
                )
            }
        if (m.impact > 0f)
            for (i in 0..12) {
                val x = (i - 6) * 33f
                val q = 1 - m.impact
                val base = Offset(m.hip.x + 799 + x * q, -13 - abs(x) * sin(q * 3.14159f) * .42f)
                drawLine(
                    if (i % 2 == 0) mint else pink,
                    base,
                    base + Offset(x * .26f, -23f),
                    7 * m.impact,
                    StrokeCap.Round,
                )
            }
        circuitEffect(a, t)
        at(m.hip) { rotate(m.tilt, rear) { racer(a, m) } }
        drone(a, m)
        if (m.sleep > 0)
            for (i in 0..2) {
                val q = (t * .5f + i / 3f) % 1
                at(Offset(243 + q * 149, -1002 - 318 * q), 12f, m.sleep * sin(q * tau / 2)) {
                    drawPath(zz, white, style = Stroke(12f, cap = StrokeCap.Round))
                }
            }
        if (m.win > 0)
            for (i in 0..37) {
                val q = (t * .75f + i * .19f) % 1
                spark(
                    Offset(733 * sin(i * 73f), -1700 + 1690 * q),
                    if (i % 2 == 0) mint else pink,
                    m.win * sin(q * tau / 2),
                    q * 360,
                )
            }
    }
}

private val zz = path("M-24 -28H24L-24 28H24")
