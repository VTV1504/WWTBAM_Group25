package vn.group25.dinhtrithuc

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.roundToInt

enum class StrapTone { NAVY, GOLD, LOCKED, RIGHT, WRONG }

enum class StrapPart { SINGLE, QUESTION, LEFT, RIGHT }

// A continuous metal rail behind each banner, with the same finish at every size.
internal fun DrawScope.strapRail(from: Float, to: Float) {
    val thickness = (size.height * .067f).coerceIn(1.dp.toPx(), 4.dp.toPx())
    val mid = size.height / 2
    val metal = Brush.verticalGradient(listOf(Color(0xFFE6E1D3), Color(0xFF736D61), White),
        mid - thickness/2, mid + thickness/2)
    drawLine(metal, Offset(from,mid), Offset(to,mid), thickness)
}

// The four rows of the supplied sheet are the question, normal, locked and correct states.
@Composable
fun Strap(modifier: Modifier, tone: StrapTone = StrapTone.NAVY, onClick: (() -> Unit)? = null,
          part: StrapPart = StrapPart.SINGLE, content: @Composable BoxScope.() -> Unit) {
    val sheet = ImageBitmap.imageResource(R.drawable.olga_straps)
    val red = remember { ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        0f,1.07f,0f,0f,0f, 0f,.16f,0f,0f,0f, 0f,.26f,0f,0f,0f, 0f,0f,0f,1f,0f))) }
    Box(modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val question = part == StrapPart.QUESTION && tone == StrapTone.NAVY
            val left = part == StrapPart.LEFT
            val right = part == StrapPart.RIGHT
            val y = when {
                question -> 0
                tone == StrapTone.NAVY -> 89
                tone == StrapTone.LOCKED || tone == StrapTone.GOLD -> 143
                else -> 196
            }
            val tail = when {
                left || right -> (size.width*.067f).roundToInt()
                part == StrapPart.QUESTION -> (size.width*.034f).roundToInt()
                else -> 0
            }
            val start = if (right) 0 else tail
            val end = size.width.roundToInt() - if (left) 0 else tail
            if (tail > 0) strapRail(0f,size.width)

            // Stretch the curved tips separately, leaving the gradient and lettering centred.
            val src = if (right) 640 else 118
            val width = if (question) 1044 else 522
            val height = if (question) 88 else 53
            val cap = if (question) 56 else 34
            val span = end - start
            val tip = (span * cap * 1.25f / width).roundToInt()
            fun slice(x: Int, length: Int, dest: Int, pixels: Int) {
                drawImage(sheet,srcOffset=IntOffset(src+x,y),srcSize=IntSize(length,height),
                    dstOffset=IntOffset(dest,0),dstSize=IntSize(pixels,size.height.roundToInt()),
                    colorFilter=if (tone==StrapTone.WRONG) red else null,filterQuality=FilterQuality.High)
            }
            slice(0,cap,start,tip)
            slice(width-cap,cap,end-tip,tip)
            // Overlap each cap by one pixel to avoid hairline gaps during fractional zoom.
            slice(cap-1,width-2*cap+2,start+tip-1,span-2*tip+2)
        }
        content()
    }
}

internal val treeWidth: Dp @Composable get() = 210.u
internal val panelInset: Dp @Composable get() {
    val right = stageInsets().right
    return with(LocalDensity.current) { right.toDp() }
}

@Composable
private fun Lifeline(h: Help, studio: Studio, sheet: ImageBitmap, modifier: Modifier) {
    val used = h in studio.game.used
    val ping = studio.game.phase == Phase.PING && studio.game.help == h
    Canvas(modifier.semantics {
        contentDescription = h.label
        if (used) stateDescription = "Used"
    }.clickable(!used && studio.game.phase == Phase.ASK) { studio.use(h) }) {
        val w = size.width * .96f
        val height = w * 71/112
        translate((size.width-w)/2,(size.height-height)/2) {
            if (ping) drawOval(Gold, size=Size(w,height), style=Stroke(height*.14f))
            clipPath(Path().apply { addOval(Rect(0f,0f,w,height)) }) {
                drawImage(sheet,srcOffset=IntOffset(1313 + h.ordinal*120,154),srcSize=IntSize(112,71),
                    dstSize=IntSize(w.roundToInt(),height.roundToInt()),alpha=if (used) .44f else 1f,
                    filterQuality=FilterQuality.High)
            }
            if (used) for (x in listOf(.18f,.82f)) drawLine(Color(0xFFFF4956),
                Offset(w*x,0f), Offset(w*(1-x),height),height*.1f,StrokeCap.Round)
        }
    }
}

@Composable
fun Ladder(current: Int, studio: Studio) {
    val position = animateFloatAsState(current.toFloat(), tween(750, easing = FastOutSlowInEasing),
        label = "Money Tree step")
    val highlighted by remember(position) { derivedStateOf { position.value.roundToInt() } }
    // The destination row is drawn before the row below it, so the moving strap
    // stays behind both labels. Use the measured row height on every display.
    val travel = Modifier.graphicsLayer { translationY = (current - position.value) * size.height }
    val sheet = ImageBitmap.imageResource(R.drawable.tree_reference)
    val sky = ImageBitmap.imageResource(R.drawable.studio_sky)
    val font = LocalScale.current / LocalDensity.current.fontScale
    val extra = panelInset
    val gutter = 8.u + extra/2
    Box(Modifier.width(treeWidth + extra).fillMaxHeight().background(Ink)) {
        Canvas(Modifier.matchParentSize()) {
            drawImage(sky,srcOffset=IntOffset.Zero,srcSize=IntSize(560,1080),
                dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()))
            drawLine(Steel,Offset.Zero,Offset(0f,size.height),size.width*.023f)
        }
        Column(Modifier.fillMaxSize().padding(horizontal=gutter,vertical=8.u)) {
            Row(Modifier.fillMaxWidth().height(48.u)) {
                Help.entries.forEach { Lifeline(it, studio, sheet, Modifier.weight(1f).fillMaxHeight()) }
            }
            Spacer(Modifier.height(4.u))
            for (n in 15 downTo 1) {
                val active = n == highlighted
                val color = when {
                    active -> Color.Black
                    n%5 == 0 -> White
                    else -> Color(0xFFFFBD00)
                }
                Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                    if (n == current) Strap(Modifier.matchParentSize().then(travel).testTag("money-tree-marker").drawBehind {
                        strapRail(-gutter.toPx(),size.width+gutter.toPx())
                    },StrapTone.LOCKED) {}
                    Row(Modifier.fillMaxWidth().padding(horizontal=13.u),verticalAlignment=Alignment.CenterVertically) {
                        val shadow = if (active) null else Shadow(Color.Black, Offset(1.5f,2f),2f)
                        val style = androidx.compose.ui.text.TextStyle(fontFamily=moneyFace,
                            fontWeight=FontWeight.Bold,shadow=shadow,color=color,fontSize=(16*font).sp)
                        Text("$n",Modifier.width(28.u),style=style,textAlign=TextAlign.End)
                        Canvas(Modifier.width(19.u).fillMaxHeight().then(if (n == current) travel else Modifier)) {
                            if (n == current) {
                                val r = size.height*.74f
                                drawCircle(Brush.radialGradient(listOf(Color.White,White.copy(.6f),Color.Transparent),center,r),r)
                            }
                            if (n <= current) rotate(45f) {
                                val d = size.width*.21f
                                drawRect(Steel,center-Offset(d/2,d/2),Size(d,d))
                            }
                        }
                        Text(prizes[n],style=style.copy(fontSize=((if (n==15) 15 else 17)*font).sp),maxLines=1)
                    }
                }
            }
        }
    }
}
