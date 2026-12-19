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

    @Test fun sharedStageArtContainsOnlyTheSampledRegions() {
        val images = StageImages(ui.activity.resources)
        check(images.sky.width == 560 && images.sky.height == 1080)
        check(images.emblem.width == 468 && images.emblem.height == 468)
        check(images.icons.width == 472 && images.icons.height == 71)
        check(images.floor.width == 1254 && images.floor.height == 448)
        check(images.straps === images.straps)
    }

    private fun checkQuestionHeader(number: Int) {
        ui.onNodeWithText("Question $number / 15").assertIsDisplayed()
        for (text in listOf("Question bank", "Local fallback", "Gemma 4", "Wikipedia", "Wiki ·")) {
            ui.onNodeWithText(text, substring = true).assertDoesNotExist()
        }
    }

    private fun checkWinnings(amount: String) {
        ui.onNodeWithText("TOTAL WINNINGS").assertIsDisplayed()
        ui.onNodeWithText(amount).assertIsDisplayed()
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

    @Test fun moneyTreeMovesOneRowAcrossBothSafetyNets() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        fun reveal() {
            studio.choose(studio.game.question.correct)
            studio.next()
            if (studio.game.phase == Phase.LOCKED) studio.next()
        }
        showGame(studio)
        fun markerY() = ui.onNodeWithTag("money-tree-marker").fetchSemanticsNode().positionInRoot.y
        for (n in 1..10) {
            ui.runOnIdle { reveal() }
            if (n == 1 || n == 5 || n == 10) {
                ui.waitForIdle()
                ui.mainClock.autoAdvance = false
                val start = markerY()
                ui.runOnIdle { studio.next() }
                ui.mainClock.advanceTimeByFrame()
                ui.waitForIdle()
                ui.mainClock.advanceTimeBy(280)
                val midway = markerY()
                if (n == 5) shot("tree-moving")
                ui.mainClock.advanceTimeBy(550)
                val end = markerY()
                check(start > midway && midway > end) { "Marker: $start -> $midway -> $end" }
                val row = ui.onNodeWithTag("money-tree-marker").fetchSemanticsNode().size.height
                check(kotlin.math.abs(start - end - row) <= 1f)
                ui.mainClock.autoAdvance = true
            } else ui.runOnIdle { studio.next() }
            if (n >= 5) ui.runOnIdle { studio.next() }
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
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        ui.runOnIdle { win() }
        ui.mainClock.advanceTimeByFrame()
        ui.waitForIdle()
        ui.mainClock.advanceTimeBy(255)
        shot("correct-flash")
        ui.mainClock.advanceTimeBy(970)
        shot("prize")
        ui.mainClock.advanceTimeBy(2200)
        ui.mainClock.autoAdvance = true
        shot("prize-out")
        ui.onNodeWithText(studio.game.question.text).assertDoesNotExist()
        ui.onNodeWithText("Correct!").assertIsDisplayed()
        ui.onNodeWithText("Continue").assertDoesNotExist()
        for (n in 2..15) {
            ui.runOnIdle {
                studio.effectEnded(Phase.REVEAL,n-1,null)
                studio.effectEnded(Phase.REVEAL,n-1,null)
                check(studio.game.number == n)
            }
            if (n >= 6) {
                val atStake = stakes(n)
                ui.onNodeWithText("Gain ${dollars(atStake.gain)}").assertIsDisplayed()
                ui.onNodeWithText("Lose ${dollars(atStake.loss)}").assertIsDisplayed()
                check(studio.moveProgress.value == 0f)
                if (n == 6 || n == 11) shot("move$n-waiting")
                ui.runOnIdle {
                    studio.updateMove(n - 1, 2000)
                    check(studio.moveProgress.value == 0f)
                    studio.updateMove(n, 1000)
                    studio.updateMove(n, 100)
                    check(studio.moveProgress.value == .5f)
                }
                if (n == 6 || n == 11) shot("move$n-half")
                // Skip Q7 halfway through its music, then ignore its late callback.
                if (n != 7) ui.runOnIdle {
                    studio.updateMove(n, 2400)
                    check(studio.moveProgress.value == 1f)
                }
                if (n == 6 || n == 11 || n == 15) shot("stakes$n")
                ui.runOnIdle { studio.next() }
                if (n == 7) ui.runOnIdle {
                    studio.updateMove(n, 2000)
                    check(studio.moveProgress.value == .5f)
                }
            }
            if (n == 15) break
            ui.runOnIdle { win() }
            if (n == 5 || n == 10) shot("safety$n")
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
        shot("gold-reveal")
        ui.mainClock.advanceTimeBy(550)
        shot("retreat")
        ui.onNodeWithText("MILLIONAIRE").assertDoesNotExist()
        ui.mainClock.advanceTimeBy(1680)
        shot("millionaire")
        ui.onNodeWithText("MILLIONAIRE").assertIsDisplayed()
        ui.onNodeWithText("Continue").assertDoesNotExist()
        ui.mainClock.advanceTimeBy(640)
        shot("tree-exit")
        ui.mainClock.advanceTimeBy(1750)
        shot("wide")
        ui.onNodeWithText("MILLIONAIRE").assertIsDisplayed()
        ui.onNodeWithText("Continue").assertDoesNotExist()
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
        ui.runOnIdle { studio.use(Help.HALF); studio.resolvePing() }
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

    @Test fun bothCallsSurviveFrozenAudio() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        showGame(studio)
        for (h in listOf(Help.FRIEND,Help.WISE)) {
            ui.runOnIdle {
                studio.use(h)
                studio.advanceLifeline(2999)
                check(studio.game.phase == Phase.PING)
                studio.advanceLifeline(3000)
                studio.advanceLifeline(5000)
                studio.effectEnded(Phase.HELP,1,h)
            }
            ui.onNodeWithText("Dialing...").assertIsDisplayed()
            ui.runOnIdle { studio.advanceLifeline(h.delayMs) }
            ui.onNodeWithText("Dialing...").assertDoesNotExist()
            ui.onNodeWithText(if (h==Help.WISE) "Expert 1 ·" else "Friend ·",substring=true).assertIsDisplayed()
            ui.runOnIdle {
                studio.advanceLifeline(h.delayMs+30000)
                check(studio.dialogue.size == 3 && !studio.canClose)
                studio.advanceLifeline(h.reportMs)
            }
            ui.onNodeWithText("Final answer:",substring=true).assertIsDisplayed()
            ui.onNodeWithText("Continue").performClick()
        }
    }

    @Test fun callsHaveAnExitEvenWithNoTimerOrAudioCallbacks() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        showGame(studio)
        for (h in listOf(Help.FRIEND, Help.WISE)) {
            ui.onNodeWithContentDescription(h.label).performClick()
            ui.runOnIdle {
                studio.resolvePing()
                if (h == Help.WISE) studio.tick(h.delayMs + 25000)
            }
            ui.onNodeWithText("End call").assertIsDisplayed().performClick()
            ui.runOnIdle {
                studio.effectEnded(Phase.HELP, 1, h)
                studio.checkCallClock(1, h)
                check(studio.game.phase == Phase.ASK && h in studio.game.used)
            }
        }
    }

    @Test fun backEndsEitherCallDuringDialing() {
        val studio = Studio(RuntimeEnvironment.getApplication())
        repeat(4) { studio.next() }
        showGame(studio)
        for (h in listOf(Help.FRIEND,Help.WISE)) {
            ui.onNodeWithContentDescription(h.label).performClick()
            ui.runOnIdle { studio.effectEnded(Phase.PING,1,h) }
            ui.onNodeWithText("Dialing...").assertIsDisplayed()
            ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
            ui.onNodeWithText("Dialing...").assertDoesNotExist()
            check(studio.game.phase == Phase.ASK && h in studio.game.used)
        }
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
                check(studio.game.phase == Phase.PING && !studio.canClose)
                studio.resolvePing()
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
                studio.tick(h.delayMs + if (h==Help.POLL) 10000 else 9999)
            }
            if (h==Help.POLL) ui.onNodeWithText("Poll The Audience").assertIsDisplayed()
            ui.runOnIdle {
                studio.tick(h.delayMs+10000)
                if (h != Help.POLL) {
                    check(studio.dialogue.size == 2)
                    studio.tick(h.delayMs+20000)
                    check(studio.dialogue.size == 3)
                }
                studio.tick(h.delayMs+if(h == Help.POLL) 15999 else 21000)
                check(!studio.canClose)
            }
            shot(h.name)
            ui.runOnIdle {
                studio.tick(h.reportMs-1)
                check(!studio.canClose)
                studio.tick(h.reportMs)
                check(studio.canClose)
                val votes = studio.game.advice!!.votes
                val right = studio.game.question.correct
                if (h == Help.POLL) check(votes.sum()==100 && votes.indices.maxBy { votes[it] }==right)
                else check(votes.all { it==right })
            }
            shot(h.name+"-result")
            ui.runOnIdle { studio.next() }
        }
        ui.runOnIdle {
            studio.choose((studio.game.question.correct+1)%4)
            studio.next()
        }
        shot("wrong")
        ui.runOnIdle { studio.next() }
        checkWinnings("$0")
        shot("lost")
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
        ui.onNodeWithContentDescription("50:50").performClick()
        ui.onNodeWithText("The kept answers are").assertDoesNotExist()
        ui.runOnIdle { studio.resolvePing() }
        ui.onNodeWithText("The kept answers are").assertIsDisplayed()
        click("Continue")
        ui.onNodeWithContentDescription("Ask The Audience").performClick()
        ui.runOnIdle { studio.resolvePing(); studio.tick(16000); studio.tick(32000) }
        shot("poll")
        click("Continue")
        ui.onNode(hasClickAction() and hasText(studio.game.question.options[studio.game.question.correct])).performClick()
        ui.onNodeWithText("Lock in").performClick()
        checkQuestionHeader(1)
        ui.onNodeWithText("Continue").assertDoesNotExist()
        ui.runOnIdle { studio.effectEnded(Phase.REVEAL,1,null) }
        ui.waitForIdle()
        check(studio.game.number == 2)
        click("Walk away")
        ui.onNodeWithText("Walk away").performClick()
        ui.waitForIdle()
        check(studio.game.phase == Phase.WALK_REVEAL)
        shot("walk-answer")
        click("Continue")
        check(studio.game.paid == 1 && studio.game.phase == Phase.END)
        checkWinnings("$100")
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
        ui.onNodeWithText("Continue").assertDoesNotExist()
        ui.runOnIdle { studio.effectEnded(Phase.REVEAL,15,null) }
        checkWinnings("$1 MILLION")
        shot("jackpot")
    }
}
