package vn.group25.dinhtrithuc

val Help.delayMs get() = when(this) {
    Help.FRIEND -> 11000
    Help.WISE -> 10000
    Help.POLL -> 15000
    Help.HALF -> 0
}

fun Game.dialoguePrompt(turn: Int, previous: List<String> = emptyList()): String {
    val role = if (help == Help.FRIEND) "a friend" else "expert ${turn+1}"
    val task = listOf("Suggest what to think about. Start with 'Think of'.",
        "Give a new hint, starting with 'Remember'.",
        "Confirm the answer ${question.options[question.correct]} and give a reason.")[turn]
    val context = previous.lastOrNull()?.let { " Previous: $it" }.orEmpty()
    return "Quiz: ${question.text}$context As $role, $task " +
        "One English statement, max 10 words, no labels or questions."
}

fun Game.validRemark(raw: String, turn: Int = 0): String? {
    val line = raw.trim().trim('"').trim()
        .replace(Regex("^(?:Friend|Expert \\d|Panel expert \\d):\\s*", RegexOption.IGNORE_CASE), "")
    if (line.length !in 6..120 || '\n' in line || ':' in line || '?' in line || line.last() !in ".!…") return null
    return line.takeUnless {
        question.options.indices.any { i ->
            (turn < 2 || i != question.correct) &&
                Regex("(?<![a-z0-9])${Regex.escape(question.options[i])}(?![a-z0-9])",RegexOption.IGNORE_CASE).containsMatchIn(line)
        }
    }
}

fun Game.hintLine(index: Int) = if (help == Help.WISE) listOf(
    "Let's compare the remaining options.",
    "I agree with that approach. One choice fits better than the others.",
    "We seem to agree. Here is our recommendation."
)[index] else listOf("Let me think about this one…",
    "I think I've got it. Let me double-check.",
    "Yes, I'm confident now.")[index]

data class Remark(val words: String, val starts: Int) {
    fun visible(at: Int, deadline: Int): String {
        if (at >= deadline) return words
        if (at < starts) return "…"
        val firstWord = words.substringBefore(' ').length
        return words.take(firstWord + (at - starts) / 40)
    }
}
