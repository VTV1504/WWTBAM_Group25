package vn.group25.dinhtrithuc

import kotlin.random.Random

private val amounts = listOf(0, 100, 200, 300, 400, 500, 1_000, 2_000, 3_000, 5_000,
    10_000, 25_000, 50_000, 100_000, 250_000, 1_000_000)
fun dollars(value: Int) = "$" + String.format(java.util.Locale.US, "%,d", value)
val prizes = amounts.map { if (it == 1_000_000) "$1 MILLION" else dollars(it) }

data class Stakes(val gain: Int, val loss: Int)
fun stakes(number: Int): Stakes {
    require(number in 1..15)
    val held = amounts[number - 1]
    return Stakes(amounts[number] - held, held - amounts[guarantee(number - 1)])
}

fun guarantee(won: Int) = when {
    won >= 10 -> 10
    won >= 5 -> 5
    else -> 0
}

data class Question(val text: String, val options: List<String>, val correct: Int) {
    init {
        require(text.isNotBlank() && options.size == 4 && options.distinct().size == 4)
        require(correct in options.indices && options.none(String::isBlank))
    }
}

class QuestionBank(lines: List<String>) {
    // The number in the file records the source slot, not a fixed slot in a new game.
    private val tiers = List(3) { mutableListOf<Question>() }

    init {
        val seen = mutableSetOf<String>()
        for (line in lines.filter(String::isNotBlank)) {
            val fields = line.split('|').map(String::trim)
            require(fields.size == 6)
            val slot = fields[0].toInt()
            require(slot in 1..15 && seen.add(fields[1].lowercase()))
            val options = fields.drop(2)
            require(options.distinctBy { it.lowercase() }.size == 4)
            tiers[(slot - 1) / 5] += Question(fields[1], options, 0)
        }
        require(tiers.all { it.size >= 5 })
    }

    fun draw(random: Random = Random.Default): List<Question> = tiers.flatMap { tier ->
        tier.shuffled(random).take(5).map { seed ->
            val choices = seed.options.shuffled(random)
            seed.copy(options = choices, correct = choices.indexOf(seed.options[seed.correct]))
        }
    }

    fun contains(text: String) = tiers.any { tier -> tier.any { it.text.equals(text, true) } }
}

fun newDeck(lines: List<String>, random: Random = Random.Default) = QuestionBank(lines).draw(random)

enum class Help(val label: String, val track: String) {
    HALF("50:50", "50-50"), FRIEND("Phone-A-Friend", "Phone-A-Friend"),
    POLL("Ask The Audience", "Ask The Audience"), WISE("Three Wise Men", "Three Wise Men")
}
enum class Phase { INTRO, HOME, RULES, LOADING, MOVE, ASK, CONFIRM, LOCKED, REVEAL, PING, HELP, WALK, WALK_REVEAL, END }
enum class Finish { LOST, WALKED, JACKPOT }
data class Advice(val votes: List<Int>, val ai: Boolean = false)

data class Game(
    val deck: List<Question>,
    val phase: Phase = Phase.INTRO,
    val number: Int = 1,
    val used: Set<Help> = emptySet(),
    val removed: Set<Int> = emptySet(),
    val selected: Int? = null,
    val help: Help? = null,
    val advice: Advice? = null,
    val finish: Finish? = null
) {
    val question get() = deck[number - 1]
    val available get() = question.options.indices.filterNot { it in removed }
    val correct get() = selected == question.correct
    val paid get() = when (finish) {
        Finish.JACKPOT -> 15
        Finish.LOST -> guarantee(number - 1)
        else -> number - 1
    }

    fun next() = when (phase) {
        Phase.INTRO -> copy(phase = Phase.HOME)
        Phase.HOME -> copy(phase = Phase.RULES)
        Phase.RULES -> copy(phase = Phase.LOADING)
        Phase.LOADING, Phase.MOVE -> copy(phase = Phase.ASK)
        Phase.CONFIRM -> copy(phase = if (number <= 5) Phase.REVEAL else Phase.LOCKED)
        Phase.LOCKED -> copy(phase = Phase.REVEAL)
        Phase.REVEAL -> when {
            !correct -> copy(phase = Phase.END, finish = Finish.LOST)
            number == 15 -> copy(phase = Phase.END, finish = Finish.JACKPOT)
            else -> copy(phase = if (number >= 5) Phase.MOVE else Phase.ASK,
                number = number + 1, removed = emptySet(), selected = null)
        }
        Phase.WALK -> copy(phase = Phase.WALK_REVEAL)
        Phase.WALK_REVEAL -> copy(phase = Phase.END, finish = Finish.WALKED)
        Phase.HELP -> copy(phase = Phase.ASK, help = null, advice = null)
        else -> this
    }

    fun select(i: Int) = if (phase == Phase.ASK && i in available)
        copy(phase = Phase.CONFIRM, selected = i) else this

    fun walk() = if (phase == Phase.ASK) copy(phase = Phase.WALK) else this

    fun cancel() = when (phase) {
        Phase.CONFIRM, Phase.WALK -> copy(phase = Phase.ASK, selected = null)
        Phase.RULES -> copy(phase = Phase.HOME)
        Phase.HELP -> next()
        else -> this
    }

    fun ping(h: Help) = if (phase == Phase.ASK && h !in used) copy(phase = Phase.PING, help = h) else this

    fun resolvePing() = if (phase == Phase.PING) copy(phase = Phase.ASK, help = null).use(checkNotNull(help)) else this

    fun use(h: Help, random: Random = Random.Default): Game {
        if (phase != Phase.ASK || h in used) return this
        val eliminated = if (h == Help.HALF)
            available.filter { it != question.correct }.shuffled(random).take(2).toSet() else removed
        return copy(phase = Phase.HELP, used = used + h, removed = eliminated, help = h)
    }

    fun fallback(random: Random = Random.Default): Advice {
        fun pick() = if (random.nextInt(100) < 94 - 2 * number) question.correct
            else available.filter { it != question.correct }.random(random)
        return Advice(when (help) {
            Help.POLL -> MutableList(4) { 0 }.apply { repeat(100) { this[pick()]++ }; favour(question.correct) }
            Help.WISE -> List(3) { question.correct }
            Help.FRIEND -> listOf(question.correct)
            else -> emptyList()
        })
    }
}

fun MutableList<Int>.favour(correct: Int) {
    val best = indices.maxBy { this[it] }
    val old = this[correct]
    this[correct] = this[best]
    this[best] = old
    while (indices.any { it != correct && this[it] >= this[correct] }) {
        val rival = indices.filter { it != correct }.maxBy { this[it] }
        this[rival]--
        this[correct]++
    }
}
