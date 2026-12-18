import vn.group25.dinhtrithuc.*
import java.io.File

suspend fun main(args: Array<String>) {
    val online = args.firstOrNull().toBoolean()
    val bank = QuestionBank(File("app/src/main/assets/questions.txt").readLines())
    val deck = if (online) WebTopics.deck(kotlin.random.Random(25)) else bank.draw(kotlin.random.Random(25))
    QuizAI(File("models/gemma-4-E2B-it.litertlm").absolutePath, File(".tools").absolutePath).use { ai ->
        ai.start()
        val web = if (online) WebDeck(deck, bank) else null
        val accepted = if (web != null) {
            val start = System.nanoTime()
            val problem = web.prepare({ title -> runCatching { Research.lookup(title) }.getOrNull().also { println("Topic $title found=${it != null}") } }, { ai.reply(it).also { line -> println("Draft $line") } }) {
                println("Verified $it/15 after ${(System.nanoTime()-start)/1000000} ms")
            }
            checkNotNull(web.complete()) { problem.orEmpty() }.onEach { println(it.text+" -> "+it.options[it.correct]) }
        } else deck.mapIndexedNotNull { i, q ->
            val raw = ai.reply(Prompts.compose(q, i+1))
            val result = Prompts.parseQuestion(q,raw,i+1)?.takeIf { Prompts.verified(it, ai.reply(Prompts.verify(it))) }
            println("Q${i+1} ${result != null} | ${q.text} -> $raw")
            result
        }
        val game = Game(accepted.ifEmpty { deck }, Phase.ASK)
        for (h in listOf(Help.FRIEND, Help.WISE)) {
            val state = game.use(h)
            val remarks = mutableListOf<String>()
            repeat(3) {
                val start = System.nanoTime()
                val raw = ai.reply(state.dialoguePrompt(it,remarks,web?.article(0)),52)
                remarks += if (online) state.webRemark(raw,it) ?: state.hintLine(it) else raw
                println("$h ${(System.nanoTime()-start)/1000000} ms | ${remarks.last()}")
                check(remarks.last().isNotBlank())
            }
        }
        val state = game.use(Help.POLL)
        val poll = ai.reply(Prompts.ask(state))
        val advice = Prompts.parseAdvice(state, poll) ?: state.fallback()
        println("POLL: $poll => $advice")
        check(advice.votes.sum() == 100 && advice.votes.indices.maxBy { advice.votes[it] } == game.question.correct)
        check(accepted.isNotEmpty())
    }
}
