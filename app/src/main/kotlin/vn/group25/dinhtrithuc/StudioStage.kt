package vn.group25.dinhtrithuc

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

private val Blackout = Color(0xFF02030B)

private fun floorTint(light: Color): ColorFilter {
    val r = light.red
    val g = light.green
    val b = light.blue
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        .30f*r, .59f*r, .11f*r, 0f, 0f,
        .30f*g, .59f*g, .11f*g, 0f, 0f,
        .30f*b, .59f*b, .11f*b, 0f, 0f,
        0f, 0f, 0f, 1f, 0f)))
}

internal data class StageInsets(val left: Int, val right: Int) {
    val shift get() = (right - left) / 2f
    fun width(available: Float, tree: Int, wide: Float) =
        available - tree + (tree + left + right) * wide
}

@Composable
internal fun stageInsets(): StageInsets {
    val cutout = WindowInsets.displayCutout
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return StageInsets(cutout.getLeft(density, direction), cutout.getRight(density, direction))
}

private val Nickel = Brush.horizontalGradient(listOf(Color(0xFF435375), White, Color(0xFF647192),
    Color(0xFF192035), Color(0xFF98ABCA)), -8f, 8f)

// All positions are relative to the safe area shared by the board and the ladder.
// Moving the camera reveals more of the overhead rig and the concentric stage floor.
@Composable
internal fun StudioStage(award: AwardMotion?, move: State<Float>?) {
    val lights = LocalLights.current
    val image = LocalStageImages.current.emblem
    val floorArt = LocalStageImages.current.floor
    val targetFilter = emblemFilter()
    // Preserve the current shade across phases. Skipping the preview completes the
    // transition smoothly from the last audible sample instead of jumping or restarting.
    val tier = lights == Lighting.BLUE || lights == Lighting.VIOLET || lights == Lighting.ULTRAMARINE
    val recovery = remember { Animatable(if (move != null || lights == Lighting.EMERALD) 0f else 1f) }
    LaunchedEffect(lights, move) {
        when {
            lights == Lighting.EMERALD -> recovery.snapTo(0f)
            !tier -> recovery.snapTo(1f)
            move != null -> snapshotFlow { move.value }.collect {
                recovery.snapTo(FastOutSlowInEasing.transform(it))
            }
            recovery.value < 1f -> recovery.animateTo(1f, tween(720, easing = FastOutSlowInEasing))
        }
    }
    val sky = LocalStageImages.current.sky
    val ladder = treeWidth
    val panelHeight = 272.u
    val controls = 160.u
    val insets = stageInsets()
    val jackpot = lights == Lighting.GOLD
    val dark = lights == Lighting.ULTRAMARINE
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Quiz stage" }) {
        val wide = award?.wide ?: 0f
        val h = size.height
        val w = insets.width(size.width, ladder.roundToPx(), wide)
        val cx = w / 2 - insets.left * wide
        val header = (h - panelHeight.toPx()).coerceIn(.24f*h, .39f*h)
        val floor = header + (.60f*h - header)*wide
        val deckY = floor - h*.02f
        val depth = h*(.082f+.047f*wide)
        val backEdge = deckY - depth
        // Keep the rig and monitors fixed when fitting the logo to the rear screen.
        val rig = minOf(header*.377f, w*.083f) * (1f - wide*.14f)
        val band = minOf(w*.147f, rig*1.86f)
        val strip = h*.026f
        val screenHalf = band - strip*.66f
        val logoY = backEdge*.5f
        // Zoom with the jackpot camera while keeping clear of the floor and both LED strips.
        val radius = minOf(logoY*.78f, screenHalf*.86f, rig*(.74f + .62f*wide))
        val t = if (tier) recovery.value else 1f
        val led = lerp(Lighting.EMERALD.line, lights.line, t)
        val glow = lerp(Lighting.EMERALD.glow, lights.glow, t)
        val ambient = if (dark) 1f - .68f*t else 1f
        val filter = if (t == 1f) targetFilter else lights.filter(t)
        val chair = minOf(w/2 - controls.toPx() - h*.064f, w*.202f)
            .coerceAtLeast(w*.17f) * (1f - wide*.14f)
        val unit = minOf(h/400, header/127, w/610) * (1f - wide*.18f)
        val seatY = floor - 5f*unit

        val bleed = Offset(-insets.left.toFloat(), 0f)
        val full = Size(size.width + insets.left + insets.right, h)
        drawRect(Blackout, bleed, full)
        drawRect(Brush.radialGradient(listOf(glow.copy(.74f*ambient), glow.copy(.18f*ambient),
            Color.Transparent),Offset(cx,logoY),w*.61f), bleed, full)
        translate(cx-band,0f) {
            inset(0f,0f,size.width-2*band,size.height-floor) { starField(sky,filter) }
        }
        // Composite the logo and the lower wash into the screen before drawing the set.
        clipRect(cx-screenHalf, 0f, cx+screenHalf, floor) {
            for (side in listOf(-1f,1f)) {
                uplight(cx + side*radius*.56f, backEdge, radius*.75f, led)
            }
            medallion(image, filter, led, Offset(cx,logoY),radius)
        }
        // A ring of stepped audience galleries, ribbed walls and lit aisle edges.
        for (s in listOf(-1f,1f)) {
            fun x(f: Float) = cx + s*w*f
            repeat(9) { tier ->
                val y = floor - (tier+1) * h*.029f
                val outer = y - h*(.046f + tier*.004f)
                drawLine(led.copy(.14f*ambient), Offset(x(.2f),y),Offset(x(.50f),outer), h*.002f)
                repeat(20) { j ->
                    val t = j/20f
                    val hot = ((j*13 + tier*7) % 9 < 3)
                    drawCircle(led.copy((if (hot) .49f else .11f)*ambient),h*.0026f,
                        Offset(x(.206f + t*.295f), y + t*(outer-y) - h*.009f))
                }
            }
            repeat(6) { i ->
                val f = .23f+i*.055f
                drawLine(glow.copy(.45f*ambient),Offset(x(f),floor),Offset(x(f+.095f),0f),h*.012f)
                drawLine(led.copy(.23f*ambient),Offset(x(f),floor),Offset(x(f+.095f),0f),h*.002f)
            }
            val lampX = cx + s*band
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent,led.copy(.52f),Color.Transparent),
                lampX-h*.088f,lampX+h*.088f),Offset(lampX-h*.088f,0f),Size(h*.176f,floor))
            drawRect(Blackout, Offset(lampX-strip*.66f,0f),Size(strip*1.32f,floor))
            val count = max(12,(floor/(h*.009f)).roundToInt())
            val step = floor/count
            repeat(count) { i ->
                drawRect(led,Offset(lampX-strip/2, i*step),Size(strip,step*.79f))
                drawRect(White.copy(if (dark) .46f - .32f*t else .46f),Offset(lampX-strip*.15f,i*step),
                    Size(strip*.3f,step*.79f))
            }
            drawLine(led, Offset(lampX-strip*.64f,0f), Offset(lampX-strip*.64f,floor),h*.0016f)
            drawLine(led, Offset(lampX+strip*.64f,0f), Offset(lampX+strip*.64f,floor),h*.0016f)
        }
        val deckR = w*(.53f-.136f*wide)
        // Dark risers separate the lit elliptical lips. The outer apron enters the wide shot.
        for (i in 3 downTo 0) {
            val r = deckR*(1f+.078f*i)
            val d = depth*(1f+.12f*i)
            val y = deckY+i*h*(.027f+.010f*wide)
            drawOval(Brush.verticalGradient(listOf(glow.copy(.65f),Blackout,glow.copy(.42f)),
                y-d,y+d),Offset(cx-r,y-d),Size(2*r,2*d))
            if (i == 0) {
                // Project the unlettered disc onto the same ellipse as the hot seats.
                // Use its luminance as a light mask so even the gold scrolls follow the rig.
                drawImage(floorArt, dstOffset = IntOffset((cx-r).roundToInt(), (y-d).roundToInt()),
                    dstSize = IntSize((2*r).roundToInt(), (2*d).roundToInt()),
                    colorFilter = floorTint(led), alpha = .68f * (.68f + .32f*ambient),
                    filterQuality = FilterQuality.Medium)
            }
            drawOval(led.copy(if (i == 0) .88f else .48f*ambient),Offset(cx-r,y-d),
                Size(2*r,2*d),style=Stroke(h*(if (i==0) .005f else .003f)))
            drawOval(led.copy(.19f),Offset(cx-r*.986f,y-d*.9f),Size(r*1.972f,d*1.8f),
                style=Stroke(h*.002f))
        }
        if (wide > 0f) {
            repeat(19) { i ->
                val a = i * PI.toFloat()/18
                val p = Offset(cx+deckR*cos(a), deckY+depth*sin(a))
                drawLine(led.copy(.22f*wide),p,Offset(cx+1.7f*deckR*cos(a),h*1.2f),h*.0018f)
            }
        }
        for (s in listOf(-1f,1f)) {
            val x = cx+s*band
            drawRect(Brush.verticalGradient(listOf(led.copy(.42f),Color.Transparent),deckY,deckY+h*.19f),
                Offset(x-h*.013f,deckY),Size(.026f*h,.19f*h))
            uplight(cx + s*chair, seatY-11*unit, 78*unit, led)
        }
        for (s in listOf(-1f,1f)) {
            translate(cx+s*chair,seatY) {
                scale(-s*unit,unit,Offset.Zero) { hotSeat(led) }
            }
            val monitorX = (band + rig)*.5f
            translate(cx + s*monitorX,seatY) {
                scale(s*unit,unit,Offset.Zero) { terminal(led) }
            }
        }
        if (wide < 1f) {
            val top = floor - h*.014f
            drawRect(Brush.verticalGradient(listOf(Color.Transparent,Blackout.copy(.87f*(1-wide)),
                Blackout.copy(.48f*(1-wide))),top,top+.18f*h),Offset(bleed.x,top),Size(full.width,h-top))
        }
    }

    val cycle = if (jackpot) rememberInfiniteTransition(label="rig").animateFloat(
        initialValue=0f, targetValue=1f, animationSpec=infiniteRepeatable(tween(1300,easing=LinearEasing)),
        label="alternating lamps") else null
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val wide = award?.wide ?: 0f
        val w = insets.width(size.width, ladder.roundToPx(), wide)
        val h = size.height
        val beat = cycle?.value ?: 0f
        val t = if (tier) recovery.value else 1f
        val base = lerp(Lighting.EMERALD.line, lights.line, t)
        for (s in listOf(-1f,1f)) {
            repeat(8) { i ->
                val x = w*(.5f+s*(.175f+i*.043f)) - insets.left * wide
                val y = h*(.012f + wide*(.045f + .045f*i/7))
                val lamp = Offset(x,y)
                val chase = award?.chase(i) ?: 0f
                val led = lerp(base, Color(0xFFBDFFD6),chase)
                val power = when {
                    award?.green == true && award.clock.value in 140f..1250f -> .22f + .78f*chase
                    jackpot -> .18f + .82f * (.5f+.5f*cos(2f*PI.toFloat()*beat + i*PI.toFloat() + s*.55f))
                    dark -> .78f - .54f*t
                    else -> .78f
                }
                val beam = Path().apply {
                    moveTo(x,y)
                    lineTo(x-s*w*.18f,h*.61f)
                    lineTo(x-s*w*.042f,h*.61f)
                    close()
                }
                drawPath(beam,Brush.verticalGradient(listOf(led.copy(power*(.14f+.32f*wide)),
                    Color.Transparent),y,h*.61f))
                val r = h*(.038f + .031f*power)
                drawCircle(Brush.radialGradient(listOf(led.copy(power),Color.Transparent),lamp,r),r,lamp)
                drawLine(led.copy(.58f),Offset(x,0f),lamp,h*.002f)
                drawOval(led.copy(power),lamp-Offset(h*.013f,h*.008f),Size(.026f*h,.016f*h))
                drawCircle(White.copy(power),h*.0055f,lamp)
            }
        }
    }
}

private fun DrawScope.uplight(x: Float, y: Float, radius: Float, led: Color) {
    val p = Offset(x,y)
    val cone = Path().apply {
        moveTo(x-radius*.13f,y)
        lineTo(x-radius*.75f,y-radius)
        lineTo(x+radius*.75f,y-radius)
        lineTo(x+radius*.13f,y)
        close()
    }
    drawPath(cone,Brush.verticalGradient(listOf(Color.Transparent,led.copy(.69f)),y-radius,y))
    drawCircle(Brush.radialGradient(listOf(led,led.copy(.22f),Color.Transparent),p,radius),radius,p)
    scale(1f,.13f,p) {
        drawCircle(Brush.radialGradient(listOf(White,led.copy(.64f),Color.Transparent),p,radius*.69f),radius*.69f,p)
    }
}

private fun DrawScope.hotSeat(led: Color) {
    drawOval(Color.Black.copy(.87f),Offset(-25f,-4f),Size(50f,9f))
    drawOval(Nickel,Offset(-19f,-4f),Size(38f,6f))
    drawOval(Blackout,Offset(-16f,-4f),Size(32f,4f))
    drawRect(Nickel,Offset(-4f,-39f),Size(8f,37f))
    drawLine(led,Offset(3f,-32f),Offset(3f,-4f),1f)
    drawLine(Steel,Offset(3f,-19f),Offset(19f,-16f),2f)
    drawLine(White,Offset(13f,-16f),Offset(22f,-16f),1.6f)
    val leather = Color(0xFF10152B)
    drawLine(led,Offset(-14f,-36f),Offset(-21f,-74f),11f,StrokeCap.Round)
    drawLine(leather,Offset(-13f,-36f),Offset(-20f,-74f),9f,StrokeCap.Round)
    drawLine(Color(0xFF555B71),Offset(-14f,-45f),Offset(-18f,-70f),1.5f,StrokeCap.Round)
    drawRoundRect(Steel,Offset(-17f,-43f),Size(37f,10f),CornerRadius(5f))
    drawRoundRect(leather,Offset(-16f,-45f),Size(35f,10f),CornerRadius(5f))
    drawLine(Steel,Offset(-6f,-39f),Offset(-9f,-53f),2.4f)
    drawLine(Blackout,Offset(-13f,-55f),Offset(14f,-55f),4f,StrokeCap.Round)
    drawLine(White,Offset(-13f,-56f),Offset(14f,-56f),1.1f)
}

private fun DrawScope.terminal(led: Color) {
    drawOval(Nickel,Offset(-14f,-4f),Size(28f,6f))
    drawRect(Nickel,Offset(-6f,-43f),Size(12f,41f))
    drawRect(Blackout,Offset(-4f,-43f),Size(8f,40f))
    repeat(11) { i -> drawRect(led,Offset(-2.4f,-39f+i*3.25f),Size(4.8f,2.6f)) }
    drawLine(Steel,Offset(0f,-42f),Offset(5f,-49f),5f,StrokeCap.Round)
    // The luminous face of each tilted screen points outwards to the corresponding chair.
    polygon(Blackout,-11f,-62f,7f,-66f,16f,-47f,-4f,-42f)
    polygon(led,-6f,-61f,8f,-65f,16f,-47f,2f,-44f)
    polygon(Color(0xFF111832),-4f,-60f,7f,-63f,14f,-48f,3f,-46f)
    drawLine(White,Offset(-9f,-62f),Offset(8f,-66f),1.2f)
    repeat(3) { i -> drawLine(led,Offset(1f+i*1.4f,-57f+3*i),Offset(7f+i*1.4f,-58f+3*i),1f) }
}
