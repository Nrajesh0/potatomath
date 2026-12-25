package com.example.ui.screens

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal fun DrawScope.eclipse(day: Boolean) {
    val light = if(day) Color(0xff8135fc) else Color(0xff51ffec)
    val core = Offset(264f,87f)
    glow(core.x,core.y,124f,light)
    stars(118,Color.White)
    val spectrum = Brush.sweepGradient(listOf(light,Color.White,Color(0xffff7eee),light),core)
    for (i in 0..4) {
        drawCircle(spectrum,70f+i*2.3f,core,alpha=1f-i*.18f,style=Stroke(1.35f))
    }
    drawCircle(if(day) Color(0xff8c64dc) else Color(0xff070722),68f,core)
    glow(291f,40f,53f,Color(0xffff95da))
    rotate(-20f,core) {
        for (i in 0..4) {
            val rx = 107f+12f*i
            val ry = 17f+3.5f*i
            drawOval(spectrum,core-Offset(rx,ry),Size(2*rx,2*ry),alpha=1f-.17f*i,style=Stroke(if(i==0) 3f else .9f))
        }
        for (i in 0..12) {
            val t = i*1.39f
            drawCircle(if(i%2==0) light else Color.White,1.5f,core+Offset(120f*cos(t),21f*sin(t)))
        }
    }
    for ((x,y,r) in listOf(Triple(175f,46f,13f),Triple(318f,144f,8f),Triple(348f,27f,19f))) {
        val p = Offset(x,y)
        drawCircle(Brush.radialGradient(listOf(Color.White,light,Color(0xff401678)),p-Offset(r*.5f,r*.5f),r*1.5f),r,p)
        rotate(-31f,p) { drawOval(Color.White,p-Offset(r*1.55f,r*.24f),Size(r*3.1f,r*.48f),style=Stroke(1f)) }
    }
    star(224f,29f,11f,Color.White)
}
