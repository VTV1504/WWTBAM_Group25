package vn.group25.dinhtrithuc

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.widget.ImageView
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect

enum class StrapTone(val top: Color, val base: Color, val bottom: Color) {
    NAVY(Color(0xFF123483),Color(0xFF020625),Color(0xFF08185A)),
    GOLD(Color(0xFFFFF1A6),Color(0xFFFFCD47),Color(0xFFCF790D)),
    LOCKED(Color(0xFFFFE193),Color(0xFFFFB027),Color(0xFFE27200)),
    RIGHT(Color(0xFF58EEA9),Color(0xFF13BF6C),Color(0xFF00864A)),
    WRONG(Color(0xFFA93454),Color(0xFF73112A),Color(0xFF48152B))
}

@Composable
fun Strap(modifier: Modifier, tone: StrapTone = StrapTone.NAVY, onClick: (() -> Unit)? = null,
          content: @Composable BoxScope.() -> Unit) {
    val lights = LocalLights.current
    Box(modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val x = minOf(h*.52f, w*.093f)
            val m = h*.045f
            val edge = Path().apply {
                moveTo(m,h/2)
                cubicTo(x*.42f,h*.43f,x*.52f,m,x*1.23f,m)
                lineTo(w-x*1.23f,m)
                cubicTo(w-x*.52f,m,w-x*.42f,h*.43f,w-m,h/2)
                cubicTo(w-x*.42f,h*.57f,w-x*.52f,h-m,w-x*1.23f,h-m)
                lineTo(x*1.23f,h-m)
                cubicTo(x*.52f,h-m,x*.42f,h*.57f,m,h/2)
                close()
            }
            drawLine(White,Offset(0f,h*.5f),Offset(w,h*.5f),m*.55f)
            drawPath(edge, lights.glow, style = Stroke(m*1.75f))
            drawPath(edge, Brush.verticalGradient(0f to tone.top,.52f to tone.base,1f to tone.bottom))
            drawPath(edge, Steel, style = Stroke(minOf(m,2.dp.toPx())))
            drawLine(Brush.horizontalGradient(listOf(Color.Transparent,White,Color.Transparent)),
                Offset(w*.18f,m), Offset(w*.82f,m),m*.58f)
        }
        content()
    }
}

@Composable
fun Lifeline(h: Help, studio: Studio) {
    val used = h in studio.game.used
    val label = when (h) {
        Help.HALF -> "50:50"
        Help.FRIEND -> "Phone a friend"
        Help.POLL -> "Audience"
        Help.WISE -> "Three Wise Men"
    }
    Column(Modifier.width(80.u).semantics(mergeDescendants = true) {
        contentDescription = h.label
        if (used) stateDescription = "Used"
    }.clickable(!used && studio.game.phase == Phase.ASK) { studio.use(h) },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(66.u,44.u),Alignment.Center) {
            Canvas(Modifier.matchParentSize().alpha(if (used) .45f else 1f)) {
                val w = size.width
                val a = size.height
                drawOval(Steel)
                drawOval(Brush.verticalGradient(listOf(Color(0xFF3869CD), Color(0xFF030C43),
                    Color(0xFF0A1860))),Offset(.037f*w,.054f*a),Size(.926f*w,.892f*a))
                drawArc(White.copy(.52f),209f,122f,false, Offset(.075f*w,.12f*a),
                    Size(.85f*w,.76f*a), style = Stroke(.024f*a))
                scale(w/100,a/66,Offset.Zero) {
                    when (h) {
                        Help.HALF -> Unit
                        Help.FRIEND -> {
                            val handset = Path().apply {
                                moveTo(31f,21f)
                                quadraticTo(35f,15f,40f,15f)
                                lineTo(47f,25f)
                                lineTo(42f,30f)
                                quadraticTo(45f,38f,54f,41f)
                                lineTo(60f,35f)
                                lineTo(70f,42f)
                                quadraticTo(67f,53f,58f,51f)
                                cubicTo(44f,49f,29f,31f,31f,21f)
                                close()
                            }
                            drawPath(handset, White)
                            for (r in listOf(9f,15f))
                                drawArc(Ice,275f,80f,false,Offset(53f-r,30f-r),Size(2*r,2*r),style=Stroke(2.6f))
                        }
                        Help.WISE, Help.POLL -> {
                            for (i in listOf(-1,1,0)) {
                                val cx = 50f + i*17f
                                val cy = if (i == 0) 24f else 28f
                                val c = if (i == 0) White else Ice
                                drawCircle(c,6.5f,Offset(cx,cy))
                                drawRoundRect(c,Offset(cx-9f,cy+8f),Size(18f,49f-cy-8f),CornerRadius(6f))
                                if (h == Help.WISE) {
                                    polygon(Gold,cx-12f,cy-7f,cx,cy-12f,cx+12f,cy-7f,cx,cy-3f)
                                    drawLine(Ink,Offset(cx,cy+8f),Offset(cx,cy+16f),2.5f)
                                }
                            }
                        }
                    }
                }
            }
            if (h == Help.HALF) Label(label,16,if (used) Mist else White,true)
            if (used) Canvas(Modifier.matchParentSize()) {
                for (x in listOf(.15f,.85f)) drawLine(Color(0xFFFF505D),
                    Offset(size.width*x,3f),Offset(size.width*(1-x),size.height-3f),
                    size.height*.08f,StrokeCap.Round)
            }
        }
        Spacer(Modifier.height(3.u))
        if (h != Help.HALF) Label(label,9,if (used) Mist else White)
        else Label("Fifty-fifty",10,if (used) Mist else White)
    }
}

val LocalPlayMedia = staticCompositionLocalOf { true }

@Composable
private fun TreeBackdrop() {
    val context = LocalContext.current
    val play = LocalPlayMedia.current
    val drawable = remember(context,play) {
        val res = context.resources
        val animated = if (play) runCatching {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(res,R.raw.money_tree))
        }.getOrNull() else null
        animated ?: android.graphics.drawable.BitmapDrawable(res,
            res.openRawResource(R.raw.money_tree).use { android.graphics.BitmapFactory.decodeStream(it) })
    }
    LifecycleResumeEffect(drawable) {
        val animated = drawable as? AnimatedImageDrawable
        animated?.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        animated?.start()
        onPauseOrDispose { animated?.stop() }
    }
    AndroidView(factory = { ImageView(it).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        setImageDrawable(drawable)
    } }, modifier=Modifier.fillMaxSize())
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.horizontalGradient(listOf(Color(0x591844A4),Color(0x77010B38),Color(0x77031041))))
        val w = size.width
        val h = size.height
        clipRect {
            for (i in 0..13) {
                rotate(i*13f) {
                    drawOval(Ice.copy(.085f),Offset(-w*.73f,h*.27f),Size(w*2.46f,h*.46f),
                        style=Stroke(w*.005f))
                }
            }
        }
        drawLine(Steel,Offset.Zero,Offset(0f,h),w*.026f)
        drawLine(Ice.copy(.6f),Offset(.025f*w,0f),Offset(.025f*w,h),w*.004f)
    }
}

@Composable
fun Ladder(current: Int) {
    Box(Modifier.width(183.u).fillMaxHeight().clipToBounds().background(Ink)) {
        TreeBackdrop()
        Column(Modifier.fillMaxSize().padding(horizontal = 7.u,vertical = 10.u)) {
            for (n in 15 downTo 1) {
                val active = n == current
                val safe = n == 5 || n == 10 || n == 15
                val color = when {
                    active -> Ink
                    safe -> White
                    else -> Gold
                }
                Row(Modifier.weight(1f).fillMaxWidth().drawBehind {
                    if (active) {
                        val w=size.width
                        val h=size.height
                        val x=h*.46f
                        val shape = Path().apply {
                            moveTo(0f,h/2); lineTo(x,0f); lineTo(w-x,0f)
                            lineTo(w,h/2); lineTo(w-x,h); lineTo(x,h); close()
                        }
                        drawPath(shape,Honey)
                        drawPath(shape,White,style=Stroke(h*.035f))
                    }
                }.padding(horizontal=11.u),verticalAlignment = Alignment.CenterVertically) {
                    Label(n.toString(),13,color,true,modifier=Modifier.width(22.u))
                    Canvas(Modifier.size(11.u)) {
                        val m=size.width/2
                        rotate(45f) {
                            drawRect(if (n < current || active) color else color.copy(.42f),
                                Offset(m*.4f,m*.4f),Size(m*1.2f,m*1.2f),
                                style = if (n < current || active) Fill else Stroke(m*.23f))
                        }
                    }
                    Spacer(Modifier.width(8.u))
                    Label(prizes[n],if (n == 15) 14 else 16,color,true)
                }
            }
        }
    }
}
