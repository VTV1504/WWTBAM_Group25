package vn.group25.dinhtrithuc

import android.os.Looper
import java.util.concurrent.TimeUnit
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LifelineTimerTest {
    @Test fun stalledMainLoopCatchesUpWithoutWaitingForGemmaOrTheAudio() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        studio.setVisible(true)
        for (help in listOf(Help.FRIEND, Help.WISE)) {
            studio.use(help)
            studio.resolvePing()
            // Advance elapsed time without dispatching the periodic timer.
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(help.delayMs.toLong()+1))
            studio.checkCallClock(1, help)
            check(studio.dialogue.size == 1)
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(31))
            studio.checkCallClock(1, help)
            check(studio.canClose && studio.dialogue.size == 3)
            studio.next()
        }
        studio.setVisible(false)
    }

    // No Compose, player, audio callbacks or model. Run the real ViewModel job.
    @Test fun bothCallsFinishAfterHideAndResumeWithoutAudio() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        fun waitMs(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)
        studio.setVisible(true)
        for (h in listOf(Help.FRIEND, Help.WISE)) {
            studio.use(h)
            waitMs(3100)
            check(studio.game.phase == Phase.HELP && studio.dialogue.isEmpty())
            waitMs(4000)
            studio.setVisible(false)
            val paused = studio.elapsed
            waitMs(60000)
            check(studio.elapsed == paused && studio.dialogue.isEmpty())
            studio.setVisible(true)
            waitMs(h.delayMs - 4000L)
            check(studio.dialogue.size == 1)
            waitMs(30000)
            check(studio.dialogue.size == 3 && !studio.canClose)
            waitMs(1000)
            check(studio.canClose && studio.game.advice!!.votes.all { it == studio.game.question.correct })
            studio.next()
            check(studio.game.phase == Phase.ASK)
        }
        studio.setVisible(false)
    }
}
