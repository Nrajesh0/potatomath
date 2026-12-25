package com.example.ui.screens

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal fun DrawScope.circuit(day: Boolean) {
    val ink = if(day) Color(0xff006e6c) else Color(0xff210d34)
    val stripe = if(day) Color(0xfffaffad) else Color(0xffcaff36)
    val tail = if(day) Color(0xff00ba98) else Color(0xffff278c)
    for (i in 0..8) {
        val x = i*34f+84f
        facet(if (i%2==0) tail else ink,x,0f,x+19f,0f,x-105f,180f,x-132f,180f)
    }
    // Checked flag, with the checks sheared to match the leaning rider.
    for (i in 0..16) for (j in 0..3) {
        val x = 137f+15f*i-j*5f
        val y = 2f+15f*j+7f*sin(i*.51f)
        val dy = 7f*sin((i+1)*.51f)-7f*sin(i*.51f)
        facet((if ((i+j)%2==0) Color.White else ink).copy(alpha=.7f),
            x,y,x+15f,y+dy,x+10f,y+15f+dy,x-5f,y+15f)
    }
    glow(264f,84f,112f,tail,.9f)
    for (i in 0..23) {
        val start = Offset(110f+(i*37%152),33f+(i*31%143))
        drawLine(if(i%4==0) stripe else Color.White.copy(alpha=.5f),start,start+Offset(103f,-25f),if(i%3==0) 2.2f else .9f)
    }
    val track = Path().apply {
        moveTo(105f,200f); cubicTo(196f,101f,331f,221f,382f,51f)
    }
    drawPath(track,ink,style=Stroke(62f))
    drawPath(track,stripe,style=Stroke(49f))
    drawPath(track,ink,style=Stroke(42f))
    drawPath(track,Color.White,style=Stroke(2f,pathEffect=PathEffect.dashPathEffect(floatArrayOf(13f,8f))))
    for(i in 0..2) {
        val x=179f+i*12f
        facet(stripe,x,132f,x+6f,132f,x+14f,141f,x+6f,150f,x,150f,x+8f,141f)
    }
}
