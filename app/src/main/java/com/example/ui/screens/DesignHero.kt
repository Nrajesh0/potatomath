package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.components.MascotAvatar2D
import com.example.data.model.MascotDefinition
import com.example.data.model.GameCatalog
import kotlin.math.*

internal object PortraitSample {
    var style by mutableIntStateOf(0)
    var phase by mutableFloatStateOf(0f)
}

private fun DrawScope.spark(x: Float, y: Float, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(x,y-r*1.4f)
        quadraticBezierTo(x,y,x+r,y)
        quadraticBezierTo(x,y,x,y+r*1.4f)
        quadraticBezierTo(x,y,x-r,y)
        quadraticBezierTo(x,y,x,y-r*1.4f)
        close()
    }
    drawPath(path,color)
}

internal fun DrawScope.sky(ice: Boolean, style: Int, time: Float) {
    val w = size.width
    val h = size.height
    val scale = w/354f
    val t = time * 2f * PI.toFloat()
    val accent = if (ice) Color(0xFF5EF9E7) else Color(0xFFFFC25A)
    val violet = if (ice) Color(0xFF9572FD) else Color(0xFFEF6787)
    val top = if (ice) Color(0xFF091537) else Color(0xFF20164A)
    val base = if (ice) Color(0xFF101D37) else Color(0xFF18152F)
    fun at(x: Float,y: Float) = Offset(x*w,y*h)
    fun glow(pos: Offset, radius: Float, c: Color) {
        drawCircle(Brush.radialGradient(listOf(c,c.copy(alpha=0f)),pos,radius),radius,pos)
    }
    drawRect(Brush.verticalGradient(listOf(top, if (ice) Color(0xFF285DAC) else Color(0xFFAD477E),accent,base), endY=h*1.14f))
    if (style == 1) {
        drawRect(top)
        glow(at(.5f,.38f),w*.61f, violet.copy(alpha=.54f))
        glow(at(.5f,.38f),w*.37f,accent.copy(alpha=.45f))
    } else {
        // Each strand bends with the wind. Individual rays fade at the top.
        for (j in 0..1) {
            for (n in 0..240) {
                val u=n/240f
                val curve=.29f + .13f*sin(6f*u + .6f*sin(t)+j*1.2f) + .06f*sin(11f*u + cos(t)) + .045f*j
                val x=u*w
                val y=curve*h
                val dy=h*(.13f+.24f*(.5f+.5f*cos(u*20f+t)))
                val c=if(j==0) accent else violet
                val a=(.22f+.17f*sin(11f*u + t))*(.85f+.15f*cos(240f*u))
                drawLine(Brush.linearGradient(listOf(c.copy(alpha=0f),c.copy(alpha=a),c.copy(alpha=0f)),
                    Offset(x+dy*.48f,y-dy),Offset(x-dy*.09f,y+.16f*dy)),
                    Offset(x+dy*.48f,y-dy),Offset(x-dy*.09f,y+.16f*dy),w/103f)
            }
        }
        val moon=at(if(style==0).77f else .21f, .32f)
        val radius=min(h*.124f,w*.092f)
        glow(moon,radius*2.6f,Color(0x8CFFF5BE))
        drawCircle(Color(0xFFFFF0BD),radius,moon)
        if(ice) drawCircle(Color(0xFFFFFBE4),radius*.91f,moon)
        if (ice) {
            for (layer in 0..2) {
                val color=listOf(Color(0xFF587CB6),Color(0xFF314980),Color(0xFF162958))[layer]
                for (n in -1..7) {
                    val x=(n*.18f+.04f*layer)
                    val y=.41f+.116f*layer+.12f*sin(n*3.7f+layer*12f)
                    val tip=at(x,y)
                    val poly=Path().apply {
                        moveTo(tip.x,tip.y); lineTo((x+.32f)*w,h*.92f); lineTo((x-.27f)*w,h*.92f);close()
                    }
                    drawPath(poly,color)
                    val snow=Path().apply {
                        moveTo(tip.x,tip.y);lineTo((x+.07f)*w,h*(y+(.92f-y)*.22f))
                        lineTo((x+.025f)*w,h*(y+.036f));lineTo((x+.043f)*w,h*(y+.115f))
                        lineTo((x-.023f)*w,h*(y+.064f));lineTo((x-.065f)*w,h*(y+(.92f-y)*.24f));close()
                    }
                    drawPath(snow,Color.White.copy(alpha=.57f-layer*.16f))
                }
            }
            drawRect(Brush.verticalGradient(listOf(Color(0xFF4886A9),top),h*.78f,h),at(0f,.78f),Size(w,h*.22f))
            for(n in 1..25) {
                val p=at(.77f+.07f*sin(n*18f+t),.78f+.009f*n)
                drawLine(Color(0x55FFFCDF),p,p+Offset(w*.063f,0f),scale)
            }
            for(n in 0..20){
                val x=if(n%2==0) n*.011f else 1f-n*.011f
                val bottom=h*(1.05f-.18f*abs(sin(n*2.7f)))
                for(j in 0..3){
                    val y=bottom-h*(.14f+.23f*abs(sin(n*3.8f))-.066f*j)
                    val r=w*(.014f+j*.005f)
                    drawPath(Path().apply{moveTo(x*w,y);lineTo(x*w-r,y+h*.16f);lineTo(x*w+r,y+h*.16f);close()},Color(0xFF0A1735))
                }
            }
        } else {
            for(layer in 0..2) for(n in 0..21){
                val x=(n*0.052f-.02f*layer)*w
                val y=h*(.37f+.14f*layer+.22f*abs(sin(n*17.3f+layer)))
                val c=listOf(Color(0xFF744076),Color(0xFF432B60),Color(0xFF1B1840))[layer]
                drawRect(c,Offset(x,y),Size(.058f*w,h))
                if(n%3==0)drawLine(c,Offset(x+.025f*w,y),Offset(x+.025f*w,y-.084f*h),2*scale)
                for(k in 1..7) for(j in 1..3) if((j*7+k+n)%4!=0)
                    drawRect(accent.copy(alpha=.42f+.28f*sin(t+n+k)),Offset(x+j*.013f*w,y+k*8*scale),Size(2.1f*scale,3.3f*scale))
            }
        }
    }
    for (n in 1..68) {
        val p=at(((n*37)%101)/101f, ((n*29)%83)/100f)
        val b=.5f+.5f*cos(n+t)
        if(n%7==0) spark(p.x,p.y,(1.5f+3*b)*scale,Color.White.copy(alpha=.38f+.6f*b))
        else drawCircle(Color.White.copy(alpha=.22f+.6f*b),(.5f+b*.65f)*scale,p)
    }
    if(style==1){
        val center=at(.5f,.371f)
        for(r in listOf(81f,85f,100f)){
            drawCircle(accent.copy(alpha=if(r==85f).82f else .35f),r*scale,center,style=Stroke(scale))
        }
        for(n in 0..11){
            val angle=t/3+n*PI.toFloat()/6
            val p=center+Offset(100*scale*cos(angle),100*scale*sin(angle))
            drawCircle(accent,scale*1.4f,p)
            if(n%4==0){
                glow(p,16*scale,accent.copy(alpha=.7f))
                spark(p.x,p.y,8*scale,Color.White)
            }
        }
        rotate(-19f,center){
            val r=142f*scale
            val bounds=Size(2*r,68f*scale)
            drawOval(accent.copy(alpha=.4f),center-Offset(r,34f*scale),bounds,style=Stroke(1.1f*scale))
            val p=center+Offset(r*cos(t),34f*scale*sin(t))
            glow(p,15f*scale,accent)
            drawCircle(Color.White,3.4f*scale,p)
        }
    } else {
        val f=(time*1.55f).coerceAtMost(1f)
        val pos=at(.82f-.61f*f,-.08f+.37f*f)
        val end=pos+Offset(.2f*w,-.12f*h)
        drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha=sin(f*3.14f)),Color.Transparent),pos,end),pos,end,1.3f*scale)
    }
    if(style!=0) drawRect(Brush.verticalGradient(listOf(base.copy(alpha=0f),base.copy(alpha=.94f),base),h*.43f,h*.88f))
}

@Composable
internal fun DesignHero(mascot: MascotDefinition, keepsake: String) {
    val style=PortraitSample.style
    val ice=mascot.id==GameCatalog.FROST_QUEEN_MASCOT_ID
    val tint=if(ice) Color(0xFF7AF5F3) else Color(0xFFFFD478)
    val night=if(ice) Color(0xFF101D37) else Color(0xFF18152F)
    val type=MaterialTheme.typography
    val panel=Modifier.fillMaxWidth().height(310.dp).clip(RoundedCornerShape(28.dp)).background(night)
    Box(panel) {
        Canvas(Modifier.fillMaxWidth().height(if(style==0) 126.dp else 310.dp).clip(RectangleShape)) {
            sky(ice,style,PortraitSample.phase)
        }
        @Composable fun badge(){
            Text("★  $keepsake",color=tint,style=type.labelMedium,
                modifier=Modifier.background(tint.copy(alpha=.12f),CircleShape).padding(horizontal=11.dp,vertical=5.dp))
        }
        @Composable fun name(){
            Text(mascot.name,style=type.headlineMedium,color=Color.White,fontWeight=FontWeight.Bold)
            Text(mascot.speciesLabel,style=type.bodyMedium,color=Color(0xFFE3E6FA))
        }
        when (style) {
            0 -> {
                Box(Modifier.padding(start=16.dp,top=65.dp).size(116.dp).background(night,CircleShape).padding(4.dp)
                    .background(Brush.sweepGradient(listOf(tint,Color(0xFFC08BFF),Color.White,tint)),CircleShape)
                    .padding(3.dp).background(Brush.radialGradient(listOf(tint.copy(alpha=.4f),night)),CircleShape),
                    contentAlignment=Alignment.Center){
                    MascotAvatar2D(mascotId=mascot.id,size=102.dp)
                    Canvas(Modifier.fillMaxSize()) {
                        val a=PortraitSample.phase*2f*PI.toFloat()
                        spark(center.x+size.width*.51f*cos(a),center.y+size.height*.51f*sin(a),6.dp.toPx(),Color.White)
                    }
                }
                Box(Modifier.align(Alignment.TopEnd).padding(end=16.dp,top=138.dp)){badge()}
                Column(Modifier.padding(start=21.dp,end=16.dp,top=183.dp)) {
                    name()
                    Spacer(Modifier.height(6.dp))
                    Text(mascot.personality,style=type.bodyMedium,color=Color(0xFFE1E5F5),maxLines=2)
                    Spacer(Modifier.height(5.dp))
                    Text(mascot.perkLabel,style=type.labelLarge,color=tint)
                }
            }
            1 -> {
                Box(Modifier.align(Alignment.TopCenter).padding(top=34.dp)){
                    MascotAvatar2D(mascotId=mascot.id,size=162.dp)
                }
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom=14.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    name()
                    Spacer(Modifier.height(6.dp))
                    badge()
                }
            }
            else -> {
                Box(Modifier.align(Alignment.TopEnd).padding(end=10.dp,top=12.dp)) {
                    MascotAvatar2D(mascotId=mascot.id,size=218.dp)
                }
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    name()
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        badge()
                        Text(mascot.perkLabel,style=type.labelLarge,color=tint)
                    }
                }
            }
        }
    }
}
