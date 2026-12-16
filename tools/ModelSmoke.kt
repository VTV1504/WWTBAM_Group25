import vn.group25.dinhtrithuc.*
import java.io.File

fun main(args: Array<String>) {
    val online = args.firstOrNull().toBoolean()
    val deck = newDeck(File("app/src/main/assets/questions.txt").readLines(), kotlin.random.Random(25))
    QuizAI(File("models/gemma-4-E2B-it.litertlm").absolutePath, File(".tools").absolutePath).use { ai ->
        ai.start()
        val accepted = deck.mapIndexedNotNull { i, q ->
            if (online && i !in listOf(1,5,7,10,12,14)) return@mapIndexedNotNull null
            val article = if (online) Research.search(q, ai.reply(Research.queryPrompt(q))) else null
            if (online && article == null) return@mapIndexedNotNull null
            val raw = ai.reply(article?.prompt(q,i+1) ?: Prompts.compose(q, i+1))
            val result = Prompts.parseQuestion(q, raw, if (online) 0 else i+1)?.takeIf {
                Prompts.verified(it, ai.reply(Prompts.verify(it)))
            }
            println("Q${i+1} ${result != null} | ${article?.title ?: q.text} -> $raw")
            result
        }
        val game = Game(accepted.ifEmpty { deck }, Phase.ASK)
        for (h in listOf(Help.FRIEND, Help.WISE)) {
            val state = game.use(h)
            val remarks = mutableListOf<String>()
            repeat(3) {
                val start = System.nanoTime()
                remarks += ai.reply(state.dialoguePrompt(it,remarks))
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
