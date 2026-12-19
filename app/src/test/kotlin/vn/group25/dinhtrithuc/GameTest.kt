package vn.group25.dinhtrithuc

import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GameTest {
    @Test fun webPreparationRetainsVerifiedSlotsAndRequiresAllFifteen() = kotlinx.coroutines.runBlocking {
        val topics = WebTopics.deck(Random(25))
        assertEquals(15, topics.size)
        val deck = WebDeck(topics, QuestionBank(lines))
        val progress = mutableListOf<Int>()
        var current = 0
        var choice = ""
        var outage = true
        suspend fun prepare() = deck.prepare({ title ->
            current = deck.count
            choice = title
            if (outage && current > 1) null else Article(title,"The distinctive detail is number $current.")
        }, { prompt ->
            if (prompt.startsWith("Solve")) prompt.lines().single { it.endsWith(". $choice") }.take(1) else {
                assertTrue(prompt.contains(Prompts.difficulty(current+1)))
                val example = prompt.substringAfter("Style and difficulty only: ").substringBefore(" Answer:")
                val source = lines.single { it.split('|')[1] == example }
                assertEquals(current/5, (source.substringBefore('|').toInt()-1)/5)
                "Which choice has distinctive detail number $current?"
            }
        }) { progress.add(it) }
        assertNotNull(prepare())
        assertEquals(2,deck.count)
        assertNull(deck.complete())
        outage = false
        assertNull(prepare())
        assertEquals((1..15).toList(),progress)
        deck.complete()!!.forEachIndexed { i,q ->
            assertEquals(q.options[q.correct],deck.article(i)?.title)
            assertTrue(q.text.endsWith(" $i?"))
        }
    }

    @Test fun webDialogueUsesFactsAndRespondsToPreviousSpeaker() {
        val article = Article("Mars","A planet with iron oxide on its surface.")
        val q = Question("Which planet has a reddish surface?", listOf("Mars","Venus","Saturn","Jupiter"),0)
        for (help in listOf(Help.FRIEND,Help.WISE)) {
            val call = Game(listOf(q),Phase.ASK).use(help)
            val prompt = call.dialoguePrompt(1,listOf("Think of rust."),article)
            assertTrue(prompt.contains(article.excerpt))
            assertTrue(prompt.contains("Think of rust."))
            assertTrue(prompt.contains("Correct: Mars"))
            assertEquals("It is the fourth planet.",call.webRemark("Mars is the fourth planet.",0))
            assertNull(call.webRemark("Venus is the fourth planet.",0))
        }
        assertNull(article.candidate(q,"Which planet has iron oxide like Mars?"))
        assertNull(article.candidate(q,"Which planet has 42 rings?"))
        assertNull(article.candidate(q,"What year was iron oxide found on the planet?"))
    }

    @Test fun jackpotKeepsGoldLightingAndBannerThroughWideShot() {
        val clock = androidx.compose.runtime.mutableStateOf(0f)
        val award = AwardMotion(clock,15)
        for (t in listOf(0f,210f,875f,3180f,4820f)) {
            clock.value = t
            assertFalse(award.green)
            assertTrue((0..7).all { award.chase(it) == 0f })
            assertEquals(0f,award.fade,0f)
        }
        assertTrue(award.ready && award.showingPrize && award.treeGone)
    }

    @Test fun greenOutlastsPrizeUntilMoveOnQuestionsFiveThroughFourteen() {
        val clock = androidx.compose.runtime.mutableStateOf(AWARD_END.toFloat())
        for (number in 1..15) {
            val award = AwardMotion(clock, number)
            assertEquals(number in 5..14, award.green)
            assertEquals(number == 15, award.jackpot)
        }
    }

    @Test fun earlyAwardClockRestoresLightsAndDismissesThePrize() {
        val time = androidx.compose.runtime.mutableStateOf(0f)
        val award = AwardMotion(time,4)
        time.value = 350f
        assertTrue(award.green && award.chase(7) > award.chase(0))
        time.value = 1015f
        assertTrue(award.chase(0) > award.chase(7))
        time.value = 1600f
        assertTrue(award.green && award.showingPrize && !award.ready)
        time.value = 2430f
        assertEquals(1f,award.prize,0.001f)
        time.value = 4429f
        assertTrue(award.green && award.fade == 0f)
        time.value = 4430f
        assertFalse(award.green)
        time.value = 4920f
        assertTrue(award.ready && award.fade == 1f)
    }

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
        for (rate in listOf(44100, 48000)) for (capacity in listOf(44,52)) {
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
        assertEquals(600, lines.size)
        val rows = lines.map { it.split('|') }.associateBy { it[1] }
        assertEquals(600, rows.size)
        assertEquals(mapOf(0 to 200,1 to 200,2 to 200), rows.values.groupingBy { (it[0].toInt()-1)/5 }.eachCount())
        lines.forEach {
            val columns = it.split('|')
            assertEquals(6, columns.size)
            Question(columns[1], columns.drop(2), 0)
        }
        val bank = QuestionBank(lines)
        val random = Random(1504)
        val seen = mutableSetOf<String>()
        val positions = List(15) { mutableSetOf<Int>() }
        repeat(600) {
            val deck = bank.draw(random)
            assertEquals(15, deck.map { it.text }.distinct().size)
            deck.forEachIndexed { index, q ->
                seen.add(q.text)
                val row = rows.getValue(q.text)
                positions[index].add(row[0].toInt())
                assertEquals(index/5, (row[0].toInt()-1)/5)
                assertEquals(row[2],q.options[q.correct])
                assertEquals(row.drop(2).toSet(),q.options.toSet())
            }
        }
        assertEquals(600, seen.size)
        assertTrue(positions.all { it.size == 5 })
    }

    @Test fun audioRetriesStallsAndErrorsWithoutSkippingHealthyLoops() {
        val recovery = PlaybackRecovery()
        repeat(3) { assertEquals(Recovery.WAIT, recovery.check(0, false)) }
        assertEquals(Recovery.RETRY, recovery.check(0, false))
        assertEquals(Recovery.RETRY, recovery.check(0, true))
        assertEquals(Recovery.FAILED, recovery.check(0, true))
        val loop = PlaybackRecovery()
        assertEquals(Recovery.RETRY, loop.check(0, true))
        for (position in listOf(1000L, 2000L, 0L, 1000L, 2000L))
            assertEquals(Recovery.WAIT, loop.check(position, false))
        repeat(2) { assertEquals(Recovery.RETRY, loop.check(2000, true)) }
    }

    @Test fun payoutsAndTransitions() {
        val ending = Soundtrack.Mix(null, "Others/Session End.mp3")
        var game = start
        for (n in 1..15) {
            assertEquals(n, game.number)
            assertEquals(Phase.ASK, game.phase)
            val stopped = game.walk().next()
            assertEquals(Phase.WALK_REVEAL,stopped.phase)
            assertEquals(Finish.WALKED,stopped.next().finish)
            assertEquals(ending, Soundtrack.mix(stopped.next()))
            assertEquals(n-1, stopped.next().paid)
            assertEquals(Phase.ASK,Phase.MOVE.scene)
            assertEquals(game, game.walk().cancel())
            val wrong = (game.question.correct+1)%4
            assertEquals(game, game.select(wrong).cancel())
            var lost = game.select(wrong).next()
            if (n > 5) lost = lost.next()
            assertEquals(Phase.REVEAL, lost.phase)
            assertEquals(Finish.LOST, lost.next().finish)
            assertEquals(ending, Soundtrack.mix(lost.next()))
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
        assertEquals(ending, Soundtrack.mix(game))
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
        assertNull(Prompts.parseQuestion(seed,clue,3))
        assertEquals(seed.options, Prompts.parseQuestion(seed,"How many days make up a week?",3)!!.options)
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
            routed += Soundtrack.track(g.walk().next())!!
            for (h in Help.entries) {
                val ping = g.ping(h)
                assertEquals(Phase.PING,ping.phase)
                assertEquals(g.removed,ping.removed)
                assertEquals(Phase.HELP,ping.resolvePing().phase)
                routed += Soundtrack.track(ping)!!
                routed += Soundtrack.track(g.use(h))!!
            }
        }
        listOf(Phase.HOME,Phase.RULES,Phase.LOADING,Phase.END).forEach { routed += Soundtrack.track(start.copy(phase=it))!! }
        assertEquals(files,routed)
    }
}
