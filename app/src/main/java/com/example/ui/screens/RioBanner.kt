package com.example.ui.screens

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal fun DrawScope.boardwalk(day: Boolean) {
    val aqua = if(day) Color(0xff008da5) else Color(0xff0afaff)
    val ink = if(day) Color(0xff285570) else Color(0xff100f37)
    val pop = if(day) Color(0xfff44835) else Color(0xffff3980)
    glow(276f,68f,119f,pop)
    val sun = Offset(280f,67f)
    drawCircle(Brush.verticalGradient(listOf(Color(0xfffff3a4),Color(0xffff5282)),8f,129f),58f,sun)
    for(i in 0..6) {
        val y = 56f+i*8
        val half = sqrt(58f*58f-(y-67f)*(y-67f))
        drawLine(artSky(day),Offset(280f-half,y),Offset(280f+half,y),1f+i*.7f)
    }
    for (i in 0..15) {
        val x=135f+i*15f
        val y=if(day) 96f+(i*17%21) else 40f+(i*27%63)
        drawRect(ink,Offset(x,y),Size(16f,145f-y))
        if (i%3==0) drawLine(ink,Offset(x+8f,y-16f),Offset(x+8f,y),2f)
        for(j in 0..7) if((j+i)%3!=0) {
            drawRect(if(i%3==0) pop else aqua,Offset(x+2f,y+4f+j*6f),Size(3f,2f))
            drawRect(Color(0xffffbf69),Offset(x+9f,y+4f+j*6f),Size(3f,2f))
        }
    }
    if(day) {
        drawRect(Color(0xff62e0e2),Offset(120f,117f),Size(250f,62f))
        for (x in listOf(181f,343f)) {
            val p=Offset(x,47f)
            drawLine(ink,p,Offset(x-7f,133f),4f)
            repeat(7) { i -> rotate(50f*i,p) {
                val leaf=Path().apply {
                    moveTo(x,47f);quadraticTo(x+19f,28f,x+34f,48f);quadraticTo(x+20f,43f,x,47f)
                }
                drawPath(leaf,ink)
            } }
        }
    }
    for(i in 0..8) {
        val x=145f+27f*i
        drawLine(aqua.copy(alpha=.65f),Offset(264f,112f),Offset(x,182f),1.3f)
    }
    val wave=Path().apply {
        moveTo(77f,190f);cubicTo(200f,84f,252f,213f,387f,68f)
    }
    drawPath(wave,ink,style=Stroke(25f))
    drawPath(wave,pop,style=Stroke(16f))
    drawPath(wave,ink,style=Stroke(9f))
    drawPath(wave,aqua,style=Stroke(4f))
    repeat(28) { i ->
        drawCircle(if(i%2==0) aqua else pop, .65f+i%4,Offset(147f+(i*49%218),126f+(i*19%54)))
    }
    for (i in 0..3) {
        val x=167f+13f*i
        drawLine(aqua,Offset(x,38f),Offset(x+17f,16f),4f,StrokeCap.Round)
    }
}

private fun artSky(day: Boolean) = if (day) Color(0xffffa562) else Color(0xff992879)
