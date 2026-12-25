package com.example.ui.screens

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.example.data.model.GameCatalog
import kotlin.math.*

/** Fixed illustration coordinates. Only the portrait animates, so scenery need not run a frame clock. */
internal fun DrawScope.drawEdition(id: String, dawn: Boolean, art: BannerLook, poster: Boolean = false) {
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(listOf(art.base, art.sky), Offset(w*.28f, 0f), Offset(w, h)))
    withTransform({
        if (poster) {
            val zoom = maxOf(w / 188f, h / 180f)
            translate(w / 2 - 266f * zoom, h / 2 - 90f * zoom)
            scale(zoom, zoom, Offset.Zero)
        } else {
            if (art.portraitFirst) { translate(w, 0f); scale(-1f, 1f, Offset.Zero) }
            scale(w / 360f, h / 180f, Offset.Zero)
        }
    }) {
        drawRect(Brush.linearGradient(listOf(art.base, art.sky), Offset(90f, 24f), Offset(340f, 172f)),
            size = Size(360f, 180f))
        glow(266f, 85f, 120f, art.sky, .8f)
        when (id) {
            GameCatalog.FROST_QUEEN_MASCOT_ID -> glacier(dawn)
            GameCatalog.CINDERELLA_MASCOT_ID -> ballroom(dawn)
            GameCatalog.AURELIA_MASCOT_ID -> sundrop(dawn)
            GameCatalog.WUKONG_MASCOT_ID -> summit(dawn)
            GameCatalog.REI_MASCOT_ID -> eclipse(dawn)
            GameCatalog.VESPA_MASCOT_ID -> circuit(dawn)
            GameCatalog.RIO_MASCOT_ID -> boardwalk(dawn)
            GameCatalog.AKARI_MASCOT_ID -> shrine(dawn)
            else -> stars(50, Color.White)
        }
        // Keep the type area quiet without a hard boundary through the illustration.
        if (!poster) drawRect(Brush.horizontalGradient(0f to art.base, .28f to art.base.copy(alpha = .97f),
            .43f to art.base.copy(alpha = .85f), .61f to Color.Transparent, endX = 360f),
            size = Size(360f, 180f))
        if (id != GameCatalog.VESPA_MASCOT_ID) {
            for (i in 0..8) star(6f + (i*43 % 171), if (i%2 == 0) 7f+i else 172f-i,
                1f + i%3, art.accent.copy(alpha = .38f))
        }
    }
}

internal fun DrawScope.glow(x: Float, y: Float, r: Float, color: Color, opacity: Float = .65f) {
    val p = Offset(x,y)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = opacity), color.copy(alpha = 0f)),p,r),r,p)
}

internal fun DrawScope.star(x: Float, y: Float, r: Float, color: Color) {
    val s = Path().apply {
        moveTo(x,y-r)
        quadraticTo(x,y,x+r*.8f,y)
        quadraticTo(x,y,x,y+r)
        quadraticTo(x,y,x-r*.8f,y)
        quadraticTo(x,y,x,y-r)
    }
    drawPath(s,color)
}

internal fun DrawScope.stars(n: Int, color: Color) {
    repeat(n) { i ->
        val p = Offset(126f + (i*137 % 239), (i*71 % 181).toFloat())
        if (i%9 == 0) star(p.x,p.y,2.5f+i%4,color)
        else drawCircle(color.copy(alpha = .27f + .15f*(i%5)), .46f + .28f*(i%3), p)
    }
}

internal fun DrawScope.facet(color: Color, vararg points: Float) {
    val path = Path().apply {
        moveTo(points[0],points[1])
        for (i in 2 until points.size step 2) lineTo(points[i],points[i+1])
        close()
    }
    drawPath(path,color)
}

private fun DrawScope.glacier(day: Boolean) {
    val ice = if (day) Color(0xff08b5d7) else Color(0xff60ffdf)
    glow(255f,81f,117f,ice)
    for (i in 0..110) {
        val t = i / 110f
        val x = 112f + t*259f
        val y = 52f + 22f*sin(t*8.5f) + 10f*cos(t*15f)
        val end = Offset(x,y)
        val start = Offset(x+27f,y-68f-21f*sin(t*17f))
        val tint = lerp(ice,Color(0xffbc9dff),.5f+.5f*sin(t*10f))
        drawLine(Brush.linearGradient(listOf(Color.Transparent,tint.copy(alpha=.5f)),start,end),start,end,3.4f)
    }
    glow(314f,38f,46f,Color(0xffffefcc))
    drawCircle(Color(0xfffff8dd),18f,Offset(314f,38f))
    for (layer in 0..2) for (n in 0..5) {
        val x = 119f + 46f*n + 15f*layer
        val y = 61f + 31f*layer + 24f*sin(n*5.2f+layer)
        val base = if (day) Color(0xff538ed0) else Color(0xff17235e)
        val rock = lerp(base,Color(0xff06162f),.32f*layer)
        facet(rock,x-86f,184f,x,y,x+102f,184f)
        facet(lerp(rock,ice,.35f),x,y,x+102f,184f,x+39f,184f,x+14f,y+40f)
        facet(Color(0xffecffff),x,y,x-16f,y+23f,x-4f,y+16f,x+4f,y+21f,x+1f,y+8f,x+14f,y+17f)
    }
    for (i in 0..2) {
        val path = Path().apply { moveTo(88f,182f); cubicTo(210f,125f+i*6,314f,210f,382f,83f+i*10) }
        drawPath(path, if (i==1) Color.White else ice.copy(alpha=.56f),style=Stroke(if (i==1) 1.3f else 3f))
    }
    stars(67,Color.White)
}

private fun DrawScope.ballroom(day: Boolean) {
    val gold = if (day) Color(0xff8864be) else Color(0xffffe8a8)
    val center = Offset(269f,89f)
    glow(center.x,center.y,107f,Color(0xff97cfff))
    for (i in -2..2) {
        val x = 269f + 49f*i
        val window = Path().apply {
            moveTo(x-23f,168f); lineTo(x-23f,53f)
            quadraticTo(x-23f,31f,x,10f); quadraticTo(x+23f,31f,x+23f,53f)
            lineTo(x+23f,168f);close()
        }
        drawPath(window,Brush.verticalGradient(listOf(Color(0x99fcf5ff),Color(0x103273d0)),0f,149f))
        drawPath(window,gold.copy(alpha=.65f),style=Stroke(1.1f))
        drawLine(gold.copy(alpha=.6f),Offset(x,11f),Offset(x,164f),.8f)
        star(x,39f,9f,Color.White)
    }
    for (radius in listOf(78f,82f,96f)) drawCircle(gold,radius,center,style=Stroke(.8f))
    repeat(60) { i -> rotate(i*6f,center) {
        drawLine(gold,Offset(269f,10f),Offset(269f,if (i%5==0) 20f else 14f),if (i%5==0) 2f else .65f)
    } }
    for (i in 0..16) {
        val x = 132f+i*15f
        facet(if(i%2==0) Color(0xaffffbff) else Color(0x665d42c0),x,146f,x+15f,146f,x+12f+(x-269f)*.68f,181f,x+(x-269f)*.68f,181f)
    }
    for ((x,y) in listOf(179f to 34f,204f to 12f,337f to 48f,352f to 15f)) {
        drawLine(gold,Offset(x,0f),Offset(x,y),.85f)
        facet(Color.White,x,y,x-5f,y+8f,x,y+20f,x+5f,y+8f)
        facet(Color(0xffaf92ff),x,y,x,y+20f,x+5f,y+8f)
    }
    stars(38,Color.White)
}

private fun DrawScope.sundrop(day: Boolean) {
    val gold = Color(0xffffd365)
    val petal = if (day) Color(0xffed6533) else Color(0xffef476c)
    val sun = Offset(268f,86f)
    glow(268f,86f,124f,gold,1f)
    repeat(24) { n -> rotate(n*15f,sun) {
        val p = Path().apply {
            moveTo(268f,86f); quadraticTo(231f,41f,268f,if(n%2==0) -17f else 4f)
            quadraticTo(305f,41f,268f,86f)
        }
        drawPath(p,petal.copy(alpha=.19f))
        drawPath(p,Color(0xffffed9d),style=Stroke(1f))
        drawLine(gold,Offset(268f,16f),sun,1f)
        drawCircle(Color.White,1.6f,Offset(268f,9f))
    } }
    drawCircle(Color(0xffffeda3),58f,sun)
    drawCircle(Color.White,64f,sun,style=Stroke(1f))
    for (i in 0..13) {
        val x = 126f+i*19f
        val y = 173f+sin(i*1.4f)*13f
        rotate((i-7)*8f,Offset(x,y)) {
            repeat(5) { k -> rotate((k-2)*32f,Offset(x,y+8f)) {
                drawOval(lerp(petal,gold,k*.19f),Offset(x-6f,y-22f),Size(12f,34f))
            } }
        }
    }
    for ((x,y) in listOf(168f to 42f,334f to 32f,319f to 133f,193f to 122f)) {
        for (sign in listOf(-1,1)) rotate(42f*sign,Offset(x,y)) {
            drawOval(Color(0xfffff6c8),Offset(x-4f,y-15f),Size(8f,15f))
            drawOval(gold,Offset(x-4f,y),Size(8f,9f))
        }
    }
    stars(36,Color.White)
}

private fun DrawScope.summit(day: Boolean) {
    val ink = if(day) Color(0xff094641) else Color(0xff370f20)
    val sky = if(day) Color(0xff8be4cf) else Color(0xffff7036)
    val sun = Offset(277f,71f)
    glow(277f,71f,114f,sky,1f)
    drawCircle(Color(0xffffd576),60f,sun)
    drawArc(Color(0xffffebb4),-78f,293f,false,Offset(209f,3f),Size(136f,136f),style=Stroke(3f))
    repeat(3) { layer ->
        val edge = Path().apply {
            moveTo(110f,180f)
            for (i in 0..12) {
                val x = 110f+i*23f
                val y = 64f+layer*37f+sin(i*4.7f+layer)*23f
                lineTo(x-10f,y+30f);lineTo(x,y);lineTo(x+7f,y+6f);lineTo(x+12f,y+30f)
            }
            lineTo(400f,188f);close()
        }
        drawPath(edge,lerp(sky,ink,.5f+layer*.25f))
    }
    for ((x,y) in listOf(168f to 105f,338f to 83f)) {
        drawLine(ink,Offset(x,y-59f),Offset(x,y),2f)
        repeat(4) { i ->
            val top = y-49f+i*12f
            val r = 11f+i*3
            facet(ink,x-r,top+4f,x-r*.55f,top+5f,x,top-3f,x+r*.55f,top+5f,x+r,top+4f,x+r*.4f,top+10f,x-r*.4f,top+10f)
            drawRect(ink,Offset(x-r*.42f,top+8f),Size(r*.84f,9f))
            drawLine(Color(0xffffd276),Offset(x-r*.28f,top+11f),Offset(x+r*.28f,top+11f),2f)
        }
    }
    for (i in 0..8) {
        val x = 120f+i*31f
        val y = 164f + 14f*cos(i*1.6f)
        val gold = Color(0xffffce63)
        drawCircle(gold,19f,Offset(x,y))
        drawCircle(Color(0xfffff1c1),14f,Offset(x,y),style=Stroke(1.6f))
        drawArc(ink.copy(alpha=.4f),0f,265f,false,Offset(x-8f,y-8f),Size(16f,16f),style=Stroke(1.6f))
    }
}
