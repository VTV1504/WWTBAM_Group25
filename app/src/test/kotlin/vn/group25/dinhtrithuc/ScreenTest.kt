package vn.group25.dinhtrithuc

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w800dp-h400dp-land-hdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private fun checkQuestionHeader(number: Int) {
        ui.onNodeWithText("Question $number / 15").assertIsDisplayed()
        for (text in listOf("Question bank", "Local fallback", "Gemma 4", "Wikipedia", "Wiki ·")) {
            ui.onNodeWithText(text, substring = true).assertDoesNotExist()
        }
    }

    private fun shot(name: String) {
        val bitmap = ui.runOnIdle {
            val view = ui.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                view.draw(Canvas(it))
            }
        }
        val output = File("build/screens/$name.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun showGame(studio: Studio, onQuit: () -> Unit = { error("Unexpected Quit") }) {
        ui.setContent { App(studio, media = false, onQuit = onQuit) }
    }

    @Test fun quitRequestsExitWithoutRestartingIntro() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        var exits = 0
        showGame(studio) { exits++ }
        ui.onNodeWithText("Skip intro").performClick()
        ui.onNodeWithText("Quit").performClick()
        ui.runOnIdle {
            check(exits == 1)
            check(studio.game.phase == Phase.HOME)
        }
    }

    @Test fun awardAfterCorrectAndStakesAtEachMilestone() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        showGame(studio)
        fun win() {
            studio.choose(studio.game.question.correct)
            studio.next()
            if (studio.game.phase == Phase.LOCKED) studio.next()
        }
        ui.runOnIdle { win() }
        ui.waitForIdle()
        shot("prize")
        ui.onNodeWithText(studio.game.question.text).assertDoesNotExist()
        ui.onNodeWithText("Correct!").assertIsDisplayed()
        for (n in 2..15) {
            ui.runOnIdle { studio.next() }
            if (n >= 6) {
                val atStake = stakes(n)
                ui.onNodeWithText("Gain ${dollars(atStake.gain)}").assertIsDisplayed()
                ui.onNodeWithText("Lose ${dollars(atStake.loss)}").assertIsDisplayed()
                if (n == 6 || n == 11 || n == 15) shot("stakes$n")
                ui.runOnIdle { studio.next() }
            }
            if (n == 15) break
            ui.runOnIdle { win() }
        }
        ui.runOnIdle {
            studio.choose(studio.game.question.correct)
            studio.next()
        }
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        ui.runOnIdle { studio.next() }
        ui.mainClock.advanceTimeByFrame()
        ui.waitForIdle()
        ui.mainClock.advanceTimeBy(690)
        shot("retreat")
        ui.onNodeWithText("MILLIONAIRE").assertDoesNotExist()
        ui.mainClock.advanceTimeBy(840)
        shot("millionaire")
        ui.onNodeWithText("MILLIONAIRE").assertIsDisplayed()
        ui.onNodeWithText("Continue").assertDoesNotExist()
        ui.mainClock.advanceTimeBy(740)
        shot("tree-exit")
        ui.mainClock.advanceTimeBy(1500)
        shot("wide")
        ui.onNodeWithText("Continue").assertIsDisplayed()
        ui.onNodeWithText("$250,000").assertDoesNotExist()
        ui.mainClock.advanceTimeBy(650)
        shot("lights")
        ui.mainClock.autoAdvance = true
    }

    @Test fun rowsArriveInOrderOncePerQuestion() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        studio.next()
        if (studio.tutorial) studio.toggle()
        studio.play(false)
        showGame(studio)
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        fun option(index: Int) = ui.onNode(hasClickAction() and hasText(studio.game.question.options[index]))
        // Flush the subcomposition and layout of the new scene before timing its first frame.
        fun composeScene() {
            ui.mainClock.advanceTimeByFrame()
            ui.waitForIdle()
            ui.mainClock.advanceTimeByFrame()
            ui.waitForIdle()
        }
        ui.runOnIdle { studio.next() }
        composeScene()
        ui.mainClock.advanceTimeBy(420)
        shot("enter-question")
        option(0).assertDoesNotExist()
        option(2).assertDoesNotExist()
        ui.mainClock.advanceTimeBy(400)
        shot("enter-answers")
        option(0).assertExists()
        option(2).assertDoesNotExist()
        ui.mainClock.advanceTimeBy(240)
        option(2).assertExists()
        ui.runOnIdle { studio.use(Help.HALF) }
        composeScene()
        ui.mainClock.advanceTimeBy(250)
        ui.runOnIdle { studio.next() }
        composeScene()
        ui.mainClock.advanceTimeBy(60)
        option(studio.game.question.correct).assertExists()
        ui.runOnIdle {
            studio.choose(studio.game.question.correct)
            studio.next()
            studio.next()
        }
        composeScene()
        ui.mainClock.advanceTimeBy(120)
        check(studio.game.number == 2)
        option(0).assertDoesNotExist()
        ui.mainClock.autoAdvance = true
        option(0).assertExists()
    }

    @Test fun lifelineTiming() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        studio.next()
        if (studio.tutorial) studio.toggle()
        studio.play(false)
        check(studio.game.phase == Phase.LOADING)
        showGame(studio)
        shot("loading")
        ui.runOnIdle { studio.next() }
        for (h in listOf(Help.FRIEND,Help.WISE,Help.POLL)) {
            ui.runOnIdle {
                studio.use(h)
                studio.tick(h.delayMs-1)
                studio.cancel()
                check(!studio.canClose && studio.dialogue.isEmpty())
            }
            ui.onNodeWithText(if (h==Help.POLL) "Feeding the question..." else "Dialing...").assertIsDisplayed()
            ui.runOnIdle {
                studio.tick(h.delayMs)
                if (h != Help.POLL) {
                    check(studio.dialogue.single().visible(0,10000) != "…")
                    studio.tick(h.delayMs + 9999)
                    check(studio.dialogue.size == 1)
                }
                studio.tick(h.delayMs+10000)
                if (h != Help.POLL) {
                    check(studio.dialogue.size == 2)
                    studio.tick(h.delayMs+20000)
                    check(studio.dialogue.size == 3)
                }
                studio.tick(h.delayMs+if(h == Help.POLL) 20500 else 29999)
                check(!studio.canClose)
            }
            shot(h.name)
            ui.runOnIdle {
                studio.tick(h.delayMs+30000,h==Help.POLL)
                check(studio.canClose)
                val votes = studio.game.advice!!.votes
                val right = studio.game.question.correct
                if (h == Help.POLL) check(votes.sum()==100 && votes.indices.maxBy { votes[it] }==right)
                else check(votes.all { it==right })
                studio.next()
            }
        }
        ui.runOnIdle {
            studio.choose((studio.game.question.correct+1)%4)
            studio.next()
        }
        shot("wrong")
    }

    @Test fun play() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        showGame(studio)
        fun click(label: String) = ui.onNodeWithText(label, substring = true).performClick()
        click("Skip intro")
        shot("home")
        click("Play Offline")
        shot("rules")
        click("Play")
        ui.runOnIdle { studio.next() }
        checkQuestionHeader(1)
        shot("board")
        click("50:50")
        click("Continue")
        click("Audience")
        ui.runOnIdle { studio.tick(15000); studio.tick(35660,true) }
        shot("poll")
        click("Continue")
        ui.onNode(hasClickAction() and hasText(studio.game.question.options[studio.game.question.correct])).performClick()
        ui.onNodeWithText("Lock in").performClick()
        checkQuestionHeader(1)
        click("Continue")
        ui.waitForIdle()
        check(studio.game.number == 2)
        click("Walk away")
        ui.onNodeWithText("Walk away").performClick()
        ui.waitForIdle()
        check(studio.game.paid == 1 && studio.game.phase == Phase.END)
        shot("end")
    }

    @Test @Config(qualifiers = "w640dp-h320dp-land-mdpi")
    fun compactJackpot() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        showGame(studio)
        repeat(14) { i ->
            if (i == 5) shot("level6")
            ui.runOnIdle {
            studio.choose(studio.game.question.correct)
            studio.next()
            if (studio.game.phase == Phase.LOCKED) studio.next()
            studio.next()
            if (studio.game.phase == Phase.MOVE) studio.next()
            }
        }
        check(studio.game.number == 15)
        shot("level15")
        ui.onNode(hasClickAction() and hasText(studio.game.question.options[studio.game.question.correct])).performClick()
        ui.onNodeWithText("Lock in").performClick()
        ui.onNodeWithText("Show answer").performClick()
        shot("correct")
        ui.onNodeWithText("Continue",substring = true).performClick()
        ui.onNodeWithText("$1 MILLION").assertIsDisplayed()
        shot("jackpot")
    }
}
