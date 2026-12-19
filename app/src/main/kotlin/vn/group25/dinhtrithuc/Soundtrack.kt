package vn.group25.dinhtrithuc

object Soundtrack {
    const val INTRO = "Intro.mp4"
    const val MENU = "Others/Explain The Game.mp3"
    const val SESSION_END = "Others/Session End.mp3"
    private const val SHARED = "Shared Q6-Q10 & Q11-Q15"

    fun cue(n: Int) = when (n) {
        in 1..5 -> "Q1-Q5/Q1-Q5 Cue.mp3"
        15 -> "Jackpot/Q15 Cue.mp3"
        else -> "Q$n/Q$n Cue.mp3"
    }

    private fun pair(n: Int): String {
        val base = if (n > 10) n - 5 else n
        return "Q$base&Q${base + 5}"
    }

    fun move(n: Int) = pair(n).let { "$SHARED/$it/Move To $it.mp3" }
    fun lock(n: Int) = pair(n).let { "$SHARED/$it/$it Final Answer.mp3" }
    fun result(n: Int, correct: Boolean) = when {
        n == 15 -> if (correct) "Jackpot/Jackpot Winner.mp3" else "Jackpot/Jackpot Loser.mp3"
        n <= 5 && !correct -> "Q1-Q5/Q1-Q5 Wrong Answer.mp3"
        n <= 4 -> "Q1-Q5/Q1-Q4 Correct Answer.mp3"
        n == 5 -> "Q1-Q5/Q5 Correct Answer.mp3"
        correct -> "Q$n/Q$n Correct Answer.mp3"
        n == 10 -> "Q10/Q10 Wrong Answer.mp3"
        else -> pair(n).let { "$SHARED/$it/$it Wrong Answer.mp3" }
    }

    fun earlyBed(g: Game) = g.number <= 5 && when (g.phase) {
        Phase.ASK, Phase.CONFIRM, Phase.PING, Phase.HELP, Phase.WALK -> true
        Phase.REVEAL -> g.correct && g.number < 5
        else -> false
    }

    fun track(g: Game): String? = when (g.phase) {
        Phase.INTRO -> null
        Phase.LOADING -> "Others/Welcome The Player.mp3"
        Phase.HOME, Phase.RULES -> MENU
        Phase.MOVE -> move(g.number)
        Phase.LOCKED -> lock(g.number)
        Phase.REVEAL -> result(g.number, g.correct)
        Phase.WALK_REVEAL -> "Others/Walk Away.mp3"
        Phase.PING, Phase.HELP -> checkNotNull(g.help).track.let { name ->
            val suffix = if (g.phase == Phase.PING) " Ping" else ""
            "Others/Lifelines/$name/$name$suffix.mp3"
        }
        Phase.END -> SESSION_END
        else -> cue(g.number)
    }

    // Keep the same player and decoder for a continuous cue, even while it is paused.
    data class Mix(val music: String?, val effect: String?, val musicVolume: Float = 1f,
                   val pauseMusic: Boolean = false) {
        // Reserve peak headroom when two full-scale tracks share the output.
        val effectVolume get() = if (music == null || pauseMusic) 1f else .96f - musicVolume
    }

    fun mix(g: Game): Mix = when {
        g.phase == Phase.INTRO -> Mix(null, INTRO)
        g.phase == Phase.HOME || g.phase == Phase.RULES -> Mix(MENU, null)
        g.phase == Phase.PING || g.phase == Phase.HELP -> Mix(cue(g.number), track(g), .14f, pauseMusic = g.number > 5)
        g.phase == Phase.REVEAL && earlyBed(g) -> Mix(cue(g.number), track(g), .28f)
        g.phase == Phase.ASK || g.phase == Phase.CONFIRM || g.phase == Phase.WALK ->
            Mix(cue(g.number), null)
        else -> Mix(null, track(g))
    }
}
