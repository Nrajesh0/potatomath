package com.example.ui.screens

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal fun DrawScope.shrine(day: Boolean) {
    val wood = if (day) Color(0xffbc394f) else Color(0xff460f37)
    val blush = if (day) Color(0xfffb7390) else Color(0xffff8958)
    glow(263f,75f,126f,blush)
    drawCircle(Color(0xffffedd6),57f,Offset(267f,75f))
    val gate = Path().apply {
        moveTo(202f,26f);quadraticTo(268f,46f,336f,26f)
        lineTo(327f,38f);quadraticTo(268f,54f,211f,38f);close()
    }
    drawPath(gate,wood)
    drawLine(wood,Offset(213f,55f),Offset(325f,55f),6f)
    for (x in listOf(229f,309f)) drawLine(wood,Offset(x,37f),Offset(x,168f),8f)
    for ((x,y) in listOf(158f to 20f,188f to 53f,330f to 72f,350f to 27f)) {
        drawLine(wood,Offset(x,0f),Offset(x,y+26f),1f)
        glow(x,y,32f,Color(0xffffb556))
        drawRoundRect(Brush.horizontalGradient(listOf(blush,Color(0xffffde91),blush),x-11f,x+11f),
            Offset(x-11f,y-14f),Size(22f,28f),CornerRadius(9f))
        for (i in -2..2) drawLine(wood.copy(alpha=.33f),Offset(x-10f,y+5f*i),Offset(x+10f,y+5f*i),.85f)
        for (k in listOf(-1,1)) drawLine(wood,Offset(x-6f,y+k*14f),Offset(x+6f,y+k*14f),3f)
    }
    val branch=Path().apply { moveTo(368f,115f);quadraticTo(325f,160f,178f,178f) }
    drawPath(branch,wood,style=Stroke(5f))
    for (i in 0..34) {
        val x=144f+i*6.5f
        val y=181f-(x-144f)*(x-144f)*.00125f+sin(i*2.4f)*13f
        val p=Offset(x,y)
        val r=3f+i%5
        repeat(5) { k -> rotate(k*72f+i*13f,p) {
            drawOval(lerp(blush,Color.White,(i%7)*.14f),p-Offset(.55f*r,r*1.5f),Size(1.1f*r,1.6f*r))
        } }
        drawCircle(Color(0xffffcf62),1.6f,p)
    }
    repeat(19) { i ->
        val p=Offset(150f+(i*67%213),2f+(i*31%135))
        rotate(i*39f,p) { drawOval(Color(0xffffdbed),p,Size(4f,8f)) }
    }
}
