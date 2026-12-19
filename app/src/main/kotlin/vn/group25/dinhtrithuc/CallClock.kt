package vn.group25.dinhtrithuc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable
internal fun CallClock(time: Int) {
    val elapsed = time.coerceIn(0,30000)
    val seconds = (30999-elapsed)/1000
    Box(Modifier.size(112.u),Alignment.Center) {
        val lace = remember {
            Path().apply {
                for (step in 0..576) {
                    val a = step * 2*PI / 576
                    val d = .665f + .151f*cos(24*a).toFloat()
                    val x = d*cos(a).toFloat()
                    val y = d*sin(a).toFloat()
                    if (step == 0) moveTo(x,y) else lineTo(x,y)
                }
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val r = size.width/2
            drawCircle(Steel)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF001340),Color(0xFF0F429B),
                Color(0xFF061641)),center,r),r*.959f)
            translate(center.x, center.y) {
                scale(r,r,Offset.Zero) {
                    drawPath(lace,Color(0xFFB6CFFF).copy(.65f),style=Stroke(.012f))
                }
            }
            drawArc(Color(0xFF69FF00),-90f,360f*elapsed/30000,false,
                Offset(r*.09f,r*.09f),size*.91f,style=Stroke(r*.077f))
        }
        Label(seconds.toString(),42,White,true,spacing=1f)
    }
}

@Composable
internal fun AudienceReport(votes: List<Int>) {
    val sheet = LocalStageImages.current.icons
    Box(Modifier.size(158.u,222.u),contentAlignment=Alignment.TopCenter) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val frame = Size(w,.886f*h)
            drawRoundRect(Steel,size=frame,cornerRadius=CornerRadius(w*.09f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF0647B4),Color(0xFF002774),
                Color(0xFF00134C))),Offset(w*.016f,w*.016f),
                Size(frame.width-w*.032f,frame.height-w*.032f),CornerRadius(w*.08f))
            val bottom = h*145/222
            val silver = listOf(Color(0xFF45484F),Color(0xFFFEFFFF),Color(0xFFADADB0),Color(0xFF414246))
            votes.forEachIndexed { i,p ->
                val x = w*(.08f+i*.23f)
                val height = h*1.17f*p/222
                val bar = w*.123f
                if (p > 0) {
                    drawRect(Brush.horizontalGradient(silver,x,x+bar),Offset(x,bottom-height),Size(bar,height))
                    drawOval(Steel, Offset(x,bottom-height-w*.01f),Size(bar,w*.02f))
                }
            }
            drawLine(Steel,Offset(0f,bottom),Offset(w,bottom),w*.017f)
            val badge = Size(w*.46f,w*.46f*71/112)
            val origin = Offset((w-badge.width)/2,h-badge.height)
            clipPath(Path().apply { addOval(Rect(origin,badge)) }) {
                drawImage(sheet,srcOffset=IntOffset(240,0),srcSize=IntSize(112,71),
                    dstOffset=IntOffset(origin.x.roundToInt(),origin.y.roundToInt()),
                    dstSize=IntSize(badge.width.roundToInt(),badge.height.roundToInt()))
            }
        }
        Row(Modifier.fillMaxWidth(.92f)) {
            votes.forEachIndexed { i,p ->
                Box(Modifier.weight(1f).fillMaxHeight(),contentAlignment=Alignment.TopCenter) {
                    Label("$p%",if (p==100) 10 else 12,White,modifier=Modifier.offset(y=(126-(p*1.17f).roundToInt()).u))
                    Label(('A'+i).toString(),21,White,true,modifier=Modifier.offset(y=147.u))
                }
            }
        }
    }
}
