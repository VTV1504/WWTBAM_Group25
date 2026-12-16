package vn.group25.dinhtrithuc

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlin.random.Random

val LocalScale = staticCompositionLocalOf { 1f }
val Int.u: Dp @Composable get() = (this * LocalScale.current).dp
val Gold = Color(0xFFFFCF63)
val Ice = Color(0xFFA7E7FF)
val White = Color(0xFFF9FBFF)
val Mist = Color(0xFFB9C9EE)
val Ink = Color(0xFF060D2D)
val Rim = Color(0xFF86A3DF)
val Green = Color(0xFF76FFAF)
val Panel = Color(0xFA091540)
val Face = Brush.verticalGradient(listOf(Color(0xFF233C84), Color(0xFF060929), Color(0xFF132257)))
val Honey = Brush.verticalGradient(listOf(Color(0xFFFFECAC), Color(0xFFFFB337)))
val Steel = Brush.verticalGradient(0f to Color.White, .32f to Color(0xFF9DAFD4),
    .48f to Color(0xFFF5FAFF), .68f to Color(0xFF7788B5), 1f to Color(0xFFD5E8FF))

private val moneyFace = FontFamily(Font(R.font.copperplate_cc, FontWeight.Bold))
private val bodyFace = FontFamily(Font(R.font.dejavu_sans), Font(R.font.dejavu_bold, FontWeight.Bold))
private val moneyPattern = Regex("\\$[0-9,]+(?: MILLION)?")
private val LocalLettering = staticCompositionLocalOf<Map<String,String>> { emptyMap() }
private val LocalBody = staticCompositionLocalOf { bodyFace }

@Composable
fun Typography(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val verdana = remember {
        val file = "fonts/verdana.ttf"
        val local = runCatching { android.graphics.Typeface.createFromAsset(context.assets, file) }.getOrNull()
        val system = android.graphics.Typeface.create("Verdana", android.graphics.Typeface.NORMAL)
        when {
            local != null -> FontFamily(local)
            system != android.graphics.Typeface.DEFAULT -> FontFamily(system)
            else -> bodyFace
        }
    }
    val index = remember {
        context.assets.open("lettering/index.txt").bufferedReader().useLines { lines ->
            lines.associate { it.substringAfter('\t') to it.substringBefore('\t') }
        }
    }
    CompositionLocalProvider(LocalLettering provides index, LocalBody provides verdana, content = content)
}

@Composable
fun Label(value: String, size: Int = 16, color: Color = White, bold: Boolean = false,
          spacing: Float = 0f, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center) {
    val asset = if (value.toIntOrNull() != null && bold) null else LocalLettering.current[value]
    val s = LocalScale.current / androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    if (asset != null && spacing == 0f && LocalBody.current == bodyFace) {
        val assets = LocalContext.current.assets
        val image = remember(asset) {
            assets.open("lettering/$asset").use { BitmapFactory.decodeStream(it)!!.asImageBitmap() }
        }
        val ratio = image.width.toFloat()/image.height
        Box(modifier, contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center) {
            Image(image, null, Modifier.width((image.width * size / 52f * LocalScale.current).dp)
                .aspectRatio(ratio).semantics { text = AnnotatedString(value) },
                colorFilter = ColorFilter.tint(color))
        }
    } else {
        val formatted = buildAnnotatedString {
            append(value)
            moneyPattern.findAll(value).forEach {
                addStyle(SpanStyle(fontFamily = moneyFace, fontWeight = FontWeight.Bold),
                    it.range.first, it.range.last + 1)
            }
        }
        Text(formatted, modifier, color, fontSize = (size*s).sp, lineHeight = (size*1.23f*s).sp,
            fontFamily = LocalBody.current, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = (spacing*s).sp, textAlign = align)
    }
}

@Composable
fun Action(text: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(modifier.heightIn(min = 41.u).clip(shape).background(if (primary) Honey else Face)
        .border(1.dp, if (primary) Gold else Rim, shape).clickable(onClick = onClick)
        .padding(horizontal = 16.u, vertical = 7.u), Alignment.Center) {
        Label(text, 14, if (primary) Ink else White, true)
    }
}

fun DrawScope.polygon(color: Color, vararg xy: Float) {
    val p = Path()
    p.moveTo(xy[0], xy[1])
    for (i in 2 until xy.size step 2) p.lineTo(xy[i], xy[i+1])
    p.close()
    drawPath(p, color)
}

enum class Lighting(val glow: Color, val line: Color, val mix: FloatArray) {
    BLUE(Color(0xFF174DAE), Color(0xFF5BD6FF), floatArrayOf(.92f,1.12f,1.4f)),
    VIOLET(Color(0xFF6622A3), Color(0xFFE195FF), floatArrayOf(1.35f,.85f,1.46f)),
    ULTRAMARINE(Color(0xFF19228D),Color(0xFF586BFF),floatArrayOf(.84f,.92f,1.54f)),
    GOLD(Color(0xFFAD5806),Color(0xFFFFD451),floatArrayOf(1.75f,1.22f,.43f)),
    RED(Color(0xFFA00720),Color(0xFFFF3344),floatArrayOf(1.6f,.58f,.6f));

    companion object {
        fun at(n: Int) = when(n) {
            in 1..5 -> BLUE
            in 6..10 -> VIOLET
            else -> ULTRAMARINE
        }
    }
}
val LocalLights = staticCompositionLocalOf { Lighting.BLUE }

@Composable
fun LobbyStage() {
    val lights = LocalLights.current
    Canvas(Modifier.fillMaxSize().background(Color(0xFF010314))) {
        val w = size.width
        val h = size.height
        val c = Offset(w*.5f,h*.39f)
        drawRect(Brush.radialGradient(listOf(lights.glow, Color(0xFF080A32), Color(0xFF010314)), c, w*.65f))
        val rand = Random(25)
        repeat(122) {
            drawCircle(White.copy(alpha = rand.nextFloat()*.42f), h*(.0005f + rand.nextFloat()*.0014f),
                Offset(rand.nextFloat()*w, rand.nextFloat()*h*.82f))
        }
        for (side in listOf(-1f,1f)) {
            fun x(d: Float) = w*(.5f + side*d)
            for (i in 0..5) {
                val a = .18f + .062f*i
                polygon(lights.line.copy(alpha = .055f), x(a),0f,x(a+.009f),0f,x(a-.04f),h*.85f,x(a-.39f),h*.85f)
                val lamp = Offset(x(a),.018f*h)
                drawCircle(Brush.radialGradient(listOf(White.copy(.86f),lights.line.copy(.45f),Color.Transparent),
                    lamp,h*.065f),h*.065f,lamp)
                drawCircle(White,h*.005f,lamp)
            }
        }
        repeat(18) { i ->
            rotate(i*10f, c) {
                drawOval(lights.line.copy(.108f),c-Offset(.62f*w,.15f*h),Size(1.24f*w,.3f*h),style=Stroke(.002f*h))
            }
        }
        repeat(6) { i ->
            drawOval(lights.line.copy(if (i==1) .55f else .19f), Offset(-w*.07f,h*(.74f+i*.039f)),
                Size(w*1.14f,h*.35f),style=Stroke(h*.003f))
        }
    }
}

// The video is supplied with the project. At 12.50 s the medallion is centred at (645,360).
@Composable
internal fun emblemFilter(): ColorFilter {
    val lights = LocalLights.current
    return remember(lights) {
        val (r,g,b) = lights.mix
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            r,0f,0f,0f,0f, 0f,g,0f,0f,0f, 0f,0f,b,0f,0f, 0f,0f,0f,1f,0f)))
    }
}

@Composable
fun Emblem(modifier: Modifier) {
    val lights = LocalLights.current
    val image = ImageBitmap.imageResource(R.drawable.intro_frame)
    val filter = emblemFilter()
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Who Wants to Be a Millionaire" }) {
        medallion(image, filter, lights, center, size.minDimension/2)
    }
}

internal fun DrawScope.medallion(image: ImageBitmap, filter: ColorFilter, lights: Lighting,
                                point: Offset, r: Float) {
    translate(point.x - r, point.y - r) {
        val center = Offset(r,r)
        drawCircle(Brush.radialGradient(listOf(lights.line,Color.Transparent), center,r*1.34f),r*1.34f)
        val crop = Path().apply { addOval(Rect(center, r*.965f)) }
        clipPath(crop) {
            drawImage(image, srcOffset=IntOffset(411,126), srcSize=IntSize(468,468),
                dstSize=IntSize((2*r).roundToInt(),(2*r).roundToInt()), colorFilter=filter,
                filterQuality = FilterQuality.High)
        }
        drawCircle(Steel,r*.966f,center,style=Stroke(r*.014f))
        drawCircle(lights.line.copy(.73f),r*.999f,center,style=Stroke(r*.006f))
    }
}

@Composable
fun Modal(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xC004071B)).clickable(
        interactionSource = null, indication = null, onClick = close), Alignment.Center) {
        val shape = RoundedCornerShape(20.u)
        Column(Modifier.width(475.u).heightIn(max = 380.u).enterPanel().clip(shape).background(Panel)
            .border(1.dp, Rim, shape).clickable(interactionSource = null, indication = null) {}
            .verticalScroll(rememberScrollState()).padding(22.u),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.u)) {
            Label(title, 23, Gold, true)
            content()
        }
    }
}
