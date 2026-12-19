package vn.group25.dinhtrithuc

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider

// Exercise real player transitions on a device. Inspect the QuizAudio log for playback
// progress and underruns. No model download, saved-game changes or manual taps needed.
class SoundCheck : Instrumentation() {
    private lateinit var studio: Studio
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    private fun step(ms: Long, action: Studio.() -> Unit) {
        runOnMainSync { studio.action() }
        SystemClock.sleep(ms)
    }

    private fun jump(number: Int) = step(5000) {
        reset()
        repeat(3) { next() }
        repeat(number - 1) {
            choose(game.question.correct)
            next()
            if (game.phase == Phase.LOCKED) next()
            next()
            if (game.phase == Phase.MOVE) next()
        }
        check(game.number == number && game.phase == Phase.ASK)
    }

    private fun awaitEnd(reason: Finish) {
        val deadline = SystemClock.elapsedRealtime() + 42000
        while (studio.game.phase != Phase.END && SystemClock.elapsedRealtime() < deadline)
            SystemClock.sleep(100)
        check(studio.game.finish == reason) { "Expected $reason, got ${studio.game.phase}" }
        SystemClock.sleep(16500)
        check(studio.game.finish == reason)
    }

    override fun onStart() {
        val activity = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        runOnMainSync { studio = ViewModelProvider(activity)[Studio::class.java] }
        // Let the safety-net music lead into Move To without skipping either cue.
        for (milestone in listOf(5, 10)) {
            jump(milestone)
            step(200) {
                choose(game.question.correct)
                next()
                if (game.phase == Phase.LOCKED) next()
            }
            val deadline = SystemClock.elapsedRealtime() + 30000
            while (studio.game.phase == Phase.REVEAL && SystemClock.elapsedRealtime() < deadline)
                SystemClock.sleep(50)
            check(studio.game.phase == Phase.MOVE)
            var sawIntermediate = false
            while (studio.game.phase == Phase.MOVE && SystemClock.elapsedRealtime() < deadline) {
                val progress = studio.moveProgress.value
                if (progress > 0f && progress < 1f) sawIntermediate = true
                if (progress == 1f) break
                SystemClock.sleep(40)
            }
            check(sawIntermediate && studio.moveProgress.value == 1f)
            step(1500) { if (game.phase == Phase.MOVE) next() }
        }
        for (n in 11..15) {
            step(2100) {
                check(game.number == n && game.phase == Phase.ASK)
                choose(game.question.correct)
                next()
            }
            step(2300) { if (game.phase == Phase.LOCKED) next() }
            if (n < 15) {
                step(2000) { if (game.phase == Phase.REVEAL) next() }
                step(3500) { if (game.phase == Phase.MOVE) next() }
            }
        }
        awaitEnd(Finish.JACKPOT)
        jump(12)
        step(1300) { choose((game.question.correct + 1) % 4); next() }
        step(500) { if (game.phase == Phase.LOCKED) next() }
        awaitEnd(Finish.LOST)
        jump(14)
        step(500) { walk(); next() }
        awaitEnd(Finish.WALKED)
        step(1000) { reset() }
        finish(Activity.RESULT_OK, Bundle().apply { putString("result", "Three endings reached") })
    }
}
