package vn.group25.dinhtrithuc

import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GameTest {
    @Test fun changesAreRelativeToWalkingAway() {
        val gains = listOf(500, 1000, 1000, 2000, 5000, 15000, 25000, 50000, 150000, 750000)
        val losses = listOf(0, 500, 1500, 2500, 4500, 0, 15000, 40000, 90000, 240000)
        for (n in 6..15) assertEquals(Stakes(gains[n-6], losses[n-6]), stakes(n))
        assertEquals("$1 MILLION", prizes[15])
    }

    @Test fun englishLetteringAndLoop() {
        val folder = File("src/main/assets/lettering")
        val images = File(folder, "index.txt").readLines().associate {
            it.substringAfter('\t') to File(folder, it.substringBefore('\t'))
        }
        lines.forEach { row ->
            val parts = row.split('|')
            assertTrue(parts[1].endsWith('?'))
            parts.drop(1).filter { it.length > 1 }.forEach { text ->
                assertTrue("Missing artwork for $text",images.getValue(text).length() > 0)
            }
        }
        val gif = File("src/main/res/raw/money_tree.gif")
        assertTrue(gif.readBytes().toString(Charsets.ISO_8859_1).contains("NETSCAPE2.0\u0003\u0001\u0000\u0000"))
        val frames = Regex("\u0021\u00F9\u0004").findAll(gif.readBytes().toString(Charsets.ISO_8859_1))
        assertEquals(120, frames.count())
    }

    private val lines = File("src/main/assets/questions.txt").readLines()
    private val start = Game(newDeck(lines), Phase.ASK)

    @Test fun musicLayersAndTutorial() {
        val lobby = start.copy(phase=Phase.HOME)
        assertEquals(Soundtrack.track(lobby),Soundtrack.track(lobby.next()))
        assertEquals("Others/Welcome The Player.mp3",Soundtrack.track(lobby.next().next()))
        for (n in 1..5) {
            val q = start.copy(number=n)
            assertTrue(Soundtrack.earlyBed(q))
            assertTrue(Soundtrack.earlyBed(q.use(Help.FRIEND)))
            val reveal = q.select(q.question.correct).next()
            assertEquals(n<5,Soundtrack.earlyBed(reveal))
            if (n<5) assertEquals("Q1-Q5/Q1-Q4 Correct Answer.mp3",Soundtrack.track(reveal))
            assertFalse(Soundtrack.earlyBed(q.select((q.question.correct+1)%4).next()))
        }
    }

    @Test fun limitAudioEvenIfTheDeviceAcceptsEveryBufferImmediately() {
        for (rate in listOf(44100, 48000)) for (capacity in listOf(22,32)) {
            val pace = AudioPacer(capacity * 10_000L)
            val bytesPerSecond = rate * 4
            fun feed(nowUs: Long): Int {
                var accepted = 0
                while (pace.canWrite(nowUs)) {
                    pace.written(bytesPerSecond / 100, bytesPerSecond)
                    check(++accepted <= capacity)
                }
                return accepted
            }
            assertEquals(capacity, feed(0))
            pace.setRunning(true, 0)
            repeat(1000) { assertEquals(1, feed((it + 1) * 10_000L)) }
            pace.setRunning(false, 10_000_000)
            assertEquals(0, feed(30_000_000))
            pace.setRunning(true, 30_000_000)
            assertEquals(1, feed(30_010_000))
            assertEquals(capacity, feed(60_000_000))
            pace.flush()
            assertEquals(capacity, feed(60_000_000))
        }
    }

    @Test fun mixHasRoomForBothTracks() {
        val reveal = start.copy(phase = Phase.REVEAL, selected = start.question.correct)
        for (g in Help.entries.map { start.use(it) } + reveal) {
            val mix = Soundtrack.mix(g)
            assertTrue(mix.musicVolume > 0 && mix.effectVolume > 0)
            assertTrue(mix.musicVolume + mix.effectVolume < 1f)
        }
    }

    @Test fun aCallStartsWithAWordAndLeavesTimeToRead() {
        val call = start.use(Help.WISE)
        val line = "I think we should look at the shape."
        val remark = Remark(line, 10000)
        assertEquals("…", remark.visible(9999, 20000))
        assertEquals("I", remark.visible(10000, 20000))
        assertEquals(line, remark.visible(12000, 20000))
        assertNull(call.validRemark("I know it is ${call.question.options[call.question.correct]}."))
        assertNotNull(call.validRemark("I know it is ${call.question.options[call.question.correct]}.", 2))
        assertNull(call.validRemark("I know it is ${call.question.options[(call.question.correct+1)%4]}.", 2))
        assertNull(call.validRemark("How many days are in a month?"))
        assertNull(call.validRemark("An incomplete remark"))
    }

    @Test fun musicSurvivesEffectsAndDialogs() {
        for (n in 1..15) {
            val q = start.copy(number = n)
            val music = Soundtrack.mix(q)
            assertEquals(Soundtrack.Mix(Soundtrack.cue(n), null), music)
            assertEquals(music, Soundtrack.mix(q.walk()))
            assertEquals(music, Soundtrack.mix(q.select(q.question.correct)))
            for (h in Help.entries) {
                val help = q.use(h)
                val mix = Soundtrack.mix(help)
                assertEquals(music.music, mix.music)
                assertEquals(n > 5, mix.pauseMusic)
                assertEquals(Soundtrack.track(help), mix.effect)
                assertEquals(music, Soundtrack.mix(help.next()))
            }
            val reveal = q.copy(phase = Phase.REVEAL, selected = q.question.correct)
            assertEquals(if (n < 5) music.music else null, Soundtrack.mix(reveal).music)
            assertEquals(Soundtrack.result(n, true), Soundtrack.mix(reveal).effect)
        }
    }

    @Test fun onlineEvidenceMustMatch() {
        val q = Question("Which strait connects the Atlantic to the Mediterranean?",
            listOf("Strait of Gibraltar","Malacca","Bering","Bosporus"),0)
        assertTrue(Article("Strait of Gibraltar","Connects the Atlantic Ocean to the Mediterranean").supports(q))
        assertFalse(Article("Atlantic Ocean","An ocean between continents").supports(q))
        val element = Question("Which city gave element number 72 its name?",
            listOf("Copenhagen","Paris","Vienna","Stockholm"),0)
        assertFalse(Article("Lanthanum","An element with atomic number 57").supports(element))
    }

    @Test fun correctChoiceLeadsEvenWithAdverseVotes() {
        val poll = start.use(Help.POLL)
        for (raw in listOf("0,100,0,0","25,25,25,25","1,1,0,1")) {
            val votes = Prompts.parseAdvice(poll,raw)!!.votes
            assertTrue(poll.available.filter { it != poll.question.correct }
                .all { votes[it] < votes[poll.question.correct] })
            assertEquals(100,votes.sum())
        }
    }

    @Test fun bankAndDeck() {
        assertEquals(60, lines.size)
        assertEquals(60, lines.map { it.split('|')[1] }.distinct().size)
        lines.forEach {
            val columns = it.split('|')
            assertEquals(6, columns.size)
            Question(columns[1], columns.drop(2), 0)
        }
        val deck = newDeck(lines)
        assertEquals(15, deck.size)
        deck.forEachIndexed { index, q ->
            assertTrue(lines.any { it.startsWith("${index+1}|${q.text}|${q.options[q.correct]}|") })
        }
    }

    @Test fun payoutsAndTransitions() {
        var game = start
        for (n in 1..15) {
            assertEquals(n, game.number)
            assertEquals(Phase.ASK, game.phase)
            assertEquals(n-1, game.walk().next().paid)
            assertEquals(game, game.walk().cancel())
            val wrong = (game.question.correct+1)%4
            assertEquals(game, game.select(wrong).cancel())
            var lost = game.select(wrong).next()
            if (n > 5) lost = lost.next()
            assertEquals(Phase.REVEAL, lost.phase)
            assertEquals(Finish.LOST, lost.next().finish)
            assertEquals(if (n <= 5) 0 else if (n <= 10) 5 else 10, lost.next().paid)
            game = game.select(game.question.correct).next()
            if (n > 5) {
                assertEquals(Phase.LOCKED, game.phase)
                assertEquals(game, game.select(wrong))
                game = game.next()
            }
            assertEquals(Phase.REVEAL, game.phase)
            game = game.next()
            if (n in 5..14) {
                assertEquals(Phase.MOVE,game.phase)
                game = game.next()
            }
        }
        assertEquals(Finish.JACKPOT, game.finish)
        assertEquals("$1 MILLION",prizes[game.paid])
    }

    @Test fun helpOnceAndNoRemovedAnswers() {
        repeat(50) { seed ->
            val random = Random(seed)
            var game = start.use(Help.HALF, random).next()
            assertEquals(2, game.removed.size)
            assertTrue(game.question.correct in game.available)
            assertEquals(game, game.select(game.removed.first()))
            for (h in listOf(Help.FRIEND,Help.POLL,Help.WISE)) {
                val active = game.use(h)
                val votes = active.fallback(random).votes
                if (h == Help.POLL) {
                    assertEquals(100, votes.sum())
                    assertTrue(active.removed.all { votes[it] == 0 })
                    assertNull(Prompts.parseAdvice(active,"0,0"))
                    val normalized = Prompts.parseAdvice(active,"60,30")!!.votes
                    assertEquals(100, normalized.sum())
                    assertEquals(67, normalized[active.question.correct])
                    assertNotNull(Prompts.parseAdvice(active,"60,40"))
                } else {
                    assertEquals(if (h == Help.WISE) 3 else 1,votes.size)
                    assertTrue(votes.all { it in game.available })
                    assertNull(Prompts.parseAdvice(active,('A'+active.removed.first()).toString().repeat(votes.size)))
                }
                game = active.next()
            }
            game = game.select(game.question.correct).next().next()
            assertTrue(game.removed.isEmpty())
            Help.entries.forEach { assertEquals(game,game.use(it)) }
        }
    }

    @Test fun rejectChangedFacts() {
        val seed = Question("How many days are in a week?",listOf("7","8","9","10"),0)
        assertNull(Prompts.parseQuestion(seed,"How many weeks are in a month?"))
        assertNotNull(Prompts.parseQuestion(seed,"How many days make up a week?"))
        assertFalse(Prompts.verified(seed,"D"))
        assertTrue(Prompts.verified(seed,"A"))
        val clue = "How many years make up a century?|100|10|1000|50"
        val generated = Prompts.parseQuestion(seed,clue,3)!!
        assertEquals("100",generated.options[generated.correct])
        assertNull(Prompts.parseQuestion(seed,clue.replace("1000","100"),3))
    }

    @Test fun soundtrackMatchesEntireArchive() {
        val root = File("../SFX")
        val files = root.walkTopDown().filter { it.isFile }.map { it.relativeTo(root).invariantSeparatorsPath }.toSet()
        val routed = mutableSetOf(Soundtrack.INTRO)
        for (n in 1..15) {
            val g = start.copy(number=n)
            routed += Soundtrack.cue(n)
            routed += Soundtrack.result(n,true)
            routed += Soundtrack.result(n,false)
            if (n > 5) {
                routed += Soundtrack.move(n)
                routed += Soundtrack.lock(n)
            }
            for (h in Help.entries) routed += Soundtrack.track(g.use(h))!!
        }
        listOf(Phase.HOME,Phase.RULES,Phase.LOADING,Phase.END).forEach { routed += Soundtrack.track(start.copy(phase=it))!! }
        assertEquals(files,routed)
    }
}
