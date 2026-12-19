package vn.group25.dinhtrithuc

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

// A timer tick, a new draft or a dialog keeps the stage in place.
internal val Phase.scene: Phase get() = when (this) {
    Phase.MOVE, Phase.PING, Phase.WALK_REVEAL, Phase.CONFIRM, Phase.WALK, Phase.HELP, Phase.LOCKED, Phase.REVEAL -> Phase.ASK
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

// The Q1–4 clip runs for 2.04 s. Fit the same sequence into that shorter track.
internal const val PRIZE_START = 1480
internal const val PRIZE_HOLD = PRIZE_START + 950
internal const val PRIZE_EXIT = PRIZE_HOLD + 2000
internal const val AWARD_END = PRIZE_EXIT + 490

internal class AwardMotion(val clock: State<Float>, number: Int) {
    val jackpot = number == 15
    private fun progress(start: Int, duration: Int) =
        ((clock.value - start) / duration).coerceIn(0f, 1f)
    val green by derivedStateOf { number in 5..14 || (!jackpot && clock.value < PRIZE_EXIT) }
    val yellow by derivedStateOf { clock.value < 1250 && (clock.value / 220).toInt() % 2 == 1 }
    fun chase(index: Int): Float {
        if (jackpot) return 0f
        val t = clock.value - 140 - (7 - index) * 95
        return (1f - kotlin.math.abs(t - 210f) / 210f).coerceIn(0f,1f)
    }
    val exit get() = FastOutSlowInEasing.transform(progress(1100, 380))
    val prize get() = LinearOutSlowInEasing.transform(progress(PRIZE_START, if (jackpot) 1700 else 950))
    val fade get() = if (jackpot) 0f else FastOutSlowInEasing.transform(progress(PRIZE_EXIT, 490))
    val tree get() = if (jackpot) FastOutSlowInEasing.transform(progress(3160, 760)) else 0f
    val wide by derivedStateOf { if (jackpot) FastOutSlowInEasing.transform(progress(3160, 1660)) else 0f }
    val showingPrize by derivedStateOf { clock.value >= PRIZE_START }
    val ready by derivedStateOf { clock.value >= if (jackpot) 4820 else AWARD_END }
    val treeGone by derivedStateOf { tree >= 1f }
}

@Composable
internal fun rememberAward(g: Game): AwardMotion? {
    val final = g.finish == Finish.JACKPOT
    if (!final && (g.phase != Phase.REVEAL || !g.correct)) return null
    val duration = if (g.number == 15) 4820 else AWARD_END
    val clock = remember(g.number, final) { Animatable(if (final) duration.toFloat() else 0f) }
    LaunchedEffect(clock) {
        val playbackMs = if (g.number <= 4) 2040 else duration
        if (!final) clock.animateTo(duration.toFloat(), tween(playbackMs, easing = LinearEasing))
    }
    return remember(clock) { AwardMotion(clock.asState(), g.number) }
}

internal fun Modifier.retreat(award: AwardMotion?): Modifier =
    if (award == null) this else graphicsLayer {
        val p = award.exit
        alpha = 1f - p*p
        scaleX = 1f - .94f * p
        scaleY = scaleX
        translationY = -size.height * .38f * p
    }
