package vn.group25.dinhtrithuc

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider

// Device regression check. Only earlier questions are skipped. Let the real audio
// callbacks drive final answer, correct answer and Move To without manual advances.
class CallCheck : Instrumentation() {
    private lateinit var studio: Studio
    private var audioOnly = false
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        audioOnly = arguments?.getString("audioOnly") == "true"
        start()
    }

    private fun waitFor(label: String, timeout: Long, predicate: Studio.() -> Boolean): Long {
        val start = SystemClock.elapsedRealtime()
        do {
            if (studio.predicate()) {
                val ms = SystemClock.elapsedRealtime() - start
                Log.i("QuizCheck", "$label after ${ms}ms")
                return ms
            }
            SystemClock.sleep(50)
        } while (SystemClock.elapsedRealtime() - start < timeout)
        error("Timeout waiting for $label at ${studio.game.phase} / ${studio.elapsed}")
    }

    override fun onStart() {
        val activity = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        runOnMainSync {
            studio = ViewModelProvider(activity)[Studio::class.java]
            with(studio) {
                if (game.phase == Phase.INTRO) next()
                repeat(3) { next() }
                repeat(5) {
                    choose(game.question.correct)
                    next()
                    next()
                    if (game.phase == Phase.MOVE) next()
                }
                check(game.number == 6 && game.phase == Phase.ASK)
            }
        }
        SystemClock.sleep(5000)
        runOnMainSync { studio.choose(studio.game.question.correct); studio.next() }
        val lock = waitFor("Q6 Final Answer", 38000) { game.phase == Phase.REVEAL }
        val correct = waitFor("Q6 Correct Answer", 23000) { game.phase == Phase.MOVE }
        check(lock >= 17800 && correct >= 5900) { "Audio ended early, lock=$lock correct=$correct" }
        if (!audioOnly) {
            waitFor("Q7", 30000) { game.phase == Phase.ASK }
            for (help in listOf(Help.FRIEND, Help.WISE)) {
                runOnMainSync { studio.use(help) }
                waitFor("$help ping", 6000) { game.phase == Phase.HELP }
                waitFor("$help conversation", 16000) { dialogue.isNotEmpty() }
                waitFor("$help result", 36000) { canClose }
                check(studio.dialogue.size == 3)
                runOnMainSync { studio.next() }
                check(studio.game.phase == Phase.ASK && help in studio.game.used)
                SystemClock.sleep(1200)
            }
        }
        finish(Activity.RESULT_OK, Bundle().apply { putString("result", "OK lock=$lock correct=$correct") })
    }
}
