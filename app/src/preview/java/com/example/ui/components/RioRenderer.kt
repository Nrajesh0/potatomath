package com.example.ui.components

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.*

enum class RioTrick(val title: String, val hint: String) {
    JUMP("Rail jump", "One skate on each neon stripe."),
    TAG("Fresh paint", "One sweep. One electric lightning tag."),
    MUSIC("Bass drop", "Headphones on. Cap keeps the beat."),
    SPLAT("Paint backfire", "Cap gets a little too excited."),
    SPEED("Slipstream", "Rio ducks low and hits top speed."),
    BUMP("Fist bump", "Cap takes the shortcut to Rio’s glove."),
    NAP("Quiet wheels", "Even rooftop racers need a nap."),
    WIN("Neon minute", "Cap spins through a neon shower."),
}

enum class RioMood {
    IDLE,
    FOCUS,
    OOPS,
    SLEEP,
    FEVER,
    VICTORY,
}

private val cyan = Color(0xff0afaff)
private val flame = Color(0xffff8705)
private val gold = Color(0xffffcd3a)
private val ink = Color(0xff11091d)
private val coat = Color(0xff142991)
private val white = Color.White
private const val tau = 6.2831853f

private fun p(d: String) = PathParser().parsePathString(d).toPath()

private val flash = p("M-8 -31H18L2 -5H18L-18 33L-5 5H-21Z")
private val star = p("M0 -28Q2 -2 24 0Q2 2 0 28Q-2 2 -24 0Q-2 -2 0 -28")
private val paint =
    p(
        "M280 515Q313 486 346 513Q354 453 382 517Q455 479 433 522Q400 546 458 568Q474 598 430 593Q425 681 402 639Q389 567 347 601Q314 611 321 578Q245 594 315 548Z"
    )
private val tagShape = p("M688 452L966 370L853 551L1056 502L734 826L845 613L676 684L799 491Z")

// Masks follow seams in the approved 1024 x 1536 illustration. Each joint uses
// its own pivot. Decode once, then sample the same source for every layer.
class RioArt(
    val image: ImageBitmap,
    val standing: ImageBitmap,
    val hat: String,
    val color: String,
    val effect: String,
) {
    val portrait by lazy(LazyThreadSafetyMode.NONE) { RioPortrait() }
    // Shift the blue dye channel while retaining seams, neutral fabric and orange straps.
    val dye =
        when (color) {
            "color_rio_mint" -> dyeFilter(-.12f, .57f, -.22f)
            "color_rio_grape" -> dyeFilter(.54f, -.12f, .01f)
            "color_rio_coral" -> dyeFilter(1.08f, -.06f, -.74f)
            else -> null
        }
    val cap = p("M12 602H235L303 795L305 884L237 937L78 962Z")
    val head =
        p(
            "M80 0H699L692 264L748 402L769 513L705 544L665 546L658 558L648 562L638 545L618 552Q574 585 504 597Q438 587 386 551L243 567L90 468Z"
        )
    val roller = p("M698 214H1019V600H712L649 599L666 551L760 529L743 417L719 321Z")
    val grip =
        p("M87 584H327L391 568L444 565L387 617L358 648L282 670L258 734L196 748L157 730L87 720Z")
    val sleeve = p("M632 670Q584 716 602 816L620 860L599 893L614 947L672 926L777 860L736 722Z")
    val pocket = p("M583 777L620 754Q663 875 638 932L604 947Q612 914 583 883Z")
    val torso =
        p(
            "M184 762L270 718L291 706L348 662L352 640L382 624L412 589L459 585L503 595L577 582L622 580L681 609L791 809L682 1010L627 1004Q523 1034 337 1005L233 978Z"
        )
    val thighL = p("M250 1008L471 1025L465 1169L401 1222L282 1182Z")
    val thighR = p("M485 1026L648 1010L701 1125L684 1188L547 1220L508 1172L490 1123Z")
    val bootL = p("M170 1217L285 1196L308 1180L371 1191L406 1217L448 1226L466 1536H152Z")
    val bootR = p("M509 1235L576 1206L669 1183L708 1212L818 1536H484Z")
}

private fun DrawScope.piece(a: RioArt, mask: Path) {
    clipPath(mask) { drawImage(a.image) }
}

private inline fun DrawScope.joint(x: Float, y: Float, angle: Float, block: DrawScope.() -> Unit) {
    rotate(angle, Offset(x, y)) { block() }
}

private fun DrawScope.spark(
    x: Float,
    y: Float,
    r: Float,
    c: Color,
    bolt: Boolean = false,
    angle: Float = 0f,
) {
    translate(x, y) {
        joint(0f, 0f, angle) {
            scale(r / 26f, Offset.Zero) { drawPath(if (bolt) flash else star, c) }
        }
    }
}

private fun DrawScope.glow(x: Float, y: Float, r: Float, c: Color) {
    val at = Offset(x, y)
    drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), at, r), r, at)
}

private fun Float.up(a: Float, b: Float): Float {
    val f = ((this - a) / (b - a)).coerceIn(0f, 1f)
    return f * f * (3 - 2 * f)
}

// Natural cubic-like interpolation between acting beats, with a quiet start and end.
private fun curve(t: Float, vararg k: Float): Float {
    if (t <= k[0]) return k[1]
    for (i in 2 until k.size step 2) if (t < k[i]) {
        val dt = k[i] - k[i - 2]
        val s = (t - k[i - 2]) / dt
        fun tangent(j: Int): Float {
            if (j == 0 || j == k.size - 2) return 0f
            val l = (k[j + 1] - k[j - 1]) / (k[j] - k[j - 2])
            val r = (k[j + 3] - k[j + 1]) / (k[j + 2] - k[j])
            return if (l * r <= 0) 0f else 2 * l * r / (l + r)
        }
        return k[i - 1] +
            (k[i + 1] - k[i - 1]) * s * s * (3 - 2 * s) +
            dt * s * (1 - s) * ((1 - s) * tangent(i - 2) - s * tangent(i))
    }
    return k.last()
}

internal class RioActing(val action: RioTrick?, val u: Float) {
    fun target(t: Float): Float =
        when (action) {
            RioTrick.JUMP ->
                curve(t, 0f, 0f, .12f, .54f, .29f, .98f, .53f, .77f, .69f, .94f, .93f, 0f)
            RioTrick.TAG ->
                curve(t, 0f, 0f, .13f, -.47f, .36f, .94f, .6f, .76f, .77f, .93f, .93f, 0f)
            RioTrick.MUSIC -> curve(t, 0f, 0f, .22f, -.8f, .48f, .58f, .73f, -.63f, .94f, 0f)
            RioTrick.SPLAT ->
                curve(t, 0f, 0f, .23f, -.99f, .39f, .43f, .6f, -.77f, .8f, -.85f, .94f, 0f)
            RioTrick.SPEED ->
                curve(t, 0f, 0f, .14f, -.69f, .32f, -1f, .59f, -.91f, .76f, -.8f, .94f, 0f)
            RioTrick.BUMP ->
                curve(
                    t,
                    0f,
                    0f,
                    .12f,
                    -.78f,
                    .34f,
                    .62f,
                    .48f,
                    .99f,
                    .59f,
                    .88f,
                    .83f,
                    -.72f,
                    .95f,
                    0f,
                )
            RioTrick.NAP -> curve(t, 0f, 0f, .26f, -.72f, .54f, -.87f, .76f, -.58f, .95f, 0f)
            RioTrick.WIN ->
                curve(t, 0f, 0f, .16f, -.64f, .35f, .61f, .55f, .96f, .77f, -.72f, .94f, 0f)
            null -> 0f
        }

    fun elevation(t: Float): Float =
        when (action) {
            RioTrick.JUMP ->
                curve(
                    t,
                    0f,
                    0f,
                    .11f,
                    .83f,
                    .255f,
                    -.65f,
                    .46f,
                    .91f,
                    .57f,
                    .77f,
                    .67f,
                    .39f,
                    .79f,
                    -.16f,
                    .94f,
                    0f,
                )
            RioTrick.TAG ->
                curve(t, 0f, 0f, .14f, .47f, .32f, -.67f, .56f, .61f, .76f, -.39f, .93f, 0f)
            RioTrick.MUSIC -> curve(t, 0f, 0f, .2f, .5f, .46f, -.49f, .76f, .33f, .93f, 0f)
            RioTrick.SPLAT ->
                curve(t, 0f, 0f, .12f, .65f, .28f, -.06f, .39f, -.84f, .61f, .68f, .93f, 0f)
            RioTrick.SPEED ->
                curve(t, 0f, 0f, .18f, .78f, .34f, -.2f, .56f, .38f, .8f, .0f, .93f, 0f)
            RioTrick.BUMP ->
                curve(t, 0f, 0f, .15f, .81f, .31f, .97f, .5f, .58f, .72f, .98f, .94f, 0f)
            RioTrick.NAP -> curve(t, 0f, 0f, .23f, .47f, .47f, 1f, .7f, .84f, .81f, -.43f, .94f, 0f)
            RioTrick.WIN ->
                curve(t, 0f, 0f, .12f, .64f, .37f, -1f, .56f, -.8f, .78f, .37f, .94f, 0f)
            null -> 0f
        }

    val look = target(u)
    val gaze = elevation(u)
    val yaw = target(u - .041f)
    val pitch = elevation(u - .048f)
    val follow = target(u - .068f)
    val lag = target(u - .088f) - yaw
}

// Project the face, hair and ear cups at different depths around the neck.
class RioPortrait {
    val texture = ImageBitmap(800, 610)
    private val surface = Canvas(texture)
    private val painter = CanvasDrawScope()
    private val cols = 32
    private val rows = 26
    private val uv =
        List((cols + 1) * (rows + 1)) {
            Offset((it % (cols + 1)) * 800f / cols, (it / (cols + 1)) * 610f / rows)
        }
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    private val xy = FloatArray(uv.size * 2)

    internal fun render(scope: DrawScope, a: RioArt, m: RioRun) {
        painter.draw(scope, scope.layoutDirection, surface, Size(800f, 610f)) {
            drawRect(Color.Transparent, blendMode = BlendMode.Clear)
            layer(a, a.head)
            expressions(m)
            glow(690f, 474f, 83f, cyan.copy(alpha = .1f + .2f * m.beat))
        }
        uv.forEachIndexed { i, v ->
            val projected = m.projectHead(v)
            xy[2 * i] = projected.x
            xy[2 * i + 1] = projected.y
        }
        scope.drawContext.canvas.nativeCanvas.drawBitmapMesh(
            texture.asAndroidBitmap(),
            cols,
            rows,
            xy,
            0,
            null,
            0,
            paint,
        )
    }
}

private val eyeL = p("M385 446Q415 436 456 462Q479 505 414 499Q379 491 385 446Z")
private val eyeR = p("M539 463Q573 434 615 441Q614 504 554 497Q526 494 539 463Z")

private fun DrawScope.track(m: RioRun, mask: Path, x: Float) {
    val dx = m.act.look
    val dy = m.act.gaze
    val f = (abs(dx) + abs(dy)).up(0f, .28f)
    if (f == 0f) return
    clipPath(mask) {
        drawPath(
            mask,
            Brush.verticalGradient(listOf(Color(0xff785784), Color(0xffede0fa), white), 435f, 485f),
            alpha = f,
        )
        val at = Offset(x + dx * (if ((x - 500) * dx < 0) 14f else 24f), 469 + dy * 12f)
        drawOval(
            Brush.verticalGradient(listOf(ink, Color(0xff0065c4), cyan), at.y - 24, at.y + 27),
            at - Offset(24f, 29f),
            Size(48f, 58f),
            alpha = f,
        )
        drawOval(ink.copy(alpha = f), at - Offset(24f, 29f), Size(48f, 58f), style = Stroke(2f))
        drawOval(Color(0xff06112b).copy(alpha = f), at - Offset(10f, 15f), Size(20f, 28f))
        drawCircle(white.copy(alpha = f), 5f, at + Offset(-5f, -10f))
        drawCircle(white.copy(alpha = .8f * f), 3f, at + Offset(6f, 17f))
    }
}

internal class RioRun(val t: Float, val a: RioTrick?, val u: Float, val mood: RioMood) {
    fun pulse(
        id: RioTrick,
        start: Float = 0.08f,
        peak: Float = 0.33f,
        hold: Float = 0.67f,
        end: Float = 0.95f,
    ) = if (a == id) u.up(start, peak) * (1 - u.up(hold, end)) else 0f

    val act = RioActing(a, u)
    val sway = sin(t * tau / 3)
    val breath = sin(t * tau)
    // The launch compresses first. Wheels separate at 0.185 and touch down
    // at 0.575. The upper body continues downward after the skates settle.
    val jumping = a == RioTrick.JUMP
    val flight = ((u - 0.185f) / 0.39f).coerceIn(0f, 1f)
    val leap = if (jumping) 4 * flight * (1 - flight) else 0f
    val tuck = pulse(RioTrick.JUMP, 0.185f, 0.345f, 0.39f, 0.575f)
    val load = pulse(RioTrick.JUMP, 0f, 0.135f, 0.135f, 0.205f)
    val land = pulse(RioTrick.JUMP, 0.55f, 0.642f, 0.642f, 0.815f)
    val glide = pulse(RioTrick.JUMP, 0.23f, 0.61f, 0.66f, 1f)
    val beat = pulse(RioTrick.MUSIC)
    val nod = beat * sin(u * 6 * tau)
    val spray = pulse(RioTrick.SPLAT, 0.14f, 0.25f, 0.34f, 0.54f)
    val shock = if (mood == RioMood.OOPS) 1f else pulse(RioTrick.SPLAT, 0.28f, 0.36f, 0.72f, 0.91f)
    val tag = pulse(RioTrick.TAG, 0.14f, 0.41f, 0.54f, 0.88f)
    val rush = if (mood == RioMood.FEVER) 1f else pulse(RioTrick.SPEED)
    val bump = pulse(RioTrick.BUMP, 0.04f, 0.46f, 0.56f, 0.97f)
    val rest = if (mood == RioMood.SLEEP) 1f else pulse(RioTrick.NAP)
    val win = if (mood == RioMood.VICTORY) 1f else pulse(RioTrick.WIN)
    val spin = if (a == RioTrick.WIN) u.up(0.23f, 0.76f) else 0f
    val focus = mood == RioMood.FOCUS
    val travel =
        when {
            a == null -> 0f
            jumping -> u.up(0.055f, 0.42f) * (1 - u.up(0.74f, 1f))
            else -> u.up(0f, 0.25f) * (1 - u.up(0.7f, 1f))
        }
    val drive = max(max(rush, win), travel)
    val turn = sin(spin * tau)
    val push = if (a == null || jumping) 0f else u.up(0f, 0.145f) * (1 - u.up(0.145f, 0.34f))
    val rebound = if (a == null || jumping) 0f else u.up(0.66f, 0.81f) * (1 - u.up(0.81f, 1f))
    val crouch = 0.55f * push + 0.45f * rebound + load + land
    val lift = 164 * leap + win * (36 + 34 * cos(spin * tau * 2))
    val swing = beat * sin(3 * tau * u)
    val recoil = pulse(RioTrick.SPLAT, .255f, .37f, .39f, .58f)
    val carve = pulse(RioTrick.JUMP, .33f, .56f, .61f, .86f)
    val lean =
        6 * act.follow + 7 * swing - 8 * carve + 7 * recoil - 6 * load + 0.85f * sway -
            4 * travel -
            7 * rush + 8 * shock + 4 * nod + 5 * bump + 5 * rest - 5 * tag +
            10 * turn +
            4 * push +
            5 * load - 6 * tuck + 6 * glide
    val shift =
        39 * swing +
            24 * tag +
            35 * recoil +
            if (jumping) -90 * u.up(0f, 0.21f) + 205 * u.up(0.15f, 0.60f) - 115 * u.up(0.59f, 1f)
            else 26 * travel - 57 * rush + 48 * bump - 33 * tag + 66 * turn
    val bend =
        42 * land + 28 * load + 33 * rush + 24 * rest - 18 * recoil +
            59 * crouch +
            9 * travel +
            34 * rush +
            19 * rest +
            13 * nod +
            13 * beat +
            12 * tuck
    val roll =
        -12 * act.follow + 10 * carve + 9 * swing + 3 * travel + 12 * tag - 12 * tuck - 8 * rush +
            6 * beat +
            4 * nod +
            8 * turn +
            5 * land
    val headTilt =
        6 * act.yaw - .55f * lean + 7 * act.lag + 4 * land + 1.6f * sway - 5 * rush +
            5 * shock +
            6 * nod - 6 * bump + 10 * rest - 5 * leap - 4 * land
    val open = max(pulse(RioTrick.JUMP, 0.08f, 0.285f, 0.63f, 0.92f), max(win, rush))
    val reach =
        31 * tag +
            14 * swing +
            17 * recoil +
            18 * win +
            67 * bump +
            41 * open +
            12 * travel +
            16 * tuck - 10 * land + 9 * beat
    val rail = if (jumping) u.up(0.19f, 0.475f) * (1 - u.up(0.8f, 1f)) else drive

    // Shared world-space rail geometry for both paint strokes and boot contact.
    fun height(x: Float, side: Int): Float {
        val d = (x - 400f) / 800f
        val y = if (side < 0) 1516f - 47 * d - 53 * d * d else 1462f - 46 * d - 103 * d * d
        return 1527f + rail * (y - 1527f)
    }

    fun tangent(x: Float, side: Int) =
        atan2(height(x + 2, side) - height(x - 2, side), 4f) * 360 / tau
}

private fun DrawScope.lid(mask: Path, x: Float, y: Float, r: Float, f: Float, angle: Float) {
    if (f <= 0.001f) return
    val c = Color(0xfff18a49)
    clipPath(mask) {
        joint(x, y, angle) {
            val h = y - 82 + 149 * f
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xffba4527), c, Color(0xffffa660)),
                    y - 71,
                    y + 47,
                ),
                Offset(x - 112, y - 119),
                Size(225f, h - y + 120),
            )
            val lash =
                Path().apply {
                    moveTo(x - r, h - 19)
                    quadraticTo(x, h + 24, x + r, h - 19)
                }
            drawPath(lash, ink, style = Stroke(10f))
        }
    }
    if (f > 0.87f)
        joint(x, y, angle) {
            val line =
                Path().apply {
                    moveTo(x - r + 8, y - 5)
                    quadraticTo(x, y + 42, x + r - 9, y - 8)
                }
            drawPath(line, ink.copy(alpha = f), style = Stroke(10f, cap = StrokeCap.Round))
        }
}

private val sleepMark = p("M-21 -24H21L-21 24H21")

private fun DrawScope.buddy(a: RioArt, m: RioRun) {
    val f = m.bump
    val x = 34 + 19 * m.sway + 977 * f + 60 * m.spray - 83 * m.rush - 45 * m.tag + 22 * m.rest
    val y =
        962 + 39 * m.breath - 460 * m.spray - 71 * f - 230 * sin(3.14159f * f) - 100 * m.nod +
            260 * m.rush +
            70 * m.rest - 170 * m.leap
    translate(x, y) {
        joint(0f, 0f, 10 * m.sway + 44 * m.spray + 23 * m.nod + 360 * m.spin - 22 * f) {
            glow(43f, 133f, 92f, cyan.copy(alpha = 0.4f))
            translate(-170f, -776f) { piece(a, a.cap) }
        }
    }
    if (m.spray > 0)
        for (i in 0..29) {
            val k = (m.u * 8 + i * 0.412f) % 1
            drawCircle(
                flame.copy(alpha = m.spray),
                5 + i % 10f,
                Offset(x + 46 + 295 * k, y - 34 + 40 * sin(11f * i) * k),
            )
        }
    if (f > 0.94f) spark(899f, 875f, 68 * (f - 0.94f) / 0.06f, gold)
}

private fun DrawScope.street(m: RioRun) {
    if (m.rail > 0f)
        for (side in intArrayOf(1, -1)) {
            val c = if (side < 0) flame else cyan
            val y0 = m.height(-165f, side)
            val y1 = m.height(1189f, side)
            val line =
                Path().apply {
                    moveTo(-165f, y0 + 14)
                    quadraticTo(512f, 2 * m.height(512f, side) - (y0 + y1) / 2 + 14, 1189f, y1 + 14)
                }
            val brush =
                Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        c,
                        c,
                        if (side < 0) gold else white,
                        c,
                        Color.Transparent,
                    ),
                    -165f,
                    1189f,
                )
            drawPath(line, brush, alpha = m.rail * 0.14f, style = Stroke(60f))
            drawPath(line, brush, alpha = m.rail, style = Stroke(29f))
            translate(0f, -10f) { drawPath(line, brush, alpha = m.rail, style = Stroke(6f)) }
            for (i in 0..13) {
                val f = (m.t * 2 / 3 + 0.618034f * i + 0.26f * side + 1) % 1
                val x = 1179 - 1314 * f
                val y = m.height(x, side) + 16
                drawLine(
                    white.copy(alpha = m.rail * sin(3.14159f * f)),
                    Offset(x, y),
                    Offset(x + 48, m.height(x + 48, side) + 16),
                    4f,
                    StrokeCap.Round,
                )
                drawCircle(
                    c,
                    m.rail * (4 + i % 5) * sin(3.14159f * f),
                    Offset(x, y + 28 + 13 * sin(3f * i)),
                )
            }
        }
    if (m.rush > 0)
        for (i in 0..24) {
            val f = (m.t * 2 + i * 0.38196f) % 1
            val x = -190 + 1060 * f
            val y = 270 + i * 46f
            drawLine(
                (if (i % 3 == 0) flame else cyan).copy(alpha = m.rush * sin(3.14159f * f)),
                Offset(x, y),
                Offset(x + 352, y - 78),
                6f,
            )
        }
    if (m.tag > 0) {
        clipRect(-100f, 0f, 1250f, 310 + 730 * m.tag) {
            drawPath(tagShape, ink, style = Stroke(63f))
            drawPath(tagShape, flame, style = Stroke(37f))
            drawPath(tagShape, gold)
        }
    }
    if (m.beat > 0)
        for (i in 0..3) {
            val f = (m.u * 3 + i / 4f) % 1
            drawCircle(
                (if (i % 2 == 0) cyan else flame).copy(alpha = (1 - f) * m.beat),
                315 + 341 * f,
                Offset(502f, 497f),
                style = Stroke(14f),
            )
        }
}

private val standingLeft = p("M364 433Q413 424 462 459Q484 514 406 502Q373 493 364 433Z")
private val standingRight = p("M532 471Q559 425 634 426Q624 511 546 499Q529 495 532 471Z")

private val lips = p("M445 527Q516 534 559 519Q577 536 545 557Q482 579 445 527Z")

private fun DrawScope.expressions(m: RioRun) {
    val blink = 1f - abs(m.t % 3f - 2.28f).up(0.02f, 0.115f)
    track(m, eyeL, 435f)
    track(m, eyeR, 565f)
    val shut = max(blink, max(m.rest, m.beat * (1f - sin(m.u * tau * 3).up(.18f, .91f))))
    lid(
        standingLeft,
        418f,
        466f,
        53f,
        max(shut, max(m.shock, m.pulse(RioTrick.JUMP, .24f, .29f, .32f, .38f))),
        13f,
    )
    lid(
        standingRight,
        582f,
        466f,
        52f,
        max(shut, m.pulse(RioTrick.WIN, .48f, .54f, .65f, .74f)),
        -13f,
    )
    val f = max(m.rest, m.shock)
    if (f > 0f) {
        drawPath(
            lips,
            Brush.verticalGradient(listOf(Color(0xffffa05c), Color(0xffee803f)), 520f, 570f),
            alpha = f,
        )
        drawOval(
            ink.copy(alpha = f),
            Offset(490f, 531f),
            Size(25f + 13 * m.shock, 26f + 14 * m.shock),
        )
    }
    if (m.shock > 0f)
        translate(42f, -104f) {
            scale(m.shock, Offset(369f, 550f)) {
                drawPath(paint, Brush.verticalGradient(listOf(gold, flame), 474f, 630f))
                drawCircle(white, 10f, Offset(349f, 537f))
                drawCircle(flame, 14f, Offset(302f, 476f))
                drawCircle(flame, 9f, Offset(373f, 625 + 39 * m.shock))
            }
        }
    if (m.focus || m.rush > 0f)
        drawLine(
            cyan.copy(alpha = if (m.focus) 0.72f else m.rush),
            Offset(544f, 469f),
            Offset(781f, 443f),
            5f,
        )
    if (m.rest > 0f)
        for (i in 0..2) {
            val q = (m.t / 1.5f + i / 3f) % 1f
            translate(244 - 151 * q, 352 - 255 * q) {
                scale(sin(q * 3.14159f) * m.rest, Offset.Zero) {
                    drawPath(sleepMark, white, style = Stroke(12f, cap = StrokeCap.Round))
                }
            }
        }
}

private fun dyeFilter(r: Float, g: Float, b: Float) =
    ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                1f,
                -r,
                r,
                0f,
                0f,
                0f,
                1 - g,
                g,
                0f,
                0f,
                0f,
                -b,
                1 + b,
                0f,
                0f,
                0f,
                0f,
                0f,
                1f,
                0f,
            )
        )
    )

private fun DrawScope.layer(a: RioArt, path: Path) {
    val dye = if (path === a.torso || path === a.sleeve) a.dye else null
    clipPath(path) { drawImage(a.standing, colorFilter = dye) }
}

private fun offsetAt(x: Float, y: Float, deg: Float): Offset {
    val rad = deg * tau / 360f
    return Offset(x * cos(rad) - y * sin(rad), x * sin(rad) + y * cos(rad))
}

// Hip, knee and skate. The hem covers the hip joint. The boot pivots
// independently of the thigh so wheels settle flat on the ground.
private fun DrawScope.leg(a: RioArt, m: RioRun, side: Int) {
    val left = side < 0
    val hip = Offset(if (left) 401f else 568f, 994f)
    val knee = Offset(if (left) 365f else 603f, 1243f)
    val ankle = Offset(if (left) 360f else 613f, 1318f)
    val spread = 8 * m.travel + 9 * m.crouch + 7 * m.tuck + 10 * m.rush + 5 * m.beat + 7 * m.win
    val angle =
        -5 * m.swing - 4 * m.carve + 5 * m.bump - 4 * m.tag - side * spread +
            4 * m.turn +
            3 * m.nod +
            4 * m.rush * m.breath
    val d = knee - hip
    val dest = hip + offsetAt(d.x, d.y, angle)
    val dx = dest.x - knee.x
    val wheelX = if (left) 331f else 639f
    val x = wheelX + dx + m.shift
    val kick =
        m.tangent(x, side) - side * 8.4f * m.rail +
            (if (left) 14 * m.tuck + 7 * m.win else -18 * m.tuck - 19 * m.rush - 16 * m.win)
    val contact = offsetAt(wheelX - ankle.x, 1517f - ankle.y, kick)
    val target = m.height(x, side)
    val dy =
        target -
            ankle.y -
            contact.y -
            10 * (1 - m.rail) -
            (if (left) 13 * m.tuck else 41 * m.tuck + 55 * m.rush)
    if (m.rail > 0f) {
        val hit = m.pulse(RioTrick.JUMP, 0.57f, 0.599f, 0.608f, 0.70f)
        val bright = (1 - m.leap) * (1 - (if (left) 0f else m.rush)) * m.rail
        val y = target + m.lift
        glow(x - m.shift, y, 115f, (if (left) flame else cyan).copy(alpha = 0.36f * bright))
        if (hit > 0f)
            for (i in 0..8) {
                val f = (m.u - 0.57f) / 0.13f
                val pos =
                    Offset(
                        x - m.shift + ((i % 2) * 2 - 1) * (57 + f * (100 + i * 11)),
                        y - f * (1 - f) * (183 + i * 37),
                    )
                drawLine(
                    if (i % 3 == 0) white else gold,
                    pos,
                    pos + Offset(if (i % 2 == 0) -27f else 27f, -14f),
                    7 * hit,
                    StrokeCap.Round,
                )
            }
    }
    val h = hip + Offset(0f, m.bend)
    val k = knee + Offset(dx, dy)
    drawLine(Color(0xff141331), h, k, 121f, StrokeCap.Round)
    drawCircle(Color(0xff1d1c43), 54f, k - Offset(0f, 60f))
    translate(0f, m.bend) {
        joint(hip.x, hip.y, angle) { layer(a, if (left) a.thighL else a.thighR) }
    }
    translate(dx, dy) {
        joint(ankle.x, ankle.y, kick) {
            layer(a, if (left) a.bootL else a.bootR)
            if (m.drive > 0f) {
                for (j in -1..1) {
                    val center = Offset((if (left) 331f else 639f) + j * 72f, 1482f + j * side * 9)
                    drawArc(
                        white.copy(alpha = m.drive),
                        m.t * 720 + j * 25f + m.u * 720,
                        66f,
                        false,
                        center - Offset(24f, 24f),
                        Size(48f, 48f),
                        style = Stroke(5f),
                    )
                }
            }
        }
    }
}

// The hand rests against the hoodie. Finger joints fan out for balance.
private val glove = p("M-39 -25Q-4 -43 39 -26L53 20Q57 44 38 68L-39 69Q-56 42 -52 11Z")
private val cuff = p("M-42 -32Q0 -49 43 -30L45 -3Q3 -19 -47 -3Z")
private val thumb = p("M-33 -4Q-54 -3 -79 30C-97 51 -76 67 -59 52L-33 35Z")
private val pad = p("M-40 4Q-13 -10 32 1L41 39Q10 61 -40 40Z")

private fun DrawScope.freeHand(m: RioRun) {
    val out = m.reach.up(0f, 25f)
    val fingers = m.open * (1 - m.bump)
    val skin = Color(0xfff28a41)
    val shade = Color(0xff95341a)
    val edge = Color(0xff100e23)
    translate(626f - 13 * out, 905f + 5 * out) {
        joint(0f, 0f, 27f - 20 * out + 10 * m.land - 9 * m.tuck) {
            drawPath(thumb, Brush.verticalGradient(listOf(skin, shade), 5f, 59f))
            drawPath(thumb, edge, style = Stroke(5f))
            drawLine(Color(0xffffc381), Offset(-58f, 16f), Offset(-77f, 36f), 6f, StrokeCap.Round)
            for (i in 0..3) {
                val x = -35 + i * 23f
                val len = (if (i == 1) 47f else if (i == 3) 23f else 37f)
                val base = Offset(x, 49f)
                val spread = (1.5f - i) * 15f * fingers
                val length = 26 + fingers * len
                val mid = base + offsetAt(0f, length * .61f, spread)
                val tip = mid + offsetAt(0f, length * .39f, spread - 14f + 6f * m.tuck)
                val tone = Brush.linearGradient(listOf(shade, skin, Color(0xffffb362)), base, tip)
                drawLine(edge, base, mid, 32f, StrokeCap.Round)
                drawLine(edge, mid, tip, 30f, StrokeCap.Round)
                drawLine(tone, base, mid, 26f, StrokeCap.Round)
                drawLine(tone, mid, tip, 24f, StrokeCap.Round)
                drawLine(
                    Color(0xffffd294),
                    tip - Offset(3f, 4f),
                    tip + Offset(2f, 0f),
                    4f,
                    StrokeCap.Round,
                )
                drawLine(shade.copy(alpha = 0.6f), mid - Offset(4f, 0f), mid + Offset(5f, 0f), 2f)
            }
            drawPath(
                glove,
                Brush.linearGradient(
                    listOf(Color(0xff545278), edge),
                    Offset(-33f, 0f),
                    Offset(30f, 58f),
                ),
            )
            drawPath(glove, edge, style = Stroke(5f))
            drawPath(
                pad,
                Brush.verticalGradient(listOf(Color(0xff3b385a), Color(0xff17132a)), 0f, 39f),
            )
            drawPath(cuff, Brush.verticalGradient(listOf(Color(0xff262145), edge), -36f, 0f))
            drawPath(cuff, edge, style = Stroke(4f))
            drawLine(Color(0xff8381ac), Offset(-33f, -29f), Offset(12f, -34f), 3f)
            spark(0f, 19f, 19f, flame, true)
        }
    }
}

// Use the same projection for the jaw anchor and the portrait vertices.
private fun RioRun.projectHead(v: Offset): Offset {
    val yaw = act.yaw
    val pitch = act.pitch + .28f * nod + .22f * land
    val x = v.x - 500f
    val y = v.y - 424f
    val hair = 1 - v.y.up(145f, 395f)
    val face = (1 - hair) * (1 - v.y.up(525f, 665f))
    val depth = 1f - (x * x / 62500f).coerceAtMost(1f)
    val dx = yaw * (depth * (68f * face + 36f * hair) - .072f * x * yaw) + hair * 27 * act.lag
    val dy =
        pitch * (depth * (42f * face + 26f * hair) - .07f * y * pitch) +
            hair * (12 * land - 8 * tuck + 6 * nod)
    return Offset(v.x + dx, v.y + dy)
}

private fun DrawScope.rider(a: RioArt, m: RioRun) {
    drawOval(Color(0xff17152b), Offset(335f, 927 + m.bend), Size(298f, 143f))
    leg(a, m, 1)
    leg(a, m, -1)
    translate(0f, m.bend + 3.5f * (1 - m.breath)) {
        val twist = m.act.follow
        val height =
            1f - .082f * m.rush - .048f * m.land - .04f * m.load - .05f * m.rest + .028f * m.tuck
        scale(1 - .092f * abs(twist), height, Offset(494f, 998f)) {
            joint(494f, 998f, m.lean) {
                // Rotate the complete rigid roller about the shoulder and connect its grip to the
                // elbow.
                val shoulder = Offset(504f, 578f)
                val wrist = shoulder + offsetAt(-274f, 125f, m.roll)
                val elbow = Offset(244f, 756f)
                drawLine(ink, elbow, wrist, 81f, StrokeCap.Round)
                drawLine(
                    Brush.linearGradient(
                        listOf(Color(0xff963919), Color(0xffffac5e), Color(0xffd66928)),
                        wrist,
                        elbow,
                    ),
                    elbow,
                    wrist,
                    75f,
                    StrokeCap.Round,
                )
                joint(shoulder.x, shoulder.y, m.roll) {
                    drawLine(ink, Offset(246f, 653f), Offset(774f, 540f), 44f, StrokeCap.Round)
                    drawLine(
                        Color(0xff746b83),
                        Offset(246f, 650f),
                        Offset(774f, 537f),
                        29f,
                        StrokeCap.Round,
                    )
                    drawLine(white, Offset(246f, 642f), Offset(774f, 529f), 4f)
                    layer(a, a.roller)
                    layer(a, a.grip)
                }
                // Extend the sleeve from its shoulder socket, with the jacket behind it.
                drawPath(a.pocket, Brush.horizontalGradient(listOf(coat, ink), 580f, 650f))
                drawCircle(coat, 52f, Offset(621f, 736f))
                clipPath(a.sleeve, ClipOp.Difference) { layer(a, a.torso) }
                joint(634f, 709f, -m.reach) {
                    layer(a, a.sleeve)
                    freeHand(m)
                }
                drawCircle(Color(0xffa84b26), 42f, Offset(505f, 578f))
                // Keep the chin over the collar even as the mesh turns and pitches.
                val chin = Offset(504f, 595f)
                val delta = chin - m.projectHead(chin)
                val yaw = m.act.yaw
                val nod = 4 * m.act.pitch + 2 * m.nod + 3 * m.land
                translate(14 * yaw + 3 * m.act.lag, nod + 5 * yaw * yaw) {
                    scale(1 / (1 - .092f * abs(twist)), 1 / height, chin) {
                        joint(chin.x, chin.y, m.headTilt) {
                            translate(delta.x, delta.y) {
                                if (m.a == null) {
                                    layer(a, a.head)
                                    expressions(m)
                                    glow(690f, 474f, 83f, cyan.copy(alpha = .10f))
                                } else a.portrait.render(this, a, m)
                                rioHat(a.hat, m)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun DrawScope.drawRio(
    a: RioArt,
    seconds: Float,
    action: RioTrick? = null,
    progress: Float = 0f,
    mood: RioMood = RioMood.IDLE,
) {
    val m = RioRun(seconds, action, progress.coerceIn(0f, 1f), mood)
    val unit = min(size.width / 1550f, size.height / 1890f)
    if (unit <= 0f) return
    translate(center.x, center.y) {
        scale(unit, Offset.Zero) {
            translate(-512f, -730f) {
                street(m)
                rioEffects(a.effect, m)
                drawOval(
                    ink.copy(alpha = 0.43f - 0.3f * m.leap),
                    Offset(95f + m.shift, 1488f),
                    Size(790f, 66f),
                )
                translate(m.shift, -m.lift) { rider(a, m) }
                buddy(a, m)
                if (m.win > 0f)
                    for (i in 0..48) {
                        val f = (m.t / 1.5f + i * 0.38197f) % 1
                        spark(
                            505 + 633 * sin(83f * i),
                            -95 + 1674 * f,
                            (17 + i % 20) * m.win * sin(f * 3.14159f),
                            if (i % 2 == 1) flame else cyan,
                            i % 3 == 0,
                            f * 360,
                        )
                    }
            }
        }
    }
}

private val wing = p("M0 0L-107 -104L-75 -32L-128 -45L-36 48L-49 14Z")
private val crown = p("M-88 0L-112 -81L-50 -44L0 -112L50 -44L112 -81L88 0Z")
private val goldLight = Color(0xFFFFF3B0)

private fun DrawScope.rioHat(hat: String, m: RioRun) {
    when (hat) {
        "hat_rio_bolt" ->
            for (side in -1..1 step 2) {
                translate(500f + side * 204f, 452f) {
                    scale(-side.toFloat(), 1f, Offset.Zero) {
                        drawPath(wing, ink, style = Stroke(16f, join = StrokeJoin.Round))
                        drawPath(
                            wing,
                            Brush.verticalGradient(listOf(goldLight, gold, flame), -106f, 47f),
                        )
                        drawCircle(ink, 34f, Offset.Zero)
                        drawCircle(flame, 26f, Offset.Zero)
                        spark(0f, 0f, 17f, white, true)
                    }
                }
            }
        "hat_rio_crown" ->
            translate(513f + 30 * m.act.yaw, 83f + 9 * m.breath + 56 * m.leap) {
                joint(0f, 0f, 9f + 3 * m.sway) {
                    drawPath(crown, ink.copy(alpha = .83f))
                    drawPath(
                        crown,
                        cyan.copy(alpha = .23f),
                        style = Stroke(32f, join = StrokeJoin.Round),
                    )
                    drawPath(crown, cyan, style = Stroke(13f, join = StrokeJoin.Round))
                    drawPath(crown, white, style = Stroke(4f, join = StrokeJoin.Round))
                    spark(0f, -44f, 31f, flame, true)
                    drawCircle(gold, 13f, Offset(0f, -112f))
                }
            }
    }
}

private fun DrawScope.rioEffects(effect: String, m: RioRun) {
    when (effect) {
        "fx_rio_equalizer" ->
            for (side in -1..1 step 2) for (i in 0..6) {
                val x = 510f + side * (361f + 41 * i)
                val y = 1220f - 42 * i
                val amplitude = 136f + 103f * sin(m.t * tau * 2 + i * .79f)
                val shade = if (i % 3 == 1) flame else cyan
                drawLine(
                    shade.copy(alpha = .43f),
                    Offset(x, y),
                    Offset(x, y - amplitude),
                    22f,
                    StrokeCap.Round,
                )
                drawCircle(shade, 10f, Offset(x, y - amplitude - 26f))
            }
        "fx_rio_comets" ->
            for (i in 0..19) {
                val f = (m.t / 1.5f + i * .35f) % 1f
                val side = if (i % 2 == 0) 1 else -1
                val x = 490f + m.shift + side * (177 + f * 375)
                val y = 1482f - m.lift - f * (196 + 44 * (i % 7))
                val a = sin(f * tau / 2).coerceIn(0f, 1f)
                drawLine(
                    flame.copy(alpha = .7f * a),
                    Offset(x, y),
                    Offset(x - side * 58, y + 36),
                    9f,
                    StrokeCap.Round,
                )
                spark(x, y, 24 * a, if (i % 3 == 0) cyan else gold, i % 4 == 0)
            }
    }
}
