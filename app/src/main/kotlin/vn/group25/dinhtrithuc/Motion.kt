package vn.group25.dinhtrithuc

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

// A timer tick, a new draft or a dialog keeps the stage in place.
internal val Phase.scene: Phase get() = when (this) {
    Phase.CONFIRM, Phase.WALK, Phase.HELP, Phase.LOCKED, Phase.REVEAL -> Phase.ASK
    else -> this
}

@Composable
internal fun Modifier.enterScene(scene: Phase): Modifier {
    if (scene == Phase.INTRO) return this
    val reveal = remember(scene) { Animatable(0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f, tween(370, easing = LinearOutSlowInEasing)) }
    return graphicsLayer {
        val p = reveal.value
        alpha = p
        if (scene == Phase.RULES) translationX = size.width * .075f * (1 - p)
        else if (scene != Phase.ASK) {
            scaleX = .92f + .08f * p
            scaleY = scaleX
            translationY = size.height * .045f * (1 - p)
        }
    }
}

@Composable
internal fun Modifier.enterPanel(): Modifier {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f, tween(190, easing = LinearOutSlowInEasing)) }
    return graphicsLayer {
        alpha = reveal.value
        scaleX = .93f + .07f * reveal.value
        scaleY = scaleX
    }
}

internal const val ROW_DELAY = 235
internal const val ROW_DURATION = 480
internal const val ENTRANCE_DURATION = 2 * ROW_DELAY + ROW_DURATION

internal fun rowProgress(ms: Float, row: Int) =
    ((ms - row * ROW_DELAY) / ROW_DURATION).coerceIn(0f, 1f)

@Composable
internal fun rememberEntrance(game: Game): State<Float> {
    val time = remember(game.number) {
        Animatable(if (game.phase == Phase.ASK) 0f else ENTRANCE_DURATION.toFloat())
    }
    LaunchedEffect(time) {
        if (time.value == 0f) {
            time.animateTo(ENTRANCE_DURATION.toFloat(), tween(ENTRANCE_DURATION, easing = LinearEasing))
        }
    }
    return time.asState()
}

// Animate both answers together. Layer updates leave text layout and the ladder untouched.
internal fun Modifier.approach(time: State<Float>, row: Int) = graphicsLayer {
    val t = rowProgress(time.value, row)
    val depth = FastOutSlowInEasing.transform(t)
    alpha = (t * 3f).coerceAtMost(1f)
    scaleX = .16f + .84f * depth
    scaleY = scaleX
    translationY = -size.height * .32f * (1f - depth)
    rotationX = 15f * (1f - depth)
}

// One clock for the answer, award, money tree and camera. Keep a visible beat
// for the prize even when a short SFX ends early or the player taps Back.
internal class AwardMotion(val clock: State<Float>, val jackpot: Boolean) {
    private fun progress(start: Int, duration: Int) =
        ((clock.value - start) / duration).coerceIn(0f, 1f)
    val exit get() = FastOutSlowInEasing.transform(progress(460, 390))
    val prize get() = LinearOutSlowInEasing.transform(progress(850, 460))
    val tree get() = if (jackpot) FastOutSlowInEasing.transform(progress(1830, 760)) else 0f
    val wide get() = if (jackpot) FastOutSlowInEasing.transform(progress(1830, 1660)) else 0f
    val showingPrize by derivedStateOf { clock.value >= 850 }
    val ready by derivedStateOf { clock.value >= if (jackpot) 3490 else 1880 }
    val treeGone by derivedStateOf { tree >= 1f }
}

@Composable
internal fun rememberAward(g: Game): AwardMotion? {
    val final = g.finish == Finish.JACKPOT
    if (!final && (g.phase != Phase.REVEAL || !g.correct)) return null
    val duration = if (g.number == 15) 3490 else 1880
    val clock = remember(g.number, final) { Animatable(if (final) duration.toFloat() else 0f) }
    LaunchedEffect(clock) {
        if (!final) clock.animateTo(duration.toFloat(), tween(duration, easing = LinearEasing))
    }
    return remember(clock) { AwardMotion(clock.asState(), g.number == 15) }
}

internal fun Modifier.retreat(award: AwardMotion?): Modifier =
    if (award == null) this else graphicsLayer {
        val p = award.exit
        alpha = 1f - p*p
        scaleX = 1f - .94f * p
        scaleY = scaleX
        translationY = -size.height * .38f * p
    }
