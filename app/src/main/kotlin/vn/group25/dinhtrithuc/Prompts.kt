package vn.group25.dinhtrithuc

object Prompts {
    // The third round is a new question. Other rounds stay anchored to a bank fact.
    fun difficulty(level: Int) = when (level) {
        in 1..5 -> "Easy everyday knowledge."
        in 6..10 -> "Moderately challenging, widely known facts requiring some thought."
        else -> "Very difficult specialist trivia about a precise obscure detail. Avoid basic facts."
    }

    fun compose(q: Question, level: Int) = if (level == 3) """
        Create an English trivia question at difficulty $level/15 about the same topic as this one, but ask something different.
        Reference question: ${q.text}
        Output exactly one line with five fields separated by | in the following format.
        Question?|Correct answer|Wrong answer|Wrong answer|Wrong answer
        Use one unambiguous, stable fact. Keep each option under 26 characters. No explanations.
    """.trimIndent() else """
        ${difficulty(level)}
        Rewrite this English trivia question at difficulty $level/15 using different wording.
        Keep all names, numbers, units, meaning and the correct answer. Do not reveal the answer.
        Original question: ${q.text}
        Correct answer: ${q.options[q.correct]}
        Output only one short question in English ending with a question mark.
    """.trimIndent()

    fun parseQuestion(q: Question, raw: String, level: Int = 1): Question? {
        val parts = raw.trim().trim('"', '*', ' ').split('|').map { it.trim() }
        val text = parts.first()
        if (level != 3 && parts.size != 1) return null
        val candidate = if (level == 3) {
            val fields = parts.drop(1)
            if (fields.size != 4 || fields.any { it.length !in 1..26 || '\n' in it } ||
                fields.distinctBy { it.lowercase() }.size != 4 || text.equals("Question?", true) ||
                text.isBlank()) return null
            val options = fields.shuffled()
            Question(text, options, options.indexOf(fields.first()))
        } else q
        val answer = candidate.options[candidate.correct]
        if (text.length !in 12..145 || !text.endsWith('?') || text.count { it == '?' } != 1 ||
            text.equals(q.text, true) || text.any { it in "\n|:{}$*" } ||
            Regex("(?<![\\p{L}0-9])${Regex.escape(answer)}(?![\\p{L}0-9])", RegexOption.IGNORE_CASE)
                .containsMatchIn(text)) return null
        if (level == 3) return candidate
        if (level == 0) return q.copy(text = text)
        fun numbers(s: String) = Regex("[0-9]+").findAll(s).map { it.value }.sorted().toList()
        if (numbers(q.text) != numbers(text)) return null
        val terms = listOf("day", "week", "month", "year", "hour", "minute", "not", "except",
            "smallest", "largest", "first", "last", "before", "after", "least", "degrees")
        fun contains(s: String, term: String) = Regex("\\b${term}s?\\b", RegexOption.IGNORE_CASE).containsMatchIn(s)
        if (terms.any { contains(q.text, it) != contains(text, it) }) return null
        return q.copy(text = text)
    }

    fun verify(q: Question) = "Solve the quiz. Reply with only the letter A, B, C or D of the correct answer. " +
        "If uncertain, ambiguous or none is correct, reply X.\n${q.text}\n${choices(Game(listOf(q)))}"

    fun verified(q: Question, raw: String) =
        raw.trim().trim('*', '.').uppercase() == ('A' + q.correct).toString()

    private fun choices(g: Game) = g.available.joinToString("\n") {
        "${'A' + it}. ${g.question.options[it]}"
    }

    fun ask(g: Game): String {
        val letters = g.available.joinToString(",") { ('A' + it).toString() }
        val instruction = when (g.help) {
            Help.FRIEND -> "You are a friend taking a phone call. Pick the most likely answer. Return ONE letter from $letters."
            Help.WISE -> "Simulate three experts voting independently. Return exactly three comma-separated letters from $letters. Repeated votes are allowed."
            Help.POLL -> "Simulate an audience poll. Estimate each answer's popularity from 0 to 100. Return exactly ${g.available.size} integer weights in order $letters, separated by commas."
            else -> error("No AI required")
        }
        return "$instruction\n${g.question.text}\n${choices(g)}\nNo explanation."
    }

    fun parseAdvice(g: Game, raw: String): Advice? {
        val s = raw.uppercase().replace(Regex("[\\s,.*%]+"), "")
        if (g.help == Help.POLL) {
            val counts = Regex("[0-9]+").findAll(raw).map { it.value.toIntOrNull() ?: -1 }.toList()
            val total = counts.sum()
            if (counts.size != g.available.size || counts.any { it !in 0..100 } || total == 0 ||
                '-' in raw || Regex("[0-9]\\.[0-9]").containsMatchIn(raw)) return null
            // Allocate exactly 100 votes with the largest remainder method.
            val votes = MutableList(4) { 0 }
            g.available.forEachIndexed { i, index -> votes[index] = counts[i] * 100 / total }
            counts.indices.sortedByDescending { counts[it] * 100 % total }
                .take(100 - votes.sum()).forEach { votes[g.available[it]]++ }
            votes.favour(g.question.correct)
            return Advice(votes, true)
        }
        val expected = when (g.help) {
            Help.WISE -> 3
            Help.FRIEND -> 1
            else -> return null
        }
        if (s.length != expected || s.any { it - 'A' !in g.available }) return null
        return Advice(List(expected) { g.question.correct }, true)
    }
}
