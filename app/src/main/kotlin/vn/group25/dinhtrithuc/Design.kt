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
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*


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

internal val moneyFace = FontFamily(Font(R.font.copperplate_cc, FontWeight.Bold))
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
    EMERALD(Color(0xFF008549),Color(0xFF49FF90),floatArrayOf(.52f,1.65f,.64f)),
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
    val sky = LocalStageImages.current.sky
    val filter = emblemFilter()
    Canvas(Modifier.fillMaxSize()) {
        starField(sky, if (lights == Lighting.BLUE) null else filter)
    }
}

// Sample only the star field outside the supplied anniversary badge.
internal fun DrawScope.starField(sky: ImageBitmap, tint: ColorFilter?) {
    val half = (size.width / 2).roundToInt()
    val height = size.height.roundToInt()
    for (side in 0..1) {
        scale(if (side == 0) 1f else -1f, 1f, center) {
            drawImage(sky, srcOffset = IntOffset.Zero, srcSize = IntSize(560,1080),
                dstSize = IntSize(half+1,height), colorFilter = tint)
        }
    }
}

// The video is supplied with the project. At 12.50 s the medallion is centred at (645,360).
@Composable
internal fun emblemFilter(): ColorFilter {
    val lights = LocalLights.current
    return remember(lights) { lights.filter() }
}

internal fun Lighting.filter(progress: Float = 1f): ColorFilter {
    fun channel(i: Int) = androidx.compose.ui.util.lerp(Lighting.EMERALD.mix[i],mix[i],progress)
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        channel(0),0f,0f,0f,0f, 0f,channel(1),0f,0f,0f, 0f,0f,channel(2),0f,0f, 0f,0f,0f,1f,0f)))
}

@Composable
fun Emblem(modifier: Modifier) {
    val lights = LocalLights.current
    val image = LocalStageImages.current.emblem
    val filter = emblemFilter()
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Who Wants to Be a Millionaire" }) {
        medallion(image, filter, lights.line, center, size.minDimension/2)
    }
}

internal fun DrawScope.medallion(image: ImageBitmap, filter: ColorFilter, line: Color,
                                point: Offset, r: Float) {
    translate(point.x - r, point.y - r) {
        val center = Offset(r,r)
        drawCircle(Brush.radialGradient(listOf(line,Color.Transparent), center,r*1.34f),r*1.34f)
        val crop = Path().apply { addOval(Rect(center, r*.965f)) }
        clipPath(crop) {
            drawImage(image, srcOffset=IntOffset.Zero, srcSize=IntSize(468,468),
                dstSize=IntSize((2*r).roundToInt(),(2*r).roundToInt()), colorFilter=filter,
                filterQuality = FilterQuality.High)
        }
        drawCircle(Steel,r*.966f,center,style=Stroke(r*.014f))
        drawCircle(line.copy(.73f),r*.999f,center,style=Stroke(r*.006f))
    }
}

@Composable
fun Modal(title: String, close: () -> Unit, width: Int = 475,
          footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xC004071B)).clickable(
        interactionSource = null, indication = null, onClick = close), Alignment.Center) {
        val shape = RoundedCornerShape(20.u)
        Column(Modifier.width(width.u).heightIn(max = 380.u).enterPanel().clip(shape).background(Panel)
            .border(1.dp, Rim, shape).clickable(interactionSource = null, indication = null) {}
            .padding(22.u),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.u)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.u)) {
                Label(title, 23, Gold, true)
                content()
            }
            footer?.invoke()
        }
    }
}
